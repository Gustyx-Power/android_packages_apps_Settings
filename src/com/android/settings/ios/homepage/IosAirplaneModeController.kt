/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.homepage

import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import androidx.preference.PreferenceScreen
import com.android.settings.AirplaneModeEnabler
import com.android.settings.Utils
import com.android.settings.core.BasePreferenceController
import com.android.settings.ios.IosHomepagePreference
import com.android.settings.network.hasPairedWatchForAirplaneModeSync
import com.android.settings.network.isAirplaneModeEligible
import com.android.settingslib.core.lifecycle.LifecycleObserver
import com.android.settingslib.core.lifecycle.events.OnDestroy
import com.android.settingslib.core.lifecycle.events.OnStart
import com.android.settingslib.core.lifecycle.events.OnStop

/** Homepage airplane mode row with a switch that follows the global setting live. */
class IosAirplaneModeController(context: Context, key: String) :
    BasePreferenceController(context, key),
    LifecycleObserver,
    OnStart,
    OnStop,
    OnDestroy,
    AirplaneModeEnabler.OnAirplaneModeChangedListener {

    private val enabler = AirplaneModeEnabler(context, this)
    private var preference: IosHomepagePreference? = null

    // Same eligibility rules as AirplaneModePreferenceController on the network page.
    override fun getAvailabilityStatus() =
        if (mContext.isAirplaneModeEligible() && !mContext.hasPairedWatchForAirplaneModeSync()) {
            AVAILABLE
        } else {
            UNSUPPORTED_ON_DEVICE
        }

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
        preference?.setSwitchChecked(enabler.isAirplaneModeOn)
        // A switch row toggles in place; returning true also keeps TopLevelSettings from
        // treating the tap as navigation (two-pane highlight, duplicate-click guard).
        preference?.setOnPreferenceClickListener {
            toggle()
            true
        }
    }

    override fun onStart() {
        enabler.start()
        preference?.setSwitchChecked(enabler.isAirplaneModeOn)
    }

    override fun onStop() {
        enabler.stop()
    }

    override fun onDestroy() {
        // The enabler observes the global setting from construction on.
        enabler.close()
    }

    override fun onAirplaneModeChanged(isAirplaneModeOn: Boolean) {
        preference?.setSwitchChecked(isAirplaneModeOn)
    }

    private fun toggle() {
        if (enabler.isInEcmMode) {
            // Leaving emergency callback mode needs the phone app's confirmation.
            mContext.startActivity(
                Intent(TelephonyManager.ACTION_SHOW_NOTICE_ECM_BLOCK_OTHERS)
                    .setPackage(Utils.PHONE_PACKAGE_NAME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val turnOn = !enabler.isAirplaneModeOn
        enabler.setAirplaneMode(turnOn)
        preference?.setSwitchChecked(turnOn)
    }

    // The destination page already indexes this title; avoid a duplicate search result.
    override fun updateNonIndexableKeys(keys: MutableList<String>) {
        keys += preferenceKey
    }
}
