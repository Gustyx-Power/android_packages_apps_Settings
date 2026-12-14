/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.util.AttributeSet
import androidx.preference.Preference
import com.android.settings.R
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.android.settingslib.widget.NormalPaddingMixin

/** Explanatory text under a card. It ends the card and draws no background of its own. */
class IosNotePreference @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    Preference(context, attrs), GroupSectionDividerMixin, NormalPaddingMixin {

    init {
        layoutResource = R.layout.ios_group_note
        isSelectable = false
        isPersistent = false
    }
}
