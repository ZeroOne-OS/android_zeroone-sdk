/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.view.View
import androidx.annotation.ColorInt
import androidx.recyclerview.widget.RecyclerView

/**
 * Lets the colored bar above a list end in a slanted edge, the slash of the ZeroOne mark. It lies
 * above the first row and leaves with it, so that only the plain bar stays while one scrolls.
 *
 * @param underBar whether nothing is between the bar and the list
 */
internal class SlashDecoration(
    context: Context,
    @ColorInt color: Int,
    private val underBar: () -> Boolean,
) : RecyclerView.ItemDecoration() {
    private val density = context.resources.displayMetrics.density
    private val rise = 28 * density
    private val room = (40 * density).toInt()
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        outRect.set(0, if (parent.getChildLayoutPosition(view) == 0 && underBar()) room else 0, 0, 0)
    }

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        if (!underBar()) return
        val first = (0 until parent.childCount).map(parent::getChildAt)
            .firstOrNull { parent.getChildLayoutPosition(it) == 0 } ?: return
        val top = first.top + first.translationY - room
        val width = parent.width.toFloat()
        path.rewind()
        // From above the list, for when it is pulled down
        path.moveTo(0f, top - parent.height)
        path.lineTo(width, top - parent.height)
        path.lineTo(width, top)
        path.lineTo(0f, top + rise)
        path.close()
        canvas.drawPath(path, paint)
    }
}
