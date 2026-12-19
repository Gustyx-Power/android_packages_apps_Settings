/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.android.settings.R
import com.android.settings.ios.GlassColorField
import com.android.settings.ios.GlassPreset
import com.android.settings.ios.GlassStyle
import com.android.settings.ios.IosGlassEditor
import com.android.settings.ios.IosGlassIntensity
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.RoundedRectangle
import kotlin.math.roundToInt

private fun Float.dpText() = "${roundToInt()} dp"

private fun Float.percentText() = "${(this * 100).roundToInt()}%"

private fun Float.timesText() = "%.2f".format(this)

/** The style with one color changed, or with the color of the theme back. */
private fun GlassStyle.withColor(field: GlassColorField, color: Int?): GlassStyle =
    when (field) {
        GlassColorField.TINT -> copy(tint = color)
        GlassColorField.SURFACE -> copy(surfaceColor = color)
        GlassColorField.HIGHLIGHT -> copy(highlightColor = color)
        GlassColorField.BORDER -> copy(borderColor = color)
        GlassColorField.SHADOW -> copy(shadowColor = color)
    }

private fun GlassStyle.colorOf(field: GlassColorField): Int? =
    when (field) {
        GlassColorField.TINT -> tint
        GlassColorField.SURFACE -> surfaceColor
        GlassColorField.HIGHLIGHT -> highlightColor
        GlassColorField.BORDER -> borderColor
        GlassColorField.SHADOW -> shadowColor
    }

@Composable
private fun glassTitle(field: GlassColorField): String =
    stringResource(
        when (field) {
            GlassColorField.TINT -> R.string.ios_glass_tint_color
            GlassColorField.SURFACE -> R.string.ios_glass_surface_color
            GlassColorField.HIGHLIGHT -> R.string.ios_glass_highlight_color
            GlassColorField.BORDER -> R.string.ios_glass_border_color
            GlassColorField.SHADOW -> R.string.ios_glass_shadow_color
        }
    )

/** The preview of the glass as it is now, and the presets that fill the page. */
@Composable
fun GlassPreviewCard(editor: IosGlassEditor) {
    val style = editor.style
    IosCategory {
        GlassChoiceRow(
            title = stringResource(R.string.ios_glass_preset),
            choices =
                listOf(
                    stringResource(R.string.ios_glass_preset_liquid),
                    stringResource(R.string.ios_glass_preset_vibrant),
                    stringResource(R.string.ios_glass_preset_gaussian),
                    stringResource(R.string.ios_glass_preset_custom),
                ),
            selected = style.preset.ordinal,
            onSelect = { index ->
                editor.style =
                    when (GlassPreset.entries[index]) {
                        GlassPreset.Liquid -> GlassStyle.Liquid
                        GlassPreset.Vibrant -> GlassStyle.Vibrant
                        GlassPreset.Gaussian -> GlassStyle.Gaussian
                        GlassPreset.Custom -> style
                    }
            },
        )
        GlassSample(style, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp))
    }
}

/** One block of glass over a picture, which answers a press as the style asks. */
@Composable
private fun GlassSample(style: GlassStyle, modifier: Modifier = Modifier) {
    val night = isSystemInDarkTheme()
    val scene: DrawScope.() -> Unit = remember(night) { { drawScene(night) } }
    val backdrop = rememberCanvasBackdrop(scene)
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val damping = if (style.elastic) style.damping * .55f else style.damping
    val scale by
        animateFloatAsState(
            targetValue = if (isPressed) style.pressScale else 1f,
            animationSpec = spring(stiffness = style.stiffness, dampingRatio = damping),
            label = "glassScale",
        )
    val sink by
        animateFloatAsState(
            targetValue = if (isPressed) style.pressDepth else 0f,
            animationSpec = spring(stiffness = style.stiffness, dampingRatio = style.damping),
            label = "glassSink",
        )
    val corner = IosGlassIntensity.corner(style.corner)
    val shape = RoundedRectangle(corner)
    val surface = MaterialTheme.colorScheme.surface
    val ground =
        style.surfaceColor?.let(::Color)
            ?: (style.tint?.let(::Color) ?: surface).let {
                it.copy(alpha = (it.alpha * style.tintAlpha).coerceIn(0f, 1f))
            }
    Box(
        modifier
            .fillMaxWidth()
            .height(190.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = sink.dp.toPx()
            }
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    blur(style.blur.dp.toPx())
                    lens(
                        style.refractionHeight.dp.toPx(),
                        style.refractionAmount.dp.toPx(),
                        depthEffect = style.depth,
                        chromaticAberration = style.chromaticAberration,
                    )
                    colorControls(
                        brightness = style.brightness,
                        contrast = style.contrast,
                        saturation = style.saturation,
                    )
                },
                highlight = {
                    if (!style.highlight) null
                    else
                        Highlight(
                            width = style.highlightWidth.dp,
                            blurRadius = style.highlightBlur.dp,
                            alpha =
                                if (night) style.highlightAlpha * .8f else style.highlightAlpha,
                            style =
                                style.highlightColor?.let { HighlightStyle.Default(color = Color(it)) }
                                    ?: HighlightStyle.Default,
                        )
                },
                shadow = {
                    if (!style.shadow) null
                    else
                        Shadow(
                            radius = style.shadowRadius.dp,
                            offset = DpOffset(0.dp, style.shadowOffset.dp),
                            color =
                                (style.shadowColor?.let(::Color) ?: Color(0xFF0B1220)).copy(
                                    alpha =
                                        if (night) style.shadowAlpha * .6f else style.shadowAlpha
                                ),
                        )
                },
                onDrawSurface = { drawRect(ground) },
                onDrawFront = {
                    if (style.border) {
                        val edge = style.borderColor?.let(::Color) ?: Color.White.copy(alpha = .35f)
                        val line = 1.dp.toPx()
                        drawRoundRect(
                            color = edge.copy(alpha = edge.alpha * style.borderAlpha),
                            topLeft = Offset(line / 2, line / 2),
                            size = Size(size.width - line, size.height - line),
                            cornerRadius = CornerRadius(corner.toPx()),
                            style = Stroke(line),
                        )
                    }
                    if (isPressed && style.touchHighlight) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = .1f),
                            cornerRadius = CornerRadius(corner.toPx()),
                        )
                    }
                },
            )
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null) {}
    ) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 24.dp)) {
            Text(
                text = stringResource(R.string.ios_glass_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.ios_glass_hint),
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A lively picture behind the glass: color, light and lines to bend. */
private fun DrawScope.drawScene(night: Boolean) {
    drawRect(if (night) Color(0xFF161D2B) else Color(0xFFE9F0FA))
    drawCircle(
        color = Color(0xFF4C98F7).copy(alpha = .85f),
        radius = size.minDimension * .62f,
        center = Offset(size.width * .16f, size.height * .2f),
    )
    drawCircle(
        color = Color(0xFFFFB86B).copy(alpha = .85f),
        radius = size.minDimension * .58f,
        center = Offset(size.width * .92f, size.height * .88f),
    )
    drawCircle(
        color = Color(0xFFB388FF).copy(alpha = .7f),
        radius = size.minDimension * .4f,
        center = Offset(size.width * .74f, size.height * .08f),
    )
    val bar = Color.White.copy(alpha = if (night) .26f else .72f)
    for (i in 0..3) {
        drawRoundRect(
            color = bar,
            topLeft = Offset(size.width * .1f, size.height * (.2f + i * .2f)),
            size = Size(size.width * (.52f - i * .06f), size.height * .06f),
            cornerRadius = CornerRadius(size.height * .03f),
        )
    }
    drawCircle(
        color = Color.White.copy(alpha = if (night) .5f else .9f),
        radius = size.minDimension * .07f,
        center = Offset(size.width * .82f, size.height * .55f),
    )
}

@Composable
fun GlassShapeCard(editor: IosGlassEditor) {
    val style = editor.style
    IosCategory {
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_corner),
            value = style.corner.toString(),
            from = 0f,
            to = 100f,
            current = style.corner.toFloat(),
            steps = 99,
            onChange = { editor.style = style.copy(corner = it.roundToInt()) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_blur),
            value = style.blur.dpText(),
            from = 0f,
            to = GlassStyle.MAX_BLUR,
            current = style.blur,
            onChange = { editor.style = style.copy(blur = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_saturation),
            value = style.saturation.timesText(),
            from = GlassStyle.MIN_SATURATION,
            to = 3f,
            current = style.saturation,
            onChange = { editor.style = style.copy(saturation = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_brightness),
            value = style.brightness.timesText(),
            from = -1f,
            to = 1f,
            current = style.brightness,
            onChange = { editor.style = style.copy(brightness = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_contrast),
            value = style.contrast.timesText(),
            from = .5f,
            to = 1.5f,
            current = style.contrast,
            onChange = { editor.style = style.copy(contrast = it) },
        )
    }
}

@Composable
fun GlassRefractionCard(editor: IosGlassEditor) {
    val style = editor.style
    IosCategory {
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_refraction_height),
            value = style.refractionHeight.dpText(),
            from = 0f,
            to = 60f,
            current = style.refractionHeight,
            onChange = { editor.style = style.copy(refractionHeight = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_refraction_amount),
            value = style.refractionAmount.dpText(),
            from = 0f,
            to = 80f,
            current = style.refractionAmount,
            onChange = { editor.style = style.copy(refractionAmount = it) },
        )
        GlassSwitchRow(
            title = stringResource(R.string.ios_glass_depth),
            checked = style.depth,
            onChange = { editor.style = style.copy(depth = it) },
        )
        GlassSwitchRow(
            title = stringResource(R.string.ios_glass_chromatic),
            checked = style.chromaticAberration,
            onChange = { editor.style = style.copy(chromaticAberration = it) },
        )
    }
}

@Composable
fun GlassColorsCard(editor: IosGlassEditor) {
    val style = editor.style
    val theme = MaterialTheme.colorScheme
    IosCategory {
        GlassColorRow(
            title = glassTitle(GlassColorField.TINT),
            color = style.tint,
            themeColor = theme.surface,
            onPick = { editor.picking = GlassColorField.TINT },
            onClear = { editor.style = style.withColor(GlassColorField.TINT, null) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_tint_opacity),
            value = style.tintAlpha.percentText(),
            from = 0f,
            to = 1f,
            current = style.tintAlpha,
            onChange = { editor.style = style.copy(tintAlpha = it) },
        )
        GlassColorRow(
            title = glassTitle(GlassColorField.SURFACE),
            color = style.surfaceColor,
            themeColor = theme.surface,
            onPick = { editor.picking = GlassColorField.SURFACE },
            onClear = { editor.style = style.withColor(GlassColorField.SURFACE, null) },
        )
        GlassColorRow(
            title = glassTitle(GlassColorField.HIGHLIGHT),
            color = style.highlightColor,
            themeColor = Color.White,
            onPick = { editor.picking = GlassColorField.HIGHLIGHT },
            onClear = { editor.style = style.withColor(GlassColorField.HIGHLIGHT, null) },
        )
        GlassColorRow(
            title = glassTitle(GlassColorField.BORDER),
            color = style.borderColor,
            themeColor = theme.outline,
            onPick = { editor.picking = GlassColorField.BORDER },
            onClear = { editor.style = style.withColor(GlassColorField.BORDER, null) },
        )
        GlassColorRow(
            title = glassTitle(GlassColorField.SHADOW),
            color = style.shadowColor,
            themeColor = Color(0xFF0B1220),
            onPick = { editor.picking = GlassColorField.SHADOW },
            onClear = { editor.style = style.withColor(GlassColorField.SHADOW, null) },
        )
    }
    GlassColorDialog(editor)
}

@Composable
private fun GlassColorDialog(editor: IosGlassEditor) {
    val field = editor.picking ?: return
    val current = editor.style.colorOf(field)
    var color by remember(field) { mutableStateOf(current) }
    val fallback =
        when (field) {
            GlassColorField.HIGHLIGHT -> Color.White
            GlassColorField.SHADOW -> Color(0xFF0B1220)
            else -> MaterialTheme.colorScheme.primary
        }
    Dialog(onDismissRequest = { editor.picking = null }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colorResource(R.color.ios_alert_bg),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = glassTitle(field),
                    style = MaterialTheme.typography.titleMedium,
                )
                GlassColorPicker(
                    initial = color,
                    fallback = fallback,
                    onChange = { color = it },
                    modifier = Modifier.padding(top = 12.dp),
                )
                Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    GlassDialogButton(
                        text = stringResource(R.string.ios_glass_color_clear),
                        modifier = Modifier.weight(1f),
                    ) {
                        editor.style = editor.style.withColor(field, null)
                        editor.picking = null
                    }
                    GlassDialogButton(
                        text = stringResource(R.string.cancel),
                        modifier = Modifier.weight(1f),
                    ) {
                        editor.picking = null
                    }
                    GlassDialogButton(
                        text = stringResource(android.R.string.ok),
                        isPrimary = true,
                        modifier = Modifier.weight(1f),
                    ) {
                        editor.style = editor.style.withColor(field, color)
                        editor.picking = null
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassDialogButton(
    text: String,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            modifier.padding(horizontal = 3.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color =
                if (isPrimary) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun GlassLightCard(editor: IosGlassEditor) {
    val style = editor.style
    IosCategory {
        GlassSwitchRow(
            title = stringResource(R.string.ios_glass_highlight),
            checked = style.highlight,
            onChange = { editor.style = style.copy(highlight = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_highlight_width),
            value = style.highlightWidth.dpText(),
            from = 0f,
            to = 4f,
            current = style.highlightWidth,
            onChange = { editor.style = style.copy(highlightWidth = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_highlight_blur),
            value = style.highlightBlur.dpText(),
            from = 0f,
            to = 8f,
            current = style.highlightBlur,
            onChange = { editor.style = style.copy(highlightBlur = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_highlight_opacity),
            value = style.highlightAlpha.percentText(),
            from = 0f,
            to = 1f,
            current = style.highlightAlpha,
            onChange = { editor.style = style.copy(highlightAlpha = it) },
        )
        GlassSwitchRow(
            title = stringResource(R.string.ios_glass_border),
            checked = style.border,
            onChange = { editor.style = style.copy(border = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_border_opacity),
            value = style.borderAlpha.percentText(),
            from = 0f,
            to = 1f,
            current = style.borderAlpha,
            onChange = { editor.style = style.copy(borderAlpha = it) },
        )
    }
}

@Composable
fun GlassShadowCard(editor: IosGlassEditor) {
    val style = editor.style
    IosCategory {
        GlassSwitchRow(
            title = stringResource(R.string.ios_glass_shadow_enabled),
            checked = style.shadow,
            onChange = { editor.style = style.copy(shadow = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_shadow_radius),
            value = style.shadowRadius.dpText(),
            from = 0f,
            to = 40f,
            current = style.shadowRadius,
            onChange = { editor.style = style.copy(shadowRadius = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_shadow_offset),
            value = style.shadowOffset.dpText(),
            from = -20f,
            to = 20f,
            current = style.shadowOffset,
            onChange = { editor.style = style.copy(shadowOffset = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_shadow_opacity),
            value = style.shadowAlpha.percentText(),
            from = 0f,
            to = .6f,
            current = style.shadowAlpha,
            onChange = { editor.style = style.copy(shadowAlpha = it) },
        )
    }
}

@Composable
fun GlassInteractionCard(editor: IosGlassEditor) {
    val style = editor.style
    IosCategory {
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_press_scale),
            value = style.pressScale.timesText(),
            from = GlassStyle.MIN_PRESS_SCALE,
            to = GlassStyle.MAX_PRESS_SCALE,
            current = style.pressScale,
            onChange = { editor.style = style.copy(pressScale = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_press_depth),
            value = style.pressDepth.dpText(),
            from = 0f,
            to = 8f,
            current = style.pressDepth,
            onChange = { editor.style = style.copy(pressDepth = it) },
        )
        GlassSwitchRow(
            title = stringResource(R.string.ios_glass_elastic),
            checked = style.elastic,
            onChange = { editor.style = style.copy(elastic = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_drag),
            value = style.dragResponsiveness.timesText(),
            from = .2f,
            to = 2f,
            current = style.dragResponsiveness,
            onChange = { editor.style = style.copy(dragResponsiveness = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_stiffness),
            value = style.stiffness.roundToInt().toString(),
            from = GlassStyle.MIN_STIFFNESS,
            to = 2000f,
            current = style.stiffness,
            onChange = { editor.style = style.copy(stiffness = it) },
        )
        GlassSliderRow(
            title = stringResource(R.string.ios_glass_damping),
            value = style.damping.timesText(),
            from = .1f,
            to = 2f,
            current = style.damping,
            onChange = { editor.style = style.copy(damping = it) },
        )
        GlassSwitchRow(
            title = stringResource(R.string.ios_glass_touch_highlight),
            checked = style.touchHighlight,
            onChange = { editor.style = style.copy(touchHighlight = it) },
        )
    }
}
