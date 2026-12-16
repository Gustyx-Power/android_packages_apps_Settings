/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import android.app.admin.DevicePolicyResources.Strings.Settings
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.settingslib.RestrictedLockUtilsInternal
import com.android.settingslib.spa.framework.common.SettingsPageProvider
import com.android.settingslib.spa.framework.compose.navigator
import com.android.settingslib.spa.framework.compose.rememberContext
import com.android.settingslib.spa.framework.util.filterItem
import com.android.settingslib.spa.widget.preference.PreferenceModel
import com.android.settingslib.spa.widget.preference.SwitchPreferenceModel
import com.android.settingslib.spa.widget.ui.AnnotatedText
import com.android.settingslib.spa.widget.ui.Footer
import com.android.settingslib.spaprivileged.R
import com.android.settingslib.spaprivileged.framework.compose.getPlaceholder
import com.android.settingslib.spaprivileged.model.app.AppListModel
import com.android.settingslib.spaprivileged.model.app.AppRecord
import com.android.settingslib.spaprivileged.model.app.PackageManagers
import com.android.settingslib.spaprivileged.model.app.toRoute
import com.android.settingslib.spaprivileged.model.app.userId
import com.android.settingslib.spaprivileged.model.enterprise.EnterpriseRepository
import com.android.settingslib.spaprivileged.model.enterprise.Restrictions
import com.android.settingslib.spaprivileged.template.app.AppInfoProvider
import com.android.settingslib.spaprivileged.template.app.AppListItemModel
import com.android.settingslib.spaprivileged.template.app.TogglePermissionAppListModel
import com.android.settingslib.spaprivileged.template.app.TogglePermissionAppListProvider
import com.android.settingslib.spaprivileged.template.app.TogglePermissionAppListTemplate
import com.android.settingslib.spaprivileged.template.app.getRestrictions
import com.android.settingslib.spaprivileged.template.app.isChangeableWithSystemUidCheck
import com.android.settingslib.spaprivileged.template.app.isSystemOrRootUid
import com.android.settingslib.spaprivileged.template.preference.RestrictedSwitchPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

// Names and arguments of the two SettingsLib pages. They are part of the routes other apps use.
private const val LIST_PAGE = "TogglePermissionAppList"
private const val INFO_PAGE = "TogglePermissionAppInfoPage"
private const val PERMISSION = "permission"
private const val PACKAGE_NAME = "rt_packageName"
private const val USER_ID = "rt_userId"

/**
 * The special access pages of SettingsLib with iOS bars and rows.
 *
 * Routes, search entries and the permission models are unchanged. Only the two page bodies are
 * drawn here, because SettingsLib offers no way to replace their scaffold.
 */
fun iosTogglePermissionPages(
    providers: List<TogglePermissionAppListProvider>
): List<SettingsPageProvider> {
    val byType = providers.associateBy { it.permissionType }
    return TogglePermissionAppListTemplate(providers).createPageProviders().map { page ->
        when (page.name) {
            LIST_PAGE -> IosTogglePermissionListPage(page, byType)
            INFO_PAGE -> IosTogglePermissionInfoPage(page, byType)
            else -> page
        }
    }
}

private class IosTogglePermissionListPage(
    page: SettingsPageProvider,
    private val providers: Map<String, TogglePermissionAppListProvider>,
) : SettingsPageProvider by page {
    @Composable
    override fun Page(arguments: Bundle?) {
        val provider = providers.getValue(arguments!!.getString(PERMISSION)!!)
        PermissionList(provider, rememberContext(provider::createModel))
    }
}

private class IosTogglePermissionInfoPage(
    page: SettingsPageProvider,
    private val providers: Map<String, TogglePermissionAppListProvider>,
) : SettingsPageProvider by page {
    @Composable
    override fun Page(arguments: Bundle?) {
        val provider = providers.getValue(arguments!!.getString(PERMISSION)!!)
        PermissionInfo(
            rememberContext(provider::createModel),
            arguments.getString(PACKAGE_NAME)!!,
            arguments.getInt(USER_ID),
        )
    }
}

@Composable
private fun <T : AppRecord> PermissionList(
    provider: TogglePermissionAppListProvider,
    model: TogglePermissionAppListModel<T>,
) {
    val context = LocalContext.current
    IosAppListPage(
        title = stringResource(model.pageTitleResId),
        listModel =
            remember(model) {
                PermissionListModel(context, model, provider.getAppInfoRoutePrefix())
            },
        showSystemAppsInitially = model.showSystemAppsInitially,
    )
}

private class PermissionListModel<T : AppRecord>(
    private val context: Context,
    private val model: TogglePermissionAppListModel<T>,
    private val infoRoute: String,
) : AppListModel<T> {
    override fun transform(userIdFlow: Flow<Int>, appListFlow: Flow<List<ApplicationInfo>>) =
        model.transform(userIdFlow, appListFlow)

    override fun filter(userIdFlow: Flow<Int>, option: Int, recordListFlow: Flow<List<T>>) =
        model.filter(userIdFlow, recordListFlow.filterItem { !it.isSystemOrRootUid() })

    @Composable
    override fun getSummary(option: Int, record: T): () -> CharSequence {
        val allowed = model.isAllowed(record)
        val restrictions =
            model.getRestrictions(record.app.userId, record.app.packageName, allowed())
        val block by
            produceState<PermissionBlock?>(initialValue = null, restrictions) {
                value = withContext(Dispatchers.IO) { PermissionBlock.of(context, restrictions) }
            }
        return {
            when (val current = block) {
                null -> context.getPlaceholder()
                PermissionBlock.None ->
                    when (allowed()) {
                        true -> context.getString(R.string.app_permission_summary_allowed)
                        false -> context.getString(R.string.app_permission_summary_not_allowed)
                        null -> context.getPlaceholder()
                    }
                is PermissionBlock.Fixed -> current.summary
                is PermissionBlock.Admin ->
                    when (model.switchifBlockedByAdminOverrideCheckedValueTo ?: allowed()) {
                        true -> current.enabled
                        false -> current.disabled
                        null -> ""
                    }
            }
        }
    }

    @Composable
    override fun AppListItemModel<T>.AppItem() {
        IosAppListItem(onClick = navigator("$infoRoute/${record.app.toRoute()}"))
    }
}

/** The row on App info that opens one special access page, if the app can have that access. */
@Composable
fun IosPermissionEntry(provider: TogglePermissionAppListProvider, app: ApplicationInfo) {
    PermissionEntry(provider, rememberContext(provider::createModel), app)
}

@Composable
private fun <T : AppRecord> PermissionEntry(
    provider: TogglePermissionAppListProvider,
    model: TogglePermissionAppListModel<T>,
    app: ApplicationInfo,
) {
    val record = remember(app) { model.transformItem(app) }
    if (!remember(record) { model.isChangeableWithSystemUidCheck(record) }) return
    val context = LocalContext.current
    val route = provider.getAppInfoRoutePrefix()
    val listModel = remember(model) { PermissionListModel(context, model, route) }
    val entrySummary = listModel.getSummary(0, record)
    IosPreference(
        object : PreferenceModel {
            override val title = stringResource(model.pageTitleResId)
            override val summary = entrySummary
            override val onClick = navigator("$route/${app.toRoute()}")
        }
    )
}

/** What the second line of a restricted app says, in the order SettingsLib checks it. */
private sealed interface PermissionBlock {
    data object None : PermissionBlock

    data class Fixed(val summary: String) : PermissionBlock

    data class Admin(val enabled: String, val disabled: String) : PermissionBlock

    companion object {
        private const val REASON_PHONE_STATE = "phone_state"

        fun of(context: Context, restrictions: Restrictions): PermissionBlock {
            val off = com.android.settingslib.R.string.disabled
            val userId = restrictions.userId
            val users = UserManager.get(context)
            if (restrictions.keys.any { users.hasBaseUserRestriction(it, UserHandle.of(userId)) }) {
                return Fixed(context.getString(off))
            }
            val admin =
                restrictions.keys.firstNotNullOfOrNull {
                    RestrictedLockUtilsInternal.checkIfRestrictionEnforced(context, it, userId)
                }
            if (admin != null) {
                val enterprise = EnterpriseRepository(context)
                return Admin(
                    enabled =
                        enterprise.getAdminSummaryString(
                            com.android.settingslib.R.string.enabled,
                            Settings.ENABLED_BY_ADMIN_SWITCH_SUMMARY,
                            com.android.settingslib.widget.restricted.R.string.enabled_by_admin,
                            admin,
                            userId,
                        ),
                    disabled =
                        enterprise.getAdminSummaryString(
                            off,
                            Settings.DISABLED_BY_ADMIN_SWITCH_SUMMARY,
                            com.android.settingslib.widget.restricted.R.string.disabled_by_admin,
                            admin,
                            userId,
                        ),
                )
            }
            val confirmation = restrictions.enhancedConfirmation ?: return None
            if (confirmation.isRestrictedSettingAllowed == true) return None
            val intent =
                RestrictedLockUtilsInternal.checkIfRequiresEnhancedConfirmation(
                    context,
                    confirmation.key,
                    confirmation.packageName,
                ) ?: return None
            val inCall = intent.getStringExtra(Intent.EXTRA_REASON) == REASON_PHONE_STATE
            return Fixed(
                context.getString(
                    if (inCall) com.android.settingslib.R.string.disabled_in_phone_call_text
                    else off
                )
            )
        }
    }
}

@Composable
private fun <T : AppRecord> PermissionInfo(
    model: TogglePermissionAppListModel<T>,
    packageName: String,
    userId: Int,
) {
    val packageInfo =
        remember(packageName, userId) { PackageManagers.getPackageInfoAsUser(packageName, userId) }
            ?: return
    IosRegularScaffold(title = stringResource(model.pageTitleResId)) {
        remember(packageInfo) { AppInfoProvider(packageInfo) }.AppInfo(displayVersion = true)
        packageInfo.applicationInfo?.let { PermissionSwitch(model, it, userId) }
        Footer { AnnotatedText(model.footerResId) }
    }
}

@Composable
private fun <T : AppRecord> PermissionSwitch(
    model: TogglePermissionAppListModel<T>,
    app: ApplicationInfo,
    userId: Int,
) {
    val record =
        produceState<T?>(initialValue = null, app) {
                value = withContext(Dispatchers.Default) { model.transformItem(app) }
            }
            .value ?: return
    val isChangeable by
        produceState(initialValue = false, record) {
            value =
                withContext(Dispatchers.Default) { model.isChangeableWithSystemUidCheck(record) }
        }
    val isAllowed = model.isAllowed(record)
    val switch =
        object : SwitchPreferenceModel {
            override val title = stringResource(model.switchTitleResId)
            override val checked = isAllowed
            override val changeable = { isChangeable }
            override val onCheckedChange: (Boolean) -> Unit = { model.setAllowed(record, it) }
        }
    val restrictions = model.getRestrictions(userId, app.packageName, isAllowed())
    val context = LocalContext.current
    // Changes of the switch change the restrictions too, so remember what a result belongs to.
    val checkedBlock by
        produceState<Pair<Restrictions, PermissionBlock>?>(initialValue = null, restrictions) {
            value =
                withContext(Dispatchers.IO) {
                    restrictions to PermissionBlock.of(context, restrictions)
                }
        }
    val block = checkedBlock?.second ?: return
    IosCategory {
        if (block == PermissionBlock.None) {
            IosSwitchRow(
                object : SwitchPreferenceModel by switch {
                    override val onCheckedChange: (Boolean) -> Unit = {
                        // Ignore a tap that arrives before the new restrictions are known.
                        if (checkedBlock?.first == restrictions) switch.onCheckedChange?.invoke(it)
                    }
                },
                drawCard = false,
            )
        } else {
            // Explains who blocks the switch when it is tapped.
            RestrictedSwitchPreference(
                model = switch,
                restrictions = restrictions,
                ifBlockedByAdminOverrideCheckedValueTo =
                    model.switchifBlockedByAdminOverrideCheckedValueTo,
            )
        }
    }
}
