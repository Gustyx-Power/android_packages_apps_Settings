/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.settings.R
import com.android.settingslib.spa.framework.compose.rememberDrawablePainter
import com.android.settingslib.spa.framework.theme.SettingsOpacity.alphaForEnabled

/**
 * An app row of an iOS grouped list: icon, name, second line and a disclosure chevron.
 *
 * The row paints its own square card color; the list template clips the group, so only the first
 * and last row get rounded corners.
 */
@Composable
fun IosAppRow(
    icon: Drawable?,
    label: String,
    summary: () -> CharSequence,
    enabled: Boolean = true,
    iconDescription: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val text = summary().toString()
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .clickable(enabled = enabled && onClick != null) { onClick?.invoke() }
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .heightIn(min = 52.dp)
                .alphaForEnabled(enabled),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = rememberDrawablePainter(icon),
            contentDescription = iconDescription,
            tint = Color.Unspecified,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.width(12.dp))
        IosRowTexts(label, text, Modifier.weight(1f))
        if (onClick != null) {
            Spacer(Modifier.width(8.dp))
            IosChevron()
        }
    }
}

/** Name of an app and the second line below it. */
@Composable
internal fun IosRowTexts(label: String, summary: String, modifier: Modifier) {
    Column(modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (summary.isNotBlank()) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun IosChevron(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ios_chevron),
        contentDescription = null,
        modifier = modifier,
        tint = Color.Unspecified,
    )
}
