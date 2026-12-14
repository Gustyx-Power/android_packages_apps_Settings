/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R

/** A non-clickable iOS-style page header with a tile icon, title, and description. */
open class IosPageHeaderPreference
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : Preference(context, attrs) {

    protected open val tintedTile = true

    init {
        layoutResource = R.layout.ios_page_header_preference
        setViewId(R.id.ios_page_header)
        isSelectable = false
        isIconSpaceReserved = true
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        if (tintedTile) {
            (holder.findViewById(android.R.id.icon) as? ImageView)?.let { IosIcon.bind(it, this) }
        }
    }
}

/**
 * A start-aligned header at the top of a card, followed by the rows it describes (for example the
 * Wi-Fi switch). The group adapter gives it the top of the card background.
 */
class IosCardHeaderPreference
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    IosPageHeaderPreference(context, attrs) {

    init {
        layoutResource = R.layout.ios_page_header_start
    }
}

/** A page header that keeps the colors of its brand mark. */
class IosLogoHeaderPreference
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    IosPageHeaderPreference(context, attrs) {

    override val tintedTile = false

    init {
        layoutResource = R.layout.ios_page_header_logo
    }
}
