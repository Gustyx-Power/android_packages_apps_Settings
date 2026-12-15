/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.bluetooth.AvailableMediaBluetoothDeviceUpdater
import com.android.settings.bluetooth.BluetoothDevicePreference
import com.android.settings.bluetooth.BluetoothDevicePreference.SortType.TYPE_NO_SORT
import com.android.settings.bluetooth.BluetoothDeviceUpdater
import com.android.settings.bluetooth.ConnectedBluetoothDeviceUpdater
import com.android.settings.bluetooth.SavedBluetoothDeviceUpdater
import com.android.settings.bluetooth.Utils
import com.android.settings.connecteddevice.DevicePreferenceCallback
import com.android.settingslib.Utils.isAudioModeOngoingCall
import com.android.settingslib.bluetooth.BluetoothCallback
import com.android.settingslib.bluetooth.CachedBluetoothDevice
import com.android.settingslib.utils.ThreadUtils

/** One list for saved, connected and media devices, scoped to the visible dashboard. */
class IosBluetoothDevicesController(screen: PreferenceScreen) :
    DefaultLifecycleObserver, BluetoothCallback {
    private val context = screen.context
    private val group = requireNotNull(screen.findPreference<PreferenceCategory>("ios_bt_devices"))
    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val users = context.getSystemService(UserManager::class.java)!!
    private val events = Utils.getLocalBtManager(context)?.eventManager
    private val handler = Handler(Looper.getMainLooper())
    private var devices: Devices? = null

    init {
        group.isVisible = false
    }

    private fun restricted() =
        users.hasUserRestriction(UserManager.DISALLOW_BLUETOOTH) ||
            users.hasUserRestriction(UserManager.DISALLOW_CONFIG_BLUETOOTH)

    override fun onStart(owner: LifecycleOwner) {
        if (events == null || adapter == null) return
        events.registerCallback(this)
        onBluetoothStateChanged(adapter.state)
    }

    override fun onStop(owner: LifecycleOwner) {
        events?.unregisterCallback(this)
        clear()
    }

    override fun onBluetoothStateChanged(bluetoothState: Int) {
        if (bluetoothState != BluetoothAdapter.STATE_ON || restricted()) {
            clear()
        } else if (devices == null) {
            val current = Devices()
            devices = current
            current.updaters.forEach {
                it.setPrefContext(context)
                it.registerCallback()
            }
            onAudioModeChanged()
        }
    }

    override fun onAudioModeChanged() {
        val current = devices ?: return
        ThreadUtils.postOnBackgroundThread {
            val calling = isAudioModeOngoingCall(context)
            handler.post {
                if (devices === current) {
                    current.connected.setIsOngoingCall(calling)
                    current.media.setIsOngoingCall(calling)
                    current.connected.forceUpdate()
                    current.media.forceUpdate()
                }
            }
        }
    }

    private fun clear() {
        val previous = devices ?: return
        devices = null
        previous.updaters.forEach { it.unregisterCallback() }
        handler.removeCallbacks(previous)
        group.removeAll()
        group.isVisible = false
    }

    // Build fresh updater maps on restart. A bond can disappear while the page is stopped.
    private inner class Devices : DevicePreferenceCallback, Runnable {
        private val rows =
            IosBluetoothDevices<BluetoothDevice, BluetoothDevicePreference>(
                { it.bluetoothDevice.device },
                { it.bluetoothDevice.isConnected },
            )
        private val metrics = SettingsEnums.BLUETOOTH_FRAGMENT
        val connected =
            object : ConnectedBluetoothDeviceUpdater(context, this@Devices, metrics) {
                override fun addPreference(cachedDevice: CachedBluetoothDevice) {
                    // Keep the base updater's details listener instead of turning the row into a
                    // link.
                    super.addPreference(cachedDevice, TYPE_NO_SORT)
                }
            }
        val media =
            object : AvailableMediaBluetoothDeviceUpdater(context, this@Devices, metrics) {
                override fun addPreference(cachedDevice: CachedBluetoothDevice) {
                    super.addPreference(cachedDevice, TYPE_NO_SORT)
                }
            }
        val updaters =
            listOf<BluetoothDeviceUpdater>(
                connected,
                media,
                SavedBluetoothDeviceUpdater(context, this, false, metrics),
            )

        override fun onDeviceAdded(preference: Preference) {
            val row = preference as BluetoothDevicePreference
            row.widgetLayoutResource = R.layout.ios_bluetooth_info
            row.setOnPreferenceClickListener {
                if (devices === this && !restricted()) row.onClicked()
                true
            }
            rows.add(row)
            scheduleUpdate()
        }

        override fun onDeviceRemoved(preference: Preference) {
            rows.remove(preference as BluetoothDevicePreference)
            scheduleUpdate()
        }

        private fun scheduleUpdate() {
            // Coalesce changes from all three updaters for the same Bluetooth event.
            if (!handler.hasCallbacks(this)) handler.post(this)
        }

        override fun run() {
            if (devices !== this) return
            val visible = rows.visible(adapter?.isEnabled == true, restricted())
            for (i in group.preferenceCount - 1 downTo 0) {
                val old = group.getPreference(i)
                if (visible.none { it === old }) group.removePreference(old)
            }
            visible.forEachIndexed { index, row ->
                row.order = index
                if (row.parent == null) group.addPreference(row)
            }
            group.isVisible = visible.isNotEmpty()
        }
    }
}
