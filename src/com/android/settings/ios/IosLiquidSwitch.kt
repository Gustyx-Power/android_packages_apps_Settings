/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.graphics.ColorUtils
import com.android.settings.R
import com.google.android.material.materialswitch.MaterialSwitch
import kotlin.math.abs
import kotlin.math.ceil

/**
 * iOS-style switch: a 64 × 28 dp capsule track and a 40 × 24 dp thumb that turns into liquid glass
 * while it is pressed, dragged or changing state.
 *
 * It stays a [MaterialSwitch], so callers that expect a CompoundButton, SwitchCompat or
 * MaterialSwitch keep working. SwitchCompat still measures and draws the label; transparent spacer
 * drawables size the switch area and this class paints the toggle inside it.
 *
 * A touch never bypasses the caller's logic: a clickable switch toggles through performClick(),
 * otherwise the nearest clickable ancestor (the preference row) is clicked, exactly like a tap on
 * the row.
 */
class IosLiquidSwitch : MaterialSwitch {
    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(
        context: Context,
        attrs: AttributeSet?,
        defStyleAttr: Int,
    ) : super(context, attrs, defStyleAttr)

    // CompoundButton calls setChecked() from its constructor, before anything below exists.
    private var ready = false

    private val density = resources.displayMetrics.density
    private val trackWidth = 64 * density
    private val thumbWidth = 40 * density
    private val thumbHeight = 24 * density
    private val inset = 2 * density
    private val travel = 20 * density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val trackColors = context.getColorStateList(R.color.ios_switch_track)
    private val thumbColors = context.getColorStateList(R.color.ios_switch_thumb)
    private val cardColor = context.getColor(R.color.ios_card)

    // Spring parameters of DampedDragAnimation in the Backdrop catalog's LiquidToggle.
    private val value = IosSpring(1f, 1000f, 0.001f)
    private val press = IosSpring(1f, 1000f, 0.001f)
    private val thumbScaleX = IosSpring(0.6f, 250f, 0.001f)
    private val thumbScaleY = IosSpring(0.7f, 250f, 0.001f)
    private val velocity = IosSpring(0.5f, 300f, 0.01f)
    private val springs = arrayOf(value, press, thumbScaleX, thumbScaleY, velocity)

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            setShadowLayer(3 * density, 0f, density, SHADOW_COLOR)
        }
    private val surfacePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = density
        }
    private val trackRect = RectF()
    private val thumbRect = RectF()
    private val clip = Path()
    private var glassNode: RenderNode? = null

    private var tracking = false
    private var dragging = false
    private var dragOnTrack = false
    private var downX = 0f
    private var downY = 0f
    private var dragStart = 0f
    private var pendingState: Boolean? = null
    private var pendingUntil = 0L
    private var releaseWhenSettled = false
    private var lastFrame = 0L

    init {
        trackDrawable = spacer(trackWidth, 28 * density)
        thumbDrawable = spacer(trackWidth / 2, thumbHeight)
        thumbIconDrawable = null
        trackDecorationDrawable = null
        switchMinWidth = ceil(trackWidth).toInt()
        ready = true
        settle()
    }

    private val isRtl: Boolean
        get() = layoutDirection == View.LAYOUT_DIRECTION_RTL

    override fun setChecked(checked: Boolean) {
        val changed = checked != isChecked
        super.setChecked(checked)
        if (!ready) return
        if (pendingState == checked) pendingState = null
        if (!changed) return
        if (!isAttachedToWindow || !isLaidOut || !isShown) {
            // A row bound off screen (RecyclerView pool) shows its state without animation.
            settle()
            return
        }
        if (tracking) return
        // Like LiquidToggle.animateToValue: the thumb swells into glass while it slides.
        press.target = 1f
        thumbScaleX.target = PRESSED_SCALE
        thumbScaleY.target = PRESSED_SCALE
        releaseWhenSettled = true
        invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        // A recycled row must not carry this row's gesture, animation or pending state.
        settle()
        glassNode?.discardDisplayList()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!ready) return super.onTouchEvent(event)
        // Disabled preference widgets pass the touch on, so restricted rows still explain why.
        if (!isEnabled) return isClickable
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val onTrack = hitsTrack(event.x)
                if (!onTrack && !isClickable) return false
                tracking = true
                dragging = false
                dragOnTrack = onTrack
                downX = event.x
                downY = event.y
                dragStart = value.value
                if (isClickable) isPressed = true
                if (onTrack) {
                    press.target = 1f
                    thumbScaleX.target = PRESSED_SCALE
                    thumbScaleY.target = PRESSED_SCALE
                    releaseWhenSettled = false
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!tracking) return false
                val dx = event.x - downX
                val dy = event.y - downY
                if (!dragging) {
                    if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                        // A scroll that started on the switch belongs to the list.
                        endGesture()
                        return false
                    }
                    if (dragOnTrack && abs(dx) > touchSlop) {
                        dragging = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
                if (dragging) {
                    value.target = (dragStart + (if (isRtl) -dx else dx) / travel).coerceIn(0f, 1f)
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!tracking) return false
                val checked = if (dragging) value.target >= 0.5f else !isChecked
                endGesture()
                if (checked != isChecked) commit(checked)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (!tracking) return false
                endGesture()
                return true
            }
        }
        return tracking
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!ready) return
        val bounds = trackDrawable?.bounds ?: return
        if (bounds.isEmpty) return
        val now = SystemClock.uptimeMillis()
        val seconds = if (lastFrame == 0L) 0f else (now - lastFrame) / 1000f
        updateTargets(now)
        var moving = false
        for (spring in springs) moving = spring.step(seconds) or moving
        lastFrame = if (moving) now else 0L
        drawToggle(canvas, bounds)
        if (moving) postInvalidateOnAnimation()
    }

    private fun spacer(width: Float, height: Float) =
        GradientDrawable().apply {
            setSize(ceil(width).toInt(), ceil(height).toInt())
            setColor(Color.TRANSPARENT)
        }

    private fun hitsTrack(x: Float): Boolean {
        // SwitchCompat lays the switch out at the end edge (the spacers have no optical
        // insets). Its track bounds are only set while drawing, so derive them from layout.
        val left = if (isRtl) paddingLeft.toFloat() else width - paddingRight - trackWidth
        val slop = 8 * density
        return x >= left - slop && x <= left + trackWidth + slop
    }

    private fun endGesture() {
        tracking = false
        dragging = false
        isPressed = false
        releaseWhenSettled = true
        invalidate()
    }

    private fun commit(checked: Boolean) {
        performHapticFeedback(
            if (checked) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        )
        if (isClickable) {
            performClick()
            return
        }
        val row = clickableAncestor() ?: return
        // The row rebinds this view with the new state; until then (or if it refuses), keep
        // showing the finger's choice so the thumb does not bounce back and forth.
        pendingState = checked
        pendingUntil = SystemClock.uptimeMillis() + PENDING_MILLIS
        postInvalidateDelayed(PENDING_MILLIS + FRAME_MILLIS)
        row.performClick()
    }

    private fun clickableAncestor(): View? {
        var candidate = parent
        while (candidate is View) {
            if (candidate.isClickable && candidate.isEnabled) return candidate
            candidate = candidate.parent
        }
        return null
    }

    private fun settle() {
        tracking = false
        dragging = false
        pendingState = null
        releaseWhenSettled = false
        value.snap(if (isChecked) 1f else 0f)
        press.snap(0f)
        thumbScaleX.snap(1f)
        thumbScaleY.snap(1f)
        velocity.snap(0f)
        lastFrame = 0L
        invalidate()
    }

    private fun updateTargets(now: Long) {
        if (pendingState != null && now >= pendingUntil) pendingState = null
        if (!dragging) {
            value.target = if (pendingState ?: isChecked) 1f else 0f
        }
        velocity.target = if (dragging) value.velocity else 0f
        if (releaseWhenSettled && abs(value.value - value.target) < RELEASE_DISTANCE) {
            releaseWhenSettled = false
            press.target = 0f
            thumbScaleX.target = 1f
            thumbScaleY.target = 1f
        }
    }

    private fun drawToggle(canvas: Canvas, bounds: Rect) {
        val fraction = value.value.coerceIn(0f, 1f)
        val progress = press.value.coerceIn(0f, 1f)
        val enabled = isEnabled
        val on = trackColors.getColorForState(if (enabled) ENABLED_ON else DISABLED_ON, Color.GREEN)
        val off =
            trackColors.getColorForState(if (enabled) ENABLED_OFF else DISABLED_OFF, Color.GRAY)
        val trackColor = ColorUtils.blendARGB(off, on, fraction)
        val thumbColor =
            thumbColors.getColorForState(if (enabled) ENABLED_OFF else DISABLED_OFF, Color.WHITE)

        trackRect.set(bounds)
        val trackRadius = trackRect.height() / 2
        trackPaint.color = trackColor
        canvas.drawRoundRect(trackRect, trackRadius, trackRadius, trackPaint)

        val start = inset + travel * fraction
        val left = if (isRtl) trackRect.right - start - thumbWidth else trackRect.left + start
        val top = trackRect.centerY() - thumbHeight / 2
        val squash = velocity.value / VELOCITY_SCALE
        val scaleX = thumbScaleX.value / (1f - (squash * 0.75f).coerceIn(-0.2f, 0.2f))
        val scaleY = thumbScaleY.value * (1f - (squash * 0.25f).coerceIn(-0.2f, 0.2f))
        val halfWidth = thumbWidth * scaleX / 2
        val halfHeight = thumbHeight * scaleY / 2
        val centerX = left + thumbWidth / 2
        val centerY = top + thumbHeight / 2
        thumbRect.set(
            centerX - halfWidth,
            centerY - halfHeight,
            centerX + halfWidth,
            centerY + halfHeight,
        )
        val thumbRadius = thumbRect.height() / 2

        if (progress > MIN_GLASS && drawGlass(canvas, trackColor, progress)) {
            surfacePaint.color = thumbColor
            surfacePaint.alpha = (Color.alpha(thumbColor) * (1f - progress)).toInt()
            canvas.drawRoundRect(thumbRect, thumbRadius, thumbRadius, surfacePaint)
            rimPaint.color = Color.WHITE
            rimPaint.alpha = (RIM_ALPHA * progress).toInt()
            val half = rimPaint.strokeWidth / 2
            canvas.drawRoundRect(
                thumbRect.left + half,
                thumbRect.top + half,
                thumbRect.right - half,
                thumbRect.bottom - half,
                thumbRadius - half,
                thumbRadius - half,
                rimPaint,
            )
        } else {
            thumbPaint.color = thumbColor
            canvas.drawRoundRect(thumbRect, thumbRadius, thumbRadius, thumbPaint)
        }
    }

    /**
     * Draws the thumb as glass over the card and a shrunken track, as LiquidToggle combines the
     * page backdrop with its scaled track layer. Returns false where glass is unavailable.
     */
    private fun drawGlass(canvas: Canvas, trackColor: Int, progress: Float): Boolean {
        if (!canvas.isHardwareAccelerated) return false
        val shader = IosGlassShader.lens() ?: return false
        val width = thumbRect.width()
        val height = thumbRect.height()
        val node = glassNode ?: RenderNode("IosLiquidSwitch").also { glassNode = it }
        node.setPosition(0, 0, ceil(width).toInt(), ceil(height).toInt())
        val recording = node.beginRecording()
        recording.translate(-thumbRect.left, -thumbRect.top)
        recording.drawColor(cardColor)
        recording.scale(
            lerp(2f / 3f, 0.75f, progress),
            lerp(0f, 0.75f, progress),
            thumbRect.centerX(),
            thumbRect.centerY(),
        )
        trackPaint.color = trackColor
        val trackRadius = trackRect.height() / 2
        recording.drawRoundRect(trackRect, trackRadius, trackRadius, trackPaint)
        node.endRecording()

        var effect: RenderEffect? = null
        val blur = 8 * density * (1f - progress)
        if (blur >= MIN_BLUR) {
            effect = RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
        }
        val refractionHeight = 5 * density * progress
        val refractionAmount = 10 * density * progress
        if (refractionHeight >= MIN_REFRACTION) {
            val radius = height / 2
            shader.setFloatUniform("size", width, height)
            shader.setFloatUniform("offset", 0f, 0f)
            shader.setFloatUniform("cornerRadii", radius, radius, radius, radius)
            shader.setFloatUniform("refractionHeight", refractionHeight)
            shader.setFloatUniform("refractionAmount", -refractionAmount)
            shader.setFloatUniform("depthEffect", 0f)
            shader.setFloatUniform("chromaticAberration", 1f)
            val lens = RenderEffect.createRuntimeShaderEffect(shader, "content")
            effect = if (effect != null) RenderEffect.createChainEffect(lens, effect) else lens
        }
        node.setRenderEffect(effect)

        canvas.save()
        canvas.translate(thumbRect.left, thumbRect.top)
        clip.reset()
        clip.addRoundRect(0f, 0f, width, height, height / 2, height / 2, Path.Direction.CW)
        canvas.clipPath(clip)
        canvas.drawRenderNode(node)
        canvas.restore()
        return true
    }

    private fun lerp(start: Float, stop: Float, fraction: Float) = start + (stop - start) * fraction

    private companion object {
        const val PRESSED_SCALE = 1.5f
        const val RELEASE_DISTANCE = 0.025f
        const val VELOCITY_SCALE = 50f
        const val PENDING_MILLIS = 500L
        const val FRAME_MILLIS = 20L
        const val MIN_GLASS = 0.001f
        const val MIN_BLUR = 0.5f
        const val MIN_REFRACTION = 0.5f
        const val RIM_ALPHA = 128
        const val SHADOW_COLOR = 0x26000000

        val ENABLED_ON = intArrayOf(android.R.attr.state_enabled, android.R.attr.state_checked)
        val ENABLED_OFF = intArrayOf(android.R.attr.state_enabled)
        val DISABLED_ON = intArrayOf(android.R.attr.state_checked)
        val DISABLED_OFF = intArrayOf()
    }
}
