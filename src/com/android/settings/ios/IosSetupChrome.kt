/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.Activity
import android.app.Application
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.insets.ProtectionLayout
import com.android.settings.R
import com.google.android.material.button.MaterialButton
import com.google.android.setupcompat.template.FooterBarMixin
import com.google.android.setupcompat.template.StatusBarMixin
import com.google.android.setupdesign.GlifLayout
import com.google.android.setupdesign.R as SudR

/**
 * The look of the pages that Android builds with SetupDesign: screen lock, fingerprint, face and
 * reset. They take their colors and shapes from the wallpaper and from a partner overlay, some of
 * it after inflation, so a theme alone cannot change them.
 *
 * In the setup wizard the pages continue the ones before them instead, see [IosWizardStyle].
 */
class IosSetupChrome : Application.ActivityLifecycleCallbacks {

    /** Comes before the fragments start, so that a dialog that returns has the look as well. */
    override fun onActivityStarted(activity: Activity) {
        if (!IosPages.isSetupEnabled(activity)) return
        val layout = activity.window.decorView.findGlifLayout() ?: return
        if (IosPages.isWizard(activity) && !IosWizardStyle.knows(activity, layout)) return
        activity.theme.applyStyle(R.style.ThemeOverlay_Ios_SetupDialogs, /* force= */ true)
    }

    override fun onActivityResumed(activity: Activity) {
        if (!IosPages.isSetupEnabled(activity)) return
        val layout = activity.window.decorView.findGlifLayout() ?: return
        if (layout.getTag(R.id.ios_setup_chrome) != null) return
        val isWizard = IosPages.isWizard(activity)
        if (isWizard && !IosWizardStyle.knows(activity, layout)) return
        // On the first start there is no layout yet where a fragment brings it.
        activity.theme.applyStyle(R.style.ThemeOverlay_Ios_SetupDialogs, /* force= */ true)
        val style = if (isWizard) IosWizardStyle(activity, layout) else PlainStyle(activity, layout)
        layout.setTag(R.id.ios_setup_chrome, style)
        style.attach()
    }

    private fun View.findGlifLayout(): GlifLayout? =
        when (this) {
            is GlifLayout -> this
            is ViewGroup ->
                (0 until childCount).firstNotNullOfOrNull { getChildAt(it).findGlifLayout() }
            else -> null
        }

    /** Keeps the look of a page while SetupCompat works against it. */
    internal abstract class Style(val activity: Activity, val layout: GlifLayout) :
        ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        val density = activity.resources.displayMetrics.density
        val content: ViewGroup = activity.requireViewById(android.R.id.content)

        /** A text at the top, for the pages that have no room for a button below. */
        val skip = Button(activity)

        /** A sensor in the display is where the buttons are, and has to stay free. */
        val hasSensorInDisplay: Boolean
            get() = layout.findViewById<View>(R.id.udfps_animation_view) != null

        fun px(dp: Int) = (dp * density).toInt()

        open fun attach() {
            layout.addOnAttachStateChangeListener(this)
            layout.viewTreeObserver.addOnPreDrawListener(this)
            apply()
        }

        override fun onViewAttachedToWindow(view: View) = Unit

        override fun onViewDetachedFromWindow(view: View) {
            layout.viewTreeObserver.removeOnPreDrawListener(this)
            layout.removeOnAttachStateChangeListener(this)
            layout.setTag(R.id.ios_setup_chrome, null)
            // Not while the window goes through its views.
            content.post { content.removeView(skip) }
        }

        /** SetupCompat sets colors again when a button changes, so this looks before each frame. */
        override fun onPreDraw(): Boolean {
            apply()
            return true
        }

        abstract fun apply()

        fun addSkip(color: Int) {
            skip.setText(R.string.skip_label)
            skip.setTextColor(color)
            skip.setTextSize(TypedValue.COMPLEX_UNIT_SP, SKIP_SP)
            skip.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            skip.isAllCaps = false
            skip.stateListAnimator = null
            skip.background =
                RippleDrawable(
                    ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 46)),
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
            val params =
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    px(BACK_DP),
                    Gravity.TOP or Gravity.END,
                )
            params.marginEnd = px(8)
            content.addView(skip, params)
        }

        /** The button of Android does the work, and asks whether this is meant. */
        open fun skip() {
            layout.getMixin(FooterBarMixin::class.java)?.secondaryButtonView?.performClick()
        }

        /** The views around the page do not know where the status bar ends. */
        fun below(view: View, gap: Int) {
            val top =
                content.rootWindowInsets
                    ?.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    ?.top ?: return
            val params = view.layoutParams as? FrameLayout.LayoutParams ?: return
            if (params.topMargin == top + px(gap)) return
            params.topMargin = top + px(gap)
            view.layoutParams = params
        }

        /**
         * Takes the bar with the buttons away. Hiding it is not enough: SetupCompat shows it again
         * whenever a button changes, which moves the page for a frame.
         */
        fun removeFooter() {
            val bar = layout.getMixin(FooterBarMixin::class.java)?.buttonContainer
            (bar?.parent as? ViewGroup)?.removeView(bar)
        }

        val canSkip: Boolean
            get() =
                layout.getMixin(FooterBarMixin::class.java)?.secondaryButtonView?.visibility ==
                    View.VISIBLE

        /** Only once: the layout asks for the insets again each time, and so for another frame. */
        fun removeProtections() {
            val view =
                layout.findViewById<View>(SudR.id.sud_layout_protection) as? ProtectionLayout
                    ?: return
            if (view.getTag(R.id.ios_setup_chrome) != null) return
            view.setTag(R.id.ios_setup_chrome, true)
            view.setProtections(emptyList())
        }

        fun show(view: View?, isShown: Boolean) {
            val wanted = if (isShown) View.VISIBLE else View.GONE
            if (view != null && view.visibility != wanted) view.visibility = wanted
        }
    }

    private class PlainStyle(activity: Activity, layout: GlifLayout) : Style(activity, layout) {
        private val label = activity.getColor(R.color.ios_label)
        private val detail = activity.getColor(R.color.ios_detail)
        private val page = activity.getColor(R.color.ios_bg)
        private val primaryText = activity.getColorStateList(R.color.ios_alert_button_primary_text)
        private val secondaryText = activity.getColorStateList(R.color.ios_alert_button_text)
        private val symbol = tile()
        private val accentText = ColorStateList.valueOf(activity.getColor(R.color.ios_accent))

        override fun attach() {
            activity.window.setBackgroundDrawable(ColorDrawable(page))
            if (hasSensorInDisplay) addSkip(activity.getColor(R.color.ios_accent))
            super.attach()
        }

        override fun apply() {
            plain(layout)
            for (id in CONTAINERS) layout.findViewById<View>(id)?.let(::plain)
            // Long pages scroll below the status bar otherwise.
            (layout.findViewById<View>(SudR.id.sud_layout_container) as? ViewGroup)?.let {
                if (!it.clipChildren) it.clipChildren = true
            }
            (layout.findViewById<View>(SudR.id.sud_scroll_view) as? ViewGroup)?.let {
                if (!it.clipToPadding) it.clipToPadding = true
                // The focus of a keyboard would tint the whole page.
                it.defaultFocusHighlightEnabled = false
            }
            removeProtections()
            layout.getMixin(StatusBarMixin::class.java)?.let {
                if ((it.statusBarBackground as? ColorDrawable)?.color != page) {
                    it.statusBarBackground = ColorDrawable(page)
                }
            }
            val isPasscode =
                layout.findViewById<View>(R.id.ios_passcode_keypad)?.visibility == View.VISIBLE
            // The camera needs the room as well, and is close to the lens then.
            header(isPasscode || layout.findViewById<View>(R.id.progress_view) != null)
            back()
            footer(isPasscode)
            for (id in LINKS) (layout.findViewById<View>(id) as? Button)?.let(::link)
        }

        private fun plain(view: View) {
            if ((view.background as? ColorDrawable)?.color != page) {
                view.background = ColorDrawable(page)
            }
        }

        private fun header(isCompact: Boolean) {
            layout.headerTextView?.let {
                text(it, label, TITLE_SP, isBold = true)
                margin(it, top = if (isCompact) 8 else 14)
            }
            for (id in DESCRIPTIONS) {
                (layout.findViewById<View>(id) as? TextView)?.let {
                    text(it, detail, TEXT_SP, isBold = false)
                }
            }
            val icon = layout.findViewById<ImageView>(SudR.id.sud_layout_icon) ?: return
            val container = layout.findViewById<View>(SudR.id.sud_layout_icon_container) ?: return
            show(layout.findViewById(SudR.id.sud_layout_animation_icon), false)
            // The dots and the keypad need the room, and say enough.
            show(icon, !isCompact)
            container.visibility = if (isCompact) View.INVISIBLE else View.VISIBLE
            val height = if (isCompact) px(BACK_DP) else ViewGroup.LayoutParams.WRAP_CONTENT
            if (container.layoutParams.height != height) {
                container.layoutParams = container.layoutParams.apply { this.height = height }
            }
            if (icon.drawable !== symbol) {
                icon.imageTintList = null
                icon.colorFilter = null
                icon.setImageDrawable(symbol)
            }
            if (icon.layoutParams.width != px(TILE_DP)) {
                icon.layoutParams =
                    icon.layoutParams.apply {
                        width = px(TILE_DP)
                        this.height = px(TILE_DP)
                    }
                icon.setPadding(0, 0, 0, 0)
            }
        }

        /** The symbol of the page in white on a tile, like the first card of a page in Settings. */
        private fun tile(): Drawable {
            val name = activity.javaClass.simpleName
            val (glyph, color) =
                when {
                    "Fingerprint" in name -> R.drawable.ios_glyph_touchid to R.color.ios_icon_pink
                    "Face" in name -> R.drawable.ios_glyph_face to R.color.ios_icon_green
                    "Redaction" in name -> R.drawable.ios_glyph_bell to R.color.ios_icon_red
                    "Reset" in name -> R.drawable.ios_glyph_reset to R.color.ios_icon_gray
                    else -> R.drawable.ios_glyph_lock to R.color.ios_icon_blue
                }
            // Fixed colors instead of tints: the page clears the tint of this icon again and again.
            val background =
                GradientDrawable().apply {
                    setColor(activity.getColor(color))
                    cornerRadius = TILE_RADIUS_DP * density
                }
            val symbol = activity.getDrawable(glyph)!!.mutate()
            symbol.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
            return LayerDrawable(arrayOf(background, symbol)).apply {
                setLayerSize(0, px(TILE_DP), px(TILE_DP))
                setLayerSize(1, px(GLYPH_DP), px(GLYPH_DP))
                setLayerGravity(1, Gravity.CENTER)
            }
        }

        private fun text(view: TextView, color: Int, size: Float, isBold: Boolean) {
            if (view.currentTextColor != color) view.setTextColor(color)
            if (view.gravity != Gravity.CENTER_HORIZONTAL) view.gravity = Gravity.CENTER_HORIZONTAL
            view.textAlignment = View.TEXT_ALIGNMENT_CENTER
            val px =
                TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP,
                    size,
                    activity.resources.displayMetrics,
                )
            if (view.textSize != px) view.setTextSize(TypedValue.COMPLEX_UNIT_PX, px)
            val wanted = if (isBold) BOLD else REGULAR
            if (view.typeface !== wanted) view.typeface = wanted
        }

        private fun margin(view: View, top: Int) {
            val params = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
            if (params.topMargin == px(top)) return
            params.topMargin = px(top)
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
            button.background =
                activity.getDrawable(
                    com.android.settingslib.collapsingtoolbar.R.drawable
                        .settingslib_expressive_icon_back
                )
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
            (layout.findViewById<View>(SudR.id.sud_layout_floating_back_button_container))?.let {
                it.setPadding(0, 0, 0, 0)
                (it.layoutParams as? ViewGroup.MarginLayoutParams)?.let { params ->
                    params.marginStart = px(EDGE_DP)
                    params.topMargin = px(4)
                    it.layoutParams = params
                }
            }
        }

        private fun footer(isPasscode: Boolean) {
            val mixin = layout.getMixin(FooterBarMixin::class.java) ?: return
            val bar = mixin.buttonContainer ?: return
            // The keypad has keys for both buttons.
            if (isPasscode) {
                removeFooter()
                return
            }
            if (hasSensorInDisplay) {
                removeFooter()
                below(skip, 4)
                show(skip, canSkip)
                return
            }
            plain(bar)
            mixin.primaryButtonView?.let {
                capsule(it, R.drawable.ios_alert_button_primary, primaryText)
            }
            mixin.secondaryButtonView?.let {
                capsule(it, R.drawable.ios_alert_button, secondaryText)
            }
        }

        private fun capsule(button: Button, background: Int, colors: ColorStateList) {
            if (button.textColors !== colors) button.setTextColor(colors)
            if (button.getTag(R.id.ios_setup_chrome) == background) return
            button.setTag(R.id.ios_setup_chrome, background)
            button.backgroundTintList = null
            button.stateListAnimator = null
            button.elevation = 0f
            button.background = activity.getDrawable(background)
            button.isAllCaps = false
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SP)
            button.typeface = MEDIUM
            (button as? MaterialButton)?.iconTint = colors
        }

        private fun link(button: Button) {
            if (button.textColors !== accentText) button.setTextColor(accentText)
            if (button.getTag(R.id.ios_setup_chrome) != null) return
            button.setTag(R.id.ios_setup_chrome, true)
            button.backgroundTintList = null
            button.stateListAnimator = null
            button.background = null
            button.isAllCaps = false
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SP)
            button.typeface = MEDIUM
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit

    internal companion object {
        val CONTAINERS =
            intArrayOf(
                SudR.id.suc_layout_status,
                SudR.id.sud_layout_template_content,
                SudR.id.sud_layout_container,
            )
        val DESCRIPTIONS = intArrayOf(SudR.id.sud_layout_subtitle, SudR.id.sud_layout_description)
        val LINKS =
            intArrayOf(
                R.id.cancelButton,
                R.id.forgotButton,
                R.id.accessibility_button,
                R.id.accessibility_button_expressive,
            )
        val BOLD: Typeface = Typeface.create("variable-title-large-emphasized", Typeface.BOLD)
        val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val REGULAR: Typeface = Typeface.create("variable-body-large", Typeface.NORMAL)
        const val TITLE_SP = 28f
        const val TEXT_SP = 17f
        const val TILE_DP = 60
        const val GLYPH_DP = 40
        const val TILE_RADIUS_DP = 14f
        const val SKIP_SP = 16f
        const val BACK_DP = 48
        const val EDGE_DP = 14
    }
}
