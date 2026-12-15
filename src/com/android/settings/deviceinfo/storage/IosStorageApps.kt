/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.storage

import java.text.Normalizer
import java.util.Locale

/** Ordering and filtering of the app list on the iOS storage page. */
object IosStorageApps {
    const val TOP_LIMIT = 6
    const val SEARCH_LIMIT = 20

    /** The largest apps, with a stable name order when sizes are equal. */
    @JvmStatic
    fun top(apps: List<IosStorageApp>, limit: Int): List<IosStorageApp> =
        apps
            .filter { it.label.isNotBlank() }
            .sortedWith(compareByDescending<IosStorageApp> { it.size }.thenBy { key(it.label) })
            .take(limit)

    /** Apps whose name contains [query], largest first. An empty query returns [top]. */
    @JvmStatic
    fun search(apps: List<IosStorageApp>, query: String, limit: Int): List<IosStorageApp> {
        val needle = key(query)
        if (needle.isEmpty()) return top(apps, limit)
        return apps
            .filter { it.label.isNotBlank() && key(it.label).contains(needle) }
            .sortedWith(compareByDescending<IosStorageApp> { it.size }.thenBy { key(it.label) })
            .take(limit)
    }

    /** Case and accent insensitive so "aplikasi" finds "Áplikasi". */
    private fun key(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(MARKS, "")
            .lowercase(Locale.getDefault())
            .trim()

    private val MARKS = Regex("\\p{M}+")
}

/** One installed app in the iOS storage list. Sizes are in bytes. */
data class IosStorageApp(
    val packageName: String,
    val label: String,
    val size: Long,
    val lastUsed: Long,
    val uid: Int,
)
