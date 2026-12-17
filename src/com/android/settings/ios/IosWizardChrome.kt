/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
import android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.fragment.app.FragmentActivity
import androidx.recyclerview.widget.RecyclerView
import com.android.internal.widget.LockPatternUtils
import com.android.settings.R
import com.android.settings.password.ChooseLockSettingsHelper
import com.android.settings.password.SetupChooseLockGeneric
import com.android.settings.password.SetupSkipDialog
import com.google.android.material.button.MaterialButton
import com.google.android.setupcompat.template.FooterBarMixin
import com.google.android.setupcompat.view.StatusBarBackgroundLayout
import com.google.android.setupdesign.GlifLayout
import com.google.android.setupdesign.R as SudR

/**
 * The look of the pages while the phone is set up. The setup wizard of HenshinOS shows its own
 * pages before and after them, so they get the same sky, the same bar with the mark, and the same
 * buttons. What they do stays with Android.
 */
internal class IosWizardStyle(activity: Activity, layout: GlifLayout) :
    IosSetupChrome.Style(activity, layout) {
    private val colors = IosWizardColors(activity)
    private val content = activity.requireViewById<ViewGroup>(android.R.id.content)
    private val sky = IosWizardSky(activity, colors)
    private val mark = IosWizardMark(activity, colors)
    private val skip = Button(activity)
    private val rows = IosWizardRows(activity, colors)
    private val primaryText = ColorStateList.valueOf(Color.WHITE)
    private val secondaryText = ColorStateList.valueOf(colors.ink)
    private val accentText = ColorStateList.valueOf(colors.accent)
    private var top = -1

    override fun attach() {
        val window = activity.window
        window.setBackgroundDrawable(ColorDrawable(colors.ground))
        window.isNavigationBarContrastEnforced = false
        val light = APPEARANCE_LIGHT_STATUS_BARS or APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (colors.isNight) 0 else light, light)
        content.addView(sky, 0, FrameLayout.LayoutParams(MATCH, MATCH))
        content.addView(
            mark,
            FrameLayout.LayoutParams(
                px(MARK_WIDTH_DP),
                px(MARK_HEIGHT_DP),
                Gravity.TOP or Gravity.CENTER_HORIZONTAL,
            ),
        )
        addSkip()
        val step = stepOf(activity)
        mark.fill(reached, step)
        reached = step
        fonts(layout)
        super.attach()
    }

    override fun onViewDetachedFromWindow(view: View) {
        super.onViewDetachedFromWindow(view)
        // Not while the window goes through its views.
        content.post { for (it in listOf(sky, mark, skip)) content.removeView(it) }
    }

    override fun apply() {
        place()
        activity.window.apply { if (statusBarColor != 0) statusBarColor = Color.TRANSPARENT }
        var parent = layout.parent as? View
        while (parent != null && parent !== content) {
            clear(parent)
            parent = parent.parent as? View
        }
        clear(layout)
        for (id in IosSetupChrome.CONTAINERS) layout.findViewById<View>(id)?.let(::clear)
        removeProtections()
        // Not through the mixin, which takes the color of the partner during the setup.
        (layout.findViewById<View>(SudR.id.suc_layout_status) as? StatusBarBackgroundLayout)?.let {
            if ((it.statusBarBackground as? ColorDrawable)?.color != Color.TRANSPARENT) {
                it.statusBarBackground = ColorDrawable(Color.TRANSPARENT)
            }
        }
        body()
        header()
        requirements()
        back()
        footer()
        for (id in LINKS) (layout.findViewById<View>(id) as? Button)?.let(::link)
        layout.findViewById<View>(R.id.screen_lock_options)?.let { margin(it, 0) }
    }

    /** The views around the page do not know where the status bar ends. */
    private fun place() {
        val insets =
            content.rootWindowInsets?.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            ) ?: return
        sky.horizon = insets.top + BAR_DP * density
        if (top == insets.top) return
        top = insets.top
        for ((view, gap) in listOf(mark to MARK_TOP_DP, skip to BACK_TOP_DP)) {
            view.layoutParams =
                (view.layoutParams as FrameLayout.LayoutParams).apply { topMargin = top + px(gap) }
        }
    }

    private fun clear(view: View) {
        if (view.background != null) view.background = null
    }

    /** What scrolls begins below the bar, and fades out at both ends. */
    private fun body() {
        val container = layout.findViewById<ViewGroup>(SudR.id.sud_layout_container) ?: return
        if (!container.clipChildren) container.clipChildren = true
        val body = container.getChildAt(0) ?: return
        (body.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            if (it.topMargin != px(BAR_DP)) {
                it.topMargin = px(BAR_DP)
                body.layoutParams = it
            }
        }
        val list = layout.findViewById<View>(SudR.id.sud_recycler_view) as? RecyclerView
        val scroller = list ?: layout.findViewById<View>(SudR.id.sud_scroll_view) ?: return
        if (!scroller.isVerticalFadingEdgeEnabled) {
            scroller.isVerticalFadingEdgeEnabled = true
            scroller.setFadingEdgeLength(px(FADE_DP))
            scroller.defaultFocusHighlightEnabled = false
        }
        (scroller as ViewGroup).let { if (!it.clipToPadding) it.clipToPadding = true }
        if (scroller.paddingTop != 0) {
            scroller.setPadding(scroller.paddingLeft, 0, scroller.paddingRight, 0)
        }
        // SetupDesign lets lists reach below the bars, with a padding that makes up for it.
        (scroller.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            if (scroller !== body && (it.topMargin != 0 || it.bottomMargin != 0)) {
                it.topMargin = 0
                it.bottomMargin = 0
                scroller.layoutParams = it
            }
        }
        list?.let(rows::attach)
    }

    private fun header() {
        show(layout.findViewById(SudR.id.sud_layout_icon_container), false)
        (layout.findViewById<View>(SudR.id.sud_layout_header))?.let {
            val below = if (layout.findViewById<View>(SudR.id.sud_recycler_view) != null) 18 else 0
            if (it.paddingTop != 0 || it.paddingBottom != px(below)) {
                it.setPadding(it.paddingLeft, 0, it.paddingRight, px(below))
            }
        }
        layout.headerTextView?.let {
            text(it, colors.ink, TITLE_SP)
            margin(it, TITLE_TOP_DP)
            if (it.tag != TITLE_FONT) {
                it.tag = TITLE_FONT
                it.typeface = Typeface.create("roboto-flex", Typeface.NORMAL)
                it.fontVariationSettings = TITLE_FONT
                it.setLineSpacing(0f, 1f)
            }
        }
        for (id in IosSetupChrome.DESCRIPTIONS) {
            (layout.findViewById<View>(id) as? TextView)?.let {
                text(it, colors.soft, TEXT_SP)
                margin(it, TEXT_TOP_DP)
                if (it.typeface !== BODY) it.typeface = BODY
            }
        }
    }

    /** The pages bring the font of Google for what is below the title. */
    private fun fonts(view: View) {
        when (view) {
            is Button,
            is EditText -> Unit
            is TextView -> view.typeface = if (view.typeface?.isBold == true) MEDIUM else BODY
            is ViewGroup -> for (index in 0 until view.childCount) fonts(view.getChildAt(index))
        }
    }

    /** What a new PIN or password needs is in a list of its own below the title. */
    private fun requirements() {
        val view = layout.findViewById<TextView>(R.id.description_text) ?: return
        text(view, colors.soft, TEXT_SP)
        if (view.typeface !== BODY) view.typeface = BODY
        (view.parent as? View)?.let { margin(it, TEXT_TOP_DP) }
    }

    private fun text(view: TextView, color: Int, sp: Float) {
        if (view.currentTextColor != color) view.setTextColor(color)
        if (view.gravity != Gravity.START) view.gravity = Gravity.START
        view.textAlignment = View.TEXT_ALIGNMENT_GRAVITY
        val px =
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                sp,
                activity.resources.displayMetrics,
            )
        if (view.textSize != px) view.setTextSize(TypedValue.COMPLEX_UNIT_PX, px)
    }

    private fun margin(view: View, top: Int) {
        val params = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (params.topMargin == px(top) && params.bottomMargin == 0) return
        params.topMargin = px(top)
        params.bottomMargin = 0
        view.layoutParams = params
    }

    private fun back() {
        val button = layout.findViewById<Button>(SudR.id.sud_floating_back_button) ?: return
        if (button.getTag(R.id.ios_setup_chrome) != null) return
        button.setTag(R.id.ios_setup_chrome, true)
        (button as? MaterialButton)?.icon = null
        button.setCompoundDrawables(null, null, null, null)
        button.backgroundTintList = null
        button.foreground = null
        button.stateListAnimator = null
        val oval =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(this@IosWizardStyle.colors.card)
                setStroke(px(1).coerceAtLeast(1), this@IosWizardStyle.colors.line)
            }
        val arrow = activity.getDrawable(R.drawable.ios_wizard_back)!!.mutate()
        arrow.setTint(colors.ink)
        val face =
            LayerDrawable(arrayOf(oval, arrow)).apply {
                setLayerSize(1, px(ARROW_DP), px(ARROW_DP))
                setLayerGravity(1, Gravity.CENTER)
            }
        button.background = RippleDrawable(ripple(colors), face, null)
        button.setPadding(0, 0, 0, 0)
        button.minimumWidth = 0
        button.minimumHeight = 0
        button.minWidth = 0
        button.minHeight = 0
        button.layoutParams =
            button.layoutParams.apply {
                width = px(BACK_DP)
                height = px(BACK_DP)
            }
        val container =
            layout.findViewById<View>(SudR.id.sud_layout_floating_back_button_container) ?: return
        container.setPadding(0, 0, 0, 0)
        (container.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            it.marginStart = px(BACK_START_DP)
            it.topMargin = px(BACK_TOP_DP)
            container.layoutParams = it
        }
    }

    private fun footer() {
        val mixin = layout.getMixin(FooterBarMixin::class.java)
        val bar = mixin?.buttonContainer
        val second = mixin?.secondaryButtonView
        val keypad = layout.findViewById<View>(R.id.ios_passcode_keypad)
        if (keypad?.visibility == View.VISIBLE) {
            // The keypad has keys for both buttons, but none to go on without a PIN.
            (bar?.parent as? ViewGroup)?.removeView(bar)
            show(
                skip,
                second?.visibility == View.VISIBLE &&
                    second.text.toString() == activity.getString(R.string.skip_label),
            )
            return
        }
        show(skip, canSkipPicker)
        if (bar == null) return
        // SetupDesign colors the bar after each layout. Without a background to color it sets a new
        // one, which asks for the next layout, and so on for as long as the page is there.
        val background = bar.background as? ColorDrawable
        if (background == null) bar.background = ColorDrawable(Color.TRANSPARENT)
        else if (background.color != Color.TRANSPARENT) background.color = Color.TRANSPARENT
        if (bar.paddingLeft != px(SIDE_DP) || bar.paddingRight != px(SIDE_DP)) {
            bar.setPadding(px(SIDE_DP), bar.paddingTop, px(SIDE_DP), bar.paddingBottom)
        }
        mixin.primaryButtonView?.let { capsule(it, true) }
        second?.let { capsule(it, false) }
    }

    private fun capsule(button: Button, isMain: Boolean) {
        val text = if (isMain) primaryText else secondaryText
        if (button.textColors !== text) button.setTextColor(text)
        val alpha = if (button.isEnabled) 1f else OFF_ALPHA
        if (button.alpha != alpha) button.alpha = alpha
        if (button.getTag(R.id.ios_setup_chrome) == isMain) return
        button.setTag(R.id.ios_setup_chrome, isMain)
        button.backgroundTintList = null
        button.stateListAnimator = null
        button.elevation = 0f
        val plain = if (isMain) null else colors
        button.background =
            RippleDrawable(
                ColorStateList.valueOf(if (isMain) 0x33FFFFFF else colors.line),
                IosWizardCapsule(density, plain),
                IosWizardCapsule(density, plain),
            )
        button.isAllCaps = false
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, BUTTON_SP)
        button.typeface = Typeface.create("roboto-flex", Typeface.NORMAL)
        button.fontVariationSettings = BUTTON_FONT
        (button as? MaterialButton)?.iconTint = text
    }

    private fun link(button: Button) {
        if (button.textColors !== accentText) button.setTextColor(accentText)
        if (button.getTag(R.id.ios_setup_chrome) != null) return
        button.setTag(R.id.ios_setup_chrome, true)
        button.backgroundTintList = null
        button.stateListAnimator = null
        button.background = null
        button.isAllCaps = false
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, LINK_SP)
        button.typeface = MEDIUM
        button.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        button.setPadding(0, 0, 0, 0)
    }

    /** A text at the end of the bar, for the pages that have no room for a button below. */
    private fun addSkip() {
        skip.setText(R.string.skip_label)
        skip.setTextColor(accentText)
        skip.setTextSize(TypedValue.COMPLEX_UNIT_SP, LINK_SP)
        skip.typeface = MEDIUM
        skip.isAllCaps = false
        skip.stateListAnimator = null
        skip.background =
            RippleDrawable(
                ripple(colors),
                null,
                GradientDrawable().apply {
                    cornerRadius = BACK_DP * density / 2
                    setColor(Color.WHITE)
                },
            )
        skip.minWidth = px(BACK_DP)
        skip.minimumWidth = px(BACK_DP)
        skip.setPadding(px(12), 0, px(12), 0)
        skip.visibility = View.GONE
        skip.setOnClickListener { skip() }
        content.addView(
            skip,
            FrameLayout.LayoutParams(WRAP, px(BACK_DP), Gravity.TOP or Gravity.END).apply {
                marginEnd = px(8)
            },
        )
    }

    /**
     * The choice of a screen lock has a row for this, but not on the way to a fingerprint or a
     * face.
     */
    private val canSkipPicker =
        activity is SetupChooseLockGeneric &&
            activity is FragmentActivity &&
            BIOMETRICS.any { activity.intent.getBooleanExtra(it, false) } &&
            !activity.resources.getBoolean(R.bool.config_hide_skip_security_options_in_suw)

    private fun skip() {
        if (!canSkipPicker) {
            // Android asks whether this is meant.
            layout.getMixin(FooterBarMixin::class.java)?.secondaryButtonView?.performClick()
            return
        }
        val intent = activity.intent
        SetupSkipDialog.newInstance(
                LockPatternUtils.CREDENTIAL_TYPE_PIN,
                intent.getBooleanExtra(SetupSkipDialog.EXTRA_FRP_SUPPORTED, false),
                intent.getBooleanExtra(ChooseLockSettingsHelper.EXTRA_KEY_FOR_FINGERPRINT, false),
                intent.getBooleanExtra(ChooseLockSettingsHelper.EXTRA_KEY_FOR_FACE, false),
                intent.getBooleanExtra(ChooseLockSettingsHelper.EXTRA_KEY_FOR_BIOMETRICS, false),
                /* isSuw= */ true,
                /* isExpressiveStyle= */ true,
            )
            .show((activity as FragmentActivity).supportFragmentManager)
    }

    companion object {
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        /** What the ring of the page before showed: the Wi-Fi page of the setup wizard. */
        private var reached = .22f

        /** Others, such as the accessibility settings, have more on them than this can style. */
        fun knows(activity: Activity, layout: GlifLayout): Boolean {
            val name = activity.javaClass.name
            return "Fingerprint" in name ||
                "Face" in name ||
                "ChooseLock" in name ||
                "Redaction" in name ||
                layout.findViewById<View>(R.id.ios_passcode_keypad) != null
        }

        private fun stepOf(activity: Activity): Float {
            val name = activity.javaClass.name
            return when {
                "ChooseLockGeneric" in name -> .28f
                "ChooseLock" in name || "ConfirmLock" in name -> .33f
                "Introduction" in name -> .38f
                "FindSensor" in name || "Education" in name -> .43f
                "Enrolling" in name -> .48f
                "Finish" in name -> .53f
                "Redaction" in name -> .57f
                else -> reached
            }
        }

        internal fun ripple(colors: IosWizardColors) =
            ColorStateList.valueOf(ColorUtils.setAlphaComponent(colors.accent, 46))

        private val LINKS =
            intArrayOf(
                R.id.cancelButton,
                R.id.forgotButton,
                R.id.screen_lock_options,
                R.id.accessibility_button,
                R.id.accessibility_button_expressive,
            )
        private val BIOMETRICS =
            listOf(
                ChooseLockSettingsHelper.EXTRA_KEY_FOR_FINGERPRINT,
                ChooseLockSettingsHelper.EXTRA_KEY_FOR_FACE,
                ChooseLockSettingsHelper.EXTRA_KEY_FOR_BIOMETRICS,
            )
        private val BODY: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        private val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        private const val TITLE_FONT = "'wght' 640, 'wdth' 116"
        private const val BUTTON_FONT = "'wght' 640, 'wdth' 108"
        private const val TITLE_SP = 29f
        private const val TEXT_SP = 15.5f
        private const val BUTTON_SP = 17f
        private const val LINK_SP = 16f
        private const val TITLE_TOP_DP = 20
        private const val TEXT_TOP_DP = 6
        private const val BAR_DP = 74
        private const val SIDE_DP = 20
        private const val MARK_WIDTH_DP = 92
        private const val MARK_HEIGHT_DP = 51
        private const val MARK_TOP_DP = 8
        private const val BACK_DP = 48
        private const val BACK_TOP_DP = 8
        private const val BACK_START_DP = 16
        private const val ARROW_DP = 24
        private const val FADE_DP = 20
        private const val OFF_ALPHA = .42f
    }
}

/** The buttons of the setup: a blue capsule with a lit rim, or with [plain] only an outline. */
private class IosWizardCapsule(density: Float, private val plain: IosWizardColors?) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (plain == null) 1.2f * density else density
        }
    private val limit = 30 * density
    private val box = RectF()

    override fun onBoundsChange(bounds: android.graphics.Rect) {
        if (plain != null) {
            fill.color = plain.card
            rim.color = plain.line
            return
        }
        val left = bounds.left.toFloat()
        val top = bounds.top.toFloat()
        val bottom = bounds.bottom.toFloat()
        fill.shader =
            LinearGradient(
                left,
                bottom,
                bounds.right.toFloat(),
                top,
                intArrayOf(0xFF1450B4.toInt(), 0xFF1F69DC.toInt(), 0xFF2E7FEF.toInt()),
                floatArrayOf(0f, .55f, 1f),
                Shader.TileMode.CLAMP,
            )
        rim.shader =
            LinearGradient(
                0f,
                top,
                0f,
                bottom,
                intArrayOf(0xB3D5E8FF.toInt(), 0x1FFFFFFF, 0x00FFFFFF),
                floatArrayOf(0f, .4f, 1f),
                Shader.TileMode.CLAMP,
            )
    }

    override fun draw(canvas: Canvas) {
        box.set(bounds)
        val radius = minOf(box.height() / 2, limit)
        canvas.drawRoundRect(box, radius, radius, fill)
        val half = rim.strokeWidth / 2
        box.inset(half, half)
        canvas.drawRoundRect(box, radius - half, radius - half, rim)
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Puts the rows of a list on one card, like those on the other pages of the setup. */
private class IosWizardRows(private val context: Context, private val colors: IosWizardColors) :
    RecyclerView.ItemDecoration() {
    private val density = context.resources.displayMetrics.density
    private val side = (SIDE_DP * density).toInt()
    private val radius = RADIUS_DP * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var list: RecyclerView? = null

    /** The adapter sets its own background again whenever it binds a row. */
    fun attach(view: RecyclerView) {
        if (list !== view) {
            list = view
            view.addItemDecoration(this)
            view.itemAnimator = null
        }
        val rows = rows(view)
        rows.forEachIndexed { index, row ->
            val kind = (if (index == 0) 1 else 0) or (if (index == rows.lastIndex) 2 else 0)
            val old = row.background
            if (old is RowBackground && old.kind == kind) return@forEachIndexed
            val paddings =
                row.run { intArrayOf(paddingLeft, paddingTop, paddingRight, paddingBottom) }
            row.background = RowBackground(kind, (side - row.left).coerceAtLeast(0))
            paddings.let { row.setPadding(it[0], it[1], it[2], it[3]) }
            row.minimumHeight = (ROW_DP * density).toInt()
            // Adapters clip to the background, but one that is only a ripple has no outline.
            row.clipToOutline = false
            (row as? LinearLayout)?.gravity = Gravity.CENTER_VERTICAL
            for (id in TITLES) row.findViewById<TextView>(id)?.let { text(it, colors.ink) }
            for (id in SUMMARIES) row.findViewById<TextView>(id)?.let { text(it, colors.soft) }
            row.findViewById<CompoundButton>(SudR.id.sud_items_radio_button)?.buttonTintList =
                ColorStateList.valueOf(colors.accent)
            row.findViewById<ImageView>(android.R.id.icon)?.let {
                it.imageTintList = ColorStateList.valueOf(colors.accent)
            }
        }
    }

    private fun text(view: TextView, color: Int) {
        view.setTextColor(color)
        view.typeface = FONT
    }

    /** All but the title of the page and the text below it, which is empty on some pages. */
    private fun rows(view: RecyclerView): List<View> =
        (0 until view.childCount)
            .map(view::getChildAt)
            .filter {
                val text = it.findViewById<TextView>(R.id.biometric_header_description)
                if (text != null && text.text.isEmpty()) text.visibility = View.GONE
                text == null && it.findViewById<View>(SudR.id.sud_layout_header) == null
            }
            .sortedBy { it.top }

    private inner class RowBackground(val kind: Int, inset: Int) :
        RippleDrawable(
            IosWizardStyle.ripple(colors),
            null,
            InsetDrawable(
                GradientDrawable().apply {
                    val top = if (kind and 1 != 0) radius else 0f
                    val bottom = if (kind and 2 != 0) radius else 0f
                    cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
                    setColor(Color.WHITE)
                },
                inset,
                0,
                inset,
                0,
            ),
        )

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val rows = rows(parent)
        if (rows.isEmpty()) return
        box.set(
            side.toFloat(),
            rows.first().y,
            (parent.width - side).toFloat(),
            rows.last().run { y + height },
        )
        paint.style = Paint.Style.FILL
        paint.color = colors.card
        canvas.drawRoundRect(box, radius, radius, paint)
        paint.color = colors.line
        val edge = side + TEXT_DP * density
        for (row in rows.drop(1)) {
            canvas.drawRect(edge, row.y, parent.width - edge, row.y + density, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = density
        box.inset(density / 2, density / 2)
        canvas.drawRoundRect(box, radius, radius, paint)
    }

    private companion object {
        val FONT: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        val TITLES = intArrayOf(android.R.id.title, SudR.id.sud_items_title)
        val SUMMARIES = intArrayOf(android.R.id.summary, SudR.id.sud_items_summary)
        const val SIDE_DP = 20
        const val RADIUS_DP = 28
        const val TEXT_DP = 20
        const val ROW_DP = 60
    }
}
