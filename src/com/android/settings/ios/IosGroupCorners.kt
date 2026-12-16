/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.os.Handler
import android.os.Looper
import androidx.recyclerview.widget.RecyclerView

/**
 * Keeps the corners of a card right when a row at its edge comes or goes later.
 *
 * SettingsLib compares the old and the new corner states by position. When the first row of a card
 * disappears, the next one takes both its position and its state, so it looks unchanged and keeps
 * the square corners it was bound with. Bind the rows next to the change again.
 */
class IosGroupCorners(private val adapter: RecyclerView.Adapter<*>) {
    private val handler = Handler(Looper.getMainLooper())
    private var attached = 0

    private val observer =
        object : RecyclerView.AdapterDataObserver() {
            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) =
                rebind(positionStart - 1, positionStart + itemCount)

            override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) =
                rebind(positionStart - 1, positionStart)
        }

    /** The adapter was put into a list. */
    fun attach() {
        if (attached++ == 0) adapter.registerAdapterDataObserver(observer)
    }

    /** The adapter was taken out of a list again. */
    fun detach() {
        if (--attached > 0) return
        adapter.unregisterAdapterDataObserver(observer)
        handler.removeCallbacksAndMessages(null)
    }

    // SettingsLib has queued its own update before this, which sets the new states.
    private fun rebind(vararg positions: Int) {
        handler.post {
            for (position in positions) {
                // The payload keeps the same view, without a fade.
                if (position in 0 until adapter.itemCount) adapter.notifyItemChanged(position, this)
            }
        }
    }
}
