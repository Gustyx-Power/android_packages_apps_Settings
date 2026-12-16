/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.sp
import com.android.settings.R
import com.android.settingslib.spa.framework.theme.SettingsTheme

/**
 * iOS palette and type for the Compose (SPA) pages of Settings.
 *
 * The colors come from the same `ios_*` resources as the View pages, so both themes change
 * together. [SettingsTheme] stays underneath for the SettingsLib typography, radii and spaces that
 * the SPA widgets read directly.
 */
@Composable
fun IosSettingsTheme(content: @Composable () -> Unit) {
    SettingsTheme {
        MaterialTheme(
            colorScheme = iosColorScheme(isSystemInDarkTheme()),
            typography = iosTypography(MaterialTheme.typography),
            content = content,
        )
    }
}

@Composable
private fun iosColorScheme(dark: Boolean): ColorScheme {
    val bg = colorResource(R.color.ios_bg)
    val card = colorResource(R.color.ios_card)
    val label = colorResource(R.color.ios_label)
    val secondary = colorResource(R.color.ios_label_secondary)
    val accent = colorResource(R.color.ios_accent)
    val separator = colorResource(R.color.ios_separator)
    val tile = colorResource(R.color.ios_tile)
    val red = colorResource(R.color.ios_red)
    val onAccent = colorResource(R.color.ios_thumb)
    val base =
        if (dark) {
            darkColorScheme()
        } else {
            lightColorScheme()
        }
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = tile,
        onPrimaryContainer = label,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = tile,
        onSecondaryContainer = label,
        tertiary = accent,
        onTertiary = onAccent,
        background = bg,
        onBackground = label,
        surface = card,
        onSurface = label,
        surfaceVariant = tile,
        onSurfaceVariant = secondary,
        surfaceContainer = bg,
        surfaceContainerLow = card,
        surfaceContainerLowest = card,
        surfaceContainerHigh = tile,
        surfaceContainerHighest = tile,
        surfaceDim = bg,
        surfaceTint = accent,
        surfaceBright = card,
        outline = separator,
        outlineVariant = separator,
        error = red,
        onError = onAccent,
        inverseSurface = label,
        inverseOnSurface = bg,
        inversePrimary = accent,
        scrim = Color.Black,
    )
}

/** iOS sizes: 17 sp for rows, 15 sp for the second line. The system font stays. */
private fun iosTypography(base: Typography): Typography =
    base.copy(
        bodyLarge = base.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp),
        titleLarge = base.titleLarge.copy(fontSize = 20.sp, lineHeight = 25.sp),
        titleMedium = base.titleMedium.copy(fontSize = 17.sp, lineHeight = 22.sp),
        labelLarge = base.labelLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
    )
