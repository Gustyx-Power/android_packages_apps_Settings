/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.os.UserManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.android.settings.core.BasePreferenceController

/** Shared state of the Cellular page: the SIM that carries data and whether rows apply. */
internal object IosCellular {

    /** The default data SIM, or the first active SIM when no default is set. */
    fun dataSubId(context: Context): Int {
        val subscriptions =
            context.getSystemService(SubscriptionManager::class.java)
                ?: return SubscriptionManager.INVALID_SUBSCRIPTION_ID
        val default = SubscriptionManager.getDefaultDataSubscriptionId()
        if (subscriptions.getActiveSubscriptionInfo(default) != null) return default
        return subscriptions.activeSubscriptionInfoList?.firstOrNull()?.subscriptionId
            ?: SubscriptionManager.INVALID_SUBSCRIPTION_ID
    }

    /**
     * Rows that need a SIM stay visible but disabled without one, like iOS. Devices without a modem
     * and users who may not change mobile networks do not see them.
     */
    fun availability(context: Context): Int =
        when {
            context.getSystemService(TelephonyManager::class.java)?.isDataCapable != true ->
                BasePreferenceController.UNSUPPORTED_ON_DEVICE
            context
                .getSystemService(UserManager::class.java)
                ?.hasUserRestriction(UserManager.DISALLOW_CONFIG_MOBILE_NETWORKS) == true ->
                BasePreferenceController.DISABLED_FOR_USER
            !SubscriptionManager.isValidSubscriptionId(dataSubId(context)) ->
                BasePreferenceController.DISABLED_DEPENDENT_SETTING
            else -> BasePreferenceController.AVAILABLE
        }
}
