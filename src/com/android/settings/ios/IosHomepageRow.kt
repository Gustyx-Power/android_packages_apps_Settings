/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settingslib.RestrictedTopLevelPreference
import com.android.settingslib.widget.AdaptiveIcon
import com.google.android.material.materialswitch.MaterialSwitch

/**
 * Binds the iOS-style homepage row (`homepage_preference_ios`).
 *
 * Row data travels in the preference extras so plain XML preferences, injected tiles and
 * [IosHomepagePreference] share one binder:
 * - [EXTRA_GLYPH_COLOR]: tint for the glyph inside the icon tile (color or `#RRGGBB`).
 * - [EXTRA_STATUS]: short status shown before the chevron ("On", a network name, "80%").
 * - [EXTRA_SHOW_SUMMARY]: show the summary line under the title. Otherwise the summary is
 *   only shown for disabled (restricted) rows, where it explains why.
 * - [EXTRA_SWITCH_CHECKED]: present for switch rows; the switch replaces the chevron.
 */
object IosHomepageRow {

    const val EXTRA_GLYPH_COLOR = "ios_glyph_color"
    const val EXTRA_STATUS = "ios_status"
    const val EXTRA_SHOW_SUMMARY = "ios_show_summary"
    const val EXTRA_SWITCH_CHECKED = "ios_switch_checked"

    private const val STATUS_MAX_WIDTH_FRACTION = 0.4f

    @JvmStatic
    fun bind(holder: PreferenceViewHolder, preference: Preference) {
        val extras = preference.peekExtras()
        bindIcon(holder, glyphColor(extras))

        val summaryView = holder.findViewById(android.R.id.summary) as? TextView
        // Restricted rows keep explaining why they are blocked, even while still enabled.
        val showSummary = !preference.isEnabled ||
            (preference as? RestrictedTopLevelPreference)?.isDisabledByAdmin == true ||
            extras?.getBoolean(EXTRA_SHOW_SUMMARY, false) == true
        summaryView?.visibility =
            if (showSummary && !summaryView?.text.isNullOrEmpty()) View.VISIBLE else View.GONE

        val status = extras?.getCharSequence(EXTRA_STATUS)
        (holder.findViewById(R.id.ios_status) as? TextView)?.apply {
            text = status
            visibility = if (status.isNullOrEmpty()) View.GONE else View.VISIBLE
            maxWidth = (resources.displayMetrics.widthPixels * STATUS_MAX_WIDTH_FRACTION).toInt()
        }

        val isSwitchRow = extras?.containsKey(EXTRA_SWITCH_CHECKED) == true
        val checked = extras?.getBoolean(EXTRA_SWITCH_CHECKED, false) == true
        (holder.findViewById(R.id.ios_switch) as? MaterialSwitch)?.apply {
            visibility = if (isSwitchRow) View.VISIBLE else View.GONE
            isChecked = checked
            isEnabled = preference.isEnabled
        }
        (holder.itemView as? IosRowLayout)?.switchState = if (isSwitchRow) checked else null
        holder.findViewById(R.id.ios_chevron)?.visibility =
            if (isSwitchRow) View.GONE else View.VISIBLE

        val spoken = if (showSummary) summaryView?.text else status
        holder.itemView.contentDescription =
            listOfNotNull(preference.title, spoken).filter { it.isNotEmpty() }.joinToString(", ")
    }

    /**
     * XML `<extra android:value="#RRGGBB">` is parsed as a color and stored as an Int;
     * a value set from code may be a string.
     */
    private fun glyphColor(extras: Bundle?): Int? =
        @Suppress("DEPRECATION")
        when (val value = extras?.get(EXTRA_GLYPH_COLOR)) {
            is Int -> value
            is CharSequence -> Color.parseColor(value.toString())
            else -> null
        }

    private fun bindIcon(holder: PreferenceViewHolder, glyphColor: Int?) {
        val icon = holder.findViewById(android.R.id.icon) as? ImageView ?: return
        val drawable = icon.drawable
        if (drawable is AdaptiveIcon && drawable.numberOfLayers > 1) {
            // Injected tiles come with their own colored disc; keep only the glyph.
            icon.setImageDrawable(drawable.getDrawable(1))
        }
        icon.imageTintList = when {
            glyphColor != null -> ColorStateList.valueOf(glyphColor)
            drawable is AdaptiveIcon ->
                ColorStateList.valueOf(icon.context.getColor(R.color.ios_label_secondary))
            else -> null
        }
    }
}
