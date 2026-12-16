/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.android.settingslib.widget.NormalPaddingMixin
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.sin

/** The people behind the ROM and the projects it is built on. */
@SearchIndexable
class IosTeamFragment : DashboardFragment() {
    override fun getLogTag() = "IosTeam"

    override fun getMetricsCategory() = SettingsEnums.DEVICEINFO

    override fun getPreferenceScreenResId() = R.xml.ios_team

    companion object {
        @JvmField val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.ios_team)
    }
}

/** The mark of the team on its flag. Draws its own card, dark in both themes. */
class IosTeamBannerPreference(context: Context, attrs: AttributeSet? = null) :
    Preference(context, attrs), GroupSectionDividerMixin, NormalPaddingMixin {
    init {
        layoutResource = R.layout.ios_team_banner
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        holder.findViewById(R.id.ios_team_banner)?.background =
            IosFlagDrawable(context.resources.displayMetrics.density)
        // AndroidX greys the texts of a preference that is not selectable.
        (holder.findViewById(android.R.id.title) as? TextView)?.setTextColor(Color.WHITE)
        (holder.findViewById(android.R.id.summary) as? TextView)?.setTextColor(SUBTITLE)
    }

    private companion object {
        const val SUBTITLE = 0xD9FFFFFF.toInt()
    }
}

/** A short text with a bold first line. */
class IosTeamStoryPreference(context: Context, attrs: AttributeSet? = null) :
    Preference(context, attrs) {
    init {
        layoutResource = R.layout.ios_team_story
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        (holder.findViewById(android.R.id.title) as? TextView)?.setTextColor(
            context.getColor(R.color.ios_label)
        )
    }
}

/** A member with a round monogram, like a contact without a photo, or a project with an icon. */
class IosTeamMemberPreference(context: Context, attrs: AttributeSet? = null) :
    Preference(context, attrs) {
    init {
        isSelectable = false
        icon =
            icon ?: IosMonogramDrawable(title.toString(), context.resources.displayMetrics.density)
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        (holder.findViewById(android.R.id.title) as? TextView)?.setTextColor(
            context.getColor(R.color.ios_label)
        )
    }
}

/** Night sky with three folds of cloth that share one color run. */
private class IosFlagDrawable(private val density: Float) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val card = Path()
    private val fold = Path()

    override fun draw(canvas: Canvas) {
        // The paint also scales the colors of a shader by its own alpha.
        paint.color = Color.BLACK
        val box = RectF(bounds)
        val radius = RADIUS_DP * density
        card.rewind()
        card.addRoundRect(box, radius, radius, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(card)
        paint.shader =
            LinearGradient(0f, box.top, 0f, box.bottom, SKY_TOP, SKY_BOTTOM, Shader.TileMode.CLAMP)
        canvas.drawRect(box, paint)
        FOLDS.forEachIndexed { index, alpha ->
            paint.shader =
                LinearGradient(
                    box.left,
                    0f,
                    box.right,
                    0f,
                    COLORS.map { it and 0xFFFFFF or (alpha shl 24) }.toIntArray(),
                    null,
                    Shader.TileMode.CLAMP,
                )
            wave(box, index)
            canvas.drawPath(fold, paint)
        }
        canvas.restoreToCount(saved)
        // A hair line keeps the card visible on the black page of the dark theme.
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = density
        paint.color = EDGE
        box.inset(density / 2, density / 2)
        canvas.drawRoundRect(box, radius, radius, paint)
        paint.style = Paint.Style.FILL
    }

    /** Each fold starts a little lower and is shifted, so the edges cross like moving cloth. */
    private fun wave(box: RectF, index: Int) {
        val middle = box.top + box.height() * (.40f + index * .15f)
        val swing = box.height() * (.11f - index * .015f)
        fold.rewind()
        fold.moveTo(box.left, box.bottom)
        for (step in 0..STEPS) {
            val x = step.toFloat() / STEPS
            val lift = sin(x * 1.5 * PI + index * .9).toFloat() * swing - x * box.height() * .10f
            fold.lineTo(box.left + x * box.width(), middle + lift)
        }
        fold.lineTo(box.right, box.bottom)
        fold.close()
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val RADIUS_DP = 26
        const val STEPS = 48
        const val SKY_TOP = 0xFF17171C.toInt()
        const val SKY_BOTTOM = 0xFF0C0C10.toInt()
        const val EDGE = 0x24FFFFFF
        val FOLDS = intArrayOf(0x4D, 0x66, 0x80)
        val COLORS = intArrayOf(0x5E5CE6, 0x0A84FF, 0x15AFE2)
    }
}

/** The initials of [name] on a color that stays the same for that name. */
private class IosMonogramDrawable(name: String, density: Float) : Drawable() {
    private val size = (SIZE_DP * density).toInt()
    private val initials =
        name
            .split(' ')
            .mapNotNull { part -> part.firstOrNull(Char::isLetterOrDigit) }
            .take(2)
            .joinToString("")
            .uppercase()
    private val colors = COLORS[(name.hashCode() % COLORS.size).absoluteValue]
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = size * if (initials.length > 1) .38f else .46f
        }

    override fun draw(canvas: Canvas) {
        val box = bounds
        fill.shader =
            LinearGradient(
                0f,
                box.top.toFloat(),
                0f,
                box.bottom.toFloat(),
                colors.first,
                colors.second,
                Shader.TileMode.CLAMP,
            )
        canvas.drawCircle(box.exactCenterX(), box.exactCenterY(), box.width() / 2f, fill)
        val middle = box.exactCenterY() - (text.ascent() + text.descent()) / 2
        canvas.drawText(initials, box.exactCenterX(), middle, text)
    }

    override fun getIntrinsicWidth() = size

    override fun getIntrinsicHeight() = size

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val SIZE_DP = 40
        /** Light to dark, dark enough for white letters. */
        val COLORS =
            listOf(
                0xFF5AA9FF.toInt() to 0xFF0062D6.toInt(),
                0xFF8E8CF5.toInt() to 0xFF4A48C4.toInt(),
                0xFFD98BF5.toInt() to 0xFF8F3FC0.toInt(),
                0xFFFFB340.toInt() to 0xFFD97400.toInt(),
                0xFF5FD97F.toInt() to 0xFF1F9A43.toInt(),
                0xFFFF7A94.toInt() to 0xFFD61F45.toInt(),
            )
    }
}
