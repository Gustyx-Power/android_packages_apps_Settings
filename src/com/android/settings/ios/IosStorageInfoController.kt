/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.os.storage.StorageManager
import android.text.format.Formatter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.Preference
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import com.android.settings.core.BasePreferenceController
import com.android.settingslib.deviceinfo.PrivateStorageInfo
import com.android.settingslib.deviceinfo.StorageManagerVolumeProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Read all three About values from the same volume snapshot as the Storage dashboard. */
class IosStorageInfoController
@JvmOverloads
constructor(context: Context, key: String, private val io: CoroutineDispatcher = Dispatchers.IO) :
    BasePreferenceController(context, key) {
    private lateinit var group: PreferenceGroup

    override fun getAvailabilityStatus() = AVAILABLE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        group = requireNotNull(screen.findPreference(preferenceKey))
    }

    override fun onViewCreated(viewLifecycleOwner: LifecycleOwner) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val info =
                    withContext(io) {
                        val storage = mContext.getSystemService(StorageManager::class.java)
                        PrivateStorageInfo.getPrivateStorageInfo(
                            StorageManagerVolumeProvider(storage)
                        )
                    }
                group.isVisible = info.totalBytes > 0 && info.freeBytes in 0..info.totalBytes
                if (group.isVisible) {
                    setSize("ios_capacity", info.totalBytes)
                    setSize("ios_available", info.freeBytes)
                    setSize("ios_used", info.totalBytes - info.freeBytes)
                }
            }
        }
    }

    private fun setSize(key: String, bytes: Long) {
        group.findPreference<Preference>(key)?.summary = Formatter.formatFileSize(mContext, bytes)
    }
}
