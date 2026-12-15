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
class IosRowValueTest {

    /** Ten units per character, close enough to a proportional font for the rule. */
    private fun fits(title: String, summary: String?, available: Float = 400f) =
        IosRowValue.fitsAtEnd(summary, title.length * 10f, (summary?.length ?: 0) * 10f, available)

    @Test
    fun shortValue_movesToTheEnd() {
        assertThat(fits("Battery Saver", "Off")).isTrue()
    }

    @Test
    fun noSummary_hasNoValue() {
        assertThat(fits("Battery Manager", null)).isFalse()
        assertThat(fits("Battery Manager", " ")).isFalse()
    }

    @Test
    fun description_staysBelowTheTitle() {
        assertThat(fits("Languages", "Choose a language for each app")).isFalse()
    }

    @Test
    fun severalLines_stayBelowTheTitle() {
        assertThat(fits("SIM", "On\nRoaming")).isFalse()
    }

    @Test
    fun longTitle_keepsTheValueBelow() {
        assertThat(fits("A title that fills nearly all of the row", "Off")).isFalse()
    }

    @Test
    fun largeFont_movesTheValueBackBelow() {
        val title = "Display Zoom"
        val value = "Default"

        assertThat(IosRowValue.fitsAtEnd(value, title.length * 10f, value.length * 10f, 220f))
            .isTrue()
        assertThat(IosRowValue.fitsAtEnd(value, title.length * 13f, value.length * 13f, 220f))
            .isFalse()
    }
}
