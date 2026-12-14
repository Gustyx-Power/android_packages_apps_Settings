/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.FragmentActivity
import com.android.settings.R
import com.android.settings.overlay.FeatureFactory
import com.google.android.material.appbar.AppBarLayout
import kotlin.math.roundToInt

/**
 * iOS-style chrome for the single-pane homepage: a large "Settings" title at the top of the
 * list that hands over to a small centered title in the pinned bar while scrolling, and a
 * floating search field at the bottom instead of the search card on top.
 *
 * Only views are added or hidden, and the list now scrolls under the bar (its app bar
 * behavior is dropped). The homepage container and fragments stay as upstream.
 */
object IosHomepageChrome {

    private const val LARGE_TITLE_SP = 34f
    private const val SMALL_TITLE_SP = 17f
    private const val SEARCH_HEIGHT_DP = 52
    private const val SEARCH_SIDE_MARGIN_DP = 16
    private const val SEARCH_BOTTOM_MARGIN_DP = 12

    @JvmStatic
    fun attach(activity: FragmentActivity) {
        val container =
            activity.findViewById<CoordinatorLayout>(R.id.settings_homepage_container) ?: return
        val scroll =
            activity.findViewById<NestedScrollView>(R.id.main_content_scrollable_container) ?: return
        val content = activity.findViewById<LinearLayout>(R.id.homepage_container) ?: return
        val bar = activity.findViewById<LinearLayout>(R.id.app_bar_container) ?: return
        val appBar = activity.findViewById<AppBarLayout>(R.id.app_bar) ?: return
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).roundToInt()

        val largeTitle = TextView(activity).apply {
            setText(R.string.settings_label)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, LARGE_TITLE_SP)
            typeface = Typeface.create(Typeface.DEFAULT, 700, false)
            setTextColor(activity.getColor(R.color.ios_label))
            setPaddingRelative(dp(20), dp(4), dp(20), dp(8))
            isAccessibilityHeading = true
        }
        content.addView(
            largeTitle,
            0,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        // The pinned bar keeps its status bar padding; its search card makes way for a small
        // title that only shows once the large title has scrolled away.
        (activity.findViewById<View>(R.id.search_action_bar)?.parent as? View)?.visibility =
            View.GONE
        val smallTitle = TextView(activity).apply {
            setText(R.string.settings_label)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, SMALL_TITLE_SP)
            typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            setTextColor(activity.getColor(R.color.ios_label))
            gravity = Gravity.CENTER
            alpha = 0f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        bar.addView(
            smallTitle,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        // The list scrolls under a transparent bar; glass appears behind the small title
        // instead of a hairline. Before RuntimeShader, the bar stays solid above the list.
        val glass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        var headerGlass: View? = null
        if (glass) {
            (scroll.layoutParams as? CoordinatorLayout.LayoutParams)?.behavior = null
            appBar.background = null
            bar.background = null
            appBar.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
                if (scroll.paddingTop != bottom - top) scroll.updatePadding(top = bottom - top)
            }
            headerGlass =
                IosGlass.attachBehind(appBar, scroll, container, R.id.ios_header_glass,
                        IosGlass.Style.HEADER)
                    .apply {
                        alpha = 0f
                        visibility = View.INVISIBLE
                    }
        }

        val titleLocation = IntArray(2)
        val barLocation = IntArray(2)
        val updateTitles = {
            val half = largeTitle.height / 2f
            if (half > 0f) {
                // Fade in once the middle of the large title passes under the bar.
                largeTitle.getLocationInWindow(titleLocation)
                appBar.getLocationInWindow(barLocation)
                val barBottom = barLocation[1] + appBar.height
                val progress = ((barBottom - titleLocation[1] - half) / half).coerceIn(0f, 1f)
                smallTitle.alpha = progress
                headerGlass?.apply {
                    alpha = progress
                    // An invisible glass is neither drawn nor sampling the list.
                    visibility = if (progress > 0f) View.VISIBLE else View.INVISIBLE
                }
            }
        }
        scroll.viewTreeObserver.addOnScrollChangedListener { updateTitles() }
        largeTitle.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateTitles() }
        appBar.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateTitles() }

        val search = LayoutInflater.from(activity).inflate(R.layout.ios_search_pill, container, false)
        container.addView(
            search,
            CoordinatorLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                .apply {
                    gravity = Gravity.BOTTOM
                    setMargins(dp(SEARCH_SIDE_MARGIN_DP), 0, dp(SEARCH_SIDE_MARGIN_DP),
                        dp(SEARCH_BOTTOM_MARGIN_DP))
                },
        )
        val pill = search.findViewById<View>(R.id.ios_search_pill)
        FeatureFactory.featureFactory.searchFeatureProvider.initSearchToolbar(
            activity,
            pill,
            SettingsEnums.SETTINGS_HOMEPAGE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The pill keeps clicks and TalkBack; the glass behind it replaces its tint.
            IosGlass.attachBehind(pill, scroll, container, R.id.ios_search_glass,
                    IosGlass.Style.SEARCH)
                .visibility = search.visibility
            pill.background = null
        }

        // Let the last rows scroll above the floating field.
        scroll.clipToPadding = false
        scroll.setPadding(
            scroll.paddingLeft,
            scroll.paddingTop,
            scroll.paddingRight,
            scroll.paddingBottom + dp(SEARCH_HEIGHT_DP + SEARCH_BOTTOM_MARGIN_DP * 2),
        )
    }
}
