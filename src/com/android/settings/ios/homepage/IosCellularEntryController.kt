/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.homepage

import android.content.Context
import android.os.UserManager
import android.telephony.TelephonyManager
import com.android.settings.core.BasePreferenceController

/** Homepage mobile network row; opens the SIM list. */
class IosCellularEntryController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    override fun getAvailabilityStatus(): Int {
        val telephony = mContext.getSystemService(TelephonyManager::class.java)
        if (telephony?.isDataCapable != true) return UNSUPPORTED_ON_DEVICE
        val restricted = mContext.getSystemService(UserManager::class.java)
            ?.hasUserRestriction(UserManager.DISALLOW_CONFIG_MOBILE_NETWORKS) == true
        return if (restricted) DISABLED_FOR_USER else AVAILABLE
    }

    // The destination page already indexes this title; avoid a duplicate search result.
    override fun updateNonIndexableKeys(keys: MutableList<String>) {
        keys += preferenceKey
    }
}
