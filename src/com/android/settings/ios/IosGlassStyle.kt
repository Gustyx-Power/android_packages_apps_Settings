/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

// The same model as GlassStyle of SystemUI, which reads what Settings writes. The two apps do not
// share classes, so the one place of the text is kept the same here by hand.

package com.android.settings.ios

/**
 * What the glass of HenshinOS is made of. It is kept as one JSON object under
 * [henshin_glass_style], so that Settings can describe it in one place and SystemUI reads it in
 * one place. Every value has a bound, because the text comes from a shared setting.
 *
 * The colors are ARGB, and null means the color of the theme, so that day and night stay right
 * until the user chooses a color.
 */
data class GlassStyle(
    /** How round the blocks are, from square to round. */
    val corner: Int = DEFAULT_CORNER,
    /** How much the glass blurs what is behind it, in dp. */
    val blur: Float = 14f,
    val saturation: Float = 1.5f,
    /** Added to the colors, from darker to lighter. */
    val brightness: Float = 0f,
    /** 1 is as it is. */
    val contrast: Float = 1f,
    val tint: Int? = null,
    /** How much of the tint is drawn, 1 being all of it. */
    val tintAlpha: Float = 1f,
    /** The ground of a block. Null is the ground of the theme. */
    val surfaceColor: Int? = null,
    val refractionHeight: Float = 16f,
    val refractionAmount: Float = 32f,
    val depth: Boolean = false,
    val chromaticAberration: Boolean = false,
    val highlight: Boolean = true,
    val highlightWidth: Float = 1f,
    val highlightBlur: Float = .5f,
    val highlightAlpha: Float = 1f,
    /** The light of the edge. Null is the light of the theme. */
    val highlightColor: Int? = null,
    val border: Boolean = true,
    val borderAlpha: Float = 1f,
    /** The edge of a block. Null is the edge of the theme. */
    val borderColor: Int? = null,
    val shadow: Boolean = true,
    val shadowRadius: Float = 14f,
    val shadowOffset: Float = 3f,
    val shadowAlpha: Float = .1f,
    val shadowColor: Int? = null,
    /** The scale of a block while it is pressed. */
    val pressScale: Float = 1f,
    /** How far a pressed block sinks, in dp. */
    val pressDepth: Float = 1f,
    val elastic: Boolean = true,
    /** How far a drag moves a page, 1 being as it is. */
    val dragResponsiveness: Float = 1f,
    /** The stiffness and damping of the spring of a press. */
    val stiffness: Float = 380f,
    val damping: Float = 1f,
    val touchHighlight: Boolean = true,
) {
    /** Which preset this is, or [GlassPreset.Custom] once any value differs. */
    val preset: GlassPreset
        get() =
            when (this) {
                Liquid -> GlassPreset.Liquid
                Vibrant -> GlassPreset.Vibrant
                Gaussian -> GlassPreset.Gaussian
                else -> GlassPreset.Custom
            }

    /** The style as the text of the setting. */
    fun toText(): String =
        buildString {
            append('{')
            fun field(name: String, value: Any?) {
                if (length > 1) append(',')
                append('"').append(name).append("\":")
                when (value) {
                    null -> append("null")
                    is String -> append('"').append(value).append('"')
                    else -> append(value)
                }
            }
            field("preset", preset.key)
            field("corner", corner)
            field("blur", blur)
            field("saturation", saturation)
            field("brightness", brightness)
            field("contrast", contrast)
            field("tint", tint)
            field("tintAlpha", tintAlpha)
            field("surfaceColor", surfaceColor)
            field("refractionHeight", refractionHeight)
            field("refractionAmount", refractionAmount)
            field("depth", depth)
            field("chromaticAberration", chromaticAberration)
            field("highlight", highlight)
            field("highlightWidth", highlightWidth)
            field("highlightBlur", highlightBlur)
            field("highlightAlpha", highlightAlpha)
            field("highlightColor", highlightColor)
            field("border", border)
            field("borderAlpha", borderAlpha)
            field("borderColor", borderColor)
            field("shadow", shadow)
            field("shadowRadius", shadowRadius)
            field("shadowOffset", shadowOffset)
            field("shadowAlpha", shadowAlpha)
            field("shadowColor", shadowColor)
            field("pressScale", pressScale)
            field("pressDepth", pressDepth)
            field("elastic", elastic)
            field("dragResponsiveness", dragResponsiveness)
            field("stiffness", stiffness)
            field("damping", damping)
            field("touchHighlight", touchHighlight)
            append('}')
        }

    companion object {
        const val KEY = "henshin_glass_style"
        const val DEFAULT_CORNER = 50
        const val MAX_BLUR = 40f
        const val MIN_SATURATION = 0f
        const val MIN_PRESS_SCALE = .8f
        const val MAX_PRESS_SCALE = 1.2f
        const val MIN_STIFFNESS = 50f

        /** The glass as it was before it could be changed. */
        val Liquid = GlassStyle()

        /** More color, a thinner tint, a firmer edge and more refraction. */
        val Vibrant =
            GlassStyle(
                saturation = 2f,
                tintAlpha = .65f,
                highlightWidth = 1.5f,
                refractionHeight = 20f,
                refractionAmount = 40f,
            )

        /** Only a blur: no refraction, no edge, and soft shadows. */
        val Gaussian =
            GlassStyle(
                blur = 24f,
                saturation = 1f,
                refractionHeight = 0f,
                refractionAmount = 0f,
                highlight = false,
                shadowRadius = 20f,
                shadowOffset = 6f,
                shadowAlpha = .06f,
            )

        /** The presets by their name in the text, and [Liquid] for anything else. */
        fun preset(key: String?): GlassStyle =
            when (key) {
                GlassPreset.Vibrant.key -> Vibrant
                GlassPreset.Gaussian.key -> Gaussian
                else -> Liquid
            }

        /** The style in the text, or [Liquid] when the text is empty or broken. */
        fun parse(text: String): GlassStyle {
            if (text.isBlank()) return Liquid
            val values =
                try {
                    Json.readObject(text)
                } catch (_: Exception) {
                    return Liquid
                }
            val base = preset(values["preset"] as? String)
            fun number(name: String, fallback: Float, from: Float, to: Float) =
                ((values[name] as? Number)?.toFloat() ?: fallback).coerceIn(from, to)
            fun color(name: String, fallback: Int?) =
                when (val value = values[name]) {
                    null -> fallback
                    is Number -> value.toInt()
                    else -> fallback
                }
            fun flag(name: String, fallback: Boolean) = (values[name] as? Boolean) ?: fallback
            return GlassStyle(
                corner = number("corner", base.corner.toFloat(), 0f, 100f).toInt(),
                blur = number("blur", base.blur, 0f, MAX_BLUR),
                saturation = number("saturation", base.saturation, MIN_SATURATION, 3f),
                brightness = number("brightness", base.brightness, -1f, 1f),
                contrast = number("contrast", base.contrast, .5f, 1.5f),
                tint = color("tint", base.tint),
                tintAlpha = number("tintAlpha", base.tintAlpha, 0f, 1f),
                surfaceColor = color("surfaceColor", base.surfaceColor),
                refractionHeight = number("refractionHeight", base.refractionHeight, 0f, 60f),
                refractionAmount = number("refractionAmount", base.refractionAmount, 0f, 80f),
                depth = flag("depth", base.depth),
                chromaticAberration =
                    flag("chromaticAberration", base.chromaticAberration),
                highlight = flag("highlight", base.highlight),
                highlightWidth = number("highlightWidth", base.highlightWidth, 0f, 4f),
                highlightBlur = number("highlightBlur", base.highlightBlur, 0f, 8f),
                highlightAlpha = number("highlightAlpha", base.highlightAlpha, 0f, 1f),
                highlightColor = color("highlightColor", base.highlightColor),
                border = flag("border", base.border),
                borderAlpha = number("borderAlpha", base.borderAlpha, 0f, 1f),
                borderColor = color("borderColor", base.borderColor),
                shadow = flag("shadow", base.shadow),
                shadowRadius = number("shadowRadius", base.shadowRadius, 0f, 40f),
                shadowOffset = number("shadowOffset", base.shadowOffset, -20f, 20f),
                shadowAlpha = number("shadowAlpha", base.shadowAlpha, 0f, .6f),
                shadowColor = color("shadowColor", base.shadowColor),
                pressScale =
                    number("pressScale", base.pressScale, MIN_PRESS_SCALE, MAX_PRESS_SCALE),
                pressDepth = number("pressDepth", base.pressDepth, 0f, 8f),
                elastic = flag("elastic", base.elastic),
                dragResponsiveness =
                    number("dragResponsiveness", base.dragResponsiveness, .2f, 2f),
                stiffness = number("stiffness", base.stiffness, MIN_STIFFNESS, 2000f),
                damping = number("damping", base.damping, .1f, 2f),
                touchHighlight = flag("touchHighlight", base.touchHighlight),
            )
        }
    }
}

enum class GlassPreset(val key: String) {
    Liquid("liquid"),
    Vibrant("vibrant"),
    Gaussian("gaussian"),
    Custom("custom"),
}

/**
 * Enough of JSON to read one flat object of the style: strings, numbers, true, false and null.
 * The style is stored as such an object, and this keeps the reading free of Android, so that it
 * can be tested on the host.
 */
private object Json {
    fun readObject(text: String): Map<String, Any?> = Reader(text).readObject()

    private class Reader(private val text: String) {
        private var at = 0

        fun readObject(): Map<String, Any?> {
            skip()
            take('{')
            val values = LinkedHashMap<String, Any?>()
            skip()
            if (peek() == '}') {
                at++
                return values
            }
            while (true) {
                skip()
                val name = readString()
                skip()
                take(':')
                skip()
                values[name] = readValue()
                skip()
                when (take()) {
                    ',' -> continue
                    '}' -> return values
                    else -> throw IllegalArgumentException("Not a comma or a brace at $at")
                }
            }
        }

        private fun readValue(): Any? {
            skip()
            return when (peek()) {
                '"' -> readString()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> readNumber()
            }
        }

        private fun readString(): String {
            take('"')
            val out = StringBuilder()
            while (true) {
                when (val c = take()) {
                    '"' -> return out.toString()
                    '\\' ->
                        when (val escaped = take()) {
                            '"', '\\', '/' -> out.append(escaped)
                            'n' -> out.append('\n')
                            't' -> out.append('\t')
                            'r' -> out.append('\r')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'u' -> {
                                val hex = text.substring(at, at + 4)
                                at += 4
                                out.append(hex.toInt(16).toChar())
                            }
                            else -> throw IllegalArgumentException("Bad escape $escaped")
                        }
                    else -> out.append(c)
                }
            }
        }

        private fun readNumber(): Double {
            val start = at
            if (peek() == '-') at++
            while (at < text.length && (text[at].isDigit() || text[at] in ".eE+-")) at++
            if (start == at) throw IllegalArgumentException("Not a value at $at")
            return text.substring(start, at).toDouble()
        }

        private fun literal(word: String, value: Any?): Any? {
            if (!text.startsWith(word, at)) throw IllegalArgumentException("Not $word at $at")
            at += word.length
            return value
        }

        private fun skip() {
            while (at < text.length && text[at].isWhitespace()) at++
        }

        private fun peek(): Char {
            if (at >= text.length) throw IllegalArgumentException("The text ends early")
            return text[at]
        }

        private fun take(): Char = peek().also { at++ }

        private fun take(wanted: Char) {
            if (take() != wanted) throw IllegalArgumentException("Wanted $wanted at ${at - 1}")
        }
    }
}
