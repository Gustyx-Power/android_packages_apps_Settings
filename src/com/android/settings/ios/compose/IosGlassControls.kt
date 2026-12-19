/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose

import android.widget.SeekBar
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.android.settings.R
import com.android.settings.ios.IosLiquidSeekBar
import com.android.settings.ios.IosLiquidSwitch
import kotlin.math.roundToInt

/**
 * One row of a group with a name and a value, above the control that changes it.
 *
 * @param value what the control shows at its end, such as "50%"
 */
@Composable
fun GlassSliderRow(
    title: String,
    value: String,
    from: Float,
    to: Float,
    current: Float,
    onChange: (Float) -> Unit,
    steps: Int = 0,
    onChangeFinished: () -> Unit = {},
) {
    val currentOnChange by rememberUpdatedState(onChange)
    val onChangeFinishedCurrent by rememberUpdatedState(onChangeFinished)
    // A SeekBar steps in ints; use the real steps for a stepped slider and fine increments
    // otherwise so the float values keep their precision through the round trip.
    val rangeMax = if (steps > 0) steps + 1 else 10_000
    fun progressOf(value: Float): Int {
        val fraction = if (to > from) ((value - from) / (to - from)).coerceIn(0f, 1f) else 0f
        return (fraction * rangeMax).roundToInt()
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AndroidView(
            factory = { context ->
                IosLiquidSeekBar(context, null).apply {
                    max = rangeMax
                    setOnSeekBarChangeListener(
                        object : SeekBar.OnSeekBarChangeListener {
                            override fun onProgressChanged(
                                seekBar: SeekBar?,
                                progress: Int,
                                fromUser: Boolean,
                            ) {
                                if (fromUser) {
                                    currentOnChange(
                                        (from + progress.toFloat() / rangeMax * (to - from))
                                            .coerceIn(from, to)
                                    )
                                }
                            }

                            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                                onChangeFinishedCurrent()
                            }
                        }
                    )
                }
            },
            update = { seekBar -> seekBar.progress = progressOf(current) },
            modifier = Modifier.fillMaxWidth().height(48.dp),
        )
    }
}

/** A switch row of a group. The whole row toggles. */
@Composable
fun GlassSwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val currentOnChange by rememberUpdatedState(onChange)
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(role = Role.Switch) { currentOnChange(!checked) }
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        AndroidView(
            factory = { context ->
                IosLiquidSwitch(context).apply {
                    setShowText(false)
                    isClickable = true
                    setOnCheckedChangeListener { _, value -> currentOnChange(value) }
                }
            },
            update = { it.isChecked = checked },
            modifier = Modifier.width(64.dp).height(44.dp),
        )
    }
}

/** One of a few named choices, as a row of chips. */
@Composable
fun GlassChoiceRow(
    title: String,
    choices: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            choices.forEachIndexed { index, choice ->
                val isSelected = index == selected
                Box(
                    modifier =
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable(role = Role.RadioButton) { onSelect(index) }
                            .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = choice,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color =
                            if (isSelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** A row that opens a color picker. [color] null means the color of the theme. */
@Composable
fun GlassColorRow(
    title: String,
    color: Int?,
    themeColor: Color,
    onPick: () -> Unit,
    onClear: (() -> Unit)?,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button, onClick = onPick)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text =
                if (color == null) stringResource(R.string.ios_glass_color_theme)
                else "#%08X".format(color),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            Modifier.padding(start = 10.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(if (color == null) themeColor else Color(color))
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
        )
        if (onClear != null) {
            Text(
                text = stringResource(R.string.ios_glass_color_clear),
                modifier =
                    Modifier.padding(start = 10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onClear)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** The square of color and light, a band of hues and a band of opacity. */
@Composable
fun GlassColorPicker(
    initial: Int?,
    fallback: Color,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val start = initial?.let { Color(it) } ?: fallback
    var hue by remember { mutableFloatStateOf(hueOf(start)) }
    var saturation by remember { mutableFloatStateOf(saturationOf(start)) }
    var value by remember { mutableFloatStateOf(valueOf(start)) }
    var alpha by remember { mutableFloatStateOf(start.alpha) }
    fun publish() {
        onChange(
            (android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)) and 0x00FFFFFF) or
                ((alpha * 255).roundToInt() shl 24)
        )
    }
    Column(modifier.fillMaxWidth()) {
        var field by remember { mutableStateOf(IntSize.Zero) }
        val pure = Color.hsv(hue, 1f, 1f)
        Box(
            Modifier.fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.horizontalGradient(listOf(Color.White, pure)))
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                .onSizeChanged { field = it }
                .pointerInput(hue) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        saturation = (down.position.x / field.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        value = 1f - (down.position.y / field.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        publish()
                        drag(down.id) { change ->
                            change.consume()
                            saturation =
                                (change.position.x / field.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            value =
                                1f - (change.position.y / field.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            publish()
                        }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = 12.dp.toPx()
                drawCircle(
                    color = Color.White,
                    radius = r,
                    center = Offset(size.width * saturation, size.height * (1f - value)),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        GlassHueBand(
            hue,
            onChange = {
                hue = it
                publish()
            },
        )
        GlassAlphaBand(
            alpha,
            Color.hsv(hue, saturation, value),
            onChange = {
                alpha = it
                publish()
            },
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shown = Color.hsv(hue, saturation, value).copy(alpha = alpha)
            Box(
                Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(shown)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            Text(
                text = "#%08X".format(shown.toArgb()),
                modifier = Modifier.padding(start = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GlassHueBand(hue: Float, onChange: (Float) -> Unit) {
    val colors =
        remember {
            (0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) }
        }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val outline = MaterialTheme.colorScheme.outline
    Box(
        Modifier.fillMaxWidth()
            .padding(top = 12.dp)
            .height(36.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    onChange((down.position.x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f) * 360f)
                    drag(down.id) { change ->
                        change.consume()
                        onChange((change.position.x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f) * 360f)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Brush.horizontalGradient(colors)))
        Canvas(Modifier.fillMaxSize()) {
            val r = 10.dp.toPx()
            val centerX = r + (hue / 360f) * (size.width - 2 * r)
            val y = size.height / 2f
            drawCircle(color = Color.White, radius = r, center = Offset(centerX, y))
            drawCircle(
                color = outline,
                radius = r,
                center = Offset(centerX, y),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}

@Composable
private fun GlassAlphaBand(alpha: Float, color: Color, onChange: (Float) -> Unit) {
    var widthPx by remember { mutableFloatStateOf(0f) }
    val outline = MaterialTheme.colorScheme.outline
    val checker = Brush.linearGradient(listOf(Color.White, Color(0xFFB0B0B0)), end = Offset(8f, 8f))
    Box(
        Modifier.fillMaxWidth()
            .padding(top = 8.dp)
            .height(36.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    onChange((down.position.x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f))
                    drag(down.id) { change ->
                        change.consume()
                        onChange((change.position.x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f))
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(checker))
        Box(
            Modifier.fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0f), color)))
        )
        Canvas(Modifier.fillMaxSize()) {
            val r = 10.dp.toPx()
            val centerX = r + alpha * (size.width - 2 * r)
            val y = size.height / 2f
            drawCircle(color = Color.White, radius = r, center = Offset(centerX, y))
            drawCircle(
                color = outline,
                radius = r,
                center = Offset(centerX, y),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}

private fun hueOf(color: Color): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv[0]
}

private fun saturationOf(color: Color): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv[1]
}

private fun valueOf(color: Color): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv[2]
}

private fun Color.toArgb(): Int =
    ((alpha * 255).roundToInt() shl 24) or
        ((red * 255).roundToInt() shl 16) or
        ((green * 255).roundToInt() shl 8) or
        (blue * 255).roundToInt()
