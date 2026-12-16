/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class IosWifiAirTest {
    private fun reading(ssid: String, frequency: Int, rssi: Int, type: Int = 2, standard: Int = 4) =
        IosWifiReading(ssid, setOf(type), frequency, rssi, standard)

    @Test
    fun airOf_twoAccessPoints_hasBothBandsAndTheStrongestSignal() {
        val air =
            IosWifiNearby.airOf(
                "home",
                setOf(2, 4),
                listOf(
                    reading("home", 5785, -60, standard = 6),
                    reading("home", 2412, -40),
                    reading("home", 2462, -70),
                    reading("other", 5955, -20),
                ),
            )

        assertThat(air)
            .isEqualTo(IosWifiAir(listOf(IosWifiBand.GHZ_2_4, IosWifiBand.GHZ_5), -40, 6))
    }

    @Test
    fun airOf_sameNameWithOtherSecurity_isAnotherNetwork() {
        val readings = listOf(reading("cafe", 2412, -50, type = 0), reading("cafe", 5955, -60))

        assertThat(IosWifiNearby.airOf("cafe", setOf(0), readings)?.bands)
            .containsExactly(IosWifiBand.GHZ_2_4)
        assertThat(IosWifiNearby.airOf("cafe", setOf(2), readings)?.bands)
            .containsExactly(IosWifiBand.GHZ_6)
        assertThat(IosWifiNearby.airOf("cafe", setOf(3), readings)).isNull()
    }

    @Test
    fun band_coversTheEdgesOfEachBand() {
        assertThat(IosWifiBand.of(2484)).isEqualTo(IosWifiBand.GHZ_2_4)
        assertThat(IosWifiBand.of(5885)).isEqualTo(IosWifiBand.GHZ_5)
        assertThat(IosWifiBand.of(5955)).isEqualTo(IosWifiBand.GHZ_6)
        assertThat(IosWifiBand.of(60480)).isNull()
    }

    @Test
    fun nearest_staysUntilAnotherOneIsClearlyAhead() {
        assertThat(IosWifiNearby.nearest(null, mapOf("a" to -50, "b" to -48))).isEqualTo("b")
        assertThat(IosWifiNearby.nearest("a", mapOf("a" to -50, "b" to -46))).isEqualTo("a")
        assertThat(IosWifiNearby.nearest("a", mapOf("a" to -50, "b" to -45))).isEqualTo("b")
        assertThat(IosWifiNearby.nearest("gone", mapOf("a" to -50))).isEqualTo("a")
    }

    @Test
    fun nearest_onlyFarNetworks_isNone() {
        assertThat(IosWifiNearby.nearest(null, mapOf("a" to -81))).isNull()
        assertThat(IosWifiNearby.nearest("a", mapOf("a" to -85))).isNull()
        assertThat(IosWifiNearby.nearest("a", emptyMap())).isNull()
    }
}
