/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.phone

import android.app.ActivityOptions
import android.app.ActivityTaskManager
import android.app.WindowConfiguration.ACTIVITY_TYPE_HOME
import android.app.WindowConfiguration.ACTIVITY_TYPE_RECENTS
import android.app.WindowConfiguration.WINDOWING_MODE_FREEFORM
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.view.ViewConfiguration
import android.view.WindowManager.ScreenshotSource.SCREENSHOT_OTHER
import com.android.internal.util.ScreenshotHelper
import com.android.settingslib.utils.ThreadUtils

/**
 * What a third tap on the status bar does. While it is switched on, a double tap has to wait for a
 * moment before it turns the screen off, since a third tap could follow.
 */
class StatusBarTripleTap(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val observer =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) = read()
        }
    private var action = NOTHING
    private var waiting: Runnable? = null

    val enabled: Boolean
        get() = action != NOTHING

    fun attach() {
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.STATUS_BAR_TRIPLE_TAP_ACTION),
            false,
            observer,
            UserHandle.USER_ALL,
        )
        read()
    }

    fun detach() {
        context.contentResolver.unregisterContentObserver(observer)
        cancel()
    }

    private fun read() {
        action =
            Settings.System.getIntForUser(
                context.contentResolver,
                Settings.System.STATUS_BAR_TRIPLE_TAP_ACTION,
                NOTHING,
                UserHandle.USER_CURRENT,
            )
    }

    /** Called for a double tap; [ifOnlyTwo] runs when no third tap follows. */
    fun onDoubleTap(ifOnlyTwo: Runnable) {
        cancel()
        waiting =
            Runnable {
                    waiting = null
                    ifOnlyTwo.run()
                }
                .also { handler.postDelayed(it, ViewConfiguration.getDoubleTapTimeout().toLong()) }
    }

    /** Called for every tap. True if it was the third one, which then did its work. */
    fun onTap(): Boolean {
        if (waiting == null) return false
        cancel()
        when (action) {
            FLOATING_WINDOW -> openFloating()
            SCREENSHOT -> ScreenshotHelper(context).takeScreenshot(SCREENSHOT_OTHER, handler, null)
        }
        return true
    }

    fun cancel() {
        waiting?.let { handler.removeCallbacks(it) }
        waiting = null
    }

    /** Opens the app in front as a floating window, the way the menu of recent apps does. */
    private fun openFloating() {
        ThreadUtils.getBackgroundExecutor().execute {
            try {
                val task =
                    ActivityTaskManager.getInstance()
                        .getTasks(1, false /* filterOnlyVisibleRecents */)
                        .firstOrNull() ?: return@execute
                if (
                    task.activityType == ACTIVITY_TYPE_HOME ||
                        task.activityType == ACTIVITY_TYPE_RECENTS ||
                        task.windowingMode == WINDOWING_MODE_FREEFORM
                ) {
                    return@execute
                }
                val options = ActivityOptions.makeBasic()
                options.launchWindowingMode = WINDOWING_MODE_FREEFORM
                ActivityTaskManager.getService()
                    .startActivityFromRecents(task.taskId, options.toBundle())
            } catch (e: Exception) {
                Log.w(TAG, "Cannot open the app in a floating window", e)
            }
        }
    }

    private companion object {
        const val TAG = "StatusBarTripleTap"
        const val NOTHING = 0
        const val FLOATING_WINDOW = 1
        const val SCREENSHOT = 2
    }
}
