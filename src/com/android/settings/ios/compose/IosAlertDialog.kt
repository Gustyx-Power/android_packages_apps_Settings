/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.settings.R
import com.android.settingslib.spa.widget.dialog.AlertDialogButton
import com.android.settingslib.spa.widget.dialog.AlertDialogPresenter

/** `rememberAlertDialogPresenter` of SettingsLib with the iOS alert. */
@Composable
fun rememberIosAlertDialogPresenter(
    confirmButton: AlertDialogButton? = null,
    dismissButton: AlertDialogButton? = null,
    title: String? = null,
    text: @Composable (() -> Unit)? = null,
): AlertDialogPresenter {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val presenter = remember {
        object : AlertDialogPresenter {
            override fun open() {
                isOpen = true
            }

            override fun close() {
                isOpen = false
            }
        }
    }
    fun AlertDialogButton.closing() =
        copy(
            onClick = {
                presenter.close()
                onClick()
            }
        )
    if (isOpen) {
        IosAlertDialog(
            onDismissRequest = presenter::close,
            confirmButton = confirmButton?.closing(),
            dismissButton = dismissButton?.closing(),
            title = title,
            text = text,
        )
    }
    return presenter
}

/** An iOS alert in a window of its own. The buttons do not close it by themselves. */
@Composable
fun IosAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: AlertDialogButton?,
    dismissButton: AlertDialogButton?,
    title: String?,
    icon: ImageVector? = null,
    text: @Composable (() -> Unit)?,
) {
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false)) {
        IosAlertDialogContent(
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            title = title,
            icon = icon?.let { { Icon(it, contentDescription = null, Modifier.size(28.dp)) } },
            text = text,
        )
    }
}

/** The card alone, for an activity that is a dialog itself. Looks like `ios_alert_dialog.xml`. */
@Composable
fun IosAlertDialogContent(
    confirmButton: AlertDialogButton?,
    dismissButton: AlertDialogButton?,
    title: String?,
    icon: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)?,
) {
    IosSettingsTheme {
        Surface(
            modifier = Modifier.width(300.dp),
            shape = RoundedCornerShape(28.dp),
            color = colorResource(R.color.ios_alert_bg).copy(alpha = 1f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier =
                    Modifier.padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (icon != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides MaterialTheme.colorScheme.primary
                    ) {
                        Box(Modifier.padding(bottom = 8.dp)) { icon() }
                    }
                }
                if (title != null) {
                    Text(
                        text = title,
                        modifier = Modifier.fillMaxWidth().semantics { heading() },
                        style =
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center,
                    )
                }
                if (text != null) {
                    // Long texts scroll, the buttons always stay in reach.
                    Column(
                        modifier =
                            Modifier.weight(1f, fill = false)
                                .padding(top = 6.dp)
                                .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ProvideTextStyle(
                            MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center)
                        ) {
                            text()
                        }
                    }
                }
                if (confirmButton != null || dismissButton != null) {
                    Buttons(Modifier.padding(top = 18.dp)) {
                        dismissButton?.let { AlertButton(it, isPrimary = false) }
                        confirmButton?.let { AlertButton(it, isPrimary = true) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertButton(button: AlertDialogButton, isPrimary: Boolean) {
    val fill =
        if (isPrimary && button.enabled) MaterialTheme.colorScheme.primary
        else colorResource(R.color.ios_alert_button)
    val label =
        when {
            !button.enabled -> colorResource(R.color.ios_label_secondary)
            isPrimary -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurface
        }
    Box(
        modifier =
            Modifier.heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(fill)
                .clickable(enabled = button.enabled, role = Role.Button, onClick = button.onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = button.text,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = label,
            textAlign = TextAlign.Center,
        )
    }
}

/** Two buttons of equal width. When a label is too long for that, the main one goes on top. */
@Composable
private fun Buttons(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val count = measurables.size
        val half = (constraints.maxWidth - gap * (count - 1)) / count
        val fits = measurables.all { it.maxIntrinsicWidth(constraints.maxHeight) <= half }
        val width = if (fits) half else constraints.maxWidth
        val height = measurables.maxOf { it.minIntrinsicHeight(width) }
        val buttons =
            measurables.map {
                it.measure(constraints.copy(minWidth = width, maxWidth = width, minHeight = height))
            }
        if (fits) {
            layout(constraints.maxWidth, buttons.maxOf { it.height }) {
                buttons.forEachIndexed { index, button ->
                    button.placeRelative(index * (width + gap), 0)
                }
            }
        } else {
            layout(constraints.maxWidth, buttons.sumOf { it.height } + gap * (count - 1)) {
                buttons.reversed().fold(0) { y, button ->
                    button.placeRelative(0, y)
                    y + button.height + gap
                }
            }
        }
    }
}
