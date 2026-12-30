/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.systemui.brightness.ui.compose

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.android.compose.settings.rememberSystemIntSetting
import com.android.systemui.brightness.ui.compose.InternalDimensions.SliderTrackRoundedCorner
import com.android.systemui.brightness.ui.compose.InternalDimensions.ThumbTrackGapSize
import com.android.systemui.qs.ui.compose.qsGradientBrush
import com.android.systemui.qs.ui.compose.qsGradientMidColor
import com.android.systemui.qs.ui.compose.rememberQsGradientColors

/**
 * Reads and observes [Settings.System.QS_BRIGHTNESS_SLIDER_SHAPE]:
 * - 0 = default
 * - 1 = circle
 * - 2 = rounded square
 * - 3 = square
 */
@Composable
fun rememberSliderShapeMode(): Int {
    return rememberSystemIntSetting(Settings.System.QS_BRIGHTNESS_SLIDER_SHAPE, 0)
}

/** Track corner radius for the current QS slider shape mode. */
fun qsSliderTrackCornerSize(shapeMode: Int): Dp =
    when (shapeMode) {
        1 -> 24.dp /* Circle */
        2 -> 12.dp /* Rounded Square */
        3 -> 0.dp /* Square */
        else -> InternalDimensions.SliderTrackRoundedCorner
    }

/** Side-button shape for the current QS slider shape mode. */
fun qsSliderButtonShape(shapeMode: Int): Shape =
    when (shapeMode) {
        1 -> CircleShape
        2 -> RoundedCornerShape(12.dp)
        3 -> RoundedCornerShape(0.dp)
        else -> CircleShape
    }

/**
 * Reads and observes [Settings.System.QS_SLIDER_THICKNESS]:
 * - 0 = normal (default 40dp track)
 * - 1 = thin (28dp track)
 * - 2 = thick (52dp track)
 */
@Composable
fun rememberQsSliderThickness(): Int {
    return rememberSystemIntSetting(Settings.System.QS_SLIDER_THICKNESS, 0)
}

/**
 * Reads and observes [Settings.System.QS_SLIDER_THUMB_SHAPE]:
 * - 0 = bar (default vertical handle)
 * - 1 = circle
 * - 2 = pill (wide rounded handle)
 * - 3 = hidden (seamless track)
 */
@Composable
fun rememberQsSliderThumbShape(): Int {
    return rememberSystemIntSetting(Settings.System.QS_SLIDER_THUMB_SHAPE, 0)
}

fun qsSliderTrackHeight(thicknessMode: Int, defaultHeight: Dp): Dp =
    when (thicknessMode) {
        1 -> 28.dp
        2 -> 52.dp
        else -> defaultHeight
    }

fun qsSliderThumbHeight(thicknessMode: Int, defaultHeight: Dp): Dp =
    when (thicknessMode) {
        1 -> 38.dp
        2 -> 60.dp
        else -> defaultHeight
    }

fun qsSliderIconSize(thicknessMode: Int, defaultSize: Dp): Dp =
    when (thicknessMode) {
        1 -> 18.dp
        2 -> 28.dp
        else -> defaultSize
    }

fun qsSliderThumbGap(thumbShape: Int): Dp =
    when (thumbShape) {
        3 -> 0.dp
        1 -> 4.dp
        else -> InternalDimensions.ThumbTrackGapSize
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QsSliderThumb(
    thumbShape: Int,
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
    colors: SliderColors,
    trackHeight: Dp,
    thumbWidth: Dp,
    thumbHeight: Dp,
) {
    when (thumbShape) {
        3 -> Spacer(modifier = Modifier.size(0.dp))
        1 -> {
            val circleSize = (trackHeight * 0.65f).coerceIn(20.dp, 30.dp)
            val fill = if (enabled) colors.thumbColor else colors.disabledThumbColor
            Box(
                modifier =
                    Modifier.size(circleSize)
                        .background(fill, CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape)
            )
        }
        2 -> {
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                enabled = enabled,
                thumbSize = DpSize(10.dp, (trackHeight + 6.dp).coerceAtLeast(34.dp)),
                colors = colors,
            )
        }
        else -> {
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                enabled = enabled,
                thumbSize = DpSize(thumbWidth, thumbHeight),
                colors = colors,
            )
        }
    }
}

@Composable
private fun rememberQsBrightnessGradientEnabled(): Boolean {
    return rememberSystemIntSetting(Settings.System.QS_BRIGHTNESS_GRADIENT_ENABLED, 1) == 1
}

@Composable
internal fun brightnessGradient(): BrightnessGradient? {
    val gradientEnabled = rememberQsBrightnessGradientEnabled()
    val resolved = rememberQsGradientColors()
    val startOpaque = resolved.start.copy(alpha = 1f)
    val endOpaque = resolved.end.copy(alpha = 1f)
    val brush = remember(startOpaque, endOpaque) { qsGradientBrush(startOpaque, endOpaque) }
    val gradient =
        remember(brush, startOpaque, endOpaque) {
            BrightnessGradient(brush = brush, startColor = startOpaque, endColor = endOpaque)
        }
    return gradient.takeIf { gradientEnabled }
}

internal data class BrightnessGradient(
    val brush: Brush,
    val startColor: Color,
    val endColor: Color,
) {
    val mid: Color
        get() = qsGradientMidColor(startColor, endColor)
}
