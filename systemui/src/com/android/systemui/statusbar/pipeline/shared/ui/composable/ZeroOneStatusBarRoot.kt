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

package com.android.systemui.statusbar.pipeline.shared.ui.composable

import android.content.Context
import android.graphics.Rect
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.modifiers.padding
import com.android.compose.settings.rememberSystemIntSetting
import com.android.systemui.clock.ui.composable.Clock
import com.android.systemui.clock.ui.viewmodel.ClockViewModel
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.res.R
import com.android.systemui.statusbar.layout.ui.viewmodel.StatusBarBoundsViewModel
import com.android.systemui.statusbar.phone.PhoneStatusBarView
import com.android.systemui.statusbar.pipeline.shared.domain.model.ClockPosition
import com.android.systemui.statusbar.pipeline.shared.ui.model.VisibilityModel
import com.android.systemui.statusbar.pipeline.shared.ui.viewmodel.HomeStatusBarViewModel
import com.android.systemui.statusbar.policy.Clock
import com.android.systemui.statusbar.policy.NetworkSpeedController
import com.android.systemui.statusbar.policy.networkspeed.NetworkSpeedStatusBarIcon
import com.android.wm.shell.shared.bubbles.ContextUtils.isRtl
import org.zeroone.support.speed.SpeedSide

/** The network speed beside the clock, for those who want it there. Takes no room otherwise. */
@Composable
internal fun StartSideNetworkSpeed(
    controller: NetworkSpeedController,
    statusBarViewModel: HomeStatusBarViewModel,
    modifier: Modifier = Modifier,
) {
    val systemInfo by statusBarViewModel.systemInfoCombinedVis.collectAsStateWithLifecycle()
    Box(modifier) {
        // It goes and comes with the icons on the other side
        if (systemInfo.baseVisibility.visibility == View.VISIBLE) {
            NetworkSpeedStatusBarIcon(
                controller = controller,
                isDark = statusBarViewModel.areaDark,
                side = SpeedSide.START,
                modifier = Modifier.wholeOrNothing().padding(horizontal = 4.dp),
            )
        }
    }
}

/** Leaves the content out when it does not fit, for example beside a wide island. */
private fun Modifier.wholeOrNothing() = layout { measurable, constraints ->
    val placeable =
        measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    if (placeable.width > constraints.maxWidth) {
        layout(constraints.minWidth, constraints.minHeight) {}
    } else {
        layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }
}

/** Index of the child of this view that is [descendant] or contains it. */
internal fun ViewGroup.indexOfDirectChild(descendant: View): Int {
    var child = descendant
    while (child.parent !== this) {
        child = child.parent as View
    }
    return indexOfChild(child)
}

internal fun addCenterAndEndClockComposables(
    phoneStatusBarView: PhoneStatusBarView,
    clockViewModelFactory: ClockViewModel.Factory,
    statusBarViewModel: HomeStatusBarViewModel,
) {
    val centeredArea = phoneStatusBarView.requireViewById<ViewGroup>(R.id.centered_area)
    centeredArea.addView(
        createPositionedClockView(
            phoneStatusBarView.context,
            ClockPosition.Center,
            clockViewModelFactory,
            statusBarViewModel,
        ),
        centeredArea.indexOfChild(centeredArea.requireViewById<View>(R.id.clock_center)),
    )
    phoneStatusBarView
        .requireViewById<ViewGroup>(R.id.status_bar_end_side_content)
        .addView(
            createPositionedClockView(
                phoneStatusBarView.context,
                ClockPosition.End,
                clockViewModelFactory,
                statusBarViewModel,
            )
        )
}

private fun createPositionedClockView(
    context: Context,
    position: ClockPosition,
    clockViewModelFactory: ClockViewModel.Factory,
    statusBarViewModel: HomeStatusBarViewModel,
): ComposeView =
    ComposeView(context).apply {
        layoutParams =
            LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
                .apply { gravity = Gravity.CENTER_VERTICAL }

        setContent {
            val clockPosition by
                statusBarViewModel.clockPosition.collectAsStateWithLifecycle(
                    initialValue = ClockPosition.Start
                )
            // The centered island takes the place of a centered clock.
            val isReplacedByIsland =
                position == ClockPosition.Center &&
                    rememberSystemIntSetting(Settings.System.STATUS_BAR_SHOW_DYNAMIC_ISLAND, 0) != 0
            if (clockPosition == position && !isReplacedByIsland) {
                val isClockVisible by
                    statusBarViewModel.isClockVisible.collectAsStateWithLifecycle(
                        initialValue = VisibilityModel(View.GONE, false)
                    )
                val paddingModifier =
                    if (position == ClockPosition.End) {
                        Modifier.padding(
                            start = dimensionResource(R.dimen.status_bar_clock_starting_padding),
                            end = dimensionResource(R.dimen.status_bar_clock_end_padding),
                        )
                    } else {
                        Modifier
                    }
                ClockVisibility(isClockVisible) {
                    StatusBarClock(
                        clockViewModelFactory = clockViewModelFactory,
                        statusBarViewModel = statusBarViewModel,
                        traceName = "HomeStatusBar.Clock.$position",
                        modifier = paddingModifier.wrapContentSize(),
                    )
                }
            }
        }
    }

@Composable
internal fun StatusBarClock(
    clockViewModelFactory: ClockViewModel.Factory,
    statusBarViewModel: HomeStatusBarViewModel,
    traceName: String,
    modifier: Modifier = Modifier,
) {
    val amPmStyle = statusBarViewModel.clockAmPmStyle
    val clockViewModel =
        rememberViewModel(traceName, key = amPmStyle) { clockViewModelFactory.create(amPmStyle) }
    WithAdaptiveTint(
        isDarkProvider = { bounds -> statusBarViewModel.areaDark.isDarkTheme(bounds) }
    ) { tint ->
        StatusBarClockChip(modifier) { chipTextColor ->
            Clock(
                clockViewModel = clockViewModel,
                textColor = chipTextColor ?: tint,
                showDate = true,
            )
        }
    }
}

// Unlike ModelDrivenVisibility, a hidden clock must not keep its space in the layout.
@Composable
internal fun ClockVisibility(visibilityModel: VisibilityModel, content: @Composable () -> Unit) {
    val shouldAnimate = visibilityModel.shouldAnimateChange
    AnimatedVisibility(
        visible = visibilityModel.visibility == View.VISIBLE,
        enter = if (shouldAnimate) fadeIn() else EnterTransition.None,
        exit = if (shouldAnimate) fadeOut() else ExitTransition.None,
    ) {
        content()
    }
}

@Composable
internal fun CollapseClockBoundsToStartEdge(statusBarBoundsViewModel: StatusBarBoundsViewModel) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val containerBounds = statusBarBoundsViewModel.startSideContainerBounds
    // Chips are sized against the clock bounds, so they must not reserve room for a hidden clock.
    LaunchedEffect(containerBounds, isRtl) {
        val startEdge = if (isRtl) containerBounds.right else containerBounds.left
        statusBarBoundsViewModel.updateComposeClockBounds(
            Rect(startEdge, containerBounds.top, startEdge, containerBounds.bottom)
        )
    }
}
