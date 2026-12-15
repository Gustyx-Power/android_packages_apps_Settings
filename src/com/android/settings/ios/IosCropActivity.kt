/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.app.Activity
import android.content.ContentResolver
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.android.settings.R
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Move and Scale" for a photo that another system app wants to crop.
 *
 * The avatar picker and Contacts send com.android.camera.action.CROP, which Gallery used to answer.
 * Without any app for it, choosing a photo never finished.
 *
 * Settings may read and write nearly every provider. So the caller must be a system app and both
 * addresses must belong to a provider of the caller itself. It gains nothing it could not do alone.
 */
class IosCropActivity : ComponentActivity() {
    private lateinit var cropView: IosCropView
    private lateinit var choose: View

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        val source = intent.data
        val output = intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT, Uri::class.java) ?: source
        if (source == null || output == null || !isFromCaller(source) || !isFromCaller(output)) {
            Log.w(TAG, "Rejected a crop request from $callingPackage")
            finish()
            return
        }
        setContentView(R.layout.ios_crop)
        cropView = requireViewById(R.id.ios_crop_view)
        choose = requireViewById(R.id.ios_crop_choose)
        requireViewById<View>(R.id.ios_crop_cancel).setOnClickListener { finish() }
        val ratio = positive(EXTRA_ASPECT_X, 1).toFloat() / positive(EXTRA_ASPECT_Y, 1).toFloat()
        choose.isEnabled = false
        choose.setOnClickListener { save(output, ratio) }
        lifecycleScope.launch {
            val image = withContext(Dispatchers.IO) { decode(source) }
            if (image == null) {
                fail()
                return@launch
            }
            requireViewById<View>(R.id.ios_crop_loading).isVisible = false
            cropView.setImage(image, ratio)
            choose.isEnabled = true
        }
    }

    private fun save(output: Uri, ratio: Float) {
        val width = positive(EXTRA_OUTPUT_X, DEFAULT_SIZE).coerceAtMost(MAX_SIZE)
        val height =
            positive(EXTRA_OUTPUT_Y, (width / ratio).toInt().coerceAtLeast(1))
                .coerceAtMost(MAX_SIZE)
        val result = cropView.crop(width, height) ?: return
        choose.isEnabled = false
        requireViewById<View>(R.id.ios_crop_loading).isVisible = true
        lifecycleScope.launch {
            if (withContext(Dispatchers.IO) { write(result, output) }) {
                setResult(Activity.RESULT_OK, Intent().setData(output))
                finish()
            } else {
                fail()
            }
        }
    }

    private fun fail() {
        Toast.makeText(this, R.string.ios_crop_failed, Toast.LENGTH_LONG).show()
        finish()
    }

    /** Decodes upright, and no larger than the screen can show at full zoom. */
    private fun decode(uri: Uri): Bitmap? =
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) {
                decoder,
                info,
                _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val shrink = max(info.size.width, info.size.height) / MAX_DECODED.toFloat()
                if (shrink > 1f) {
                    decoder.setTargetSize(
                        (info.size.width / shrink).toInt().coerceAtLeast(1),
                        (info.size.height / shrink).toInt().coerceAtLeast(1),
                    )
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Cannot decode the photo", e)
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot read the photo", e)
            null
        }

    /** The output is usually the same file as the source, which is fully decoded by now. */
    private fun write(result: Bitmap, uri: Uri): Boolean =
        try {
            contentResolver.openOutputStream(uri, "wt")?.use {
                result.compress(Bitmap.CompressFormat.PNG, 100, it)
            } ?: false
        } catch (e: IOException) {
            Log.w(TAG, "Cannot write the photo", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot write the photo", e)
            false
        }

    private fun isFromCaller(uri: Uri): Boolean {
        val caller = callingPackage ?: return false
        val authority = uri.authority ?: return false
        // "user@authority" would reach a provider of another user.
        if (uri.scheme != ContentResolver.SCHEME_CONTENT || '@' in authority) return false
        return try {
            val app = packageManager.getApplicationInfo(caller, 0)
            app.flags and ApplicationInfo.FLAG_SYSTEM != 0 &&
                packageManager.resolveContentProvider(authority, 0)?.packageName == caller
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun positive(extra: String, default: Int): Int =
        intent.getIntExtra(extra, 0).takeIf { it > 0 } ?: default

    private companion object {
        const val TAG = "IosCropActivity"
        const val EXTRA_ASPECT_X = "aspectX"
        const val EXTRA_ASPECT_Y = "aspectY"
        const val EXTRA_OUTPUT_X = "outputX"
        const val EXTRA_OUTPUT_Y = "outputY"
        const val DEFAULT_SIZE = 512
        const val MAX_SIZE = 2048
        const val MAX_DECODED = 3072
    }
}
