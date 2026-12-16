/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Turns the usage events of the system into the time spent in apps per day. */
object IosScreenTime {
    const val DAYS = 7

    private const val MINUTE = 60_000L
    private val AXIS_STEPS = longArrayOf(5, 15, 30, 60, 120, 180, 240, 360, 720)

    enum class Kind {
        /** An activity came to the front. */
        OPEN,

        /** An activity left the front. */
        CLOSE,

        /** The screen went off or the phone restarted, which can leave activities unclosed. */
        CLOSE_ALL,
    }

    /** [activity] tells apart several activities of one [app]. */
    class Event(val time: Long, val kind: Kind, val app: String, val activity: String)

    /** [total] is null for a day before the first record, which is not the same as no use. */
    class Day(val date: LocalDate, val total: Long?, val apps: Map<String, Long>)

    /**
     * The last [DAYS] days, oldest first, ending with the day of [now]. [events] must be in order.
     * Apps side by side count for both apps but only once for the day, and apps in [skip], such as
     * the home screen, not at all.
     */
    fun days(events: Iterable<Event>, now: Long, zone: ZoneId, skip: Set<String>): List<Day> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val dates = List(DAYS) { today.minusDays(DAYS - 1L - it) }
        // Local midnights, so days with a clock change have their real length.
        val starts =
            LongArray(DAYS + 1) {
                dates[0].plusDays(it.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
            }
        val totals = LongArray(DAYS)
        val apps = List(DAYS) { HashMap<String, Long>() }
        val open = HashMap<String, String>()
        var first: Long? = null
        var last = 0L

        fun advance(time: Long) {
            val front = open.values.toSet()
            if (front.isNotEmpty()) {
                for (day in 0 until DAYS) {
                    val spent = minOf(time, starts[day + 1]) - maxOf(last, starts[day])
                    if (spent <= 0) continue
                    totals[day] += spent
                    for (app in front) apps[day].merge(app, spent, Long::plus)
                }
            }
            last = time
        }

        for (event in events) {
            if (event.time > now) break
            if (first == null) first = event.time
            advance(event.time)
            when (event.kind) {
                Kind.OPEN -> if (event.app !in skip) open[event.activity] = event.app
                Kind.CLOSE -> open.remove(event.activity)
                Kind.CLOSE_ALL -> open.clear()
            }
        }
        advance(now)
        val start = first
        return List(DAYS) { day ->
            val recorded = start != null && start < starts[day + 1]
            Day(dates[day], if (recorded) totals[day] else null, apps[day])
        }
    }

    /** The average of the recorded days, or null if there are none. */
    fun average(days: List<Day>): Long? {
        val totals = days.mapNotNull { it.total }
        return if (totals.isEmpty()) null else totals.sum() / totals.size
    }

    fun week(days: List<Day>): Map<String, Long> {
        val sum = HashMap<String, Long>()
        for (day in days) for ((app, time) in day.apps) sum.merge(app, time, Long::plus)
        return sum
    }

    /** Most used first. The name breaks ties, so the order does not change between loads. */
    fun ranked(apps: Map<String, Long>): List<Pair<String, Long>> =
        apps
            .toList()
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })

    /** The distance between the lines of a chart with two steps that fits [highest]. */
    fun axisStep(highest: Long): Long =
        MINUTE * (AXIS_STEPS.firstOrNull { it * 2 * MINUTE >= highest } ?: AXIS_STEPS.last())
}
