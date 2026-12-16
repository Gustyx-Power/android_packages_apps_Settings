/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.settings.R
import com.android.settingslib.spa.framework.compose.LocalNavController
import com.android.settingslib.spa.framework.compose.hideKeyboardAction
import com.android.settingslib.spa.framework.compose.rememberDrawablePainter
import com.android.settingslib.spa.widget.scaffold.MoreOptionsScope

private val BarHeight = 56.dp
private val BarButtonSize = 44.dp

// The back button of View pages starts here.
private val BarInset = 22.dp

/** [com.android.settingslib.spa.widget.scaffold.RegularScaffold] with the iOS title bar. */
@Composable
fun IosRegularScaffold(
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    IosScaffold(title, bar = { IosTitleBar(title, actions) }) { top, bottom ->
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(top))
            content()
            Spacer(Modifier.height(bottom))
        }
    }
}

/**
 * [com.android.settingslib.spa.widget.scaffold.SearchScaffold] with the iOS title bar. The search
 * button turns the bar into a search field, "Cancel" and the back gesture turn it back.
 */
@Composable
fun IosSearchScaffold(
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (bottomPadding: Dp, searchQuery: () -> String) -> Unit,
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    val query = rememberTextFieldState()
    IosScaffold(
        title,
        bar = {
            if (searching) {
                IosSearchBar(query) {
                    searching = false
                    query.clearText()
                }
            } else {
                IosTitleBar(title) {
                    IosBarButton(
                        R.drawable.ios_bar_search,
                        stringResource(androidx.appcompat.R.string.search_menu_title),
                    ) {
                        searching = true
                    }
                    actions()
                }
            }
        },
    ) { top, bottom ->
        Box(Modifier.padding(top = top).focusable().fillMaxSize()) {
            content(bottom) { if (searching) query.text.toString() else "" }
        }
    }
}

@Composable
private fun IosScaffold(
    title: String,
    bar: @Composable () -> Unit,
    content: @Composable (top: Dp, bottom: Dp) -> Unit,
) {
    // TalkBack announces the activity title when the page opens.
    val context = LocalContext.current
    LaunchedEffect(title) { context.findActivity()?.title = title }
    Scaffold(
        topBar = {
            Box(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Top
                        )
                    )
            ) {
                bar()
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        val direction = LocalLayoutDirection.current
        Box(
            Modifier.padding(
                start = padding.calculateStartPadding(direction),
                end = padding.calculateEndPadding(direction),
            )
        ) {
            content(padding.calculateTopPadding(), padding.calculateBottomPadding())
        }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/** Back button, small title in the middle of the screen, actions. */
@Composable
private fun IosTitleBar(title: String, actions: @Composable RowScope.() -> Unit) {
    val navController = LocalNavController.current
    Layout(
        contents =
            listOf(
                {
                    Box(Modifier.padding(start = BarInset, end = 12.dp)) {
                        IosBarButton(
                            R.drawable.ios_bar_back,
                            stringResource(
                                androidx.appcompat.R.string.abc_action_bar_up_description
                            ),
                        ) {
                            navController.navigateBack()
                        }
                    }
                },
                {
                    Text(
                        text = title,
                        modifier = Modifier.semantics { heading() },
                        style =
                            MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = BarInset),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                },
            ),
        modifier = Modifier.fillMaxWidth().height(BarHeight),
    ) { (backs, titles, ends), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val back = backs.single().measure(loose)
        val end = ends.single().measure(loose.copy(maxWidth = constraints.maxWidth - back.width))
        val room = constraints.maxWidth - back.width - end.width
        val text = titles.single().measure(loose.copy(maxWidth = room))
        layout(constraints.maxWidth, constraints.maxHeight) {
            fun middle(height: Int) = (constraints.maxHeight - height) / 2
            back.placeRelative(0, middle(back.height))
            end.placeRelative(constraints.maxWidth - end.width, middle(end.height))
            // Centered on the screen. A title too long for that moves into the space that is left.
            val x =
                ((constraints.maxWidth - text.width) / 2).coerceIn(
                    back.width,
                    back.width + room - text.width,
                )
            text.placeRelative(x, middle(text.height))
        }
    }
}

/** The round glass button of the View title bar. */
@Composable
fun IosBarButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val glass = remember(context) { context.getDrawable(R.drawable.ios_glass_circle) }
    Box(
        modifier =
            Modifier.size(BarButtonSize)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(rememberDrawablePainter(glass), contentDescription = null, Modifier.fillMaxSize())
        Icon(
            painterResource(icon),
            contentDescription = description,
            modifier = Modifier.size(22.dp),
            tint = colorResource(R.color.ios_label),
        )
    }
}

/** [com.android.settingslib.spa.widget.scaffold.MoreOptionsAction] with the iOS button and menu. */
@Composable
fun IosMoreOptionsAction(content: @Composable MoreOptionsScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IosBarButton(
            R.drawable.ios_bar_more,
            stringResource(androidx.appcompat.R.string.abc_action_menu_overflow_description),
        ) {
            expanded = true
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            val scope = remember {
                object : MoreOptionsScope() {
                    override fun dismiss() {
                        expanded = false
                    }
                }
            }
            scope.content()
        }
    }
}

@Composable
private fun IosSearchBar(query: TextFieldState, onClose: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    val hideKeyboard = hideKeyboardAction()
    val hint = stringResource(androidx.appcompat.R.string.abc_search_hint)
    val style = MaterialTheme.typography.bodyLarge
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().height(BarHeight).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier.weight(1f)
                    .height(BarButtonSize)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ios_bar_search),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = secondary,
            )
            BasicTextField(
                state = query,
                modifier =
                    Modifier.weight(1f)
                        .padding(horizontal = 8.dp)
                        .focusRequester(focusRequester)
                        .semantics { contentDescription = hint },
                textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { hideKeyboard() },
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorator = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.text.isEmpty()) {
                            Text(hint, color = secondary, style = style, maxLines = 1)
                        }
                        field()
                    }
                },
            )
            if (query.text.isNotEmpty()) {
                Box(
                    modifier =
                        Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button) {
                            query.clearText()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ios_bar_clear),
                        contentDescription =
                            stringResource(
                                androidx.appcompat.R.string.abc_searchview_description_clear
                            ),
                        modifier = Modifier.size(18.dp),
                        tint = secondary,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.cancel),
            modifier =
                Modifier.padding(start = 4.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClose)
                    .padding(horizontal = 10.dp, vertical = 12.dp),
            style = style,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
    BackHandler(onBack = onClose)
    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
}
