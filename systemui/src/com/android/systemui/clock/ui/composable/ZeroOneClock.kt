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

package com.android.systemui.clock.ui.composable

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.android.systemui.clock.domain.interactor.FormattedStatusBarDate
import com.android.systemui.clock.ui.viewmodel.ClockTexts

private const val SMALL_AM_PM_SCALE = 0.7f
private const val SMALL_DATE_SCALE = 0.7f

internal fun AnnotatedString.withDate(date: FormattedStatusBarDate?): AnnotatedString {
    if (date == null) {
        return this
    }
    val time = this
    return buildAnnotatedString {
        if (date.isAfterTime) {
            append(time)
            append(' ')
        }
        withStyle(if (date.isSmall) SpanStyle(fontSize = SMALL_DATE_SCALE.em) else SpanStyle()) {
            append(date.text)
        }
        if (!date.isAfterTime) {
            append(' ')
            append(time)
        }
    }
}

internal fun ClockTexts.toAnnotatedString(): AnnotatedString {
    if (smallSuffixLength == 0) {
        return AnnotatedString(clockText)
    }
    val smallStart = clockText.length - smallSuffixLength
    return buildAnnotatedString {
        append(clockText.substring(0, smallStart))
        withStyle(SpanStyle(fontSize = SMALL_AM_PM_SCALE.em)) {
            append(clockText.substring(smallStart))
        }
    }
}
