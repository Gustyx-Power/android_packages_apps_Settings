/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.AttributeSet
import android.widget.RadioButton
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.system.ShadePanelsPreferenceController
import com.android.settings.system.ShadePanelsPreferenceController.Companion.isDualShadeEnabled
import com.android.settings.system.ShadePanelsPreferenceController.Companion.setDualShadeEnabled
import lineageos.providers.LineageSettings

/** Two pictures of the phone side by side. The chosen one is in effect at once. */
abstract class IosPairPreference(context: Context, attrs: AttributeSet) :
    Preference(context, attrs) {

    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = notifyChanged()
        }

    init {
        layoutResource = R.layout.ios_appearance_picker
        isSelectable = false
        isPersistent = false
    }

    protected abstract val uri: Uri
    protected abstract val labels: Pair<Int, Int>

    protected abstract fun isSecond(): Boolean

    protected abstract fun choose(second: Boolean)

    internal abstract fun picture(second: Boolean): IosPreviewDrawable

    override fun onAttached() {
        super.onAttached()
        context.contentResolver.registerContentObserver(uri, false, observer)
    }

    override fun onDetached() {
        context.contentResolver.unregisterContentObserver(observer)
        super.onDetached()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val chosen = isSecond()
        for (second in listOf(false, true)) {
            val id = if (second) R.id.ios_theme_dark else R.id.ios_theme_light
            (holder.findViewById(id) as RadioButton).apply {
                setText(if (second) labels.second else labels.first)
                isChecked = chosen == second
                setCompoundDrawablesWithIntrinsicBounds(
                    null,
                    picture(second),
                    null,
                    IosSelectionMark(context, isChecked),
                )
                setOnClickListener { if (isSecond() != second) choose(second) }
            }
        }
    }
}

/** Notifications and quick settings from two sides of the status bar, or in one panel. */
class IosPanelsPreference(context: Context, attrs: AttributeSet) :
    IosPairPreference(context, attrs) {

    override val uri: Uri = Settings.Secure.getUriFor(Settings.Secure.DUAL_SHADE)
    override val labels = R.string.shade_panels_separate_title to R.string.ios_panels_combined

    init {
        isVisible = ShadePanelsPreferenceController.isDualShadeAvailable(context)
    }

    override fun isSecond() = !context.contentResolver.isDualShadeEnabled()

    override fun choose(second: Boolean) {
        context.contentResolver.setDualShadeEnabled(!second)
        callChangeListener(second)
        notifyChanged()
    }

    override fun picture(second: Boolean) = IosPanelsPreview(context, isCombined = second)
}

/** The control center of HenshinOS, or the quick settings of Android. */
class IosControlsPreference(context: Context, attrs: AttributeSet) :
    IosPairPreference(context, attrs) {

    override val uri: Uri = Settings.Secure.getUriFor(STYLE)
    override val labels = R.string.ios_controls_henshin to R.string.ios_controls_android

    init {
        isVisible = ShadePanelsPreferenceController.isDualShadeAvailable(context)
    }

    override fun isSecond() = Settings.Secure.getInt(context.contentResolver, STYLE, 0) != 0

    override fun choose(second: Boolean) {
        Settings.Secure.putInt(context.contentResolver, STYLE, if (second) 1 else 0)
        notifyChanged()
    }

    override fun picture(second: Boolean) = IosControlsPreview(context, isAndroid = second)

    companion object {
        /** SystemUI reads it. */
        const val STYLE = "henshin_controls_style"
    }
}

/** The panels of HenshinOS are of glass or solid. Those of Android have their own colors. */
class IosMaterialPreference(context: Context, attrs: AttributeSet) :
    IosPairPreference(context, attrs) {

    override val uri: Uri = Settings.Secure.getUriFor(MATERIAL)
    override val labels = R.string.ios_glass_title to R.string.ios_material_solid

    private val styleObserver =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = updateVisibility()
        }

    init {
        updateVisibility()
    }

    private fun updateVisibility() {
        isVisible =
            ShadePanelsPreferenceController.isDualShadeAvailable(context) &&
                Settings.Secure.getInt(context.contentResolver, IosControlsPreference.STYLE, 0) == 0
        parent?.isVisible = isVisible
    }

    override fun onAttached() {
        super.onAttached()
        updateVisibility()
        val style = Settings.Secure.getUriFor(IosControlsPreference.STYLE)
        context.contentResolver.registerContentObserver(style, false, styleObserver)
    }

    override fun onDetached() {
        context.contentResolver.unregisterContentObserver(styleObserver)
        super.onDetached()
    }

    override fun isSecond() = Settings.Secure.getInt(context.contentResolver, MATERIAL, 0) != 0

    override fun choose(second: Boolean) {
        Settings.Secure.putInt(context.contentResolver, MATERIAL, if (second) 1 else 0)
        notifyChanged()
    }

    override fun picture(second: Boolean) = IosMaterialPreview(context, isSolid = second)

    private companion object {
        /** SystemUI reads it. */
        const val MATERIAL = "henshin_panel_material"
    }
}

/** The side of the screen, on which the volume appears. */
class IosVolumeSidePreference(context: Context, attrs: AttributeSet) :
    IosPairPreference(context, attrs) {

    override val uri: Uri =
        LineageSettings.Secure.getUriFor(LineageSettings.Secure.VOLUME_PANEL_ON_LEFT)
    override val labels = R.string.ios_volume_left to R.string.ios_volume_right

    override fun isSecond() =
        LineageSettings.Secure.getInt(
            context.contentResolver,
            LineageSettings.Secure.VOLUME_PANEL_ON_LEFT,
            0,
        ) == 0

    override fun choose(second: Boolean) {
        LineageSettings.Secure.putInt(
            context.contentResolver,
            LineageSettings.Secure.VOLUME_PANEL_ON_LEFT,
            if (second) 0 else 1,
        )
        notifyChanged()
    }

    override fun picture(second: Boolean) = IosVolumePreview(context, isOnLeft = !second)
}

/** A small phone with the backdrop of [IosThemePreview]. */
internal abstract class IosPhonePreview(context: Context) : IosPreviewDrawable(context, 96, 126) {
    protected val isDark =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
    protected val accent = context.getColor(R.color.ios_icon_blue)
    protected val glass = if (isDark) 0xB31C1C1E.toInt() else 0xB3FFFFFF.toInt()
    protected val card = if (isDark) 0xFF3A3A3C.toInt() else Color.WHITE
    protected val text = if (isDark) 0xFFC7C7CC.toInt() else 0xFF8E8E93.toInt()
    private val gradient =
        LinearGradient(
            0f,
            0f,
            80f,
            110f,
            if (isDark) intArrayOf(0xff253e89.toInt(), 0xff63479d.toInt(), 0xffb2606d.toInt())
            else intArrayOf(0xff6ba9ff.toInt(), 0xffb4aeff.toInt(), 0xffffb18a.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
    private val mask = Path().apply { addRoundRect(0f, 0f, 96f, 126f, 15f, 15f, Path.Direction.CW) }

    protected abstract fun drawScreen(canvas: Canvas)

    protected fun Canvas.box(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float,
        color: Int,
    ) {
        ink.color = color
        drawRoundRect(left, top, right, bottom, radius, radius, ink)
    }

    override fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 96f, bounds.height() / 126f)
        canvas.clipPath(mask)
        ink.shader = gradient
        canvas.drawPaint(ink)
        ink.shader = null
        drawScreen(canvas)
        canvas.restore()
    }
}

internal class IosPanelsPreview(context: Context, private val isCombined: Boolean) :
    IosPhonePreview(context) {

    override fun drawScreen(canvas: Canvas) {
        if (isCombined) {
            canvas.box(8f, 9f, 88f, 108f, 11f, glass)
            controls(canvas, 14f, 15f, 4)
            for (i in 0..2) notification(canvas, 14f, 53f + 17f * i, 82f)
        } else {
            canvas.box(6f, 9f, 46f, 90f, 10f, glass)
            for (i in 0..3) notification(canvas, 10f, 14f + 18f * i, 42f)
            canvas.box(50f, 9f, 90f, 90f, 10f, glass)
            controls(canvas, 54.5f, 14f, 2)
            canvas.box(54.5f, 50f, 68f, 84f, 5f, card)
            canvas.box(54.5f, 67f, 68f, 84f, 5f, accent)
            canvas.box(72f, 50f, 85.5f, 84f, 5f, card)
            canvas.box(72f, 60f, 85.5f, 84f, 5f, accent)
        }
    }

    private fun controls(canvas: Canvas, left: Float, top: Float, columns: Int) {
        val step = if (columns == 2) 17.5f else 18.3f
        for (row in 0..1) for (column in 0 until columns) {
            val x = left + step * column
            val y = top + step * row
            val isOn = (row + column) % 3 == 0
            canvas.box(x, y, x + 13.5f, y + 13.5f, 6.75f, if (isOn) accent else card)
        }
    }

    private fun notification(canvas: Canvas, left: Float, top: Float, right: Float) {
        canvas.box(left, top, right, top + 14f, 5f, card)
        canvas.box(left + 3f, top + 4f, left + 9f, top + 10f, 3f, accent)
        canvas.box(left + 12f, top + 4f, right - 6f, top + 6f, 1f, text)
        canvas.box(left + 12f, top + 8.5f, right - 11f, top + 10.5f, 1f, text)
    }
}

internal class IosControlsPreview(context: Context, private val isAndroid: Boolean) :
    IosPhonePreview(context) {

    override fun drawScreen(canvas: Canvas) {
        canvas.box(8f, 10f, 88f, 112f, 11f, glass)
        if (isAndroid) {
            canvas.box(14f, 17f, 82f, 27f, 4f, card)
            canvas.box(14f, 17f, 60f, 27f, 4f, accent)
            for (row in 0..2) for (column in 0..1) {
                val x = 14f + 35f * column
                val y = 33f + 18f * row
                canvas.box(x, y, x + 33f, y + 15f, 7.5f, if (row == column) accent else card)
            }
            for (column in 0..3) {
                val x = 14f + 18.2f * column
                canvas.box(x, 88f, x + 13.4f, 101.4f, 6.7f, card)
            }
        } else {
            for (column in 0..1) {
                val x = 14f + 12.5f * column
                canvas.box(x, 17f, x + 9f, 68.5f, 4.5f, card)
                canvas.save()
                canvas.clipRect(x, 33f + 12f * column, x + 9f, 68.5f)
                canvas.box(x, 17f, x + 9f, 68.5f, 4.5f, if (column == 0) SUN else accent)
                canvas.restore()
            }
            canvas.box(39f, 17f, 82f, 50f, 6f, card)
            for (row in 0..1) {
                canvas.box(42.5f, 21f + 10f * row, 50f, 28.5f + 10f * row, 3.75f, accent)
                canvas.box(53f, 23.5f + 10f * row, 72f, 26f + 10f * row, 1.2f, text)
            }
            for (i in 0..2) canvas.box(42.5f + 14f * i, 41f, 48.5f + 14f * i, 47f, 3f, text)
            canvas.box(39f, 54f, 82f, 68.5f, 6f, card)
            canvas.box(42f, 57f, 50.5f, 65.5f, 2.5f, accent)
            canvas.box(54f, 60f, 72f, 62.5f, 1.2f, text)
            for (row in 0..1) for (column in 0..3) {
                val x = 14f + 17.83f * column
                val y = 72.5f + 18f * row
                canvas.box(x, y, x + 14.5f, y + 14.5f, 6f, if (row + column == 1) accent else card)
            }
        }
    }

    private companion object {
        const val SUN = 0xFFF2A33A.toInt()
    }
}

/** The same blocks, through which the backdrop is seen or not. */
internal class IosMaterialPreview(context: Context, private val isSolid: Boolean) :
    IosPhonePreview(context) {
    private val block =
        if (isSolid) if (isDark) 0xFF222934.toInt() else Color.WHITE
        else if (isDark) 0x4DFFFFFF else 0x80FFFFFF.toInt()
    private val line = if (isDark) 0x66FFFFFF else 0xE6FFFFFF.toInt()
    private val ground = if (isDark) 0xDB07090D.toInt() else 0xE0E3E8F0.toInt()

    override fun drawScreen(canvas: Canvas) {
        if (isSolid) canvas.drawColor(ground)
        canvas.block(13f, 16f, 46.5f, 49.5f, 9f, block)
        for (row in 0..1) {
            canvas.box(17f, 21f + 13f * row, 26f, 30f + 13f * row, 4.5f, accent)
            canvas.box(29f, 24.5f + 13f * row, 42f, 26.5f + 13f * row, 1f, text)
        }
        for (i in 0..3) {
            val x = 49.5f + 18.3f * (i % 2)
            val y = 16f + 18.3f * (i / 2)
            canvas.block(x, y, x + 15.2f, y + 15.2f, 7.6f, if (i == 1) accent else block)
        }
        canvas.block(13f, 54f, 83f, 66f, 6f, block)
        canvas.save()
        canvas.clipRect(13f, 54f, 55f, 66f)
        canvas.box(13f, 54f, 83f, 66f, 6f, accent)
        canvas.restore()
        for (i in 0..1) {
            val y = 71f + 22f * i
            canvas.block(13f, y, 83f, y + 18f, 7f, block)
            canvas.box(18f, y + 5f, 26f, y + 13f, 4f, accent)
            canvas.box(30f, y + 5.5f, 66f, y + 7.5f, 1f, text)
            canvas.box(30f, y + 10.5f, 56f, y + 12.5f, 1f, text)
        }
    }

    /** Glass has a bright edge. */
    private fun Canvas.block(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float,
        color: Int,
    ) {
        box(left, top, right, bottom, radius, color)
        if (isSolid) return
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = .8f
        box(left + .4f, top + .4f, right - .4f, bottom - .4f, radius - .4f, line)
        ink.style = Paint.Style.FILL
    }
}

internal class IosVolumePreview(context: Context, private val isOnLeft: Boolean) :
    IosPhonePreview(context) {

    override fun drawScreen(canvas: Canvas) {
        val x = if (isOnLeft) 8f else 72f
        canvas.box(x + 1.5f, 24f, x + 14.5f, 37f, 6.5f, glass)
        canvas.box(x, 41f, x + 16f, 91f, 8f, glass)
        canvas.save()
        canvas.clipRect(x, 64f, x + 16f, 91f)
        canvas.box(x, 41f, x + 16f, 91f, 8f, accent)
        canvas.restore()
        canvas.box(x + 1.5f, 95f, x + 14.5f, 108f, 6.5f, glass)
        for (i in -1..1) canvas.box(x + 7f + 3 * i, 100.5f, x + 9f + 3 * i, 102.5f, 1f, text)
    }
}
