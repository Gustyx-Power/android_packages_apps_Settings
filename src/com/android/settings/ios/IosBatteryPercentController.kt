/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import com.android.settings.R
import com.android.settings.Utils
import com.android.settings.core.TogglePreferenceController
import lineageos.providers.LineageSettings

/**
 * Battery percentage in the status bar.
 *
 * LineageOS hides the Android setting and keeps a mode of its own: hidden, inside the icon or next
 * to it. The switch uses the number inside the icon; the position can still be changed under
 * Status bar, and switching off and on again returns to the icon.
 */
class IosBatteryPercentController(context: Context, key: String) :
    TogglePreferenceController(context, key) {

    override fun getAvailabilityStatus() =
        if (Utils.isBatteryPresent(mContext)) AVAILABLE else UNSUPPORTED_ON_DEVICE

    override fun isChecked() =
        LineageSettings.System.getInt(
            mContext.contentResolver,
            LineageSettings.System.STATUS_BAR_SHOW_BATTERY_PERCENT,
            MODE_HIDDEN,
        ) != MODE_HIDDEN

    override fun setChecked(isChecked: Boolean) =
        LineageSettings.System.putInt(
            mContext.contentResolver,
            LineageSettings.System.STATUS_BAR_SHOW_BATTERY_PERCENT,
            if (isChecked) MODE_INSIDE else MODE_HIDDEN,
        )

    override fun getSliceHighlightMenuRes() = R.string.menu_key_battery

    private companion object {
        const val MODE_HIDDEN = 0
        const val MODE_INSIDE = 1
    }
}
