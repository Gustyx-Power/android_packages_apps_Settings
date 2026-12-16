/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.os.UserManager
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.core.BasePreferenceController

/** The version on About. Only an admin user gets to the update page from here. */
class IosHenshinVersionController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    override fun getAvailabilityStatus() = AVAILABLE

    override fun getSummary(): CharSequence = IosHenshinVersion.name

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        val updates =
            mContext.resources.getBoolean(R.bool.config_show_system_update_settings) &&
                mContext.getSystemService(UserManager::class.java)!!.isAdminUser
        if (updates) return
        screen.findPreference<Preference>(preferenceKey)?.apply {
            fragment = null
            widgetLayoutResource = 0
            isSelectable = false
        }
    }
}
