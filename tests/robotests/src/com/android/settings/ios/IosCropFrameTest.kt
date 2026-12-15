/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IosCropFrameTest {
    private val landscape = IosCropFrame(4000f, 2000f, 1000f, 1000f)

    private fun assertCovers(p: IosCropFrame.Placement) {
        assertTrue("$p", p.left <= 0f && p.top <= 0f)
        assertTrue("$p", p.left + 4000f * p.scale >= 999.9f && p.top + 2000f * p.scale >= 999.9f)
    }

    @Test
    fun initial_coversTheWindowAndIsCentered() {
        val start = landscape.initial()
        assertEquals(IosCropFrame.Placement(.5f, -500f, 0f), start)
        assertEquals(IosCropFrame.Area(1000f, 0f, 3000f, 2000f), landscape.area(start))
    }

    @Test
    fun initial_enlargesASmallImage() {
        val small = IosCropFrame(100f, 50f, 1000f, 1000f)
        assertEquals(20f, small.initial().scale, 0f)
        assertEquals(IosCropFrame.Area(25f, 0f, 75f, 50f), small.area(small.initial()))
    }

    @Test
    fun move_stopsAtTheImageEdges() {
        val start = landscape.initial()
        assertEquals(0f, landscape.move(start, 9000f, 300f).left, 0f)
        assertEquals(-1000f, landscape.move(start, -9000f, -300f).left, 0f)
        assertEquals(0f, landscape.move(start, 0f, -300f).top, 0f)
    }

    @Test
    fun zoom_keepsTheFocusInPlace() {
        val start = landscape.initial()
        val zoomed = landscape.zoom(start, 2f, 600f, 400f)
        assertEquals(1f, zoomed.scale, 0f)
        assertEquals((600f - start.left) / start.scale, (600f - zoomed.left) / zoomed.scale, .01f)
        assertEquals((400f - start.top) / start.scale, (400f - zoomed.top) / zoomed.scale, .01f)
    }

    @Test
    fun zoom_isLimitedAndNeverUncoversTheWindow() {
        var p = landscape.initial()
        repeat(20) { p = landscape.zoom(p, 3f, 1000f, 1000f).also(::assertCovers) }
        assertEquals(landscape.minScale * 8, p.scale, .001f)
        repeat(20) { p = landscape.zoom(p, .3f, 0f, 1000f).also(::assertCovers) }
        assertEquals(landscape.minScale, p.scale, 0f)
    }
}
