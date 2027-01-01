/*
 * Copyright (C) 2025 The AxionAOSP Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.systemui.edgelight

import android.app.Notification
import android.app.NotificationManager.IMPORTANCE_DEFAULT
import android.app.NotificationManager.IMPORTANCE_MIN
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.NotificationListenerService.RankingMap
import android.service.notification.StatusBarNotification
import android.view.WindowManager
import android.widget.FrameLayout
import com.android.internal.util.ContrastColorUtil
import com.android.settingslib.Utils
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.doze.DozeLog
import com.android.systemui.doze.DozeMachine
import com.android.systemui.doze.DozeTransitionCallback
import com.android.systemui.doze.DozeTransitionListener
import com.android.systemui.keyguard.WakefulnessLifecycle
import com.android.systemui.statusbar.NotificationListener
import com.android.systemui.statusbar.policy.KeyguardStateController
import com.android.systemui.util.ScrimUtils
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Decides when the edge light is on. The user can choose each of these on its own:
 * - a notification arrives while the phone sleeps
 * - the user checks the phone: a tap, a double tap, lifting it
 * - all the time with the always-on display, or only while notifications are waiting
 * - a notification arrives while the phone is in use, or in a game
 */
@SysUISingleton
class EdgeLightViewController
@Inject
constructor(
    private val context: Context,
    private val listener: NotificationListener,
    private val wakefulnessLifecycle: WakefulnessLifecycle,
    private val keyguardStateController: KeyguardStateController,
    dozeTransitionListener: DozeTransitionListener,
    @Background private val bgDispatcher: CoroutineDispatcher,
) : ScrimUtils.ScrimEventListener, DozeTransitionCallback {

    private val edgeLightView = EdgeLightView(context)
    private val settingsRepo = EdgeLightSettingsRepository(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private val wallpaperManager = context.getSystemService(WallpaperManager::class.java)!!
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val wakeLock =
        context.getSystemService(PowerManager::class.java)!!
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SysUI:EdgeLight")
            .apply { setReferenceCounted(false) }

    private var currentSettings = settingsRepo.currentSettings()
    private var overlayView: EdgeLightView? = null
    private var overlayAttached = false

    private var isDozing = false
    /** The always-on display is on the screen, maybe with a pulse over it. */
    private var aodShowing = false
    private var notificationsWaiting = false
    private var waitingJob: Job? = null
    /** The user woke the phone up with a tap or by lifting it, and has not unlocked it yet. */
    private var checkedByUser = false

    private var aodTimeUp = false
    private var aodTimerRunning = false
    private val aodTimer = Runnable {
        aodTimerRunning = false
        aodTimeUp = true
        updateSteadyLight()
    }

    private var lastNotificationKey: String? = null
    private var lastNotificationText: CharSequence? = null
    private var lastNotificationTime: Long = 0L
    private var lastNotificationColor: Int = Color.TRANSPARENT

    private val wakefulnessObserver =
        object : WakefulnessLifecycle.Observer {
            override fun onStartedWakingUp() {
                checkedByUser = wakefulnessLifecycle.lastWakeReason in CHECK_WAKE_REASONS
                if (!isDozing) showCheckedLight()
            }

            override fun onStartedGoingToSleep() {
                checkedByUser = false
            }
        }

    init {
        INSTANCE = this
        edgeLightView.onAttached = { updateSteadyLight() }
        ScrimUtils.get().addListener(this)
        dozeTransitionListener.addCallback(this)
        wakefulnessLifecycle.addObserver(wakefulnessObserver)
        scope.launch { settingsRepo.settingsFlow.collect { applySettings(it) } }
    }

    fun getEdgeLightView(): FrameLayout = edgeLightView

    // --- The look -----------------------------------------------------------------------------

    private fun applySettings(settings: EdgeLightSettings) {
        val modeChanged = settings.aodMode != currentSettings.aodMode ||
            settings.aodSeconds != currentSettings.aodSeconds
        currentSettings = settings
        if (!settings.isEnabled) edgeLightView.stop()
        if (!settings.inGameEnabled && !(settings.isEnabled && settings.whileInUse)) {
            stopOverlay()
        }
        applyLook(edgeLightView)
        if (modeChanged) restartAodTimer()
        refreshWaitingNotifications()
        updateSteadyLight()
    }

    private fun applyLook(view: EdgeLightView) {
        view.look = currentSettings.look
        view.pulseCount = currentSettings.pulseCount
        view.rainbow = currentSettings.colorMode == COLOR_MODE_RAINBOW
        view.color = getColor(currentSettings.colorMode, currentSettings.customColor)
        val (left, right) = currentSettings.look.let { it.left to it.right }
        view.leftColor = getColor(left.colorMode, left.customColor)
        view.rightColor = getColor(right.colorMode, right.customColor)
    }

    private fun getColor(mode: String, customColor: Int): Int {
        val accent = Utils.getColorAccentDefaultColor(context)
        return when (mode) {
            COLOR_MODE_CUSTOM -> customColor
            COLOR_MODE_WALLPAPER ->
                wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                    ?.primaryColor?.toArgb() ?: accent
            COLOR_MODE_NOTIFICATION ->
                lastNotificationColor.takeIf { it != Color.TRANSPARENT } ?: accent
            else -> accent
        }
    }

    private fun rememberColor(sbn: StatusBarNotification) {
        val color = sbn.notification.color
        lastNotificationColor =
            if (color == Color.TRANSPARENT || ContrastColorUtil.isColorDark(color)) {
                Color.TRANSPARENT
            } else {
                color
            }
    }

    // --- Lighting up once ---------------------------------------------------------------------

    private fun startPulse() {
        applyLook(edgeLightView)
        edgeLightView.startPulse()
    }

    /** After the phone was woken up for a look: on the lock screen, until it is unlocked. */
    private fun showCheckedLight() {
        if (!checkedByUser || !currentSettings.isEnabled || !currentSettings.onCheck) return
        if (keyguardStateController.isShowing) startPulse()
    }

    override fun setPulsing(pulsing: Boolean) {
        if (!currentSettings.isEnabled || !pulsing || !isDozing) return
        val wanted =
            when (ScrimUtils.get().pulseReason) {
                DozeLog.PULSE_REASON_NOTIFICATION,
                DozeLog.PULSE_REASON_INTENT -> currentSettings.onNotification
                // The finger is on the sensor, which is no look at the phone
                DozeLog.REASON_SENSOR_UDFPS_LONG_PRESS,
                DozeLog.PULSE_REASON_FINGERPRINT_ACTIVATED -> false
                else -> currentSettings.onCheck
            }
        if (wanted) startPulse()
    }

    // --- The always-on display ----------------------------------------------------------------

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
            DozeMachine.State.DOZE,
            DozeMachine.State.DOZE_SUSPEND_TRIGGERS,
            DozeMachine.State.DOZE_AOD_PAUSED -> {
                // The screen is off
                setAodShowing(false)
                edgeLightView.stop()
            }
            else -> setAodShowing(false)
        }
    }

    private fun setAodShowing(showing: Boolean) {
        if (aodShowing == showing) return
        aodShowing = showing
        if (showing) restartAodTimer()
        updateSteadyLight()
    }

    private fun updateSteadyLight() {
        val on = currentSettings.isEnabled && isDozing && aodShowing && !aodTimeUp &&
            when (currentSettings.aodMode) {
                AOD_ALWAYS -> true
                AOD_WAITING_NOTIFICATIONS -> notificationsWaiting
                else -> false
            }
        if (on) {
            if (!edgeLightView.steady) applyLook(edgeLightView)
            edgeLightView.startSteady()
            if (!aodTimerRunning && currentSettings.aodSeconds > 0) {
                aodTimerRunning = true
                handler.postDelayed(aodTimer, currentSettings.aodSeconds * 1000L)
            }
        } else {
            handler.removeCallbacks(aodTimer)
            aodTimerRunning = false
            if (edgeLightView.steady) edgeLightView.stop()
        }
        // The phone must not fall asleep between two pictures
        if (on && edgeLightView.moves) {
            if (!wakeLock.isHeld) wakeLock.acquire()
        } else if (wakeLock.isHeld) {
            wakeLock.release()
        }
    }

    private fun restartAodTimer() {
        handler.removeCallbacks(aodTimer)
        aodTimerRunning = false
        aodTimeUp = false
    }

    private fun refreshWaitingNotifications() {
        waitingJob?.cancel()
        if (!isDozing || !currentSettings.isEnabled ||
            currentSettings.aodMode != AOD_WAITING_NOTIFICATIONS) return
        waitingJob = scope.launch {
            val waiting = withContext(bgDispatcher) {
                runCatching {
                    val ranking = listener.currentRanking
                    listener.activeNotifications?.any { isForUser(it, ranking) } == true
                }.getOrDefault(false)
            }
            notificationsWaiting = waiting
            updateSteadyLight()
        }
    }

    // --- Notifications ------------------------------------------------------------------------

    /** A notification for the user to read, not one of a running service or a player. */
    private fun isForUser(
        sbn: StatusBarNotification,
        rankingMap: RankingMap?,
        minImportance: Int = IMPORTANCE_MIN + 1,
    ): Boolean {
        if (!sbn.isClearable || sbn.notification.isMediaNotification) return false
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
        val ranking = Ranking()
        if (rankingMap?.getRanking(sbn.key, ranking) != true) return false
        return ranking.importance >= minImportance && !ranking.isSuspended
    }

    private fun interrupts(sbn: StatusBarNotification, rankingMap: RankingMap?): Boolean {
        val ranking = Ranking()
        return isForUser(sbn, rankingMap, IMPORTANCE_DEFAULT) &&
            rankingMap?.getRanking(sbn.key, ranking) == true && ranking.matchesInterruptionFilter()
    }

    private fun isDuplicate(sbn: StatusBarNotification): Boolean {
        val currentKey = sbn.key
        val currentText = sbn.notification.extras.getCharSequence(Notification.EXTRA_TEXT)
        val now = System.currentTimeMillis()
        if (currentKey == lastNotificationKey &&
            currentText?.toString() == lastNotificationText?.toString() &&
            (now - lastNotificationTime <= DEDUPLICATION_WINDOW_MS)
        ) {
            return true
        }
        lastNotificationKey = currentKey
        lastNotificationText = currentText
        lastNotificationTime = now
        return false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap?) {
        if (!currentSettings.isEnabled || !isForUser(sbn, rankingMap)) return
        if (isDozing) {
            rememberColor(sbn)
            if (edgeLightView.steady) applyLook(edgeLightView)
            refreshWaitingNotifications()
            if (aodShowing && interrupts(sbn, rankingMap)) {
                restartAodTimer()
                // Without "wake up for notifications" there is no pulse, but there is a screen
                if (currentSettings.onNotification && !isDuplicate(sbn)) startPulse()
                updateSteadyLight()
            }
        } else if (currentSettings.whileInUse && interrupts(sbn, rankingMap) &&
            wakefulnessLifecycle.wakefulness == WakefulnessLifecycle.WAKEFULNESS_AWAKE) {
            showOverlay(sbn)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        refreshWaitingNotifications()
    }

    // --- Over the apps ------------------------------------------------------------------------

    private fun showOverlay(sbn: StatusBarNotification) {
        if (isDozing || isDuplicate(sbn)) return
        val wm = windowManager ?: return
        val view = overlayView ?: EdgeLightView(context).also {
            it.onPulseFinished = { detachOverlay() }
            overlayView = it
        }
        rememberColor(sbn)
        applyLook(view)
        view.stop()
        if (!overlayAttached) {
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_NAVIGATION_BAR_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                privateFlags = privateFlags or
                    WindowManager.LayoutParams.PRIVATE_FLAG_TRUSTED_OVERLAY or
                    WindowManager.LayoutParams.PRIVATE_FLAG_NO_MOVE_ANIMATION
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                setFitInsetsTypes(0)
                title = "EdgeLightOverlay"
            }
            try {
                wm.addView(view, lp)
                overlayAttached = true
            } catch (_: Throwable) {
                return
            }
        }
        view.startPulse()
    }

    private fun stopOverlay() {
        overlayView?.stop()
        detachOverlay()
    }

    private fun detachOverlay() {
        val view = overlayView ?: return
        if (!overlayAttached) return
        overlayAttached = false
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Throwable) {}
    }

    // --- The state of the phone ---------------------------------------------------------------

    override fun onDozingChanged(dozing: Boolean) {
        isDozing = dozing
        edgeLightView.stop()
        if (dozing) {
            stopOverlay()
            notificationsWaiting = false
            refreshWaitingNotifications()
        } else {
            showCheckedLight()
        }
        updateSteadyLight()
    }

    override fun onKeyguardShowingChanged(showing: Boolean) {
        if (!showing && !isDozing) turnOffForUnlock()
    }

    override fun onKeyguardFadingAwayChanged(fadingAway: Boolean) {
        if (fadingAway) turnOffForUnlock()
    }

    override fun onKeyguardGoingAwayChanged(goingAway: Boolean) {
        if (goingAway) turnOffForUnlock()
    }

    private fun turnOffForUnlock() {
        checkedByUser = false
        edgeLightView.stop()
        updateSteadyLight()
    }

    override fun onUserChanged() {
        lastNotificationColor = Color.TRANSPARENT
        applySettings(settingsRepo.currentSettings())
    }

    companion object {
        private const val COLOR_MODE_NOTIFICATION = "notification"
        private const val COLOR_MODE_WALLPAPER = "wallpaper"
        private const val COLOR_MODE_CUSTOM = "custom"
        private const val COLOR_MODE_RAINBOW = "rainbow"
        private const val DEDUPLICATION_WINDOW_MS = 3000L
        private val CHECK_WAKE_REASONS = setOf(
            PowerManager.WAKE_REASON_TAP,
            PowerManager.WAKE_REASON_LIFT,
            PowerManager.WAKE_REASON_GESTURE,
            PowerManager.WAKE_REASON_WAKE_KEY,
            PowerManager.WAKE_REASON_WAKE_MOTION,
        )

        @Volatile
        private var INSTANCE: EdgeLightViewController? = null

        @JvmStatic
        fun get(context: Context): EdgeLightViewController {
            return INSTANCE ?: throw IllegalStateException(
                "EdgeLightViewController not initialized"
            )
        }

        @JvmStatic
        fun triggerInGamePulse(sbn: StatusBarNotification) {
            INSTANCE?.run {
                scope.launch { if (currentSettings.inGameEnabled) showOverlay(sbn) }
            }
        }

        /**
         * Whether the light may run on the always-on display. A display in DOZE_SUSPEND shows no
         * new pictures, so DozeParameters keeps it in DOZE then.
         */
        @JvmStatic
        fun animatesAlwaysOnDisplay(): Boolean =
            INSTANCE?.currentSettings?.let { it.isEnabled && it.aodMode != AOD_OFF } == true
    }
}
