/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.core.graphics.ColorUtils
import com.android.settings.R
import com.android.settings.biometrics.face.FaceEnrollProgressView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The lines around a face, which grow and turn green one after the other from the top. */
private class IosFaceRing(context: Context) {
    private val density = context.resources.displayMetrics.density
    private val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 3 * density
        }
    private val points = FloatArray(4)

    /** Room that the lines take between [draw]'s radius and what is inside. */
    val thickness = LENGTH_DP * density + 8 * density

    fun draw(canvas: Canvas, x: Float, y: Float, radius: Float, part: Float, on: Int, off: Int) {
        val outer = radius - paint.strokeWidth / 2
        val inner = outer - LENGTH_DP * density
        for (i in 0 until LINES) {
            // The line at the front is on its way, so that the ring does not move in jumps.
            val lit = (part * LINES - i).coerceIn(0f, 1f)
            val end = inner + (outer - inner) * (OFF_LENGTH + (1f - OFF_LENGTH) * lit)
            val angle = 2 * PI * i / LINES
            val dx = sin(angle).toFloat()
            val dy = -cos(angle).toFloat()
            points[0] = x + dx * inner
            points[1] = y + dy * inner
            points[2] = x + dx * end
            points[3] = y + dy * end
            paint.color = ColorUtils.blendARGB(off, on, lit)
            canvas.drawLines(points, paint)
        }
    }

    private companion object {
        const val LINES = 72
        const val LENGTH_DP = 16f
        const val OFF_LENGTH = .55f
    }
}

/**
 * Shows how a face is set up: with the tag "turn" the head follows the lines that light up, with
 * "look" it looks ahead, and with "done" all lines are lit.
 */
class IosFaceView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val ring = IosFaceRing(context)
    private val disc =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.ios_card) }
    private val line =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = context.getColor(R.color.ios_label)
        }
    private val path = Path()
    private val on = context.getColor(R.color.ios_icon_green)
    private val off = context.getColor(R.color.ios_fingerprint_empty)
    private var animator: ValueAnimator? = null

    /** From 0 to 1 the lines light up, after that the face looks ahead again. */
    private var time = END

    /** Whether the head turns, which people who can't do that may switch off. */
    var isTurning = tag == "turn"
        set(value) {
            if (field == value) return
            field = value
            if (isAttachedToWindow) start()
        }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        start()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    private fun start() {
        animator?.cancel()
        time = END
        invalidate()
        if (tag == "done" || !ValueAnimator.areAnimatorsEnabled()) return
        animator =
            ValueAnimator.ofFloat(0f, END).apply {
                duration = 5200
                startDelay = 300
                // Long enough to understand it, without keeping the screen busy.
                repeatCount = 4
                interpolator = LinearInterpolator()
                addUpdateListener {
                    time = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wanted = (SIZE_DP * density).toInt()
        val size =
            min(resolveSize(wanted, widthMeasureSpec), resolveSize(wanted, heightMeasureSpec))
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val outer = min(x, y)
        ring.draw(canvas, x, y, outer, time.coerceAtMost(1f), on, off)
        val radius = outer - ring.thickness
        canvas.drawCircle(x, y, radius, disc)

        // The head turns away at the start and comes back at the end.
        val amount =
            if (!isTurning) 0f else min(time / TURN, (1f + TURN - time) / TURN).coerceIn(0f, 1f)
        val angle = 2 * PI * time.coerceAtMost(1f)
        drawFace(
            canvas,
            x,
            y,
            radius,
            lookX = sin(angle).toFloat() * amount,
            lookY = -cos(angle).toFloat() * amount,
        )
    }

    /** The nose is closer than the eyes and the mouth, so it moves further. */
    private fun drawFace(canvas: Canvas, x: Float, y: Float, r: Float, lookX: Float, lookY: Float) {
        line.strokeWidth = r * .075f
        val width = 1f - .14f * abs(lookX)
        val height = 1f - .14f * abs(lookY)
        val cx = x + lookX * r * .24f
        val cy = y + lookY * r * .2f
        val noseX = x + lookX * r * .3f
        val noseY = y + lookY * r * .26f
        path.rewind()
        for (side in floatArrayOf(-1f, 1f)) {
            path.moveTo(cx + side * .32f * r * width, cy - .3f * r * height)
            path.lineTo(cx + side * .32f * r * width, cy - .14f * r * height)
        }
        path.moveTo(noseX + .03f * r, noseY - .26f * r * height)
        path.lineTo(noseX + .03f * r, noseY + .04f * r * height)
        path.quadTo(noseX + .03f * r, noseY + .12f * r * height, noseX - .07f * r, noseY + .12f * r)
        path.moveTo(cx - .3f * r * width, cy + .32f * r * height)
        path.quadTo(cx, cy + .58f * r * height, cx + .3f * r * width, cy + .32f * r * height)
        canvas.drawPath(path, line)
    }

    private companion object {
        const val SIZE_DP = 220
        const val END = 1.25f
        const val TURN = .08f
    }
}

/**
 * The circle of the camera while the sensor learns a face. The enrollment page drives it the way it
 * drives the ring of Android, and the preview below shows through the hole.
 */
class IosFaceProgressView(context: Context, attrs: AttributeSet) :
    FaceEnrollProgressView(context, attrs) {
    private val ring = IosFaceRing(context)
    private val hole = Path()
    private val page =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color =
                if (IosPages.isWizard(context)) IosWizardColors(context).ground
                else context.getColor(R.color.ios_bg)
        }
    private val green = context.getColor(R.color.ios_icon_green)
    private val empty = context.getColor(R.color.ios_fingerprint_empty)
    private val orange = context.getColor(R.color.ios_icon_orange)
    private val red = context.getColor(R.color.ios_red)
    private var part = 0f
    private var target = 0f
    private var on = green
    private var off = empty
    private var sweep: ValueAnimator? = null
    private var tint: ValueAnimator? = null
    private val calm = Runnable { color(green, empty) }

    /** [steps] is what remained after the first step, as for the fingerprint. */
    override fun setProgress(steps: Int, remaining: Int) {
        val wanted = (steps + 1 - remaining).toFloat() / (steps + 1).coerceAtLeast(1)
        // Some sensors report an older step again.
        if (wanted <= target) return
        target = wanted.coerceAtMost(1f)
        sweep?.cancel()
        sweep =
            ValueAnimator.ofFloat(part, target).apply {
                duration = 400
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    part = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
    }

    override fun setHelpState() {
        removeCallbacks(calm)
        color(green, orange)
        postDelayed(calm, HELP_MS)
    }

    override fun setErrorState() {
        removeCallbacks(calm)
        color(red, red)
    }

    override fun setCompleteState() {
        removeCallbacks(calm)
        color(green, green)
    }

    private fun color(newOn: Int, newOff: Int) {
        if (on == newOn && off == newOff) return
        val oldOn = on
        val oldOff = off
        tint?.cancel()
        tint =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 250
                addUpdateListener {
                    on = ColorUtils.blendARGB(oldOn, newOn, it.animatedFraction)
                    off = ColorUtils.blendARGB(oldOff, newOff, it.animatedFraction)
                    invalidate()
                }
                start()
            }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(calm)
        sweep?.cancel()
        tint?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        hole.rewind()
        hole.fillType = Path.FillType.EVEN_ODD
        hole.addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
        hole.addCircle(w / 2f, h / 2f, min(w, h) / 2f - ring.thickness, Path.Direction.CW)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPath(hole, page)
        ring.draw(canvas, width / 2f, height / 2f, min(width, height) / 2f, part, on, off)
    }

    private companion object {
        const val HELP_MS = 1800L
    }
}
