/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.os.Bundle
import androidx.preference.Preference
import com.android.settings.R
import com.android.settings.accounts.AccountScreen.Companion.getAccountScreenTitle
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.flags.Flags

/** Shortcuts from the profile card. The destination screens own accounts and sync settings. */
class IosAccountsFragment : DashboardFragment() {
    override fun getLogTag() = "IosAccounts"

    override fun getMetricsCategory() = SettingsEnums.ACCOUNT

    override fun getPreferenceScreenResId() = R.xml.ios_accounts

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        // Older configurations still manage accounts on the passwords screen itself.
        if (!Flags.enableAccountsAndBackupScreen()) {
            findPreference<Preference>("manage_accounts_screen")?.isVisible = false
            findPreference<Preference>("ios_autofill")
                ?.setTitle(requireContext().getAccountScreenTitle())
        }
    }

    override fun onResume() {
        super.onResume()
        // Accounts are added and removed on other screens.
        findPreference<Preference>(KEY_GOOGLE_ACCOUNT)?.isVisible =
            IosGoogleAccount.manageIntent(requireContext()) != null
    }

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        if (preference.key != KEY_GOOGLE_ACCOUNT) return super.onPreferenceTreeClick(preference)
        IosGoogleAccount.manageIntent(requireContext())?.let(::startActivity)
        return true
    }

    private companion object {
        const val KEY_GOOGLE_ACCOUNT = "ios_google_account"
    }
}
