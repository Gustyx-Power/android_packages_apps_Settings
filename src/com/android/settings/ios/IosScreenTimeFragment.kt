/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.content.Intent
import android.provider.Settings
import androidx.preference.Preference
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settings.supervision.TopLevelSupervisionPreferenceController
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.utils.ThreadUtils

/** The time spent in apps this week and the ways to limit it. */
@SearchIndexable
class IosScreenTimeFragment : DashboardFragment() {
    override fun getLogTag() = "IosScreenTime"

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getPreferenceScreenResId() = R.xml.ios_screen_time

    override fun onResume() {
        super.onResume()
        showLimits()
        val context = requireContext().applicationContext
        ThreadUtils.postOnBackgroundThread {
            val days = IosScreenTimeData.load(context)
            ThreadUtils.postOnMainThread {
                if (isAdded) {
                    findPreference<IosScreenTimePreference>("ios_screen_time_week")
                        ?.show(
                            days,
                            getString(R.string.ios_screen_time_average),
                            IosScreenTime.average(days),
                            selected = null,
                        )
                }
            }
        }
    }

    /** The limits belong to other preinstalled apps. A row without its app stays hidden. */
    private fun showLimits() {
        val context = requireContext()
        val intents =
            mapOf(
                "ios_screen_time_timers" to Intent(WELLBEING + "APP_USAGE_DASHBOARD"),
                "ios_screen_time_bedtime" to Intent(Settings.ACTION_BEDTIME_SETTINGS),
                "ios_screen_time_focus" to Intent(WELLBEING + "FOCUS_MODE"),
                "ios_screen_time_wellbeing" to Intent(WELLBEING + "HOME"),
                "ios_screen_time_parents" to
                    Intent(Settings.ACTION_SUPERVISION_SETTINGS)
                        .setPackage(context.packageName)
                        .takeIf {
                            TopLevelSupervisionPreferenceController(context, "supervision")
                                .isAvailable
                        },
            )
        var any = false
        for ((key, intent) in intents) {
            val preference = findPreference<Preference>(key) ?: continue
            preference.intent = intent?.let { IosScreenTimeData.systemIntent(context, it) }
            if (key == "ios_screen_time_bedtime" && preference.intent == null) {
                preference.intent = IosScreenTimeData.systemIntent(context, bedtimePage())
            }
            preference.isVisible = preference.intent != null
            any = any || preference.isVisible
        }
        findPreference<Preference>("ios_screen_time_limits")?.isVisible = any
    }

    /** Digital Wellbeing disables the activity of the public action on some phones. */
    private fun bedtimePage() =
        Intent(Intent.ACTION_MAIN)
            .setClassName(
                "com.google.android.apps.wellbeing",
                "com.google.android.apps.wellbeing.winddown.ui.WindDownEntryActivity",
            )

    companion object {
        private const val WELLBEING = "com.google.android.apps.wellbeing.action."

        @JvmField val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.ios_screen_time)
    }
}
