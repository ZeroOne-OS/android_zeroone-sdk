/*
 * SPDX-FileCopyrightText: 2027 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.zeroone

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.biometrics.BiometricSourceType
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.InputEvent
import android.view.InputEventReceiver
import android.view.InputMonitor
import android.view.MotionEvent
import android.view.WindowManager
import com.android.keyguard.KeyguardUpdateMonitor
import com.android.keyguard.KeyguardUpdateMonitorCallback
import com.android.systemui.CoreStartable
import com.android.systemui.biometrics.AuthController
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.settings.UserTracker
import com.android.systemui.statusbar.policy.KeyguardStateController
import javax.inject.Inject
import kotlin.math.hypot

private const val TAG = "FingerprintApps"

/**
 * Apps around the fingerprint sensor: keep the finger on it when the phone unlocks, slide to an app
 * and let go.
 *
 * The sensor gets every touch on it for itself, and its window is gone once the phone is unlocked.
 * So while this is switched on, the lock screen showing, a monitor of its own follows the touches.
 * [takeTouches] keeps the sensor from taking them away from the monitor, and [blocksScene] keeps
 * them away from the lock screen instead.
 */
@SysUISingleton
class FingerprintApps
@Inject
constructor(
    private val context: Context,
    private val inputManager: InputManager,
    private val authController: AuthController,
    private val keyguardUpdateMonitor: KeyguardUpdateMonitor,
    private val keyguardStateController: KeyguardStateController,
    private val activityStarter: ActivityStarter,
    private val userTracker: UserTracker,
) : CoreStartable {
    private val handler = Handler(Looper.getMainLooper())
    private val windowManager by lazy { context.getSystemService(WindowManager::class.java)!! }

    private var packages = emptyList<String>()
    private var holdTime = DEFAULT_HOLD_TIME

    private var monitor: InputMonitor? = null
    private var receiver: InputEventReceiver? = null

    private var fingerDown = false
    /** Unlocked with the screen off: the touch that the panel reports next may be the finger. */
    private var waitsForTouch = false
    /** From the unlock until the finger is lifted. */
    private var unlocked = false
    private var lastX = 0f
    private var lastY = 0f
    private var view: FingerprintAppsView? = null

    private val open = Runnable { show() }
    private val giveUp = Runnable { finish() }

    override fun start() {
        val observer =
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) = readSettings()
            }
        for (key in
            arrayOf(
                Settings.System.FINGERPRINT_APPS_ENABLED,
                Settings.System.FINGERPRINT_APPS,
                Settings.System.FINGERPRINT_APPS_HOLD_TIME,
            )) {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(key),
                false,
                observer,
                UserHandle.USER_ALL,
            )
        }
        keyguardStateController.addCallback(
            object : KeyguardStateController.Callback {
                override fun onKeyguardShowingChanged() = updateMonitor()
            }
        )
        keyguardUpdateMonitor.registerCallback(
            object : KeyguardUpdateMonitorCallback() {
                override fun onBiometricAuthenticated(
                    userId: Int,
                    biometricSourceType: BiometricSourceType,
                    isStrongBiometric: Boolean,
                ) {
                    if (biometricSourceType == BiometricSourceType.FINGERPRINT) onUnlocked()
                }

                override fun onStartedGoingToSleep(why: Int) = finish()

                override fun onUserSwitchComplete(userId: Int) = readSettings()
            }
        )
        readSettings()
    }

    private fun readSettings() {
        val cr = context.contentResolver
        fun int(key: String, default: Int) =
            Settings.System.getIntForUser(cr, key, default, UserHandle.USER_CURRENT)
        val names =
            Settings.System.getStringForUser(
                cr,
                Settings.System.FINGERPRINT_APPS,
                UserHandle.USER_CURRENT,
            )
        packages =
            if (int(Settings.System.FINGERPRINT_APPS_ENABLED, 0) == 0) emptyList()
            else names.orEmpty().split('|').filter { it.isNotEmpty() }.distinct().take(MAX_APPS)
        holdTime =
            int(Settings.System.FINGERPRINT_APPS_HOLD_TIME, DEFAULT_HOLD_TIME).coerceIn(200, 1500)
        updateMonitor()
    }

    private fun updateMonitor() {
        // Not while a finger is down: the unlock hides the lock screen under it
        if (unlocked || view != null) return
        val needed =
            packages.isNotEmpty() &&
                keyguardStateController.isVisible &&
                authController.isUdfpsSupported
        if (needed) startMonitor() else stopMonitor()
    }

    private fun startMonitor() {
        if (monitor != null) return
        runCatching {
                val input = inputManager.monitorGestureInput("fingerprint-apps", Display.DEFAULT_DISPLAY)
                monitor = input
                receiver =
                    object : InputEventReceiver(input.inputChannel, Looper.getMainLooper()) {
                        override fun onInputEvent(event: InputEvent) {
                            try {
                                if (event is MotionEvent) onTouch(event)
                            } finally {
                                finishInputEvent(event, true)
                            }
                        }
                    }
                listening = true
            }
            .onFailure {
                Log.w(TAG, "Cannot follow the touches", it)
                stopMonitor()
            }
    }

    private fun stopMonitor() {
        listening = false
        touchesTaken = false
        fingerDown = false
        receiver?.dispose()
        receiver = null
        monitor?.dispose()
        monitor = null
    }

    private fun onTouch(event: MotionEvent) {
        lastX = event.rawX
        lastY = event.rawY
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fingerDown = true
                if (waitsForTouch) {
                    waitsForTouch = false
                    handler.removeCallbacks(giveUp)
                    if (isOnSensor(lastX, lastY)) handler.postDelayed(open, AFTER_WAKE_HOLD_TIME)
                    else finish()
                }
            }
            MotionEvent.ACTION_MOVE -> view?.select(lastX, lastY)
            MotionEvent.ACTION_UP -> {
                fingerDown = false
                touchesTaken = false
                val chosen = view?.chosen()
                finish()
                if (chosen != null) launch(chosen)
            }
            MotionEvent.ACTION_CANCEL -> {
                fingerDown = false
                touchesTaken = false
                // While it waits, this is the end of a touch from before the screen went off
                if (!waitsForTouch) finish()
            }
        }
    }

    private fun onUnlocked() {
        if (monitor == null || unlocked) return
        if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            return
        }
        if (fingerDown) {
            if (!isOnSensor(lastX, lastY)) return
            unlocked = true
            handler.postDelayed(open, holdTime.toLong())
        } else if (!keyguardUpdateMonitor.isDeviceInteractive) {
            unlocked = true
            waitsForTouch = true
            handler.postDelayed(giveUp, WAIT_FOR_TOUCH)
        }
    }

    private fun isOnSensor(x: Float, y: Float): Boolean {
        val sensor = authController.udfpsLocation ?: return false
        return hypot(x - sensor.x, y - sensor.y) <= authController.udfpsRadius * 2f
    }

    private fun show() {
        val sensor = authController.udfpsLocation
        if (!fingerDown || sensor == null || view != null) {
            finish()
            return
        }
        val pm = userTracker.userContext.packageManager
        val apps =
            packages.mapNotNull { name ->
                runCatching {
                        val info = pm.getApplicationInfo(name, 0)
                        FingerprintAppsView.App(name, info.loadLabel(pm), info.loadIcon(pm).mutate())
                    }
                    .getOrNull()
            }
        if (apps.isEmpty()) {
            finish()
            return
        }
        val params =
            passiveOverlayParams(
                "ZeroOneFingerprintApps",
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
            )
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        val window = FingerprintAppsView(context, sensor.x.toFloat(), sensor.y.toFloat(), apps)
        runCatching {
                windowManager.addView(window, params)
                view = window
                window.select(lastX, lastY)
                // From now on the touch is for this alone
                monitor?.pilferPointers()
            }
            .onFailure {
                Log.w(TAG, "Cannot show the apps", it)
                finish()
            }
    }

    private fun finish() {
        handler.removeCallbacks(open)
        handler.removeCallbacks(giveUp)
        waitsForTouch = false
        unlocked = false
        view?.let { window ->
            view = null
            window.close { runCatching { windowManager.removeViewImmediate(window) } }
        }
        // Not at once: this may have come from the monitor
        handler.post { updateMonitor() }
    }

    private fun launch(packageName: String) {
        val intent =
            userTracker.userContext.packageManager.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        activityStarter.postStartActivityDismissingKeyguard(intent, 0)
    }

    companion object {
        const val MAX_APPS = 5
        private const val DEFAULT_HOLD_TIME = 400
        /** How long the finger rests on the sensor after the screen came on, in ms. */
        private const val AFTER_WAKE_HOLD_TIME = 250L
        private const val WAIT_FOR_TOUCH = 1500L

        private var listening = false
        private var touchesTaken = false
        private var sceneBlocked = false

        /**
         * For a touch on the sensor: true when the sensor has to leave it to the monitor of this
         * class. All of this is on the main thread.
         */
        @JvmStatic
        fun takeTouches(): Boolean {
            if (listening) touchesTaken = true
            return listening
        }

        /** Whether the lock screen must not get this touch because it is on the sensor. */
        fun blocksScene(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                sceneBlocked = false
            } else if (touchesTaken) {
                sceneBlocked = true
            }
            return sceneBlocked
        }
    }
}
