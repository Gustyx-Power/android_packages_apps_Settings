/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

enum class IosWifiBand(val frequencies: IntRange) {
    GHZ_2_4(2400..2499),
    GHZ_5(4900..5924),
    GHZ_6(5925..7125);

    companion object {
        fun of(frequency: Int): IosWifiBand? = entries.firstOrNull { frequency in it.frequencies }
    }
}

/** One access point in a scan. */
data class IosWifiReading(
    val ssid: String,
    val securityTypes: Set<Int>,
    val frequency: Int,
    val rssi: Int,
    val standard: Int,
)

/** What is on air for a network: all its bands, and its strongest access point. */
data class IosWifiAir(val bands: List<IosWifiBand>, val rssi: Int, val standard: Int)

object IosWifiNearby {

    /** Below this a network is far away, even when it is the strongest one. */
    private const val MIN_RSSI = -80

    /** The signal changes with every scan, so the mark stays until another one is clearly ahead. */
    private const val LEAD = 5

    /** Returns `null` when the network was not seen. */
    fun airOf(ssid: String, securityTypes: Set<Int>, readings: List<IosWifiReading>): IosWifiAir? {
        val seen =
            readings.filter {
                it.ssid == ssid &&
                    (securityTypes.isEmpty() || it.securityTypes.any(securityTypes::contains))
            }
        val strongest = seen.maxByOrNull { it.rssi } ?: return null
        return IosWifiAir(
            bands = seen.mapNotNull { IosWifiBand.of(it.frequency) }.distinct().sorted(),
            rssi = strongest.rssi,
            standard = seen.maxOf { it.standard },
        )
    }

    /** The key of the strongest network, which is most likely the closest one. */
    fun nearest(previous: String?, strengths: Map<String, Int>): String? {
        val best = strengths.maxByOrNull { it.value } ?: return null
        val old = previous?.let(strengths::get)
        if (old != null && old >= MIN_RSSI && best.value < old + LEAD) return previous
        return best.key.takeIf { best.value >= MIN_RSSI }
    }
}
