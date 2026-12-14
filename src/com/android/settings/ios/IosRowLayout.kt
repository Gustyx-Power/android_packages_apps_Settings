/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.util.AttributeSet
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.Switch

/**
 * Root of the iOS-style homepage row. A switch row reports itself as a checkable switch, so
 * TalkBack announces its state; the switch view inside is not focusable.
 *
 * This overrides the node info on the view rather than installing an accessibility
 * delegate, because RecyclerView wraps item delegates for collection info.
 */
class IosRowLayout
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {

    /** Checked state of a switch row, or `null` for a navigation row. */
    var switchState: Boolean? = null

    override fun getAccessibilityClassName(): CharSequence =
        if (switchState != null) Switch::class.java.name else super.getAccessibilityClassName()

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        val checked = switchState ?: return
        info.className = Switch::class.java.name
        info.isCheckable = true
        info.isChecked = checked
    }
}
