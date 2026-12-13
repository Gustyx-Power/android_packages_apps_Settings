/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.homepage

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.widget.NestedScrollView
import com.android.settings.R
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule

/**
 * Spike: floating liquid-glass search bar at the bottom of the homepage.
 *
 * The homepage list stays a View hierarchy. The glass redraws that list through a canvas
 * backdrop, so the existing fragments and containers are left untouched.
 */
object GlassSearchBar {

    private const val BAR_HEIGHT_DP = 52
    private const val BAR_MARGIN_DP = 12

    @JvmStatic
    fun attach(activity: Activity) {
        val container =
            activity.findViewById<CoordinatorLayout>(R.id.settings_homepage_container) ?: return
        val content =
            activity.findViewById<NestedScrollView>(R.id.main_content_scrollable_container)
                ?: return
        val topSearch = activity.findViewById<View>(R.id.search_action_bar)

        // The glass samples the list; bump this whenever the list moves or relayouts.
        val revision = mutableIntStateOf(0)
        content.viewTreeObserver.addOnScrollChangedListener { revision.intValue++ }
        content.viewTreeObserver.addOnGlobalLayoutListener { revision.intValue++ }

        // Let the last rows scroll above the floating bar.
        val density = activity.resources.displayMetrics.density
        content.clipToPadding = false
        content.setPadding(
            content.paddingLeft,
            content.paddingTop,
            content.paddingRight,
            content.paddingBottom + ((BAR_HEIGHT_DP + BAR_MARGIN_DP * 2) * density).toInt(),
        )

        val glass = ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                GlassSearchBarContent(content, revision) { topSearch?.performClick() }
            }
        }
        container.addView(
            glass,
            CoordinatorLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                .apply { gravity = Gravity.BOTTOM },
        )
    }
}

@Composable
private fun GlassSearchBarContent(
    content: NestedScrollView,
    revision: MutableIntState,
    onClick: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val foreground = if (dark) Color.White else Color.Black
    val hint = foreground.copy(alpha = 0.6f)
    val surface = if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.35f)

    val glassPosition = remember { FloatArray(2) }
    val contentPosition = remember { IntArray(2) }
    val backdrop = rememberCanvasBackdrop {
        revision.intValue // Redraw when the list scrolls or relayouts.
        content.getLocationInWindow(contentPosition)
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            // View.draw() skips the parent-applied scroll offset, so apply it here.
            native.translate(
                contentPosition[0] - glassPosition[0],
                contentPosition[1] - glassPosition[1] - content.scrollY,
            )
            content.draw(native)
            native.restore()
        }
    }

    Row(
        modifier =
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .height(52.dp)
                .onGloballyPositioned {
                    val position: Offset = it.positionInWindow()
                    glassPosition[0] = position.x
                    glassPosition[1] = position.y
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(4.dp.toPx())
                        lens(16.dp.toPx(), 32.dp.toPx())
                    },
                    onDrawSurface = { drawRect(surface) },
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_homepage_search),
            contentDescription = null,
            colorFilter = ColorFilter.tint(hint),
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        BasicText(
            text = stringResource(R.string.homepage_search),
            style = TextStyle(color = hint, fontSize = 17.sp),
        )
        Spacer(Modifier.weight(1f))
        Image(
            painter = painterResource(R.drawable.ic_settings_mic),
            contentDescription = null,
            colorFilter = ColorFilter.tint(hint),
            modifier = Modifier.size(22.dp),
        )
    }
}
