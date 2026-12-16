/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

/**
 * Whether this ROM is an official build and who maintains it.
 *
 * Official means that the team has listed the device together with the certificate that signed the
 * ROM. A property could be set by anybody, but signing needs the private key. What remains is that
 * somebody changes this list in their own copy of Settings.
 *
 * [isSignedBy] tells whether the ROM is signed with the certificate of this SHA-256 digest.
 */
class IosHenshinBuild(
    device: String,
    private val declaredMaintainer: String,
    approved: List<String>,
    isSignedBy: (digest: String) -> Boolean,
) {
    private val approvedMaintainer: String? =
        approved
            .map { it.split('|') }
            .firstOrNull { it.size == 3 && it[0] == device && isSignedBy(it[2]) }
            ?.get(1)

    val isOfficial: Boolean
        get() = approvedMaintainer != null

    /** A community build names its own maintainer. Without a name, nobody is made responsible. */
    val maintainer: String?
        get() = approvedMaintainer ?: declaredMaintainer.trim().ifEmpty { null }

    companion object
}
