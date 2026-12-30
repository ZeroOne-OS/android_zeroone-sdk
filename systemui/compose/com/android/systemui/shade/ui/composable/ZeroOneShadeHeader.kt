/*
 * Copyright (C) 2023 The Android Open Source Project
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
 *
 */

package com.android.systemui.shade.ui.composable

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.compose.animation.scene.ContentScope
import com.android.systemui.common.ui.compose.windowinsets.LocalScreenCornerRadius
import com.android.systemui.scene.shared.model.Scenes
import com.android.systemui.shade.ui.viewmodel.ShadeHeaderViewModel

/** Visual scale of the clock on the expanded combined-shade quick settings header. */
internal const val ExpandedClockScale = 2.57f

/**
 * Idle window x of the shade clock. The collapsed and expanded copies are different compositions,
 * and only one is placed, but their idle x matches.
 */
internal var shadeClockIdleWindowX = Float.NaN

/**
 * Observes double-taps on shade headers without consuming the gesture, so clock/chip clicks still
 * work. Used for both single-shade and dual-shade compose headers.
 *
 * Child clickables consume the pointer on the Main pass. Treating that as cancellation drops taps
 * on dual-shade chips, so this tracks the pointer on the Initial pass and ignores consumption.
 */
internal fun Modifier.shadeHeaderDoubleTapToSleep(viewModel: ShadeHeaderViewModel): Modifier {
    return pointerInput(viewModel) {
        var lastUpUptime = 0L
        var lastUpPosition = Offset.Zero
        val touchSlop = viewConfiguration.touchSlop
        val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
        val doubleTapMinTime = viewConfiguration.doubleTapMinTimeMillis
        // ViewConfiguration uses 100dp between the two taps.
        val doubleTapSlop = 100.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val pointerId = down.id
            val downPosition = down.position
            val sinceLastUp = down.uptimeMillis - lastUpUptime
            val isSecondTap =
                lastUpUptime != 0L &&
                    sinceLastUp in doubleTapMinTime..doubleTapTimeout &&
                    (downPosition - lastUpPosition).getDistance() <= doubleTapSlop
            var exceededSlop = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!exceededSlop && (change.position - downPosition).getDistance() > touchSlop) {
                    exceededSlop = true
                }
                if (!change.pressed) {
                    if (!exceededSlop && isSecondTap) {
                        viewModel.onHeaderDoubleTapped()
                        lastUpUptime = 0L
                    } else if (!exceededSlop) {
                        lastUpUptime = change.uptimeMillis
                        lastUpPosition = change.position
                    } else {
                        lastUpUptime = 0L
                    }
                    break
                }
            }
        }
    }
}

/** The margin at the sides of the shade content. */
internal val ShadeHorizontalPadding = 16.dp

/** Horizontal inset used by overlay shade headers so they clear rounded panel corners. */
@Composable
@ReadOnlyComposable
internal fun overlayHeaderHorizontalPadding(): Dp =
    maxOf(
        LocalScreenCornerRadius.current / 2f,
        ShadeHorizontalPadding,
        OverlayShade.Dimensions.PanelPaddingHorizontal,
    )

/** Compact carrier group row for the Dual Shade Quick Settings utility header. */
@Composable
fun QuickSettingsCarrierGroup(
    viewModel: ShadeHeaderViewModel,
    modifier: Modifier = Modifier,
) {
    ShadeCarrierGroup(viewModel = viewModel, modifier = modifier)
}

/**
 * Keeps a header element on the window x it has while shade and quick settings are idle.
 *
 * The clock is already held there. The date and the carrier are separate elements, so they were
 * still placed on the lookahead x and slid away from the clock (and, for the carrier, over the
 * last digit). The shift is a few pixels and depends on the time and on interruption rounding.
 */
@Composable
internal fun ContentScope.holdIdleWindowX(): Modifier {
    var idleX by remember { mutableFloatStateOf(Float.NaN) }
    var correctionX by remember { mutableFloatStateOf(0f) }
    val maxDriftPx = with(LocalDensity.current) { 24.dp.toPx() }
    return Modifier.onGloballyPositioned { coordinates ->
            val x = coordinates.positionInWindow().x
            val pinning =
                layoutState.isTransitioningBetween(Scenes.Shade, Scenes.QuickSettings)
            if (!pinning) {
                idleX = x
                if (correctionX != 0f) correctionX = 0f
            } else if (!idleX.isNaN()) {
                val drift = idleX - x
                val next = if (drift in -maxDriftPx..maxDriftPx) drift else 0f
                if (next != correctionX) correctionX = next
            }
        }
        .graphicsLayer {
            // Layout-pixel shift, so a parent clock scale does not multiply it. This layer must
            // not clip glyphs that draw outside the layout box.
            clip = false
            translationX = correctionX
        }
}

/**
 * Measures the clock at its intrinsic size.
 *
 * Scene transitions measure this shared element with [Constraints.fixed] interpolated between the
 * collapsed and expanded headers. A width that is a pixel or a glyph short of the current time
 * drops the last digit, and the quick settings scale makes the cut obvious.
 */
internal fun Modifier.clockIntrinsicWidth(): Modifier =
    layout { measurable, constraints ->
        val placeable =
            measurable.measure(
                constraints.copy(
                    minWidth = 0,
                    maxWidth = Constraints.Infinity,
                    minHeight = 0,
                    maxHeight = Constraints.Infinity,
                )
            )
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
