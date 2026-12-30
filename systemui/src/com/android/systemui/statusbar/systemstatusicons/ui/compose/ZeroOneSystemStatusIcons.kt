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

package com.android.systemui.statusbar.systemstatusicons.ui.compose

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import com.android.internal.statusbar.StatusBarIcon
import com.android.systemui.statusbar.shared.ui.compose.StatusBarIcon
import com.android.systemui.statusbar.systemstatusicons.ui.viewmodel.SystemStatusIconViewModel

@Composable
internal fun BluetoothIcon(
    viewModel: SystemStatusIconViewModel.Bluetooth,
    modifier: Modifier = Modifier,
) {
    val icon = viewModel.icon ?: return
    val iconHeight = dimensionResource(viewModel.iconSpecs.heightRes)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StatusBarIcon(icon = icon, iconHeightDp = iconHeight, trimSides = true)
        viewModel.batteryIcon?.let {
            StatusBarIcon(
                icon = it,
                modifier = Modifier.padding(start = 2.dp),
                iconHeightDp = iconHeight,
                tint =
                    if (viewModel.isBatteryLow) MaterialTheme.colorScheme.error
                    else LocalContentColor.current,
            )
        }
    }
}
