/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Editable
import android.text.Selection
import android.text.TextWatcher
import android.util.AttributeSet
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
import android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.EditText
import androidx.core.graphics.ColorUtils
import com.android.settings.R
import kotlin.math.max
import kotlin.math.min

/**
 * Enters a PIN with dots and a keypad of our own, like the passcode of iOS.
 *
 * The digits go into [entry], the field that the Android pages already check, save and clear. It
 * stays in the layout without being visible, and a hardware keyboard keeps working.
 */
class IosPasscode
private constructor(
    private val entry: EditText,
    private val dots: IosPasscodeDots,
    private val keypad: IosPasscodeKeypad,
    private val autoSubmitLength: Int,
    private val onSubmit: Runnable,
) : TextWatcher {
    private var isEnabled = true
    private var canSubmit: Boolean? = null
    /** Set after a wrong PIN: the next digit starts over. */
    private var startOver = false

    init {
        dots.visibility = View.VISIBLE
        keypad.visibility = View.VISIBLE
        keypad.onDigit = ::insert
        keypad.onDelete = ::delete
        keypad.onClear = { entry.text.clear() }
        keypad.onSubmit = { if (isEnabled) onSubmit.run() }
        entry.layoutParams =
            entry.layoutParams.apply {
                width = 1
                height = 1
            }
        entry.alpha = 0f
        entry.showSoftInputOnFocus = false
        entry.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        entry.addTextChangedListener(this)
        update()
    }

    private fun insert(digit: Char) {
        if (!isEnabled) return
        val text = entry.text
        if (startOver) text.clear()
        startOver = false
        // Filters of the field apply here as well, such as the one that blocks input during a
        // check.
        text.append(digit)
        Selection.setSelection(text, text.length)
    }

    private fun delete() {
        val text = entry.text
        if (!isEnabled || text.isEmpty()) return
        if (startOver) text.clear() else text.delete(text.length - 1, text.length)
        startOver = false
    }

    /** Overrides the minimum length, when the page has rules of its own. */
    fun setSubmitEnabled(enabled: Boolean) {
        canSubmit = enabled
        update()
    }

    /** No input during a lockout. */
    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
        keypad.isEnabled = enabled
        update()
    }

    /** Shows how many digits a new PIN has when it is entered for the second time. */
    fun setSlots(slots: Int) {
        dots.slots = slots
    }

    /** Wrong PIN: the dots turn red and shake. */
    fun reject() {
        startOver = entry.length() > 0
        dots.reject()
    }

    private fun update() {
        val length = entry.length()
        dots.count = length
        keypad.setKeysEnabled(
            digits = isEnabled,
            delete = isEnabled && length > 0,
            submit = isEnabled && (canSubmit ?: (length >= MIN_LENGTH)),
        )
    }

    override fun afterTextChanged(text: Editable) {
        update()
        if (autoSubmitLength > 0 && text.length == autoSubmitLength && !startOver) {
            // Let the last dot appear first.
            entry.postDelayed({ if (entry.length() == autoSubmitLength) onSubmit.run() }, 80)
        }
    }

    override fun beforeTextChanged(text: CharSequence, start: Int, count: Int, after: Int) = Unit

    override fun onTextChanged(text: CharSequence, start: Int, before: Int, count: Int) = Unit

    companion object {
        const val MIN_LENGTH = 4

        /**
         * Returns `null` when the layout in [root] has no keypad. [knownLength] is the length of
         * the PIN if the person lets the phone confirm it without Enter, otherwise 0. The dots must
         * not tell the length in any other case.
         */
        @JvmStatic
        fun attach(
            activity: Activity,
            root: View,
            entry: EditText,
            isNew: Boolean,
            knownLength: Int,
            onSubmit: Runnable,
        ): IosPasscode? {
            val dots = root.findViewById<IosPasscodeDots>(R.id.ios_passcode_dots) ?: return null
            val keypad =
                root.findViewById<IosPasscodeKeypad>(R.id.ios_passcode_keypad) ?: return null
            activity.window.setSoftInputMode(
                SOFT_INPUT_STATE_ALWAYS_HIDDEN or SOFT_INPUT_ADJUST_RESIZE
            )
            dots.slots = if (isNew) MIN_LENGTH else knownLength
            return IosPasscode(entry, dots, keypad, if (isNew) 0 else knownLength, onSubmit)
        }
    }
}

/** One dot for each digit, and hollow ones for the digits that are still needed. */
class IosPasscodeDots(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = context.getColor(R.color.ios_label)
    private val red = context.getColor(R.color.ios_red)

    /** How much each dot is filled, so that a new one pops up. */
    private val fill = FloatArray(MAX_DOTS)
    private var pop: ValueAnimator? = null
    private var rejected = 0

    var slots = 0
        set(value) {
            field = value
            invalidate()
        }

    var count = 0
        set(value) {
            if (field == value) return
            val grown = value > field
            field = value
            if (value > 0) rejected = 0
            for (i in fill.indices) fill[i] = if (i < value) 1f else 0f
            if (grown && value <= MAX_DOTS) {
                pop?.cancel()
                pop =
                    ValueAnimator.ofFloat(.4f, 1.18f, 1f).apply {
                        duration = 180
                        addUpdateListener {
                            fill[value - 1] = it.animatedValue as Float
                            invalidate()
                        }
                        start()
                    }
            }
            contentDescription =
                if (value == 0) context.getString(R.string.unlock_accessibility_pin_area)
                else resources.getString(R.string.ios_passcode_entered, value)
            invalidate()
        }

    init {
        contentDescription = context.getString(R.string.unlock_accessibility_pin_area)
        isFocusable = false
    }

    fun reject() {
        // The page usually empties the field right after this.
        rejected = max(count, slots)
        performHapticFeedback(HapticFeedbackConstants.REJECT)
        val d = density
        ObjectAnimator.ofFloat(this, TRANSLATION_X, 0f, -18 * d, 16 * d, -12 * d, 8 * d, -4 * d, 0f)
            .setDuration(420)
            .start()
        invalidate()
        postDelayed(
            {
                rejected = 0
                invalidate()
            },
            900,
        )
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize((HEIGHT_DP * density).toInt(), heightMeasureSpec),
        )

    override fun onDraw(canvas: Canvas) {
        val shown = max(if (rejected > 0) rejected else count, slots)
        if (shown == 0) return
        val step = min(STEP_DP * density, (width - STEP_DP * density) / shown)
        val radius = min(RADIUS_DP * density, step * .36f)
        var x = width / 2f - step * (shown - 1) / 2
        for (i in 0 until shown) {
            val filled = if (rejected > 0) 1f else fill.getOrElse(i) { 1f }
            paint.color = if (rejected > 0) red else label
            if (filled > 0f) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(x, height / 2f, radius * filled, paint)
            } else {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.5f * density
                canvas.drawCircle(x, height / 2f, radius - .75f * density, paint)
            }
            x += step
        }
    }

    private companion object {
        const val MAX_DOTS = 16
        const val HEIGHT_DP = 44f
        const val STEP_DP = 32f
        const val RADIUS_DP = 7.5f
    }
}

/** Twelve round keys: the digits with their letters, delete, and the arrow that goes on. */
class IosPasscodeKeypad(context: Context, attrs: AttributeSet? = null) : ViewGroup(context, attrs) {
    var onDigit: (Char) -> Unit = {}
    var onDelete: () -> Unit = {}
    var onClear: () -> Unit = {}
    var onSubmit: () -> Unit = {}

    private val density = resources.displayMetrics.density
    private val digits = DIGITS.mapIndexed { index, letters -> key(index.digitToChar(), letters) }
    private val delete =
        IosPasscodeKey(context, IosPasscodeKey.Kind.DELETE).apply {
            contentDescription = context.getString(R.string.ios_passcode_delete)
            setOnClickListener { onDelete() }
            setOnLongClickListener {
                onClear()
                true
            }
        }
    private val submit =
        IosPasscodeKey(context, IosPasscodeKey.Kind.SUBMIT).apply {
            contentDescription = context.getString(R.string.next_label)
            setOnClickListener { onSubmit() }
        }

    init {
        // Reading order: 1 to 9, delete, 0, submit.
        (digits.drop(1) + delete + digits[0] + submit).forEach(::addView)
    }

    private fun key(digit: Char, letters: String) =
        IosPasscodeKey(context, IosPasscodeKey.Kind.DIGIT, digit.toString(), letters).apply {
            contentDescription = digit.toString()
            setOnClickListener { onDigit(digit) }
        }

    fun setKeysEnabled(digits: Boolean, delete: Boolean, submit: Boolean) {
        this.digits.forEach { it.isEnabled = digits }
        this.delete.isEnabled = delete
        this.submit.isEnabled = submit
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val config = resources.configuration
        // The texts above need more room with a large font.
        val wanted =
            when {
                config.screenHeightDp < SMALL_SCREEN_DP -> 62
                config.fontScale > LARGE_FONT -> 68
                else -> 78
            }
        val size = min(wanted * density, (width - 2 * GAP_X_DP * density) / 3).toInt()
        val spec = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
        for (i in 0 until childCount) getChildAt(i).measure(spec, spec)
        setMeasuredDimension(width, 4 * size + (3 * GAP_Y_DP * density).toInt())
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val size = getChildAt(0).measuredWidth
        val stepX = size + (GAP_X_DP * density).toInt()
        val stepY = size + (GAP_Y_DP * density).toInt()
        val start = (width - size - 2 * stepX) / 2
        // The keys of a phone are in the same order in every language.
        for (i in 0 until childCount) {
            val x = start + i % 3 * stepX
            val y = i / 3 * stepY
            getChildAt(i).layout(x, y, x + size, y + size)
        }
    }

    private companion object {
        val DIGITS = listOf("", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ")
        const val GAP_X_DP = 26f
        const val GAP_Y_DP = 14f
        const val SMALL_SCREEN_DP = 720
        const val LARGE_FONT = 1.15f
    }
}

/** A glass key that lights up and gives way under the finger. */
class IosPasscodeKey(
    context: Context,
    private val kind: Kind,
    private val digit: String = "",
    private val letters: String = "",
) : View(context) {
    enum class Kind {
        DIGIT,
        DELETE,
        SUBMIT,
    }

    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = density
        }
    private val symbol =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    private val digitText =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    private val letterText =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = .14f
        }
    private val path = Path()
    private val card = context.getColor(R.color.ios_passcode_key)
    private val cardPressed = context.getColor(R.color.ios_passcode_key_pressed)
    private val label = context.getColor(R.color.ios_label)
    private val detail = context.getColor(R.color.ios_detail)
    private val accent = context.getColor(R.color.ios_accent)
    private var press = 0f
    private var animator: ValueAnimator? = null

    init {
        isFocusable = true
        isClickable = true
        // Nothing may lie over a key that enters the PIN.
        filterTouchesWhenObscured = true
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        val target = if (isPressed) 1f else 0f
        if (target == press && animator?.isRunning != true) return
        if (isPressed) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        animator?.cancel()
        animator =
            ValueAnimator.ofFloat(press, target).apply {
                duration = if (isPressed) 60 else 260
                interpolator = if (isPressed) LinearInterpolator() else DecelerateInterpolator()
                addUpdateListener {
                    press = it.animatedValue as Float
                    scaleX = 1f - .06f * press
                    scaleY = scaleX
                    invalidate()
                }
                start()
            }
    }

    override fun setEnabled(enabled: Boolean) {
        if (enabled == isEnabled) return
        super.setEnabled(enabled)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        rim.shader =
            LinearGradient(
                0f,
                0f,
                0f,
                h.toFloat(),
                context.getColor(R.color.ios_glass_rim_top),
                context.getColor(R.color.ios_glass_rim_bottom),
                Shader.TileMode.CLAMP,
            )
        fun sp(value: Float) =
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)
        // A larger font must not push the text out of the key.
        digitText.textSize = min(sp(33f), w * .5f)
        letterText.textSize = min(sp(10f), w * .15f)
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val radius = min(x, y) - density
        when (kind) {
            Kind.DIGIT -> {
                fill.color = ColorUtils.blendARGB(card, cardPressed, press)
                canvas.drawCircle(x, y, radius, fill)
                canvas.drawCircle(x, y, radius - density / 2, rim)
                digitText.color = label
                digitText.alpha = if (isEnabled) 255 else DISABLED_ALPHA
                letterText.color = detail
                letterText.alpha = if (isEnabled) 255 else DISABLED_ALPHA
                // Keys without letters keep the digit where the others have it, like on iOS.
                val shift = if (digit == "0") 0f else height * .075f
                val base = y - (digitText.ascent() + digitText.descent()) / 2 - shift
                canvas.drawText(digit, x, base, digitText)
                canvas.drawText(letters, x, base + height * .2f, letterText)
            }
            Kind.DELETE -> {
                fill.color = cardPressed
                fill.alpha = (fill.alpha * press).toInt()
                canvas.drawCircle(x, y, radius, fill)
                drawDelete(canvas, x, y)
            }
            Kind.SUBMIT -> {
                fill.color = if (isEnabled) accent else card
                fill.alpha = if (isEnabled) 255 - (50 * press).toInt() else fill.alpha
                canvas.drawCircle(x, y, radius, fill)
                if (!isEnabled) canvas.drawCircle(x, y, radius - density / 2, rim)
                symbol.color = if (isEnabled) context.getColor(R.color.ios_thumb) else label
                symbol.alpha = if (isEnabled) 255 else DISABLED_ALPHA
                symbol.strokeWidth = 2.8f * density
                val r = 10 * density
                path.rewind()
                path.moveTo(x - r, y)
                path.lineTo(x + r, y)
                path.moveTo(x + r * .2f, y - r * .8f)
                path.lineTo(x + r, y)
                path.lineTo(x + r * .2f, y + r * .8f)
                canvas.drawPath(path, symbol)
            }
        }
    }

    private fun drawDelete(canvas: Canvas, x: Float, y: Float) {
        val d = density
        symbol.color = label
        symbol.alpha = if (isEnabled) 255 else DISABLED_ALPHA
        symbol.strokeWidth = 2 * d
        path.rewind()
        path.moveTo(x - 14 * d, y)
        path.lineTo(x - 6.5f * d, y - 8.5f * d)
        path.lineTo(x + 10 * d, y - 8.5f * d)
        path.quadTo(x + 13 * d, y - 8.5f * d, x + 13 * d, y - 5.5f * d)
        path.lineTo(x + 13 * d, y + 5.5f * d)
        path.quadTo(x + 13 * d, y + 8.5f * d, x + 10 * d, y + 8.5f * d)
        path.lineTo(x - 6.5f * d, y + 8.5f * d)
        path.close()
        path.moveTo(x - .5f * d, y - 3.5f * d)
        path.lineTo(x + 6.5f * d, y + 3.5f * d)
        path.moveTo(x + 6.5f * d, y - 3.5f * d)
        path.lineTo(x - .5f * d, y + 3.5f * d)
        canvas.drawPath(path, symbol)
    }

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        // Screen readers activate a key when the finger is lifted, like on a keyboard.
        info.isTextEntryKey = kind == Kind.DIGIT
    }

    private companion object {
        const val DISABLED_ALPHA = 80
    }
}
