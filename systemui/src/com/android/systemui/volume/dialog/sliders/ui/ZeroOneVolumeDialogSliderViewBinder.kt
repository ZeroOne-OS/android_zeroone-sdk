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

package com.android.systemui.volume.dialog.sliders.ui

import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.settings.rememberSecureIntSetting
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSliderViewModel
import com.android.systemui.volume.dialog.ui.compose.VolumePercentage
import com.android.systemui.volume.dialog.ui.compose.rememberVolumePercentageEnabled
import kotlin.math.roundToInt

/** Shows the volume next to [slider] and not on it, where the thumb would cross the text. */
@Composable
internal fun WithVolumePercentage(
    viewModel: VolumeDialogSliderViewModel,
    isVolumeDialogVertical: Boolean,
    slider: @Composable (Modifier) -> Unit,
) {
    if (!rememberVolumePercentageEnabled()) {
        slider(Modifier)
        return
    }

    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val percentage: @Composable (Modifier) -> Unit = { modifier ->
        state?.let {
            VolumePercentage(
                level = it.value.roundToInt(),
                min = it.valueRange.start.roundToInt(),
                max = it.valueRange.endInclusive.roundToInt(),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = modifier,
            )
        }
    }
    if (isVolumeDialogVertical) {
        Column {
            percentage(Modifier.fillMaxWidth().padding(bottom = 4.dp))
            slider(Modifier.fillMaxWidth().weight(1f))
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            slider(Modifier.fillMaxHeight().weight(1f))
            percentage(Modifier.width(48.dp))
        }
    }
}

@Composable
internal fun rememberVolumeHapticsEnabled(): Boolean {
    return rememberSecureIntSetting(Settings.Secure.VOLUME_DIALOG_HAPTIC_FEEDBACK, 1) != 0
}
