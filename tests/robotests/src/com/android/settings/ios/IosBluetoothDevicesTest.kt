/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class IosBluetoothDevicesTest {
    private data class Device(val id: Int, val label: String, val connected: Boolean)

    private val saved = Device(1, "Audio", false)
    private val connected = saved.copy(connected = true)
    private val other = Device(2, "Audio", false)
    private val rows = IosBluetoothDevices<Int, Device>({ it.id }, { it.connected })

    @Test
    fun oldRemovalDoesNotRemoveConnectedDevice() {
        rows.add(saved)
        rows.add(connected)
        rows.remove(saved)
        assertThat(rows.visible(true, false)).containsExactly(connected)
    }

    @Test
    fun equalNamesAreDistinctAndConnectedComesFirst() {
        rows.add(other)
        rows.add(saved)
        rows.add(connected)
        assertThat(rows.visible(true, false)).containsExactly(connected, other).inOrder()
        rows.remove(connected)
        assertThat(rows.visible(true, false)).containsExactly(saved, other)
    }

    @Test
    fun restrictedOrDisabledHidesAllDevices() {
        assertThat(rows.visible(true, false)).isEmpty()
        rows.add(saved)
        assertThat(rows.visible(true, true)).isEmpty()
        assertThat(rows.visible(false, false)).isEmpty()
    }
}
