/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** A card with one large time and a bar for each of the last seven days. */
class IosScreenTimePreference
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : Preference(context, attrs) {

    private var days: List<IosScreenTime.Day> = emptyList()
    private var label: CharSequence = ""
    private var time: Long? = null
    private var selected: Int? = null

    /** Called with the index of a tapped bar. Without it the whole card is one button. */
    var onSelect: ((Int) -> Unit)? = null

    init {
        layoutResource = R.layout.ios_screen_time
    }

    fun show(days: List<IosScreenTime.Day>, label: CharSequence, time: Long?, selected: Int?) {
        this.days = days
        this.label = label
        this.time = time
        this.selected = selected
        notifyChanged()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val chart = holder.findViewById(R.id.ios_screen_time_chart) as IosScreenTimeChart
        val total = holder.findViewById(R.id.ios_screen_time_total) as TextView
        (holder.findViewById(R.id.ios_screen_time_label) as TextView).text = label
        holder.findViewById(R.id.ios_screen_time_chevron)?.isVisible = fragment != null
        chart.isVisible = days.isNotEmpty()
        val shown = time
        total.text =
            when {
                days.isEmpty() -> context.getString(R.string.ios_screen_time_loading)
                shown == null -> context.getString(R.string.ios_screen_time_empty)
                else -> IosScreenTimeData.format(context, shown)
            }
        total.contentDescription = shown?.let { IosScreenTimeData.format(context, it, true) }
        chart.show(days, selected, onSelect)
    }
}

/** Seven bars with the hours at the end and a line at the average. */
class IosScreenTimeChart(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val text =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f * density * resources.configuration.fontScale
        }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bar = RectF()
    private val shape = Path()
    private val accent = context.getColor(R.color.ios_accent)
    private val muted = context.getColor(R.color.ios_usage_day)
    private val detail = context.getColor(R.color.ios_detail)
    private val separator = context.getColor(R.color.ios_separator)

    private var days: List<IosScreenTime.Day> = emptyList()
    private var selected: Int? = null
    private var onSelect: ((Int) -> Unit)? = null
    private var average: Long? = null
    private var step = 1L
    private var axisLabels: List<String> = emptyList()
    private val averageLabel = context.getString(R.string.ios_screen_time_average_short)
    private val actions = mutableListOf<Int>()
    private var touchX = 0f

    fun show(days: List<IosScreenTime.Day>, selected: Int?, onSelect: ((Int) -> Unit)?) {
        this.days = days
        this.selected = selected
        this.onSelect = onSelect
        average = IosScreenTime.average(days)
        step = IosScreenTime.axisStep(days.maxOfOrNull { it.total ?: 0 } ?: 0)
        axisLabels = List(3) { IosScreenTimeData.format(context, it * step) }
        describe()
        if (onSelect != null) {
            setOnClickListener { dayAt(touchX)?.let(onSelect) }
        } else {
            setOnClickListener(null)
            isClickable = false
        }
        requestLayout()
        invalidate()
    }

    /** One sentence per day. TalkBack offers the days as actions, since it cannot aim at a bar. */
    private fun describe() {
        val weekday =
            DateTimeFormatter.ofPattern("EEEE", context.resources.configuration.locales[0])
        val sentences =
            days.map { day ->
                val time =
                    day.total?.let { IosScreenTimeData.format(context, it, spoken = true) }
                        ?: context.getString(R.string.ios_screen_time_no_record)
                context.getString(R.string.ios_screen_time_day, weekday.format(day.date), time)
            }
        contentDescription = sentences.joinToString(". ")
        actions.forEach { ViewCompat.removeAccessibilityAction(this, it) }
        actions.clear()
        val select = onSelect ?: return
        sentences.forEachIndexed { index, sentence ->
            if (days[index].total == null) return@forEachIndexed
            actions +=
                ViewCompat.addAccessibilityAction(this, sentence) { _, _ ->
                    select(index)
                    true
                }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = (BARS_DP * density + text.fontSpacing * 2 + GAP_DP * density).toInt()
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize(height, heightMeasureSpec),
        )
    }

    private val isRtl
        get() = layoutDirection == LAYOUT_DIRECTION_RTL

    private fun axisWidth() =
        (axisLabels + averageLabel).maxOf { text.measureText(it) } + GAP_DP * density

    /** The left edge and the width of the part that holds the bars. */
    private fun plot(): Pair<Float, Float> {
        val axis = axisWidth()
        return (if (isRtl) axis else 0f) to (width - axis)
    }

    private fun dayAt(x: Float): Int? {
        if (days.isEmpty()) return null
        val (start, plotWidth) = plot()
        val slot = ((x - start) / (plotWidth / days.size)).toInt()
        if (x < start || slot !in days.indices) return null
        val index = if (isRtl) days.lastIndex - slot else slot
        return index.takeIf { days[it].total != null }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        touchX = event.x
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        if (days.isEmpty()) return
        val (start, plotWidth) = plot()
        val top = text.fontSpacing / 2
        val base = height - text.fontSpacing - GAP_DP * density
        val scale = (base - top) / (2 * step)
        val slot = plotWidth / days.size
        val barWidth = minOf(slot * BAR_FRACTION, MAX_BAR_DP * density)
        val locale = resources.configuration.locales[0]
        val averageY = average?.takeIf { it > 0 }?.let { base - it * scale }
        val middle = -(text.fontMetrics.ascent + text.fontMetrics.descent) / 2
        val labelX = if (isRtl) start - GAP_DP * density else start + plotWidth + GAP_DP * density

        fill.color = separator
        canvas.drawRect(start, base, start + plotWidth, base + 1, fill)
        text.textAlign = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT
        text.color = detail
        axisLabels.forEachIndexed { index, label ->
            val y = base - index * step * scale
            // The average is the more useful number where both do not fit.
            if (averageY == null || kotlin.math.abs(averageY - y) >= text.fontSpacing) {
                canvas.drawText(label, labelX, y + middle, text)
            }
        }

        days.forEachIndexed { index, day ->
            val position = if (isRtl) days.lastIndex - index else index
            val center = start + slot * (position + .5f)
            val highlighted = selected == null || selected == index
            text.textAlign = Paint.Align.CENTER
            text.color = if (selected == index) accent else detail
            text.isFakeBoldText = selected == index
            canvas.drawText(
                day.date.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                center,
                height - text.fontMetrics.descent,
                text,
            )
            text.isFakeBoldText = false
            val total = day.total ?: return@forEachIndexed
            // An unused day keeps a thin line, so it differs from a day without records.
            val barHeight = maxOf(total * scale, MIN_BAR_DP * density)
            bar.set(center - barWidth / 2, base - barHeight, center + barWidth / 2, base)
            val radius = minOf(RADIUS_DP * density, barHeight / 2)
            shape.rewind()
            shape.addRoundRect(
                bar,
                floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f),
                Path.Direction.CW,
            )
            fill.color = if (highlighted) accent else muted
            canvas.drawPath(shape, fill)
        }

        averageY?.let { y ->
            fill.color = context.getColor(R.color.ios_label_secondary)
            canvas.drawRect(start, y - density / 2, start + plotWidth, y + density / 2, fill)
            text.textAlign = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT
            text.color = detail
            canvas.drawText(averageLabel, labelX, y + middle, text)
        }
    }

    private companion object {
        const val BARS_DP = 116
        const val GAP_DP = 6
        const val BAR_FRACTION = .56f
        const val MAX_BAR_DP = 28
        const val MIN_BAR_DP = 2
        const val RADIUS_DP = 4
    }
}
