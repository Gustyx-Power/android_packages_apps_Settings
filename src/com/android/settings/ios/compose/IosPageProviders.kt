/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import android.os.Bundle
import androidx.compose.runtime.Composable
import com.android.settingslib.spa.framework.common.SettingsPageProvider

/**
 * Wraps a SPA page provider so its page is drawn with [IosSettingsTheme].
 *
 * Every name, argument and entry is answered by the original provider, so navigation, search and
 * metrics see the same page. Only the [Page] composable gains the iOS colors and type.
 */
class IosThemedPageProvider(private val delegate: SettingsPageProvider) :
    SettingsPageProvider by delegate {

    @Composable
    override fun Page(arguments: Bundle?) {
        IosSettingsTheme { delegate.Page(arguments) }
    }
}

/** The same providers in the same order, each page wrapped in the iOS theme. */
fun iosThemedPages(providers: List<SettingsPageProvider>): List<SettingsPageProvider> =
    providers.map { if (it is IosThemedPageProvider) it else IosThemedPageProvider(it) }
