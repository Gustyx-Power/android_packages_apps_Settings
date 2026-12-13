/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.homepage

import android.content.Context
import android.content.pm.PackageManager
import androidx.lifecycle.LifecycleOwner
import androidx.preference.PreferenceScreen
import com.android.settings.core.BasePreferenceController
import com.android.settings.ios.IosHomepagePreference
import com.android.settings.wifi.WifiSummaryRepository
import com.android.settingslib.spa.framework.util.collectLatestWithLifecycle

/** Homepage Wi-Fi row; the status is the connected network, "Not connected" or "Off". */
class IosWifiEntryController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    private var preference: IosHomepagePreference? = null

    override fun getAvailabilityStatus() =
        if (mContext.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)) AVAILABLE
        else UNSUPPORTED_ON_DEVICE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun onViewCreated(viewLifecycleOwner: LifecycleOwner) {
        WifiSummaryRepository(mContext).summaryFlow().collectLatestWithLifecycle(viewLifecycleOwner) {
            preference?.setStatus(it)
        }
    }

    // The destination page already indexes this title; avoid a duplicate search result.
    override fun updateNonIndexableKeys(keys: MutableList<String>) {
        keys += preferenceKey
    }
}
