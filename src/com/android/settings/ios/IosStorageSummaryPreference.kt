/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.text.format.Formatter
import android.util.AttributeSet
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.deviceinfo.storage.IosStorageUsage

/** The capacity card at the top of the iOS storage page. */
class IosStorageSummaryPreference
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : Preference(context, attrs) {

    private var storageTitle: CharSequence = context.getString(R.string.ios_storage_this_device)
    private var totalBytes = 0L
    private var usedBytes = 0L
    private var usage: IosStorageUsage? = null

    init {
        layoutResource = R.layout.ios_storage_summary
        setViewId(R.id.ios_storage_summary)
        isSelectable = false
    }

    /** Shows [totalBytes] and the four categories in [usage], or a loading row when null. */
    fun setStorage(
        title: CharSequence,
        totalBytes: Long,
        usedBytes: Long,
        usage: IosStorageUsage?,
    ) {
        if (
            this.storageTitle.toString() == title.toString() &&
                this.totalBytes == totalBytes &&
                this.usedBytes == usedBytes &&
                this.usage === usage
        ) {
            return
        }
        this.storageTitle = title
        this.totalBytes = totalBytes
        this.usedBytes = usedBytes
        this.usage = usage
        notifyChanged()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        (holder.findViewById(R.id.ios_storage_title) as? TextView)?.text = storageTitle
        (holder.findViewById(R.id.ios_storage_total) as? TextView)?.text =
            if (totalBytes > 0) {
                context.getString(R.string.ios_storage_total, size(totalBytes))
            } else {
                ""
            }
        (holder.findViewById(R.id.ios_storage_used_free) as? TextView)?.text =
            if (usage != null || totalBytes > 0) {
                context.getString(
                    R.string.ios_storage_used_free,
                    size(usedBytes),
                    size((totalBytes - usedBytes).coerceAtLeast(0)),
                )
            } else {
                context.getString(R.string.ios_storage_loading)
            }
        (holder.findViewById(R.id.ios_storage_bar) as? IosStorageBarView)?.setData(
            totalBytes,
            usage,
        )
        val sizes = usage?.sizes
        bindSize(holder, R.id.ios_storage_apps_size, sizes?.getOrNull(0))
        bindSize(holder, R.id.ios_storage_media_size, sizes?.getOrNull(1))
        bindSize(holder, R.id.ios_storage_system_size, sizes?.getOrNull(2))
        bindSize(holder, R.id.ios_storage_other_size, sizes?.getOrNull(3))
    }

    private fun bindSize(holder: PreferenceViewHolder, id: Int, bytes: Long?) {
        (holder.findViewById(id) as? TextView)?.text = bytes?.let { size(it) } ?: UNKNOWN
    }

    private fun size(bytes: Long): String = Formatter.formatFileSize(context, bytes)

    private companion object {
        const val UNKNOWN = "—"
    }
}
