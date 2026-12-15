/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

/** Decides whether a summary is short enough to be the value at the end of its row. */
object IosRowValue {

    /** A value may take this much of the row. Anything longer reads as a description. */
    private const val MAX_FRACTION = 0.45f

    /** All widths are in pixels at the current font size. */
    fun fitsAtEnd(
        summary: CharSequence?,
        titleWidth: Float,
        summaryWidth: Float,
        available: Float,
    ): Boolean =
        !summary.isNullOrBlank() &&
            '\n' !in summary &&
            summaryWidth <= available * MAX_FRACTION &&
            titleWidth + summaryWidth <= available
}
