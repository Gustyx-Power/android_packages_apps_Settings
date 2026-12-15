/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.util.AttributeSet
import android.view.View
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.core.view.isVisible
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.core.SubSettingLauncher
import com.android.settings.deviceinfo.batteryinfo.BatteryInfoFragment
import com.android.settingslib.Utils
import com.android.settingslib.fuelgauge.BatteryUtils
import com.android.settingslib.widget.NormalPaddingMixin

/**
 * Battery card with the level, the charging status and the time of the last full charge.
 *
 * [BatteryHeaderTextPreferenceController] supplies the status, so this takes the place of both the
 * progress bar and the status line of the Android page.
 */
class IosBatteryHeaderPreference(context: Context, attrs: AttributeSet) :
    BatteryHeaderTextPreference(context, attrs), NormalPaddingMixin {

    /** "Last fully charged" line, or `null` while it is unknown. */
    var lastFullCharge: CharSequence? = null
        set(value) {
            if (field == value) return
            field = value
            notifyChanged()
        }

    init {
        layoutResource = R.layout.ios_battery_header
        isSelectable = false
    }

    override fun onBindViewHolder(view: PreferenceViewHolder) {
        super.onBindViewHolder(view)
        val intent = BatteryUtils.getBatteryIntent(context)
        val level = intent?.let(Utils::getBatteryLevel) ?: 0

        (view.findViewById(R.id.ios_battery_percent) as TextView).text = largeNumber(level)
        (view.findViewById(android.R.id.progress) as ProgressBar).apply {
            progress = level
            progressTintList =
                context.getColorStateList(
                    levelColor(level, intent?.getIntExtra(BatteryManager.EXTRA_STATUS, 0) ?: 0)
                )
        }
        view.findViewById(R.id.text)?.apply { isVisible = !(this as TextView).text.isNullOrEmpty() }
        (view.findViewById(R.id.ios_battery_last_full) as TextView).apply {
            text = lastFullCharge
            isVisible = !lastFullCharge.isNullOrEmpty()
        }
        (view.findViewById(R.id.ios_battery_info) as ImageButton).setOnClickListener(::openInfo)
    }

    /** Draws the percent sign smaller than the number, wherever the locale puts it. */
    private fun largeNumber(level: Int): CharSequence {
        val text = SpannableString(Utils.formatPercentage(level))
        text.forEachIndexed { index, char ->
            if (!char.isDigit()) {
                text.setSpan(
                    RelativeSizeSpan(SIGN_SIZE),
                    index,
                    index + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        }
        return text
    }

    @ColorRes
    private fun levelColor(level: Int, status: Int): Int =
        when {
            status == BatteryManager.BATTERY_STATUS_CHARGING -> R.color.ios_switch_on
            context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true ->
                R.color.ios_icon_orange
            level <= LOW_LEVEL -> R.color.ios_red
            else -> R.color.ios_battery_level
        }

    private fun openInfo(view: View) {
        SubSettingLauncher(view.context)
            .setDestination(BatteryInfoFragment::class.java.name)
            .setTitleRes(R.string.battery_info)
            .setSourceMetricsCategory(
                android.app.settings.SettingsEnums.FUELGAUGE_POWER_USAGE_SUMMARY_V2
            )
            .launch()
    }

    private companion object {
        const val SIGN_SIZE = 0.55f
        const val LOW_LEVEL = 20
    }
}
