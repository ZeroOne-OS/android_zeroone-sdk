/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.ambientpicture

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.View
import androidx.core.view.isVisible
import com.android.internal.R
import com.android.internal.graphics.AmbientLook
import com.android.internal.graphics.AmbientPicture
import com.android.systemui.doze.util.getBurnInOffset
import java.util.Calendar
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draws an [AmbientPicture] on black, which also hides the wallpaper that Android can have on the
 * always-on display. Between two minutes and once everything has come in, it draws nothing.
 */
internal class AmbientPictureView(context: Context) : View(context) {
    /** Goes from where it is to 0 or 1. */
    private class Fade {
        var isIn = false
            private set

        var value = 0f
            private set

        private var from = 0f
        private var startedAt = 0L

        val isDone: Boolean
            get() = value == if (isIn) 1f else 0f

        fun start(into: Boolean) {
            if (isIn == into) return
            isIn = into
            from = value
            startedAt = SystemClock.uptimeMillis()
        }

        fun update(now: Long, durationIn: Long) {
            val duration = if (isIn) durationIn else LEAVE_MS
            val left = 1f - min(1f, (now - startedAt) / duration.toFloat())
            val target = if (isIn) 1f else 0f
            value = target + (from - target) * left * left * left
        }
    }

    private val frames = Handler(Looper.getMainLooper())
    private val nextFrame = Runnable { showFrame() }
    private val density = resources.displayMetrics.density
    private val moment = AmbientPicture.Moment().apply { shown = 0f }
    private val font =
        Typeface.create(
            Typeface.create(
                context.getString(R.string.config_headlineFontFamily), Typeface.NORMAL),
            CLOCK_WEIGHT,
            false,
        )

    private val black = Fade()
    private val shown = Fade()
    private var picture: AmbientPicture? = null
    private var brightness = 100

    /** When the last minute began to go over into this one, or 0 if it has. */
    private var steppedAt = 0L
    private var minute = 0

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        isClickable = false
        isFocusable = false
        isVisible = false
    }

    /**
     * Lets the picture come in, or exchanges it.
     *
     * @return how long it moves. The phone has to stay awake for that.
     */
    fun show(newPicture: AmbientPicture, newBrightness: Int): Long {
        val isNew = picture !== newPicture || brightness != newBrightness
        if (!isNew && black.isIn && shown.isIn) return 0
        val isThere = shown.isIn
        picture = newPicture
        brightness = newBrightness
        if (!shown.isIn) readTime()
        black.start(true)
        shown.start(true)
        isVisible = true
        showFrame()
        return if (isThere) FRAME_MS else ENTER_MS
    }

    /** Takes the picture away, and the black behind it unless [keepsBlack]. Returns as [show]. */
    fun hide(keepsBlack: Boolean): Long {
        if (!shown.isIn && black.isIn == keepsBlack) return 0
        shown.start(false)
        black.start(keepsBlack)
        isVisible = true
        showFrame()
        return BLACK_MS
    }

    /**
     * A minute has passed. [animates] is false if the screen would not show the way there. Returns
     * as [show].
     */
    fun onMinute(animates: Boolean): Long {
        if (!shown.isIn) return 0
        minute++
        val moves = animates && movesWithTime()
        steppedAt = if (moves) SystemClock.uptimeMillis() else 0
        readTime()
        showFrame()
        return if (moves) STEP_MS else FRAME_MS
    }

    /** Where the digits of the clock may start, in pixels. */
    fun setClockTop(top: Float) {
        if (moment.clockTop == top) return
        moment.clockTop = top
        if (shown.isIn && isClock()) showFrame()
    }

    private fun isClock(): Boolean = picture?.look?.style == AmbientLook.STYLE_CLOCK

    private fun movesWithTime(): Boolean =
        picture?.look?.style == AmbientLook.STYLE_STRIP ||
            picture?.look?.style == AmbientLook.STYLE_STICKER

    private fun readTime() {
        val now = Calendar.getInstance()
        val locale = Locale.getDefault()
        if (DateFormat.is24HourFormat(context)) {
            moment.hour = String.format(locale, "%02d", now.get(Calendar.HOUR_OF_DAY))
        } else {
            // Twelve is 0 here
            val hour = now.get(Calendar.HOUR).let { if (it == 0) 12 else it }
            moment.hour = String.format(locale, "%d", hour)
        }
        moment.minutes = String.format(locale, "%02d", now.get(Calendar.MINUTE))
        val reach = (BURN_IN_DP * density).toInt()
        moment.shiftX = (getBurnInOffset(reach * 2, true) - reach).toFloat()
        moment.shiftY = (getBurnInOffset(reach * 2, false) - reach).toFloat()
    }

    private fun showFrame() {
        frames.removeCallbacks(nextFrame)
        val now = SystemClock.uptimeMillis()
        black.update(now, BLACK_MS)
        shown.update(now, ENTER_MS)
        moment.shown = shown.value
        val step = if (steppedAt == 0L) 1f else min(1f, (now - steppedAt) / STEP_MS.toFloat())
        moment.minute = minute - 1 + step
        if (step == 1f) steppedAt = 0
        makeRoom()

        // The controller keeps it as long as it is needed
        if (!shown.isIn && shown.isDone) picture = null
        if (!black.isIn && black.isDone) isVisible = false
        if (!isVisible) return
        invalidate()
        if (!black.isDone || !shown.isDone || steppedAt != 0L) {
            frames.postDelayed(nextFrame, FRAME_MS)
        }
    }

    /** With these digits there is no place for the clock of the lock screen. */
    private fun makeRoom() {
        val hasDigits = isClock() && width > 0
        AmbientPictureStage.setClock(
            gone = if (hasDigits) shown.value else 0f,
            bottom =
                if (!hasDigits) 0f
                else AmbientPicture.getClockBottom(width.toFloat(), height.toFloat(), moment),
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.argb((255 * black.value).roundToInt(), 0, 0, 0))
        picture?.draw(canvas, width.toFloat(), height.toFloat(), moment, font, brightness)
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        // Nothing can be measured before this. Not now, as this is in the middle of a layout.
        if (isVisible) frames.post(nextFrame)
    }

    private companion object {
        const val ENTER_MS = 1700L
        const val BLACK_MS = 400L
        const val LEAVE_MS = 220L
        const val STEP_MS = 1600L
        const val FRAME_MS = 33L
        const val BURN_IN_DP = 4
        const val CLOCK_WEIGHT = 800
    }
}
