package com.savagebuilder.app.data

import com.savagebuilder.app.model.CustomModuleMetadata

data class LocalizedAbilityEntry(
    val name: String? = null,
    val description: String? = null,
    val naturalWeaponDamage: String? = null
)

data class LocalizedCastOptionEntry(
    val label: String? = null,
    val note: String? = null
)

data class LocalizedCatalogEntry(
    val name: String? = null,
    val description: String? = null,
    val summary: String? = null,
    val reqSummary: String? = null,
    val group: String? = null,
    val damage: String? = null,
    val range: String? = null,
    val duration: String? = null,
    val requirements: String? = null,
    val coverage: String? = null,
    val costPointsLabel: String? = null,
    val ppCostLabel: String? = null,
    val modifiers: List<String> = emptyList(),
    val castOptions: List<LocalizedCastOptionEntry> = emptyList(),
    val abilities: List<LocalizedAbilityEntry> = emptyList(),
    val abilitiesById: Map<String, LocalizedAbilityEntry> = emptyMap(),
    val arcaneTraditionName: String? = null
)

data class LocalizationPackage(
    val moduleId: String,
    val languageCode: String,
    val languageName: String,
    val shortCode: String,
    val metadata: CustomModuleMetadata,
    val uiStrings: Map<String, String> = emptyMap(),
    val uiPlurals: Map<String, Map<String, String>> = emptyMap(),
    val catalog: Map<String, LocalizedCatalogEntry> = emptyMap()
)

data class AvailableLanguageOption(
    val code: String,
    val displayName: String,
    val shortCode: String,
    val moduleId: String? = null,
    val isDefault: Boolean = false
)

data class LocalizationPreviewInfo(
    val languageCode: String,
    val languageName: String,
    val shortCode: String,
    val uiStringCount: Int,
    val catalogEntryCount: Int,
    val localizationPackage: LocalizationPackage,
    val uiPluralCount: Int = 0
)

data class LocalizationCatalogState(
    val revision: Long = 0L,
    val activeLanguageCode: String = DEFAULT_LANGUAGE_CODE,
    val activePack: LocalizationPackage? = null,
    val enabledPacksByCode: Map<String, LocalizationPackage> = emptyMap(),
    val availableLanguages: List<AvailableLanguageOption> = listOf(ENGLISH_DEFAULT_OPTION)
) {
    companion object {
        const val DEFAULT_LANGUAGE_CODE = "en"
        const val BUILTIN_RU_LANGUAGE_CODE = "ru"
        const val BUILTIN_RU_MODULE_ID = "builtin_loc_ru"
        const val BUILTIN_RU_ASSET_NAME = "localization_ru.json"

        val ENGLISH_DEFAULT_OPTION = AvailableLanguageOption(
            code = DEFAULT_LANGUAGE_CODE,
            displayName = "English (Default)",
            shortCode = "EN",
            moduleId = null,
            isDefault = true
        )
    }
}
