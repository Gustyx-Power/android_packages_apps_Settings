/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.graphics.Rect
import android.view.View
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import kotlin.math.roundToInt

/** iOS-style title bar of subpages: one small centered title that never grows. */
object IosSubpageChrome {

    /** Distance over which the bar title fades in after the header title has left the list. */
    private const val FADE_DP = 16

    /** Keeps the bar collapsed. Dragging the list down at the top no longer expands the title. */
    @JvmStatic
    fun pinTitle(appBar: AppBarLayout?) {
        val params = appBar?.layoutParams as? CoordinatorLayout.LayoutParams ?: return
        params.behavior = PinnedBehavior()
        appBar.setExpanded(/* expanded= */ false, /* animate= */ false)
    }

    /** Sets up the bar title for the page that [fragment] shows. */
    @JvmStatic
    fun attach(fragment: SettingsPreferenceFragment) =
        attach(
            fragment,
            if (hasTitleCard(fragment.preferenceScreen)) R.id.ios_page_header else null,
        )

    /** Whether a card header repeats the page title. The logo on About has a title of its own. */
    private fun hasTitleCard(group: PreferenceGroup?): Boolean =
        group != null &&
            (0 until group.preferenceCount)
                .map { group.getPreference(it) }
                .any {
                    (it is IosPageHeaderPreference && it !is IosLogoHeaderPreference) ||
                        (it is PreferenceCategory && hasTitleCard(it))
                }

    /**
     * On a page whose first card repeats the title, hides the bar title until the card title has
     * scrolled away. [headerId] is the view id of that card header, or `null` for other pages.
     */
    @JvmStatic
    fun attach(fragment: SettingsPreferenceFragment, headerId: Int?) {
        IosGlassIntensity.attach(fragment)
        val bar =
            fragment.activity?.findViewById<CollapsingToolbarLayout>(
                com.android.settingslib.collapsingtoolbar.R.id.collapsing_toolbar
            ) ?: return
        val list = fragment.listView ?: return
        if (headerId == null) {
            bar.setTitleAlpha(1f)
            return
        }
        val fade = fragment.resources.displayMetrics.density * FADE_DP
        val bounds = Rect()
        fun update() {
            val header = list.findViewById<View>(headerId)
            val title = header?.findViewById<View>(android.R.id.title)
            val alpha =
                when {
                    title != null && title.isAttachedToWindow -> {
                        title.getDrawingRect(bounds)
                        list.offsetDescendantRectToMyCoords(title, bounds)
                        1f - ((bounds.bottom - list.paddingTop) / fade).coerceIn(0f, 1f)
                    }
                    // The header row is recycled once it is out of sight.
                    firstVisiblePosition(list) > 0 -> 1f
                    else -> 0f
                }
            bar.setTitleAlpha(alpha)
        }
        val onScroll =
            object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = update()
            }
        val onLayout = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> update() }
        list.addOnScrollListener(onScroll)
        list.addOnLayoutChangeListener(onLayout)
        update()
        fragment.viewLifecycleOwner.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    list.removeOnScrollListener(onScroll)
                    list.removeOnLayoutChangeListener(onLayout)
                    bar.setTitleAlpha(1f)
                }
            }
        )
    }

    private fun firstVisiblePosition(list: RecyclerView): Int =
        (list.layoutManager as? LinearLayoutManager)?.findFirstVisibleItemPosition() ?: 0

    private fun CollapsingToolbarLayout.setTitleAlpha(alpha: Float) {
        val color = context.getColor(R.color.ios_label)
        setCollapsedTitleTextColor(ColorUtils.setAlphaComponent(color, (alpha * 255).roundToInt()))
        // The card header is the heading while the bar title is hidden.
        importantForAccessibility =
            if (alpha == 0f) View.IMPORTANT_FOR_ACCESSIBILITY_NO
            else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
    }

    private class PinnedBehavior : AppBarLayout.Behavior() {
        init {
            setDragCallback(
                object : DragCallback() {
                    override fun canDrag(appBarLayout: AppBarLayout) = false
                }
            )
        }

        override fun onStartNestedScroll(
            parent: CoordinatorLayout,
            child: AppBarLayout,
            directTargetChild: View,
            target: View,
            nestedScrollAxes: Int,
            type: Int,
        ) = false
    }
}
