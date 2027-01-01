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

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.RoundedCorner
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.android.internal.graphics.EdgeLightRenderer
import com.android.internal.graphics.PoliceLight
import com.android.internal.graphics.PolicePatterns
import com.android.internal.graphics.SideLight
import com.android.systemui.doze.util.getBurnInOffset
import com.android.systemui.res.R

/**
 * The light along the edges of the screen. It either runs once for a pulse of the ambient display,
 * or stays on ([steady]) with the always-on display.
 */
class EdgeLightView(context: Context) : FrameLayout(context) {
    private enum class Mode { OFF, PULSE, STEADY }

    private val renderer = EdgeLightRenderer()
    private val policeLight = PoliceLight()
    private val sideLight = SideLight()
    private val clock = Handler(Looper.getMainLooper())
    private val nextFrame = Runnable { showFrame() }
    private val density = resources.displayMetrics.density
    private val pulseDuration =
        resources.getInteger(R.integer.doze_pulse_duration_visible).toLong()
    private val fallbackRadius =
        runCatching {
            resources.getDimension(
                resources.getIdentifier("rounded_corner_radius", "dimen", "android"))
        }.getOrDefault(32f * density)
    private val cornerRadii = FloatArray(8) { fallbackRadius }

    private var mode = Mode.OFF
    private var startedAt = 0L

    var look = EdgeLightLook()
        set(value) {
            if (field == value) return
            field = value
            redraw()
        }

    var color = Color.WHITE
        set(value) {
            if (field == value) return
            field = value
            redraw()
        }

    /** Of the two lights that have a color each. */
    var leftColor = Color.WHITE
        set(value) {
            if (field == value) return
            field = value
            redraw()
        }

    var rightColor = Color.WHITE
        set(value) {
            if (field == value) return
            field = value
            redraw()
        }

    var rainbow = false
        set(value) {
            if (field == value) return
            field = value
            redraw()
        }

    var pulseCount = 3
    var onPulseFinished: (() -> Unit)? = null
    var onAttached: (() -> Unit)? = null

    val pulseRunning: Boolean
        get() = mode == Mode.PULSE

    val steady: Boolean
        get() = mode == Mode.STEADY

    /** Whether the picture moves, so that something has to draw it all the time. */
    val moves: Boolean
        get() = look.isPolice || look.isSides || rainbow || look.effect != "none" ||
            EdgeLightRenderer.isDesign(look.style)

    init {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        isClickable = false
        isFocusable = false
        setWillNotDraw(false)
        isVisible = false
    }

    /** Lights up once. Does nothing while the light is on anyway. */
    fun startPulse() {
        if (mode != Mode.OFF) return
        mode = Mode.PULSE
        begin()
    }

    /** Turns the light on until [stop]. A pulse that is running just goes on. */
    fun startSteady() {
        if (mode == Mode.STEADY) return
        val running = mode == Mode.PULSE
        mode = Mode.STEADY
        if (running) {
            // It is there already, so no fading in
            startedAt -= STEADY_DELAY_MS + FADE_MS
            redraw()
        } else {
            begin()
        }
    }

    fun stop() {
        clock.removeCallbacks(nextFrame)
        mode = Mode.OFF
        isVisible = false
    }

    private fun begin() {
        startedAt = SystemClock.uptimeMillis()
        alpha = 0f
        isVisible = true
        redraw()
    }

    private fun redraw() {
        if (mode == Mode.OFF) return
        clock.removeCallbacks(nextFrame)
        showFrame()
    }

    private fun showFrame() {
        val time = SystemClock.uptimeMillis() - startedAt
        if (mode == Mode.PULSE && time >= pulseDuration) {
            stop()
            onPulseFinished?.invoke()
            return
        }
        alpha = alphaAt(time)
        invalidate()
        clock.postDelayed(nextFrame, untilNextFrame(time))
    }

    private fun alphaAt(time: Long): Float =
        when {
            mode == Mode.STEADY ->
                ((time - STEADY_DELAY_MS) / FADE_MS.toFloat()).coerceIn(0f, 1f)
            look.isPolice -> 1f
            // They come and go by themselves, only the last round may end too early
            look.isSides -> ((pulseDuration - time) / FADE_MS.toFloat()).coerceIn(0f, 1f)
            else -> EdgeLightRenderer.pulseAlpha(time / pulseDuration.toFloat(), pulseCount)
        }

    /** The always-on display is there for hours, so nothing is drawn more often than needed. */
    private fun untilNextFrame(time: Long): Long =
        when {
            mode == Mode.STEADY && time < STEADY_DELAY_MS -> STEADY_DELAY_MS - time
            mode == Mode.STEADY && time < STEADY_DELAY_MS + FADE_MS -> STEADY_FRAME_MS
            look.isPolice -> {
                val smooth = PolicePatterns.isSmooth(look.police, scaled(time))
                val left = PolicePatterns.untilNextFrame(look.police, scaled(time))
                if (mode == Mode.PULSE && smooth) MIN_FRAME_MS
                else (left * 100L / look.speed).coerceIn(MIN_FRAME_MS, MAX_POLICE_FRAME_MS)
            }
            mode == Mode.PULSE -> PULSE_FRAME_MS
            moves -> STEADY_FRAME_MS
            else -> BURN_IN_FRAME_MS
        }

    private fun scaled(time: Long): Long = time.coerceAtLeast(0) * look.speed / 100

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (mode == Mode.OFF) return
        val time = scaled(SystemClock.uptimeMillis() - startedAt)
        val stroke = look.strokeWidth * density
        val save = canvas.save()
        if (mode == Mode.STEADY) {
            val reach = (BURN_IN_DP * density).toInt()
            canvas.translate(
                (getBurnInOffset(reach * 2, true) - reach).toFloat(),
                (getBurnInOffset(reach * 2, false) - reach).toFloat(),
            )
        }
        if (look.isSides) {
            sideLight.setBounds(
                width.toFloat(), height.toFloat(), look.sides,
                look.left.reach / 100f, look.right.reach / 100f)
        }
        if (look.isPolice) {
            policeLight.setShape(if (look.isSides) sideLight else null)
            policeLight.setBounds(
                width.toFloat(), height.toFloat(), cornerRadii[0], stroke, look.style != "default")
            policeLight.setPlace(look.policePlace)
            policeLight.setColors(look.policeLeft, look.policeRight)
            policeLight.setGlow(look.glow / 100f)
            policeLight.draw(canvas, look.police, time)
        } else if (look.isSides) {
            sideLight.draw(
                canvas, time, leftColor, rightColor, look.left.durationMs, look.right.durationMs,
                look.left.reverses, look.right.reverses)
        } else {
            renderer.configure(
                look.style, look.effect, stroke, look.length, look.size, look.density,
                if (look.backwards) 1 else 0, look.glow * MAX_SPREAD / 100f, look.glow / 100f)
            renderer.setColor(color, rainbow)
            renderer.setBounds(width.toFloat(), height.toFloat(), cornerRadii)
            renderer.draw(canvas, (time % CYCLE_MS) / CYCLE_MS.toFloat())
        }
        canvas.restoreToCount(save)
    }

    /** A layer of its own, which alpha would need, would keep [SideLight] from the clock below. */
    override fun hasOverlappingRendering(): Boolean = !look.isSides

    private fun readCorners() {
        val display = display ?: return
        CORNERS.forEachIndexed { index, position ->
            val radius = display.getRoundedCorner(position)?.radius?.toFloat() ?: fallbackRadius
            cornerRadii[index * 2] = radius
            cornerRadii[index * 2 + 1] = radius
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        readCorners()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        readCorners()
        onAttached?.invoke()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private companion object {
        /** One round of the designs at normal speed. */
        const val CYCLE_MS = 2000L
        const val MAX_SPREAD = 0.4f
        /** The screen goes dark first. */
        const val STEADY_DELAY_MS = 700L
        const val FADE_MS = 400L
        const val PULSE_FRAME_MS = 8L
        const val STEADY_FRAME_MS = 33L
        const val MIN_FRAME_MS = 16L
        const val MAX_POLICE_FRAME_MS = 2000L
        const val BURN_IN_FRAME_MS = 60_000L
        const val BURN_IN_DP = 2
        val CORNERS = intArrayOf(
            RoundedCorner.POSITION_TOP_LEFT, RoundedCorner.POSITION_TOP_RIGHT,
            RoundedCorner.POSITION_BOTTOM_RIGHT, RoundedCorner.POSITION_BOTTOM_LEFT,
        )
    }
}
