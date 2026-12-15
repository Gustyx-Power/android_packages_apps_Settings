/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.SeekBar
import com.android.settings.R
import com.google.android.material.slider.Slider
import com.google.android.material.slider.TickVisibilityMode
import kotlin.math.roundToInt

/** Keep Android's touch, key, accessibility and volume listeners in control of the value. */
class IosLiquidSeekBar(context: Context, attrs: AttributeSet?) : SeekBar(context, attrs) {
    private val painter = if (IosPages.isEnabled(context)) LiquidSliderPainter(this) else null

    init {
        if (painter != null) {
            val inset = (20 * resources.displayMetrics.density).roundToInt()
            setPadding(
                maxOf(inset, paddingLeft),
                paddingTop,
                maxOf(inset, paddingRight),
                paddingBottom,
            )
            background = null
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (painter != null) {
            val target = (48 * resources.displayMetrics.density).roundToInt()
            setMeasuredDimension(
                measuredWidth,
                resolveSize(maxOf(measuredHeight, target), heightMeasureSpec),
            )
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val handled = super.onTouchEvent(event)
        painter?.touch(event, handled)
        return handled
    }

    override fun onDraw(canvas: Canvas) {
        val renderer = painter ?: return super.onDraw(canvas)
        renderer.draw(
            canvas,
            paddingLeft,
            width - paddingRight,
            (progress - min).toFloat(),
            (max - min).toFloat(),
            if (tickMark != null) max - min else 0,
        )
    }

    override fun onDetachedFromWindow() {
        painter?.reset()
        super.onDetachedFromWindow()
    }
}

/** Material retains its value range, step alignment, accessibility nodes and floating labels. */
class IosLiquidSlider(context: Context, attrs: AttributeSet?) : Slider(context, attrs) {
    private val painter = if (IosPages.isEnabled(context)) LiquidSliderPainter(this) else null

    init {
        if (painter != null) haloRadius = 0
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val handled = super.onTouchEvent(event)
        painter?.touch(event, handled)
        return handled
    }

    override fun onDraw(canvas: Canvas) {
        val renderer = painter ?: return super.onDraw(canvas)
        // BaseSlider validates discrete values and positions overlay labels during onDraw.
        val save = canvas.save()
        canvas.clipRect(0, 0, 0, 0)
        super.onDraw(canvas)
        canvas.restoreToCount(save)
        val range = valueTo - valueFrom
        val steps =
            if (stepSize > 0 && tickVisibilityMode != TickVisibilityMode.TICK_VISIBILITY_HIDDEN) {
                (range / stepSize).roundToInt()
            } else 0
        renderer.draw(
            canvas,
            trackSidePadding,
            trackSidePadding + trackWidth,
            value - valueFrom,
            range,
            steps,
        )
    }

    override fun onDetachedFromWindow() {
        painter?.reset()
        super.onDetachedFromWindow()
    }
}

/** View rendering of the Backdrop catalog's LiquidSlider (1.0.6), sharing the toggle's lens. */
private class LiquidSliderPainter(private val view: View) {
    private val dp = view.resources.displayMetrics.density
    private val tint = view.context.getColor(R.color.ios_accent)
    private val neutral = view.context.getColor(R.color.ios_slider_track)
    private val tickColor = view.context.getColor(R.color.ios_slider_tick)
    private val glass = IosGlassThumb(view.context, trackScale = 1f, heightDp = 10f, amountDp = 14f)
    private val track = RectF()
    private val fill = RectF()
    private val knob = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val white =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(4 * dp, 0f, dp, 0x33000000)
        }
    private val edge =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp
        }
    private val press = IosSpring(1f, 1000f, .001f)
    private val scaleX = IosSpring(.6f, 250f, .001f)
    private val scaleY = IosSpring(.7f, 250f, .001f)
    private val position = IosSpring(1f, 1000f, .001f)
    private var lastFrame = 0L
    private var tracking = false
    private var tickSteps = 0

    fun reset() {
        tracking = false
        lastFrame = 0L
        press.snap(0f)
        scaleX.snap(0f)
        scaleY.snap(0f)
        glass.release()
    }

    fun touch(event: MotionEvent, handled: Boolean) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> tracking = handled && view.isEnabled
            MotionEvent.ACTION_CANCEL,
            MotionEvent.ACTION_UP -> tracking = false
            else -> return
        }
        view.invalidate()
    }

    fun draw(canvas: Canvas, left: Int, right: Int, value: Float, range: Float, steps: Int) {
        if (left >= right) return
        val fraction = if (range > 0) (value / range).coerceIn(0f, 1f) else 0f
        val rtl = view.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val now = SystemClock.uptimeMillis()
        val elapsed = if (lastFrame == 0L) 0f else (now - lastFrame) * .001f
        val target = if (tracking && view.isEnabled) 1f else 0f
        press.target = target
        scaleX.target = target
        scaleY.target = target
        // Do not animate a recycled slider from the value of the previous row.
        if (press.value == 0f) position.snap(fraction) else position.target = fraction
        val moving =
            press.step(elapsed) or
                scaleX.step(elapsed) or
                scaleY.step(elapsed) or
                position.step(elapsed)
        // After a long hold, start the release spring on a fresh frame.
        lastFrame = if (moving) now else 0L
        if (moving) view.postInvalidateOnAnimation()

        val y = (view.height + view.paddingTop - view.paddingBottom) * .5f
        val progress = position.value.coerceIn(0f, 1f)
        val x = left + (right - left) * if (rtl) 1 - progress else progress
        track.set(left.toFloat(), y - 3 * dp, right.toFloat(), y + 3 * dp)
        tickSteps = if (steps > 1 && track.width() / steps >= 8 * dp) steps else 0
        fill.set(track)
        if (rtl) fill.left = x else fill.right = x
        drawTrack(canvas)

        val velocity = position.velocity / 10f
        val halfWidth =
            20 * dp * (1f + scaleX.value * .5f) / (1f - (.75f * velocity).coerceIn(-.2f, .2f))
        val halfHeight =
            12 * dp * (1f + scaleY.value * .5f) * (1f - (.25f * velocity).coerceIn(-.2f, .2f))
        val inset = minOf(halfWidth + dp, view.width / 2f)
        val center = x.coerceIn(inset, view.width - inset)
        knob.set(center - halfWidth, y - halfHeight, center + halfWidth, y + halfHeight)
        val amount = press.value.coerceIn(0f, 1f)
        val refracted = amount > .001f && glass.draw(canvas, knob, amount) { drawTrack(it) }
        white.alpha =
            when {
                !view.isEnabled -> 124
                refracted -> (255 * (1 - amount)).roundToInt()
                else -> 255
            }
        canvas.drawRoundRect(knob, halfHeight, halfHeight, white)
        if (refracted || view.isFocused) {
            edge.color =
                if (refracted) Color.argb((165 * amount).roundToInt(), 255, 255, 255) else tint
            canvas.drawRoundRect(knob, halfHeight, halfHeight, edge)
        }
    }

    private fun drawTrack(canvas: Canvas) {
        paint.color = neutral
        canvas.drawRoundRect(track, 3 * dp, 3 * dp, paint)
        paint.color = tint
        if (!view.isEnabled) paint.alpha = 96
        canvas.drawRoundRect(fill, 3 * dp, 3 * dp, paint)
        if (tickSteps == 0) return
        for (i in 0..tickSteps) {
            val x = track.left + track.width() * i / tickSteps
            paint.color = if (x >= fill.left && x <= fill.right) Color.WHITE else tickColor
            if (!view.isEnabled) paint.alpha = 96
            canvas.drawCircle(x, track.centerY(), 2 * dp, paint)
        }
    }
}
