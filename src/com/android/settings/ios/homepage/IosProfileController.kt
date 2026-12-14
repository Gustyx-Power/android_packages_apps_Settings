/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.homepage

import android.content.Context
import android.os.UserHandle
import android.os.UserManager
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.accounts.TopLevelAccountEntryPreferenceController
import com.android.settings.core.BasePreferenceController
import com.android.settings.ios.IosProfilePreference
import com.android.settings.users.UserSettings
import com.android.settingslib.Utils

/** The homepage card and the Accounts header show the same Android user, even offline. */
class IosProfileController(context: Context, key: String) : BasePreferenceController(context, key) {

    private val accounts = TopLevelAccountEntryPreferenceController(context, key)
    private val userManager = mContext.getSystemService(UserManager::class.java)!!

    override fun getAvailabilityStatus() = AVAILABLE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        val preference = screen.findPreference<Preference>(preferenceKey)
        if (preference is IosProfilePreference && accounts.availabilityStatus != AVAILABLE) {
            preference.fragment = UserSettings::class.java.name
            preference.setSummary(R.string.user_settings_title)
        }
    }

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        val user = userManager.getUserInfo(UserHandle.myUserId()) ?: return
        preference.title = user.name
        preference.icon = Utils.getUserIcon(mContext, userManager, user)
    }
}
