/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView
import com.android.settings.R

/**
 * Draws an iOS-style hairline between rows of the same preference group.
 *
 * The line starts at the row title, so it never runs under the icon, and ends at the
 * card's inner edge. Nothing is drawn after the last row of a group, or for items without
 * a card background (footers, illustrations, category headers).
 */
class IosGroupDividerDecoration(context: Context) : RecyclerView.ItemDecoration() {

    private val paint = Paint().apply { color = context.getColor(R.color.ios_separator) }
    private val lineHeight =
        context.resources.getDimensionPixelSize(R.dimen.ios_separator_height).coerceAtLeast(1)
    private val endInset: Int =
        context.obtainStyledAttributes(intArrayOf(android.R.attr.listPreferredItemPaddingEnd))
            .use { it.getDimensionPixelSize(0, 0) }
    private val titleBounds = Rect()

    override fun onDrawOver(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val adapter = parent.adapter as? PreferenceGroupAdapter ?: return
        for (index in 0 until parent.childCount) {
            val child = parent.getChildAt(index)
            val position = parent.getChildAdapterPosition(child)
            if (position == RecyclerView.NO_POSITION || position + 1 >= adapter.itemCount) {
                continue
            }
            if (adapter.getItem(position) is PreferenceCategory ||
                adapter.getItem(position + 1) is PreferenceCategory ||
                child.background == null
            ) {
                continue
            }
            val title = child.findViewById<View>(android.R.id.title) ?: continue
            if (!title.isShown) continue
            titleBounds.set(0, 0, title.width, title.height)
            parent.offsetDescendantRectToMyCoords(title, titleBounds)
            val bottom = child.bottom + child.translationY
            canvas.drawRect(
                titleBounds.left.toFloat(),
                bottom - lineHeight,
                (child.right - endInset).toFloat(),
                bottom,
                paint,
            )
        }
    }
}
