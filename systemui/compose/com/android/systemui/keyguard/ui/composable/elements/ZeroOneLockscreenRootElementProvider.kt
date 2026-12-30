/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.systemui.keyguard.ui.composable.elements

import androidx.compose.ui.unit.IntRect
import kotlin.math.max
import kotlin.math.min

/**
 * Y of a card centered between the lock icon and the shortcuts when that gap can hold it.
 *
 * When it cannot, a large clock still centers the card between the clock cluster and the icon. A
 * small clock pins the card [iconGap] above the icon instead, so it does not float in the middle
 * of the tall gap. Returns null when the card would cover other content.
 */
internal fun ambientSlotTop(
    contentBottom: Int,
    shortcutsTop: Int,
    obstacle: IntRect,
    cardHeight: Int,
    margin: Int,
    pinAboveIcon: Boolean,
    iconGap: Int,
): Int? {
    if (contentBottom <= 0 || cardHeight <= 0) return null
    val needed = cardHeight + margin * 2
    val belowTop = max(obstacle.bottom, contentBottom)
    if (shortcutsTop - belowTop >= needed) {
        return belowTop + (shortcutsTop - belowTop - cardHeight) / 2
    }
    val aboveBottom = min(obstacle.top, shortcutsTop)
    if (pinAboveIcon) {
        val cardTop = aboveBottom - iconGap - cardHeight
        return if (cardTop >= contentBottom + margin) cardTop else null
    }
    if (aboveBottom - contentBottom >= needed) {
        return contentBottom + (aboveBottom - contentBottom - cardHeight) / 2
    }
    return null
}

/** Tallest card [ambientSlotTop] can place with the same inputs. */
internal fun ambientSlotMaxHeight(
    contentBottom: Int,
    shortcutsTop: Int,
    obstacle: IntRect,
    margin: Int,
    pinAboveIcon: Boolean,
    iconGap: Int,
): Int {
    val below = shortcutsTop - max(obstacle.bottom, contentBottom) - margin * 2
    val aboveBottom = min(obstacle.top, shortcutsTop)
    val above =
        if (pinAboveIcon) {
            aboveBottom - iconGap - contentBottom - margin
        } else {
            aboveBottom - contentBottom - margin * 2
        }
    return max(below, above).coerceAtLeast(0)
}
