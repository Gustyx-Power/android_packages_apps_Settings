/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.widget.SeekBar
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.system.ShadePanelsPreferenceController

/** How square or round the blocks of the control center are. */
object IosControlsShape {
    /** SystemUI reads it. */
    private const val KEY = "henshin_controls_corner"
    private const val DEFAULT = 50

    fun read(context: Context) =
        Settings.Secure.getInt(context.contentResolver, KEY, DEFAULT).coerceIn(0, 100)

    fun save(context: Context, value: Int) {
        Settings.Secure.putInt(context.contentResolver, KEY, value.coerceIn(0, 100))
    }

    /** The corner in dp, like HenshinGlass of SystemUI. */
    fun corner(value: Int) =
        if (value < 50) 8f + 18f * value / 50 else 26f + 14f * (value - 50) / 50
}

/** The sample follows the finger, and the control center takes the shape when it is lifted. */
class IosControlsShapePreference(context: Context, attrs: AttributeSet) :
    Preference(context, attrs) {
    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = updateVisibility()
        }

    init {
        layoutResource = R.layout.ios_controls_shape
        isSelectable = false
        isPersistent = false
        updateVisibility()
    }

    /** The style of Android has its own shapes. */
    private fun updateVisibility() {
        isVisible =
            ShadePanelsPreferenceController.isDualShadeAvailable(context) &&
                Settings.Secure.getInt(context.contentResolver, IosControlsPreference.STYLE, 0) == 0
        parent?.isVisible = isVisible
    }

    override fun onAttached() {
        super.onAttached()
        updateVisibility()
        val uri = Settings.Secure.getUriFor(IosControlsPreference.STYLE)
        context.contentResolver.registerContentObserver(uri, false, observer)
    }

    override fun onDetached() {
        context.contentResolver.unregisterContentObserver(observer)
        super.onDetached()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val bar = holder.findViewById(R.id.ios_shape_slider) as SeekBar
        val sample = holder.findViewById(R.id.ios_shape_sample) as IosShapeSample
        bar.setOnSeekBarChangeListener(null)
        bar.progress = IosControlsShape.read(context)
        sample.value = bar.progress
        bar.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                private var isHeld = false

                override fun onStartTrackingTouch(view: SeekBar) {
                    isHeld = true
                }

                override fun onStopTrackingTouch(view: SeekBar) {
                    isHeld = false
                    IosControlsShape.save(context, view.progress)
                }

                override fun onProgressChanged(view: SeekBar, progress: Int, fromUser: Boolean) {
                    sample.value = progress
                    // Keys and accessibility services do not hold the bar.
                    if (fromUser && !isHeld) IosControlsShape.save(context, progress)
                }
            }
        )
    }
}

/** The top of the control center at about three quarters of its size. */
class IosShapeSample(context: Context, attrs: AttributeSet) : View(context, attrs) {
    var value = 50
        set(value) {
            field = value
            invalidate()
        }

    private val isDark =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mask = Path()
    private val accent = context.getColor(R.color.ios_icon_blue)
    private val glass = if (isDark) 0x4DFFFFFF else 0xA6FFFFFF.toInt()
    private val soft = if (isDark) 0x40FFFFFF else 0x29000000
    private val text = if (isDark) 0xE6FFFFFF.toInt() else 0xB3000000.toInt()
    private var gradient: Shader? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val density = resources.displayMetrics.density
        gradient =
            LinearGradient(
                0f,
                0f,
                w / density,
                h / density,
                if (isDark) intArrayOf(0xff253e89.toInt(), 0xff63479d.toInt(), 0xffb2606d.toInt())
                else intArrayOf(0xff6ba9ff.toInt(), 0xffb4aeff.toInt(), 0xffffb18a.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
    }

    override fun onDraw(canvas: Canvas) {
        val density = resources.displayMetrics.density
        canvas.scale(density, density)
        val w = width / density
        val h = height / density
        mask.rewind()
        mask.addRoundRect(0f, 0f, w, h, 20f, 20f, Path.Direction.CW)
        canvas.clipPath(mask)
        ink.shader = gradient
        canvas.drawPaint(ink)
        ink.shader = null

        val corner = IosControlsShape.corner(value) * SCALE
        val top = (h - 2 * TILE - GAP) / 2
        val left = (w - 2 * (SLIM + GAP) - CARD - 2 * (GAP + TILE)) / 2
        for (i in 0..1) {
            val x = left + i * (SLIM + GAP)
            val bottom = top + 2 * TILE + GAP
            canvas.box(x, top, SLIM, bottom - top, corner, glass)
            canvas.save()
            canvas.clipRect(x, top + 30f + 26f * i, x + SLIM, bottom)
            canvas.box(x, top, SLIM, bottom - top, corner, if (i == 0) SUN else accent)
            canvas.restore()
        }
        val card = left + 2 * (SLIM + GAP)
        canvas.box(card, top, CARD, 2 * TILE + GAP, corner, glass)
        for (i in 0..1) {
            val y = top + 11f + 46f * i
            canvas.box(card + 11f, y, 36f, 36f, corner * .81f, if (i == 0) accent else soft)
            canvas.box(card + 56f, y + 11f, 44f - 8f * i, 5f, 2.5f, text)
            canvas.box(card + 56f, y + 21f, 30f, 4f, 2f, soft)
        }
        for (i in 0..3) {
            val x = card + CARD + GAP + i % 2 * (TILE + GAP)
            val y = top + i / 2 * (TILE + GAP)
            canvas.box(x, y, TILE, TILE, corner, if (i == 1) accent else glass)
        }
    }

    private fun Canvas.box(x: Float, y: Float, w: Float, h: Float, corner: Float, color: Int) {
        ink.color = color
        val radius = minOf(corner, w / 2, h / 2)
        drawRoundRect(x, y, x + w, y + h, radius, radius, ink)
    }

    private companion object {
        const val SCALE = .7f
        const val GAP = 8f
        const val TILE = 48f
        const val SLIM = 32f
        const val CARD = 112f
        const val SUN = 0xFFF2A33A.toInt()
    }
}
