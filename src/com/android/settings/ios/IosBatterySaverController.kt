/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.os.PowerManager
import androidx.preference.PreferenceScreen
import androidx.preference.TwoStatePreference
import com.android.settings.R
import com.android.settings.core.TogglePreferenceController
import com.android.settings.fuelgauge.BatterySaverReceiver
import com.android.settingslib.core.lifecycle.LifecycleObserver
import com.android.settingslib.core.lifecycle.events.OnStart
import com.android.settingslib.core.lifecycle.events.OnStop
import com.android.settingslib.fuelgauge.BatterySaverLogging.SAVER_ENABLED_SETTINGS
import com.android.settingslib.fuelgauge.BatterySaverUtils

/**
 * Battery Saver switch on the Battery page, with the rules of the main switch on the Battery Saver
 * page: Android turns the saver off and locks it while the phone is plugged in.
 */
class IosBatterySaverController(context: Context, key: String) :
    TogglePreferenceController(context, key),
    LifecycleObserver,
    OnStart,
    OnStop,
    BatterySaverReceiver.BatterySaverListener {

    private val powerManager = requireNotNull(mContext.getSystemService(PowerManager::class.java))
    private val receiver = BatterySaverReceiver(mContext).also { it.setBatterySaverListener(this) }
    private var preference: TwoStatePreference? = null

    override fun getAvailabilityStatus() = AVAILABLE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun onStart() = receiver.setListening(true)

    override fun onStop() = receiver.setListening(false)

    override fun isChecked() = powerManager.isPowerSaveMode

    override fun setChecked(isChecked: Boolean) =
        BatterySaverUtils.setPowerSaveMode(
            mContext,
            isChecked,
            /* needFirstTimeWarning= */ false,
            SAVER_ENABLED_SETTINGS,
        )

    override fun onPowerSaveModeChanged() {
        preference?.isChecked = isChecked
    }

    override fun onBatteryChanged(pluggedIn: Boolean) {
        preference?.isEnabled = !pluggedIn
    }

    override fun getSliceHighlightMenuRes() = R.string.menu_key_battery
}
