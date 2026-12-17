/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.photo

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Log
import androidx.preference.PreferenceManager
import java.io.File
import java.io.IOException

object KeyboardPhoto {
    const val PREF_PHOTO_VERSION = "pref_keyboard_photo"
    const val PREF_PHOTO_DARKNESS = "pref_keyboard_photo_darkness"
    private const val TAG = "KeyboardPhoto"
    private const val FILE_NAME = "keyboard_photo.jpg"
    private const val MAX_EDGE = 1440
    private const val JPEG_QUALITY = 90

    @JvmStatic fun version(prefs: SharedPreferences): Long = prefs.getLong(PREF_PHOTO_VERSION, 0)

    @JvmStatic
    fun isSet(context: Context): Boolean =
        version(PreferenceManager.getDefaultSharedPreferences(context)) != 0L

    @JvmStatic
    fun newDrawable(context: Context): Drawable? {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val bitmap = PhotoCache.bitmapFor(version(prefs)) ?: return null
        return PhotoDrawable(bitmap, dimAlpha(prefs.getString(PREF_PHOTO_DARKNESS, null)))
    }

    @JvmStatic
    fun load(context: Context, onLoaded: Runnable) {
        val version = version(PreferenceManager.getDefaultSharedPreferences(context))
        PhotoCache.load(file(context.applicationContext), version, onLoaded)
    }

    fun save(context: Context, source: Uri): Boolean {
        val bitmap = PhotoDecoder.readScaled(context, source, MAX_EDGE)
        val saved = bitmap != null && write(context, bitmap)
        if (bitmap != null && saved) {
            val version = System.currentTimeMillis()
            PhotoCache.put(bitmap, version)
            PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putLong(PREF_PHOTO_VERSION, version)
                .apply()
        }
        return saved
    }

    private fun write(context: Context, bitmap: Bitmap): Boolean =
        try {
            file(context).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
            }
            true
        } catch (e: IOException) {
            Log.w(TAG, "Cannot save the photo", e)
            false
        }

    fun remove(context: Context) {
        PhotoCache.clear()
        if (!file(context).delete()) {
            Log.w(TAG, "Cannot delete the photo")
        }
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .remove(PREF_PHOTO_VERSION)
            .apply()
    }

    private const val DIM_LIGHT = 0x40
    private const val DIM_MEDIUM = 0x70
    private const val DIM_DARK = 0xA0

    internal fun dimAlpha(darkness: String?): Int =
        when (darkness) {
            "light" -> DIM_LIGHT
            "dark" -> DIM_DARK
            else -> DIM_MEDIUM
        }

    private fun file(context: Context) = File(context.noBackupFilesDir, FILE_NAME)
}
