package com.savagebuilder.app.data

import android.content.Context
import android.content.SharedPreferences

interface AppUpdateCacheStorage {
    fun read(): UpdateCacheState
    fun write(state: UpdateCacheState)
}

class SharedPrefsAppUpdateCacheStorage(
    private val prefs: SharedPreferences
) : AppUpdateCacheStorage {

    override fun read(): UpdateCacheState = UpdateCacheState(
        lastCheckEpochMs = prefs.getLong(KEY_LAST_CHECK_MS, 0L),
        etag = prefs.getString(KEY_ETAG, null)?.takeIf { it.isNotBlank() },
        lastModified = prefs.getString(KEY_LAST_MODIFIED, null)?.takeIf { it.isNotBlank() },
        cachedReleaseJson = prefs.getString(KEY_CACHED_RELEASE_JSON, null)?.takeIf { it.isNotBlank() },
        cachedChannel = prefs.getString(KEY_CACHED_CHANNEL, null)?.takeIf { it.isNotBlank() },
        rateLimitResetEpochMs = prefs.getLong(KEY_RATE_LIMIT_RESET_MS, 0L),
        dismissedVersion = prefs.getString(KEY_DISMISSED_VERSION, null)?.takeIf { it.isNotBlank() }
    )

    override fun write(state: UpdateCacheState) {
        prefs.edit().apply {
            putLong(KEY_LAST_CHECK_MS, state.lastCheckEpochMs)
            putNullableString(KEY_ETAG, state.etag)
            putNullableString(KEY_LAST_MODIFIED, state.lastModified)
            putNullableString(KEY_CACHED_RELEASE_JSON, state.cachedReleaseJson)
            putNullableString(KEY_CACHED_CHANNEL, state.cachedChannel)
            putLong(KEY_RATE_LIMIT_RESET_MS, state.rateLimitResetEpochMs)
            putNullableString(KEY_DISMISSED_VERSION, state.dismissedVersion)
        }.apply()
    }

    private fun SharedPreferences.Editor.putNullableString(key: String, value: String?) {
        if (value.isNullOrBlank()) remove(key) else putString(key, value)
    }

    companion object {
        private const val PREFS_NAME = "savage_builder_updates"
        private const val KEY_LAST_CHECK_MS = "last_check_epoch_ms"
        private const val KEY_ETAG = "etag"
        private const val KEY_LAST_MODIFIED = "last_modified"
        private const val KEY_CACHED_RELEASE_JSON = "cached_release_json"
        private const val KEY_CACHED_CHANNEL = "cached_channel"
        private const val KEY_RATE_LIMIT_RESET_MS = "rate_limit_reset_epoch_ms"
        private const val KEY_DISMISSED_VERSION = "dismissed_version"

        fun create(context: Context): SharedPrefsAppUpdateCacheStorage {
            val appCtx = context.applicationContext ?: context
            return SharedPrefsAppUpdateCacheStorage(
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            )
        }
    }
}
