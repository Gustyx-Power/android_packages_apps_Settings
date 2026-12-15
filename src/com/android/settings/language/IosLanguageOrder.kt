/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.language

/** Reorder a snapshot without changing the system list before confirmation. */
object IosLanguageOrder {
    @JvmStatic
    fun move(tags: List<String>, from: Int, to: Int): List<String> {
        if (from !in tags.indices || to !in tags.indices || from == to) return tags.toList()
        return tags.toMutableList().apply { add(to, removeAt(from)) }
    }
}
