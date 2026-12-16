/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.os.SystemProperties

/** The version of HenshinOS. A ROM build can set the property to move on without a new Settings. */
object IosHenshinVersion {
    private const val PROPERTY = "ro.henshin.version"
    private const val FIRST = "1.1"

    @JvmStatic
    val name: String
        get() = SystemProperties.get(PROPERTY).ifEmpty { FIRST }
}

/** Everything the update page can show. */
sealed interface IosUpdateState {
    /** There is no update service yet, so nothing can be said about newer versions. */
    data object Unavailable : IosUpdateState

    data object Checking : IosUpdateState

    data object Latest : IosUpdateState

    data object Failed : IosUpdateState

    data class Available(val version: String, val bytes: Long) : IosUpdateState

    /** [progress] goes from 0 to 1. */
    data class Downloading(val version: String, val progress: Float) : IosUpdateState

    data class Ready(val version: String) : IosUpdateState
}

/**
 * Where the update page gets its state from. The download service does not exist yet. It belongs
 * here, and until then the page says so instead of claiming that the phone is up to date.
 *
 * To look at the other states: `adb shell setprop debug.henshin.update available`. The page marks
 * them as a preview.
 */
object IosUpdateService {
    private const val PREVIEW_PROPERTY = "debug.henshin.update"
    private const val PREVIEW_VERSION = "1.2"
    private const val PREVIEW_BYTES = 2_100_000_000L

    fun state(): IosUpdateState = preview(previewName()) ?: IosUpdateState.Unavailable

    fun isPreview(): Boolean = preview(previewName()) != null

    private fun previewName() = SystemProperties.get(PREVIEW_PROPERTY)

    fun preview(name: String): IosUpdateState? =
        when (name) {
            "checking" -> IosUpdateState.Checking
            "latest" -> IosUpdateState.Latest
            "failed" -> IosUpdateState.Failed
            "available" -> IosUpdateState.Available(PREVIEW_VERSION, PREVIEW_BYTES)
            "downloading" -> IosUpdateState.Downloading(PREVIEW_VERSION, .42f)
            "ready" -> IosUpdateState.Ready(PREVIEW_VERSION)
            else -> null
        }

    /** What the button leads to in the preview. Nothing is downloaded or installed. */
    fun previewNext(state: IosUpdateState): IosUpdateState =
        when (state) {
            is IosUpdateState.Available -> IosUpdateState.Downloading(state.version, .42f)
            is IosUpdateState.Downloading -> IosUpdateState.Available(state.version, PREVIEW_BYTES)
            IosUpdateState.Latest,
            IosUpdateState.Failed -> IosUpdateState.Checking
            else -> state
        }
}
