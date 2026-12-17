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
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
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

    private val ridges =
        IosFingerprintRidges.paths().map { PathMeasure(it, /* forceClosed= */ false) }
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
        val scale = min(width, height) / IosFingerprintRidges.SIZE
        canvas.save()
        canvas.translate(
            (width - IosFingerprintRidges.SIZE * scale) / 2,
            (height - IosFingerprintRidges.SIZE * scale) / 2,
        )
        canvas.scale(scale, scale)
        ridges.forEachIndexed { index, ridge ->
            line.color = empty
            segment.rewind()
            ridge.getSegment(0f, ridge.length, segment, true)
            canvas.drawPath(segment, line)
            // The inner ridges are ahead of the outer ones, and all are complete at the end.
            val start = index * STAGGER
            val filled = ((part - start) / (1f - ridges.size * STAGGER + STAGGER)).coerceIn(0f, 1f)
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
        const val STAGGER = .08f
    }
}

/**
 * Which part of the finger to lay on a sensor in the display: that part of the fingerprint is lit.
 * It stands in for the clips of Android, and takes the description that the page gave to them.
 */
class IosFingerprintHintView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val ridges = IosFingerprintRidges.paths()
    private val line =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 5f
        }
    private val light = Paint(Paint.ANTI_ALIAS_FLAG)
    private val empty = context.getColor(R.color.ios_fingerprint_empty)
    private val full =
        if (IosPages.isWizard(context)) IosWizardColors(context).accent
        else context.getColor(R.color.ios_icon_pink)
    private val place = Matrix()
    private val lines = lit(full, empty)
    private val halo =
        lit(ColorUtils.setAlphaComponent(full, 60), ColorUtils.setAlphaComponent(full, 0))
    private var x = CENTER
    private var y = CENTER
    private var moving: ValueAnimator? = null

    private fun lit(inner: Int, outer: Int) =
        RadialGradient(
            0f,
            0f,
            LIGHT_RADIUS,
            intArrayOf(inner, inner, outer),
            floatArrayOf(0f, .5f, 1f),
            Shader.TileMode.CLAMP,
        )

    private fun moveTo(toX: Float, toY: Float) {
        moving?.cancel()
        if (visibility != VISIBLE || !ValueAnimator.areAnimatorsEnabled()) {
            x = toX
            y = toY
            invalidate()
            return
        }
        val fromX = x
        val fromY = y
        moving =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 450
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener {
                    val part = it.animatedValue as Float
                    x = fromX + (toX - fromX) * part
                    y = fromY + (toY - fromY) * part
                    invalidate()
                }
                start()
            }
    }

    override fun onDetachedFromWindow() {
        moving?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        // The light reaches beyond the fingerprint, so leave it some room.
        val scale = min(width, height) / (IosFingerprintRidges.SIZE + 2 * ROOM)
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(scale, scale)
        canvas.translate(-CENTER, -CENTER)
        place.setTranslate(x, y)
        halo.setLocalMatrix(place)
        light.shader = halo
        canvas.drawCircle(x, y, LIGHT_RADIUS, light)
        lines.setLocalMatrix(place)
        line.shader = lines
        for (ridge in ridges) canvas.drawPath(ridge, line)
    }

    companion object {
        private const val CENTER = IosFingerprintRidges.SIZE / 2
        private const val LIGHT_RADIUS = 40f
        private const val ROOM = 12f

        /** Shows the hint for [clip], one of the clips in res/raw. False if Android's has to. */
        @JvmStatic
        fun show(activity: Activity, clip: Int): Boolean {
            if (!IosPages.isSetupEnabled(activity)) return false
            val view =
                activity.findViewById<IosFingerprintHintView>(R.id.ios_fingerprint_hint)
                    ?: return false
            when (clip) {
                R.raw.udfps_center_hint_lottie -> view.moveTo(CENTER, CENTER)
                R.raw.udfps_tip_hint_lottie -> view.moveTo(CENTER, 14f)
                R.raw.udfps_left_edge_hint_lottie -> view.moveTo(20f, CENTER)
                R.raw.udfps_right_edge_hint_lottie -> view.moveTo(84f, CENTER)
                else -> return false
            }
            val android = activity.findViewById<View>(R.id.illustration_lottie)
            view.contentDescription = android?.contentDescription
            view.visibility = VISIBLE
            return true
        }
    }
}

/** The ridges of res/drawable/enrollment_fingerprint_isolated.xml, from the inside out. */
private object IosFingerprintRidges {
    const val SIZE = 104f
    private const val X = 52f
    private const val Y = 51f
    private val RIDGES =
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

    fun paths(): List<Path> =
        RIDGES.map { (data, dx, dy) ->
            PathParser.createPathFromPathData(data).apply { offset(dx, dy) }
        }
}

/**
 * The phone with its fingerprint sensor pulsing: in the power button, in the display or on the
 * back. What the sensor tells about itself decides, so each phone shows its own.
 */
class IosSensorView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private enum class Place {
        BUTTON,
        DISPLAY,
        BACK,
    }

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val shape = Path()
    private val accent =
        if (IosPages.isWizard(context)) IosWizardColors(context).accent
        else context.getColor(R.color.ios_accent)
    private val body = context.getColor(R.color.ios_card)
    private val frame = context.getColor(R.color.ios_chevron)
    private val glow = context.getColor(R.color.ios_icon_indigo)
    private val glyph = context.getDrawable(R.drawable.ios_glyph_touchid)!!.mutate()
    private val place: Place
    private val sensorX: Float
    private val sensorY: Float
    private var pulse = 0f
    private var animator: ValueAnimator? = null

    init {
        val sensor =
            context
                .getSystemService(FingerprintManager::class.java)
                ?.sensorPropertiesInternal
                ?.firstOrNull()
        place =
            when {
                sensor == null || sensor.isAnySidefpsType -> Place.BUTTON
                sensor.isAnyUdfpsType -> Place.DISPLAY
                else -> Place.BACK
            }
        val mode = context.display?.mode
        // Where a sensor on the back is, Android does not know.
        val location = sensor?.location?.takeIf { place != Place.BACK }
        sensorX = part(location?.sensorLocationX, mode?.physicalWidth, .5f)
        sensorY =
            part(
                location?.sensorLocationY,
                mode?.physicalHeight,
                when (place) {
                    Place.BUTTON -> .38f
                    Place.DISPLAY -> .88f
                    Place.BACK -> .32f
                },
            )
    }

    private fun part(at: Int?, of: Int?, default: Float): Float {
        if (at == null || of == null || of == 0) return default
        return (at.toFloat() / of).takeIf { it in .1f..(.93f) } ?: default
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
        val bottom = top + phoneHeight
        val y = top + phoneHeight * sensorY
        when (place) {
            Place.BUTTON -> {
                rings(canvas, right, y, from = 10 * d)
                // The power button, half under the frame.
                paint.color = accent
                box.set(right - 3 * d, y - 22 * d, right + 5 * d, y + 22 * d)
                canvas.drawRoundRect(box, 4 * d, 4 * d, paint)
                phone(canvas, left, top, right, bottom)
                frontCamera(canvas, (left + right) / 2, top)
            }
            Place.DISPLAY -> {
                phone(canvas, left, top, right, bottom)
                frontCamera(canvas, (left + right) / 2, top)
                val x = left + phoneWidth * sensorX
                // The light stays in the display.
                canvas.save()
                shape.rewind()
                box.set(left, top, right, bottom)
                box.inset(SCREEN_DP * d, SCREEN_DP * d)
                shape.addRoundRect(
                    box,
                    (CORNER_DP - SCREEN_DP) * d,
                    (CORNER_DP - SCREEN_DP) * d,
                    Path.Direction.CW,
                )
                canvas.clipPath(shape)
                rings(canvas, x, y, from = 15 * d)
                canvas.restore()
                paint.color = accent
                canvas.drawCircle(x, y, 15 * d, paint)
                print(canvas, x, y, 11 * d, Color.WHITE)
            }
            Place.BACK -> {
                phone(canvas, left, top, right, bottom)
                cameras(canvas, left + 12 * d, top + 12 * d)
                mark(canvas, (left + right) / 2, top + phoneHeight * .8f)
                val x = (left + right) / 2
                rings(canvas, x, y, from = 19 * d)
                paint.color = body
                canvas.drawCircle(x, y, 19 * d, paint)
                paint.color = ColorUtils.setAlphaComponent(accent, 40)
                canvas.drawCircle(x, y, 19 * d, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.5f * d
                paint.color = accent
                canvas.drawCircle(x, y, 19 * d, paint)
                paint.style = Paint.Style.FILL
                print(canvas, x, y, 13 * d, accent)
            }
        }
    }

    /** Two rings leave the sensor one after the other. */
    private fun rings(canvas: Canvas, x: Float, y: Float, from: Float) {
        for (offset in floatArrayOf(0f, .5f)) {
            val at = (pulse + offset) % 1f
            paint.color = ColorUtils.setAlphaComponent(accent, ((1f - at) * 70).toInt())
            canvas.drawCircle(x, y, from + 44 * density * at, paint)
        }
    }

    private fun phone(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val d = density
        val corner = CORNER_DP * d
        paint.color = body
        box.set(left, top, right, bottom)
        canvas.drawRoundRect(box, corner, corner, paint)
        // A hint of wallpaper, which fades out before it reaches the frame.
        if (place != Place.BACK) {
            paint.shader =
                LinearGradient(
                    left,
                    top,
                    right,
                    bottom,
                    ColorUtils.setAlphaComponent(accent, 46),
                    ColorUtils.setAlphaComponent(glow, 30),
                    Shader.TileMode.CLAMP,
                )
            box.inset(SCREEN_DP * d, SCREEN_DP * d)
            canvas.drawRoundRect(box, corner - SCREEN_DP * d, corner - SCREEN_DP * d, paint)
            paint.shader = null
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3 * d
        paint.color = frame
        box.set(left, top, right, bottom)
        canvas.drawRoundRect(box, corner, corner, paint)
        paint.style = Paint.Style.FILL
    }

    private fun frontCamera(canvas: Canvas, x: Float, top: Float) {
        paint.color = frame
        canvas.drawCircle(x, top + 20 * density, 3.5f * density, paint)
    }

    private fun cameras(canvas: Canvas, left: Float, top: Float) {
        val d = density
        paint.color = ColorUtils.setAlphaComponent(frame, 90)
        box.set(left, top, left + 48 * d, top + 48 * d)
        canvas.drawRoundRect(box, 17 * d, 17 * d, paint)
        for ((x, y) in listOf(16f to 16f, 16f to 33f, 33f to 16f)) {
            paint.color = frame
            canvas.drawCircle(left + x * d, top + y * d, 7 * d, paint)
            paint.color = ColorUtils.blendARGB(frame, Color.BLACK, .45f)
            canvas.drawCircle(left + x * d, top + y * d, 4 * d, paint)
        }
        paint.color = body
        canvas.drawCircle(left + 33 * d, top + 33 * d, 2.5f * d, paint)
    }

    private fun mark(canvas: Canvas, x: Float, y: Float) {
        val scale = 22 * density / IosHenshinMark.HEIGHT
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(scale, scale)
        canvas.translate(-IosHenshinMark.RING_X, -IosHenshinMark.RING_Y)
        paint.color = frame
        canvas.drawPath(letter, paint)
        canvas.restore()
    }

    private fun print(canvas: Canvas, x: Float, y: Float, half: Float, color: Int) {
        glyph.setTint(color)
        glyph.setBounds(
            (x - half).toInt(),
            (y - half).toInt(),
            (x + half).toInt(),
            (y + half).toInt(),
        )
        glyph.draw(canvas)
    }

    companion object {
        private const val HEIGHT_DP = 320f
        private const val CORNER_DP = 30
        private const val SCREEN_DP = 7
        private val letter = PathParser.createPathFromPathData(IosHenshinMark.LETTER)

        /** Shows the drawing when the phone is held upright. Otherwise Android's animation does. */
        @JvmStatic
        fun show(activity: Activity, rotation: Int): Boolean {
            val view = activity.findViewById<View>(R.id.ios_sensor) ?: return false
            val shown = rotation == Surface.ROTATION_0 && IosPages.isSetupEnabled(activity)
            view.visibility = if (shown) View.VISIBLE else View.GONE
            if (shown) {
                activity.findViewById<View>(R.id.illustration_lottie)?.visibility = View.GONE
            }
            return shown
        }

        /** Colors the ring around a sensor in the display. Call it before the page is inflated. */
        @JvmStatic
        fun applyRingColors(activity: Activity) {
            if (!IosPages.isSetupEnabled(activity)) return
            activity.theme.applyStyle(
                if (IosPages.isWizard(activity)) R.style.ThemeOverlay_Ios_Udfps_Wizard
                else R.style.ThemeOverlay_Ios_Udfps,
                /* force= */ true,
            )
        }
    }
}
