/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.systemui.volume.dialog.sliders.ui.compose

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.android.compose.settings.rememberSystemIntSetting
import com.android.systemui.qs.ui.compose.qsGradientBrush
import com.android.systemui.qs.ui.compose.qsGradientMidColor
import com.android.systemui.qs.ui.compose.rememberQsGradientColors

@Composable
fun rememberVolumeSliderGradient(isVertical: Boolean = false): VolumeSliderGradient? {
    val gradientEnabled = rememberQsVolumeGradientEnabled()
    val resolved = rememberQsGradientColors()
    val startOpaque = resolved.start.copy(alpha = 1f)
    val endOpaque = resolved.end.copy(alpha = 1f)
    val brush =
        remember(startOpaque, endOpaque, isVertical) {
            qsGradientBrush(startOpaque, endOpaque, isVertical)
        }
    val gradient =
        remember(brush, startOpaque, endOpaque) {
            VolumeSliderGradient(brush = brush, startColor = startOpaque, endColor = endOpaque)
        }
    return gradient.takeIf { gradientEnabled }
}

data class VolumeSliderGradient(
    val brush: Brush,
    val startColor: Color,
    val endColor: Color,
) {
    val mid: Color
        get() = qsGradientMidColor(startColor, endColor)
}

@Composable
private fun rememberQsVolumeGradientEnabled(): Boolean {
    return rememberSystemIntSetting(Settings.System.QS_VOLUME_GRADIENT_ENABLED, 1) == 1
}
