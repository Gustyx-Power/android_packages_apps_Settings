/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.android.settings.R
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule

private const val HEADER_SCALE = 2

/**
 * Liquid glass behind a view that floats over a scrolling list.
 *
 * The glass is a ComposeView placed just below the target in the container's drawing order. It
 * redraws the scrolling list through a Backdrop canvas backdrop, so the fragments and containers
 * stay as they are, and the target keeps its clicks and accessibility.
 */
object IosGlass {

    enum class Style {
        SEARCH,

        /** A text field over rows of text: more blur and tint keep what is typed readable. */
        FIELD,
        HEADER,
    }

    /**
     * Adds the glass behind [target] in [container] and keeps it on the target's bounds. A scrolling
     * [source] without a background of its own needs [base], or the sharp rows show through.
     */
    fun attachBehind(
        target: View,
        source: View,
        container: ViewGroup,
        id: Int,
        style: Style,
        @ColorInt base: Int = 0,
    ): ComposeView {
        var anchor = target
        while (anchor.parent !== container) anchor = anchor.parent as View

        // The glass samples the list; bump this whenever the list moves or relayouts.
        val revision = mutableIntStateOf(0)
        source.viewTreeObserver.addOnScrollChangedListener { revision.intValue++ }
        source.viewTreeObserver.addOnGlobalLayoutListener { revision.intValue++ }

        val glass =
            ComposeView(container.context).apply {
                this.id = id
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setViewCompositionStrategy(
                    ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
                )
                setContent { GlassContent(source, revision, style, base) }
            }
        container.addView(glass, container.indexOfChild(anchor), ViewGroup.LayoutParams(0, 0))

        val targetLocation = IntArray(2)
        val containerLocation = IntArray(2)
        val follow =
            View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                target.getLocationInWindow(targetLocation)
                container.getLocationInWindow(containerLocation)
                val params = glass.layoutParams
                if (params.width != target.width || params.height != target.height) {
                    params.width = target.width
                    params.height = target.height
                    glass.layoutParams = params
                }
                glass.translationX = (targetLocation[0] - containerLocation[0]).toFloat()
                glass.translationY = (targetLocation[1] - containerLocation[1]).toFloat()
                revision.intValue++
            }
        target.addOnLayoutChangeListener(follow)
        container.addOnLayoutChangeListener(follow)
        return glass
    }
}

@Composable
private fun GlassContent(
    source: View,
    revision: MutableIntState,
    style: IosGlass.Style,
    @ColorInt base: Int,
) {
    val dark = isSystemInDarkTheme()
    val intensity = remember(source) { mutableIntStateOf(IosGlassIntensity.read(source.context)) }
    DisposableEffect(source) {
        val preferences = IosGlassIntensity.preferences(source.context)
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == IosGlassIntensity.KEY)
                    intensity.intValue = IosGlassIntensity.read(source.context)
            }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val glassPosition = remember { FloatArray(2) }
    val sourcePosition = remember { IntArray(2) }
    val backdrop = rememberCanvasBackdrop {
        revision.intValue // Redraw when the list scrolls or relayouts.
        source.getLocationInWindow(sourcePosition)
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.drawColor(base)
            native.save()
            if (style == IosGlass.Style.HEADER) {
                native.scale(1f / HEADER_SCALE, 1f / HEADER_SCALE)
            }
            // View.draw() skips the scroll offset its parent normally applies.
            native.translate(
                sourcePosition[0] - glassPosition[0],
                sourcePosition[1] - glassPosition[1] - source.scrollY,
            )
            source.draw(native)
            native.restore()
        }
    }
    val positioned =
        Modifier.fillMaxSize().onGloballyPositioned {
            val position = it.positionInWindow()
            glassPosition[0] = position.x
            glassPosition[1] = position.y
        }
    val glass =
        when (style) {
            IosGlass.Style.SEARCH,
            IosGlass.Style.FIELD -> {
                val field = style == IosGlass.Style.FIELD
                // Values of the spike the owner reviewed.
                val surface =
                    if (field)
                        colorResource(R.color.ios_card)
                            .copy(
                                alpha =
                                    IosGlassIntensity.opacity(intensity.intValue, .6f, .42f, .88f)
                            )
                    else
                        Color.White.copy(
                            alpha =
                                if (dark)
                                    IosGlassIntensity.opacity(intensity.intValue, .08f, .04f, .18f)
                                else IosGlassIntensity.opacity(intensity.intValue, .35f, .22f, .68f)
                        )
                positioned.drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur((if (field) 12 else 4).dp.toPx())
                        lens(16.dp.toPx(), 32.dp.toPx())
                    },
                    onDrawSurface = { drawRect(surface) },
                )
            }
            IosGlass.Style.HEADER -> {
                val surface =
                    colorResource(R.color.ios_bg)
                        .copy(
                            alpha = IosGlassIntensity.opacity(intensity.intValue, .7f, .46f, .94f)
                        )
                // Only the diffuse background needs filtering. Keep the title at full resolution.
                positioned
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val width = constraints.maxWidth
                        val height = constraints.maxHeight
                        val layer =
                            measurable.measure(
                                Constraints.fixed(
                                    (width + HEADER_SCALE - 1) / HEADER_SCALE,
                                    (height + HEADER_SCALE - 1) / HEADER_SCALE,
                                )
                            )
                        layout(width, height) {
                            layer.placeWithLayer(0, 0) {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = HEADER_SCALE.toFloat()
                                scaleY = HEADER_SCALE.toFloat()
                            }
                        }
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = {
                            vibrancy()
                            blur(12.dp.toPx() / HEADER_SCALE)
                        },
                        highlight = null,
                        shadow = null,
                        onDrawSurface = { drawRect(surface) },
                    )
            }
        }
    Box(glass)
}
