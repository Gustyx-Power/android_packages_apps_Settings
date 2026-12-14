/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.LifecycleOwner
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.core.BasePreferenceController
import com.android.settingslib.spa.framework.util.collectLatestWithLifecycle
import com.android.settingslib.spaprivileged.framework.common.userManager
import com.android.settingslib.spaprivileged.settingsprovider.settingsGlobalBooleanFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * View version of DeveloperOptionsController, so the row can use the iOS tile and chevron.
 *
 * Visibility follows the same setting and admin check. The XML row carries the debugging
 * restriction and the destination fragment.
 */
class IosDeveloperOptionsController
@JvmOverloads
constructor(
    context: Context,
    preferenceKey: String,
    private val isDevelopmentSettingsEnabledFlow: Flow<Boolean> =
        context.settingsGlobalBooleanFlow(
            name = Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            defaultValue = Build.IS_ENG,
        ),
) : BasePreferenceController(context, preferenceKey) {

    // Unavailable until the flow reports, matching the upstream controller.
    private var availabilityStatus = CONDITIONALLY_UNAVAILABLE
    private var preference: Preference? = null

    override fun getAvailabilityStatus() = availabilityStatus

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun onViewCreated(viewLifecycleOwner: LifecycleOwner) {
        isDevelopmentSettingsEnabledFlow.collectLatestWithLifecycle(viewLifecycleOwner) { enabled ->
            availabilityStatus =
                when {
                    !enabled -> CONDITIONALLY_UNAVAILABLE
                    !isAdminUser() -> DISABLED_FOR_USER
                    else -> AVAILABLE
                }
            preference?.isVisible = availabilityStatus == AVAILABLE
        }
    }

    private suspend fun isAdminUser(): Boolean =
        withContext(Dispatchers.Default) { mContext.userManager.isAdminUser }
}
