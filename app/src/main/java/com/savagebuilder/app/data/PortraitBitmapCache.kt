package com.savagebuilder.app.data

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache

object PortraitBitmapCache {
    private const val MIN_CACHE_BYTES = 4 * 1024 * 1024 // 4 MiB for low-RAM devices
    private const val MID_CACHE_BYTES = 6 * 1024 * 1024 // 6 MiB for 2-3 GB devices / default
    private const val BASE_HIGH_CACHE_BYTES = 8 * 1024 * 1024 // 8 MiB
    private const val MAX_CACHE_BYTES = 12 * 1024 * 1024 // 12 MiB cap

    @Volatile
    private var maxCacheBytes: Int = MID_CACHE_BYTES

    private val cache = object : LruCache<String, Bitmap>(MID_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    fun configure(context: Context) {
        val appCtx = context.applicationContext ?: context
        val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val targetBytes = computeMaxCacheBytes(
            isLowRamDevice = am.isLowRamDevice,
            memoryClassMb = am.memoryClass
        )
        if (targetBytes != maxCacheBytes) {
            maxCacheBytes = targetBytes
            cache.resize(targetBytes)
        }
    }

    internal fun computeMaxCacheBytes(isLowRamDevice: Boolean, memoryClassMb: Int): Int = when {
        isLowRamDevice || memoryClassMb <= 128 -> MIN_CACHE_BYTES
        memoryClassMb <= 192 -> MID_CACHE_BYTES
        else -> {
            val fractionBytes = (memoryClassMb.toLong() * 1024L * 1024L / 24L).toInt()
            fractionBytes.coerceIn(BASE_HIGH_CACHE_BYTES, MAX_CACHE_BYTES)
        }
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

    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        when (level) {
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL,
            ComponentCallbacks2.TRIM_MEMORY_BACKGROUND,
            ComponentCallbacks2.TRIM_MEMORY_MODERATE,
            ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> cache.evictAll()

            ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW,
            ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> cache.trimToSize(maxCacheBytes / 2)
        }
    }

    fun onLowMemory() {
        cache.evictAll()
    }

    fun clear() {
        cache.evictAll()
    }
}
