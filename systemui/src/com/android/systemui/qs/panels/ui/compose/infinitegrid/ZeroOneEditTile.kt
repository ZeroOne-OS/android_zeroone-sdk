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

@file:OptIn(ExperimentalFoundationApi::class)

package com.android.systemui.qs.panels.ui.compose.infinitegrid

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.android.compose.modifiers.noOpScrollable
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.ActiveTileCornerRadius
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.InactiveTileCornerRadius

@Composable
private fun editModeBottomGestureInsets(): WindowInsets {
    return WindowInsets.navigationBars.union(WindowInsets.mandatorySystemGestures)
}

/** Occupies the home-handle inset without consuming the swipe, so STL can take it to Home. */
@Composable
internal fun PassThroughBottomGestureZone(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsBottomHeight(editModeBottomGestureInsets())
            .noOpScrollable(orientation = Orientation.Vertical)
    )
}

@Composable
internal fun editTileShape(shapeMode: Int, cornerRadius: Dp): RoundedCornerShape {
    val radius =
        when (shapeMode) {
            1,
            3 -> InactiveTileCornerRadius // Circle-ish / circle
            2 -> ActiveTileCornerRadius // Rounded square
            else -> cornerRadius
        }
    return RoundedCornerShape(radius)
}
