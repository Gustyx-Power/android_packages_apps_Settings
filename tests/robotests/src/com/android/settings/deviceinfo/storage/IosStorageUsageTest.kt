/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.storage

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class IosStorageUsageTest {
    @Test
    fun otherIncludesUnattributedBytesOnlyOnce() {
        val usage = IosStorageUsage.from(256, 91, 11, 5, 7, 6, 3, 30)!!
        assertThat(usage.sizes).containsExactly(16L, 16L, 30L, 29L).inOrder()
        assertThat(usage.free).isEqualTo(165L)
    }

    @Test
    fun switchingProfilesKeepsDeviceTotalsAndCountsSystemOnce() {
        val personal = IosStorageUsage.from(128, 80, 10, 2, 1, 2, 3, 20)!!
        val work = IosStorageUsage.from(128, 80, 4, 0, 0, 0, 0, 20)!!
        assertThat(personal.sizes).containsExactly(12L, 6L, 20L, 42L).inOrder()
        assertThat(work.sizes).containsExactly(4L, 0L, 20L, 56L).inOrder()
        assertThat(work.free).isEqualTo(personal.free)
    }

    @Test
    fun emptyVolumeIsValid() {
        val usage = IosStorageUsage.from(128, 0, 0, 0, 0, 0, 0, 0)!!
        assertThat(usage.sizes.sum()).isEqualTo(0L)
        assertThat(usage.free).isEqualTo(128L)
    }

    @Test
    fun unavailableOrInconsistentStatsAreNotReportedAsZero() {
        assertThat(IosStorageUsage.from(0, 0, 0, 0, 0, 0, 0, 0)).isNull()
        assertThat(IosStorageUsage.from(15, 16, 0, 0, 0, 0, 0, 0)).isNull()
        assertThat(IosStorageUsage.from(128, 50, 10, 0, -1, 0, 0, 0)).isNull()
        assertThat(IosStorageUsage.from(128, 50, 30, 2, 0, 0, 0, 20)).isNull()
        assertThat(IosStorageUsage.from(128, 50, Long.MAX_VALUE, 2, 0, 0, 0, 0)).isNull()
    }
}
