/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.storage

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class IosStorageAppsTest {
    private fun app(name: String, size: Long, lastUsed: Long = 0) =
        IosStorageApp(
            packageName = name.lowercase(),
            label = name,
            size = size,
            lastUsed = lastUsed,
            uid = 1000,
        )

    @Test
    fun topSortsBySizeAndBreaksTiesByName() {
        val apps = listOf(app("Zebra", 5), app("alpha", 9), app("Beta", 5))
        assertThat(IosStorageApps.top(apps, 6).map { it.label })
            .containsExactly("alpha", "Beta", "Zebra")
            .inOrder()
    }

    @Test
    fun topHonoursLimitAndSkipsBlankLabels() {
        val apps = listOf(app("A", 3), app("B", 2), app("C", 1), app(" ", 9))
        assertThat(IosStorageApps.top(apps, 2).map { it.label }).containsExactly("A", "B").inOrder()
    }

    @Test
    fun searchIgnoresCaseAndAccents() {
        val apps = listOf(app("Áplikasi", 4), app("Kamera", 8), app("aplikasi lain", 2))
        assertThat(IosStorageApps.search(apps, "APLIKASI", 20).map { it.label })
            .containsExactly("Áplikasi", "aplikasi lain")
            .inOrder()
    }

    @Test
    fun emptyQueryReturnsTopAndUnknownQueryReturnsEmpty() {
        val apps = listOf(app("Kamera", 8), app("Musik", 5))
        assertThat(IosStorageApps.search(apps, "  ", 6).map { it.label })
            .containsExactly("Kamera", "Musik")
            .inOrder()
        assertThat(IosStorageApps.search(apps, "tidak ada", 20)).isEmpty()
    }

    @Test
    fun searchHonoursLimit() {
        val apps = (1..30).map { app("Aplikasi $it", it.toLong()) }
        assertThat(IosStorageApps.search(apps, "aplikasi", 20)).hasSize(20)
    }
}
