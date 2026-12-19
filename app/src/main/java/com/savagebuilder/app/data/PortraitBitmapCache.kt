package com.savagebuilder.app.data

import android.graphics.Bitmap
import android.util.LruCache

object PortraitBitmapCache {
    private const val MAX_CACHE_BYTES = 10 * 1024 * 1024 // 10 MiB

    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? =
        cache.get(key)?.takeUnless { it.isRecycled }

    fun put(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            cache.put(key, bitmap)
        }
    }

    fun evictByPathPrefix(path: String?) {
        if (path.isNullOrBlank()) return
        val snapshotKeys = cache.snapshot().keys.toList()
        snapshotKeys.forEach { key ->
            if (key.startsWith("$path#")) {
                cache.remove(key)
            }
        }
    }

    fun clear() {
        cache.evictAll()
    }
}
