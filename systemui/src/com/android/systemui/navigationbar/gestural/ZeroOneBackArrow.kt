/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.navigationbar.gestural

import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.os.Handler
import android.os.UserHandle
import android.provider.Settings
import android.util.MathUtils.min
import kotlin.math.max

/** The arrow styles of the back gesture. [BackPanel] draws the arrow of Android itself. */
internal class ZeroOneBackArrow(private val panel: BackPanel) {

    companion object {
        const val KEY_STYLE = "zeroone_back_arrow_style"
        const val KEY_COLOR_MODE = "zeroone_back_arrow_color_mode"
        const val KEY_CUSTOM_COLOR = "zeroone_back_arrow_custom_color"

        // Stock OEM ROM styles
        const val STYLE_STOCK = 0
        const val STYLE_HYPEROS = 1
        const val STYLE_ONEUI = 2
        const val STYLE_COLOROS = 3
        const val STYLE_NOTHING = 4
        const val STYLE_IOS_GLASS = 5

        // Minimalist styles
        const val STYLE_CLASSIC = 6
        const val STYLE_HAIRLINE = 7
        const val STYLE_WEDGE = 8
        const val STYLE_DOT_TRAIL = 9
        const val STYLE_NONE = 10

        // Expressive & flagship styles
        const val STYLE_RING = 11
        const val STYLE_NEON = 12
        const val STYLE_ARROW = 13
        const val STYLE_PULSE = 14
        const val STYLE_BLADE = 15

        const val STYLE_MAX = STYLE_BLADE

        const val COLOR_AUTO = 0
        const val COLOR_WALLPAPER = 1
        const val COLOR_MONOCHROME = 2
        const val COLOR_CUSTOM = 3

        const val DEFAULT_CUSTOM_COLOR = 0xFF3959D6.toInt()
    }

    var arrowStyle: Int = STYLE_STOCK
        set(value) {
            val clamped = value.coerceIn(STYLE_STOCK, STYLE_MAX)
            if (field != clamped) {
                field = clamped
                panel.invalidate()
            }
        }

    var colorMode: Int = COLOR_AUTO
        set(value) {
            val clamped = value.coerceIn(COLOR_AUTO, COLOR_CUSTOM)
            if (field != clamped) {
                field = clamped
                panel.invalidate()
            }
        }

    var customColor: Int = DEFAULT_CUSTOM_COLOR
        set(value) {
            if (field != value) {
                field = value
                panel.invalidate()
            }
        }

    var pullProgress: Float = 0f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (field != clamped) {
                field = clamped
                panel.invalidate()
            }
        }

    var isGestureActive: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                panel.invalidate()
            }
        }

    // Resolved palette updated in updateColors()
    private var resolvedAccentColor: Int = Color.WHITE
    private var resolvedOnAccentColor: Int = Color.BLACK
    private var resolvedContainerColor: Int = Color.DKGRAY
    private var resolvedOnContainerColor: Int = Color.WHITE
    private var isNightTheme: Boolean = true

    // Reusable paints & paths for custom styles (zero allocation in onDraw)
    private val customFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val customStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val customGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val customPath = Path()
    private val customRect = RectF()
    private val density: Float = panel.context.resources.displayMetrics.density

    private var observer: ContentObserver? = null

    /** Reads the settings again. */
    fun reload() {
        try {
            val cr = panel.context.contentResolver
            arrowStyle =
                Settings.Secure.getIntForUser(cr, KEY_STYLE, STYLE_STOCK, UserHandle.USER_CURRENT)
            colorMode =
                Settings.Secure.getIntForUser(
                    cr,
                    KEY_COLOR_MODE,
                    COLOR_AUTO,
                    UserHandle.USER_CURRENT,
                )
            customColor =
                Settings.Secure.getIntForUser(
                    cr,
                    KEY_CUSTOM_COLOR,
                    DEFAULT_CUSTOM_COLOR,
                    UserHandle.USER_CURRENT,
                )
        } catch (_: Throwable) {
            // Fall back safely to current values
        }
    }

    /** Calls [onChanged] on [handler] when one of the settings changes. */
    fun startListening(handler: Handler, onChanged: () -> Unit) {
        stopListening()
        val newObserver =
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean, uri: Uri?) = onChanged()
            }
        observer = newObserver
        try {
            for (key in arrayOf(KEY_STYLE, KEY_COLOR_MODE, KEY_CUSTOM_COLOR)) {
                panel.context.contentResolver.registerContentObserver(
                    Settings.Secure.getUriFor(key),
                    false,
                    newObserver,
                    UserHandle.USER_ALL,
                )
            }
        } catch (_: Throwable) {
            // Ignore observer registration errors
        }
    }

    fun stopListening() {
        try {
            observer?.let { panel.context.contentResolver.unregisterContentObserver(it) }
        } catch (_: Throwable) {
            // Ignore
        }
        observer = null
    }

    /**
     * Takes over the colors that [BackPanel] has just put into its paints, or puts the chosen ones
     * there.
     */
    fun updateColors(isNight: Boolean, arrowPaint: Paint, backgroundPaint: Paint) {
        isNightTheme = isNight
        val context = panel.context
        val stockArrow = arrowPaint.color
        val stockBg = backgroundPaint.color
        val primary = context.getColor(com.android.internal.R.color.materialColorPrimary)
        val onPrimary = context.getColor(com.android.internal.R.color.materialColorOnPrimary)
        val primaryContainer =
            context.getColor(com.android.internal.R.color.materialColorPrimaryContainer)
        val onPrimaryContainer =
            context.getColor(com.android.internal.R.color.materialColorOnPrimaryContainer)

        when (colorMode) {
            COLOR_WALLPAPER -> {
                resolvedAccentColor = primary
                resolvedOnAccentColor = onPrimary
                resolvedContainerColor = primaryContainer
                resolvedOnContainerColor = onPrimaryContainer
            }
            COLOR_MONOCHROME -> {
                if (isNightTheme) {
                    resolvedAccentColor = Color.WHITE
                    resolvedOnAccentColor = 0xFF121214.toInt()
                    resolvedContainerColor = 0xFF1C1C1E.toInt()
                    resolvedOnContainerColor = Color.WHITE
                } else {
                    resolvedAccentColor = 0xFF141416.toInt()
                    resolvedOnAccentColor = Color.WHITE
                    resolvedContainerColor = 0xFFF2F2F7.toInt()
                    resolvedOnContainerColor = 0xFF141416.toInt()
                }
            }
            COLOR_CUSTOM -> {
                val c = customColor or (0xFF shl 24)
                val ink = contrastInk(c)
                resolvedAccentColor = c
                resolvedOnAccentColor = ink
                resolvedContainerColor = c
                resolvedOnContainerColor = ink
            }
            else -> {
                resolvedAccentColor = primary
                resolvedOnAccentColor = onPrimary
                resolvedContainerColor = stockBg
                resolvedOnContainerColor = stockArrow
            }
        }

        arrowPaint.color = resolvedOnContainerColor
        backgroundPaint.color = resolvedContainerColor
    }

    /** Returns false if [BackPanel] has to draw its own arrow. */
    fun draw(canvas: Canvas): Boolean {
        if (arrowStyle == STYLE_STOCK) return false
        if (arrowStyle == STYLE_NONE) return true
        val saved = canvas.saveCount
        return try {
            drawCustomStyle(canvas)
            true
        } catch (_: Throwable) {
            canvas.restoreToCount(saved)
            false
        }
    }

    private fun contrastInk(color: Int): Int {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        val luma = 0.299f * r + 0.587f * g + 0.114f * b
        return if (luma > 165f) 0xFF121214.toInt() else Color.WHITE
    }

    private fun withAlpha(color: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (a shl 24)
    }

    private fun dp(value: Float): Float = value * density

    /**
     * Draws a chevron pointing inward (+x in mirrored canvas space) centered at (cx, cy).
     * Flips automatically for RTL layouts when [panel.arrowsPointLeft] is set.
     */
    private fun drawCenteredChevron(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        paint: Paint,
    ) {
        val dir = if (panel.arrowsPointLeft) -1f else 1f
        customPath.reset()
        customPath.moveTo(cx - dir * halfW, cy - halfH)
        customPath.lineTo(cx + dir * halfW, cy)
        customPath.lineTo(cx - dir * halfW, cy + halfH)
        canvas.drawPath(customPath, paint)
        if (panel.triggerLongSwipe) {
            val shift = dir * (paint.strokeWidth * 2.1f)
            customPath.offset(shift, 0f)
            canvas.drawPath(customPath, paint)
        }
    }

    private fun drawCustomStyle(canvas: Canvas) {
        val bgAlpha = panel.backgroundAlpha.pos.coerceIn(0f, 1f)
        val arAlpha = min(panel.arrowAlpha.pos, panel.backgroundAlpha.pos).coerceIn(0f, 1f)
        if (bgAlpha <= 0.005f && arAlpha <= 0.005f) return

        val bgW = panel.backgroundWidth.pos.coerceAtLeast(dp(1f))
        val bgH = panel.backgroundHeight.pos.coerceAtLeast(dp(1f))
        val halfH = bgH * 0.5f
        val sc = panel.scale.pos.coerceAtLeast(0.01f)
        val progress =
            if (isGestureActive) 1f else pullProgress.coerceIn(0f, 1f)

        canvas.save()
        if (!panel.isLeftPanel) canvas.scale(-1f, 1f, panel.width * 0.5f, 0f)

        // Edge-glued styles stay anchored to x = 0 before horizontalTranslation
        if (arrowStyle == STYLE_HYPEROS || arrowStyle == STYLE_HAIRLINE) {
            canvas.translate(0f, panel.height * 0.5f + panel.verticalTranslation.pos)
            when (arrowStyle) {
                STYLE_HYPEROS -> drawHyperOsWave(canvas, bgW, bgH, bgAlpha, arAlpha, progress)
                STYLE_HAIRLINE -> drawHairlineBow(canvas, bgW, bgH, bgAlpha, arAlpha, progress)
            }
            canvas.restore()
            return
        }

        // Floating / badge styles use stock spring translation & scale
        canvas.translate(panel.horizontalTranslation.pos, panel.height * 0.5f + panel.verticalTranslation.pos)
        canvas.scale(sc, sc, panel.scalePivotX.pos, 0f)

        val cx = bgW * 0.5f
        val radius = max(bgW, bgH) * 0.48f
        val chevW = (panel.arrowLength.pos * 0.52f).coerceIn(dp(2.5f), dp(8f))
        val chevH = (panel.arrowHeight.pos * 0.92f).coerceIn(dp(5f), dp(11f))

        when (arrowStyle) {
            STYLE_ONEUI -> drawOneUi(canvas, cx, radius, chevW, chevH, bgAlpha, arAlpha)
            STYLE_COLOROS -> drawColorOs(canvas, bgW, halfH, chevW, chevH, bgAlpha, arAlpha)
            STYLE_NOTHING -> drawNothingOs(canvas, cx, radius, chevW, chevH, bgAlpha, arAlpha, progress)
            STYLE_IOS_GLASS -> drawIosGlass(canvas, cx, radius, chevW, chevH, bgAlpha, arAlpha)
            STYLE_CLASSIC -> drawClassic(canvas, cx, chevW, chevH, arAlpha)
            STYLE_WEDGE -> drawWedge(canvas, cx, chevW, chevH, bgAlpha, arAlpha)
            STYLE_DOT_TRAIL -> drawDotTrail(canvas, cx, chevW, chevH, arAlpha, progress)
            STYLE_RING -> drawRing(canvas, cx, radius, chevW, chevH, bgAlpha, arAlpha, progress)
            STYLE_NEON -> drawNeon(canvas, cx, chevW, chevH, arAlpha, progress)
            STYLE_ARROW -> drawStretchingArrow(canvas, bgW, halfH, chevW, chevH, bgAlpha, arAlpha, progress)
            STYLE_PULSE -> drawPulse(canvas, cx, radius, chevW, chevH, bgAlpha, arAlpha, progress)
            STYLE_BLADE -> drawBlade(canvas, cx, chevW, chevH, bgAlpha, arAlpha, progress)
        }

        canvas.restore()
    }

    /** 1. HyperOS / MIUI: elastic black/tinted Bezier edge swell with smooth inner chevron */
    private fun drawHyperOsWave(
        canvas: Canvas,
        bgW: Float,
        bgH: Float,
        bgAlpha: Float,
        arAlpha: Float,
        progress: Float,
    ) {
        val peakX = (panel.horizontalTranslation.pos * 0.85f + bgW * 0.62f).coerceIn(dp(4f), dp(34f))
        val halfSpan = max(bgH * 1.65f, dp(64f))
        customPath.reset()
        customPath.moveTo(0f, -halfSpan)
        customPath.cubicTo(
            0f, -halfSpan * 0.42f,
            peakX, -halfSpan * 0.32f,
            peakX, 0f,
        )
        customPath.cubicTo(
            peakX, halfSpan * 0.32f,
            0f, halfSpan * 0.42f,
            0f, halfSpan,
        )
        customPath.close()

        val fillColor = when (colorMode) {
            COLOR_CUSTOM -> resolvedAccentColor
            COLOR_WALLPAPER -> resolvedContainerColor
            COLOR_MONOCHROME -> if (isNightTheme) 0xFF141416.toInt() else 0xFFF4F4F6.toInt()
            else -> 0xFF0E0E10.toInt()
        }
        val arrowColor = when (colorMode) {
            COLOR_CUSTOM -> resolvedOnAccentColor
            COLOR_WALLPAPER -> resolvedOnContainerColor
            COLOR_MONOCHROME -> resolvedAccentColor
            else -> Color.WHITE
        }

        customFillPaint.color = withAlpha(fillColor, bgAlpha * 0.88f)
        canvas.drawPath(customPath, customFillPaint)

        // Subtle rim highlight along the wave crest
        customStrokePaint.strokeWidth = dp(1f)
        customStrokePaint.color = withAlpha(arrowColor, bgAlpha * 0.22f)
        canvas.drawPath(customPath, customStrokePaint)

        if (peakX > dp(10f)) {
            val cx = peakX * 0.46f
            val chevW = dp(3.4f) + dp(2.0f) * progress
            val chevH = dp(6.2f) + dp(1.5f) * progress
            customStrokePaint.strokeWidth = dp(2.3f)
            customStrokePaint.color = withAlpha(arrowColor, max(arAlpha, bgAlpha * progress))
            drawCenteredChevron(canvas, cx, 0f, chevW, chevH, customStrokePaint)
        }
    }

    /** 2. One UI: soft translucent floating circle with subtle halo border and clean chevron */
    private fun drawOneUi(
        canvas: Canvas,
        cx: Float,
        radius: Float,
        chevW: Float,
        chevH: Float,
        bgAlpha: Float,
        arAlpha: Float,
    ) {
        val r = radius.coerceIn(dp(14f), dp(24f))
        val fill = when (colorMode) {
            COLOR_CUSTOM -> withAlpha(resolvedAccentColor, bgAlpha * 0.86f)
            COLOR_WALLPAPER -> withAlpha(resolvedContainerColor, bgAlpha * 0.90f)
            COLOR_MONOCHROME -> withAlpha(resolvedContainerColor, bgAlpha * 0.88f)
            else -> withAlpha(if (isNightTheme) 0xFF2B2B2E.toInt() else 0xFFEDEDEF.toInt(), bgAlpha * 0.88f)
        }
        val ink = when (colorMode) {
            COLOR_CUSTOM -> resolvedOnAccentColor
            COLOR_WALLPAPER -> resolvedOnContainerColor
            COLOR_MONOCHROME -> resolvedAccentColor
            else -> if (isNightTheme) Color.WHITE else 0xFF18181A.toInt()
        }

        customFillPaint.color = fill
        canvas.drawCircle(cx, 0f, r, customFillPaint)

        customStrokePaint.strokeWidth = dp(1.1f)
        customStrokePaint.color = withAlpha(ink, bgAlpha * (if (isGestureActive) 0.45f else 0.18f))
        canvas.drawCircle(cx, 0f, r - dp(0.6f), customStrokePaint)

        customStrokePaint.strokeWidth = dp(2.3f)
        customStrokePaint.color = withAlpha(ink, arAlpha)
        drawCenteredChevron(canvas, cx, 0f, chevW * 0.95f, chevH * 0.95f, customStrokePaint)
    }

    /** 3. ColorOS / OxygenOS: vertical sleek frosted capsule with sharp rounded chevron */
    private fun drawColorOs(
        canvas: Canvas,
        bgW: Float,
        halfH: Float,
        chevW: Float,
        chevH: Float,
        bgAlpha: Float,
        arAlpha: Float,
    ) {
        val capW = (bgW * 0.72f).coerceIn(dp(22f), dp(34f))
        val capHalfH = max(halfH * 1.18f, dp(22f))
        val left = (bgW - capW) * 0.5f
        customRect.set(left, -capHalfH, left + capW, capHalfH)
        val corner = capW * 0.5f

        val fill = when (colorMode) {
            COLOR_CUSTOM -> resolvedAccentColor
            COLOR_WALLPAPER -> resolvedContainerColor
            else -> if (isNightTheme) 0xFF23252A.toInt() else 0xFFF7F7FA.toInt()
        }
        val ink = when (colorMode) {
            COLOR_CUSTOM -> resolvedOnAccentColor
            COLOR_WALLPAPER -> resolvedOnContainerColor
            else -> if (isNightTheme) Color.WHITE else 0xFF141518.toInt()
        }

        customFillPaint.color = withAlpha(fill, bgAlpha * 0.92f)
        canvas.drawRoundRect(customRect, corner, corner, customFillPaint)

        customStrokePaint.strokeWidth = dp(1.0f)
        customStrokePaint.color = withAlpha(
            if (isGestureActive) resolvedAccentColor else ink,
            bgAlpha * (if (isGestureActive) 0.75f else 0.20f),
        )
        canvas.drawRoundRect(customRect, corner, corner, customStrokePaint)

        customStrokePaint.strokeWidth = dp(2.5f)
        customStrokePaint.color = withAlpha(ink, arAlpha)
        drawCenteredChevron(canvas, bgW * 0.5f, 0f, chevW * 0.9f, chevH * 0.9f, customStrokePaint)
    }

    /** 4. Nothing OS: dot-matrix LED chevron inside a matte dark circular badge */
    private fun drawNothingOs(
        canvas: Canvas,
        cx: Float,
        radius: Float,
        chevW: Float,
        chevH: Float,
        bgAlpha: Float,
        arAlpha: Float,
        progress: Float,
    ) {
        val r = radius.coerceIn(dp(15f), dp(24f))
        val badgeColor = if (isNightTheme) 0xFF101012.toInt() else 0xFF1B1B1E.toInt()
        customFillPaint.color = withAlpha(badgeColor, bgAlpha * 0.92f)
        canvas.drawCircle(cx, 0f, r, customFillPaint)

        // Subtle dotted / thin outer ring
        val dotColor = when (colorMode) {
            COLOR_CUSTOM -> resolvedAccentColor
            COLOR_WALLPAPER -> resolvedAccentColor
            COLOR_MONOCHROME -> Color.WHITE
            else -> if (isGestureActive) 0xFFD71921.toInt() else Color.WHITE // Signature Nothing red on active
        }
        customStrokePaint.strokeWidth = dp(1.1f)
        customStrokePaint.color = withAlpha(dotColor, bgAlpha * (if (isGestureActive) 0.75f else 0.28f))
        canvas.drawCircle(cx, 0f, r - dp(0.7f), customStrokePaint)

        drawSevenDotChevron(
            canvas = canvas,
            cx = cx,
            chevW = chevW * 0.95f,
            chevH = chevH * 0.95f,
            dotRadius = dp(1.65f),
            color = dotColor,
            alpha = arAlpha,
            progress = progress,
        )
    }

    /** 5. iOS / Liquid Glass: frosted translucent bubble with specular glass rim */
    private fun drawIosGlass(
        canvas: Canvas,
        cx: Float,
        radius: Float,
        chevW: Float,
        chevH: Float,
        bgAlpha: Float,
        arAlpha: Float,
    ) {
        val r = radius.coerceIn(dp(15f), dp(24f))
        val tint = when (colorMode) {
            COLOR_CUSTOM -> resolvedAccentColor
            COLOR_WALLPAPER -> resolvedAccentColor
            else -> if (isNightTheme) Color.WHITE else 0xFF1A1C20.toInt()
        }

        // Translucent frosted glass core
        customFillPaint.color = withAlpha(tint, bgAlpha * (if (colorMode == COLOR_CUSTOM) 0.30f else 0.22f))
        canvas.drawCircle(cx, 0f, r, customFillPaint)

        // Inner top sheen arc
        customFillPaint.color = withAlpha(Color.WHITE, bgAlpha * 0.16f)
        canvas.drawCircle(cx - r * 0.12f, -r * 0.18f, r * 0.68f, customFillPaint)

        // Specular rim: subtle full glass edge + bright top-left highlight arc (zero alloc)
        customRect.set(cx - r + dp(0.7f), -r + dp(0.7f), cx + r - dp(0.7f), r - dp(0.7f))
        customStrokePaint.strokeWidth = dp(1.2f)
        customStrokePaint.color = withAlpha(tint, bgAlpha * 0.30f)
        canvas.drawCircle(cx, 0f, r - dp(0.7f), customStrokePaint)

        customStrokePaint.strokeWidth = dp(1.5f)
        customStrokePaint.color = withAlpha(Color.WHITE, bgAlpha * 0.78f)
        canvas.drawArc(customRect, -155f, 125f, false, customStrokePaint)

        val ink = if (colorMode == COLOR_MONOCHROME && !isNightTheme) 0xFF141416.toInt() else Color.WHITE
        customStrokePaint.strokeWidth = dp(2.4f)
        customStrokePaint.color = withAlpha(ink, arAlpha)
        drawCenteredChevron(canvas, cx, 0f, chevW, chevH, customStrokePaint)
    }

    /** 6. Classic: bare bending chevron, zero background */
    private fun drawClassic(
        canvas: Canvas,
        cx: Float,
        chevW: Float,
        chevH: Float,
        arAlpha: Float,
    ) {
        val color = when (colorMode) {
            COLOR_CUSTOM, COLOR_WALLPAPER -> resolvedAccentColor
            COLOR_MONOCHROME -> resolvedAccentColor
            else -> if (isNightTheme) Color.WHITE else 0xFF1A1A1E.toInt()
        }
        // Subtle dark drop-shadow stroke for readability over any wallpaper
        customStrokePaint.strokeWidth = dp(4.2f)
        customStrokePaint.color = withAlpha(Color.BLACK, arAlpha * 0.22f)
        drawCenteredChevron(canvas, cx, 0f, chevW * 1.25f, chevH * 1.15f, customStrokePaint)

        customStrokePaint.strokeWidth = dp(2.7f)
        customStrokePaint.color = withAlpha(color, arAlpha)
        drawCenteredChevron(canvas, cx, 0f, chevW * 1.25f, chevH * 1.15f, customStrokePaint)
    }

    /** 7. Hairline: ultra-thin architectural edge line that bends into a crisp bow */
    private fun drawHairlineBow(
        canvas: Canvas,
        bgW: Float,
        bgH: Float,
        bgAlpha: Float,
        arAlpha: Float,
        progress: Float,
    ) {
        val pull = (panel.horizontalTranslation.pos * 0.55f + bgW * 0.35f).coerceIn(dp(3f), dp(22f))
        val halfSpan = max(bgH * 0.85f, dp(30f))
        val color = when (colorMode) {
            COLOR_CUSTOM, COLOR_WALLPAPER, COLOR_MONOCHROME -> resolvedAccentColor
            else -> if (isNightTheme) Color.WHITE else 0xFF18181A.toInt()
        }
        val a = max(bgAlpha, arAlpha)

        customPath.reset()
        customPath.moveTo(dp(3f), -halfSpan)
        customPath.quadTo(pull * 1.35f, 0f, dp(3f), halfSpan)

        // Soft backing halo
        customStrokePaint.strokeWidth = dp(4.5f)
        customStrokePaint.color = withAlpha(color, a * (0.18f + 0.16f * progress))
        canvas.drawPath(customPath, customStrokePaint)

        // Crisp hairline arc
        customStrokePaint.strokeWidth = dp(2.2f)
        customStrokePaint.color = withAlpha(color, a)
        canvas.drawPath(customPath, customStrokePaint)

        // Small glowing vertex dot when activated
        if (isGestureActive) {
            customFillPaint.color = withAlpha(color, a)
            canvas.drawCircle(dp(3f) * 0.5f + pull * 0.675f, 0f, dp(3.0f), customFillPaint)
        }
    }

    /** 8. Wedge: crisp geometric solid triangle */
    private fun drawWedge(
        canvas: Canvas,
        cx: Float,
        chevW: Float,
        chevH: Float,
        bgAlpha: Float,
        arAlpha: Float,
    ) {
        val dir = if (panel.arrowsPointLeft) -1f else 1f
        val w = chevW * 1.45f
        val h = chevH * 1.15f
        customPath.reset()
        customPath.moveTo(cx + dir * w, 0f)
        customPath.lineTo(cx - dir * w, -h)
        customPath.lineTo(cx - dir * w * 0.65f, 0f)
        customPath.lineTo(cx - dir * w, h)
        customPath.close()

        val color = resolvedAccentColor
        customFillPaint.color = withAlpha(color, max(bgAlpha, arAlpha))
        canvas.drawPath(customPath, customFillPaint)
    }

    /** 9. Dot Trail: 7 cascading dots arranged as a chevron (no background) */
    private fun drawDotTrail(
        canvas: Canvas,
        cx: Float,
        chevW: Float,
        chevH: Float,
        arAlpha: Float,
        progress: Float,
    ) {
        val color = when (colorMode) {
            COLOR_CUSTOM, COLOR_WALLPAPER, COLOR_MONOCHROME -> resolvedAccentColor
            else -> if (isNightTheme) Color.WHITE else 0xFF18181A.toInt()
        }
        drawSevenDotChevron(
            canvas = canvas,
            cx = cx,
            chevW = chevW * 1.2f,
            chevH = chevH * 1.15f,
            dotRadius = dp(2.0f),
            color = color,
            alpha = arAlpha,
            progress = progress,
        )
    }

    private fun drawSevenDotChevron(
        canvas: Canvas,
        cx: Float,
        chevW: Float,
        chevH: Float,
        dotRadius: Float,
        color: Int,
        alpha: Float,
        progress: Float,
    ) {
        val dir = if (panel.arrowsPointLeft) -1f else 1f
        // 7 dots: tip (0) + 3 upper arm + 3 lower arm
        for (i in 0..3) {
            val t = i / 3f
            val x = cx + dir * (chevW * (1f - 2f * t))
            val y = chevH * t
            val stepReveal = ((progress * 1.35f) - t * 0.35f).coerceIn(0.35f, 1f)
            val r = dotRadius * (0.75f + 0.35f * stepReveal)
            customFillPaint.color = withAlpha(color, alpha * stepReveal)
            canvas.drawCircle(x, -y, r, customFillPaint)
            if (i > 0) {
                canvas.drawCircle(x, y, r, customFillPaint)
            }
        }
    }

    /** 11. Ring: progress ring that sweeps as you pull and fills solid when active */
    private fun drawRing(
        canvas: Canvas,
        cx: Float,
        radius: Float,
        chevW: Float,
        chevH: Float,
        bgAlpha: Float,
        arAlpha: Float,
        progress: Float,
    ) {
        val r = radius.coerceIn(dp(15f), dp(24f))
        val accent = resolvedAccentColor
        val ink = if (isGestureActive) resolvedOnAccentColor else accent

        // Dark backdrop inside ring
        customFillPaint.color = withAlpha(
            if (isGestureActive) accent else (if (isNightTheme) 0xFF18181C.toInt() else 0xFFF4F4F8.toInt()),
            bgAlpha * (if (isGestureActive) 0.96f else 0.78f),
        )
        canvas.drawCircle(cx, 0f, r, customFillPaint)

        // Track ring
        customStrokePaint.strokeWidth = dp(2.4f)
        customStrokePaint.color = withAlpha(accent, bgAlpha * 0.28f)
        canvas.drawCircle(cx, 0f, r - dp(1.2f), customStrokePaint)

        // Sweeping progress arc
        customRect.set(cx - r + dp(1.2f), -r + dp(1.2f), cx + r - dp(1.2f), r - dp(1.2f))
        customStrokePaint.color = withAlpha(accent, bgAlpha)
        val sweep = if (isGestureActive) 360f else (progress * 360f).coerceIn(25f, 355f)
        canvas.drawArc(customRect, -90f, sweep, false, customStrokePaint)

        // Inner chevron
        customStrokePaint.strokeWidth = dp(2.4f)
        customStrokePaint.color = withAlpha(ink, arAlpha)
        drawCenteredChevron(canvas, cx, 0f, chevW * 0.9f, chevH * 0.9f, customStrokePaint)
    }

    /** 12. Neon: multi-layer GPU-safe additive neon bloom chevron */
    private fun drawNeon(
        canvas: Canvas,
        cx: Float,
        chevW: Float,
        chevH: Float,
        arAlpha: Float,
        progress: Float,
    ) {
        val glowColor = resolvedAccentColor
        val w = chevW * 1.25f
        val h = chevH * 1.15f
        val boost = if (isGestureActive) 1.25f else (0.75f + 0.35f * progress)

        // 3 concentric soft bloom strokes (hardware-accelerated safe, zero software blur cost)
        customGlowPaint.strokeWidth = dp(12f)
        customGlowPaint.color = withAlpha(glowColor, arAlpha * 0.16f * boost)
        drawCenteredChevron(canvas, cx, 0f, w, h, customGlowPaint)

        customGlowPaint.strokeWidth = dp(7.5f)
        customGlowPaint.color = withAlpha(glowColor, arAlpha * 0.32f * boost)
        drawCenteredChevron(canvas, cx, 0f, w, h, customGlowPaint)

        customGlowPaint.strokeWidth = dp(4.2f)
        customGlowPaint.color = withAlpha(glowColor, arAlpha * 0.72f)
        drawCenteredChevron(canvas, cx, 0f, w, h, customGlowPaint)

        // Bright white-hot inner filament
        customStrokePaint.strokeWidth = dp(2.0f)
        customStrokePaint.color = withAlpha(Color.WHITE, arAlpha)
        drawCenteredChevron(canvas, cx, 0f, w, h, customStrokePaint)
    }

    /** 13. Arrow: horizontal pill with a full arrow whose shaft stretches dynamically */
    private fun drawStretchingArrow(
        canvas: Canvas,
        bgW: Float,
        halfH: Float,
        chevW: Float,
        chevH: Float,
        bgAlpha: Float,
        arAlpha: Float,
        progress: Float,
    ) {
        val pillH = max(halfH * 1.75f, dp(32f))
        val pillW = max(bgW * 1.05f, dp(42f)) + dp(10f) * progress
        val top = -pillH * 0.5f
        customRect.set(0f, top, pillW, -top)
        val corner = pillH * 0.5f

        customFillPaint.color = withAlpha(resolvedContainerColor, bgAlpha)
        canvas.drawRoundRect(customRect, corner, corner, customFillPaint)

        val dir = if (panel.arrowsPointLeft) -1f else 1f
        val cx = pillW * 0.5f
        val shaftHalf = dp(5f) + dp(5.5f) * progress
        val headW = chevW * 0.85f
        val headH = chevH * 0.80f

        customStrokePaint.strokeWidth = dp(2.3f)
        customStrokePaint.color = withAlpha(resolvedOnContainerColor, arAlpha)

        // Horizontal shaft
        canvas.drawLine(cx - dir * shaftHalf, 0f, cx + dir * shaftHalf, 0f, customStrokePaint)
        // Arrowhead at the leading tip
        val tipX = cx + dir * shaftHalf
        customPath.reset()
        customPath.moveTo(tipX - dir * headW, -headH)
        customPath.lineTo(tipX, 0f)
        customPath.lineTo(tipX - dir * headW, headH)
        canvas.drawPath(customPath, customStrokePaint)
    }

    /** 14. Pulse: expanding sonic ripple rings around an active accent core */
    private fun drawPulse(
        canvas: Canvas,
        cx: Float,
        radius: Float,
        chevW: Float,
        chevH: Float,
        bgAlpha: Float,
        arAlpha: Float,
        progress: Float,
    ) {
        val coreR = (radius * 0.72f).coerceIn(dp(12f), dp(18f))
        val accent = resolvedAccentColor

        // Outer ripple ring 1
        val ripple1R = coreR + dp(5f) + dp(7f) * progress
        customStrokePaint.strokeWidth = dp(1.5f)
        customStrokePaint.color = withAlpha(accent, bgAlpha * (0.45f - 0.15f * progress))
        canvas.drawCircle(cx, 0f, ripple1R, customStrokePaint)

        // Outer ripple ring 2 (appears as you near/pass active threshold)
        if (progress > 0.35f || isGestureActive) {
            val ripple2R = coreR + dp(10f) + dp(9f) * progress
            customStrokePaint.strokeWidth = dp(1.1f)
            customStrokePaint.color = withAlpha(accent, bgAlpha * 0.24f)
            canvas.drawCircle(cx, 0f, ripple2R, customStrokePaint)
        }

        // Solid core badge
        customFillPaint.color = withAlpha(accent, bgAlpha)
        canvas.drawCircle(cx, 0f, coreR, customFillPaint)

        customStrokePaint.strokeWidth = dp(2.3f)
        customStrokePaint.color = withAlpha(resolvedOnAccentColor, arAlpha)
        drawCenteredChevron(canvas, cx, 0f, chevW * 0.85f, chevH * 0.85f, customStrokePaint)
    }

    /** 15. Blade: dual-layer futuristic double-chevron with trailing ghost wing */
    private fun drawBlade(
        canvas: Canvas,
        cx: Float,
        chevW: Float,
        chevH: Float,
        bgAlpha: Float,
        arAlpha: Float,
        progress: Float,
    ) {
        val dir = if (panel.arrowsPointLeft) -1f else 1f
        val accent = resolvedAccentColor
        val primaryInk = when (colorMode) {
            COLOR_CUSTOM, COLOR_WALLPAPER -> accent
            COLOR_MONOCHROME -> resolvedAccentColor
            else -> accent
        }
        val gap = dp(5.5f) + dp(3.0f) * progress
        val w = chevW * 1.1f
        val h = chevH * 1.15f

        // Trailing ghost chevron
        customStrokePaint.strokeWidth = dp(2.2f)
        customStrokePaint.color = withAlpha(primaryInk, max(bgAlpha, arAlpha) * (0.38f + 0.22f * progress))
        drawCenteredChevron(canvas, cx - dir * gap, 0f, w * 0.88f, h * 0.85f, customStrokePaint)

        // Leading blade glow
        customGlowPaint.strokeWidth = dp(6.0f)
        customGlowPaint.color = withAlpha(primaryInk, arAlpha * 0.25f)
        drawCenteredChevron(canvas, cx + dir * (gap * 0.3f), 0f, w, h, customGlowPaint)

        // Leading sharp blade chevron
        customStrokePaint.strokeWidth = dp(2.8f)
        customStrokePaint.color = withAlpha(primaryInk, arAlpha)
        drawCenteredChevron(canvas, cx + dir * (gap * 0.3f), 0f, w, h, customStrokePaint)
    }
}
