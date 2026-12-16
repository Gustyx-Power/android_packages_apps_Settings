/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.graphics.Color
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.preference.Preference
import com.android.settings.R
import com.android.settingslib.widget.AdaptiveIcon
import kotlin.math.roundToInt

/** A row that keeps the shape of its own icon, in white on a tile of [tileColor]. */
interface IosTileRow {
    @get:ColorRes val tileColor: Int
}

/** Binds the tile on the view only, keeping the preference's original icon for other consumers. */
object IosIcon {
    private class Spec(@DrawableRes val glyph: Int, @ColorRes val color: Int)

    /** Draw the icon of the row itself in white. */
    private const val OWN_GLYPH = 0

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
            "top_level_ios_screen_time" to
                Spec(R.drawable.ios_glyph_hourglass, R.color.ios_icon_indigo),
            "ios_screen_time_header" to
                Spec(R.drawable.ios_glyph_hourglass, R.color.ios_icon_indigo),
            "top_level_apps" to Spec(R.drawable.ios_glyph_apps, R.color.ios_icon_purple),
            "top_level_storage" to Spec(R.drawable.ios_glyph_storage, R.color.ios_icon_gray),
            "ios_update_file" to Spec(R.drawable.ios_glyph_storage, R.color.ios_icon_gray),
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

    /** Rows of the pages below the homepage. Other rows there keep the icon they came with. */
    private val rows =
        mapOf(
            "internet_settings" to Spec(R.drawable.ios_glyph_wifi, R.color.ios_icon_blue),
            "mobile_network_list" to Spec(R.drawable.ios_glyph_cellular, R.color.ios_icon_green),
            "airplane_mode_on" to Spec(R.drawable.ios_glyph_airplane, R.color.ios_icon_orange),
            "tether_settings" to Spec(R.drawable.ios_glyph_hotspot, R.color.ios_icon_green),
            "restrict_background_parent_entry" to
                Spec(R.drawable.ios_glyph_datasaver, R.color.ios_icon_green),
            "vpn_settings" to Spec(R.drawable.ios_glyph_vpn, R.color.ios_icon_blue),
            "private_dns_settings" to Spec(R.drawable.ios_glyph_lock, R.color.ios_icon_indigo),
            "text_reading_options_in_a11y" to
                Spec(R.drawable.ios_glyph_textsize, R.color.ios_icon_blue),
            "accessibility_color_and_motion" to
                Spec(R.drawable.ios_glyph_droplet, R.color.ios_icon_pink),
            "reduce_bright_colors_preference" to
                Spec(R.drawable.ios_glyph_dim, R.color.ios_icon_blue),
            "magnification_preference_screen" to
                Spec(R.drawable.ios_glyph_magnify, R.color.ios_icon_blue),
            "tap_assistance_preference_screen" to
                Spec(R.drawable.ios_glyph_time, R.color.ios_icon_blue),
            "system_controls_preference_screen" to
                Spec(R.drawable.ios_glyph_general, R.color.ios_icon_gray),
            "vibration_preference_screen" to
                Spec(R.drawable.ios_glyph_vibrate, R.color.ios_icon_pink),
            "pointer_and_touchpad" to Spec(R.drawable.ios_glyph_pointer, R.color.ios_icon_gray),
            "physical_keyboard_a11y" to Spec(R.drawable.ios_glyph_keyboard, R.color.ios_icon_gray),
            "captioning_preference_screen" to
                Spec(R.drawable.ios_glyph_caption, R.color.ios_icon_indigo),
            "live_caption" to Spec(R.drawable.ios_glyph_caption, R.color.ios_icon_blue),
            "toggle_audio_description" to Spec(R.drawable.ios_glyph_sound, R.color.ios_icon_pink),
            "flash_notifications_preference_accessibility" to
                Spec(R.drawable.ios_glyph_flash, R.color.ios_icon_orange),
            "hearing_aid_preference" to Spec(R.drawable.ios_glyph_hearing, R.color.ios_icon_blue),
            "audio_adjustment_preference_screen" to
                Spec(R.drawable.ios_glyph_sliders, R.color.ios_icon_blue),
            "disability_support" to Spec(R.drawable.ios_glyph_support, R.color.ios_icon_blue),
            "daltonizer_preference" to Spec(R.drawable.ios_glyph_droplet, R.color.ios_icon_pink),
            "toggle_inversion_preference" to
                Spec(R.drawable.ios_glyph_appearance, R.color.ios_icon_gray),
            "dark_ui_mode_accessibility" to
                Spec(R.drawable.ios_glyph_moon, R.color.ios_icon_indigo),
            "disable_window_blurs" to Spec(R.drawable.ios_glyph_display, R.color.ios_icon_blue),
            "animator_duration_scale" to Spec(R.drawable.ios_glyph_motion, R.color.ios_icon_green),
            "ios_screen_time_timers" to
                Spec(R.drawable.ios_glyph_hourglass, R.color.ios_icon_orange),
            "ios_screen_time_bedtime" to Spec(R.drawable.ios_glyph_moon, R.color.ios_icon_indigo),
            "ios_screen_time_focus" to Spec(R.drawable.ios_glyph_privacy, R.color.ios_icon_purple),
            "ios_screen_time_parents" to
                Spec(R.drawable.ios_glyph_supervision, R.color.ios_icon_blue),
            "connected_usb" to Spec(R.drawable.ios_glyph_usb, R.color.ios_icon_gray),
            "add_bt_devices" to Spec(R.drawable.ios_glyph_plus, R.color.ios_icon_blue),
            // Injected by the supervision app with these key hints.
            "supervision.features.daily_limit" to
                Spec(R.drawable.ios_glyph_hourglass, R.color.ios_icon_indigo),
            "supervision.features.app_limits" to
                Spec(R.drawable.ios_glyph_apps, R.color.ios_icon_orange),
            "supervision.features.downtime" to
                Spec(R.drawable.ios_glyph_moon, R.color.ios_icon_indigo),
            "supervision_app_store_filters" to
                Spec(R.drawable.ios_glyph_extension, R.color.ios_icon_blue),
            "supervision_web_content_filters" to
                Spec(R.drawable.ios_glyph_network, R.color.ios_icon_sky),
            // The choices of the screen lock keep the shapes of Android, which show what they do.
            "unlock_set_off" to Spec(OWN_GLYPH, R.color.ios_icon_gray),
            "unlock_set_none" to Spec(OWN_GLYPH, R.color.ios_icon_green),
            "unlock_set_pattern" to Spec(OWN_GLYPH, R.color.ios_icon_indigo),
            "unlock_set_pin" to Spec(OWN_GLYPH, R.color.ios_icon_blue),
            "unlock_set_password" to Spec(OWN_GLYPH, R.color.ios_icon_orange),
            "lock_pattern_size_3" to Spec(OWN_GLYPH, R.color.ios_icon_indigo),
            "lock_pattern_size_4" to Spec(OWN_GLYPH, R.color.ios_icon_indigo),
            "lock_pattern_size_5" to Spec(OWN_GLYPH, R.color.ios_icon_indigo),
            "lock_pattern_size_6" to Spec(OWN_GLYPH, R.color.ios_icon_indigo),
            "security_settings_face_remove" to
                Spec(R.drawable.ios_glyph_face, R.color.ios_icon_green),
            "security_settings_face_enroll" to
                Spec(R.drawable.ios_glyph_plus, R.color.ios_icon_blue),
            "ios_team_llm" to Spec(R.drawable.ios_glyph_sparkle, R.color.ios_icon_indigo),
            "ios_team_unofficial" to Spec(R.drawable.ios_glyph_legal, R.color.ios_icon_gray),
            "ios_team_aosp" to Spec(R.drawable.ios_glyph_developer, R.color.ios_icon_green),
            "ios_team_backdrop" to Spec(R.drawable.ios_glyph_appearance, R.color.ios_icon_sky),
            "ios_screen_time_wellbeing" to
                Spec(R.drawable.ios_glyph_wellbeing, R.color.ios_icon_green),
        )

    /** The homepage tile of Digital Wellbeing, which [IosScreenTimeFragment] replaces. */
    const val WELLBEING_TILE = "top_level_wellbeing"

    /** Shows the signal strength, so its own icon is drawn on the tile. */
    private const val INTERNET = "internet_settings"

    private const val TILE_DP = 30f
    private const val GLYPH_DP = 20f
    private const val DISABLED_ALPHA = 102

    /**
     * Draws the tile inside the icon view of an expressive SettingsLib row.
     *
     * Only the drawable changes, and the row sets that on every bind, so a recycled view needs no
     * cleanup. Rows without an icon stay without one.
     */
    fun bindRow(icon: ImageView, preference: Preference) {
        val original = preference.icon ?: return
        val spec = rows[preference.key]
        val color = spec?.color ?: (preference as? IosTileRow)?.tileColor ?: return
        val context = icon.context
        val background = context.getDrawable(R.drawable.ios_icon_tile)?.mutate() ?: return
        background.setTint(context.getColor(color))
        val own =
            original
                .takeIf { spec == null || spec.glyph == OWN_GLYPH || preference.key == INTERNET }
                ?.constantState
                ?.newDrawable(icon.resources)
                ?.mutate()
                ?.apply {
                    level = original.level
                    setTint(Color.WHITE)
                }
        val glyph = own ?: spec?.let { context.getDrawable(it.glyph)?.mutate() } ?: return
        val density = icon.resources.displayMetrics.density
        val tileSize = (TILE_DP * density).roundToInt()
        val glyphSize = (GLYPH_DP * density).roundToInt()
        icon.setImageDrawable(
            LayerDrawable(arrayOf(background, glyph)).apply {
                setLayerSize(0, tileSize, tileSize)
                setLayerSize(1, glyphSize, glyphSize)
                setLayerGravity(1, Gravity.CENTER)
                alpha = if (preference.isEnabled) 255 else DISABLED_ALPHA
            }
        )
    }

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
