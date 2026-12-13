/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.homepage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import com.android.settings.ios.IosHomepagePreference
import com.android.settingslib.Utils
import com.android.settingslib.core.lifecycle.LifecycleObserver
import com.android.settingslib.core.lifecycle.events.OnStart
import com.android.settingslib.core.lifecycle.events.OnStop

/** Homepage battery row; the status is the charge level ("80%"). */
class IosBatteryEntryController(context: Context, key: String) :
    BasePreferenceController(context, key), LifecycleObserver, OnStart, OnStop {

    private var preference: IosHomepagePreference? = null
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = update(intent)
    }

    override fun getAvailabilityStatus() =
        if (mContext.resources.getBoolean(R.bool.config_show_top_level_battery)) AVAILABLE
        else UNSUPPORTED_ON_DEVICE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun onStart() {
        if (!registered) {
            // ACTION_BATTERY_CHANGED is sticky: the current level arrives immediately.
            mContext.registerReceiver(
                receiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                Context.RECEIVER_EXPORTED,
            )?.let(::update)
            registered = true
        }
    }

    override fun onStop() {
        if (registered) {
            mContext.unregisterReceiver(receiver)
            registered = false
        }
    }

    private fun update(intent: Intent) {
        preference?.setStatus(Utils.formatPercentage(Utils.getBatteryLevel(intent)))
    }
}
