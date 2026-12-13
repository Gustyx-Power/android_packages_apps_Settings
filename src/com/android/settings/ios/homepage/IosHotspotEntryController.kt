/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.homepage

import android.content.Context
import androidx.lifecycle.LifecycleOwner
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import com.android.settings.ios.IosHomepagePreference
import com.android.settings.network.TetherPreferenceController
import com.android.settings.network.TetheredRepository
import com.android.settingslib.TetherUtil
import com.android.settingslib.spa.framework.util.collectLatestWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** Homepage hotspot row; the status is "On" while any tethering is active. */
class IosHotspotEntryController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    private var preference: IosHomepagePreference? = null

    /** Always available to avoid binder calls on the main thread; see [onViewCreated]. */
    override fun getAvailabilityStatus() = AVAILABLE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun onViewCreated(viewLifecycleOwner: LifecycleOwner) {
        flow {
            emit(TetherUtil.isTetherAvailable(mContext) &&
                !TetherPreferenceController.isTetherConfigDisallowed(mContext))
        }
            .flowOn(Dispatchers.Default)
            .collectLatestWithLifecycle(viewLifecycleOwner) { preference?.isVisible = it }

        TetheredRepository(mContext).tetheredTypesFlow()
            .collectLatestWithLifecycle(viewLifecycleOwner) { types ->
                preference?.setStatus(
                    mContext.getString(
                        if (types.isEmpty()) R.string.switch_off_text else R.string.switch_on_text
                    )
                )
            }
    }

    // The destination page already indexes this title; avoid a duplicate search result.
    override fun updateNonIndexableKeys(keys: MutableList<String>) {
        keys += preferenceKey
    }
}
