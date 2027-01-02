/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.ambientpicture

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.util.Size
import android.view.WindowManager
import androidx.core.view.isVisible
import com.android.internal.graphics.AmbientLook
import com.android.internal.graphics.AmbientPicture
import com.android.systemui.CoreStartable
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.doze.DozeMachine
import com.android.systemui.doze.DozeTransitionCallback
import com.android.systemui.doze.DozeTransitionListener
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.keyguard.ui.composable.elements.LockscreenAmbientBounds
import com.android.systemui.res.R
import com.android.systemui.statusbar.phone.DozeParameters
import com.android.systemui.statusbar.policy.BatteryController
import com.android.systemui.statusbar.policy.BatteryController.BatteryStateChangeCallback
import com.android.systemui.util.ScrimUtils
import com.android.systemui.wallpapers.data.repository.WallpaperRepository
import java.io.PrintWriter
import java.util.Calendar
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shows the picture that the user has chosen on the always-on display. It is made while the screen
 * turns off, if anything about it has changed, and stays in the memory as long as this is on.
 */
@SysUISingleton
class AmbientPictureController
@Inject
constructor(
    private val context: Context,
    private val batteryController: BatteryController,
    private val broadcastDispatcher: BroadcastDispatcher,
    private val dozeParameters: DozeParameters,
    private val dozeTransitionListener: DozeTransitionListener,
    private val keyguardInteractor: KeyguardInteractor,
    private val bounds: LockscreenAmbientBounds,
    private val wallpaperRepository: WallpaperRepository,
    @Background private val bgDispatcher: CoroutineDispatcher,
) :
    CoreStartable,
    ScrimUtils.ScrimEventListener,
    DozeTransitionCallback,
    BatteryStateChangeCallback {

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val maker = AmbientPictureMaker(context)
    private val density = context.resources.displayMetrics.density
    private val view by lazy { AmbientPictureView(context) }
    private val wakeLock by lazy {
        context
            .getSystemService(PowerManager::class.java)!!
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SystemUI:AmbientPicture")
            .apply { setReferenceCounted(false) }
    }
    /** Until when [wakeLock] is held, in the time of [SystemClock.uptimeMillis]. */
    private var awakeUntil = 0L

    private var look = AmbientLook.read(context.contentResolver)
    private var picture: AmbientPicture? = null
    private var making: Job? = null

    private var isDozing = false
    /** The always-on display is on the screen, maybe with a pulse over it. */
    private var aodShowing = false
    /** Whether Android shows a dim wallpaper there, and so what is behind its scrim. */
    private var wallpaperShows = false
    private var isPluggedIn = false
    private var level = 100

    private var timeUp = false
    /** When the 10 seconds are over, or 0 while they do not run. */
    private var timerEnd = 0L
    private val timer = Runnable {
        timerEnd = 0
        timeUp = true
        update()
    }

    override fun start() {
        val observer =
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) = readLook()
            }
        AmbientLook.KEYS.forEach {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(it), false, observer, UserHandle.USER_ALL)
        }
        AmbientPictureStage.onMediaArtChanged = { update() }
        AmbientPictureStage.setView(view)
        dozeTransitionListener.addCallback(this)
        ScrimUtils.get().addListener(this)
        // Tells the state of the battery right away
        batteryController.addCallback(this)
        scope.launch { keyguardInteractor.dozeTimeTick.collect { onMinute() } }
        scope.launch {
            // Also while the screen is off, as with the wallpapers from the internet
            broadcastDispatcher
                .broadcastFlow(IntentFilter(Intent.ACTION_WALLPAPER_CHANGED), UserHandle.ALL)
                .collect { onWallpaperChanged() }
        }
        scope.launch {
            wallpaperRepository.wallpaperSupportsAmbientMode.collect {
                wallpaperShows = it
                update()
            }
        }
        scope.launch {
            // With notifications there is a small clock above, and their icons below that
            combine(bounds.smallClockBottom, bounds.smartspaceBottom) { clock, cards ->
                    if (clock <= 0f) 0f else max(clock, cards) + ICONS_DP * density
                }
                .collect { view.setClockTop(it) }
        }
        // SystemUI may have been started while the screen was off already
        isDozing = ScrimUtils.get().isDozing()
        onDozeTransition(dozeTransitionListener.oldState, dozeTransitionListener.newState)
        readLook()
    }

    private fun readLook() {
        val before = look
        look = AmbientLook.read(context.contentResolver)
        if (look.`when` != before.`when`) restartTimer()
        if (look.style == AmbientLook.STYLE_OFF) {
            making?.cancel()
            picture = null
            forgetMade()
        } else {
            // The one that is there must not flash up before the new one
            if (picture?.let { look.needsNewPicture(it.look) } == true) picture = null
            make()
        }
        update()
    }

    private fun onWallpaperChanged() {
        if (look.source != AmbientLook.SOURCE_WALLPAPER) return
        picture = null
        make()
        update()
    }

    private fun make() {
        // Without an always-on display nobody would see it
        val isNeeded = aodShowing || (isDozing && dozeParameters.alwaysOn)
        if (look.style == AmbientLook.STYLE_OFF || !isNeeded) return
        val wanted = look
        // Light in the dark theme and in the light one, since the screen is black in both
        val accent = context.getColor(android.R.color.system_accent1_200)
        val screen = getScreen()
        making?.cancel()
        stayAwake(MAKING_MS)
        making = scope.launch {
            val made =
                withContext(bgDispatcher) {
                    try {
                        maker.get(wanted, accent, screen)
                    } catch (e: Exception) {
                        Log.w(TAG, "No picture for the always-on display", e)
                        null
                    } catch (e: OutOfMemoryError) {
                        Log.w(TAG, "No memory for the picture on the always-on display", e)
                        null
                    }
                }
            picture = made
            making = null
            update()
            // The rest of the time is not needed, unless something moves
            if (!view.isVisible && wakeLock.isHeld) {
                awakeUntil = 0
                wakeLock.release()
            }
        }
    }

    /** Not on the main thread, which would wait here until a picture in the making is ready. */
    private fun forgetMade() {
        scope.launch(bgDispatcher) { maker.forget() }
    }

    /** Always upright, however the phone is held at the moment. */
    private fun getScreen(): Size {
        val screen =
            context.getSystemService(WindowManager::class.java)!!.maximumWindowMetrics.bounds
        return Size(
            min(screen.width(), screen.height()), max(screen.width(), screen.height()))
    }

    private fun update() {
        val isOn =
            look.style != AmbientLook.STYLE_OFF && isDozing && aodShowing && !isBehindMediaArt()
        val shown = picture?.takeIf { isOn && !timeUp && isAllowed() }
        if (shown == null) {
            handler.removeCallbacks(timer)
            timerEnd = 0
            // This takes the place of the wallpaper that Android can show there, so that one does
            // not come back in between. Only without any photo everything is as if this was off.
            val hasPhoto = picture != null || making?.isActive == true
            stayAwake(view.hide(keepsBlack = isOn && hasPhoto))
            return
        }
        stayAwake(view.show(shown, look.brightness))
        if (look.`when` == AmbientLook.WHEN_BRIEFLY) {
            val now = SystemClock.uptimeMillis()
            if (timerEnd == 0L) {
                timerEnd = now + BRIEFLY_MS
                handler.postAtTime(timer, timerEnd)
            }
            // It would stand still while the phone sleeps
            stayAwake(timerEnd - now)
        }
    }

    /** The cover of an album goes first, where it is to be seen through the scrim at all. */
    private fun isBehindMediaArt(): Boolean = AmbientPictureStage.hasMediaArt && wallpaperShows

    private fun isAllowed(): Boolean {
        if (look.`when` == AmbientLook.WHEN_CHARGING && !isPluggedIn) return false
        if (look.lowBatteryOff && !isPluggedIn && level < LOW_BATTERY) return false
        if (look.nightOff) {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            if (hour >= NIGHT_START || hour < NIGHT_END) return false
        }
        return true
    }

    /** The phone must not fall asleep between two pictures. A longer time than this one stays. */
    private fun stayAwake(millis: Long) {
        if (millis <= 0) return
        val until = SystemClock.uptimeMillis() + millis + SPARE_MS
        if (until <= awakeUntil) return
        awakeUntil = until
        wakeLock.acquire(millis + SPARE_MS)
    }

    private fun restartTimer() {
        handler.removeCallbacks(timer)
        timerEnd = 0
        timeUp = false
    }

    private fun onMinute() {
        if (!isDozing || !aodShowing) return
        // The night may have begun, or ended
        update()
        // A screen in DOZE_SUSPEND only shows where the picture ends up
        val animates =
            !context.resources.getBoolean(R.bool.doze_suspend_display_state_supported)
        stayAwake(view.onMinute(animates))
    }

    // --- The state of the phone ---------------------------------------------------------------

    override fun onDozingChanged(dozing: Boolean) {
        if (isDozing == dozing) return
        isDozing = dozing
        if (dozing) make()
        update()
    }

    override fun onDozeTransition(oldState: DozeMachine.State, newState: DozeMachine.State) {
        when (newState) {
            DozeMachine.State.DOZE_AOD,
            DozeMachine.State.DOZE_AOD_DOCKED,
            DozeMachine.State.DOZE_AOD_MINMODE,
            DozeMachine.State.DOZE_AOD_PAUSING -> setAodShowing(true)
            // A pulse goes over the always-on display, and back to it
            DozeMachine.State.DOZE_REQUEST_PULSE,
            DozeMachine.State.DOZE_PULSING,
            DozeMachine.State.DOZE_PULSING_BRIGHT,
            DozeMachine.State.DOZE_PULSING_WITHOUT_UI,
            DozeMachine.State.DOZE_PULSING_AUTH_UI,
            DozeMachine.State.DOZE_PULSE_DONE -> {}
            else -> setAodShowing(false)
        }
    }

    private fun setAodShowing(showing: Boolean) {
        if (aodShowing == showing) return
        aodShowing = showing
        if (showing) {
            restartTimer()
            make()
        }
        update()
    }

    override fun onBatteryLevelChanged(level: Int, pluggedIn: Boolean, charging: Boolean) {
        this.level = level
        isPluggedIn = pluggedIn
        update()
    }

    override fun onUserChanged() {
        // Another user has another wallpaper and other settings
        picture = null
        forgetMade()
        readLook()
    }

    /**
     * For: adb shell dumpsys activity service com.android.systemui/.SystemUIService
     * AmbientPictureController
     */
    override fun dump(pw: PrintWriter, args: Array<out String>) {
        pw.println("style=${look.style} source=${look.source} when=${look.`when`}")
        pw.println("isDozing=$isDozing aodShowing=$aodShowing timeUp=$timeUp")
        pw.println("isAllowed=${isAllowed()} hasMediaArt=${AmbientPictureStage.hasMediaArt}")
        pw.println("wallpaperShows=$wallpaperShows hasPicture=${picture != null}")
        pw.println("isMaking=${making?.isActive == true} view=${view.width}x${view.height}")
    }

    private companion object {
        const val TAG = "AmbientPicture"
        const val BRIEFLY_MS = 10_000L
        /** Longer than it ever takes. It ends as soon as the picture is there. */
        const val MAKING_MS = 5_000L
        const val SPARE_MS = 300L
        const val LOW_BATTERY = 20
        const val NIGHT_START = 23
        const val NIGHT_END = 6
        const val ICONS_DP = 64
    }
}
