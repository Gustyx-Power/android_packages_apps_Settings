/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.os.Build
import android.util.AttributeSet
import androidx.preference.Preference
import com.android.settings.R

/** Keep the value column visible even when a device identifier is unavailable. */
class IosAboutValuePreference(context: Context, attrs: AttributeSet) : Preference(context, attrs) {
    init {
        layoutResource = R.layout.ios_about_value
        isSingleLineTitle = false
    }

    override fun getSummary(): CharSequence =
        super.getSummary()?.takeUnless { it.isBlank() || it == Build.UNKNOWN }
            ?: context.getString(R.string.ios_empty_value)
}
