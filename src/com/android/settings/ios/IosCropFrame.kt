/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import kotlin.math.max

/**
 * An image under a fixed crop window. Positions are in window pixels from its top left corner, and
 * the image always covers the whole window.
 */
class IosCropFrame(
    private val imageWidth: Float,
    private val imageHeight: Float,
    private val windowWidth: Float,
    private val windowHeight: Float,
) {
    /**
     * Where the top left corner of the image is, and how many window pixels an image pixel takes.
     */
    data class Placement(val scale: Float, val left: Float, val top: Float)

    /** The part of the image inside the window, in image pixels. */
    data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float)

    val minScale = max(windowWidth / imageWidth, windowHeight / imageHeight)
    private val maxScale = minScale * MAX_ZOOM

    /** The whole window filled with as much of the image as possible, centered. */
    fun initial(): Placement =
        clamp(
            Placement(
                minScale,
                (windowWidth - imageWidth * minScale) / 2,
                (windowHeight - imageHeight * minScale) / 2,
            )
        )

    fun move(from: Placement, dx: Float, dy: Float): Placement =
        clamp(from.copy(left = from.left + dx, top = from.top + dy))

    /** Zooms by [factor] and keeps the image point under the focus in place. */
    fun zoom(from: Placement, factor: Float, focusX: Float, focusY: Float): Placement {
        val scale = (from.scale * factor).coerceIn(minScale, maxScale)
        val change = scale / from.scale
        return clamp(
            Placement(
                scale,
                focusX - (focusX - from.left) * change,
                focusY - (focusY - from.top) * change,
            )
        )
    }

    fun area(placement: Placement): Area =
        Area(
            ((0f - placement.left) / placement.scale).coerceIn(0f, imageWidth),
            ((0f - placement.top) / placement.scale).coerceIn(0f, imageHeight),
            ((windowWidth - placement.left) / placement.scale).coerceIn(0f, imageWidth),
            ((windowHeight - placement.top) / placement.scale).coerceIn(0f, imageHeight),
        )

    private fun clamp(p: Placement): Placement =
        p.copy(
            left = p.left.coerceIn(minOf(0f, windowWidth - imageWidth * p.scale), 0f),
            top = p.top.coerceIn(minOf(0f, windowHeight - imageHeight * p.scale), 0f),
        )

    private companion object {
        const val MAX_ZOOM = 8f
    }
}
