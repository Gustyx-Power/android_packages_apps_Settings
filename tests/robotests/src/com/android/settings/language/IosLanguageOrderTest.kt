/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.language

import org.junit.Assert.assertEquals
import org.junit.Test

class IosLanguageOrderTest {
    @Test
    fun dragFirstToLastPreservesRegionalExtensionsAndOriginalOrder() {
        val source = mutableListOf("id-ID-u-fw-mon-mu-celsius", "en-US", "fr-CA")
        assertEquals(
            listOf("en-US", "fr-CA", "id-ID-u-fw-mon-mu-celsius"),
            IosLanguageOrder.move(source, 0, 2),
        )
        assertEquals(listOf("id-ID-u-fw-mon-mu-celsius", "en-US", "fr-CA"), source)
    }

    @Test
    fun differentScriptsRemainDistinct() {
        assertEquals(
            listOf("zh-Hant-TW", "zh-Hans-CN", "ja-JP"),
            IosLanguageOrder.move(listOf("zh-Hans-CN", "ja-JP", "zh-Hant-TW"), 2, 0),
        )
    }

    @Test
    fun lastLanguageSurvivesAStaleDrag() {
        assertEquals(listOf("id-ID"), IosLanguageOrder.move(listOf("id-ID"), 0, 1))
        assertEquals(listOf("id-ID"), IosLanguageOrder.move(listOf("id-ID"), -1, 0))
        assertEquals(listOf("id-ID"), IosLanguageOrder.move(listOf("id-ID"), 0, 0))
    }
}
