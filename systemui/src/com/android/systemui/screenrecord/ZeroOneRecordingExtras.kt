/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.screenrecord

import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.UserHandle
import android.provider.Settings
import android.util.Log

/**
 * What can run beside a screen recording: a lock that keeps the screen on, and the picture of the
 * front camera. Both follow their switches while the recording runs.
 */
class ZeroOneRecordingExtras(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val observer =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) = update()
        }
    private var running = false
    private var displayId = 0
    private var wholeScreen = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var camera: ScreenRecordCameraOverlay? = null
    private var cameraLook: Pair<Int, Boolean>? = null

    /** The camera can only be in the picture if the [wholeScreen] is recorded, not one app. */
    fun start(displayId: Int, wholeScreen: Boolean) {
        handler.post {
            this.displayId = displayId
            this.wholeScreen = wholeScreen
            if (!running) {
                running = true
                for (key in KEYS) {
                    context.contentResolver.registerContentObserver(
                        Settings.System.getUriFor(key),
                        false,
                        observer,
                        UserHandle.USER_ALL,
                    )
                }
            }
            update()
        }
    }

    fun stop() {
        handler.post {
            if (running) {
                running = false
                context.contentResolver.unregisterContentObserver(observer)
                update()
            }
        }
    }

    private fun read(key: String, default: Int): Int =
        Settings.System.getIntForUser(
            context.contentResolver,
            key,
            default,
            UserHandle.USER_CURRENT,
        )

    private fun update() {
        keepAwake(running && read(Settings.System.SCREEN_RECORD_KEEP_AWAKE, 0) != 0)

        val look =
            if (running && wholeScreen && read(Settings.System.SCREEN_RECORD_CAMERA, 0) != 0) {
                Pair(
                    read(Settings.System.SCREEN_RECORD_CAMERA_SIZE, 120).coerceIn(80, 220),
                    read(Settings.System.SCREEN_RECORD_CAMERA_SHAPE, 0) == 1,
                )
            } else {
                null
            }
        if (look == cameraLook) return
        cameraLook = look
        camera?.hide()
        camera = null
        if (
            look != null &&
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)
        ) {
            camera =
                ScreenRecordCameraOverlay(context, displayId, look.first, look.second).also {
                    it.show()
                }
        }
    }

    private fun keepAwake(on: Boolean) {
        if (on == (wakeLock != null)) return
        if (!on) {
            wakeLock?.release()
            wakeLock = null
            return
        }
        try {
            @Suppress("DEPRECATION")
            wakeLock =
                context
                    .getSystemService(PowerManager::class.java)!!
                    .newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "SystemUI:screenrecord")
                    .also {
                        it.setReferenceCounted(false)
                        // Dropped with the recording; the limit is for a service that died
                        it.acquire(LONGEST_MS)
                    }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Cannot keep the screen on", e)
            wakeLock = null
        }
    }

    private companion object {
        const val TAG = "ZeroOneRecordingExtras"
        const val LONGEST_MS = 6 * 60 * 60 * 1000L
        val KEYS =
            listOf(
                Settings.System.SCREEN_RECORD_KEEP_AWAKE,
                Settings.System.SCREEN_RECORD_CAMERA,
                Settings.System.SCREEN_RECORD_CAMERA_SIZE,
                Settings.System.SCREEN_RECORD_CAMERA_SHAPE,
            )
    }
}
