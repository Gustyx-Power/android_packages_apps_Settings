/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemProperties
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.TextView
import androidx.core.graphics.PathParser
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.android.settingslib.widget.NormalPaddingMixin
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlin.math.hypot
import kotlin.math.min

/** The identity of HenshinOS at the top of About, with the versions it consists of. */
class IosHenshinBannerPreference(context: Context, attrs: AttributeSet? = null) :
    Preference(context, attrs), GroupSectionDividerMixin, NormalPaddingMixin {
    init {
        layoutResource = R.layout.ios_henshin_banner
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        holder.findViewById(R.id.ios_page_header)?.background =
            IosHenshinSky(context.resources.displayMetrics.density)
        (holder.findViewById(R.id.ios_henshin_release) as TextView).apply {
            val official = IosHenshinBuild.read(context).isOfficial
            setText(if (official) R.string.ios_henshin_official else R.string.ios_henshin_community)
            contentDescription =
                context.getString(
                    if (official) R.string.ios_henshin_official_description
                    else R.string.ios_henshin_community_description
                )
            setCompoundDrawablesRelativeWithIntrinsicBounds(
                if (official) R.drawable.ios_henshin_verified else R.drawable.ios_henshin_community,
                0,
                0,
                0,
            )
        }
        (holder.findViewById(R.id.ios_henshin_version) as TextView).text = IosHenshinVersion.name
        (holder.findViewById(R.id.ios_henshin_android) as TextView).text =
            Build.VERSION.RELEASE_OR_CODENAME
        (holder.findViewById(R.id.ios_henshin_patch) as TextView).text = patchMonth()
        (holder.findViewById(R.id.ios_henshin_base) as TextView).text =
            context
                .getString(R.string.ios_henshin_based_on, SystemProperties.get(LINEAGE_VERSION))
                .trim()
    }

    /** "Dec 2026". The exact day is on the Android version page. */
    private fun patchMonth(): String =
        try {
            DateTimeFormatter.ofPattern("MMM yyyy", context.resources.configuration.locales[0])
                .format(LocalDate.parse(Build.VERSION.SECURITY_PATCH))
        } catch (e: DateTimeParseException) {
            EMPTY
        }

    private companion object {
        const val LINEAGE_VERSION = "ro.lineage.build.version"
        const val EMPTY = "-"
    }
}

/**
 * The metal H with its orbit. When it appears, a light runs along the ring, behind the letter and
 * through the gap in front of it, and slows down to a stop. A tap starts it again. It does not run
 * on forever, which would keep the display busy for nothing. The update page uses the ring as a
 * progress indicator.
 */
class IosHenshinMark(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val letter = PathParser.createPathFromPathData(LETTER)
    private val ring =
        RectF(
            RING_X - RING_WIDTH / 2,
            RING_Y - RING_HEIGHT / 2,
            RING_X + RING_WIDTH / 2,
            RING_Y + RING_HEIGHT / 2,
        )
    private val metal =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader =
                LinearGradient(
                    LETTER_LEFT,
                    0f,
                    LETTER_LEFT + 62f,
                    LETTER_BOTTOM,
                    intArrayOf(
                        0xFFF7F9FC.toInt(),
                        0xFFA3ACBD.toInt(),
                        0xFFEEF1F6.toInt(),
                        0xFF7F899C.toInt(),
                    ),
                    floatArrayOf(0f, .34f, .58f, 1f),
                    Shader.TileMode.CLAMP,
                )
        }
    /** A bright band that crosses the metal together with the light on the ring. */
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenShader =
        LinearGradient(
            -SHEEN_WIDTH,
            0f,
            SHEEN_WIDTH,
            30f,
            intArrayOf(0x00FFFFFF, 0xB3DCEBFF.toInt(), 0x00FFFFFF),
            null,
            Shader.TileMode.CLAMP,
        )
    private val shift = Matrix()
    private val orbit =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            shader =
                LinearGradient(
                    ring.left,
                    0f,
                    ring.right,
                    0f,
                    intArrayOf(
                        0xFF6DB3FF.toInt(),
                        0xFF23508F.toInt(),
                        0xFF4C9BFF.toInt(),
                        0xFF9CCBFF.toInt(),
                    ),
                    floatArrayOf(0f, .3f, .7f, 1f),
                    Shader.TileMode.CLAMP,
                )
        }
    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    /** Where the light is, in degrees on the ring. The upper half passes in front of the letter. */
    private var angle = REST
    private var animator: ValueAnimator? = null

    /** From 0 to 1, or null. The ring fills up clockwise from its left end. */
    var progress: Float? = null
        set(value) {
            if (field == value) return
            field = value
            restart()
        }

    /** Let the light circle until this is turned off again. */
    var circling = false
        set(value) {
            if (field == value) return
            field = value
            restart()
        }

    init {
        setOnClickListener { if (progress == null && !circling) play() }
        isFocusable = false
    }

    private fun play() {
        animator?.cancel()
        animator =
            ValueAnimator.ofFloat(REST - TURNS * 360f, REST).apply {
                duration = DURATION_MS
                interpolator = DecelerateInterpolator(1.7f)
                addUpdateListener {
                    angle = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
    }

    private fun circle() {
        animator =
            ValueAnimator.ofFloat(REST, REST + 360f).apply {
                duration = CIRCLE_MS
                interpolator = LinearInterpolator()
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener {
                    angle = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
    }

    private fun restart() {
        animator?.cancel()
        animator = null
        angle = progress?.let { RING_START + it * 360f } ?: REST
        invalidate()
        // Without animations the light is at rest from the start.
        if (!isAttachedToWindow || progress != null || !ValueAnimator.areAnimatorsEnabled()) return
        if (circling) circle() else play()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        restart()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val scale = min(width / WIDTH, height / HEIGHT)
        canvas.translate((width - WIDTH * scale) / 2, (height - HEIGHT * scale) / 2)
        canvas.scale(scale, scale)
        drawOrbit(canvas, front = false)
        canvas.drawPath(letter, metal)
        // Left to right in the upper half of the orbit, when the light is in front.
        val turn = ((angle % 360f) + 360f) % 360f
        if (turn > 180f) {
            val x = LETTER_LEFT - SHEEN_WIDTH + (turn - 180f) / 180f * SHEEN_TRAVEL
            shift.setTranslate(x, 0f)
            sheenShader.setLocalMatrix(shift)
            sheen.shader = sheenShader
            canvas.drawPath(letter, sheen)
        }
        drawOrbit(canvas, front = true)
    }

    private fun drawOrbit(canvas: Canvas, front: Boolean) {
        val saved = canvas.save()
        canvas.rotate(TILT, RING_X, RING_Y)
        orbit.alpha = if (front) 255 else 140
        orbit.strokeWidth = if (front) 2.8f else 2.2f
        val done = progress
        if (done != null) orbit.alpha = orbit.alpha / 3
        canvas.drawArc(ring, if (front) 180f else 0f, 180f, false, orbit)
        if (done != null) {
            // The ring starts at the left, so the first half of it is the one in front.
            val sweep = if (front) min(done * 360f, 180f) else done * 360f - 180f
            light.color = GLOW
            light.strokeWidth = 5f
            if (sweep > 0f) canvas.drawArc(ring, if (front) 180f else 0f, sweep, false, light)
        }
        // The tail fades out behind the light. Each piece belongs to the half it lies in.
        for (step in TAIL_STEPS downTo 0) {
            val at = (((angle - step * TAIL_DEGREES) % 360f) + 360f) % 360f
            if (at >= 180f != front) continue
            if (done != null && step * TAIL_DEGREES > done * 360f) continue
            val strength = 1f - step / (TAIL_STEPS + 1f)
            light.color = GLOW
            light.alpha = (46 * strength).toInt()
            light.strokeWidth = 11f * strength
            canvas.drawArc(ring, at, TAIL_DEGREES, false, light)
            light.color = Color.WHITE
            light.alpha = (235 * strength * strength).toInt()
            light.strokeWidth = 1.4f + 2.2f * strength
            canvas.drawArc(ring, at, TAIL_DEGREES, false, light)
        }
        canvas.restoreToCount(saved)
    }

    internal companion object {
        const val LETTER =
            "M171,3V56Q171,67 185,68Q153,77 123,94V48Q123,34 134,25Z" +
                "M301,1V32Q274,37 248,47Q257,41 257,31Q257,22 265,16Z" +
                "M123,122Q176,82 239,66Q270,58 301,52V129Q301,143 290,152L253,182V109Q253,95 239,96Q213,97 194,104Q170,112 170,132Q170,146 160,157L123,199Z"
        const val WIDTH = 400f
        const val HEIGHT = 220f
        const val RING_X = 200f
        const val RING_Y = 112f
        const val RING_WIDTH = 392f
        const val RING_HEIGHT = 88f
        const val TILT = -19.5f
        const val LETTER_LEFT = 123f
        const val LETTER_BOTTOM = 199f
        const val SHEEN_WIDTH = 46f
        const val SHEEN_TRAVEL = 270f
        const val REST = 292f
        const val RING_START = 180f
        const val CIRCLE_MS = 1900L
        const val TURNS = 3
        const val DURATION_MS = 6500L
        const val TAIL_STEPS = 22
        const val TAIL_DEGREES = 3.2f
        const val GLOW = 0xFF4C9BFF.toInt()
    }
}

/** "HENSHINOS" in the wide letters of the logo, as large as the view allows. */
class IosHenshinWordmark(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private class Letter(val width: Float, data: String) {
        val path: Path = PathParser.createPathFromPathData(data)
    }

    private val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = STROKE
            strokeJoin = Paint.Join.ROUND
        }
    private val letters =
        mapOf(
                'H' to Letter(34f, "M0,0V28M34,0V28M0,14H34"),
                'E' to Letter(32f, "M32,0H0V28H32M0,14H29"),
                'N' to Letter(34f, "M0,28V0L34,28V0"),
                'I' to Letter(0f, "M0,0V28"),
                'S' to Letter(34f, "M34,0H7Q0,0 0,7Q0,14 7,14H27Q34,14 34,21Q34,28 27,28H0"),
                'O' to Letter(34f, "M7,0H27Q34,0 34,7V21Q34,28 27,28H7Q0,28 0,21V7Q0,0 7,0Z"),
            )
            .let { all -> NAME.map(all::getValue) }
    private val total = letters.sumOf { it.width.toDouble() }.toFloat() + GAP * (NAME.length - 1)

    override fun onDraw(canvas: Canvas) {
        val scale = min(width / (total + STROKE), height / (LETTER_HEIGHT + STROKE))
        canvas.translate((width - total * scale) / 2, (height - LETTER_HEIGHT * scale) / 2)
        canvas.scale(scale, scale)
        letters.forEachIndexed { index, letter ->
            paint.color = if (index < SYSTEM_START) SILVER else BLUE
            canvas.drawPath(letter.path, paint)
            canvas.translate(letter.width + GAP, 0f)
        }
    }

    private companion object {
        const val NAME = "HENSHINOS"
        const val SYSTEM_START = 7
        const val LETTER_HEIGHT = 28f
        const val STROKE = 4.4f
        const val GAP = 24f
        const val SILVER = 0xFFF2F4F8.toInt()
        const val BLUE = 0xFF4C9BFF.toInt()
    }
}

/**
 * Near black with two large spheres, of which only the lit rims show. [reach] is how far the blue
 * one comes down, in parts of the diagonal, so its rim can stay clear of the texts.
 */
internal class IosHenshinSky(private val density: Float, private val reach: Float = .66f) :
    Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val card = Path()

    override fun draw(canvas: Canvas) {
        val box = RectF(bounds)
        val radius = RADIUS_DP * density
        card.rewind()
        card.addRoundRect(box, radius, radius, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(card)
        canvas.drawColor(BACKGROUND)
        // The size follows the width, so a larger font only adds room below.
        val size = hypot(box.width(), box.width() * .8f)
        rim(canvas, box, box.left + size * .62f, box.top - size * .02f, size * reach, BLUE, 205)
        rim(canvas, box, box.right + size * .30f, box.bottom + size * .22f, size * .70f, STEEL, 120)
        canvas.restoreToCount(saved)
        // A hair line keeps the card visible on the black page of the dark theme.
        paint.shader = null
        paint.color = EDGE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = density
        box.inset(density / 2, density / 2)
        canvas.drawRoundRect(box, radius, radius, paint)
        paint.style = Paint.Style.FILL
    }

    private fun rim(
        canvas: Canvas,
        box: RectF,
        x: Float,
        y: Float,
        r: Float,
        rgb: Int,
        alpha: Int,
    ) {
        // The paint also scales the colors of a shader by its own alpha.
        paint.color = Color.BLACK
        fun color(a: Int) = rgb or (a shl 24)
        paint.shader =
            RadialGradient(
                x,
                y,
                r,
                intArrayOf(color(0), color(alpha / 9), color(alpha / 3), color(alpha), color(0)),
                floatArrayOf(.62f, .86f, .965f, .996f, 1f),
                Shader.TileMode.CLAMP,
            )
        canvas.drawRect(box, paint)
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val RADIUS_DP = 26
        const val BACKGROUND = 0xFF06070A.toInt()
        const val BLUE = 0x3B8CFF
        const val STEEL = 0x8FA0BE
        const val EDGE = 0x24FFFFFF
    }
}
