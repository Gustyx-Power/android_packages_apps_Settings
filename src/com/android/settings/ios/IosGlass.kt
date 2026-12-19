/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.SharedPreferences
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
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
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.RoundedRectangle
import androidx.compose.ui.unit.DpOffset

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
        val revision = mutableStateOf(0)
        source.viewTreeObserver.addOnScrollChangedListener { revision.value++ }
        source.viewTreeObserver.addOnGlobalLayoutListener { revision.value++ }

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
                revision.value++
            }
        target.addOnLayoutChangeListener(follow)
        container.addOnLayoutChangeListener(follow)
        return glass
    }
}

@Composable
private fun GlassContent(
    source: View,
    revision: MutableState<Int>,
    style: IosGlass.Style,
    @ColorInt base: Int,
) {
    val dark = isSystemInDarkTheme()
    val glassStyle = remember(source) { mutableStateOf(IosGlassFragment.readStyle(source.context)) }
    DisposableEffect(source) {
        val resolver = source.context.contentResolver
        val preferences = IosGlassIntensity.preferences(source.context)
        val listener: (() -> Unit) = { glassStyle.value = IosGlassFragment.readStyle(source.context) }
        val preferenceListener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == IosGlassIntensity.KEY) listener()
            }
        val settingListener =
            object :
                android.database.ContentObserver(
                    android.os.Handler(android.os.Looper.getMainLooper())
                ) {
                override fun onChange(selfChange: Boolean, uri: android.net.Uri?) {
                    listener()
                }
            }
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        resolver.registerContentObserver(Settings.Secure.getUriFor(GlassStyle.KEY), false, settingListener)
        onDispose {
            preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
            resolver.unregisterContentObserver(settingListener)
        }
    }
    val styleNow = glassStyle.value
    val intensity = remember(styleNow) { IosGlassIntensity.intensity(styleNow.blur) }
    val glassPosition = remember { FloatArray(2) }
    val sourcePosition = remember { IntArray(2) }
    val backdrop = rememberCanvasBackdrop {
        revision.value // Redraw when the list scrolls or relayouts.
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
                val shape = RoundedRectangle(IosGlassIntensity.corner(styleNow.corner))
                val surface =
                    styleNow.surfaceColor?.let { Color(it) }
                        ?: if (field)
                            colorResource(R.color.ios_card)
                                .copy(
                                    alpha =
                                        IosGlassIntensity.opacity(
                                            intensity,
                                            .6f,
                                            .42f,
                                            .88f,
                                        )
                                )
                        else
                            Color.White.copy(
                                alpha =
                                    if (dark)
                                        IosGlassIntensity.opacity(intensity, .08f, .04f, .18f)
                                    else
                                        IosGlassIntensity.opacity(intensity, .35f, .22f, .68f)
                            )
                positioned.drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        blur(styleNow.blur.dp.toPx())
                        lens(
                            styleNow.refractionHeight.dp.toPx(),
                            styleNow.refractionAmount.dp.toPx(),
                            depthEffect = styleNow.depth,
                            chromaticAberration = styleNow.chromaticAberration,
                        )
                        colorControls(
                            brightness = styleNow.brightness,
                            contrast = styleNow.contrast,
                            saturation = styleNow.saturation,
                        )
                    },
                    highlight = {
                        if (!styleNow.highlight) null
                        else
                            Highlight(
                                width = styleNow.highlightWidth.dp,
                                blurRadius = styleNow.highlightBlur.dp,
                                alpha =
                                    if (dark) styleNow.highlightAlpha * .8f
                                    else styleNow.highlightAlpha,
                                style =
                                    styleNow.highlightColor?.let {
                                        HighlightStyle.Default(color = Color(it))
                                    } ?: HighlightStyle.Default,
                            )
                    },
                    shadow = {
                        if (!styleNow.shadow) null
                        else
                            Shadow(
                                radius = styleNow.shadowRadius.dp,
                                offset = DpOffset(0.dp, styleNow.shadowOffset.dp),
                                color =
                                    (styleNow.shadowColor?.let { Color(it) }
                                            ?: Color(0xFF0B1220))
                                        .copy(
                                            alpha =
                                                if (dark) styleNow.shadowAlpha * .6f
                                                else styleNow.shadowAlpha
                                        ),
                            )
                    },
                    onDrawSurface = { drawRect(surface) },
                    onDrawFront = {
                        if (styleNow.border) {
                            val edge =
                                styleNow.borderColor?.let { Color(it) }
                                    ?: Color.White.copy(alpha = .35f)
                            val line = 1.dp.toPx()
                            drawRoundRect(
                                color = edge.copy(alpha = edge.alpha * styleNow.borderAlpha),
                                topLeft = androidx.compose.ui.geometry.Offset(line / 2, line / 2),
                                size =
                                    androidx.compose.ui.geometry.Size(
                                        size.width - line,
                                        size.height - line,
                                    ),
                                cornerRadius =
                                    androidx.compose.ui.geometry.CornerRadius(
                                        IosGlassIntensity.corner(styleNow.corner).toPx()
                                    ),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(line),
                            )
                        }
                    },
                )
            }
            IosGlass.Style.HEADER -> {
                val surface =
                    styleNow.surfaceColor?.let { Color(it) }
                        ?: colorResource(R.color.ios_bg)
                            .copy(alpha = IosGlassIntensity.opacity(intensity, .7f, .46f, .94f))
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
                            blur(styleNow.blur.dp.toPx() / HEADER_SCALE)
                            colorControls(
                                brightness = styleNow.brightness,
                                contrast = styleNow.contrast,
                                saturation = styleNow.saturation,
                            )
                        },
                        highlight = null,
                        shadow = null,
                        onDrawSurface = { drawRect(surface) },
                    )
            }
        }
    Box(glass)
}

