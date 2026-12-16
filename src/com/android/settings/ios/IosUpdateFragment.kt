/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemProperties
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.format.DateFormat
import android.text.format.Formatter
import android.text.style.BulletSpan
import android.util.AttributeSet
import android.view.View
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.DeviceInfoUtils
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.android.settingslib.widget.NormalPaddingMixin
import java.text.NumberFormat
import java.util.Date

/** Software Update of HenshinOS. */
@SearchIndexable
class IosUpdateFragment : DashboardFragment() {
    override fun getLogTag() = "IosUpdate"

    override fun getMetricsCategory() = SettingsEnums.SETTINGS_SYSTEM_CATEGORY

    override fun getPreferenceScreenResId() = R.xml.ios_update

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        val context = requireContext()
        findPreference<Preference>("ios_update_news")?.apply {
            title = getString(R.string.ios_update_news_title, IosHenshinVersion.name)
            summary = bullets(getString(R.string.ios_update_news))
        }
        fun value(key: String, text: CharSequence?) {
            findPreference<Preference>(key)?.summary = text
        }
        value("ios_update_android", Build.VERSION.RELEASE_OR_CODENAME)
        value("ios_update_patch", DeviceInfoUtils.getSecurityPatch())
        value("ios_update_base", SystemProperties.get("ro.lineage.build.version"))
        value("ios_update_built", DateFormat.getMediumDateFormat(context).format(Date(Build.TIME)))
        // Installing a file still needs the updater of LineageOS.
        findPreference<Preference>("ios_update_file")?.apply {
            intent = Intent(Intent.ACTION_MAIN).setClassName(UPDATER, "$UPDATER.UpdatesActivity")
            val found = context.packageManager.resolveActivity(intent!!, 0) != null
            isVisible = found
            findPreference<Preference>("ios_update_file_note")?.isVisible = found
        }
    }

    /** Each line of [text] as an item whose further lines are indented as well. */
    private fun bullets(text: String): CharSequence {
        val density = resources.displayMetrics.density
        val gap = (8 * density).toInt()
        val radius = (2 * density).toInt()
        val color = requireContext().getColor(R.color.ios_detail)
        return SpannableStringBuilder().apply {
            text.lines().forEachIndexed { index, line ->
                if (index > 0) append('\n')
                append(line, BulletSpan(gap, color, radius), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        findPreference<IosUpdateHeroPreference>("ios_update_hero")?.state = IosUpdateService.state()
    }

    companion object {
        private const val UPDATER = "org.lineageos.updater"

        @JvmField val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.ios_update)
    }
}

/**
 * The stage of the update page. The ring around the mark is also the progress: the light circles
 * while a check runs, and the ring fills up during a download.
 */
class IosUpdateHeroPreference(context: Context, attrs: AttributeSet? = null) :
    Preference(context, attrs), GroupSectionDividerMixin, NormalPaddingMixin {
    private var root: View? = null

    var state: IosUpdateState = IosUpdateState.Unavailable
        set(value) {
            field = value
            root?.let(::show)
        }

    init {
        layoutResource = R.layout.ios_update_hero
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val card = holder.itemView.requireViewById<View>(R.id.ios_update_card)
        if (card.background == null) {
            card.background = IosHenshinSky(context.resources.displayMetrics.density, SKY_REACH)
        }
        root = holder.itemView
        show(holder.itemView)
    }

    private fun show(root: View) {
        val state = state
        val preview = IosUpdateService.isPreview()
        root.requireViewById<IosHenshinMark>(R.id.ios_henshin_mark).apply {
            progress = (state as? IosUpdateState.Downloading)?.progress
            circling = state == IosUpdateState.Checking
        }
        root.requireViewById<TextView>(R.id.ios_update_version).text =
            context.getString(R.string.ios_update_version, versionOf(state))
        root.requireViewById<TextView>(R.id.ios_update_status).text = statusOf(state)
        root.requireViewById<View>(R.id.ios_update_preview).visibility =
            if (preview) View.VISIBLE else View.GONE
        root.requireViewById<TextView>(R.id.ios_update_action).apply {
            setText(actionOf(state))
            isEnabled = preview && state != IosUpdateState.Checking
            setOnClickListener {
                this@IosUpdateHeroPreference.state = IosUpdateService.previewNext(state)
            }
        }
    }

    private fun versionOf(state: IosUpdateState): String =
        when (state) {
            is IosUpdateState.Available -> state.version
            is IosUpdateState.Downloading -> state.version
            is IosUpdateState.Ready -> state.version
            else -> IosHenshinVersion.name
        }

    private fun statusOf(state: IosUpdateState): String =
        when (state) {
            IosUpdateState.Unavailable -> context.getString(R.string.ios_update_unavailable)
            IosUpdateState.Checking -> context.getString(R.string.ios_update_checking)
            IosUpdateState.Latest -> context.getString(R.string.ios_update_latest)
            IosUpdateState.Failed -> context.getString(R.string.ios_update_failed)
            is IosUpdateState.Available ->
                context.getString(
                    R.string.ios_update_available,
                    Formatter.formatShortFileSize(context, state.bytes),
                )
            is IosUpdateState.Downloading ->
                context.getString(
                    R.string.ios_update_downloading,
                    NumberFormat.getPercentInstance().format(state.progress),
                )
            is IosUpdateState.Ready -> context.getString(R.string.ios_update_ready)
        }

    private fun actionOf(state: IosUpdateState): Int =
        when (state) {
            is IosUpdateState.Available -> R.string.ios_update_action_download
            is IosUpdateState.Downloading -> R.string.ios_update_action_cancel
            is IosUpdateState.Ready -> R.string.ios_update_action_restart
            IosUpdateState.Failed -> R.string.ios_update_action_retry
            else -> R.string.ios_update_action_check
        }

    private companion object {
        const val SKY_REACH = .86f
    }
}
