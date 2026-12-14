/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.telephony.SubscriptionManager
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment

/** Cellular page opened from the homepage row. */
class IosCellularFragment : DashboardFragment() {

    private val subscriptionsChanged =
        object : SubscriptionManager.OnSubscriptionsChangedListener() {
            override fun onSubscriptionsChanged() {
                // A SIM was inserted, removed, or switched: enable or disable the rows.
                if (isAdded) updatePreferenceStates()
            }
        }

    override fun getLogTag() = "IosCellular"

    override fun getMetricsCategory() = SettingsEnums.MOBILE_NETWORK_LIST

    override fun getPreferenceScreenResId() = R.xml.ios_cellular

    override fun onStart() {
        super.onStart()
        requireContext()
            .getSystemService(SubscriptionManager::class.java)
            ?.addOnSubscriptionsChangedListener(requireContext().mainExecutor, subscriptionsChanged)
    }

    override fun onStop() {
        requireContext()
            .getSystemService(SubscriptionManager::class.java)
            ?.removeOnSubscriptionsChangedListener(subscriptionsChanged)
        super.onStop()
    }
}
