/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.statusbar.pipeline.battery.ui.composable

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.android.systemui.statusbar.pipeline.battery.data.repository.BatteryRepository
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryColors
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryFrame
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryGlyph

/** Digits are round at the corners, so their box may stick out of the circle a little. */
internal const val ROUND_FIT = 1.04f

/**
 * Filled circle battery (PA / full-circle style). Charge level is a solid disk that grows from the
 * center, rather than a ring/arc.
 */
@Composable
fun FullCircleBatteryBody(
    attr: BatteryGlyph?,
    levelProvider: () -> Int?,
    showLevelProvider: () -> Boolean,
    colorsProvider: () -> BatteryColors,
    modifier: Modifier = Modifier,
    contentDescription: String = "",
) {
    val colorError = MaterialTheme.colorScheme.error
    val levelText = remember { BatteryLevelText() }

    Canvas(modifier = modifier, contentDescription = contentDescription) {
        val level = levelProvider()
        val showLevel = showLevelProvider()
        val colors = colorsProvider()

        // Same size as the body of the standard battery, which leaves room for its protection path
        val radius =
            size.minDimension / 2f *
                (BatteryFrame.innerHeight /
                    (BatteryFrame.innerHeight + 2 * BatteryFrame.protectionPathWidth))
        val center = Offset(size.width / 2, size.height / 2)
        val fillColor = circleFillColor(attr, level, colors, colorError)
        val drawFrac = if (level != null && level > 0) level / 100f else 0f

        drawCircle(colors.backgroundOnly, radius, center)
        if (drawFrac != 0f) {
            drawCircle(fillColor, radius * drawFrac, center)
        }

        if (attr is BatteryGlyph.Plus) {
            drawCircle(
                BatteryColors.DarkTheme.PowerSave.fill,
                radius,
                center,
                style = Stroke(size.height / 16f),
            )
        }

        if (attr != null) {
            inset(radius * 0.4f) {
                val attrScale = attr.scaleTo(size.width, size.height)
                val pathBounds = attr.path.getBounds()
                withTransform({
                    scale(attrScale, Offset.Zero)
                    translate(
                        (size.width - (pathBounds.width * attrScale)) / 2f,
                        (size.height - (pathBounds.height * attrScale)) / 2f,
                    )
                }) {
                    drawPath(
                        path = attr.path,
                        color = Color.Black,
                        style = Stroke(2f),
                        blendMode = BlendMode.Clear,
                    )
                    drawPath(attr.path, colors.attribution)
                }
            }
        } else if (showLevel && level != null && level < 100) {
            levelText.fit(level, size.width, size.height, maxDiagonal = radius * 2f * ROUND_FIT)
            // The disk grows from behind the level, so each part takes the color that shows on it
            levelText.draw(this, center.x, center.y, fillColor)
            clipPath(
                Path().apply { addOval(ComposeRect(center, radius * drawFrac)) }
            ) {
                levelText.draw(this, center.x, center.y, colors.glyph)
            }
        }
    }
}

internal fun circleFillColor(
    attr: BatteryGlyph?,
    level: Int?,
    colors: BatteryColors,
    colorError: Color,
): Color {
    return if (attr is BatteryGlyph.Bolt || attr is BatteryGlyph.Defend) {
        BatteryColors.DarkTheme.Charging.fill
    } else if (attr is BatteryGlyph.Plus) {
        BatteryColors.DarkTheme.PowerSave.fill
    } else if (level != null && level <= 20) {
        colorError
    } else {
        colors.attribution
    }
}

/**
 * Custom ZeroOne status-bar battery styles (6..13):
 * - 6: iOS 17/18 Capsule
 * - 7: HyperOS Pill
 * - 8: One UI 7 Capless Pill
 * - 9: Classic Portrait
 * - 10: 5-Bar Segmented Capsule
 * - 11: Thick 270° Gauge Ring
 * - 12: ZeroOne Prism Gloss Pill
 * - 13: Squircle Liquid Tank
 */
@Composable
fun ZeroOneCustomBatteryBody(
    iconStyle: Int,
    attr: BatteryGlyph?,
    levelProvider: () -> Int?,
    showLevelProvider: () -> Boolean,
    colorsProvider: () -> BatteryColors,
    contentDescription: String = "",
) {
    val colorError = MaterialTheme.colorScheme.error
    val levelText = remember { BatteryLevelText() }
    val layoutId =
        when (iconStyle) {
            BatteryRepository.ICON_STYLE_PORTRAIT ->
                BatteryMeasurePolicy.LayoutId.FrameThemed(
                    // Two digits side by side need a wider body
                    width = if (showLevelProvider()) 10.4f else 8.6f,
                    height = 13f,
                )
            BatteryRepository.ICON_STYLE_RING_GAUGE,
            BatteryRepository.ICON_STYLE_SQUIRCLE ->
                BatteryMeasurePolicy.LayoutId.FrameThemed(width = 13f, height = 13f)
            else ->
                BatteryMeasurePolicy.LayoutId.FrameThemed(width = 24f, height = 12f)
        }

    Canvas(
        modifier = Modifier.layoutId(layoutId),
        contentDescription = contentDescription,
    ) {
        val level = (levelProvider() ?: 0).coerceIn(0, 100)
        val frac = level / 100f
        val showLevel = showLevelProvider()
        val colors = colorsProvider()
        val stateFill =
            when {
                attr is BatteryGlyph.Bolt || attr is BatteryGlyph.Defend -> colors.fill
                attr is BatteryGlyph.Plus -> colors.fill
                level <= 20 -> colorError
                else -> colors.fill
            }
        // Faint under a level: the digits past the fill are drawn in the color of the icon itself
        val trackColor =
            if (showLevel) colors.attribution.copy(alpha = 0.28f) else colors.backgroundOnly

        fun drawAttrCentered(boxLeft: Float, boxTop: Float, boxW: Float, boxH: Float, tint: Color) {
            if (attr == null) return
            val padX = boxW * 0.22f
            val padY = boxH * 0.20f
            val availW = (boxW - padX * 2f).coerceAtLeast(1f)
            val availH = (boxH - padY * 2f).coerceAtLeast(1f)
            val s = attr.scaleTo(availW, availH)
            val b = attr.path.getBounds()
            withTransform({
                translate(
                    left = boxLeft + (boxW - b.width * s) / 2f - b.left * s,
                    top = boxTop + (boxH - b.height * s) / 2f - b.top * s,
                )
                scale(s, Offset.Zero)
            }) {
                drawPath(
                    path = attr.path,
                    color = Color.Black,
                    style = Stroke(1.6f),
                    blendMode = BlendMode.Clear,
                )
                drawPath(attr.path, tint)
            }
        }

        fun drawDualContrastLevel(
            boxLeft: Float,
            boxTop: Float,
            boxW: Float,
            boxH: Float,
            fillClipLeft: Float,
            fillClipTop: Float,
            fillClipRight: Float,
            fillClipBottom: Float,
            maxWidth: Float,
            maxHeight: Float = boxH * LEVEL_HEIGHT,
            condense: Float = 1f,
        ) {
            levelText.fit(level, maxWidth, maxHeight, condense = condense)
            val cx = boxLeft + boxW / 2f
            val cy = boxTop + boxH / 2f
            levelText.draw(this, cx, cy, colors.attribution)
            if (fillClipRight > fillClipLeft && fillClipBottom > fillClipTop) {
                clipRect(fillClipLeft, fillClipTop, fillClipRight, fillClipBottom) {
                    levelText.draw(this, cx, cy, colors.glyph)
                }
            }
        }

        when (iconStyle) {
            BatteryRepository.ICON_STYLE_IOS -> {
                // Sleek iOS 17/18 horizontal capsule + subtle terminal nub
                val stroke = (size.height * 0.085f).coerceAtLeast(1f)
                val capGap = size.width * 0.035f
                val capW = size.width * 0.07f
                val bodyW = size.width - capW - capGap
                val bodyH = size.height
                val cr = bodyH * 0.30f

                // Outer translucent shell + subtle crisp border
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cr, cr),
                )
                drawRoundRect(
                    color = colors.attribution.copy(alpha = 0.42f),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(bodyW - stroke, bodyH - stroke),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(stroke),
                )
                // Right terminal nub
                val capH = bodyH * 0.36f
                drawRoundRect(
                    color = colors.attribution.copy(alpha = if (level >= 100) 0.92f else 0.48f),
                    topLeft = Offset(bodyW + capGap, (bodyH - capH) / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(capW / 2f, capW / 2f),
                )
                // Inset fill
                val pad = stroke * 1.45f
                val innerW = (bodyW - pad * 2f).coerceAtLeast(0f)
                val innerH = (bodyH - pad * 2f).coerceAtLeast(0f)
                val fillW = innerW * frac
                if (fillW > 0.5f) {
                    clipRect(pad, pad, pad + fillW, pad + innerH) {
                        drawRoundRect(
                            color = stateFill,
                            topLeft = Offset(pad, pad),
                            size = Size(innerW, innerH),
                            cornerRadius = CornerRadius((cr - pad).coerceAtLeast(1f)),
                        )
                    }
                }
                if (showLevel) {
                    drawDualContrastLevel(
                        0f, 0f, bodyW, bodyH,
                        pad, pad, pad + fillW, pad + innerH,
                        maxWidth = bodyW - pad * 3f,
                    )
                } else if (attr != null) {
                    drawAttrCentered(0f, 0f, bodyW, bodyH, colors.attribution)
                }
            }

            BatteryRepository.ICON_STYLE_HYPEROS -> {
                // HyperOS thick full-pill body + crisp border + small rounded cap
                val stroke = (size.height * 0.105f).coerceAtLeast(1.1f)
                val capGap = size.width * 0.03f
                val capW = size.width * 0.065f
                val bodyW = size.width - capW - capGap
                val bodyH = size.height
                val cr = bodyH * 0.44f

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cr, cr),
                )
                val fillW = bodyW * frac
                if (fillW > 0.5f) {
                    clipRect(0f, 0f, fillW, bodyH) {
                        drawRoundRect(
                            color = stateFill,
                            topLeft = Offset.Zero,
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(cr, cr),
                        )
                    }
                }
                drawRoundRect(
                    color = colors.attribution.copy(alpha = 0.72f),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(bodyW - stroke, bodyH - stroke),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(stroke),
                )
                val capH = bodyH * 0.38f
                drawRoundRect(
                    color = colors.attribution.copy(alpha = 0.72f),
                    topLeft = Offset(bodyW + capGap, (bodyH - capH) / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(capW / 2f, capW / 2f),
                )
                if (showLevel) {
                    drawDualContrastLevel(
                        0f, 0f, bodyW, bodyH,
                        0f, 0f, fillW, bodyH,
                        maxWidth = bodyW - stroke * 4f,
                    )
                } else if (attr != null) {
                    drawAttrCentered(0f, 0f, bodyW, bodyH, colors.attribution)
                }
            }

            BatteryRepository.ICON_STYLE_ONEUI -> {
                // One UI 7 bold capless full-stadium pill
                val bodyW = size.width
                val bodyH = size.height
                val cr = bodyH / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cr, cr),
                )
                val fillW = bodyW * frac
                if (fillW > 0.5f) {
                    clipRect(0f, 0f, fillW, bodyH) {
                        drawRoundRect(
                            color = stateFill,
                            topLeft = Offset.Zero,
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(cr, cr),
                        )
                    }
                }
                if (showLevel) {
                    drawDualContrastLevel(
                        0f, 0f, bodyW, bodyH,
                        0f, 0f, fillW, bodyH,
                        maxWidth = bodyW - cr,
                    )
                } else if (attr != null) {
                    drawAttrCentered(0f, 0f, bodyW, bodyH, colors.attribution)
                }
            }

            BatteryRepository.ICON_STYLE_PORTRAIT -> {
                // Classic upright vertical battery with top terminal cap
                val capH = size.height * 0.10f
                val capW = size.width * 0.44f
                val capGap = size.height * 0.03f
                val bodyTop = capH + capGap
                val bodyH = size.height - bodyTop
                val bodyW = size.width
                val cr = bodyW * 0.22f
                val levelInside = attr == null && showLevel && level < 100
                val stroke = (bodyW * if (levelInside) 0.07f else 0.11f).coerceAtLeast(1f)

                // Top cap
                drawRoundRect(
                    color = colors.attribution.copy(alpha = if (level >= 100) 0.95f else 0.55f),
                    topLeft = Offset((bodyW - capW) / 2f, 0f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(capH / 2f, capH / 2f),
                )
                // Body shell
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, bodyTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cr, cr),
                )
                val fillH = bodyH * frac
                val fillTop = bodyTop + (bodyH - fillH)
                if (fillH > 0.5f) {
                    clipRect(0f, fillTop, bodyW, bodyTop + bodyH) {
                        drawRoundRect(
                            color = stateFill,
                            topLeft = Offset(0f, bodyTop),
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(cr, cr),
                        )
                    }
                }
                drawRoundRect(
                    color = colors.attribution.copy(alpha = 0.55f),
                    topLeft = Offset(stroke / 2f, bodyTop + stroke / 2f),
                    size = Size(bodyW - stroke, bodyH - stroke),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(stroke),
                )
                if (attr != null) {
                    drawAttrCentered(0f, bodyTop, bodyW, bodyH, colors.attribution)
                } else if (levelInside) {
                    drawDualContrastLevel(
                        0f, bodyTop, bodyW, bodyH,
                        0f, fillTop, bodyW, bodyTop + bodyH,
                        maxWidth = bodyW - stroke * 3f,
                        condense = 0.88f,
                    )
                }
            }

            BatteryRepository.ICON_STYLE_SEGMENTS -> {
                // 5 crisp vertical segments inside rounded minimalist shell
                val stroke = (size.height * 0.09f).coerceAtLeast(1f)
                val capGap = size.width * 0.03f
                val capW = size.width * 0.065f
                val bodyW = size.width - capW - capGap
                val bodyH = size.height
                val cr = bodyH * 0.26f
                val activeColor = circleFillColor(attr, level, colors, colorError)

                drawRoundRect(
                    color = colors.attribution.copy(alpha = 0.55f),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(bodyW - stroke, bodyH - stroke),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(stroke),
                )
                val capH = bodyH * 0.36f
                drawRoundRect(
                    color = colors.attribution.copy(alpha = 0.55f),
                    topLeft = Offset(bodyW + capGap, (bodyH - capH) / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(capW / 2f, capW / 2f),
                )
                val padX = stroke * 1.9f
                val padY = stroke * 1.8f
                val segCount = 5
                val segGap = size.width * 0.035f
                val totalSegW = bodyW - padX * 2f - segGap * (segCount - 1)
                val segW = (totalSegW / segCount).coerceAtLeast(1f)
                val segH = (bodyH - padY * 2f).coerceAtLeast(1f)
                val segCr = (segW * 0.38f).coerceAtLeast(0.8f)
                val levelInside = attr == null && showLevel
                // The segments step back behind a level
                val segAlpha = if (levelInside) 0.45f else 1f

                for (i in 0 until segCount) {
                    val segStartPct = i * 20f
                    val segFill = ((level - segStartPct) / 20f).coerceIn(0f, 1f)
                    val sx = padX + i * (segW + segGap)
                    drawRoundRect(
                        color =
                            colors.backgroundOnly.copy(
                                alpha = colors.backgroundOnly.alpha * segAlpha
                            ),
                        topLeft = Offset(sx, padY),
                        size = Size(segW, segH),
                        cornerRadius = CornerRadius(segCr, segCr),
                    )
                    if (segFill > 0.05f) {
                        drawRoundRect(
                            color =
                                activeColor.copy(
                                    alpha = (0.35f + 0.65f * segFill).coerceIn(0f, 1f) * segAlpha
                                ),
                            topLeft = Offset(sx, padY),
                            size = Size(segW, segH),
                            cornerRadius = CornerRadius(segCr, segCr),
                        )
                    }
                }
                if (attr != null) {
                    drawAttrCentered(0f, 0f, bodyW, bodyH, colors.attribution)
                } else if (levelInside) {
                    levelText.fit(level, bodyW - stroke * 4f, bodyH * LEVEL_HEIGHT)
                    levelText.clearRim(this, bodyW / 2f, bodyH / 2f, stroke)
                    levelText.draw(this, bodyW / 2f, bodyH / 2f, colors.attribution)
                }
            }

            BatteryRepository.ICON_STYLE_RING_GAUGE -> {
                // Thick 270-degree open speedometer gauge with rounded stroke caps
                val levelInside = attr == null && showLevel && level < 100
                val stroke = size.height / if (levelInside) 9f else 5.2f
                val radius = size.minDimension / 2f - stroke / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                val arcTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                val activeColor = circleFillColor(attr, level, colors, colorError)

                drawArc(
                    color = colors.backgroundOnly,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                if (level > 0) {
                    drawArc(
                        color = activeColor,
                        startAngle = 135f,
                        sweepAngle = 270f * frac,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                if (attr != null) {
                    drawAttrCentered(0f, 0f, size.width, size.height, colors.attribution)
                } else if (levelInside) {
                    val inner = (radius - stroke / 2f) * 2f
                    levelText.fit(level, inner, inner, maxDiagonal = inner * ROUND_FIT)
                    levelText.draw(this, center.x, center.y, colors.attribution)
                }
            }

            BatteryRepository.ICON_STYLE_PRISM -> {
                // ZeroOne Prism capsule: crisp glass outline, glossy vertical-gradient fill, leading highlight
                val stroke = (size.height * 0.085f).coerceAtLeast(1f)
                val capGap = size.width * 0.03f
                val capW = size.width * 0.06f
                val bodyW = size.width - capW - capGap
                val bodyH = size.height
                val cr = bodyH * 0.48f

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cr, cr),
                )
                val fillW = bodyW * frac
                if (fillW > 0.5f) {
                    clipRect(0f, 0f, fillW, bodyH) {
                        drawRoundRect(
                            brush =
                                Brush.verticalGradient(
                                    listOf(stateFill, stateFill.copy(alpha = 0.78f))
                                ),
                            topLeft = Offset.Zero,
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(cr, cr),
                        )
                    }
                }
                drawRoundRect(
                    brush =
                        Brush.verticalGradient(
                            listOf(
                                colors.attribution.copy(alpha = 0.72f),
                                colors.attribution.copy(alpha = 0.22f),
                            )
                        ),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(bodyW - stroke, bodyH - stroke),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(stroke),
                )
                val capH = bodyH * 0.34f
                drawRoundRect(
                    color = colors.attribution.copy(alpha = 0.65f),
                    topLeft = Offset(bodyW + capGap, (bodyH - capH) / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(capW / 2f, capW / 2f),
                )
                if (showLevel) {
                    drawDualContrastLevel(
                        0f, 0f, bodyW, bodyH,
                        0f, 0f, fillW, bodyH,
                        maxWidth = bodyW - stroke * 4f,
                    )
                } else if (attr != null) {
                    drawAttrCentered(0f, 0f, bodyW, bodyH, colors.attribution)
                }
            }

            BatteryRepository.ICON_STYLE_SQUIRCLE -> {
                // Rounded squircle liquid tank filling bottom-to-top
                val levelInside = attr == null && showLevel && level < 100
                val stroke = (size.height * if (levelInside) 0.07f else 0.10f).coerceAtLeast(1f)
                val cr = size.minDimension * 0.30f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(cr, cr),
                )
                val fillH = size.height * frac
                val fillTop = size.height - fillH
                if (fillH > 0.5f) {
                    clipRect(0f, fillTop, size.width, size.height) {
                        drawRoundRect(
                            color = stateFill,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(cr, cr),
                        )
                    }
                }
                drawRoundRect(
                    color = colors.attribution.copy(alpha = 0.60f),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(stroke),
                )
                if (attr != null) {
                    drawAttrCentered(0f, 0f, size.width, size.height, colors.attribution)
                } else if (levelInside) {
                    drawDualContrastLevel(
                        0f, 0f, size.width, size.height,
                        0f, fillTop, size.width, size.height,
                        maxWidth = size.width - stroke * 3.4f,
                    )
                }
            }
        }
    }
}

/**
 * Attribution glyph drawn beside the percentage when the battery style is text-only.
 * Hidden from accessibility so it is not announced separately from the percentage.
 */
@Composable
fun TextModeAttributionGlyph(
    attr: BatteryGlyph,
    color: () -> Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.clearAndSetSemantics {}) {
        val s = attr.scaleTo(size.width, size.height)
        scale(s, pivot = Offset.Zero) { drawPath(attr.path, color()) }
    }
}

/**
 * Charging, power-save, and critical fills stay visible when a chip asks to match icon tint.
 * Matched by fill color so an accent-tinted frame with a state fill is included.
 */
internal fun BatteryColors.hasStateFill(): Boolean =
    fill == BatteryColors.DarkTheme.Charging.fill ||
        fill == BatteryColors.DarkTheme.PowerSave.fill ||
        fill == BatteryColors.DarkTheme.Error.fill
