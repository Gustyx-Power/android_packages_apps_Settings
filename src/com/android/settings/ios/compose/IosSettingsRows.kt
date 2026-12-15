/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.settings.R
import com.android.settingslib.spa.framework.compose.rememberDrawablePainter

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
    onClick: (() -> Unit)? = null,
) {
    val text = summary().toString()
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .clickable(enabled = enabled && onClick != null) { onClick?.invoke() }
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = rememberDrawablePainter(icon),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (text.isNotBlank()) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onClick != null) {
            Spacer(Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ios_chevron),
                contentDescription = null,
                tint = Color.Unspecified,
            )
        }
    }
}

/** The iOS switch: a green capsule with a round thumb that slides, no check mark. */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val track =
        if (checked) colorResource(R.color.ios_switch_on) else colorResource(R.color.ios_switch_off)
    val thumb = colorResource(R.color.ios_thumb)
    val offset by animateDpAsState(if (checked) 20.dp else 0.dp, label = "iosSwitchThumb")
    Box(
        modifier =
            Modifier.width(51.dp)
                .heightIn(min = 31.dp)
                .clip(CircleShape)
                .background(track)
                .then(
                    if (onCheckedChange != null) {
                        Modifier.clickable(enabled = enabled, role = Role.Switch) {
                            onCheckedChange(!checked)
                        }
                    } else {
                        Modifier
                    }
                )
                .semantics {
                    if (contentDescription != null) this.contentDescription = contentDescription
                    role = Role.Switch
                    toggleableState = ToggleableState(checked)
                }
                .padding(2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = offset).size(27.dp).clip(CircleShape).background(thumb))
    }
}
