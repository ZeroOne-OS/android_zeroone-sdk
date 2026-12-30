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
 */

package com.android.systemui.bouncer.ui.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import com.android.compose.animation.scene.ContentScope
import com.android.compose.modifiers.thenIf
import com.android.compose.windowsizeclass.LocalWindowSizeClass
import com.android.systemui.bouncer.shared.model.TabletPinPosition
import com.android.systemui.bouncer.ui.viewmodel.BouncerOverlayContentViewModel
import com.android.systemui.bouncer.ui.viewmodel.PasswordBouncerViewModel
import com.android.systemui.bouncer.ui.viewmodel.PinBouncerViewModel
import com.android.systemui.securelockdevice.ui.composable.SecureLockDeviceContent

/**
 * Phone-sized scene-container layouts have no user-switcher slot. When the bouncer user-switcher
 * setting is on, use the same arrangement as the legacy container: above the input in portrait,
 * beside it in a short landscape split.
 */
internal fun bouncerLayoutWithUserSwitcher(
    layout: BouncerOverlayLayout,
    isUserSwitcherVisible: Boolean,
): BouncerOverlayLayout {
    if (!isUserSwitcherVisible) return layout
    return when (layout) {
        BouncerOverlayLayout.STANDARD_BOUNCER -> BouncerOverlayLayout.BELOW_USER_SWITCHER
        BouncerOverlayLayout.SPLIT_BOUNCER -> BouncerOverlayLayout.BESIDE_USER_SWITCHER
        else -> layout
    }
}

@Composable
internal fun ContentScope.SideBySideInput(
    viewModel: BouncerOverlayContentViewModel,
    modifier: Modifier = Modifier,
) {
    FoldAware(
        modifier = modifier.testTag("FoldAware"),
        viewModelFactory = viewModel.foldPostureViewModelFactory,
        isFoldSplitRequired = viewModel.isFoldSplitRequired,
        aboveFold = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier =
                    Modifier.fillMaxWidth().thenIf(
                        viewModel.authMethodViewModel is PasswordBouncerViewModel &&
                            !viewModel.shouldShowSecureLockDeviceBiometricAuth
                    ) {
                        Modifier.fillMaxHeight()
                    },
            ) {
                StatusMessage(viewModel = viewModel.message)
                if (!viewModel.shouldShowSecureLockDeviceBiometricAuth) {
                    OutputArea(viewModel = viewModel, modifier = Modifier.padding(top = 24.dp))
                }
            }
        },
        belowFold = {
            if (viewModel.shouldShowSecureLockDeviceBiometricAuth) {
                SecureLockDeviceContent(
                    viewModelFactory = viewModel.secureLockDeviceViewModelFactory,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        InputArea(
                            viewModel = viewModel,
                            pinButtonRowVerticalSpacing = 12.dp,
                            centerPatternDotsVertically = true,
                            modifier = Modifier.padding(top = 24.dp).align(Alignment.BottomCenter),
                        )
                    }

                    ActionArea(
                        viewModel = viewModel,
                        modifier = Modifier.padding(top = 48.dp).testTag("ActionArea"),
                    )
                }
            }
        },
        useWeightedAboveFold = false,
    )
}

@Composable
internal fun usesTabletPinLayout(viewModel: BouncerOverlayContentViewModel): Boolean {
    val pin = viewModel.authMethodViewModel as? PinBouncerViewModel
    return LocalResources.current.configuration.smallestScreenWidthDp >= 600 &&
        pin != null &&
        !pin.isSimAreaVisible
}

@Composable
internal fun ContentScope.TabletPinLayout(viewModel: BouncerOverlayContentViewModel) {
    val position by viewModel.tabletPinPosition.collectAsStateWithLifecycle()
    val inputAlignment =
        when (position) {
            TabletPinPosition.LEFT -> AbsoluteAlignment.CenterLeft
            TabletPinPosition.CENTER -> Alignment.Center
            TabletPinPosition.RIGHT -> AbsoluteAlignment.CenterRight
        }
    val userAlignment =
        if (position == TabletPinPosition.LEFT) {
            AbsoluteAlignment.CenterRight
        } else {
            AbsoluteAlignment.CenterLeft
        }
    val isHeightExpanded =
        LocalWindowSizeClass.current.isHeightAtLeastBreakpoint(
            WindowSizeClass.HEIGHT_DP_EXPANDED_LOWER_BOUND
        )
    val padding =
        if (isHeightExpanded) {
            PaddingValues(vertical = 128.dp)
        } else {
            PaddingValues(top = 56.dp, bottom = 48.dp)
        }
    Box(Modifier.fillMaxSize().padding(padding).testTag("TabletPinLayout")) {
        UserSwitcher(
            viewModel = viewModel,
            modifier =
                Modifier.fillMaxHeight()
                    .fillMaxWidth(if (position == TabletPinPosition.CENTER) 0.25f else 0.5f)
                    .align(userAlignment),
        )
        SideBySideInput(
            viewModel = viewModel,
            modifier = Modifier.fillMaxHeight().fillMaxWidth(0.5f).align(inputAlignment),
        )
    }
}
