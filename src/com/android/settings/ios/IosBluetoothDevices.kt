/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

/** Updaters can report a new row before removing the old one for the same device. */
internal class IosBluetoothDevices<K, T : Any>(
    private val identity: (T) -> K,
    private val connected: (T) -> Boolean,
) {
    private val entries = mutableListOf<T>()

    fun add(row: T) {
        if (entries.none { it === row }) entries.add(row)
    }

    fun remove(row: T) {
        entries.removeAll { it === row }
    }

    fun visible(enabled: Boolean, restricted: Boolean): List<T> {
        if (!enabled || restricted) return emptyList()
        return entries.sortedByDescending(connected).distinctBy(identity)
    }
}
