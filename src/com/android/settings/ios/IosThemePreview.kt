/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import com.android.settings.R
import kotlin.math.roundToInt

internal abstract class IosPreviewDrawable(context: Context, width: Int, height: Int) : Drawable() {
    protected val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = context.resources.displayMetrics.density
    private val w = (width * density).roundToInt()
    private val h = (height * density).roundToInt()

    override fun getIntrinsicWidth() = w

    override fun getIntrinsicHeight() = h

    override fun setAlpha(alpha: Int) {
        ink.alpha = alpha
    }

    override fun setColorFilter(filter: ColorFilter?) {
        ink.colorFilter = filter
    }

    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** A local illustration of a list on a blue and peach backdrop. */
internal class IosThemePreview(context: Context, private val dark: Boolean) :
    IosPreviewDrawable(context, 96, 126) {
    private val gradient =
        LinearGradient(
            0f,
            0f,
            80f,
            90f,
            if (dark) intArrayOf(0xff253e89.toInt(), 0xff63479d.toInt(), 0xffb2606d.toInt())
            else intArrayOf(0xff6ba9ff.toInt(), 0xffb4aeff.toInt(), 0xffffb18a.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
    private val mask = Path().apply { addRoundRect(0f, 0f, 96f, 126f, 15f, 15f, Path.Direction.CW) }
    private val icons =
        intArrayOf(R.color.ios_icon_orange, R.color.ios_icon_blue, R.color.ios_icon_green).map {
            context.getColor(it)
        }

    override fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 96f, bounds.height() / 126f)
        canvas.clipPath(mask)
        ink.shader = gradient
        canvas.drawPaint(ink)
        ink.shader = null
        ink.color = 0x32ffffff
        canvas.drawCircle(79f, 3f, 43f, ink)
        ink.color = 0x330a84ff
        canvas.drawCircle(5f, 57f, 44f, ink)
        ink.color = if (dark) Color.BLACK else 0xfff2f2f7.toInt()
        canvas.drawRoundRect(6f, 42f, 90f, 146f, 11f, 11f, ink)
        ink.color = if (dark) Color.WHITE else Color.BLACK
        canvas.drawRoundRect(14f, 51f, 49f, 56f, 2f, 2f, ink)
        ink.color = if (dark) 0xff1c1c1e.toInt() else Color.WHITE
        canvas.drawRoundRect(12f, 63f, 84f, 120f, 9f, 9f, ink)
        for ((i, color) in icons.withIndex()) {
            val y = 68f + 18f * i
            ink.color = color
            canvas.drawRoundRect(17f, y, 27f, y + 10, 3f, 3f, ink)
            ink.color = if (dark) 0xffc7c7cc.toInt() else 0xff636366.toInt()
            canvas.drawRoundRect(32f, y + 3, 65f - 5f * i, y + 7, 2f, 2f, ink)
        }
        canvas.restore()
    }
}

internal class IosSelectionMark(context: Context, private val checked: Boolean) :
    IosPreviewDrawable(context, 24, 24) {
    private val tint =
        context.getColor(if (checked) R.color.ios_accent else R.color.ios_label_secondary)
    private val tick =
        Path().apply {
            moveTo(7f, 12f)
            lineTo(10.5f, 15.5f)
            lineTo(17f, 8.5f)
        }

    override fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f)
        ink.color = tint
        ink.style = if (checked) Paint.Style.FILL else Paint.Style.STROKE
        ink.strokeWidth = 1.5f
        canvas.drawCircle(12f, 12f, 10f, ink)
        if (checked) {
            ink.style = Paint.Style.STROKE
            ink.color = Color.WHITE
            ink.strokeWidth = 2f
            ink.strokeCap = Paint.Cap.ROUND
            ink.strokeJoin = Paint.Join.ROUND
            canvas.drawPath(tick, ink)
        }
        canvas.restore()
    }
}
