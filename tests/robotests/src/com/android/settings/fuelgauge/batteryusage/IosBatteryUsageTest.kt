/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge.batteryusage

import com.android.settings.fuelgauge.batteryusage.IosBatteryUsage.Level
import com.android.settings.fuelgauge.batteryusage.IosBatteryUsage.UsageSlot
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class IosBatteryUsageTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")

    private fun at(day: Int, hour: Int, minute: Int = 0, zone: ZoneId = jakarta): Instant =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant()

    /** A full day of two hour slots that each use [drop] percent. */
    private fun fullDay(day: Int, drop: Int, untilHour: Int = 24) =
        (0 until untilHour step 2).map {
            UsageSlot(at(day, it), at(day, 0).plusSeconds((it + 2) * 3600L), drop)
        }

    @Test
    fun toSlots_levelDrops_areMeasured() {
        val slots =
            IosBatteryUsage.toSlots(listOf(Level(at(15, 0), 100), Level(at(15, 2), 85))) { _, _ ->
                null
            }

        assertThat(slots).containsExactly(UsageSlot(at(15, 0), at(15, 2), 15))
    }

    @Test
    fun toSlots_chargingInterval_usesConsumptionInsteadOfLevel() {
        val levels =
            listOf(
                Level(at(15, 0), 100),
                Level(at(15, 2), 85),
                Level(at(15, 4), 95),
                Level(at(15, 6), 80),
            )

        val usage =
            IosBatteryUsage.summarize(
                IosBatteryUsage.toSlots(levels) { _, _ -> 0 },
                at(15, 6),
                jakarta,
            )

        assertThat(usage.today).isEqualTo(30)
    }

    @Test
    fun toSlots_chargingIntervalWithoutMeasurement_isIncomplete() {
        val slots =
            IosBatteryUsage.toSlots(listOf(Level(at(15, 2), 40), Level(at(15, 4), 90))) { _, _ ->
                null
            }

        assertThat(slots.single().drop).isNull()
    }

    @Test
    fun toSlots_missingRecords_isIncomplete() {
        // The phone was off for ten hours; charging in between would go unnoticed.
        val slots =
            IosBatteryUsage.toSlots(listOf(Level(at(15, 0), 90), Level(at(15, 10), 60))) { _, _ ->
                null
            }

        assertThat(slots.single().drop).isNull()
    }

    @Test
    fun toSlots_duplicateTimestamps_areIgnored() {
        val levels = listOf(Level(at(15, 2), 80), Level(at(15, 0), 90), Level(at(15, 2), 80))

        assertThat(IosBatteryUsage.toSlots(levels) { _, _ -> null })
            .containsExactly(UsageSlot(at(15, 0), at(15, 2), 10))
    }

    @Test
    fun summarize_noData_hasEmptyDaysAndNoNumbers() {
        val usage = IosBatteryUsage.summarize(emptyList(), at(15, 9), jakarta)

        assertThat(usage.days).hasSize(7)
        assertThat(usage.days.map { it.total }.toSet()).containsExactly(null)
        assertThat(usage.today).isNull()
        assertThat(usage.average).isNull()
        assertThat(usage.start).isNull()
    }

    @Test
    fun summarize_measuredZero_isNotMissing() {
        val usage =
            IosBatteryUsage.summarize(
                listOf(UsageSlot(at(15, 6), at(15, 8), 0)),
                at(15, 8),
                jakarta,
            )

        assertThat(usage.today).isEqualTo(0)
        assertThat(usage.days.last().total).isEqualTo(0)
    }

    @Test
    fun summarize_averageComparesTheSameTimeOfDay() {
        // 1% per slot on the 13th, 3% on the 14th; until 06:00 that is three slots.
        val slots = fullDay(13, 1) + fullDay(14, 3) + fullDay(15, 2, untilHour = 6)

        val usage = IosBatteryUsage.summarize(slots, at(15, 6), jakarta)

        assertThat(usage.average).isEqualTo(6)
        assertThat(usage.today).isEqualTo(6)
        assertThat(usage.days.map { it.total }.takeLast(3)).containsExactly(12, 36, 6).inOrder()
        assertThat(usage.days.map { it.byNow }.takeLast(3)).containsExactly(3, 9, 6).inOrder()
    }

    @Test
    fun summarize_oneCompleteDay_hasNoAverage() {
        val slots = fullDay(14, 3) + fullDay(15, 2, untilHour = 6)

        assertThat(IosBatteryUsage.summarize(slots, at(15, 6), jakarta).average).isNull()
    }

    @Test
    fun summarize_incompleteToday_neverComparesWithFullMornings() {
        val previous = fullDay(13, 2) + fullDay(14, 4)
        val morning = fullDay(15, 3, untilHour = 6)
        for (missing in morning.indices) {
            val partial = morning.filterIndexed { index, _ -> index != missing }
            val usage = IosBatteryUsage.summarize(previous + partial, at(15, 6), jakarta)

            assertThat(usage.today).isEqualTo(6)
            assertThat(usage.todayStart).isEqualTo(if (missing == 0) at(15, 2) else at(15, 0))
            assertThat(usage.todayEnd).isEqualTo(if (missing == 2) at(15, 4) else at(15, 6))
            assertThat(usage.average).isNull()
        }
    }

    @Test
    fun summarize_yesterdayOnly_doesNotShowATodayComparison() {
        val usage = IosBatteryUsage.summarize(fullDay(13, 1) + fullDay(14, 3), at(15, 6), jakarta)

        assertThat(usage.today).isNull()
        assertThat(usage.average).isNull()
    }

    @Test
    fun toSlots_invalidReading_doesNotBecomeADrop() {
        val readings = listOf(Level(at(15, 0), 90), Level(at(15, 2), -1), Level(at(15, 4), 70))

        val slots = IosBatteryUsage.toSlots(readings) { _, _ -> 5 }

        assertThat(slots.map { it.drop }).containsExactly(null, null)
    }

    @Test
    fun chargingUse_requiresCompleteComponentReadings() {
        assertThat(IosBatteryUsage.chargingUse(5000.0, listOf(100.0, 150.0))).isEqualTo(5)
        assertThat(IosBatteryUsage.chargingUse(5000.0, emptyList())).isNull()
        assertThat(IosBatteryUsage.chargingUse(5000.0, listOf(100.0, null))).isNull()
        assertThat(IosBatteryUsage.chargingUse(5000.0, listOf(Double.NaN))).isNull()
        assertThat(IosBatteryUsage.chargingUse(0.0, listOf(100.0))).isNull()
    }

    @Test
    fun summarize_dayStartingLate_isNotAveraged() {
        val late = fullDay(12, 4).drop(2)
        val slots = late + fullDay(13, 1) + fullDay(14, 3) + fullDay(15, 2, untilHour = 6)

        val usage = IosBatteryUsage.summarize(slots, at(15, 6), jakarta)

        assertThat(usage.average).isEqualTo(6)
        // It still has a bar with what was measured.
        assertThat(usage.days[3].total).isEqualTo(40)
    }

    @Test
    fun summarize_dayWithUnknownSlot_isNotAveraged() {
        val gap =
            fullDay(12, 4).mapIndexed { i, slot -> if (i == 1) slot.copy(drop = null) else slot }
        val slots = gap + fullDay(13, 1) + fullDay(14, 3) + fullDay(15, 2, untilHour = 6)

        assertThat(IosBatteryUsage.summarize(slots, at(15, 6), jakarta).average).isEqualTo(6)
    }

    @Test
    fun summarize_slotAcrossMidnight_isSplitByTime() {
        val slots = listOf(UsageSlot(at(14, 23), at(15, 1), 10))

        val usage = IosBatteryUsage.summarize(slots, at(15, 1), jakarta)

        assertThat(usage.days[5].total).isEqualTo(5)
        assertThat(usage.today).isEqualTo(5)
    }

    @Test
    fun summarize_severalCyclesInOneDay_canExceedOneHundred() {
        val usage = IosBatteryUsage.summarize(fullDay(14, 11), at(15, 1), jakarta)

        assertThat(usage.days[5].total).isEqualTo(132)
    }

    @Test
    fun summarize_rangeFollowsMeasuredData() {
        val usage =
            IosBatteryUsage.summarize(
                listOf(UsageSlot(at(15, 7, 30), at(15, 8), 2), UsageSlot(at(15, 8), at(15, 9), 1)),
                at(15, 9),
                jakarta,
            )

        assertThat(usage.start).isEqualTo(at(15, 7, 30))
        assertThat(usage.todayStart).isEqualTo(at(15, 7, 30))
    }

    @Test
    fun summarize_timeZoneDecidesTheDay() {
        val slot = listOf(UsageSlot(at(14, 23), at(15, 0), 8)) // 16:00-17:00 UTC on the 14th

        val utc = IosBatteryUsage.summarize(slot, at(15, 10), ZoneId.of("UTC"))
        val local = IosBatteryUsage.summarize(slot, at(15, 10), jakarta)

        // 03:00 UTC on the 15th: the slot belongs to yesterday in both zones.
        assertThat(utc.days[5].total).isEqualTo(8)
        assertThat(local.days[5].total).isEqualTo(8)
        assertThat(IosBatteryUsage.summarize(slot, at(15, 10), ZoneId.of("Asia/Tokyo")).today)
            .isEqualTo(8)
    }

    @Test
    fun summarize_daylightSavingDay_isStillComplete() {
        val berlin = ZoneId.of("Europe/Berlin")
        fun local(day: Int, hour: Int) =
            LocalDateTime.of(2026, 3, day, hour, 0).atZone(berlin).toInstant()
        // 29 March 2026 has 23 hours. Slots are two hours long on the clock of the device.
        fun day(day: Int, drop: Int): List<UsageSlot> {
            val midnight = local(day, 0)
            val end = local(day, 0).atZone(berlin).plusDays(1).toInstant()
            return generateSequence(midnight) { it.plusSeconds(7200) }
                .takeWhile { it < end }
                .map { UsageSlot(it, minOf(it.plusSeconds(7200), end), drop) }
                .toList()
        }

        val usage =
            IosBatteryUsage.summarize(day(28, 2) + day(29, 2) + day(30, 2), local(30, 12), berlin)

        // Noon is twelve hours after midnight on the 28th and eleven hours on the 29th.
        assertThat(usage.days.map { it.byNow }.takeLast(3)).containsExactly(12, 11, 12).inOrder()
        assertThat(usage.average).isEqualTo(12)
    }

    @Test
    fun compare_smallDifference_isSimilar() {
        assertThat(IosBatteryUsage.compare(today = 33, average = 29))
            .isEqualTo(IosBatteryUsage.Comparison.SIMILAR)
        assertThat(IosBatteryUsage.compare(today = 35, average = 29))
            .isEqualTo(IosBatteryUsage.Comparison.HIGHER)
        assertThat(IosBatteryUsage.compare(today = 10, average = 29))
            .isEqualTo(IosBatteryUsage.Comparison.LOWER)
        assertThat(IosBatteryUsage.compare(today = 10, average = null)).isNull()
    }
}
