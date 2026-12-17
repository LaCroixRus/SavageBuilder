package com.example.data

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
            entries.firstOrNull { it.id == id } ?: DARK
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
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val fullscreenDiceEnabled: Boolean = true,
    val popupDuration: RollPopupDuration = RollPopupDuration.NORMAL,
    val hapticEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val languageCode: String = LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
) {
    val language: AppLanguage
        get() = AppLanguage.fromCode(languageCode)
}

class AppSettingsRepository private constructor(
    private val prefs: SharedPreferences,
    private val appContext: Context? = null
) {
    private val _settings = MutableStateFlow(
        readFromPrefs().also { applyLanguageState(it.languageCode) }
    )
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun readFromPrefs(): AppSettings {
        val rawCode = prefs.getString(
            KEY_LANGUAGE,
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
        )
        val normCode = LocalizationCatalog.normalizeCode(rawCode)
        return AppSettings(
            themeMode = AppThemeMode.fromId(prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.id)),
            fullscreenDiceEnabled = prefs.getBoolean(KEY_FULLSCREEN_DICE, true),
            popupDuration = RollPopupDuration.fromId(
                prefs.getString(KEY_POPUP_DURATION, RollPopupDuration.NORMAL.id)
            ),
            hapticEnabled = prefs.getBoolean(KEY_HAPTIC_ENABLED, true),
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
            languageCode = normCode
        )
    }

    private fun applyLanguageState(code: String) {
        val norm = LocalizationCatalog.normalizeCode(code)
        AppLanguageHolder.currentCode = norm
        AppLanguageHolder.current = AppLanguage.fromCode(norm)
        if (norm == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE && appContext != null) {
            LocalizationCatalog.ensureBuiltinRuAvailable(appContext)
        }
        LocalizationCatalog.setActiveLanguageCode(norm)
    }

    private fun persist(updated: AppSettings) {
        applyLanguageState(updated.languageCode)
        prefs.edit()
            .putString(KEY_THEME_MODE, updated.themeMode.id)
            .putBoolean(KEY_FULLSCREEN_DICE, updated.fullscreenDiceEnabled)
            .putString(KEY_POPUP_DURATION, updated.popupDuration.id)
            .putBoolean(KEY_HAPTIC_ENABLED, updated.hapticEnabled)
            .putBoolean(KEY_SOUND_ENABLED, updated.soundEnabled)
            .putString(KEY_LANGUAGE, updated.languageCode)
            .apply()
    }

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

    fun setLanguage(language: AppLanguage) {
        setLanguageCode(language.code)
    }

    fun setLanguageCode(code: String) {
        val normalized = LocalizationCatalog.normalizeCode(code)
        if (normalized == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE && appContext != null) {
            LocalizationCatalog.ensureBuiltinRuAvailable(appContext)
        }
        update { it.copy(languageCode = normalized) }
    }

    fun syncAvailableLanguageOrFallback(): String? {
        val currentCode = _settings.value.languageCode
        if (currentCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) return null
        if (!LocalizationCatalog.isLanguageCodeEnabled(currentCode)) {
            setLanguageCode(LocalizationCatalogState.DEFAULT_LANGUAGE_CODE)
            return currentCode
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
        latest?.let(::persist)
    }

    fun resetToDefaults() {
        val defaults = AppSettings()
        _settings.value = defaults
        persist(defaults)
    }

    companion object {
        private const val PREFS_NAME = "savage_builder_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_FULLSCREEN_DICE = "fullscreen_dice_enabled"
        private const val KEY_POPUP_DURATION = "popup_duration"
        private const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_LANGUAGE = "app_language"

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
