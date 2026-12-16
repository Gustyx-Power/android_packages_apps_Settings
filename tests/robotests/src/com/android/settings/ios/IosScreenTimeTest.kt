/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import com.android.settings.ios.IosScreenTime.Event
import com.android.settings.ios.IosScreenTime.Kind
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IosScreenTimeTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val today = LocalDate.of(2026, 12, 16)

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private fun open(time: Long, app: String, id: String = app) = Event(time, Kind.OPEN, app, id)

    private fun close(time: Long, app: String, id: String = app) = Event(time, Kind.CLOSE, app, id)

    private fun minutes(ms: Long?) = ms?.let { it / 60_000 }

    private fun days(vararg events: Event, now: Long = at(16, 12), skip: Set<String> = setOf()) =
        IosScreenTime.days(events.asIterable(), now, zone, skip)

    @Test
    fun days_endWithTodayAndCoverAWeek() {
        val days = days()
        assertEquals((10..16).map { LocalDate.of(2026, 12, it) }, days.map { it.date })
        assertNull("no record is not zero", days.last().total)
    }

    @Test
    fun session_countsForItsAppAndDay() {
        val days = days(open(at(16, 9), "a"), close(at(16, 9, 30), "a"))
        assertEquals(30L, minutes(days.last().total))
        assertEquals(30L, minutes(days.last().apps["a"]))
        assertNull(days[5].total)
    }

    @Test
    fun session_acrossMidnightIsSplit() {
        val days = days(open(at(15, 23, 40), "a"), close(at(16, 0, 30), "a"))
        assertEquals(20L, minutes(days[5].total))
        assertEquals(30L, minutes(days[6].total))
    }

    @Test
    fun openSession_runsUntilNow() {
        assertEquals(60L, minutes(days(open(at(16, 11), "a")).last().total))
    }

    @Test
    fun screenOff_endsASessionThatWasNeverClosed() {
        val days = days(open(at(16, 9), "a"), Event(at(16, 9, 5), Kind.CLOSE_ALL, "android", ""))
        assertEquals(5L, minutes(days.last().total))
    }

    @Test
    fun splitScreen_countsTheTimeOnce() {
        val days =
            days(
                open(at(16, 9), "a"),
                open(at(16, 9, 10), "b"),
                close(at(16, 9, 30), "a"),
                close(at(16, 9, 40), "b"),
            )
        assertEquals(40L, minutes(days.last().total))
        assertEquals(30L, minutes(days.last().apps["a"]))
        assertEquals(30L, minutes(days.last().apps["b"]))
    }

    @Test
    fun secondActivity_keepsTheAppOpen() {
        val days =
            days(
                open(at(16, 9), "a", "a/1"),
                open(at(16, 9, 10), "a", "a/2"),
                close(at(16, 9, 10), "a", "a/1"),
                close(at(16, 9, 20), "a", "a/2"),
            )
        assertEquals(20L, minutes(days.last().apps["a"]))
    }

    @Test
    fun skippedApps_doNotCount() {
        val days = days(open(at(16, 9), "home"), close(at(16, 9, 30), "home"), skip = setOf("home"))
        assertEquals("the phone was recorded, only unused", 0L, days.last().total)
        assertEquals(emptyMap<String, Long>(), days.last().apps)
    }

    @Test
    fun unusedDay_betweenRecordsIsZero() {
        val days =
            days(
                open(at(13, 9), "a"),
                close(at(13, 10), "a"),
                open(at(16, 9), "a"),
                close(at(16, 11), "a"),
            )
        assertEquals(listOf(null, null, null, 60L, 0L, 0L, 120L), days.map { minutes(it.total) })
        assertEquals("three hours in four recorded days", 45L, minutes(IosScreenTime.average(days)))
    }

    @Test
    fun average_withoutRecordsIsUnknown() {
        assertNull(IosScreenTime.average(days()))
    }

    @Test
    fun week_addsUpTheDays() {
        val days =
            days(
                open(at(15, 9), "a"),
                close(at(15, 10), "a"),
                open(at(16, 9), "a"),
                close(at(16, 9, 30), "a"),
                open(at(16, 10), "b"),
                close(at(16, 12), "b"),
            )
        val week = IosScreenTime.ranked(IosScreenTime.week(days))
        assertEquals(listOf("b" to 120L, "a" to 90L), week.map { it.first to minutes(it.second) })
    }

    @Test
    fun axis_hasTwoEvenStepsAboveTheHighestBar() {
        fun axis(minutes: Long) = IosScreenTime.axisStep(minutes * 60_000) / 60_000
        assertEquals(5L, axis(0))
        assertEquals(5L, axis(10))
        assertEquals(15L, axis(11))
        assertEquals(60L, axis(100))
        assertEquals(180L, axis(277))
        assertEquals(720L, axis(24 * 60))
    }
}
