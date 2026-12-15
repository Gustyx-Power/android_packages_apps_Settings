/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import androidx.annotation.StringRes
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceScreen
import com.android.settingslib.widget.UntitledPreferenceCategory

/** Group the actual XML and Catalyst rows before the list attaches, keeping their bound state. */
object IosPreferenceGroups {
    @JvmStatic
    fun group(screen: PreferenceScreen, vararg keys: String) =
        move(screen, UntitledPreferenceCategory(screen.context), keys)

    /** Like [group], under a section title. Nothing is added when every row is unavailable. */
    @JvmStatic
    fun section(screen: PreferenceScreen, @StringRes title: Int, vararg keys: String) {
        if (keys.none { screen.findPreference<Preference>(it)?.isVisible == true }) return
        move(screen, PreferenceCategory(screen.context).apply { setTitle(title) }, keys)
    }

    private fun move(screen: PreferenceScreen, group: PreferenceCategory, keys: Array<out String>) {
        if (!IosPages.isEnabled(screen.context)) return
        val rows =
            keys
                .mapNotNull { screen.findPreference<Preference>(it) }
                .filter { it.parent === screen }
        if (rows.isEmpty()) return
        group.order = rows.minOf { it.order }
        screen.addPreference(group)
        for (row in rows) {
            screen.removePreference(row)
            group.addPreference(row)
        }
    }
}
