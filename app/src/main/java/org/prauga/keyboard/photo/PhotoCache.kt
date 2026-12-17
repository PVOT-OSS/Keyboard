/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import java.io.File
import org.prauga.keyboard.utils.ExecutorUtils

internal object PhotoCache {
    private var bitmap: Bitmap? = null
    private var version = 0L
    private var loadingVersion = 0L

    @Synchronized
    fun bitmapFor(version: Long): Bitmap? = bitmap.takeIf {
        version != 0L && version == this.version
    }

    @Synchronized
    fun put(bitmap: Bitmap, version: Long) {
        this.bitmap = bitmap
        this.version = version
    }

    @Synchronized
    fun clear() {
        bitmap = null
        version = 0L
    }

    @Synchronized
    fun load(file: File, version: Long, onLoaded: Runnable) {
        if (version == 0L || version == this.version || version == loadingVersion) {
            return
        }
        loadingVersion = version
        ExecutorUtils.getBackgroundExecutor(ExecutorUtils.KEYBOARD).execute {
            val decoded = BitmapFactory.decodeFile(file.path)
            synchronized(this) {
                if (loadingVersion == version) {
                    loadingVersion = 0L
                }
                if (decoded != null) {
                    put(decoded, version)
                }
            }
            if (decoded != null) {
                Handler(Looper.getMainLooper()).post(onLoaded)
            }
        }
    }
}
