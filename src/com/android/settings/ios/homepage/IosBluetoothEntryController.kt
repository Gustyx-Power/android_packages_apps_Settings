/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.homepage

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import com.android.settings.ios.IosHomepagePreference
import com.android.settingslib.core.lifecycle.LifecycleObserver
import com.android.settingslib.core.lifecycle.events.OnStart
import com.android.settingslib.core.lifecycle.events.OnStop

/** Homepage Bluetooth row; the status is "On" or "Off". */
class IosBluetoothEntryController(context: Context, key: String) :
    BasePreferenceController(context, key), LifecycleObserver, OnStart, OnStop {

    private val adapter: BluetoothAdapter? =
        mContext.getSystemService(BluetoothManager::class.java)?.adapter
    private var preference: IosHomepagePreference? = null
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = updateStatus()
    }

    override fun getAvailabilityStatus() =
        if (mContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH) &&
            adapter != null
        ) AVAILABLE
        else UNSUPPORTED_ON_DEVICE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
        updateStatus()
    }

    override fun onStart() {
        if (!registered) {
            mContext.registerReceiver(
                receiver,
                IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
                Context.RECEIVER_EXPORTED,
            )
            registered = true
        }
        updateStatus()
    }

    override fun onStop() {
        if (registered) {
            mContext.unregisterReceiver(receiver)
            registered = false
        }
    }

    private fun updateStatus() {
        val on = adapter?.isEnabled == true
        preference?.setStatus(
            mContext.getString(if (on) R.string.switch_on_text else R.string.switch_off_text)
        )
    }

    // The destination page already indexes this title; avoid a duplicate search result.
    override fun updateNonIndexableKeys(keys: MutableList<String>) {
        keys += preferenceKey
    }
}
