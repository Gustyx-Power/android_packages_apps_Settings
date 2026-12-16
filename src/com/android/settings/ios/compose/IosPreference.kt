/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.contentDescription
import com.android.settingslib.spa.framework.theme.SettingsOpacity.alphaForEnabled
import com.android.settingslib.spa.framework.util.wrapOnClickWithLog
import com.android.settingslib.spa.widget.preference.PreferenceModel

/**
 * Draws a SettingsLib `Preference` as an iOS row, for use inside [IosCategory]: no background of
 * its own, and a chevron when it opens something.
 */
@Composable
fun IosPreference(model: PreferenceModel, singleLineSummary: Boolean = false) {
    val onClick = wrapOnClickWithLog(model.onClick)
    val enabled = model.enabled()
    val summary = model.summary().toString()
    val click =
        if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick)
        else Modifier.semantics(mergeDescendants = true) {}
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .then(click)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .heightIn(min = 40.dp)
                .alphaForEnabled(enabled),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        model.icon?.let { icon ->
            Box(Modifier.padding(end = 12.dp).size(40.dp), Alignment.Center) { icon() }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = model.title,
                modifier = Modifier.contentDescription(model.titleContentDescription),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (summary.isNotEmpty()) {
                Text(
                    text = summary,
                    modifier = Modifier.contentDescription(model.summaryContentDescription()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (singleLineSummary) 1 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onClick != null) IosChevron(Modifier.padding(start = 8.dp))
    }
}
