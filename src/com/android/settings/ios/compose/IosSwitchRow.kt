/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.android.settings.R
import com.android.settingslib.spa.framework.theme.SettingsOpacity.alphaForEnabled
import com.android.settingslib.spa.framework.util.wrapOnSwitchWithLog
import com.android.settingslib.spa.widget.preference.SwitchPreferenceModel

/**
 * Draws a SettingsLib `SwitchPreference` as an iOS row.
 *
 * The whole row is one toggle that reports its state, and changes are logged as before. Rows that
 * search can highlight keep the SettingsLib widget, because the highlight is internal to it.
 *
 * @param drawCard false for a row inside a View page, where the list already draws the card.
 */
@Composable
fun IosSwitchRow(model: SwitchPreferenceModel, drawCard: Boolean = true) {
    // Null until the value has loaded: the row shows "off" but cannot be toggled yet.
    val checked = model.checked()
    val changeable = model.changeable()
    val onChange = wrapOnSwitchWithLog(model.onCheckedChange)
    val summary = model.summary().toString()
    val toggle =
        if (checked != null && onChange != null) {
            Modifier.toggleable(
                value = checked,
                enabled = changeable,
                role = Role.Switch,
                onValueChange = onChange,
            )
        } else {
            Modifier
        }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(if (drawCard) MaterialTheme.colorScheme.surface else Color.Transparent)
                .then(toggle)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .heightIn(min = 52.dp)
                .alphaForEnabled(changeable),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        model.icon?.let { icon ->
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { icon() }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = model.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (summary.isNotBlank()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(checked == true)
    }
}

/** The resting shape of `IosLiquidSwitch`. The row around it handles touch and semantics. */
@Composable
internal fun IosSwitch(checked: Boolean) {
    val track by
        animateColorAsState(
            colorResource(if (checked) R.color.ios_switch_on else R.color.ios_switch_off),
            label = "iosSwitchTrack",
        )
    val offset by animateDpAsState(if (checked) 20.dp else 0.dp, label = "iosSwitchThumb")
    Box(
        modifier = Modifier.size(64.dp, 28.dp).background(track, CircleShape).padding(2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.offset(x = offset)
                .size(40.dp, 24.dp)
                .background(colorResource(R.color.ios_thumb), CircleShape)
        )
    }
}
