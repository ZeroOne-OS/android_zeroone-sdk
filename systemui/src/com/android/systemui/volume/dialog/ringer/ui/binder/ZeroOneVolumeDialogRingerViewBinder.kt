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

package com.android.systemui.volume.dialog.ringer.ui.binder

import android.graphics.drawable.GradientDrawable

/** Solid fill, or the first and last stops when the button is using a gradient. */
internal fun GradientDrawable.gradientOrSolidColors(): Pair<Int, Int> {
    color?.defaultColor?.let {
        return it to it
    }
    val colors = colors
    if (colors != null && colors.isNotEmpty()) {
        return colors.first() to colors.last()
    }
    return 0 to 0
}

internal fun GradientDrawable.setFillColors(startColor: Int, endColor: Int) {
    if (startColor == endColor) {
        setColor(startColor)
    } else {
        orientation = GradientDrawable.Orientation.TOP_BOTTOM
        colors = intArrayOf(startColor, endColor)
    }
}
