/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemProperties
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import java.util.HexFormat

private const val MAINTAINER = "ro.henshin.maintainer"

/** The package of the framework, which carries the platform certificate of the ROM. */
private const val FRAMEWORK = "android"

fun IosHenshinBuild.Companion.read(context: Context) =
    IosHenshinBuild(
        Build.DEVICE,
        SystemProperties.get(MAINTAINER),
        context.resources.getStringArray(R.array.ios_henshin_official_builds).toList(),
    ) { digest ->
        context.packageManager.hasSigningCertificate(
            FRAMEWORK,
            HexFormat.of().parseHex(digest),
            PackageManager.CERT_INPUT_SHA256,
        )
    }

/** The maintainer on About. Without a known one there is no row. */
class IosMaintainerController(context: Context, key: String) :
    BasePreferenceController(context, key) {
    private val maintainer = IosHenshinBuild.read(context).maintainer

    override fun getAvailabilityStatus() =
        if (maintainer != null) AVAILABLE else UNSUPPORTED_ON_DEVICE

    override fun getSummary(): CharSequence? = maintainer
}
