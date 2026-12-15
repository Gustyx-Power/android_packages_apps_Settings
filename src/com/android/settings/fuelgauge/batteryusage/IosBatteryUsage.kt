/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge.batteryusage

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Daily battery use for the Battery page, in percent of a full charge.
 *
 * Only measured use counts. A slot without a measurement keeps its day out of the average, and a
 * day without any measurement has no bar.
 */
object IosBatteryUsage {

    const val DAYS = 7

    /** Two complete days are the least that can be called usual. */
    private const val MIN_AVERAGE_DAYS = 2

    /** Differences up to this many points are not worth a warning. */
    private const val SIMILAR_MARGIN = 5

    /** Android records the level every two hours. A longer pause can hide a charge. */
    private val MAX_SLOT: Duration = Duration.ofMinutes(150)

    /** A battery [percent] that was recorded at [time]. */
    data class Level(val time: Instant, val percent: Int)

    /** Use between two records, or a `null` [drop] when it could not be measured. */
    data class UsageSlot(val start: Instant, val end: Instant, val drop: Int?)

    /** Use on [date]: the whole day, and up to the current time of day. */
    data class DayUsage(val date: LocalDate, val total: Int?, val byNow: Int?)

    /**
     * [days] ends with today. [average] is the usual use up to this time of day. [start] and
     * [todayStart] tell how far back the measurements go overall and today.
     */
    data class DailyUsage(
        val days: List<DayUsage>,
        val today: Int?,
        val average: Int?,
        val start: Instant?,
        val todayStart: Instant?,
        val todayEnd: Instant?,
    )

    enum class Comparison {
        LOWER,
        SIMILAR,
        HIGHER,
    }

    /** Device components and app UIDs describe the same use. Only count the device components. */
    fun chargingUse(capacity: Double, components: List<Double?>): Int? {
        if (!capacity.isFinite() || capacity <= 0 || components.isEmpty()) return null
        var used = 0.0
        for (value in components) {
            if (value == null || !value.isFinite() || value < 0) return null
            used += value
        }
        return (used / capacity * 100).roundToInt()
    }

    /**
     * Turns recorded levels into slots.
     *
     * The level cannot tell how much was used while it rose, so [consumption] supplies the percent
     * the device consumed in that time, or `null` when Android has no record of it either.
     */
    fun toSlots(levels: List<Level>, consumption: (Instant, Instant) -> Int?): List<UsageSlot> =
        levels
            .distinctBy { it.time }
            .sortedBy { it.time }
            .zipWithNext { from, to ->
                val drop =
                    when {
                        from.percent !in 0..100 || to.percent !in 0..100 -> null
                        Duration.between(from.time, to.time) > MAX_SLOT -> null
                        to.percent > from.percent -> consumption(from.time, to.time)
                        else -> from.percent - to.percent
                    }
                UsageSlot(from.time, to.time, drop)
            }

    /** Sums up the [slots], which must not overlap, per calendar day in [zone]. */
    fun summarize(slots: List<UsageSlot>, now: Instant, zone: ZoneId): DailyUsage {
        val today = now.atZone(zone).toLocalDate()
        val timeOfDay = now.atZone(zone).toLocalTime()
        val measured =
            slots
                .filter { it.drop != null && it.drop >= 0 && it.end > it.start && it.start < now }
                .sortedBy { it.start }

        val completeByNow = mutableListOf<Int>()
        val days =
            (DAYS - 1 downTo 0).map { ago ->
                val date = today.minusDays(ago.toLong())
                val midnight = date.atStartOfDay(zone).toInstant()
                val cutoff = if (ago == 0) now else date.atTime(timeOfDay).atZone(zone).toInstant()
                val end = date.plusDays(1).atStartOfDay(zone).toInstant()
                val byNow = sum(measured, midnight, cutoff)
                if (ago > 0 && byNow != null && covers(measured, midnight, cutoff)) {
                    completeByNow += byNow
                }
                DayUsage(date, sum(measured, midnight, minOf(end, now)), byNow)
            }

        val todayMidnight = today.atStartOfDay(zone).toInstant()
        val todaySlots = measured.filter { it.end > todayMidnight }
        return DailyUsage(
            days = days,
            today = days.last().total,
            average =
                completeByNow
                    .takeIf {
                        it.size >= MIN_AVERAGE_DAYS && covers(todaySlots, todayMidnight, now)
                    }
                    ?.let { (it.sum().toDouble() / it.size).roundToInt() },
            start = measured.minOfOrNull { it.start },
            todayStart = todaySlots.firstOrNull()?.let { maxOf(it.start, todayMidnight) },
            todayEnd = todaySlots.maxOfOrNull { minOf(it.end, now) },
        )
    }

    /** How [today] compares with the [average], or `null` when there is nothing to compare. */
    fun compare(today: Int?, average: Int?): Comparison? =
        when {
            today == null || average == null -> null
            today > average + SIMILAR_MARGIN -> Comparison.HIGHER
            today < average - SIMILAR_MARGIN -> Comparison.LOWER
            else -> Comparison.SIMILAR
        }

    /** Use between [from] and [to]. A slot that crosses the border counts by its share of time. */
    private fun sum(slots: List<UsageSlot>, from: Instant, to: Instant): Int? {
        var found = false
        var total = 0.0
        for (slot in slots) {
            val start = maxOf(slot.start, from)
            val end = minOf(slot.end, to)
            if (end <= start) continue
            found = true
            val share =
                Duration.between(start, end).toMillis().toDouble() /
                    Duration.between(slot.start, slot.end).toMillis()
            total += requireNotNull(slot.drop) * share
        }
        return if (found) total.roundToInt() else null
    }

    /** Whether [slots] leave no gap between [from] and [to]. */
    private fun covers(slots: List<UsageSlot>, from: Instant, to: Instant): Boolean {
        var reached = from
        for (slot in slots) {
            if (slot.end <= reached) continue
            if (slot.start > reached) return false
            reached = slot.end
            if (reached >= to) return true
        }
        return reached >= to
    }
}
