/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge.batteryusage

import android.app.settings.SettingsEnums
import android.content.Context
import android.graphics.drawable.Drawable
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import com.android.internal.os.PowerProfile
import com.android.settings.R
import com.android.settings.Utils
import com.android.settings.core.BasePreferenceController
import com.android.settings.fuelgauge.AdvancedPowerUsageDetail
import com.android.settings.fuelgauge.BatteryUtils
import com.android.settings.fuelgauge.IosBatteryHeaderPreference
import com.android.settings.fuelgauge.batteryusage.IosBatteryUsage.DailyUsage
import com.android.settings.fuelgauge.batteryusage.IosBatteryUsage.Level
import com.android.settings.ios.IosValuePreference
import com.android.settings.overlay.FeatureFactory
import java.time.Instant
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Fills the Daily Usage card from the records Android already keeps.
 *
 * The bars use the battery levels of the last seven days. Rows use the same interval and two
 * independent breakdowns as the initial Battery usage page.
 */
class IosDailyUsageController
@JvmOverloads
constructor(context: Context, key: String, private val io: CoroutineDispatcher = Dispatchers.IO) :
    BasePreferenceController(context, key) {

    private lateinit var group: PreferenceGroup
    private lateinit var chart: IosDailyUsagePreference
    private var header: IosBatteryHeaderPreference? = null

    private class AppRow(
        val entry: BatteryDiffEntry,
        val label: String,
        val icon: Drawable,
        val share: String,
        val description: String,
        val opensDetail: Boolean,
        val period: String,
    )

    override fun getAvailabilityStatus(): Int {
        val enabled = FeatureFactory.featureFactory.powerUsageFeatureProvider.isBatteryUsageEnabled
        return if (enabled && Utils.isBatteryPresent(mContext)) AVAILABLE_UNSEARCHABLE
        else UNSUPPORTED_ON_DEVICE
    }

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        group = requireNotNull(screen.findPreference(preferenceKey))
        chart = requireNotNull(screen.findPreference(KEY_CHART))
        header = screen.findPreference(KEY_HEADER)
    }

    override fun onViewCreated(viewLifecycleOwner: LifecycleOwner) {
        if (!isAvailable) return
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { showUsage() }
                launch { showApps(withContext(io) { loadApps() }) }
            }
        }
    }

    private suspend fun showUsage() {
        val now = Instant.now()
        val (usage, lastFull) =
            withContext(io) { loadUsage(now) to DatabaseUtils.getLastFullChargeTime(mContext) }
        chart.setUsage(usage, now)
        header?.lastFullCharge =
            lastFull
                .takeIf { it in 1..now.toEpochMilli() }
                ?.let { mContext.getString(R.string.ios_last_full_charge, formatMoment(it)) }
    }

    private fun loadUsage(now: Instant): DailyUsage {
        val calendar = Calendar.getInstance()
        val recorded =
            DatabaseUtils.getBatteryEvents(
                    mContext,
                    calendar,
                    /* rawStartTimestamp= */ 0,
                    DatabaseUtils.BATTERY_LEVEL_RECORD_EVENTS,
                )
                .map { Level(Instant.ofEpochMilli(it.timestamp), it.batteryLevel) }
                .filter { it.time < now }
        val intent = com.android.settingslib.fuelgauge.BatteryUtils.getBatteryIntent(mContext)
        val current = intent?.let { Level(now, com.android.settingslib.Utils.getBatteryLevel(it)) }
        // Without any record the current level has nothing to be compared with.
        val levels = if (recorded.isEmpty()) emptyList() else recorded + listOfNotNull(current)

        val usageSlots by lazy { DatabaseUtils.getBatteryUsageSlots(mContext, calendar, 0) }
        val capacity by lazy { PowerProfile(mContext).batteryCapacity }
        val slots =
            IosBatteryUsage.toSlots(levels) { from, to ->
                consumption(usageSlots, capacity, from, to)
            }
        return IosBatteryUsage.summarize(slots, now, ZoneId.systemDefault())
    }

    /** Do not attribute the whole of a longer interval to a shorter charge inside it. */
    private fun consumption(
        slots: List<BatteryUsageSlot>,
        capacity: Double,
        from: Instant,
        to: Instant,
    ): Int? {
        val slot =
            slots.find {
                it.startTimestamp == from.toEpochMilli() && it.endTimestamp == to.toEpochMilli()
            } ?: return null
        return IosBatteryUsage.chargingUse(
            capacity,
            slot.systemUsageList.map { if (it.hasConsumePower()) it.consumePower else null },
        )
    }

    private suspend fun loadApps(): List<AppRow> {
        val loaded = CompletableDeferred<Map<Long, BatteryDiffData>?>()
        val levels =
            DataProcessManager.getBatteryLevelData(
                mContext,
                /* lifecycle= */ null,
                UserIdsSeries(mContext, /* isNonUIRequest= */ false),
                /* isFromPeriodJob= */ false,
            ) {
                loaded.complete(it)
            }
        val perSlot = withTimeoutOrNull(LOAD_TIMEOUT_MS) { loaded.await() }
        if (perSlot.isNullOrEmpty()) return emptyList()
        val usage =
            DataProcessor.generateBatteryUsageMap(mContext, perSlot, levels) ?: return emptyList()
        val all = BatteryChartViewModel.SELECTED_INDEX_ALL
        val data = usage[all]?.get(all) ?: return emptyList()
        val range = levels?.dailyBatteryLevels?.timestamps
        val period =
            if (
                range != null &&
                    range.size >= 2 &&
                    range.first() > 0 &&
                    range.last() > range.first()
            ) {
                mContext.getString(
                    R.string.battery_usage_timestamps_hyphen,
                    formatMoment(range.first()),
                    formatMoment(range.last()),
                )
            } else {
                mContext.getString(R.string.battery_usage_since_last_full_charge)
            }
        // Compare the actual energy, not percentages with different denominators.
        return (data.appDiffEntryList + data.systemDiffEntryList)
            .asSequence()
            .filter {
                it.key !in COMBINED_ENTRIES &&
                    it.percentage >= BatteryDiffData.SMALL_PERCENTAGE_THRESHOLD
            }
            .sortedByDescending { it.mConsumePower }
            .mapNotNull { entry ->
                val icon = entry.appIcon ?: return@mapNotNull null
                val label = entry.appLabel?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val share =
                    Utils.formatPercentage(
                        entry.percentage + entry.adjustPercentageOffset,
                        /* round= */ true,
                    )
                val category =
                    mContext.getString(
                        if (entry.isSystemEntry) R.string.ios_usage_system_share
                        else R.string.ios_usage_app_share
                    )
                val duration =
                    BatteryUtils.buildBatteryUsageTimeSummary(
                            mContext,
                            entry.isSystemEntry,
                            entry.mForegroundUsageTimeInMs,
                            entry.mBackgroundUsageTimeInMs + entry.mForegroundServiceUsageTimeInMs,
                            entry.mScreenOnTimeInMs,
                        )
                        .substringBefore('\n')
                AppRow(
                    entry,
                    label,
                    icon,
                    share,
                    if (duration.isEmpty()) category
                    else mContext.getString(R.string.ios_usage_duration, category, duration),
                    entry.validForRestriction(),
                    period,
                )
            }
            .take(MAX_APPS)
            .toList()
    }

    private fun showApps(rows: List<AppRow>) {
        for (index in group.preferenceCount - 1 downTo 0) {
            val row = group.getPreference(index)
            if (row.key.startsWith(KEY_ROW_PREFIX)) group.removePreference(row)
        }
        if (rows.isEmpty()) return
        group.addPreference(
            IosUsageTitlePreference(group.context).apply {
                key = KEY_ROW_PREFIX + "title"
                order = FIRST_ROW_ORDER
                title = mContext.getString(R.string.ios_usage_activity_title, rows.first().period)
            }
        )
        rows.forEachIndexed { index, app ->
            group.addPreference(
                IosValuePreference(group.context).apply {
                    key = KEY_ROW_PREFIX + app.entry.key
                    order = FIRST_ROW_ORDER + 1 + index
                    title = app.label
                    icon = app.icon
                    value = app.share
                    summary = app.description
                    isSelectable = app.opensDetail
                    if (app.opensDetail) {
                        setOnPreferenceClickListener {
                            openDetail(it.context, app)
                            true
                        }
                    }
                }
            )
        }
    }

    private fun openDetail(context: Context, app: AppRow) {
        AdvancedPowerUsageDetail.startBatteryDetailPage(
            context,
            SettingsEnums.FUELGAUGE_POWER_USAGE_SUMMARY_V2,
            app.entry,
            app.share,
            app.period,
            /* showTimeInformation= */ true,
            /* anomalyHintPrefKey= */ null,
            /* anomalyHintText= */ null,
        )
    }

    private fun formatTime(time: Long) = DateFormat.getTimeFormat(mContext).format(Date(time))

    /** "09:41" today, otherwise with the date. */
    private fun formatMoment(time: Long): CharSequence =
        if (DateUtils.isToday(time)) formatTime(time)
        else
            DateUtils.formatDateTime(
                mContext,
                time,
                DateUtils.FORMAT_SHOW_DATE or
                    DateUtils.FORMAT_SHOW_TIME or
                    DateUtils.FORMAT_ABBREV_MONTH,
            )

    private companion object {
        const val KEY_CHART = "ios_daily_usage_chart"
        const val KEY_HEADER = "battery_header_text"
        const val KEY_ROW_PREFIX = "ios_usage_row_"
        const val FIRST_ROW_ORDER = 10
        const val MAX_APPS = 3
        const val LOAD_TIMEOUT_MS = 15_000L
        val COMBINED_ENTRIES =
            setOf(
                BatteryDiffEntry.SYSTEM_APPS_KEY,
                BatteryDiffEntry.UNINSTALLED_APPS_KEY,
                BatteryDiffEntry.OTHERS_KEY,
            )
    }
}
