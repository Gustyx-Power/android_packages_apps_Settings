/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatSpinner
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.wifi.ConnectedWifiEntryPreference
import com.android.settings.wifi.LongPressWifiEntryPreference
import com.android.wifitrackerlib.HotspotNetworkEntry
import com.android.wifitrackerlib.WifiEntry
import kotlin.math.max
import kotlin.math.min

/** A row whose bands and nearest mark come from [IosWifiScanner]. */
interface IosWifiRow {
    val entry: WifiEntry
    val air: IosWifiAir?

    fun setAir(air: IosWifiAir?, isNearest: Boolean)
}

/** A network that can be joined. */
class IosWifiEntryPreference(context: Context, entry: WifiEntry, fragment: Fragment) :
    LongPressWifiEntryPreference(context, entry, fragment), IosWifiRow {
    private val binder = IosWifiRowBinder(this)
    private var onInfo: Runnable? = null

    override val entry: WifiEntry
        get() = wifiEntry

    override val air: IosWifiAir?
        get() = binder.air

    init {
        layoutResource = R.layout.ios_wifi_row
        widgetLayoutResource = 0
    }

    /** The "i" at the end of the row. */
    fun setOnInfoClick(listener: Runnable) {
        onInfo = listener
    }

    override fun setAir(air: IosWifiAir?, isNearest: Boolean) {
        if (binder.set(air, isNearest)) notifyChanged()
    }

    override fun onBindViewHolder(view: PreferenceViewHolder) {
        super.onBindViewHolder(view)
        binder.bind(view)
        view.findViewById(R.id.settings_button)?.setOnClickListener { onInfo?.run() }
    }
}

/** The network in use, with a check. */
class IosConnectedWifiEntryPreference(context: Context, entry: WifiEntry, fragment: Fragment) :
    ConnectedWifiEntryPreference(context, entry, fragment), IosWifiRow {
    private val binder = IosWifiRowBinder(this)

    override val entry: WifiEntry
        get() = wifiEntry

    override val air: IosWifiAir?
        get() = binder.air

    init {
        layoutResource = R.layout.ios_wifi_row
        widgetLayoutResource = 0
    }

    override fun setAir(air: IosWifiAir?, isNearest: Boolean) {
        if (binder.set(air, isNearest)) notifyChanged()
    }

    override fun onBindViewHolder(view: PreferenceViewHolder) {
        super.onBindViewHolder(view)
        binder.bind(view)
    }
}

/** Fills what [R.layout.ios_wifi_row] adds to the row of SettingsLib. */
private class IosWifiRowBinder(private val row: IosWifiRow) {
    var air: IosWifiAir? = null
        private set

    private var isNearest = false

    /** Returns whether the row looks different now. */
    fun set(newAir: IosWifiAir?, nearest: Boolean): Boolean {
        val isChanged = newAir?.bands != air?.bands || nearest != isNearest
        air = newAir
        isNearest = nearest
        return isChanged
    }

    fun bind(holder: PreferenceViewHolder) {
        val entry = row.entry
        val context = holder.itemView.context
        val state = entry.connectedState
        holder.findViewById(R.id.ios_wifi_state)?.isVisible =
            state != WifiEntry.CONNECTED_STATE_DISCONNECTED
        holder.findViewById(R.id.ios_wifi_check)?.isVisible =
            state == WifiEntry.CONNECTED_STATE_CONNECTED
        holder.findViewById(R.id.ios_wifi_connecting)?.isVisible =
            state == WifiEntry.CONNECTED_STATE_CONNECTING
        val bands = air?.bands.orEmpty()
        (holder.findViewById(R.id.ios_wifi_tags) as? IosWifiTags)?.show(bands, isNearest)

        val isDevice = entry is HotspotNetworkEntry
        (holder.findViewById(R.id.ios_wifi_signal) as? IosWifiSignalView)?.let {
            it.isVisible = !isDevice && entry.level >= 0
            it.level = entry.level
            it.setColor(
                context.getColor(if (isNearest) R.color.ios_wifi_nearest else R.color.ios_label)
            )
        }
        (holder.findViewById(R.id.ios_wifi_device) as? ImageView)?.let {
            it.isVisible = isDevice
            it.setImageDrawable(if (isDevice) (row as LongPressWifiEntryPreference).icon else null)
        }
        endIcons(holder.findViewById(R.id.wifi_end_icons) as? ViewGroup, entry)

        holder.findViewById(R.id.settings_button)?.contentDescription =
            context.getString(R.string.ios_wifi_info_of, entry.title)
        // The row reads its name, state, signal and security already.
        val tags = IosWifiTags.describe(context, bands, isNearest)
        if (tags.isNotEmpty()) {
            holder.itemView.contentDescription =
                TextUtils.concat(holder.itemView.contentDescription, ", ", tags)
        }
        // Colors of our own do not fade by themselves.
        val alpha = if ((row as LongPressWifiEntryPreference).isEnabled) 1f else DISABLED_ALPHA
        (holder.itemView as? ViewGroup)?.children?.forEach {
            if (it.id != R.id.settings_button) it.alpha = alpha
        }
    }

    /** WifiEntryPreference adds an outline of people for a shared network, and one of a lock. */
    private fun endIcons(icons: ViewGroup?, entry: WifiEntry) {
        if (icons == null) return
        val density = icons.resources.displayMetrics.density
        val hasLock =
            entry.security != WifiEntry.SECURITY_NONE && entry.security != WifiEntry.SECURITY_OWE
        val color = ColorStateList.valueOf(icons.context.getColor(R.color.ios_label))
        icons.children.forEachIndexed { index, view ->
            val icon = view as? ImageView ?: return@forEachIndexed
            val isLock = hasLock && index == icons.childCount - 1
            if (isLock) icon.setImageResource(R.drawable.ios_glyph_lock)
            val size = ((if (isLock) LOCK_DP else SHARED_DP) * density).toInt()
            icon.minimumWidth = 0
            icon.imageTintList = color
            icon.layoutParams =
                LinearLayout.LayoutParams(size, size).apply {
                    marginStart = if (index > 0) (6 * density).toInt() else 0
                }
        }
    }

    private companion object {
        const val LOCK_DP = 15
        const val SHARED_DP = 18
        const val DISABLED_ALPHA = .4f
    }
}

/**
 * The bands of a network as small labels, after a green one for the nearest network. They go on in
 * another line when the font is large.
 */
class IosWifiTags(context: Context, attrs: AttributeSet? = null) : ViewGroup(context, attrs) {
    private val gap = (GAP_DP * resources.displayMetrics.density).toInt()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val shown = children.filter { it.isVisible }
        shown.forEach { measureChild(it, widthMeasureSpec, heightMeasureSpec) }
        val room =
            if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) Int.MAX_VALUE
            else MeasureSpec.getSize(widthMeasureSpec)
        var width = 0
        var height = 0
        place(room) { view, x, y ->
            width = max(width, x + view.measuredWidth)
            height = max(height, y + view.measuredHeight)
        }
        setMeasuredDimension(
            resolveSize(width, widthMeasureSpec),
            resolveSize(height, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        place(width) { view, x, y ->
            val left = if (isRtl) width - x - view.measuredWidth else x
            view.layout(left, y, left + view.measuredWidth, y + view.measuredHeight)
        }
    }

    private fun place(room: Int, put: (View, Int, Int) -> Unit) {
        var x = 0
        var y = 0
        for (view in children.filter { it.isVisible }) {
            if (x > 0 && x + view.measuredWidth > room) {
                x = 0
                y += view.measuredHeight + gap
            }
            put(view, x, y)
            x += view.measuredWidth + gap
        }
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        color(R.id.ios_wifi_tag_nearest, R.color.ios_wifi_nearest)
        color(R.id.ios_wifi_tag_2, R.color.ios_wifi_band_2)
        color(R.id.ios_wifi_tag_5, R.color.ios_wifi_band_5)
        color(R.id.ios_wifi_tag_6, R.color.ios_wifi_band_6)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    private fun color(id: Int, colorRes: Int) {
        val tag = findViewById<TextView>(id)
        val color = context.getColor(colorRes)
        tag.setTextColor(color)
        TextViewCompat.setCompoundDrawableTintList(tag, ColorStateList.valueOf(color))
        tag.backgroundTintList =
            ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, BACKGROUND_ALPHA))
    }

    fun show(bands: List<IosWifiBand>, isNearest: Boolean) {
        findViewById<View>(R.id.ios_wifi_tag_nearest).isVisible = isNearest
        findViewById<View>(R.id.ios_wifi_tag_2).isVisible = IosWifiBand.GHZ_2_4 in bands
        findViewById<View>(R.id.ios_wifi_tag_5).isVisible = IosWifiBand.GHZ_5 in bands
        findViewById<View>(R.id.ios_wifi_tag_6).isVisible = IosWifiBand.GHZ_6 in bands
        isVisible = isNearest || bands.isNotEmpty()
    }

    companion object {
        private const val BACKGROUND_ALPHA = 34
        private const val GAP_DP = 5

        fun name(context: Context, band: IosWifiBand): String =
            context.getString(
                when (band) {
                    IosWifiBand.GHZ_2_4 -> R.string.wifi_band_24ghz
                    IosWifiBand.GHZ_5 -> R.string.wifi_band_5ghz
                    IosWifiBand.GHZ_6 -> R.string.wifi_band_6ghz
                }
            )

        fun describe(context: Context, bands: List<IosWifiBand>, isNearest: Boolean): String =
            (listOfNotNull(context.getString(R.string.ios_wifi_nearest).takeIf { isNearest }) +
                    bands.map { name(context, it) })
                .joinToString()
    }
}

/** The fan of iOS: a dot and two waves, of which the weak ones are faint. */
class IosWifiSignalView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val box = RectF()

    /** From [WifiEntry.WIFI_LEVEL_MIN] to [WifiEntry.WIFI_LEVEL_MAX]. */
    var level = 0
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    fun setColor(color: Int) {
        if (paint.color == color) return
        paint.color = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val color = paint.color
        val lit = if (level >= 3) 3 else level.coerceAtLeast(1)
        // All parts are cut from circles around the tip, with gaps between them.
        val reach = min(height.toFloat(), width / (2 * SIN))
        val x = width / 2f
        val y = (height + reach) / 2
        for (part in 0 until 3) {
            val inner = reach * INNER[part]
            val outer = reach * OUTER[part]
            path.rewind()
            box.set(x - outer, y - outer, x + outer, y + outer)
            path.arcTo(box, -90f - ANGLE, 2 * ANGLE, true)
            if (inner > 0f) {
                box.set(x - inner, y - inner, x + inner, y + inner)
                path.arcTo(box, -90f + ANGLE, -2 * ANGLE)
            } else {
                path.lineTo(x, y)
            }
            path.close()
            paint.color = if (part < lit) color else ColorUtils.setAlphaComponent(color, FAINT)
            canvas.drawPath(path, paint)
        }
        paint.color = color
    }

    private companion object {
        const val ANGLE = 44f
        const val SIN = .6947f
        const val FAINT = 60
        val INNER = floatArrayOf(0f, .43f, .75f)
        val OUTER = floatArrayOf(.32f, .64f, .97f)
    }
}

/** What is known about a network that has no page of details yet. */
object IosWifiInfo {

    @JvmStatic
    fun show(activity: Activity, row: IosWifiEntryPreference) {
        val entry = row.entry
        val dialog = AlertDialog.Builder(activity).setTitle(entry.title).create()
        val view = dialog.layoutInflater.inflate(R.layout.ios_wifi_info, null) as ViewGroup
        fun add(name: Int, value: CharSequence?) {
            if (value.isNullOrEmpty()) return
            val line = dialog.layoutInflater.inflate(R.layout.ios_wifi_info_row, view, false)
            line.requireViewById<TextView>(R.id.name).setText(name)
            line.requireViewById<TextView>(R.id.value).text = value
            view.addView(line)
        }
        val air = row.air
        add(R.string.wifi_frequency, air?.bands?.joinToString { IosWifiTags.name(activity, it) })
        val strength = activity.resources.getStringArray(R.array.wifi_signal).getOrNull(entry.level)
        add(
            R.string.wifi_signal,
            if (strength != null && air != null) {
                activity.getString(R.string.ios_wifi_strength, strength, air.rssi)
            } else {
                strength
            },
        )
        add(R.string.wifi_security, entry.getSecurityString(/* concise= */ false))
        add(R.string.wifi_type_title, entry.standardString)
        dialog.setView(view)
        dialog.setButton(AlertDialog.BUTTON_POSITIVE, activity.getText(android.R.string.ok)) { _, _
            ->
        }
        dialog.show()
    }
}

/** A choice as the value at the end of its row, instead of the button of SettingsLib. */
class IosValueSpinner(context: Context, attrs: AttributeSet? = null) :
    AppCompatSpinner(context, attrs) {

    /** The adapter of SettingsLib makes the same view for every page, so it is changed here. */
    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        val text = child as? TextView ?: return
        text.setPaddingRelative(0, 0, (ARROWS_DP * resources.displayMetrics.density).toInt(), 0)
        text.background = null
        text.setTextColor(context.getColor(R.color.ios_detail))
        text.textSize = TEXT_SP
        text.typeface = Typeface.DEFAULT
        text.isSingleLine = false
        text.maxLines = 2
        text.ellipsize = TextUtils.TruncateAt.END
        text.gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }

    private companion object {
        const val ARROWS_DP = 10
        const val TEXT_SP = 16f
    }
}

/** The top of the page that asks for a password: which network this is about. */
object IosWifiJoin {

    /** Does nothing on the Android layout. */
    @JvmStatic
    fun show(activity: Activity, root: View, entry: WifiEntry) {
        val header = root.findViewById<View>(R.id.ios_wifi_join) ?: return
        header.isVisible = true
        val needsPassword =
            entry.security == WifiEntry.SECURITY_PSK ||
                entry.security == WifiEntry.SECURITY_SAE ||
                entry.security == WifiEntry.SECURITY_WEP
        header.requireViewById<TextView>(R.id.ios_wifi_join_title).text =
            activity.getString(
                if (needsPassword) R.string.ios_wifi_enter_password else R.string.ios_wifi_join,
                entry.title,
            )
        val air = IosWifiScanner.airOf(activity, entry)
        header
            .requireViewById<IosWifiTags>(R.id.ios_wifi_tags)
            .show(air?.bands.orEmpty(), isNearest = false)
    }
}
