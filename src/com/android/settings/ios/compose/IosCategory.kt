/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.settings.R

private val CardShape = RoundedCornerShape(26.dp)
private val SeparatorInset = 16.dp

/**
 * [com.android.settingslib.spa.widget.ui.Category] as one iOS card: gray title, no gaps and a hair
 * line between the rows. Rows can decide to show nothing, so the lines follow the rows that have a
 * height, and an empty card hides its title.
 */
@Composable
fun IosCategory(title: String? = null, content: @Composable () -> Unit) {
    var hasRows by remember { mutableStateOf(false) }
    Column(if (hasRows) Modifier.padding(horizontal = 16.dp, vertical = 10.dp) else Modifier) {
        if (title != null && hasRows) {
            Text(
                text = title,
                modifier =
                    Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
                        .semantics { heading() },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = colorResource(R.color.ios_detail),
            )
        }
        // Written while measuring and read while drawing the same frame.
        val edges = remember { mutableListOf<Int>() }
        val line = MaterialTheme.colorScheme.outlineVariant
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Layout(
            content = content,
            modifier =
                Modifier.fillMaxWidth()
                    .onSizeChanged { hasRows = it.height > 0 }
                    .clip(CardShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .drawWithContent {
                        drawContent()
                        val inset = SeparatorInset.toPx()
                        val start = if (rtl) 0f else inset
                        val end = if (rtl) size.width - inset else size.width
                        for (y in edges) {
                            drawLine(line, Offset(start, y.toFloat()), Offset(end, y.toFloat()), 1f)
                        }
                    },
        ) { measurables, constraints ->
            val rows =
                measurables
                    .map { it.measure(constraints.copy(minHeight = 0)) }
                    .filter { it.height > 0 }
            edges.clear()
            rows.dropLast(1).fold(0) { y, row -> (y + row.height).also { edges += it } }
            layout(constraints.maxWidth, rows.sumOf { it.height }) {
                rows.fold(0) { y, row ->
                    row.placeRelative(0, y)
                    y + row.height
                }
            }
        }
    }
}
