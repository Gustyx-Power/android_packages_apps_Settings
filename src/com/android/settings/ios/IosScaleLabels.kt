/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.android.settings.R
import com.android.settingslib.Utils

/** Percent labels centered below the steps of the charge limit slider. */
class IosScaleLabels(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val steps =
        (IosChargeLimit.MIN..IosChargeLimit.NO_LIMIT).step(IosChargeLimit.STEP).toList()
    private val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 13f * density * resources.configuration.fontScale
            color = context.getColor(R.color.ios_detail)
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize(paint.fontSpacing.toInt(), heightMeasureSpec),
        )

    override fun onDraw(canvas: Canvas) {
        val track = width - 2 * TRACK_INSET_DP * density
        val baseline = -paint.fontMetrics.ascent
        steps.forEachIndexed { index, step ->
            val fraction = index / (steps.size - 1f)
            val position = if (layoutDirection == LAYOUT_DIRECTION_RTL) 1 - fraction else fraction
            canvas.drawText(
                Utils.formatPercentage(step),
                TRACK_INSET_DP * density + track * position,
                baseline,
                paint,
            )
        }
    }

    private companion object {
        /** The slider leaves half of its thumb on both sides of the track. */
        const val TRACK_INSET_DP = 20
    }
}
