/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settingslib.widget.UntitledPreferenceCategory

/** Group the actual XML and Catalyst rows before the list attaches, keeping their bound state. */
object IosPreferenceGroups {
    @JvmStatic
    fun group(screen: PreferenceScreen, vararg keys: String) {
        if (!IosPages.isEnabled(screen.context)) return
        val rows =
            keys
                .mapNotNull { screen.findPreference<Preference>(it) }
                .filter { it.parent === screen }
        if (rows.isEmpty()) return
        val group = UntitledPreferenceCategory(screen.context)
        group.order = rows.minOf { it.order }
        screen.addPreference(group)
        for (row in rows) {
            screen.removePreference(row)
            group.addPreference(row)
        }
    }
}
