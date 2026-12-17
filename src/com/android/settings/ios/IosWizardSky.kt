/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.graphics.PathParser
import kotlin.math.min

/** The colors of the setup, the same as in HenshinPalette of the setup wizard. */
internal class IosWizardColors(context: Context) {
    val isNight =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
    val ground = pick(0xFF06070A, 0xFFF4F7FC)
    val card = pick(0xFF11141B, 0xFFFFFFFF)
    val ink = pick(0xFFF2F4F8, 0xFF0B1220)
    val soft = pick(0xFF9AA3B5, 0xFF566076)
    val line = pick(0x24FFFFFF, 0x1A0B1220)
    val accent = pick(0xFF5AA5FF, 0xFF1763CF)

    private fun pick(night: Long, day: Long) = (if (isNight) night else day).toInt()
}

/**
 * The sky over a planet, on which the pages of the setup lie. It is HenshinSkyView of the setup
 * wizard without the moments between night and day, so that the ground stays the same when a page
 * of Settings comes next.
 */
internal class IosWizardSky(context: Context, colors: IosWizardColors) : View(context) {
    private val shader =
        RuntimeShader(SKY).apply {
            setFloatUniform("dp", resources.displayMetrics.density)
            setFloatUniform("day", if (colors.isNight) 0f else 1f)
            setFloatUniform(
                "ground",
                Color.red(colors.ground) / 255f,
                Color.green(colors.ground) / 255f,
                Color.blue(colors.ground) / 255f,
            )
        }
    private val paint = Paint()

    /** The top of the planet in pixels. */
    var horizon = 0f
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    init {
        // What lies on it changes far more often.
        setLayerType(LAYER_TYPE_HARDWARE, null)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        shader.setFloatUniform("size", width.toFloat(), height.toFloat())
        shader.setFloatUniform("horizon", horizon)
        paint.shader = shader
        canvas.drawPaint(paint)
    }

    private companion object {
        const val SKY =
            """
uniform float2 size;
uniform float dp;
uniform float day;
uniform float3 ground;
uniform float horizon;

float hash(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 p) {
    // Distance from the rim in dp, positive in the sky.
    float radius = size.x * 1.5;
    float d = (length(p - float2(size.x * 0.5, horizon + radius)) - radius) / dp;
    float side = (p.x / size.x - 0.5) / 0.58;
    float lit = exp(-side * side);
    float3 blue = mix(float3(0.23, 0.55, 1.0), float3(0.42, 0.68, 1.0), day);
    float3 color;

    if (d > 0.0) {
        float h = clamp(p.y / max(horizon, 1.0), 0.0, 1.0);
        float3 night = mix(float3(0.016, 0.020, 0.031), float3(0.026, 0.040, 0.072), h * h);
        float3 noon = mix(float3(0.70, 0.83, 0.995), float3(0.93, 0.965, 1.0), h);
        color = mix(night, noon, day);
        float wide = exp(-d / 78.0);
        float2 grid = p / (44.0 * dp);
        float2 cell = floor(grid);
        float seed = hash(cell);
        if (seed > 0.35) {
            float2 at = (float2(hash(cell + 7.0), hash(cell + 13.0)) - 0.5) * 0.8;
            float r = length(fract(grid) - 0.5 - at);
            float star = smoothstep(0.012 + 0.016 * seed, 0.004, r);
            color += star * (0.25 + 0.6 * seed) * (1.0 - wide) * (1.0 - day);
        }
        float halo = exp(-d / 13.0) * 0.50 + wide * 0.30;
        color += blue * halo * lit * (1.0 - day);
        color = mix(color, float3(1.0), halo * lit * day * 0.75);
    } else {
        float inner = exp(d / 20.0) * 0.40 + exp(d / 95.0) * 0.17;
        color = ground + blue * inner * lit * (1.0 - day);
        color = mix(color, blue, inner * lit * day * 0.42);
    }
    if (abs(d) < 18.0) {
        float rim = exp(-d * d / 1.3) * 0.95 + exp(-abs(d) / 3.5) * 0.30;
        float3 edge = mix(float3(0.80, 0.91, 1.0), float3(1.0), day);
        color = mix(color, edge, clamp(rim * lit, 0.0, 1.0));
    }
    // Interleaved gradient noise, against bands in the dark parts.
    color += (fract(52.9829 * fract(dot(p, float2(0.06711, 0.00584)))) - 0.5) / 255.0;
    return half4(half3(clamp(color, 0.0, 1.0)), 1.0);
}
"""
    }
}

/** The H, whose ring fills up while the setup goes on. The geometry is that of [IosHenshinMark]. */
internal class IosWizardMark(context: Context, colors: IosWizardColors) : View(context) {
    private val letter = PathParser.createPathFromPathData(IosHenshinMark.LETTER)
    private val ring =
        RectF(
            IosHenshinMark.RING_X - IosHenshinMark.RING_WIDTH / 2,
            IosHenshinMark.RING_Y - IosHenshinMark.RING_HEIGHT / 2,
            IosHenshinMark.RING_X + IosHenshinMark.RING_WIDTH / 2,
            IosHenshinMark.RING_Y + IosHenshinMark.RING_HEIGHT / 2,
        )
    private val metal =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader =
                LinearGradient(
                    IosHenshinMark.LETTER_LEFT,
                    0f,
                    IosHenshinMark.LETTER_LEFT + 62f,
                    IosHenshinMark.LETTER_BOTTOM,
                    if (colors.isNight) SILVER else STEEL,
                    floatArrayOf(0f, .34f, .58f, 1f),
                    Shader.TileMode.CLAMP,
                )
        }
    private val orbit =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    private val glow = if (colors.isNight) 0xFF4C9BFF.toInt() else 0xFF1E6FE0.toInt()
    private var part = 0f
    private var filling: ValueAnimator? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun fill(from: Float, to: Float) {
        filling?.cancel()
        part = to
        invalidate()
        if (from == to || !ValueAnimator.areAnimatorsEnabled()) return
        part = from
        filling =
            ValueAnimator.ofFloat(from, to).apply {
                duration = FILL_MS
                startDelay = FILL_DELAY_MS
                interpolator = DecelerateInterpolator(1.8f)
                addUpdateListener {
                    part = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
    }

    override fun onDetachedFromWindow() {
        filling?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val scale = min(width / IosHenshinMark.WIDTH, height / IosHenshinMark.HEIGHT)
        canvas.scale(scale, scale)
        drawRing(canvas, front = false)
        canvas.drawPath(letter, metal)
        drawRing(canvas, front = true)
    }

    private fun drawRing(canvas: Canvas, front: Boolean) {
        val saved = canvas.save()
        canvas.rotate(IosHenshinMark.TILT, IosHenshinMark.RING_X, IosHenshinMark.RING_Y)
        // The upper half passes in front of the letter. The ring fills from its left end.
        val start = if (front) 180f else 0f
        orbit.color = ORBIT
        orbit.alpha = if (front) 87 else 44
        orbit.strokeWidth = if (front) 4.2f else 3.3f
        canvas.drawArc(ring, start, 180f, false, orbit)
        val sweep = if (front) min(part * 360f, 180f) else part * 360f - 180f
        if (sweep > 0f) {
            orbit.color = glow
            orbit.strokeWidth = 8.1f
            canvas.drawArc(ring, start, sweep, false, orbit)
        }
        canvas.restoreToCount(saved)
    }

    private companion object {
        const val FILL_MS = 1100L
        const val FILL_DELAY_MS = 260L
        const val ORBIT = 0xFF5AA5FF.toInt()
        val SILVER =
            intArrayOf(
                0xFFF7F9FC.toInt(),
                0xFFA3ACBD.toInt(),
                0xFFEEF1F6.toInt(),
                0xFF7F899C.toInt(),
            )
        val STEEL =
            intArrayOf(
                0xFF56627C.toInt(),
                0xFF222B3D.toInt(),
                0xFF66748F.toInt(),
                0xFF161C2A.toInt(),
            )
    }
}
