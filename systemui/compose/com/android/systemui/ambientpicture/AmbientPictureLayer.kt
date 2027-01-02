/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.ambientpicture

import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * The place of the picture on the always-on display. It has to be over the scrim of the scene
 * container, which is black then, and below the scenes with the clock and the notifications.
 */
@Composable
fun AmbientPictureLayer(modifier: Modifier = Modifier) {
    AndroidView(
        factory = { context -> FrameLayout(context).also(AmbientPictureStage::setContainer) },
        modifier = modifier,
        onRelease = AmbientPictureStage::releaseContainer,
    )
}
