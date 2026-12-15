/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.format.Formatter
import android.util.AttributeSet
import android.view.View
import com.android.settings.R
import com.android.settings.deviceinfo.storage.IosStorageUsage
import kotlin.math.roundToInt

/** The segmented capacity bar of the iOS storage card. */
class IosStorageBarView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val colors =
        intArrayOf(
            context.getColor(R.color.ios_storage_apps),
            context.getColor(R.color.ios_storage_media),
            context.getColor(R.color.ios_storage_system),
            context.getColor(R.color.ios_storage_other),
        )
    private val freeColor = context.getColor(R.color.ios_storage_free)
    private val gap = resources.displayMetrics.density * 2f
    private val radius = resources.displayMetrics.density * 5f
    private var total = 0L
    private var usage: IosStorageUsage? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = context.getString(R.string.ios_storage_bar_loading)
    }

    /** Sets the bytes to draw. A null [usage] means the sizes are not available yet. */
    fun setData(total: Long, usage: IosStorageUsage?) {
        if (this.total == total && this.usage == usage) return
        this.total = total
        this.usage = usage
        contentDescription =
            if (usage == null || total <= 0) {
                context.getString(R.string.ios_storage_bar_loading)
            } else {
                context.getString(
                    R.string.ios_storage_bar_description,
                    size(usage.sizes[0]),
                    size(usage.sizes[1]),
                    size(usage.sizes[2]),
                    size(usage.sizes[3]),
                    size(usage.free),
                )
            }
        invalidate()
    }

    private fun size(bytes: Long): String = Formatter.formatFileSize(context, bytes)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val height = height.toFloat()
        rect.set(0f, 0f, width.toFloat(), height)
        paint.color = freeColor
        canvas.drawRoundRect(rect, radius, radius, paint)
        val current = usage ?: return
        if (total <= 0) return
        var x = 0f
        for (index in current.sizes.indices) {
            val bytes = current.sizes[index]
            if (bytes <= 0) continue
            val segment = (width * (bytes.toDouble() / total)).toFloat()
            if (segment <= 0f) continue
            val right = (x + segment).coerceAtMost(width.toFloat())
            rect.set(x, 0f, right, height)
            paint.color = colors[index]
            canvas.drawRoundRect(rect, radius, radius, paint)
            x = right + gap
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height =
            if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
                MeasureSpec.getSize(heightMeasureSpec)
            } else {
                (resources.displayMetrics.density * DEFAULT_HEIGHT_DP).roundToInt()
            }
        setMeasuredDimension(width, height)
    }

    private companion object {
        const val DEFAULT_HEIGHT_DP = 12
    }
}
