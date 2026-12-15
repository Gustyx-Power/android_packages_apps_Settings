/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.settings.SettingsEnums
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.util.AttributeSet
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settingslib.Utils

class IosGlassFragment : DashboardFragment() {
    override fun getLogTag() = "IosGlass"

    override fun getMetricsCategory() = SettingsEnums.DISPLAY

    override fun getPreferenceScreenResId() = R.xml.ios_glass_settings

    private val preview
        get() = requireNotNull(findPreference<IosGlassPreviewPreference>("ios_preview"))

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        preview.reset(
            savedInstanceState?.getInt(
                IosGlassIntensity.KEY,
                IosGlassIntensity.read(requireContext()),
            ) ?: IosGlassIntensity.read(requireContext())
        )
        findPreference<Preference>("ios_default")?.setOnPreferenceClickListener {
            preview.reset(IosGlassIntensity.DEFAULT)
            true
        }
        findPreference<Preference>("ios_apply")?.setOnPreferenceClickListener {
            IosGlassIntensity.save(requireContext(), preview.value)
            finish()
            true
        }
        findPreference<Preference>("ios_cancel")?.setOnPreferenceClickListener {
            finish()
            true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(IosGlassIntensity.KEY, preview.value)
        super.onSaveInstanceState(outState)
    }
}

class IosGlassPreviewPreference(context: Context, attrs: AttributeSet) :
    Preference(context, attrs) {
    init {
        layoutResource = R.layout.ios_glass_preview
    }

    var value = IosGlassIntensity.DEFAULT
        private set

    fun reset(percent: Int) {
        value = percent
        notifyChanged()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val bar = holder.findViewById(R.id.ios_glass_slider) as SeekBar
        val percent = holder.findViewById(R.id.ios_glass_percent) as TextView
        val preview = holder.findViewById(R.id.ios_glass_preview) as IosGlassPreview
        fun show(progress: Int) {
            percent.text = Utils.formatPercentage(progress)
            preview.intensity = progress
            preview.invalidate()
        }
        bar.progress = value
        show(value)
        bar.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(view: SeekBar) = Unit

                override fun onStopTrackingTouch(view: SeekBar) = Unit

                override fun onProgressChanged(view: SeekBar, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    value = progress
                    show(progress)
                }
            }
        )
    }
}

class IosGlassPreview(context: Context, attrs: AttributeSet) : View(context, attrs) {
    var intensity = IosGlassIntensity.DEFAULT
    private val light = IosThemePreview(context, false)
    private val dark = IosThemePreview(context, true)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val density = resources.displayMetrics.density
        val w = minOf(width * .44f, 112f * density)
        for (i in 0..1) {
            val sample = if (i == 0) light else dark
            val x = width * (0.25f + i * .5f)
            sample.setBounds((x - w / 2).toInt(), 0, (x + w / 2).toInt(), height)
            sample.draw(canvas)
            ink.color = if (i == 0) Color.WHITE else Color.BLACK
            ink.alpha = (255 * IosGlassIntensity.opacity(intensity, .7f, .46f, .94f)).toInt()
            val radius = 14f * density
            canvas.drawRoundRect(
                x - w * .42f,
                12f * density,
                x + w * .42f,
                40f * density,
                radius,
                radius,
                ink,
            )
            ink.color = if (i == 0) Color.BLACK else Color.WHITE
            canvas.drawRoundRect(
                x - w * .2f,
                24f * density,
                x + w * .2f,
                28f * density,
                radius,
                radius,
                ink,
            )
        }
    }
}
