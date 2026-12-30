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

package com.android.systemui.qs.ui.composable

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.compose.animation.Expandable
import com.android.compose.animation.scene.ContentScope
import com.android.systemui.common.ui.compose.Icon as SysUiIcon
import com.android.systemui.plugins.qs.TileDetailsViewModel
import com.android.systemui.qs.flags.QsDetailedView
import com.android.systemui.qs.footer.ui.viewmodel.FooterActionsButtonViewModel
import com.android.systemui.qs.panels.ui.compose.zeroone.ZeroOneQsPreset
import com.android.systemui.qs.panels.ui.compose.zeroone.rememberZeroOneCcStyleSpec
import com.android.systemui.qs.panels.ui.viewmodel.DetailsViewModel
import com.android.systemui.qs.panels.ui.viewmodel.toolbar.ToolbarViewModel
import com.android.systemui.qs.ui.compose.rememberQsSystemBoolSetting
import com.android.systemui.res.R
import com.android.systemui.scene.shared.model.Overlays
import com.android.systemui.shade.ui.composable.QuickSettingsCarrierGroup
import com.android.systemui.shade.ui.viewmodel.ShadeHeaderViewModel

@Composable
internal fun ContentScope.activeTileDetailsWhileVisible(
    detailsViewModel: DetailsViewModel,
): TileDetailsViewModel? {
    if (!QsDetailedView.isEnabled || !isAlwaysComposedContentVisible()) {
        return null
    }
    if (
        contentKey != Overlays.QuickSettingsShade &&
            (layoutState.isInCurrentOverlays(Overlays.QuickSettingsShade) ||
                layoutState.isTransitioningFromOrTo(Overlays.QuickSettingsShade))
    ) {
        return null
    }
    return detailsViewModel.activeTileDetails
}

/**
 * Compact Material 3 Expressive utility header for Dual Shade (Default preset only).
 * Integrates the carrier group on the left with 3 tonal circular action buttons on the right
 * so the brightness slider and tile grid sit cleanly without wasted vertical dead space.
 */
@Composable
internal fun ZeroOneM3DualShadeUtilityHeader(
    headerViewModel: ShadeHeaderViewModel,
    toolbarViewModel: ToolbarViewModel,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val buttonBg = colors.surfaceContainerHighest.copy(alpha = 0.90f)
    val buttonFg = colors.onSurface
    val editDesc = stringResource(R.string.qs_edit_edit_tab)
    val showSettingsIcon =
        rememberQsSystemBoolSetting(Settings.System.QS_SHOW_SETTINGS_ICON, true)
    val showPowerMenuIcon =
        rememberQsSystemBoolSetting(Settings.System.QS_SHOW_POWER_MENU_ICON, true)

    Row(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            QuickSettingsCarrierGroup(viewModel = headerViewModel)
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(40.dp)
                        .clip(CircleShape)
                        .background(buttonBg)
                        .clickable(onClick = onEditClick)
                        .semantics {
                            contentDescription = editDesc
                            role = Role.Button
                        },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    tint = buttonFg,
                    modifier = Modifier.size(19.dp),
                )
            }

            if (showSettingsIcon) {
                ZeroOneM3UtilityActionButton(
                    model = toolbarViewModel.settingsButtonViewModel,
                    containerColor = buttonBg,
                    iconTint = buttonFg,
                )
            }

            if (showPowerMenuIcon) {
                ZeroOneM3UtilityActionButton(
                    model = toolbarViewModel.powerButtonViewModel,
                    containerColor = buttonBg,
                    iconTint = buttonFg,
                )
            }
        }
    }
}

@Composable
private fun ZeroOneM3UtilityActionButton(
    model: FooterActionsButtonViewModel?,
    containerColor: Color,
    iconTint: Color,
) {
    if (model == null) return
    Expandable(
        color = containerColor,
        shape = CircleShape,
        onClick = model.onClick,
        modifier = Modifier.size(40.dp).semantics { role = Role.Button },
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            SysUiIcon(
                icon = model.icon,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
internal fun ZeroOneOemShadeHeader(
    preset: ZeroOneQsPreset,
    headerViewModel: ShadeHeaderViewModel,
    toolbarViewModel: ToolbarViewModel,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = rememberZeroOneCcStyleSpec(preset)
    val dateText = headerViewModel.clockViewModel.dateTexts.shorterDateText.ifBlank { headerViewModel.clockViewModel.dateTexts.longerDateText }
    val showEditInHeader = preset != ZeroOneQsPreset.HYPER_OS
    val editAtStart = preset == ZeroOneQsPreset.NOTHING_STACK
    val chipBg = spec.footerPillBg
    val chipFg = spec.footerIconTint
    val chipBorder = spec.footerPillBorder
    val editDesc = stringResource(R.string.qs_edit_edit_tab)

    Row(
        modifier = modifier.padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (
            preset == ZeroOneQsPreset.ZEROONE_GLASS ||
                preset == ZeroOneQsPreset.LIQUID_ACRYLIC
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                QuickSettingsCarrierGroup(viewModel = headerViewModel)
            }
        } else if (editAtStart) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                Box(
                    modifier =
                        Modifier.size(width = 60.dp, height = 36.dp)
                            .clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.36f), CircleShape)
                            .clickable(onClick = onEditClick)
                            .semantics {
                                contentDescription = editDesc
                                role = Role.Button
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else if (preset == ZeroOneQsPreset.HYPER_STACK) {
            BasicText(
                text = stringResource(R.string.zeroone_qs_control_centre),
                style =
                    TextStyle(
                        color = Color.White.copy(alpha = 0.95f),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        } else {
            BasicText(
                text = dateText,
                style =
                    TextStyle(
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showEditInHeader && !editAtStart) {
                Box(
                    modifier =
                        Modifier.size(38.dp)
                            .clip(CircleShape)
                            .background(chipBg)
                            .let { b ->
                                chipBorder?.let { r -> b.border(r.width, r.brush, CircleShape) }
                                    ?: b
                            }
                            .clickable(onClick = onEditClick)
                            .semantics {
                                contentDescription = editDesc
                                role = Role.Button
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = chipFg,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            ZeroOneOemHeaderActionButton(
                model = toolbarViewModel.settingsButtonViewModel,
                containerColor = chipBg,
                iconTint = chipFg,
                border = chipBorder,
            )

            if (showEditInHeader) {
                ZeroOneOemHeaderActionButton(
                    model = toolbarViewModel.powerButtonViewModel,
                    containerColor = chipBg,
                    iconTint = chipFg,
                    border = chipBorder,
                )
            }
        }
    }
}

@Composable
private fun ZeroOneOemHeaderActionButton(
    model: FooterActionsButtonViewModel?,
    containerColor: Color,
    iconTint: Color,
    border: com.android.systemui.qs.panels.ui.compose.zeroone.ZeroOneBorderSpec? = null,
) {
    if (model == null) return
    Expandable(
        color = containerColor,
        shape = CircleShape,
        onClick = model.onClick,
        modifier =
            Modifier.size(38.dp)
                .let { b ->
                    border?.let { r -> b.border(r.width, r.brush, CircleShape) } ?: b
                }
                .semantics { role = Role.Button },
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            SysUiIcon(
                icon = model.icon,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
