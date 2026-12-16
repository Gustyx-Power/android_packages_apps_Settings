/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateUtils
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.settings.R
import com.android.settings.Utils
import com.android.settings.dashboard.DashboardFragment
import com.android.settingslib.utils.ThreadUtils
import java.time.ZoneId

/**
 * Every app of one day or of the whole week. A tap on a bar picks the day, a second one the week.
 */
class IosScreenTimeAppsFragment : DashboardFragment() {
    private class App(val label: CharSequence, val icon: Drawable?, val installed: Boolean)

    private var days: List<IosScreenTime.Day> = emptyList()
    private var apps: Map<String, App> = emptyMap()
    private var selected: Int? = IosScreenTime.DAYS - 1

    override fun getLogTag() = "IosScreenTimeApps"

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getPreferenceScreenResId() = R.xml.ios_screen_time_apps

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        savedInstanceState?.getInt(KEY_SELECTED, WEEK)?.let { selected = it.takeIf { it != WEEK } }
        chart().onSelect = { day ->
            selected = day.takeIf { it != selected }
            show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(KEY_SELECTED, selected ?: WEEK)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        val context = requireContext().applicationContext
        ThreadUtils.postOnBackgroundThread {
            val days = IosScreenTimeData.load(context)
            val apps = IosScreenTime.week(days).keys.associateWith { describe(context, it) }
            ThreadUtils.postOnMainThread {
                if (isAdded) {
                    this.days = days
                    this.apps = apps
                    show()
                }
            }
        }
    }

    private fun describe(context: Context, name: String): App {
        val packages = context.packageManager
        val info: ApplicationInfo =
            try {
                packages.getApplicationInfo(name, 0)
            } catch (e: PackageManager.NameNotFoundException) {
                return App(name, packages.defaultActivityIcon, installed = false)
            }
        return App(info.loadLabel(packages), Utils.getBadgedIcon(context, info), installed = true)
    }

    private fun chart() =
        requireNotNull(findPreference<IosScreenTimePreference>("ios_screen_time_days"))

    private fun show() {
        val day = selected?.let(days::getOrNull)
        val used = day?.apps ?: IosScreenTime.week(days)
        val label =
            day?.let {
                DateUtils.formatDateTime(
                    requireContext(),
                    it.date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    DateUtils.FORMAT_SHOW_WEEKDAY or
                        DateUtils.FORMAT_SHOW_DATE or
                        DateUtils.FORMAT_NO_YEAR,
                )
            } ?: getString(R.string.ios_screen_time_week)
        val time = if (day != null) day.total else days.mapNotNull { it.total }.sumOrNull()
        chart().show(days, label, time, selected)

        val list = requireNotNull(findPreference<PreferenceCategory>("ios_screen_time_apps"))
        list.removeAll()
        val ranked = IosScreenTime.ranked(used)
        list.isVisible = ranked.isNotEmpty()
        ranked.forEachIndexed { index, (name, spent) ->
            list.addPreference(row(name, spent, index))
        }
    }

    private fun List<Long>.sumOrNull() = if (isEmpty()) null else sum()

    private fun row(name: String, spent: Long, index: Int): Preference {
        val app = apps[name]
        return IosValuePreference(requireContext()).apply {
            key = "ios_screen_time_app_$name"
            order = index
            title = app?.label ?: name
            icon = app?.icon
            value = IosScreenTimeData.format(context, spent)
            if (app?.installed == true) intent = limit(name) else isSelectable = false
        }
    }

    /** The timer of the app where Digital Wellbeing is installed, otherwise App info. */
    private fun limit(name: String): Intent =
        IosScreenTimeData.systemIntent(
            requireContext(),
            Intent(Settings.ACTION_APP_USAGE_SETTINGS).putExtra(Intent.EXTRA_PACKAGE_NAME, name),
        )
            ?: Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", name, null),
            )

    private companion object {
        const val KEY_SELECTED = "ios_screen_time_selected"
        const val WEEK = -1
    }
}
