/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.AttributeSet
import android.widget.RadioButton
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R

/** The three styles of the status bar, each with a picture. The chosen one is in effect at once. */
class IosStatusStylePreference(context: Context, attrs: AttributeSet) :
    Preference(context, attrs) {

    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = notifyChanged()
        }

    init {
        layoutResource = R.layout.ios_status_style_picker
        isSelectable = false
        isPersistent = false
    }

    override fun onAttached() {
        super.onAttached()
        context.contentResolver.registerContentObserver(uri, false, observer)
    }

    override fun onDetached() {
        context.contentResolver.unregisterContentObserver(observer)
        super.onDetached()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val chosen = chosenStyle()
        for ((style, id) in
            listOf(
                STYLE_HENSHIN to R.id.ios_status_henshin,
                STYLE_IOS to R.id.ios_status_ios,
                STYLE_OEM to R.id.ios_status_oem,
            )) {
            (holder.findViewById(id) as RadioButton).apply {
                isChecked = chosen == style
                setCompoundDrawablesWithIntrinsicBounds(
                    null,
                    IosStatusBarPreview(context, style),
                    null,
                    IosSelectionMark(context, chosen == style),
                )
                setOnClickListener {
                    if (chosenStyle() != style) {
                        Settings.Secure.putInt(context.contentResolver, KEY, style)
                        notifyChanged()
                    }
                }
            }
        }
    }

    private fun chosenStyle(): Int = Settings.Secure.getInt(context.contentResolver, KEY, 0)

    private val uri: Uri = Settings.Secure.getUriFor(KEY)

    private companion object {
        /** SystemUI reads it. */
        const val KEY = "henshin_status_style"
        const val STYLE_HENSHIN = 0
        const val STYLE_IOS = 1
        const val STYLE_OEM = 2
    }
}

/** A small status bar drawn as the style shows it. */
internal class IosStatusBarPreview(context: Context, private val style: Int) :
    IosPreviewDrawable(context, 88, 22) {
    private val isDark =
        context.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
    private val inkColor = if (isDark) Color.WHITE else Color.BLACK
    private val battery =
        Path().apply {
            addRoundRect(64f, 8f, 80f, 15f, 2f, 2f, Path.Direction.CW)
        }

    override fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 88f, bounds.height() / 22f)
        ink.color = inkColor
        ink.style = Paint.Style.FILL
        val time =
            when (style) {
                1 -> 8f
                2 -> 40f
                else -> 8f
            }
        canvas.drawRoundRect(time, 8f, time + 14f, 11f, 2f, 2f, ink)
        // The battery, and on iOS the pill around it.
        if (style == 1) {
            ink.color = (inkColor and 0x00FFFFFF) or 0x30000000
            canvas.drawRoundRect(60f, 5f, 84f, 18f, 7f, 7f, ink)
            ink.color = inkColor
        }
        canvas.drawPath(battery, ink)
        // The icons.
        ink.color = (inkColor and 0x00FFFFFF) or 0xB0000000.toInt()
        for (i in 0 until 3) {
            val x = 48f + 5f * i
            canvas.drawCircle(x, 11f, 1.4f, ink)
        }
        canvas.restore()
    }
}
