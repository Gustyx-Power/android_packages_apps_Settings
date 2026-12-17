/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Shader
import android.hardware.fingerprint.FingerprintManager
import android.util.AttributeSet
import android.view.Surface
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.ProgressBar
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import com.android.settings.R
import kotlin.math.min

/**
 * A fingerprint whose ridges fill up, like the setup of Touch ID.
 *
 * It is a [ProgressBar], so the enrollment page drives it the way it drives the ring of Android,
 * with a maximum of 10000. With the tag "demo" it fills up by itself, again and again.
 */
class IosFingerprintView(context: Context, attrs: AttributeSet? = null) :
    ProgressBar(context, attrs, 0, R.style.RingProgressBarStyle) {

    // The ridges of res/drawable/enrollment_fingerprint_isolated.xml, from the inside out.
    private val ridges =
        RIDGES.map { (data, dx, dy) ->
            PathMeasure(
                PathParser.createPathFromPathData(data).apply { offset(dx, dy) },
                /* forceClosed= */ false,
            )
        }
    private val segment = Path()
    private val line =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 5f
        }
    private val empty = context.getColor(R.color.ios_fingerprint_empty)
    private val full =
        if (IosPages.isWizard(context)) IosWizardColors(context).accent
        else context.getColor(R.color.ios_icon_pink)
    private val red = context.getColor(R.color.ios_red)
    private val errorColors =
        setOf(
            context.getColor(R.color.fingerprint_enrollment_progress_bar_error_color),
            context.getColor(R.color.fingerprint_enrollment_progress_bar_error_color_expressive),
        )
    private var isError = false
    private var demo: ValueAnimator? = null

    init {
        background = null
        progressDrawable = null
        setWillNotDraw(false)
    }

    /** The page only tells an error through the color of its ring. */
    override fun setProgressTintList(tint: ColorStateList?) {
        super.setProgressTintList(tint)
        val error = tint?.defaultColor in errorColors
        if (error == isError) return
        isError = error
        if (error) {
            animate()
                .translationX(6 * resources.displayMetrics.density)
                .setDuration(50)
                .withEndAction { animate().translationX(0f).setDuration(220).start() }
                .start()
        }
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (tag != "demo") return
        if (!ValueAnimator.areAnimatorsEnabled()) {
            progress = max
            return
        }
        demo =
            ValueAnimator.ofInt(0, max).apply {
                duration = 2400
                startDelay = 300
                repeatCount = 2
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { progress = it.animatedValue as Int }
                start()
            }
    }

    override fun onDetachedFromWindow() {
        demo?.cancel()
        demo = null
        super.onDetachedFromWindow()
    }

    @Synchronized
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wanted = (SIZE_DP * resources.displayMetrics.density).toInt()
        val size =
            min(resolveSize(wanted, widthMeasureSpec), resolveSize(wanted, heightMeasureSpec))
        setMeasuredDimension(size, size)
    }

    @Synchronized
    override fun onDraw(canvas: Canvas) {
        val part = progress.toFloat() / max.coerceAtLeast(1)
        val scale = min(width, height) / VIEWPORT
        canvas.save()
        canvas.translate((width - VIEWPORT * scale) / 2, (height - VIEWPORT * scale) / 2)
        canvas.scale(scale, scale)
        ridges.forEachIndexed { index, ridge ->
            line.color = empty
            segment.rewind()
            ridge.getSegment(0f, ridge.length, segment, true)
            canvas.drawPath(segment, line)
            // The inner ridges are ahead of the outer ones, and all are complete at the end.
            val start = index * STAGGER
            val filled = ((part - start) / (1f - RIDGES.size * STAGGER + STAGGER)).coerceIn(0f, 1f)
            if (filled > 0f) {
                line.color = if (isError) red else full
                segment.rewind()
                ridge.getSegment(0f, ridge.length * filled, segment, true)
                canvas.drawPath(segment, line)
            }
        }
        canvas.restore()
    }

    private companion object {
        const val SIZE_DP = 210
        const val VIEWPORT = 104f
        const val STAGGER = .08f
        const val X = 52f
        const val Y = 51f
        val RIDGES =
            listOf(
                Triple(
                    "M 24.95,32.35 c -1.81,0.34 -3.59,0.45 -4.63,0.45 c -4.13,0 -8.06,-0.97 -11.52,-3.45 c -5.34,-3.83 -8.56,-10.09 -8.56,-17.16",
                    X,
                    Y,
                ),
                Triple(
                    "M -9.23,40.84 c -3.25,-3.46 -5.15,-5.77 -7.88,-10.91 c -2.76,-5.21 -4.05,-11.35 -4.05,-17.69 c 0,-11.66 9.45,-21.11 21.11,-21.11 c 11.66,0 21.11,9.45 21.11,21.11",
                    X,
                    Y,
                ),
                Triple(
                    "M -28.82,28.52 c -2.41,-6.82 -2.85,-12.31 -2.85,-16.32 c 0,-4.65 0.79,-9.06 2.59,-13.04 c 4.97,-10.98 16.02,-18.62 28.86,-18.62 c 17.48,0 31.66,14.17 31.66,31.66 c 0,5.83 -4.72,10.55 -10.55,10.55 c -5.83,0 -10.55,-4.72 -10.55,-10.55 c 0,-5.83 -4.72,-10.55 -10.55,-10.55 c -5.83,0 -10.55,4.72 -10.55,10.55 c 0,8.18 3.11,15.59 8.25,21 c 3.89,4.09 7.78,6.64 14.28,8.52",
                    X,
                    Y,
                ),
                Triple(
                    "M -34.49,-11.69 c 3.79,-5.65 8.36,-9.95 14.36,-13.22 c 6,-3.27 12.87,-5.13 20.18,-5.13 c 7.28,0 14.13,1.84 20.11,5.09 c 5.98,3.24 10.8,7.76 14.59,13.37",
                    X,
                    Y,
                ),
                Triple(
                    "M 121.47,107.86 c -7.4,-4.04 -15.25,-6.34 -24.31,-6.34 c -9.07,0 -16.3,2.4 -23.13,6.34",
                    X - 97.5f,
                    Y - 142.5f,
                ),
            )
    }
}

/** The phone from the front, with the sensor in its power button pulsing. */
class IosSideSensorView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val accent = context.getColor(R.color.ios_accent)
    private val body = context.getColor(R.color.ios_card)
    private val frame = context.getColor(R.color.ios_chevron)
    private val sensorY = sensorPosition()
    private var pulse = 0f
    private var animator: ValueAnimator? = null

    private fun sensorPosition(): Float {
        val sensor =
            context
                .getSystemService(FingerprintManager::class.java)
                ?.sensorPropertiesInternal
                ?.firstOrNull() ?: return DEFAULT_Y
        val height = context.display?.mode?.physicalHeight ?: return DEFAULT_Y
        val y = sensor.location.sensorLocationY.toFloat() / height
        return if (y in .1f..(.9f)) y else DEFAULT_Y
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!ValueAnimator.areAnimatorsEnabled()) {
            pulse = .35f
            return
        }
        animator =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1700
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener {
                    pulse = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize((HEIGHT_DP * density).toInt(), heightMeasureSpec),
        )

    override fun onDraw(canvas: Canvas) {
        val d = density
        val phoneHeight = height - 24 * d
        val phoneWidth = phoneHeight * .47f
        val left = (width - phoneWidth) / 2
        val top = 12 * d
        val right = left + phoneWidth
        val y = top + phoneHeight * sensorY
        val corner = 30 * d

        // Two rings leave the button one after the other.
        paint.style = Paint.Style.FILL
        paint.shader = null
        for (offset in floatArrayOf(0f, .5f)) {
            val at = (pulse + offset) % 1f
            paint.color = ColorUtils.setAlphaComponent(accent, ((1f - at) * 70).toInt())
            canvas.drawCircle(right, y, (10 + 44 * at) * d, paint)
        }
        // The power button, half under the frame.
        paint.color = accent
        box.set(right - 3 * d, y - 22 * d, right + 5 * d, y + 22 * d)
        canvas.drawRoundRect(box, 4 * d, 4 * d, paint)

        paint.color = body
        box.set(left, top, right, top + phoneHeight)
        canvas.drawRoundRect(box, corner, corner, paint)
        // A hint of wallpaper, which fades out before it reaches the frame.
        paint.shader =
            LinearGradient(
                left,
                top,
                right,
                top + phoneHeight,
                ColorUtils.setAlphaComponent(accent, 46),
                ColorUtils.setAlphaComponent(context.getColor(R.color.ios_icon_indigo), 30),
                Shader.TileMode.CLAMP,
            )
        box.inset(7 * d, 7 * d)
        canvas.drawRoundRect(box, corner - 7 * d, corner - 7 * d, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3 * d
        paint.color = frame
        box.set(left, top, right, top + phoneHeight)
        canvas.drawRoundRect(box, corner, corner, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle((left + right) / 2, top + 20 * d, 3.5f * d, paint)
    }

    companion object {
        private const val HEIGHT_DP = 320f
        private const val DEFAULT_Y = .38f

        /** Shows the drawing when the phone is held upright. Otherwise Android's animation does. */
        @JvmStatic
        fun show(activity: Activity, rotation: Int): Boolean {
            val view = activity.findViewById<View>(R.id.ios_side_sensor) ?: return false
            val shown = rotation == Surface.ROTATION_0 && IosPages.isSetupEnabled(activity)
            view.visibility = if (shown) View.VISIBLE else View.GONE
            if (shown) {
                activity.findViewById<View>(R.id.illustration_lottie)?.visibility = View.GONE
            }
            return shown
        }
    }
}
