/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.homepage

import android.content.Context
import android.os.UserHandle
import android.os.UserManager
import androidx.preference.PreferenceScreen
import com.android.settings.accounts.AccountScreen.Companion.getAccountScreenTitle
import com.android.settings.accounts.TopLevelAccountEntryPreferenceController
import com.android.settings.core.BasePreferenceController
import com.android.settings.ios.IosProfilePreference
import com.android.settings.users.UserSettings
import com.android.settingslib.Utils

/**
 * Owner card on the homepage. It keeps the accounts entry key and destination, shows the
 * current user's name and photo, and moves the accounts title into the subtitle. When the
 * accounts entry is unavailable the card still shows and opens the Users page.
 */
class IosProfileController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    private val accounts = TopLevelAccountEntryPreferenceController(context, key)
    private val userManager = mContext.getSystemService(UserManager::class.java)!!
    private var preference: IosProfilePreference? = null

    override fun getAvailabilityStatus() = AVAILABLE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
        preference?.apply {
            if (accounts.availabilityStatus != AVAILABLE) {
                fragment = UserSettings::class.java.name
            }
            summary = mContext.getString(mContext.getAccountScreenTitle())
        }
    }

    override fun updateState(preference: androidx.preference.Preference) {
        super.updateState(preference)
        val user = userManager.getUserInfo(UserHandle.myUserId()) ?: return
        preference.title = user.name
        preference.icon = Utils.getUserIcon(mContext, userManager, user)
    }
}
