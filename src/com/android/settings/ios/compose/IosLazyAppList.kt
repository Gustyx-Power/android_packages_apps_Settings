/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import android.content.Intent
import android.content.IntentFilter
import android.os.UserHandle
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.settings.R
import com.android.settingslib.spa.framework.compose.LifecycleEffect
import com.android.settingslib.spa.framework.compose.rememberLazyListStateAndHideKeyboardWhenStartScroll
import com.android.settingslib.spa.widget.ui.Spinner
import com.android.settingslib.spaprivileged.framework.compose.DisposableBroadcastReceiverAsUser
import com.android.settingslib.spaprivileged.model.app.AppEntry
import com.android.settingslib.spaprivileged.model.app.AppListModel
import com.android.settingslib.spaprivileged.model.app.AppRecord
import com.android.settingslib.spaprivileged.model.app.userId
import com.android.settingslib.spaprivileged.template.app.AppListInput
import com.android.settingslib.spaprivileged.template.app.AppListItemModel

private val CardRadius = 26.dp

/** Where the name of an app starts: card padding, icon and the gap between them. */
private val NameInset = 68.dp

/**
 * The app list of SettingsLib, drawn as iOS cards: hair lines instead of gaps between the rows, and
 * a plain symbol when there is nothing to show. The apps still come from SettingsLib.
 */
@Composable
fun <T : AppRecord> AppListInput<T>.IosAppList() {
    val source = rememberSource()
    Column(Modifier.fillMaxSize()) {
        val options = source.spinnerOptions.collectAsStateWithLifecycle(null).value
        LaunchedEffect(options) {
            if (options != null && options.none { it.id == source.option.value }) {
                // The options changed and the selected one is gone.
                source.option.value = options.firstOrNull()?.id ?: -1
            }
        }
        if (options != null) {
            Spinner(options, source.option.collectAsState().value) { source.option.value = it }
        }
        val data = source.data.collectAsStateWithLifecycle(null).value ?: return@Column
        val entries = source.entriesOf(data)
        if (entries.isEmpty()) {
            NoApps(state.searchQuery(), noItemMessage, bottomPadding, header, footer)
        } else {
            listModel.Cards(entries, source.optionOf(data), bottomPadding, header, footer)
        }
    }
}

@Composable
private fun <T : AppRecord> AppListModel<T>.Cards(
    entries: List<AppEntry<T>>,
    option: Int,
    bottomPadding: Dp,
    header: @Composable () -> Unit,
    footer: @Composable () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyListStateAndHideKeyboardWhenStartScroll(),
        contentPadding =
            PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = bottomPadding),
    ) {
        item(contentType = "header") { header() }
        items(
            count = entries.size,
            key = { index ->
                entries[index].record.run { listOf(option, app.packageName, app.userId) }
            },
            contentType = { "app" },
        ) { index ->
            val entry = entries[index]
            val group = getGroupTitle(option, entry.record)
            fun isInGroup(other: Int) =
                entries.getOrNull(other)?.let { getGroupTitle(option, it.record) == group } == true
            val first = remember(entries, index) { !isInGroup(index - 1) }
            val last = remember(entries, index) { !isInGroup(index + 1) }
            if (first && group != null) GroupTitle(group)
            val summary = getSummary(option, entry.record) ?: { "" }
            Box(Modifier.clip(cardShape(first, last)).hairLine(visible = !last)) {
                remember(entry) { AppListItemModel(entry.record, entry.label, summary) }.AppItem()
            }
        }
        item(contentType = "footer") { footer() }
    }
}

private fun cardShape(first: Boolean, last: Boolean): RoundedCornerShape {
    val top = if (first) CardRadius else 0.dp
    val bottom = if (last) CardRadius else 0.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

@Composable
private fun Modifier.hairLine(visible: Boolean): Modifier {
    if (!visible) return this
    val color = MaterialTheme.colorScheme.outlineVariant
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return drawWithContent {
        drawContent()
        val inset = NameInset.toPx()
        val y = size.height - .5f
        val start = if (rtl) 0f else inset
        val end = if (rtl) size.width - inset else size.width
        drawLine(color, Offset(start, y), Offset(end, y), 1f)
    }
}

@Composable
private fun GroupTitle(title: String) {
    Text(
        text = title,
        modifier =
            Modifier.padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 8.dp).semantics {
                heading()
            },
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = colorResource(R.color.ios_detail),
    )
}

@Composable
private fun NoApps(
    query: String,
    message: String?,
    bottomPadding: Dp,
    header: @Composable () -> Unit,
    footer: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(bottom = bottomPadding).verticalScroll(rememberScrollState())
    ) {
        header()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            if (query.isNotBlank()) {
                IosEmptyState(
                    icon = R.drawable.ios_bar_search,
                    title = stringResource(R.string.ios_search_no_results, query.trim()),
                    description = stringResource(R.string.ios_search_no_results_hint),
                )
            } else {
                IosEmptyState(
                    icon = R.drawable.ios_glyph_apps,
                    title =
                        message
                            ?: stringResource(
                                com.android.settingslib.spaprivileged.R.string.no_applications
                            ),
                )
            }
        }
        footer()
    }
}

/** A grey symbol, a bold title and an optional explanation. */
@Composable
fun IosEmptyState(@DrawableRes icon: Int, title: String, description: String? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(52.dp),
            tint = colorResource(R.color.ios_label_secondary),
        )
        Text(
            text = title,
            modifier = Modifier.padding(top = 14.dp),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (description != null) {
            Text(
                text = description,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = colorResource(R.color.ios_detail),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Sets up the view model the way the app list of SettingsLib does. */
@Composable
private fun <T : AppRecord> AppListInput<T>.rememberSource(): IosAppListSource<T> {
    val model =
        viewModel(
            modelClass = IosAppListSource.modelClass().kotlin,
            key = config.userIds.toString(),
        )
    val source = remember(model) { IosAppListSource<T>(model) }
    source.config.setIfAbsent(config)
    source.listModel.setIfAbsent(listModel)
    source.showSystem.Sync(state.showSystem)
    source.searchQuery.Sync(state.searchQuery)

    LifecycleEffect(onStart = { source.reloadApps() })
    val packageChanges =
        IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply {
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
    for (userId in config.userIds) {
        DisposableBroadcastReceiverAsUser(packageChanges, UserHandle.of(userId)) {
            source.reloadApps()
        }
    }
    return source
}
