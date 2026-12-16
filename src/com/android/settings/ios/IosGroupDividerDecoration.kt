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
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView
import com.android.settings.R
import com.android.settings.spa.preference.ComposePreference
import com.android.settingslib.widget.Expandable
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.android.settingslib.widget.SpacePreference

/**
 * Draws an iOS-style hairline between rows of the same preference group.
 *
 * The line starts at the row title, so it never runs under the icon, and ends at the card's inner
 * edge. Nothing is drawn after the last row of a group, or for items without a card background
 * (footers, illustrations, category headers). It also collapses empty untitled categories, whose
 * 20dp top margin would otherwise double the gap, and separates two cards that follow each other
 * without a category, such as a row added to the screen itself.
 */
class IosGroupDividerDecoration(context: Context) : RecyclerView.ItemDecoration() {

    private val paint = Paint().apply { color = context.getColor(R.color.ios_separator) }
    private val lineHeight =
        context.resources.getDimensionPixelSize(R.dimen.ios_separator_height).coerceAtLeast(1)
    private val endInset: Int =
        context.obtainStyledAttributes(intArrayOf(android.R.attr.listPreferredItemPaddingEnd)).use {
            it.getDimensionPixelSize(0, 0)
        }
    private val startInset =
        endInset + context.resources.getDimensionPixelSize(R.dimen.ios_text_inset)
    private val groupGap = context.resources.getDimensionPixelSize(R.dimen.ios_group_gap)
    private val titleBounds = Rect()

    override fun getItemOffsets(
        outRect: Rect,
        view: View,
        parent: RecyclerView,
        state: RecyclerView.State,
    ) {
        val adapter = parent.adapter as? PreferenceGroupAdapter ?: return
        val position = parent.getChildAdapterPosition(view)
        if (position == RecyclerView.NO_POSITION) return
        val item = adapter.getItem(position) ?: return
        if (position > 0 && startsTouchingCard(item, adapter.getItem(position - 1))) {
            outRect.top = groupGap
            return
        }
        // An empty untitled category (e.g. the homepage slot for injected tiles) takes no space.
        if (item !is PreferenceCategory || !item.title.isNullOrEmpty()) return
        val next = if (position + 1 < adapter.itemCount) adapter.getItem(position + 1) else null
        if (next == null || next is PreferenceCategory) {
            outRect.top = -groupGap
        }
    }

    /** The group adapter starts a new card for another parent, even without a category between. */
    private fun startsTouchingCard(item: Preference, previous: Preference?): Boolean =
        previous != null &&
            item.parent !== previous.parent &&
            item.parent !is Expandable &&
            previous.parent !is Expandable &&
            isCardRow(item) &&
            isCardRow(previous)

    private fun isCardRow(item: Preference): Boolean =
        item !is PreferenceCategory && item !is GroupSectionDividerMixin && item !is SpacePreference

    override fun onDrawOver(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val adapter = parent.adapter as? PreferenceGroupAdapter ?: return
        for (index in 0 until parent.childCount) {
            val child = parent.getChildAt(index)
            val position = parent.getChildAdapterPosition(child)
            if (position == RecyclerView.NO_POSITION || position + 1 >= adapter.itemCount) {
                continue
            }
            val item = adapter.getItem(position)
            val nextItem = adapter.getItem(position + 1)
            if (
                item == null ||
                    nextItem == null ||
                    item is PreferenceCategory ||
                    nextItem is PreferenceCategory ||
                    nextItem.parent !== item.parent ||
                    child.background == null
            ) {
                continue
            }
            // The next row must be a card row that continues this card (not a footer or
            // a header that happens to share the parent group).
            val next = parent.findViewHolderForAdapterPosition(position + 1)?.itemView
            if (next != null && (next.background == null || next.top != child.bottom)) {
                continue
            }
            val title = child.findViewById<View>(android.R.id.title)
            if (title != null) {
                if (!title.isShown) continue
                titleBounds.set(0, 0, title.width, title.height)
                parent.offsetDescendantRectToMyCoords(title, titleBounds)
            } else {
                // A Compose row has no title view. Its text starts at the padding of the card.
                if (item !is ComposePreference || child.height == 0) continue
                titleBounds.left = child.left + startInset
            }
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
