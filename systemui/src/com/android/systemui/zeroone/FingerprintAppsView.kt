/*
 * SPDX-FileCopyrightText: 2027 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.zeroone

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.android.systemui.res.R
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Apps in a half circle above the fingerprint sensor, and the name of the one that is chosen. */
internal class FingerprintAppsView(
    context: Context,
    private val sensorX: Float,
    private val sensorY: Float,
    private val apps: List<App>,
) : View(context) {
    class App(val packageName: String, val label: CharSequence, val icon: Drawable)

    private val density = resources.displayMetrics.density
    private val iconSize = ICON_DP * density
    /** No icon may be cut off at the side, wherever the sensor is. */
    private val radius =
        min(
            RADIUS_DP * density,
            min(sensorX, resources.displayMetrics.widthPixels - sensorX) -
                iconSize * (CHOSEN_SCALE / 2f) -
                MARGIN_DP * density,
        )
    private val step = min(MAX_STEP, 180f / (apps.size - 1).coerceAtLeast(1))
    private val angles = FloatArray(apps.size) { 90f + step * ((apps.size - 1) / 2f - it) }
    private val scales = FloatArray(apps.size) { 1f }

    private val text =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = TEXT_SP * resources.displayMetrics.density * resources.configuration.fontScale
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("google-sans-text-medium", Typeface.NORMAL)
        }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val hint = resources.getString(R.string.fingerprint_apps_hint)

    private var selected = -1
    private var shown = 0f
    private var animator: ValueAnimator? = null

    init {
        // So that the background is there from the first frame and nothing jumps
        animateTo(1f, OPEN_MS, null)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
    }

    /** The finger is here now. */
    fun select(x: Float, y: Float) {
        val now = appAt(x, y)
        if (now == selected) return
        selected = now
        if (now >= 0) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        invalidate()
    }

    /** The package of the chosen app, or null. */
    fun chosen(): String? = apps.getOrNull(selected)?.packageName

    fun close(onClosed: () -> Unit) = animateTo(0f, CLOSE_MS, onClosed)

    private fun appAt(x: Float, y: Float): Int {
        val dx = x - sensorX
        val dy = sensorY - y
        // On the way from the sensor to the icons nothing is chosen yet
        if (hypot(dx, dy) < radius * 0.45f) return -1
        val angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
        val nearest = angles.indices.minByOrNull { abs(angles[it] - angle) } ?: return -1
        return if (abs(angles[nearest] - angle) <= step / 2f) nearest else -1
    }

    private fun animateTo(target: Float, duration: Long, onEnd: (() -> Unit)?) {
        animator?.cancel()
        animator =
            ValueAnimator.ofFloat(shown, target).apply {
                this.duration = duration
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    shown = it.animatedValue as Float
                    invalidate()
                }
                if (onEnd != null) {
                    addListener(
                        object : AnimatorListenerAdapter() {
                            private var done = false

                            // Also after a cancel, so that the window never stays
                            override fun onAnimationEnd(animation: Animator) {
                                if (!done) {
                                    done = true
                                    onEnd()
                                }
                            }
                        }
                    )
                }
                start()
            }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.argb((BACKGROUND_ALPHA * shown).toInt(), 0, 0, 0))

        dot.alpha = (DOT_ALPHA * shown).toInt()
        canvas.drawCircle(sensorX, sensorY, iconSize / 2f * (1.6f - 0.6f * shown), dot)

        var moving = false
        val distance = radius * (0.5f + 0.5f * shown)
        for (i in apps.indices) {
            val goal = if (i == selected) CHOSEN_SCALE else 1f
            val left = goal - scales[i]
            if (abs(left) > 0.005f) {
                scales[i] += left * 0.35f
                moving = true
            } else {
                scales[i] = goal
            }
            val radians = Math.toRadians(angles[i].toDouble())
            val x = sensorX + distance * cos(radians).toFloat()
            val y = sensorY - distance * sin(radians).toFloat()
            val half = iconSize / 2f * scales[i]
            val icon = apps[i].icon
            icon.setBounds(
                (x - half).toInt(),
                (y - half).toInt(),
                (x + half).toInt(),
                (y + half).toInt(),
            )
            val others = if (selected >= 0 && i != selected) 0.45f else 1f
            icon.alpha = (255 * shown * others).toInt()
            icon.draw(canvas)
        }

        text.alpha = (255 * shown).toInt()
        val width = width - 2 * MARGIN_DP * density
        val name = TextUtils.ellipsize(apps.getOrNull(selected)?.label ?: hint, text, width, TextUtils.TruncateAt.END)
        canvas.drawText(
            name,
            0,
            name.length,
            this.width / 2f,
            sensorY - radius - iconSize * CHOSEN_SCALE / 2f - TEXT_GAP_DP * density,
            text,
        )
        if (moving) postInvalidateOnAnimation()
    }

    private companion object {
        const val ICON_DP = 56f
        const val RADIUS_DP = 136f
        const val MARGIN_DP = 12f
        const val TEXT_SP = 18f
        const val TEXT_GAP_DP = 28f
        const val CHOSEN_SCALE = 1.25f
        /** Degrees between two apps, at most. */
        const val MAX_STEP = 45f
        const val BACKGROUND_ALPHA = 180
        const val DOT_ALPHA = 60
        const val OPEN_MS = 220L
        const val CLOSE_MS = 140L
    }
}
