/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.core.TogglePreferenceController
import com.android.settings.network.MobileDataEnabledListener
import com.android.settings.network.telephony.MobileNetworkUtils

/** Mobile data switch for the data SIM. It changes the setting the same way as Android. */
class IosMobileDataController(context: Context, key: String) :
    TogglePreferenceController(context, key),
    DefaultLifecycleObserver,
    MobileDataEnabledListener.Client {

    private val listener = MobileDataEnabledListener(context, this)
    private var preference: Preference? = null

    override fun getAvailabilityStatus() = IosCellular.availability(mContext)

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun onStart(owner: LifecycleOwner) {
        listener.start(IosCellular.dataSubId(mContext))
    }

    override fun onStop(owner: LifecycleOwner) {
        listener.stop()
    }

    override fun onMobileDataEnabledChange() {
        preference?.let { updateState(it) }
    }

    override fun isChecked(): Boolean {
        val subId = IosCellular.dataSubId(mContext)
        if (!SubscriptionManager.isValidSubscriptionId(subId)) return false
        return mContext
            .getSystemService(TelephonyManager::class.java)
            ?.createForSubscriptionId(subId)
            ?.isDataEnabledForReason(TelephonyManager.DATA_ENABLED_REASON_USER) == true
    }

    override fun setChecked(isChecked: Boolean): Boolean {
        val subId = IosCellular.dataSubId(mContext)
        if (!SubscriptionManager.isValidSubscriptionId(subId)) return false
        MobileNetworkUtils.setMobileDataEnabled(mContext, subId, isChecked, false)
        return true
    }

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        preference.isEnabled = availabilityStatus == AVAILABLE
    }

    override fun getSliceHighlightMenuRes() = R.string.menu_key_network

    override fun isSliceable() = false
}
