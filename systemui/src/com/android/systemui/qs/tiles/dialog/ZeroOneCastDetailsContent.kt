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

package com.android.systemui.qs.tiles.dialog

import android.text.Spanned
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ListAdapter
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.android.internal.R
import com.android.systemui.res.R as SystemUiR

internal class ContrastingRouteAdapter(private val base: ListAdapter) : ListAdapter by base {
    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = base.getView(position, convertView, parent)
        styleCastRouteRow(view, position, base.count)
        return view
    }
}

private fun styleCastRouteRow(row: View, position: Int, itemCount: Int) {
    val context = row.context
    val entry = (row as? LinearLayout)?.getChildAt(0) ?: row
    entry.background =
        when {
            itemCount == 1 -> context.getDrawable(SystemUiR.drawable.settingslib_entry_bg_off)
            position == 0 -> context.getDrawable(SystemUiR.drawable.settingslib_entry_bg_off_start)
            position == itemCount - 1 ->
                context.getDrawable(SystemUiR.drawable.settingslib_entry_bg_off_end)
            else -> context.getDrawable(SystemUiR.drawable.settingslib_entry_bg_off_middle)
        }
    setPadding(context, row)

    val contentColor =
        readableColorOn(context, context.getColor(R.color.materialColorPrimaryContainer))
    row.findViewById<TextView>(R.id.text1)?.useReadableColor(
        SystemUiR.style.TextAppearance_TileDetailsEntryTitle,
        contentColor,
    )
    // Device model, for example "Google Nest Mini", is the small second line.
    row.findViewById<TextView>(R.id.text2)?.useReadableColor(
        SystemUiR.style.TextAppearance_TileDetailsEntrySubTitle,
        contentColor,
    )
}

private fun TextView.useReadableColor(appearance: Int, color: Int) {
    if (text is Spanned) {
        text = text.toString()
    }
    setTextAppearance(appearance)
    setTextColor(color)
}
