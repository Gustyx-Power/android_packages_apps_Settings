/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.telephony.SubscriptionManager
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceScreen
import com.android.settings.network.NetworkProviderSimListController
import com.android.settingslib.mobile.dataservice.SubscriptionInfoEntity

/**
 * SIM list of the Cellular page. Android's list controller hides the group without SIMs; here it
 * stays and shows a disabled "No SIM" row instead.
 */
class IosSimListController(context: Context, key: String) :
    NetworkProviderSimListController(context, key) {

    private var category: PreferenceCategory? = null

    override fun getAvailabilityStatus(): Int =
        when (val status = IosCellular.availability(mContext)) {
            DISABLED_DEPENDENT_SETTING -> AVAILABLE
            else -> status
        }

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        category = screen.findPreference(preferenceKey)
        updatePlaceholder()
    }

    override fun onAvailableSubInfoChanged(subInfoEntityList: List<SubscriptionInfoEntity>) {
        super.onAvailableSubInfoChanged(subInfoEntityList)
        updatePlaceholder()
    }

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        updatePlaceholder()
    }

    private fun updatePlaceholder() {
        // The repository reports SIMs asynchronously; also check active SIMs to avoid a flash.
        val noSim =
            availablePhysicalSubscriptions.isEmpty() &&
                !SubscriptionManager.isValidSubscriptionId(IosCellular.dataSubId(mContext))
        category?.findPreference<Preference>(KEY_NO_SIM)?.isVisible = noSim
    }

    private companion object {
        const val KEY_NO_SIM = "ios_no_sim"
    }
}
