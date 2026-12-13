/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.text.TextUtils
import android.util.AttributeSet
import com.android.settings.widget.HomepagePreference

/**
 * Homepage row whose status text or switch is updated live by a controller.
 *
 * The values are stored in the preference extras and drawn by [IosHomepageRow]. Taps on a
 * switch row reach the controller through `handlePreferenceTreeClick`.
 */
open class IosHomepagePreference
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : HomepagePreference(context, attrs) {

    /** Short status shown before the chevron, or `null` for none. */
    fun setStatus(text: CharSequence?) {
        if (TextUtils.equals(peekExtras()?.getCharSequence(IosHomepageRow.EXTRA_STATUS), text)) {
            return
        }
        extras.putCharSequence(IosHomepageRow.EXTRA_STATUS, text)
        notifyChanged()
    }

    /** Turns the row into a switch row showing [checked]. */
    fun setSwitchChecked(checked: Boolean) {
        val current = peekExtras()
        if (current?.containsKey(IosHomepageRow.EXTRA_SWITCH_CHECKED) == true &&
            current.getBoolean(IosHomepageRow.EXTRA_SWITCH_CHECKED) == checked
        ) {
            return
        }
        extras.putBoolean(IosHomepageRow.EXTRA_SWITCH_CHECKED, checked)
        notifyChanged()
    }
}

/** Owner card at the top of the homepage: large avatar, name and a subtitle. */
class IosProfilePreference
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : IosHomepagePreference(context, attrs) {
    init {
        // HomepagePreferenceLayoutHelper picks the row layout in the super constructor.
        layoutResource = com.android.settings.R.layout.homepage_preference_ios_profile
        extras.putBoolean(IosHomepageRow.EXTRA_SHOW_SUMMARY, true)
    }
}
