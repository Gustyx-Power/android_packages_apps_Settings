/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import com.android.settings.R
import com.android.settings.ios.IosScreenTime.Event
import com.android.settings.ios.IosScreenTime.Kind
import java.time.Instant
import java.time.ZoneId

/** Reads the usage events and finds the pages that limit the use. */
object IosScreenTimeData {
    private const val SYSTEM_UI = "com.android.systemui"

    /** Takes a moment with a week of events, so call it in the background. */
    fun load(context: Context): List<IosScreenTime.Day> {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val start =
            Instant.ofEpochMilli(now)
                .atZone(zone)
                .toLocalDate()
                .minusDays(IosScreenTime.DAYS - 1L)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val events =
            context
                .getSystemService(UsageStatsManager::class.java)
                ?.queryEvents(start, now)
                ?.let(::read)
                .orEmpty()
        return IosScreenTime.days(events, now, zone, homeApps(context) + SYSTEM_UI)
    }

    private fun read(source: UsageEvents): List<Event> = buildList {
        val event = UsageEvents.Event()
        while (source.getNextEvent(event)) {
            val kind =
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> Kind.OPEN
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> Kind.CLOSE
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.DEVICE_SHUTDOWN,
                    UsageEvents.Event.DEVICE_STARTUP -> Kind.CLOSE_ALL
                    else -> continue
                }
            val app = event.packageName ?: continue
            add(Event(event.timeStamp, kind, app, "${event.className}#${event.instanceId}"))
        }
    }

    /** Settings declares a fallback home screen itself and is an app like any other here. */
    private fun homeApps(context: Context): Set<String> =
        context.packageManager
            .queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY,
            )
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName }
            .toSet()

    /** [intent] aimed at the preinstalled app that handles it, or null without one. */
    fun systemIntent(context: Context, intent: Intent): Intent? {
        val activity =
            context.packageManager
                .queryIntentActivities(intent, PackageManager.MATCH_SYSTEM_ONLY)
                .firstOrNull { it.activityInfo.exported }
                ?.activityInfo ?: return null
        return Intent(intent).setClassName(activity.packageName, activity.name)
    }

    /** "4h 37m", or with [spoken] "4 hours 37 minutes". Under a minute the seconds are shown. */
    fun format(context: Context, time: Long, spoken: Boolean = false): String {
        val seconds = time / 1000
        val hours = seconds / 3600
        val minutes = seconds % 3600 / 60
        if (spoken) {
            val parts = buildList {
                if (hours > 0) add(Measure(hours, MeasureUnit.HOUR))
                if (minutes > 0) add(Measure(minutes, MeasureUnit.MINUTE))
                if (isEmpty()) add(Measure(seconds, MeasureUnit.SECOND))
            }
            val locale = context.resources.configuration.locales[0]
            return MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE)
                .formatMeasures(*parts.toTypedArray())
        }
        // ICU writes "4 j, 37 mnt" in Indonesian, which is too wide for the chart and the rows.
        return when {
            hours > 0 && minutes > 0 ->
                context.getString(R.string.ios_screen_time_hours_minutes, hours, minutes)
            hours > 0 -> context.getString(R.string.ios_screen_time_hours, hours)
            minutes > 0 || seconds == 0L ->
                context.getString(R.string.ios_screen_time_minutes, minutes)
            else -> context.getString(R.string.ios_screen_time_seconds, seconds)
        }
    }
}
