/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.storage

import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.core.view.isVisible
import androidx.preference.Preference
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.ios.IosGlass
import kotlin.math.roundToInt

/** Floating search field that filters the iOS storage app card in place. */
class IosStorageSearch
private constructor(
    private val fragment: SettingsPreferenceFragment,
    private val controller: IosStorageAppsPreferenceController,
    private val root: View,
    private val glass: View,
    private val input: EditText,
    private val clear: ImageButton,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null
    private val watcher =
        object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString().orEmpty()
                clear.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
                pending?.let(handler::removeCallbacks)
                val run = Runnable { if (controller.setQuery(text)) scrollToApps() }
                pending = run
                handler.postDelayed(run, DEBOUNCE_MS)
            }
        }

    init {
        input.addTextChangedListener(watcher)
        clear.setOnClickListener {
            input.setText("")
            input.requestFocus()
        }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (
                actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE
            ) {
                pending?.let(handler::removeCallbacks)
                controller.setQuery(input.text.toString())
                hideKeyboard()
                true
            } else {
                false
            }
        }
        // A key press also gives the first field focus. Only a tap should move the list.
        input.setOnFocusChangeListener { _, focused ->
            if (focused && input.isInTouchMode) scrollToApps()
        }
        input.setOnClickListener { showKeyboard() }
        root.findViewById<View>(R.id.ios_storage_search_pill).setOnClickListener {
            input.requestFocus()
            showKeyboard()
        }
    }

    /** Hides the field with the rest of the iOS card when another volume is selected. */
    fun setVisible(visible: Boolean) {
        root.isVisible = visible
        glass.isVisible = visible
        if (!visible) {
            input.setText("")
            hideKeyboard()
        }
    }

    /** Removes the field and its pending work. */
    fun detach() {
        pending?.let(handler::removeCallbacks)
        pending = null
        input.removeTextChangedListener(watcher)
        (root.parent as? ViewGroup)?.run {
            removeView(root)
            removeView(glass)
        }
    }

    private fun showKeyboard() {
        input.post {
            val manager =
                input.context.getSystemService(InputMethodManager::class.java) ?: return@post
            manager.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideKeyboard() {
        val manager = input.context.getSystemService(InputMethodManager::class.java) ?: return
        manager.hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun scrollToApps() {
        val list = fragment.listView ?: return
        val adapter = list.adapter as? PreferenceGroupAdapter ?: return
        val category =
            fragment.preferenceScreen.findPreference<Preference>(
                IosStorageAppsPreferenceController.KEY
            ) ?: return
        val position = adapter.getPreferenceAdapterPosition(category)
        if (position != RecyclerView.NO_POSITION) {
            (list.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(position, 0)
        }
    }

    companion object {
        private const val DEBOUNCE_MS = 120L
        private const val SIDE_MARGIN_DP = 16
        private const val BOTTOM_MARGIN_DP = 12
        private const val PILL_HEIGHT_DP = 52

        @JvmStatic
        fun attach(
            fragment: SettingsPreferenceFragment,
            controller: IosStorageAppsPreferenceController,
        ): IosStorageSearch? {
            val container =
                fragment.view?.findViewById<FrameLayout>(android.R.id.list_container) ?: return null
            val list = fragment.listView ?: return null
            val context = fragment.requireContext()
            val root =
                LayoutInflater.from(context).inflate(R.layout.ios_storage_search, container, false)
            val density = context.resources.displayMetrics.density
            fun dp(value: Int) = (value * density).roundToInt()
            container.addView(
                root,
                FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    .apply {
                        gravity = Gravity.BOTTOM
                        setMargins(dp(SIDE_MARGIN_DP), 0, dp(SIDE_MARGIN_DP), dp(BOTTOM_MARGIN_DP))
                    },
            )
            // The field keeps clicks and TalkBack; the glass behind it replaces its tint.
            val pill = root.findViewById<View>(R.id.ios_storage_search_pill)
            val glass =
                IosGlass.attachBehind(
                    pill,
                    list,
                    container,
                    R.id.ios_storage_search_glass,
                    IosGlass.Style.FIELD,
                    context.getColor(R.color.ios_bg),
                )
            pill.background = null
            list.clipToPadding = false
            list.setPadding(
                list.paddingLeft,
                list.paddingTop,
                list.paddingRight,
                list.paddingBottom + dp(PILL_HEIGHT_DP + BOTTOM_MARGIN_DP * 2),
            )
            val search =
                IosStorageSearch(
                    fragment,
                    controller,
                    root,
                    glass,
                    root.findViewById(R.id.ios_storage_search_input),
                    root.findViewById(R.id.ios_storage_search_clear),
                )
            controller.setQuery("")
            return search
        }
    }
}
