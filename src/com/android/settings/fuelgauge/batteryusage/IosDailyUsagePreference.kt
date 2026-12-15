/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge.batteryusage

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.format.DateFormat
import android.util.AttributeSet
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.fuelgauge.batteryusage.IosBatteryUsage.Comparison
import com.android.settings.fuelgauge.batteryusage.IosBatteryUsage.DailyUsage
import com.android.settingslib.Utils
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Date
import kotlin.math.max

/** Today's battery use next to the days before, in the card that also lists the top apps. */
class IosDailyUsagePreference
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : Preference(context, attrs) {

    private var usage: DailyUsage? = null
    private var updatedAt: Instant? = null

    init {
        layoutResource = R.layout.ios_daily_usage
        isSelectable = false
    }

    fun setUsage(usage: DailyUsage, now: Instant) {
        this.usage = usage
        updatedAt = now
        notifyChanged()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val usage = usage
        val now = updatedAt
        val headline = holder.findViewById(R.id.ios_usage_headline) as TextView
        val numbers = holder.findViewById(R.id.ios_usage_numbers) as View
        val chart = holder.findViewById(R.id.ios_usage_chart) as IosDailyUsageChart
        val legend = holder.findViewById(R.id.ios_usage_legend) as View

        val hasData = usage?.start != null
        numbers.isVisible = hasData
        chart.isVisible = hasData
        legend.isVisible = hasData
        if (usage == null || now == null || !hasData) {
            headline.setText(
                if (usage == null) R.string.ios_usage_loading else R.string.ios_usage_empty
            )
            return
        }

        val comparison = IosBatteryUsage.compare(usage.today, usage.average)
        val time = formatTime(now)
        headline.text =
            when (comparison) {
                Comparison.HIGHER -> context.getString(R.string.ios_usage_higher, time)
                Comparison.SIMILAR -> context.getString(R.string.ios_usage_similar, time)
                Comparison.LOWER -> context.getString(R.string.ios_usage_lower, time)
                null ->
                    usage.todayStart?.let {
                        context.getString(
                            R.string.ios_usage_range,
                            formatTime(it),
                            formatTime(requireNotNull(usage.todayEnd)),
                        )
                    } ?: context.getString(R.string.ios_usage_today_empty)
            }

        val todayColor =
            context.getColor(
                if (comparison == Comparison.HIGHER) R.color.ios_icon_orange else R.color.ios_accent
            )
        holder.findViewById(R.id.ios_usage_average_group)?.isVisible = usage.average != null
        (holder.findViewById(R.id.ios_usage_average) as TextView).text =
            usage.average?.let(Utils::formatPercentage)
        (holder.findViewById(R.id.ios_usage_today) as TextView).apply {
            text =
                usage.today?.let(Utils::formatPercentage)
                    ?: context.getString(R.string.ios_empty_value)
            setTextColor(todayColor)
        }
        (holder.findViewById(R.id.ios_usage_today_label) as TextView).setTextColor(todayColor)
        (holder.findViewById(R.id.ios_usage_legend_time) as TextView).text =
            context.getString(R.string.ios_usage_legend_by, time)

        chart.setUsage(usage, todayColor)
        chart.contentDescription = describe(usage)
    }

    private fun formatTime(time: Instant) =
        DateFormat.getTimeFormat(context).format(Date.from(time))

    /** One sentence per day, because the bars have no text of their own. */
    private fun describe(usage: DailyUsage): String {
        val weekday =
            DateTimeFormatter.ofPattern("EEEE", context.resources.configuration.locales[0])
        return usage.days.joinToString(". ") { day ->
            val total = day.total
            if (total == null) {
                context.getString(R.string.ios_usage_day_empty, weekday.format(day.date))
            } else {
                context.getString(
                    R.string.ios_usage_day,
                    weekday.format(day.date),
                    Utils.formatPercentage(total),
                )
            }
        }
    }
}

/** Title inside the card, above the app rows. */
class IosUsageTitlePreference(context: Context) : Preference(context) {
    init {
        layoutResource = R.layout.ios_usage_title
        isSelectable = false
    }
}

/** Seven bars: the light part is the whole day, the dark part the use up to this time of day. */
class IosDailyUsageChart(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val scaledDensity = density * resources.configuration.fontScale
    private var usage: DailyUsage? = null
    private var todayColor = context.getColor(R.color.ios_accent)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f * scaledDensity
            textAlign = Paint.Align.CENTER
        }
    private val line =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2f * density
            color = context.getColor(R.color.ios_label_secondary)
        }
    private val averageLabel =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f * scaledDensity
            color = context.getColor(R.color.ios_detail)
            isFakeBoldText = true
        }
    private val bar = RectF()
    private val clip = Path()

    fun setUsage(usage: DailyUsage, todayColor: Int) {
        this.usage = usage
        this.todayColor = todayColor
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = (BARS_HEIGHT_DP * density + labelHeight()).toInt()
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize(height, heightMeasureSpec),
        )
    }

    private fun labelHeight() = label.fontSpacing + LABEL_GAP_DP * density

    override fun onDraw(canvas: Canvas) {
        val usage = usage ?: return
        val days =
            if (layoutDirection == LAYOUT_DIRECTION_RTL) usage.days.reversed() else usage.days
        val base = height - labelHeight()
        val top = TOP_PADDING_DP * density
        val highest = max(MIN_SCALE, max(days.maxOf { it.total ?: 0 }, usage.average ?: 0))
        val scale = (base - top) / highest
        val slot = width.toFloat() / days.size
        val barWidth = minOf(slot * BAR_FRACTION, MAX_BAR_DP * density)
        val locale = resources.configuration.locales[0]

        days.forEachIndexed { index, day ->
            val center = slot * (index + 0.5f)
            val isToday = day === usage.days.last()
            label.color = if (isToday) todayColor else context.getColor(R.color.ios_detail)
            label.isFakeBoldText = isToday
            canvas.drawText(
                day.date.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                center,
                height - label.fontMetrics.descent,
                label,
            )
            val total = day.total ?: return@forEachIndexed
            // A measured day without use still shows that there was a measurement.
            val totalHeight = max(total * scale, MIN_BAR_DP * density)
            bar.set(center - barWidth / 2, base - totalHeight, center + barWidth / 2, base)
            clip.rewind()
            val radius = BAR_RADIUS_DP * density
            clip.addRoundRect(bar, radius, radius, Path.Direction.CW)
            fill.color = if (isToday) todayColor else context.getColor(R.color.ios_usage_day)
            canvas.drawPath(clip, fill)
            val byNow = day.byNow
            if (!isToday && byNow != null && byNow > 0) {
                canvas.save()
                canvas.clipPath(clip)
                fill.color = context.getColor(R.color.ios_usage_by_now)
                canvas.drawRect(bar.left, base - byNow * scale, bar.right, base, fill)
                canvas.restore()
            }
        }
        usage.average?.let {
            val y = base - it * scale
            canvas.drawLine(0f, y, width.toFloat(), y, line)
            val text = context.getString(R.string.ios_usage_average_label)
            val start =
                if (layoutDirection == LAYOUT_DIRECTION_RTL) 0f
                else width - averageLabel.measureText(text)
            canvas.drawText(
                text,
                start,
                y - averageLabel.fontMetrics.descent - density,
                averageLabel,
            )
        }
    }

    private companion object {
        const val BARS_HEIGHT_DP = 120
        const val TOP_PADDING_DP = 8
        const val LABEL_GAP_DP = 4
        const val BAR_FRACTION = 0.5f
        const val MAX_BAR_DP = 22
        const val MIN_BAR_DP = 3
        const val BAR_RADIUS_DP = 4
        /** Keeps a few percent from filling the chart. */
        const val MIN_SCALE = 10
    }
}
