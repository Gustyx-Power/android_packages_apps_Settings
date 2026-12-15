/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.util.AttributeSet
import android.widget.SeekBar
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.display.BrightnessLevelPreference
import com.android.settingslib.RestrictedPreference

/** Keep the original restricted row for admin help. Catalyst owns the brightness notifications. */
class IosBrightnessPreference(context: Context, attrs: AttributeSet) :
    RestrictedPreference(context, attrs) {
    val inline = IosPages.isEnabled(context)
    private val brightness by lazy { BrightnessLevelPreference().storage(context) }
    private var tracking = false

    init {
        if (inline) layoutResource = R.layout.ios_brightness
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        if (!inline) return
        val slider = holder.findViewById(R.id.ios_brightness) as SeekBar
        slider.isEnabled = isEnabled && !isDisabledByAdmin
        if (!tracking) slider.progress = brightness.getInt(BrightnessLevelPreference.KEY) ?: 0
        slider.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(view: SeekBar) {
                    tracking = true
                }

                override fun onStopTrackingTouch(view: SeekBar) {
                    tracking = false
                    view.progress =
                        brightness.getInt(BrightnessLevelPreference.KEY) ?: view.progress
                }

                override fun onProgressChanged(view: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser && view.isEnabled)
                        brightness.setInt(BrightnessLevelPreference.KEY, progress)
                }
            }
        )
    }
}
