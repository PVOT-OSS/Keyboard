/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import java.io.IOException

internal object PhotoDecoder {
    private const val TAG = "PhotoDecoder"

    fun readScaled(context: Context, source: Uri, maxEdge: Int): Bitmap? =
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val options =
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
                }
            resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, options) }
        } catch (e: IOException) {
            Log.w(TAG, "Cannot read the photo", e)
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot read the photo", e)
            null
        }

    fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= maxEdge) {
            sample *= 2
        }
        return sample
    }
}
