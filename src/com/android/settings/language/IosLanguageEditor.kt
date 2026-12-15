/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.language

import android.app.LocaleManager
import android.graphics.Canvas
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.widget.Button
import androidx.core.view.MenuProvider
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.preference.Preference
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.android.settings.R
import com.android.settings.ios.IosRegionPreviewPreference
import com.android.settingslib.widget.OrderMenuPreference
import com.android.settingslib.widget.TopIntroPreference

/** Keep the locale menu accessible during edits. Only submit a drag after the finger lifts. */
class IosLanguageEditor(
    private val fragment: LanguageAndRegionSettings,
    private val controller: UserPreferredLocalePreferenceController,
) : MenuProvider, DefaultLifecycleObserver {
    private val screen = fragment.preferenceScreen
    private val preview = IosRegionPreviewPreference(screen.context)
    private var editing = false
    private var restricted = false
    private var source: String? = null
    private var target: String? = null

    private fun language(holder: RecyclerView.ViewHolder): String? {
        val position = holder.bindingAdapterPosition
        if (!editing || position == RecyclerView.NO_POSITION) return null
        val adapter = holder.bindingAdapter as? PreferenceGroupAdapter ?: return null
        val entry = adapter.getItem(position) as? OrderMenuPreference ?: return null
        return entry.key.takeIf { entry.isMenuButtonVisible }
    }

    private val drag =
        ItemTouchHelper(
            object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
                override fun getDragDirs(list: RecyclerView, holder: RecyclerView.ViewHolder) =
                    if (language(holder) == null) 0 else super.getDragDirs(list, holder)

                // The adapter order stays fixed until Android confirms the change. The default
                // drop algorithm expects a live swap and requires passing the far edge of a row.
                override fun onMove(
                    list: RecyclerView,
                    current: RecyclerView.ViewHolder,
                    other: RecyclerView.ViewHolder,
                ) = false

                override fun onChildDraw(
                    canvas: Canvas,
                    list: RecyclerView,
                    holder: RecyclerView.ViewHolder,
                    dx: Float,
                    dy: Float,
                    actionState: Int,
                    active: Boolean,
                ) {
                    super.onChildDraw(canvas, list, holder, dx, dy, actionState, active)
                    if (!active || actionState != ItemTouchHelper.ACTION_STATE_DRAG) return
                    val row = holder.itemView
                    val center = row.top + row.height / 2 + dy
                    source = language(holder)
                    target = null
                    for (index in 0 until list.childCount) {
                        val child = list.getChildAt(index)
                        if (child !== row && center >= child.top && center < child.bottom) {
                            target = language(list.getChildViewHolder(child))
                            break
                        }
                    }
                }

                override fun clearView(list: RecyclerView, holder: RecyclerView.ViewHolder) {
                    super.clearView(list, holder)
                    val from = source
                    val to = target
                    source = null
                    target = null
                    if (editing && from != null && to != null && fragment.isResumed) {
                        controller.drag(from, to)
                    }
                }

                override fun onSwiped(holder: RecyclerView.ViewHolder, direction: Int) = Unit
            }
        )

    init {
        val owner = fragment.viewLifecycleOwner
        fragment.requireActivity().addMenuProvider(this, owner)
        owner.lifecycle.addObserver(this)
        drag.attachToRecyclerView(fragment.listView)
        val intro =
            (0 until screen.preferenceCount)
                .map { screen.getPreference(it) }
                .firstOrNull { it is TopIntroPreference }
        screen.findPreference<Preference>("languages_category")?.order = 0
        intro?.order = 1
        screen.findPreference<Preference>("regional_preferences_category")?.order = 2
        preview.order = 3
        screen.addPreference(preview)
        screen.findPreference<Preference>("more_language_settings_category")?.order = 4
        screen.findPreference<Preference>("language_and_region_footer_preference")?.order = 5
    }

    fun refresh(isRestricted: Boolean) {
        restricted = isRestricted
        editing = false
        controller.setEditing(false)
        val region =
            screen.context.getSystemService(LocaleManager::class.java)?.systemLocales?.get(0)
        screen.findPreference<Preference>("region_preference")?.summary =
            region?.getDisplayCountry(region)
        preview.isVisible = !restricted && region != null
        preview.refresh()
        fragment.requireActivity().invalidateOptionsMenu()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        editing = false
        drag.attachToRecyclerView(null)
        screen.removePreference(preview)
    }

    override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
        if (restricted) return
        val label = if (editing) R.string.done else R.string.edit
        val item =
            menu
                .add(0, R.id.ios_language_edit, 0, label)
                .setActionView(R.layout.ios_language_edit)
                .setShowAsActionFlags(MenuItem.SHOW_AS_ACTION_ALWAYS)
        item.actionView?.findViewById<Button>(R.id.ios_language_edit_button)?.apply {
            setText(label)
            setOnClickListener { onMenuItemSelected(item) }
        }
    }

    override fun onMenuItemSelected(item: MenuItem): Boolean {
        if (item.itemId != R.id.ios_language_edit || restricted) return false
        editing = !editing
        controller.setEditing(editing)
        fragment.requireActivity().invalidateOptionsMenu()
        return true
    }
}
