/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.storage

import android.app.settings.SettingsEnums
import android.content.Context
import android.content.pm.PackageManager
import android.icu.text.RelativeDateTimeFormatter
import android.os.UserHandle
import android.text.format.DateUtils
import android.text.format.Formatter
import android.util.ArrayMap
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.applications.AppInfoBase
import com.android.settings.applications.appinfo.AppInfoDashboardFragment
import com.android.settings.core.BasePreferenceController
import com.android.settings.ios.IosPages
import com.android.settings.ios.IosValuePreference
import com.android.settingslib.utils.StringUtil

/** Fills the iOS storage app card with the largest apps and filters it from the search field. */
class IosStorageAppsPreferenceController
constructor(context: Context, private val host: SettingsPreferenceFragment) :
    BasePreferenceController(context, KEY) {

    private var category: PreferenceCategory? = null
    private var allApps: Preference? = null
    private var allAppsAction: Runnable? = null
    private var apps: List<IosStorageApp> = emptyList()
    private var query: String = ""
    private var visible: Boolean = true
    private val icons = ArrayMap<String, android.graphics.drawable.Drawable>()
    private val packageManager: PackageManager = context.packageManager
    private val userId = UserHandle.myUserId()

    override fun getAvailabilityStatus(): Int =
        if (IosPages.isEnabled(mContext)) AVAILABLE_UNSEARCHABLE else CONDITIONALLY_UNAVAILABLE

    override fun getPreferenceKey(): String = KEY

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        category = screen.findPreference(KEY)
        allApps = category?.findPreference(KEY_ALL_APPS)
        allApps?.setOnPreferenceClickListener {
            allAppsAction?.run()
            true
        }
        category?.isVisible = visible
        rebuild()
    }

    fun setAllAppsAction(action: Runnable) {
        allAppsAction = action
    }

    fun setApps(apps: List<IosStorageApp>) {
        if (this.apps == apps) return
        this.apps = apps
        rebuild()
    }

    fun setVisible(visible: Boolean) {
        this.visible = visible
        category?.isVisible = visible
    }

    /** Filters the list and returns whether [query] was new. */
    fun setQuery(query: String): Boolean {
        if (this.query == query) return false
        this.query = query
        rebuild()
        return true
    }

    private fun rebuild() {
        val group = category ?: return
        for (index in group.preferenceCount - 1 downTo 0) {
            val preference = group.getPreference(index)
            if (preference.key?.startsWith(KEY_APP) == true) {
                group.removePreference(preference)
            }
        }
        if (apps.isEmpty()) {
            // The loader has not returned the app list yet.
            allApps?.isVisible = false
            group.addPreference(loadingPreference())
            return
        }
        val searching = query.trim().isNotEmpty()
        allApps?.isVisible = !searching
        val shown =
            if (searching) {
                IosStorageApps.search(apps, query, IosStorageApps.SEARCH_LIMIT)
            } else {
                IosStorageApps.top(apps, IosStorageApps.TOP_LIMIT)
            }
        shown.forEachIndexed { index, app -> group.addPreference(appPreference(app, index)) }
        if (searching && shown.isEmpty()) {
            group.addPreference(
                Preference(mContext).apply {
                    key = KEY_APP + "empty"
                    title = mContext.getString(R.string.ios_storage_no_apps)
                    isSelectable = false
                    order = 0
                }
            )
        }
    }

    private fun loadingPreference(): Preference =
        Preference(mContext).apply {
            key = KEY_APP + "loading"
            title = mContext.getString(R.string.ios_storage_loading)
            isSelectable = false
            order = 0
        }

    private fun appPreference(app: IosStorageApp, order: Int): Preference =
        IosValuePreference(mContext).apply {
            key = KEY_APP + app.packageName
            title = app.label
            value = Formatter.formatFileSize(mContext, app.size)
            summary = lastUsed(app.lastUsed)
            icon = icon(app)
            isIconSpaceReserved = true
            this.order = order
            setOnPreferenceClickListener {
                AppInfoBase.startAppInfoFragment(
                    AppInfoDashboardFragment::class.java,
                    app.label,
                    app.packageName,
                    app.uid,
                    host,
                    REQUEST_CODE,
                    SettingsEnums.SETTINGS_STORAGE_CATEGORY,
                )
                true
            }
        }

    private fun lastUsed(lastUsed: Long): CharSequence? {
        val now = System.currentTimeMillis()
        if (lastUsed <= 0 || lastUsed > now) return null
        return mContext.getString(
            R.string.ios_storage_last_used,
            StringUtil.formatRelativeTime(
                mContext,
                (now - lastUsed).coerceAtLeast(DateUtils.MINUTE_IN_MILLIS).toDouble(),
                false,
                RelativeDateTimeFormatter.Style.LONG,
            ),
        )
    }

    private fun icon(app: IosStorageApp): android.graphics.drawable.Drawable? {
        icons[app.packageName]?.let {
            return it
        }
        return try {
            val info =
                packageManager.getApplicationInfoAsUser(app.packageName, 0, UserHandle.of(userId))
            com.android.settings.Utils.getBadgedIcon(mContext, info).also {
                icons[app.packageName] = it
            }
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    companion object {
        const val KEY = "ios_storage_apps_category"
        const val KEY_ALL_APPS = "ios_storage_all_apps"
        private const val KEY_APP = "ios_storage_app_"
        private const val REQUEST_CODE = 1002
    }
}
