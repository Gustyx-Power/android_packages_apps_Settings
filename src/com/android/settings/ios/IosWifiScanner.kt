/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.SystemClock
import androidx.preference.PreferenceGroup
import com.android.settingslib.utils.ThreadUtils
import com.android.wifitrackerlib.HotspotNetworkEntry
import com.android.wifitrackerlib.WifiEntry
import java.util.function.Supplier

/**
 * Tells the rows of the Wi-Fi page which bands a network has and which one is the nearest.
 *
 * WifiEntry only names one band of a network that is not in use, so this reads the last scan, which
 * the page requests anyway.
 */
class IosWifiScanner(context: Context, private val groups: Supplier<List<PreferenceGroup?>>) {
    private val appContext = context.applicationContext
    private var readings: List<IosWifiReading>? = null
    private var nearest: String? = null
    private var isReading = false

    /** Call after the rows have changed. */
    fun refresh() {
        // New rows get what is known at once, so that they do not grow a moment later.
        val known = readings ?: read(appContext)
        show(known)
        if (isReading) return
        isReading = true
        ThreadUtils.postOnBackgroundThread {
            val fresh = read(appContext)
            ThreadUtils.postOnMainThread {
                isReading = false
                show(fresh)
            }
        }
    }

    private fun show(fresh: List<IosWifiReading>) {
        readings = fresh
        val rows =
            groups.get().filterNotNull().flatMap { group ->
                (0 until group.preferenceCount).map(group::getPreference)
            }
        val airs = rows.filterIsInstance<IosWifiRow>().associateWith { airOf(it.entry, fresh) }
        nearest =
            IosWifiNearby.nearest(
                nearest,
                airs.entries
                    .mapNotNull { (row, air) -> air?.let { row.entry.key to it.rssi } }
                    .toMap(),
            )
        // A weak network is not in every scan. Its labels stay as long as its row does.
        for ((row, air) in airs) row.setAir(air ?: row.air, row.entry.key == nearest)
    }

    companion object {
        // The page scans every 10 seconds, and not every scan finds all access points.
        private const val MAX_AGE_MS = 60_000L
        private const val NO_SIGNAL = -127

        /** From the last scan, without asking for another one. */
        fun airOf(context: Context, entry: WifiEntry): IosWifiAir? = airOf(entry, read(context))

        private fun airOf(entry: WifiEntry, readings: List<IosWifiReading>): IosWifiAir? {
            // A phone that shares its connection is not found by its own name.
            if (entry is HotspotNetworkEntry) return null
            val inUse = bandInUse(entry)
            val air =
                IosWifiNearby.airOf(entry.ssid.orEmpty(), entry.securityTypes.toSet(), readings)
                    ?: return inUse?.let { IosWifiAir(it, NO_SIGNAL, standard = 0) }
            return air.copy(bands = inUse ?: air.bands)
        }

        private fun bandInUse(entry: WifiEntry): List<IosWifiBand>? {
            if (entry.connectedState != WifiEntry.CONNECTED_STATE_CONNECTED) return null
            return IosWifiBand.of(entry.connectedInfo?.frequencyMhz ?: return null)?.let(::listOf)
        }

        private fun read(context: Context): List<IosWifiReading> {
            val oldest = SystemClock.elapsedRealtime() - MAX_AGE_MS
            return context
                .getSystemService(WifiManager::class.java)
                ?.scanResults
                .orEmpty()
                .filter { it.timestamp / 1000 >= oldest }
                .map(::toReading)
        }

        @Suppress("DEPRECATION") // WifiTrackerLib compares this name as well.
        private fun toReading(scan: ScanResult) =
            IosWifiReading(
                ssid = scan.SSID.orEmpty(),
                securityTypes = scan.securityTypes.toSet(),
                frequency = scan.frequency,
                rssi = scan.level,
                standard = scan.wifiStandard,
            )
    }
}
