/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.WorkerThread

/**
 * The Google Account of the current Android user.
 *
 * Name and photo come from the provider behind the dynamic Google tile of Play services, which only
 * answers the Settings app. It works offline once Play services has loaded the account. The address
 * is never shown, it only tells accounts apart.
 */
object IosGoogleAccount {
    /** Either part is null while Play services does not know it. */
    class Profile(val name: String?, val photo: Drawable?)

    private const val TAG = "IosGoogleAccount"
    private const val TYPE = "com.google"
    private const val GMS = "com.google.android.gms"

    // The authenticator's own entry for the account details screen of Settings. The public
    // accountsettings.action.VIEW_SETTINGS only accepts callers signed by Google.
    private const val ACTION_MY_ACCOUNT = "com.google.android.gms.accountsettings.MY_ACCOUNT"
    private const val EXTRA_ACCOUNT = "account"

    private val TILE: Uri = Uri.parse("content://com.google.android.gms.settings.persistent")
    private const val METHOD_TITLE = "getGoogleSettingsTitle"
    private const val METHOD_ICON = "getGoogleSettingsIcon"
    private const val KEY_TITLE = "com.android.settings.title"
    private const val KEY_ICON_RAW = "com.android.settings.icon_raw"

    /** Without a name the tile is called "Google" or "Google services" in every language. */
    private const val PLACEHOLDER = "Google"

    @Volatile private var cached: Pair<String, Profile>? = null

    fun isSignedIn(context: Context): Boolean = first(context) != null

    /** The last loaded profile of the current account, without waiting for Play services. */
    fun profile(context: Context): Profile? {
        val address = first(context)?.name ?: return null
        return cached?.takeIf { it.first == address }?.second
    }

    /** Asks Play services for the profile. A part that is missing now keeps its last value. */
    @WorkerThread
    fun refresh(context: Context) {
        val address = first(context)?.name ?: return
        val previous = profile(context)
        val name = call(context, METHOD_TITLE)?.getString(KEY_TITLE)
        val photo = call(context, METHOD_ICON)?.getParcelable(KEY_ICON_RAW, Icon::class.java)
        cached =
            address to
                Profile(
                    name?.takeUnless { it.isBlank() || PLACEHOLDER in it } ?: previous?.name,
                    photo?.loadDrawable(context) ?: previous?.photo,
                )
    }

    /** Play services answers from a cache first and notifies when the account has loaded. */
    fun observe(context: Context, observer: ContentObserver) {
        try {
            context.contentResolver.registerContentObserver(
                TILE,
                /* notifyForDescendants= */ true,
                observer,
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Play services has no settings tile", e)
        }
    }

    /** Opens the account in Play services, or null without an account or that page. */
    fun manageIntent(context: Context): Intent? {
        val account = first(context) ?: return null
        val intent = Intent(ACTION_MY_ACCOUNT).setPackage(GMS).putExtra(EXTRA_ACCOUNT, account)
        return intent.takeIf { it.resolveActivity(context.packageManager) != null }
    }

    private fun call(context: Context, method: String): Bundle? =
        try {
            context.contentResolver.call(TILE, method, /* arg= */ null, /* extras= */ null)
        } catch (e: RuntimeException) {
            // Unknown authority or an error inside Play services.
            Log.w(TAG, "$method failed", e)
            null
        }

    private fun first(context: Context): Account? =
        AccountManager.get(context).getAccountsByType(TYPE).firstOrNull()
}
