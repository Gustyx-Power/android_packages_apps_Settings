/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.storage

/** Device capacity and the current profile's share of it, in bytes. */
class IosStorageUsage private constructor(val total: Long, val used: Long, val sizes: List<Long>) {
    val free: Long = total - used

    companion object {
        @JvmStatic
        fun from(
            total: Long,
            used: Long,
            apps: Long,
            games: Long,
            images: Long,
            video: Long,
            audio: Long,
            system: Long,
        ): IosStorageUsage? {
            if (total <= 0 || used !in 0..total) return null
            // Other includes files, temporary data and other users. Adding their estimates
            // individually would double-count shared code and the minimum temporary file size.
            var other = used
            for (bytes in longArrayOf(apps, games, images, video, audio, system)) {
                if (bytes !in 0..other) return null
                other -= bytes
            }
            return IosStorageUsage(
                total,
                used,
                listOf(apps + games, images + video + audio, system, other),
            )
        }
    }
}
