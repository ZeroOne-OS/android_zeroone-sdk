/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.screenshot

import android.content.Context
import android.graphics.Bitmap.CompressFormat
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.UserHandle
import android.provider.Settings
import android.view.Display
import com.android.internal.policy.SystemBarUtils

/** The choices for screenshots. Each is read when a screenshot is taken. */
object ZeroOneScreenshotOptions {
    /** JPEG files of this quality are a fraction of the size, without visible blocks. */
    private const val JPEG_QUALITY = 95
    /** Characters of an app name in a file name, which has room for 255 bytes in all. */
    private const val MAX_NAME = 40
    private val NOT_IN_FILE_NAMES = Regex("[\\p{Cc}\\s/\\\\:*?\"<>|]+")
    private val DOTS = Regex("\\.{2,}")

    private fun read(context: Context, key: String, default: Int): Int =
        Settings.System.getIntForUser(
            context.contentResolver,
            key,
            default,
            UserHandle.USER_CURRENT,
        )

    /** Whether the screen flashes. */
    @JvmStatic
    fun flash(context: Context): Boolean = read(context, Settings.System.SCREENSHOT_FLASH, 1) != 0

    /** Whether a screenshot only goes to the clipboard, until its "Save" is tapped. */
    @JvmStatic
    fun clipboardOnly(context: Context): Boolean =
        read(context, Settings.System.SCREENSHOT_CLIPBOARD_ONLY, 0) != 0

    /** For how long the preview stays, in milliseconds. */
    @JvmStatic
    fun previewTimeMs(context: Context, default: Int): Int {
        val seconds = read(context, Settings.System.SCREENSHOT_PREVIEW_TIME, 0)
        return if (seconds > 0) seconds.coerceIn(2, 30) * 1000 else default
    }

    /** Sets the file format, which also gives the file name its ending. */
    @JvmStatic
    fun applyFormat(context: Context, exporter: ImageExporter) {
        val jpeg = read(context, Settings.System.SCREENSHOT_FORMAT, 0) == 1
        exporter.setFormat(if (jpeg) CompressFormat.JPEG else CompressFormat.PNG)
        exporter.setQuality(if (jpeg) JPEG_QUALITY else 100)
    }

    /**
     * The name of the app in front as a part of a file name, or null if nothing is left of it. Some
     * names have a slash or a line break, or are very long, and no screenshot may be lost for that.
     */
    @JvmStatic
    fun fileLabel(name: String?): String? {
        val clean =
            name.orEmpty().replace(NOT_IN_FILE_NAMES, " ").replace(DOTS, ".").trim(' ', '.')
        val end =
            if (clean.codePointCount(0, clean.length) <= MAX_NAME) clean.length
            else clean.offsetByCodePoints(0, MAX_NAME)
        return clean.substring(0, end).trim(' ', '.').ifEmpty { null }
    }

    /**
     * The part of the display that is captured, or null for all of it: without the status bar, if
     * that is switched on. Only for a phone held upright, since a landscape app has its status bar
     * hidden anyway.
     */
    @JvmStatic
    fun cropOf(context: Context, displayId: Int): Rect? {
        if (
            displayId != Display.DEFAULT_DISPLAY ||
                read(context, Settings.System.SCREENSHOT_HIDE_STATUS_BAR, 0) == 0
        ) {
            return null
        }
        val display =
            context.getSystemService(DisplayManager::class.java)?.getDisplay(displayId)
                ?: return null
        val size = Point()
        @Suppress("DEPRECATION") display.getRealSize(size)
        if (size.x <= 0 || size.y <= size.x) {
            return null
        }
        val bar = SystemBarUtils.getStatusBarHeight(context.createDisplayContext(display))
        return if (bar in 1 until size.y) Rect(0, bar, size.x, size.y) else null
    }
}
