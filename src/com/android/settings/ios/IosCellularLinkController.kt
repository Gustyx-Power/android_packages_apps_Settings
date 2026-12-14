/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.content.Context
import android.telephony.SubscriptionManager
import androidx.lifecycle.LifecycleOwner
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.IccLockSettings
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import com.android.settings.core.SubSettingLauncher
import com.android.settings.network.telephony.MobileNetworkUtils
import com.android.settings.network.telephony.euicc.EuiccRepository
import com.android.settings.network.telephony.wificalling.WifiCallingRepository
import com.android.settings.wifi.calling.WifiCallingSettings
import com.android.settingslib.spa.framework.util.collectLatestWithLifecycle

/** Rows that open the Android screen for the data SIM, or that work without a SIM (eSIM). */
class IosCellularLinkController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    private var preference: Preference? = null
    private var wifiCallingReady = false

    override fun getAvailabilityStatus(): Int {
        val status = IosCellular.availability(mContext)
        return when (preferenceKey) {
            KEY_ESIM ->
                when {
                    status == UNSUPPORTED_ON_DEVICE || status == DISABLED_FOR_USER -> status
                    // Downloading an eSIM does not need an active SIM.
                    EuiccRepository(mContext).showEuiccSettings() -> AVAILABLE
                    else -> CONDITIONALLY_UNAVAILABLE
                }
            // The carrier decides whether Wi-Fi calling is offered; show it greyed otherwise.
            KEY_WIFI_CALLING ->
                if (status == AVAILABLE && !wifiCallingReady) DISABLED_DEPENDENT_SETTING else status
            else -> status
        }
    }

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun onViewCreated(viewLifecycleOwner: LifecycleOwner) {
        if (preferenceKey != KEY_WIFI_CALLING) return
        val subId = IosCellular.dataSubId(mContext)
        if (!SubscriptionManager.isValidSubscriptionId(subId)) return
        WifiCallingRepository(mContext, subId).wifiCallingReadyFlow().collectLatestWithLifecycle(
            viewLifecycleOwner
        ) { ready ->
            wifiCallingReady = ready
            preference?.let { updateState(it) }
        }
    }

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        preference.isEnabled = availabilityStatus == AVAILABLE
    }

    override fun handlePreferenceTreeClick(preference: Preference): Boolean {
        if (preference.key != preferenceKey) return false
        val subId = IosCellular.dataSubId(mContext)
        when (preferenceKey) {
            KEY_OPTIONS -> {
                val info =
                    mContext
                        .getSystemService(SubscriptionManager::class.java)
                        ?.getActiveSubscriptionInfo(subId) ?: return true
                MobileNetworkUtils.launchMobileNetworkSettings(mContext, info)
            }
            KEY_WIFI_CALLING ->
                launch(WifiCallingSettings::class.java.name, R.string.wifi_calling_settings_title)
            KEY_SIM_PIN -> launch(IccLockSettings::class.java.name, R.string.sim_lock_settings)
            // The eSIM row starts the intent from XML.
            else -> return false
        }
        return true
    }

    private fun launch(destination: String, title: Int) {
        SubSettingLauncher(mContext)
            .setDestination(destination)
            .setTitleRes(title)
            .setSourceMetricsCategory(SettingsEnums.MOBILE_NETWORK_LIST)
            .launch()
    }

    private companion object {
        const val KEY_OPTIONS = "ios_cellular_options"
        const val KEY_ESIM = "ios_esim"
        const val KEY_WIFI_CALLING = "ios_wifi_calling"
        const val KEY_SIM_PIN = "ios_sim_pin"
    }
}
