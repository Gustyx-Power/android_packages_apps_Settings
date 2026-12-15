/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.LocaleManager
import android.content.Context
import android.icu.text.DateFormat
import android.icu.text.LocaleDisplayNames
import android.icu.text.NumberFormat
import android.icu.text.SimpleDateFormat
import android.icu.util.Calendar
import android.provider.Settings
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.android.settingslib.widget.NormalPaddingMixin
import java.util.Date

/** Examples follow the system's regional extensions even when Settings has its own language. */
class IosRegionPreviewPreference(context: Context) :
    Preference(context), GroupSectionDividerMixin, NormalPaddingMixin {
    init {
        layoutResource = R.layout.ios_region_example
        isSelectable = false
        isPersistent = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val locale =
            context.getSystemService(LocaleManager::class.java)!!.systemLocales[0] ?: return
        val calendar = Calendar.getInstance(locale)
        val name =
            LocaleDisplayNames.getInstance(locale).keyValueDisplayName("calendar", calendar.type)
        // Automatic time format follows the system region, even with a Settings-only override.
        val use24Hours =
            when (Settings.System.getString(context.contentResolver, Settings.System.TIME_12_24)) {
                "12" -> false
                "24" -> true
                else -> android.text.format.DateFormat.is24HourLocale(locale)
            }
        val clock = if (use24Hours) "Hm" else "hm"
        val example = Date()
        val day = DateFormat.getDateInstance(DateFormat.LONG, locale)
        val time = DateFormat.getInstanceForSkeleton(clock, locale)
        val pattern = (day as? SimpleDateFormat)?.toPattern().orEmpty()
        (holder.findViewById(R.id.ios_region_example) as TextView).text =
            listOf(
                    name,
                    pattern,
                    day.format(example),
                    time.format(example),
                    NumberFormat.getCurrencyInstance(locale).format(1234.56),
                    NumberFormat.getInstance(locale).format(1234.56),
                )
                .filterNot { it.isNullOrBlank() }
                .joinToString("\n")
    }

    fun refresh() = notifyChanged()
}
