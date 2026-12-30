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

package com.android.systemui.shade.ui.composable

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.android.systemui.qs.ui.compose.qsGradientBrush
import com.android.systemui.qs.ui.compose.rememberContrastColorOn
import com.android.systemui.qs.ui.compose.rememberQsGradientColors
import com.android.systemui.qs.ui.compose.rememberQsSystemBoolSetting

/** Colors and optional gradient used to paint a [ShadeHighlightChip]. */
data class ResolvedChipHighlight(
    val backgroundColor: Color,
    val foregroundColor: Color,
    val hoverBackgroundColor: Color,
    val backgroundBrush: Brush? = null,
)

/**
 * Resolves the dual-shade Quick Settings status-chip (signal + battery) colors. When
 * [Settings.System.QS_CHIP_GRADIENT_ENABLED] is on and [highlight] is the active Strong chip,
 * uses the same gradient start/end as tiles and sliders.
 */
@Composable
fun rememberResolvedQsStatusChipHighlight(highlight: ChipHighlightModel): ResolvedChipHighlight {
    val gradientEnabled =
        rememberQsSystemBoolSetting(Settings.System.QS_CHIP_GRADIENT_ENABLED, defaultValue = true)
    val gradientColors = rememberQsGradientColors()
    val contrast = rememberContrastColorOn(gradientColors.mid)
    val brush =
        remember(gradientColors.start, gradientColors.end) {
            qsGradientBrush(gradientColors.start, gradientColors.end)
        }
    val useGradient = gradientEnabled && highlight == ChipHighlightModel.Strong
    return if (useGradient) {
        ResolvedChipHighlight(
            backgroundColor = gradientColors.mid,
            foregroundColor = contrast,
            hoverBackgroundColor =
                gradientColors.mid.copy(alpha = ChipHighlightModel.Companion.Alpha.DEFAULT_HOVER),
            backgroundBrush = brush,
        )
    } else {
        ResolvedChipHighlight(
            backgroundColor = highlight.backgroundColor,
            foregroundColor = highlight.foregroundColor,
            hoverBackgroundColor = highlight.hoverBackgroundColor,
        )
    }
}
