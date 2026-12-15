/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.content.Context
import android.util.AttributeSet
import android.widget.Toast
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.deviceinfo.batteryinfo.BatteryHealthPreferenceController
import com.android.settingslib.Utils
import com.google.android.material.slider.Slider
import lineageos.health.HealthInterface

/** The charge limit of LineageOS charging control, as one value from 80 to 100 percent. */
class IosChargeLimit(context: Context) {

    private val health: HealthInterface? =
        if (HealthInterface.isChargingControlSupported(context)) HealthInterface.getInstance(context)
        else null

    /** Only devices with fine grained control can stop at a level instead of a time. */
    val isSupported: Boolean
        get() = health?.allowFineGrainedSettings() == true

    /** The level at which charging stops, or [NO_LIMIT]. */
    fun read(): Int {
        val health = health ?: return NO_LIMIT
        return if (health.enabled && health.mode == HealthInterface.MODE_LIMIT) health.limit
        else NO_LIMIT
    }

    /** Applies [limit] and returns whether the system took it over. */
    fun write(limit: Int): Boolean {
        val health = health ?: return false
        if (limit >= NO_LIMIT) {
            // A schedule chosen in the full charging control settings is not a limit; keep it.
            if (health.enabled && health.mode == HealthInterface.MODE_LIMIT) {
                health.setEnabled(false)
            }
        } else {
            health.setLimit(limit)
            health.setMode(HealthInterface.MODE_LIMIT)
            health.setEnabled(true)
        }
        return read() == limit
    }

    companion object {
        const val MIN = 80
        const val NO_LIMIT = 100
        const val STEP = 5
    }
}

/** Charging page: the charge limit, the schedule of charging control and the charging speed. */
class IosChargingFragment : DashboardFragment() {
    override fun getLogTag() = "IosCharging"

    override fun getMetricsCategory() = SettingsEnums.FUELGAUGE_POWER_USAGE_SUMMARY_V2

    override fun getPreferenceScreenResId() = R.xml.ios_charging
}

/** Row on the Battery page; its value is the charge limit. */
class IosChargingEntryController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    private val limit = IosChargeLimit(mContext)

    override fun getAvailabilityStatus(): Int =
        if (HealthInterface.isChargingControlSupported(mContext)) AVAILABLE
        else UNSUPPORTED_ON_DEVICE

    override fun getSummary(): CharSequence? =
        if (limit.isSupported) Utils.formatPercentage(limit.read()) else null
}

/** Row on the Battery page for the battery information; its value is the reported health. */
class IosBatteryHealthController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    private val health = BatteryHealthPreferenceController(mContext, key)

    override fun getAvailabilityStatus() =
        if (com.android.settings.Utils.isBatteryPresent(mContext)) AVAILABLE
        else UNSUPPORTED_ON_DEVICE

    override fun updateState(preference: Preference) {
        val status = health.summary
        val known = status != mContext.getString(R.string.battery_health_unknown)
        preference.title =
            mContext.getString(if (known) R.string.ios_battery_health else R.string.battery_info)
        preference.summary = if (known) status else null
    }
}

/** Slider with the five charge limits, labeled like a ruler. */
class IosChargeLimitPreference(context: Context, attrs: AttributeSet) : Preference(context, attrs) {

    var limit: Int = IosChargeLimit.NO_LIMIT
        set(value) {
            if (field == value) return
            field = value
            notifyChanged()
        }

    var onLimitChosen: ((Int) -> Unit)? = null

    private val touchListener =
        object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) = Unit

            override fun onStopTrackingTouch(slider: Slider) = choose(slider.value.toInt())
        }

    init {
        layoutResource = R.layout.ios_charge_limit
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val slider = holder.findViewById(R.id.ios_charge_limit_slider) as Slider
        slider.clearOnChangeListeners()
        slider.clearOnSliderTouchListeners()
        slider.valueFrom = IosChargeLimit.MIN.toFloat()
        slider.valueTo = IosChargeLimit.NO_LIMIT.toFloat()
        slider.stepSize = IosChargeLimit.STEP.toFloat()
        slider.value = nearestStep(limit)
        slider.setLabelFormatter { Utils.formatPercentage(it.toInt()) }
        slider.isEnabled = isEnabled
        slider.addOnSliderTouchListener(touchListener)
        // Key and accessibility actions change the value without a touch.
        slider.addOnChangeListener { view, value, fromUser ->
            if (fromUser && !view.isPressed) choose(value.toInt())
        }
    }

    private fun choose(value: Int) {
        if (value == limit) return
        onLimitChosen?.invoke(value)
    }

    /** Charging control also accepts limits between the steps, or below them. */
    private fun nearestStep(value: Int): Float {
        val range = IosChargeLimit.MIN..IosChargeLimit.NO_LIMIT
        return range
            .step(IosChargeLimit.STEP)
            .minBy { kotlin.math.abs(it - value) }
            .toFloat()
    }
}

/** Keeps the slider and the note below it on what charging control reports. */
class IosChargeLimitController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    private val limit = IosChargeLimit(mContext)
    private var preference: IosChargeLimitPreference? = null
    private var note: Preference? = null

    override fun getAvailabilityStatus() =
        if (limit.isSupported) AVAILABLE else UNSUPPORTED_ON_DEVICE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference =
            screen.findPreference<IosChargeLimitPreference>(preferenceKey)?.apply {
                onLimitChosen = ::apply
            }
        note = screen.findPreference("ios_charge_limit_note")
        note?.isVisible = limit.isSupported
    }

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        show()
    }

    private fun apply(value: Int) {
        if (!limit.write(value)) {
            Toast.makeText(mContext, R.string.ios_charge_limit_failed, Toast.LENGTH_SHORT).show()
        }
        show()
    }

    private fun show() {
        val current = limit.read()
        preference?.limit = current
        note?.title =
            if (current == IosChargeLimit.NO_LIMIT) mContext.getString(R.string.ios_charge_limit_off)
            else
                mContext.getString(
                    R.string.ios_charge_limit_on,
                    Utils.formatPercentage(current),
                )
    }
}
