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
        isSetupEnabled(context) &&
            !WizardManagerHelper.isAnySetupWizard(context.findActivity()?.intent)

    /** The same for a page that the setup wizard shows as well, in the look of [IosWizardStyle]. */
    @JvmStatic
    fun isSetupEnabled(context: Context): Boolean =
        SettingsThemeHelper.isExpressiveTheme(context) &&
            !DesktopSettingsUtils.shouldShowTopLevelDeviceCategory(context)

    /** Whether the page belongs to the setup of the phone. */
    @JvmStatic
    fun isWizard(context: Context): Boolean =
        WizardManagerHelper.isAnySetupWizard(context.findActivity()?.intent) ||
            !WizardManagerHelper.isUserSetupComplete(context)

    /** Dialogs and views with a theme of their own wrap the activity. */
    private fun Context.findActivity(): Activity? =
        generateSequence(this) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()

    /** [ios] where these pages are enabled, otherwise [android]. */
    @JvmStatic
    fun select(context: Context?, ios: Int, android: Int): Int =
        if (context != null && isEnabled(context)) ios else android

    /** [select] for a page that the setup wizard shows as well. */
    @JvmStatic
    fun selectSetup(context: Context, ios: Int, android: Int): Int =
        if (isSetupEnabled(context)) ios else android
}
