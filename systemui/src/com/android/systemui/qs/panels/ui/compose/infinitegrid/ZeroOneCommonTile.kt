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

package com.android.systemui.qs.panels.ui.compose.infinitegrid

import android.content.Context
import android.graphics.Matrix
import android.graphics.Path
import android.service.quicksettings.Tile.STATE_ACTIVE
import android.util.PathParser
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.compose.modifiers.size
import com.android.compose.modifiers.thenIf
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.ui.compose.Icon

/**
 * Classic tile content: a circular icon badge with the tile label underneath.
 *
 * [QSTileIconShapes.classicUsesDarkOutlineBackdrop] (`outline_style_dark`) uses a low-alpha QS
 * gradient wash inside the clip when gradient is enabled
 * ([CommonTileDefaults.ClassicOutlineDarkGradientWashAlpha]); otherwise a solid surface disc.
 * **Active** tiles keep that wash/disc and a primary ring with an
 * [androidx.compose.material3.ColorScheme.onSurface] icon.
 * **Inactive** / unavailable tiles use a greyed ring
 * ([CommonTileDefaults.ClassicOutlineDarkInactiveRingAlpha] on
 * [androidx.compose.material3.ColorScheme.onSurfaceVariant]) with **no** inner wash/solid fill
 * (panel shows through).
 */
@Composable
fun ClassicTileContent(
    label: String,
    iconProvider: Context.() -> Icon,
    iconShapeKey: String,
    colors: TileColors,
    labelHide: Boolean,
    tileState: Int,
    modifier: Modifier = Modifier,
) {
    val isNoBackground = iconShapeKey in QSTileIconShapes.NO_BACKGROUND_KEYS
    val darkOutlineBackdrop = QSTileIconShapes.classicUsesDarkOutlineBackdrop(iconShapeKey)
    val iconShape = remember(iconShapeKey) { QSTileIconShapes.shapeForKey(iconShapeKey) }

    val overlayPathData = remember(iconShapeKey) { QSTileIconShapes.OVERLAY_BY_KEY[iconShapeKey] }
    val overlayPath =
        remember(overlayPathData) {
            overlayPathData?.let { pathData ->
                try {
                    PathParser.createPathFromPathData(pathData)
                } catch (_: RuntimeException) {
                    null
                }
            }
        }

    val animatedColor by animateColorAsState(colors.background, label = "QSTileCircleBgColor")
    val outlineColorTarget =
        when {
            darkOutlineBackdrop && tileState == STATE_ACTIVE -> MaterialTheme.colorScheme.primary
            darkOutlineBackdrop ->
                MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = CommonTileDefaults.ClassicOutlineDarkInactiveRingAlpha
                )
            else -> colors.outline
        }
    val animatedOutlineColor by animateColorAsState(outlineColorTarget, label = "QSTileOutlineColor")
    val darkBackdropColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val iconColor =
        when {
            darkOutlineBackdrop && tileState == STATE_ACTIVE -> MaterialTheme.colorScheme.onSurface
            !isNoBackground -> colors.icon
            else -> animatedOutlineColor
        }
    val shouldFill =
        when {
            darkOutlineBackdrop && tileState == STATE_ACTIVE -> true
            darkOutlineBackdrop -> false
            else -> !isNoBackground
        }

    val tileHeight =
        if (labelHide) {
            CommonTileDefaults.TileHeight
        } else {
            CommonTileDefaults.TileHeight - 8.dp
        }

    val iconSize =
        if (labelHide) {
            CommonTileDefaults.SmallTileIconSize
        } else {
            CommonTileDefaults.LargeTileIconSize
        }

    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier =
                Modifier.size(tileHeight)
                    .thenIf(shouldFill) {
                        Modifier.clip(iconShape).drawBehind {
                            val brush = colors.backgroundBrush
                            if (darkOutlineBackdrop) {
                                if (brush != null) {
                                    drawRect(
                                        brush = brush,
                                        alpha =
                                            CommonTileDefaults.ClassicOutlineDarkGradientWashAlpha,
                                    )
                                } else {
                                    drawRect(color = darkBackdropColor)
                                }
                            } else if (brush != null) {
                                drawRect(brush = brush)
                            } else {
                                drawRect(color = animatedColor)
                            }
                        }
                    }
                    .thenIf(overlayPath != null) {
                        Modifier.drawWithContent {
                            drawContent()
                            overlayPath?.let { path ->
                                val scaledPath = Path(path)
                                val matrix = Matrix()
                                matrix.setScale(size.width / 100f, size.height / 100f)
                                scaledPath.transform(matrix)
                                drawPath(
                                    path = scaledPath.asComposePath(),
                                    color = animatedOutlineColor,
                                )
                            }
                        }
                    }
        ) {
            SmallTileContent(
                iconProvider = iconProvider,
                color = iconColor,
                size = { iconSize },
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (!labelHide) {
            val labelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
            BasicText(
                text = label,
                style =
                    TextStyle(
                        fontSize = CommonTileDefaults.ClassicLabelSize,
                        textAlign = TextAlign.Center,
                        hyphens = Hyphens.Auto,
                    ),
                color = { labelColor },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
            )
        }
    }
}
