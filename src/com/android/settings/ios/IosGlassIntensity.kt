/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.provider.Settings
import android.widget.Toolbar
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import kotlin.math.roundToInt

/** Belongs to the current user. The midpoint preserves the original glass colors. */
object IosGlassIntensity {
    const val DEFAULT = 50
    const val KEY = "glass_intensity"
    private const val SHARED_KEY = "henshin_glass_intensity"

    fun preferences(context: Context) =
        context
            .createDeviceProtectedStorageContext()
            .getSharedPreferences("ios_appearance", Context.MODE_PRIVATE)

    fun read(context: Context) = preferences(context).getInt(KEY, DEFAULT).coerceIn(0, 100)

    fun save(context: Context, value: Int) {
        preferences(context).edit().putInt(KEY, value.coerceIn(0, 100)).apply()
        publish(context)
    }

    /** SystemUI cannot read the preferences of Settings, but draws the same glass. */
    fun publish(context: Context) {
        val value = read(context)
        val resolver = context.contentResolver
        if (Settings.Secure.getInt(resolver, SHARED_KEY, DEFAULT) != value)
            Settings.Secure.putInt(resolver, SHARED_KEY, value)
    }

    fun opacity(value: Int, original: Float, clear: Float, opaque: Float): Float {
        val delta = (value - DEFAULT) / 50f
        return original + delta * (if (delta < 0) original - clear else opaque - original)
    }

    /** How much the glass blurs, in dp: the same curve as HenshinGlass.frost of SystemUI. */
    fun frost(value: Int): Float =
        if (value < DEFAULT) 5f + 9f * value / DEFAULT
        else 14f + 16f * (value - DEFAULT) / (100 - DEFAULT)

    /** The old intensity of a blur in dp, so that older readers of the setting stay in step. */
    fun intensity(blur: Float): Int =
        if (blur <= 14f) ((blur - 5f) / 9f * DEFAULT).roundToInt().coerceIn(0, 50)
        else (DEFAULT + (blur - 14f) / 16f * 50).roundToInt().coerceIn(50, 100)

    /** The corners of HenshinOS blocks: the same curve as HenshinGlass.corner of SystemUI. */
    fun corner(roundness: Int): Dp =
        if (roundness < GlassStyle.DEFAULT_CORNER)
            lerp(8.dp, 26.dp, roundness / GlassStyle.DEFAULT_CORNER.toFloat())
        else lerp(26.dp, 40.dp, (roundness - GlassStyle.DEFAULT_CORNER) / 50f)

    /** Adjust only the translucent fill, leaving text, rim and navigation glyph intact. */
    fun attach(fragment: SettingsPreferenceFragment) {
        val context = fragment.requireContext()
        if (!IosPages.isEnabled(context)) return
        val toolbar = fragment.activity?.findViewById<Toolbar>(R.id.action_bar)
        val callbacks =
            object : FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentStarted(fm: FragmentManager, f: Fragment) {
                    if (
                        f !is DialogFragment ||
                            f.targetFragment !== fragment && f.parentFragment !== fragment
                    )
                        return
                    val background =
                        f.dialog?.window?.decorView?.background as? GradientDrawable ?: return
                    if (background.color?.defaultColor != context.getColor(R.color.ios_alert_bg))
                        return
                    tint(context, background, R.color.ios_alert_bg)
                }
            }
        val manager = fragment.parentFragmentManager
        manager.registerFragmentLifecycleCallbacks(callbacks, true)
        fragment.viewLifecycleOwner.lifecycle.addObserver(
            object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onResume(owner: androidx.lifecycle.LifecycleOwner) {
                    val layers = toolbar?.navigationIcon?.mutate() as? LayerDrawable ?: return
                    val circle =
                        layers.findDrawableByLayerId(R.id.ios_back_circle) as? LayerDrawable
                            ?: return
                    val fill =
                        circle.findDrawableByLayerId(R.id.ios_glass_fill_layer) as? GradientDrawable
                            ?: return
                    tint(context, fill, R.color.ios_glass_fill)
                }

                override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) {
                    manager.unregisterFragmentLifecycleCallbacks(callbacks)
                }
            }
        )
    }

    private fun tint(context: Context, drawable: GradientDrawable, color: Int) {
        val original = context.getColor(color)
        val alpha = opacity(read(context), (original ushr 24) / 255f, .8f, 1f)
        drawable.mutate()
        drawable.setColor(
            androidx.core.graphics.ColorUtils.setAlphaComponent(
                original,
                (alpha * 255).roundToInt(),
            )
        )
    }
}
