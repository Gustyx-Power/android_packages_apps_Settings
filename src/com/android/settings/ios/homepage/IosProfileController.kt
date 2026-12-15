/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.homepage

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.accounts.TopLevelAccountEntryPreferenceController
import com.android.settings.core.BasePreferenceController
import com.android.settings.ios.IosGoogleAccount
import com.android.settings.ios.IosProfilePreference
import com.android.settings.users.UserSettings
import com.android.settingslib.Utils
import com.android.settingslib.utils.ThreadUtils

/**
 * The homepage card and the Accounts header show the same person: the Google Account once signed
 * in, otherwise the Android user. The account address stays out of both.
 */
class IosProfileController(context: Context, key: String) :
    BasePreferenceController(context, key), DefaultLifecycleObserver {

    private val accounts = TopLevelAccountEntryPreferenceController(context, key)
    private val userManager = mContext.getSystemService(UserManager::class.java)!!
    private var preference: Preference? = null
    private var signedOutSummary: CharSequence? = null
    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = load()
        }

    override fun getAvailabilityStatus() = AVAILABLE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        val preference = screen.findPreference<Preference>(preferenceKey)
        if (preference is IosProfilePreference && accounts.availabilityStatus != AVAILABLE) {
            preference.fragment = UserSettings::class.java.name
            preference.setSummary(R.string.user_settings_title)
        }
        this.preference = preference
        signedOutSummary = preference?.summary
    }

    override fun onStart(owner: LifecycleOwner) {
        if (!IosGoogleAccount.isSignedIn(mContext)) return
        IosGoogleAccount.observe(mContext, observer)
        load()
    }

    override fun onStop(owner: LifecycleOwner) {
        mContext.contentResolver.unregisterContentObserver(observer)
    }

    private fun load() {
        ThreadUtils.postOnBackgroundThread {
            IosGoogleAccount.refresh(mContext)
            ThreadUtils.postOnMainThread { preference?.let(::updateState) }
        }
    }

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        val user = userManager.getUserInfo(UserHandle.myUserId()) ?: return
        val signedIn = IosGoogleAccount.isSignedIn(mContext)
        val profile = IosGoogleAccount.profile(mContext)
        val account = mContext.getString(R.string.ios_google_account)
        preference.title =
            profile?.name ?: if (signedIn && !userManager.isUserNameSet) account else user.name
        preference.summary =
            when {
                !signedIn -> signedOutSummary
                preference is IosProfilePreference ->
                    mContext.getString(R.string.ios_profile_summary_google)
                else -> account.takeUnless { it == preference.title }
            }
        preference.icon = profile?.photo ?: Utils.getUserIcon(mContext, userManager, user)
    }
}
