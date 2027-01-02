package com.savagebuilder.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppLanguage(val code: String) {
    EN("en"),
    RU("ru");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

object AppLanguageHolder {
    @Volatile
    var current: AppLanguage = AppLanguage.EN

    @Volatile
    var currentCode: String = LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
}

enum class AppThemeMode(
    val id: String,
    val titleRu: String,
    val titleEn: String
) {
    DARK("dark", "Тёмная", "Dark"),
    LIGHT("light", "Светлая", "Light"),
    SYSTEM("system", "Система", "System");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_theme_$id", titleEn, titleRu, lang)

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class RollPopupDuration(
    val id: String,
    val labelRu: String,
    val labelEn: String,
    val durationMs: Long?
) {
    SHORT("short", "2 сек", "2 sec", 2000L),
    NORMAL("normal", "3.5 сек", "3.5 sec", 3500L),
    LONG("long", "5 сек", "5 sec", 5000L),
    MANUAL("manual", "Вручную", "Manual", null);

    fun label(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_popup_duration_$id", labelEn, labelRu, lang)

    companion object {
        fun fromId(id: String?): RollPopupDuration =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val fullscreenDiceEnabled: Boolean = true,
    val popupDuration: RollPopupDuration = RollPopupDuration.NORMAL,
    val hapticEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val autoUpdateCheckEnabled: Boolean = true,
    val includePrereleaseUpdates: Boolean = false,
    val languageCode: String = LocalizationCatalogState.DEFAULT_LANGUAGE_CODE,
    val dataFolderUri: String? = null,
    val dataFolderLabel: String? = null,
    val dataFolderSetupCompleted: Boolean = false,
    val dataFolderLastSyncEpochMs: Long = 0L
) {
    val language: AppLanguage
        get() = AppLanguage.fromCode(languageCode)
}

class AppSettingsRepository private constructor(
    private val prefs: SharedPreferences,
    private val appContext: Context? = null
) {
    private val _settings = MutableStateFlow(
        readFromPrefs().also { applyLanguageState(it.languageCode, syncSystemLocale = false) }
    )
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    internal fun resolveFirstLaunchLanguageCode(): String {
        val locales = android.content.res.Resources.getSystem().configuration.locales
        for (i in 0 until locales.size()) {
            val lang = LocalizationCatalog.normalizeCode(locales[i]?.language)
            if (lang in POST_SOVIET_RU_AUTO_CODES) {
                return LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE
            }
            if (lang.isNotBlank() && lang != LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
                // Only inspect the primary non-empty locale so secondary keyboard locales don't override EN
                break
            }
        }
        return LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
    }

    private fun readFromPrefs(): AppSettings {
        val manualOverride = prefs.getString(KEY_MANUAL_LANGUAGE, null)
            ?.takeIf { it.isNotBlank() }
        val legacySaved = prefs.getString(KEY_LANGUAGE, null)
            ?.takeIf { it.isNotBlank() }
        val firstLaunchDone = prefs.getBoolean(KEY_FIRST_LAUNCH_LANG_RESOLVED, false)
        // Check device language ONCE on first launch (API 24+); preserve any existing user choice thereafter
        val resolvedCode = when {
            manualOverride != null -> {
                if (!firstLaunchDone) {
                    prefs.edit().putBoolean(KEY_FIRST_LAUNCH_LANG_RESOLVED, true).apply()
                }
                LocalizationCatalog.normalizeCode(manualOverride)
            }
            legacySaved != null -> {
                if (!firstLaunchDone) {
                    prefs.edit().putBoolean(KEY_FIRST_LAUNCH_LANG_RESOLVED, true).apply()
                }
                LocalizationCatalog.normalizeCode(legacySaved)
            }
            firstLaunchDone -> LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
            else -> {
                val detected = resolveFirstLaunchLanguageCode()
                prefs.edit()
                    .putString(KEY_MANUAL_LANGUAGE, detected)
                    .putBoolean(KEY_FIRST_LAUNCH_LANG_RESOLVED, true)
                    .apply()
                detected
            }
        }
        return AppSettings(
            themeMode = AppThemeMode.fromId(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.id)),
            fullscreenDiceEnabled = prefs.getBoolean(KEY_FULLSCREEN_DICE, true),
            popupDuration = RollPopupDuration.fromId(
                prefs.getString(KEY_POPUP_DURATION, RollPopupDuration.NORMAL.id)
            ),
            hapticEnabled = prefs.getBoolean(KEY_HAPTIC_ENABLED, true),
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
            autoUpdateCheckEnabled = prefs.getBoolean(KEY_AUTO_UPDATE_CHECK, true),
            includePrereleaseUpdates = prefs.getBoolean(KEY_INCLUDE_PRERELEASE_UPDATES, false),
            languageCode = resolvedCode,
            dataFolderUri = prefs.getString(KEY_DATA_FOLDER_URI, null)?.takeIf { it.isNotBlank() },
            dataFolderLabel = prefs.getString(KEY_DATA_FOLDER_LABEL, null)?.takeIf { it.isNotBlank() },
            dataFolderSetupCompleted = prefs.getBoolean(KEY_DATA_FOLDER_SETUP_COMPLETED, false),
            dataFolderLastSyncEpochMs = prefs.getLong(KEY_DATA_FOLDER_LAST_SYNC_MS, 0L)
        )
    }

    private fun applyLanguageState(code: String, @Suppress("UNUSED_PARAMETER") syncSystemLocale: Boolean) {
        val norm = LocalizationCatalog.normalizeCode(code)
        val effective = LocalizationCatalog.setActiveLanguageCode(norm)
        AppLanguageHolder.currentCode = effective
        AppLanguageHolder.current = AppLanguage.fromCode(effective)
    }

    private fun persist(
        updated: AppSettings,
        manualOverrideCode: String? = prefs.getString(KEY_MANUAL_LANGUAGE, null),
        updateManualOverride: Boolean = false,
        clearLegacyLanguage: Boolean = false,
        syncSystemLocale: Boolean = false
    ) {
        applyLanguageState(updated.languageCode, syncSystemLocale = syncSystemLocale)
        val editor = prefs.edit()
            .putString(KEY_THEME_MODE, updated.themeMode.id)
            .putBoolean(KEY_FULLSCREEN_DICE, updated.fullscreenDiceEnabled)
            .putString(KEY_POPUP_DURATION, updated.popupDuration.id)
            .putBoolean(KEY_HAPTIC_ENABLED, updated.hapticEnabled)
            .putBoolean(KEY_SOUND_ENABLED, updated.soundEnabled)
            .putBoolean(KEY_AUTO_UPDATE_CHECK, updated.autoUpdateCheckEnabled)
            .putBoolean(KEY_INCLUDE_PRERELEASE_UPDATES, updated.includePrereleaseUpdates)
            .putBoolean(KEY_DATA_FOLDER_SETUP_COMPLETED, updated.dataFolderSetupCompleted)
            .putLong(KEY_DATA_FOLDER_LAST_SYNC_MS, updated.dataFolderLastSyncEpochMs)
        if (updated.dataFolderUri.isNullOrBlank()) {
            editor.remove(KEY_DATA_FOLDER_URI)
        } else {
            editor.putString(KEY_DATA_FOLDER_URI, updated.dataFolderUri)
        }
        if (updated.dataFolderLabel.isNullOrBlank()) {
            editor.remove(KEY_DATA_FOLDER_LABEL)
        } else {
            editor.putString(KEY_DATA_FOLDER_LABEL, updated.dataFolderLabel)
        }
        if (clearLegacyLanguage) {
            editor.remove(KEY_LANGUAGE)
        } else {
            editor.putString(KEY_LANGUAGE, updated.languageCode)
        }
        if (updateManualOverride) {
            if (manualOverrideCode != null) {
                editor.putString(KEY_MANUAL_LANGUAGE, manualOverrideCode)
            } else {
                editor.remove(KEY_MANUAL_LANGUAGE)
            }
        }
        editor.apply()
    }

    fun hasManualLanguageOverride(): Boolean =
        !prefs.getString(KEY_MANUAL_LANGUAGE, null).isNullOrBlank()

    fun manualLanguageOverride(): String? =
        prefs.getString(KEY_MANUAL_LANGUAGE, null)?.takeIf { it.isNotBlank() }

    fun setThemeMode(mode: AppThemeMode) {
        update { it.copy(themeMode = mode) }
    }

    fun setFullscreenDiceEnabled(enabled: Boolean) {
        update { it.copy(fullscreenDiceEnabled = enabled) }
    }

    fun setPopupDuration(duration: RollPopupDuration) {
        update { it.copy(popupDuration = duration) }
    }

    fun setHapticEnabled(enabled: Boolean) {
        update { it.copy(hapticEnabled = enabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        update { it.copy(soundEnabled = enabled) }
    }

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        update { it.copy(autoUpdateCheckEnabled = enabled) }
    }

    fun setIncludePrereleaseUpdates(enabled: Boolean) {
        update { it.copy(includePrereleaseUpdates = enabled) }
    }

    fun setDataFolder(uri: String?, label: String?, markSetupCompleted: Boolean = true) {
        update {
            it.copy(
                dataFolderUri = uri?.takeIf { u -> u.isNotBlank() },
                dataFolderLabel = label?.takeIf { l -> l.isNotBlank() },
                dataFolderSetupCompleted = it.dataFolderSetupCompleted || markSetupCompleted,
                dataFolderLastSyncEpochMs = if (uri.isNullOrBlank()) 0L else it.dataFolderLastSyncEpochMs
            )
        }
    }

    fun markDataFolderSetupCompleted() {
        update { it.copy(dataFolderSetupCompleted = true) }
    }

    fun setDataFolderLastSync(epochMs: Long) {
        update { it.copy(dataFolderLastSyncEpochMs = epochMs) }
    }

    fun setLanguage(language: AppLanguage) {
        setLanguageCode(language.code)
    }

    fun setLanguageCode(code: String) {
        val normalized = LocalizationCatalog.normalizeCode(code)
        var latest: AppSettings? = null
        _settings.update { current ->
            val next = current.copy(languageCode = normalized)
            latest = next
            next
        }
        latest?.let {
            persist(
                updated = it,
                manualOverrideCode = normalized,
                updateManualOverride = true,
                syncSystemLocale = false
            )
        }
    }

    fun followSystemLanguage() {
        val detected = resolveFirstLaunchLanguageCode()
        var latest: AppSettings? = null
        _settings.update { current ->
            val next = current.copy(languageCode = detected)
            latest = next
            next
        }
        latest?.let {
            persist(
                updated = it,
                manualOverrideCode = detected,
                updateManualOverride = true,
                clearLegacyLanguage = true,
                syncSystemLocale = false
            )
        }
    }

    /**
     * Non-destructive runtime fallback: when the preferred language module is disabled,
     * switch ONLY the active runtime catalog to English while keeping the user's saved
     * preference untouched so re-enabling the module automatically restores it.
     */
    fun syncAvailableLanguageOrFallback(): String? {
        val preferredCode = _settings.value.languageCode
        if (preferredCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) return null
        if (!LocalizationCatalog.isLanguageCodeEnabled(preferredCode)) {
            LocalizationCatalog.setActiveLanguageCode(LocalizationCatalogState.DEFAULT_LANGUAGE_CODE)
            return preferredCode
        }
        if (LocalizationCatalog.activeLanguageCode != preferredCode) {
            LocalizationCatalog.setActiveLanguageCode(preferredCode)
        }
        return null
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        var latest: AppSettings? = null
        _settings.update { current ->
            val next = transform(current)
            latest = next
            next
        }
        latest?.let { persist(updated = it) }
    }

    fun resetToDefaults() {
        val defaults = AppSettings()
        _settings.value = defaults
        persist(
            updated = defaults,
            manualOverrideCode = null,
            updateManualOverride = true,
            syncSystemLocale = false
        )
    }

    companion object {
        private const val PREFS_NAME = "savage_builder_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_FULLSCREEN_DICE = "fullscreen_dice_enabled"
        private const val KEY_POPUP_DURATION = "popup_duration"
        private const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_AUTO_UPDATE_CHECK = "auto_update_check_enabled"
        private const val KEY_INCLUDE_PRERELEASE_UPDATES = "include_prerelease_updates"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_MANUAL_LANGUAGE = "manual_language_override"
        private const val KEY_FIRST_LAUNCH_LANG_RESOLVED = "first_launch_language_resolved"
        private const val KEY_DATA_FOLDER_URI = "external_data_folder_uri"
        private const val KEY_DATA_FOLDER_LABEL = "external_data_folder_label"
        private const val KEY_DATA_FOLDER_SETUP_COMPLETED = "external_data_folder_setup_completed"
        private const val KEY_DATA_FOLDER_LAST_SYNC_MS = "external_data_folder_last_sync_ms"
        internal val POST_SOVIET_RU_AUTO_CODES = setOf("ru", "uk", "be", "kk")

        @Volatile
        private var instance: AppSettingsRepository? = null

        fun getInstance(context: Context): AppSettingsRepository {
            val appCtx = context.applicationContext ?: context
            LocalizationCatalog.attachContext(appCtx)
            return instance ?: synchronized(this) {
                instance ?: AppSettingsRepository(
                    prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                    appContext = appCtx
                ).also { instance = it }
            }
        }
    }
}
