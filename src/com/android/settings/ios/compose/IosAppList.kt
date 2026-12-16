/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import android.content.pm.ApplicationInfo
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.rememberDrawablePainter
import com.android.settingslib.spa.framework.theme.SettingsOpacity.alphaForEnabled
import com.android.settingslib.spa.framework.util.wrapOnClickWithLog
import com.android.settingslib.spa.framework.util.wrapOnSwitchWithLog
import com.android.settingslib.spa.widget.preference.SwitchPreferenceModel
import com.android.settingslib.spa.widget.scaffold.MoreOptionsScope
import com.android.settingslib.spaprivileged.model.app.AppListModel
import com.android.settingslib.spaprivileged.model.app.AppRecord
import com.android.settingslib.spaprivileged.model.app.rememberAppRepository
import com.android.settingslib.spaprivileged.template.app.AppList
import com.android.settingslib.spaprivileged.template.app.AppListConfig
import com.android.settingslib.spaprivileged.template.app.AppListInput
import com.android.settingslib.spaprivileged.template.app.AppListItemModel
import com.android.settingslib.spaprivileged.template.app.AppListState
import com.android.settingslib.spaprivileged.template.common.UserProfilePager

/**
 * [com.android.settingslib.spaprivileged.template.app.AppListPage] inside [IosSearchScaffold]. The
 * list, its filters and the profile tabs are still those of SettingsLib.
 */
@Composable
fun <T : AppRecord> IosAppListPage(
    title: String,
    listModel: AppListModel<T>,
    showInstantApps: Boolean = false,
    showSystemAppsInitially: Boolean = false,
    noMoreOptions: Boolean = false,
    matchAnyUserForAdmin: Boolean = false,
    noItemMessage: String? = null,
    moreOptions: @Composable MoreOptionsScope.() -> Unit = {},
    header: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {},
    appList: @Composable AppListInput<T>.() -> Unit = { AppList() },
) {
    var showSystem by rememberSaveable { mutableStateOf(showSystemAppsInitially) }
    IosSearchScaffold(
        title = title,
        actions = {
            if (!noMoreOptions) {
                IosMoreOptionsAction {
                    val text =
                        if (showSystem) {
                            com.android.settingslib.spaprivileged.R.string.menu_hide_system
                        } else {
                            com.android.settingslib.spaprivileged.R.string.menu_show_system
                        }
                    MenuItem(stringResource(text)) { showSystem = !showSystem }
                    moreOptions()
                }
            }
        },
    ) { bottomPadding, searchQuery ->
        UserProfilePager { userGroup ->
            val userIds =
                remember(userGroup) {
                    userGroup.userInfos
                        .map { it.id }
                        .toMutableList()
                        .apply {
                            // In Headless System User Mode, show system user apps when "Show
                            // System" is on.
                            if (
                                android.multiuser.Flags.hsuAppManagement() &&
                                    contains(Process.myUserHandle().identifier) &&
                                    UserManager.isHeadlessSystemUserMode() &&
                                    !contains(UserHandle.USER_SYSTEM)
                            ) {
                                add(UserHandle.USER_SYSTEM)
                            }
                        }
                }
            appList(
                AppListInput(
                    config =
                        AppListConfig(
                            userIds = userIds,
                            showInstantApps = showInstantApps,
                            matchAnyUserForAdmin = matchAnyUserForAdmin,
                        ),
                    listModel = listModel,
                    state = AppListState(showSystem = { showSystem }, searchQuery = searchQuery),
                    header = header,
                    footer = footer,
                    bottomPadding = bottomPadding,
                    noItemMessage = noItemMessage,
                )
            )
        }
    }
}

/** The row of an app that opens a page. */
@Composable
fun <T : AppRecord> AppListItemModel<T>.IosAppListItem(
    enabled: Boolean = true,
    onClick: (() -> Unit)?,
) {
    val repository = rememberAppRepository()
    IosAppRow(
        icon = repository.produceIcon(record.app).value,
        iconDescription = repository.produceIconContentDescription(record.app).value,
        label = label,
        summary = summary,
        enabled = enabled,
        onClick = wrapOnClickWithLog(onClick),
    )
}

/** The row of an app that is one switch. */
@Composable
fun <T : AppRecord> AppListItemModel<T>.IosAppListSwitchItem(
    checked: () -> Boolean?,
    changeable: () -> Boolean,
    onCheckedChange: ((newChecked: Boolean) -> Unit)?,
) {
    IosSwitchRow(
        object : SwitchPreferenceModel {
            override val title = label
            override val summary = this@IosAppListSwitchItem.summary
            override val icon = @Composable { IosAppIcon(record.app) }
            override val checked = checked
            override val changeable = changeable
            override val onCheckedChange = onCheckedChange
        }
    )
}

/** The row of an app that opens a page, with a switch of its own at the end. */
@Composable
fun <T : AppRecord> AppListItemModel<T>.IosAppListTwoTargetSwitchItem(
    onClick: () -> Unit,
    checked: () -> Boolean?,
    changeable: () -> Boolean,
    onCheckedChange: ((newChecked: Boolean) -> Unit)?,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).heightIn(72.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val open = wrapOnClickWithLog(onClick)
        Row(
            modifier =
                Modifier.weight(1f)
                    .clickable(enabled = open != null) { open?.invoke() }
                    .padding(start = 16.dp, top = 10.dp, bottom = 10.dp)
                    .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IosAppIcon(record.app)
            IosRowTexts(label, summary().toString(), Modifier.weight(1f).padding(start = 12.dp))
            IosChevron(Modifier.padding(horizontal = 12.dp))
        }
        Box(Modifier.width(1.dp).height(32.dp).background(MaterialTheme.colorScheme.outlineVariant))
        val value = checked()
        val enabled = changeable()
        val change = wrapOnSwitchWithLog(onCheckedChange)
        val toggle =
            if (value != null && change != null) {
                Modifier.toggleable(
                        value = value,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = change,
                    )
                    .semantics { contentDescription = label }
            } else {
                Modifier
            }
        Box(
            modifier =
                Modifier.then(toggle)
                    .heightIn(min = 72.dp)
                    .padding(start = 12.dp, end = 16.dp)
                    .alphaForEnabled(enabled),
            contentAlignment = Alignment.Center,
        ) {
            IosSwitch(value == true)
        }
    }
}

@Composable
private fun IosAppIcon(app: ApplicationInfo) {
    val repository = rememberAppRepository()
    Image(
        painter = rememberDrawablePainter(repository.produceIcon(app).value),
        contentDescription = repository.produceIconContentDescription(app).value,
        modifier = Modifier.size(40.dp),
    )
}
