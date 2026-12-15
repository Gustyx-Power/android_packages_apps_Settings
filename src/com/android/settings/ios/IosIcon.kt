/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.graphics.Color
import android.view.View
import android.widget.ImageView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.preference.Preference
import com.android.settings.R
import com.android.settingslib.widget.AdaptiveIcon

/** Binds the tile on the view only, keeping the preference's original icon for other consumers. */
object IosIcon {
    private class Spec(@DrawableRes val glyph: Int, @ColorRes val color: Int)

    // Private in DashboardFeatureProviderImpl.
    private const val TILE = "dashboard_tile_pref_"

    private val tiles =
        mapOf(
            "top_level_ios_airplane" to
                Spec(R.drawable.ios_glyph_airplane, R.color.ios_icon_orange),
            "top_level_ios_wifi" to Spec(R.drawable.ios_glyph_wifi, R.color.ios_icon_blue),
            "ios_wifi_header" to Spec(R.drawable.ios_glyph_wifi, R.color.ios_icon_blue),
            "ios_cellular_header" to Spec(R.drawable.ios_glyph_cellular, R.color.ios_icon_green),
            "top_level_ios_bluetooth" to
                Spec(R.drawable.ios_glyph_bluetooth, R.color.ios_icon_blue),
            "ios_bluetooth_header" to Spec(R.drawable.ios_glyph_bluetooth, R.color.ios_icon_blue),
            "top_level_ios_cellular" to Spec(R.drawable.ios_glyph_cellular, R.color.ios_icon_green),
            "top_level_ios_hotspot" to Spec(R.drawable.ios_glyph_hotspot, R.color.ios_icon_green),
            "tether_prefs_top_intro" to Spec(R.drawable.ios_glyph_hotspot, R.color.ios_icon_green),
            "top_level_network" to Spec(R.drawable.ios_glyph_network, R.color.ios_icon_blue),
            "top_level_connected_devices" to
                Spec(R.drawable.ios_glyph_devices, R.color.ios_icon_blue),
            "top_level_battery" to Spec(R.drawable.ios_glyph_battery, R.color.ios_icon_green),
            "top_level_system" to Spec(R.drawable.ios_glyph_general, R.color.ios_icon_gray),
            "top_level_accessibility" to
                Spec(R.drawable.ios_glyph_accessibility, R.color.ios_icon_blue),
            "top_level_ios_appearance" to
                Spec(R.drawable.ios_glyph_appearance, R.color.ios_icon_indigo),
            "top_level_display" to Spec(R.drawable.ios_glyph_display, R.color.ios_icon_blue),
            "top_level_wallpaper" to Spec(R.drawable.ios_glyph_wallpaper, R.color.ios_icon_sky),
            "top_level_communal" to Spec(R.drawable.ios_glyph_hub, R.color.ios_icon_indigo),
            "top_level_notifications" to Spec(R.drawable.ios_glyph_bell, R.color.ios_icon_red),
            "top_level_sound" to Spec(R.drawable.ios_glyph_sound, R.color.ios_icon_pink),
            "top_level_priority_modes" to Spec(R.drawable.ios_glyph_moon, R.color.ios_icon_indigo),
            "top_level_apps" to Spec(R.drawable.ios_glyph_apps, R.color.ios_icon_purple),
            "top_level_storage" to Spec(R.drawable.ios_glyph_storage, R.color.ios_icon_gray),
            "top_level_safety_center" to Spec(R.drawable.ios_glyph_safety, R.color.ios_icon_blue),
            "top_level_security" to Spec(R.drawable.ios_glyph_lock, R.color.ios_icon_blue),
            "top_level_privacy" to Spec(R.drawable.ios_glyph_privacy, R.color.ios_icon_blue),
            "top_level_location" to Spec(R.drawable.ios_glyph_location, R.color.ios_icon_blue),
            "top_level_emergency" to Spec(R.drawable.ios_glyph_emergency, R.color.ios_icon_red),
            "top_level_about_device" to Spec(R.drawable.ios_glyph_about, R.color.ios_icon_gray),
            "top_level_accounts_and_backup" to
                Spec(R.drawable.ios_glyph_account, R.color.ios_icon_gray),
            "top_level_supervision" to
                Spec(R.drawable.ios_glyph_supervision, R.color.ios_icon_orange),
            "top_level_support" to Spec(R.drawable.ios_glyph_support, R.color.ios_icon_blue),
            // Google services provide explicit key hints, independent of the activity alias.
            "top_level_google" to Spec(R.drawable.ios_glyph_google, R.color.ios_icon_blue),
            "top_level_wellbeing" to Spec(R.drawable.ios_glyph_wellbeing, R.color.ios_icon_green),
            "language_and_region_settings" to
                Spec(R.drawable.ios_glyph_network, R.color.ios_icon_blue),
            "vpn_settings" to Spec(R.drawable.ios_glyph_vpn, R.color.ios_icon_blue),
            "date_time_settings" to Spec(R.drawable.ios_glyph_time, R.color.ios_icon_blue),
            "ios_autofill" to Spec(R.drawable.ios_glyph_lock, R.color.ios_icon_indigo),
            "ios_google_account" to Spec(R.drawable.ios_glyph_google, R.color.ios_icon_blue),
            "manage_accounts_screen" to Spec(R.drawable.ios_glyph_account, R.color.ios_icon_blue),
            "ios_account_backup" to Spec(R.drawable.ios_glyph_backup, R.color.ios_icon_sky),
            "ios_account_users" to Spec(R.drawable.ios_glyph_profiles, R.color.ios_icon_purple),
            "ios_shutdown" to Spec(R.drawable.ios_glyph_power, R.color.ios_icon_red),
            "developer_options" to Spec(R.drawable.ios_glyph_developer, R.color.ios_icon_gray),
            // Injected tiles use DashboardFeatureProvider's key: the prefix and the activity name.
            "${TILE}org.lineageos.lineageparts.input.ButtonSettings" to
                Spec(R.drawable.ios_glyph_buttons, R.color.ios_icon_gray),
            "${TILE}org.lineageos.lineageparts.profiles.ProfilesSettings" to
                Spec(R.drawable.ios_glyph_profiles, R.color.ios_icon_purple),
            "${TILE}org.lineageos.lineageparts.statusbar.StatusBarSettings" to
                Spec(R.drawable.ios_glyph_statusbar, R.color.ios_icon_blue),
            "${TILE}com.android.settings.backup.UserBackupSettingsActivity" to
                Spec(R.drawable.ios_glyph_backup, R.color.ios_icon_sky),
        )

    fun bind(icon: ImageView, preference: Preference) {
        // The profile uses its own layout with a full-color user photo.
        if (preference is IosProfilePreference) return

        // A recycled ImageView may retain the tint applied to a previous provider icon.
        icon.imageTintList = null
        val spec = tiles[preference.key]
        icon.backgroundTintList =
            icon.context.getColorStateList(spec?.color ?: R.color.ios_icon_gray)
        // AndroidX hides the image until an injected tile's asynchronous icon load completes.
        // Leave visibility of the enclosing frame to HomepagePreferenceLayoutHelper.
        icon.visibility = View.VISIBLE
        if (spec != null) {
            icon.setImageResource(spec.glyph)
            return
        }

        val original = preference.icon
        when {
            original == null -> icon.setImageResource(R.drawable.ios_glyph_extension)
            original is AdaptiveIcon && original.numberOfLayers > 1 -> {
                // SettingsLib supplies a colored disc behind the glyph. Tint a private copy so
                // neither the preference nor a recycled ImageView carries that tint forward.
                val foreground = original.getDrawable(1)
                val copy = foreground.constantState?.newDrawable(icon.resources)?.mutate()
                icon.setImageDrawable(copy ?: foreground)
                // ImageView reapplies its cleared tint while assigning the drawable.
                copy?.setTint(Color.WHITE)
            }
            // Account providers can supply raw photos instead of a monochrome glyph.
            else -> icon.setImageDrawable(original)
        }
    }
}
