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

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.android.compose.settings.rememberSecureIntSetting
import com.android.compose.settings.rememberSecureStringSetting
import com.android.compose.settings.rememberSystemIntSetting

/** [Settings.Secure] key selecting card tiles (0) or classic circular tiles (1). */
private const val QS_PANEL_STYLE = "qs_panel_style"

/** [Settings.Secure] key hiding the label underneath classic circular tiles. */
private const val QS_TILE_LABEL_HIDE = "qs_tile_label_hide"

/** [Settings.Secure] key naming the [QSTileIconShapes] shape used by classic tiles. */
private const val QS_TILE_ICON_SHAPE = "qs_tile_icon_shape"

/** [Settings.Secure] key selecting the tile toggle animation style (0 = off). */
private const val QS_TILE_ANIMATION_STYLE = "qs_tile_animation_style"

/**
 * Reads and observes [Settings.System.QS_TILE_SHAPE], which lets the user customize the shape of
 * QS tiles:
 * - 0 = default (state-based rounded corners)
 * - 1 = circle-ish (large corner radius)
 * - 2 = rounded square (active corner radius)
 * - 3 = full circle (icon-only tiles only)
 */
@Composable
fun rememberTileShapeMode(): Int {
    return rememberSystemIntSetting(Settings.System.QS_TILE_SHAPE, 0)
}

/**
 * Reads and observes [Settings.Secure] `qs_panel_style`, which switches quick settings between the
 * default card tiles (0) and classic circular tiles (1).
 */
@Composable
fun rememberQSPanelStyle(): Boolean {
    return rememberSecureIntSetting(QS_PANEL_STYLE, 0) != 0
}

/**
 * Reads and observes [Settings.Secure] `qs_tile_label_hide`, which drops the label underneath
 * classic circular tiles so they render as bare icons.
 */
@Composable
fun rememberQSTileLabelHide(): Boolean {
    return rememberSecureIntSetting(QS_TILE_LABEL_HIDE, 0) != 0
}

/**
 * Reads and observes [Settings.Secure] `qs_tile_icon_shape`, naming the [QSTileIconShapes] shape
 * that classic tiles clip their icon badge to. Unknown values fall back to the default shape.
 */
@Composable
fun rememberQSTileIconShapeKey(): String {
    return rememberSecureStringSetting(QS_TILE_ICON_SHAPE)?.takeIf {
        QSTileIconShapes.isKnownKey(it)
    } ?: QSTileIconShapes.DEFAULT_KEY
}

/**
 * Reads and observes [Settings.Secure] `qs_tile_animation_style`, which selects the animation
 * played when a quick settings tile toggles between active and inactive.
 */
@Composable
fun rememberQSTileAnimationStyle(): Int {
    return rememberSecureIntSetting(QS_TILE_ANIMATION_STYLE, 0)
}

@Composable
fun rememberQsGradientEnabled(): Boolean {
    return rememberSystemIntSetting(Settings.System.QS_TILE_GRADIENT_ENABLED, 1) == 1
}
