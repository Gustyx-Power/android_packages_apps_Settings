/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.os.SystemProperties
import com.android.settings.deviceinfo.firmwareversion.LineageVersionDetailPreferenceController

/** Show the release (24.0) in the About card. Android Details keeps the full build string. */
class IosLineageVersionController(context: Context, key: String) :
    LineageVersionDetailPreferenceController(context, key) {

    override fun getSummary(): CharSequence =
        SystemProperties.get(PROP_RELEASE).ifEmpty { super.getSummary().toString() }

    private companion object {
        const val PROP_RELEASE = "ro.lineage.build.version"
    }
}
