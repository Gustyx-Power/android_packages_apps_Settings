/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.android.settings.utils.DesktopSettingsUtils
import com.android.settingslib.widget.SettingsThemeHelper
import com.google.android.setupcompat.util.WizardManagerHelper

/** Tells where a page may use a layout of its own instead of the Android one. */
object IosPages {

    /** Phones with the expressive theme. Desktop and the setup wizard keep the Android pages. */
    @JvmStatic
    fun isEnabled(context: Context): Boolean =
        SettingsThemeHelper.isExpressiveTheme(context) &&
            !DesktopSettingsUtils.shouldShowTopLevelDeviceCategory(context) &&
            !WizardManagerHelper.isAnySetupWizard(context.findActivity()?.intent)

    /** Dialogs and views with a theme of their own wrap the activity. */
    private fun Context.findActivity(): Activity? =
        generateSequence(this) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()

    /** [ios] where these pages are enabled, otherwise [android]. */
    @JvmStatic
    fun select(context: Context?, ios: Int, android: Int): Int =
        if (context != null && isEnabled(context)) ios else android
}
