package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.LocalizationPreviewInfo

enum class CustomModuleCategory(
    val jsonKey: String,
    val titleRu: String,
    val titleEn: String
) {
    ANCESTRIES("ancestries", "Расы", "Ancestries"),
    ABILITIES("abilities", "Расовые способности", "Racial Abilities"),
    SKILLS("skills", "Навыки", "Skills"),
    HINDRANCES("hindrances", "Изъяны", "Hindrances"),
    EDGES("edges", "Черты", "Edges"),
    GEAR("gear", "Снаряжение", "Gear"),
    POWERS("powers", "Силы", "Powers");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_mod_cat_$jsonKey", titleEn, titleRu, lang)
}

data class BadgeColorPreset(
    val hex: String,
    val nameRu: String,
    val nameEn: String
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_badge_color_${hex.removePrefix("#").lowercase()}", nameEn, nameRu, lang)
}

object CustomBadgeColors {
    const val MAX_BADGE_LENGTH = 6
    const val DEFAULT_BADGE_COLOR_HEX = "#7B1FA2"
    const val THIRD_PARTY_BADGE_TEXT = "3rd"
    const val THIRD_PARTY_BADGE_COLOR_HEX = "#4A148C"

    val PALETTE: List<BadgeColorPreset> = listOf(
        BadgeColorPreset(THIRD_PARTY_BADGE_COLOR_HEX, "Тёмно-фиолетовый", "Deep Purple"),
        BadgeColorPreset("#7B1FA2", "Аметист", "Amethyst"),
        BadgeColorPreset("#5E35B1", "Индиго", "Indigo"),
        BadgeColorPreset("#1E88E5", "Лазурит", "Cobalt"),
        BadgeColorPreset("#00897B", "Изумруд", "Emerald"),
        BadgeColorPreset("#43A047", "Малахит", "Malachite"),
        BadgeColorPreset("#D4AF37", "Золото", "Gold"),
        BadgeColorPreset("#FB8C00", "Янтарь", "Amber"),
        BadgeColorPreset("#E53935", "Рубин", "Crimson"),
        BadgeColorPreset("#D81B60", "Гранат", "Magenta"),
        BadgeColorPreset("#546E7A", "Сланец", "Slate")
    )

    private val HEX_COLOR_REGEX = Regex("^#?([0-9a-fA-F]{6})$")

    fun isThirdPartyBadge(badgeText: String?): Boolean =
        sanitizeBadgeText(badgeText.orEmpty()).equals(THIRD_PARTY_BADGE_TEXT, ignoreCase = true)

    fun defaultColorForBadge(badgeText: String?): String =
        if (isThirdPartyBadge(badgeText)) THIRD_PARTY_BADGE_COLOR_HEX else DEFAULT_BADGE_COLOR_HEX

    fun resolveBadgeColorHex(badgeText: String?, rawColorHex: String?): String {
        val normalized = normalizeHexColor(rawColorHex.orEmpty())
        return when {
            isThirdPartyBadge(badgeText) && (normalized == null || normalized == DEFAULT_BADGE_COLOR_HEX) ->
                THIRD_PARTY_BADGE_COLOR_HEX
            normalized != null -> normalized
            else -> defaultColorForBadge(badgeText)
        }
    }

    fun sanitizeBadgeText(raw: String): String {
        val collapsed = raw.trim().replace(Regex("\\s+"), " ")
        return collapsed.take(MAX_BADGE_LENGTH)
    }

    fun normalizeHexColor(raw: String): String? {
        val match = HEX_COLOR_REGEX.matchEntire(raw.trim()) ?: return null
        return "#${match.groupValues[1].uppercase()}"
    }

    fun parseColorRgb(hex: String): Triple<Int, Int, Int> {
        val normalized = normalizeHexColor(hex) ?: DEFAULT_BADGE_COLOR_HEX
        val r = normalized.substring(1, 3).toInt(16)
        val g = normalized.substring(3, 5).toInt(16)
        val b = normalized.substring(5, 7).toInt(16)
        return Triple(r, g, b)
    }

    fun parseColorLong(hex: String): Long {
        val normalized = normalizeHexColor(hex) ?: DEFAULT_BADGE_COLOR_HEX
        return 0xFF000000L or normalized.substring(1).toLong(16)
    }

    private const val DARK_INK_COLOR = 0xFF171411L
    private const val LIGHT_INK_COLOR = 0xFFFFFBF2L

    fun isLightColor(hex: String): Boolean {
        val (r, g, b) = parseColorRgb(hex)
        val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        return luminance > 0.57
    }

    fun contrastInkLong(hex: String): Long =
        if (isLightColor(hex)) DARK_INK_COLOR else LIGHT_INK_COLOR
}

data class ModuleBadgeInfo(
    val moduleId: String,
    val moduleName: String,
    val badgeText: String,
    val badgeColorHex: String
)

data class CustomModuleItemCounts(
    val ancestries: Int = 0,
    val abilities: Int = 0,
    val skills: Int = 0,
    val hindrances: Int = 0,
    val edges: Int = 0,
    val gear: Int = 0,
    val powers: Int = 0
) {
    val total: Int
        get() = ancestries + abilities + skills + hindrances + edges + gear + powers
}

enum class CustomModuleFilterType {
    ALL,
    LOCALIZATION,
    RACES,
    ABILITIES,
    EDGES,
    HINDRANCES,
    SKILLS,
    GEAR,
    PACKAGES
}

data class CustomModuleMetadata(
    val id: String,
    val name: String,
    val badgeText: String,
    val badgeColorHex: String = CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX,
    val enabled: Boolean = true,
    val importedAt: Long = System.currentTimeMillis(),
    val description: String = "",
    val author: String = "",
    val counts: CustomModuleItemCounts = CustomModuleItemCounts(),
    val origin: String = MODULE_ORIGIN_IMPORTED,
    val languageCode: String = "",
    val languageName: String = "",
    val shortCode: String = "",
    val locUiCount: Int = 0,
    val locCatalogCount: Int = 0
) {
    val isCustomRaceModule: Boolean
        get() = origin == MODULE_ORIGIN_RACE_CONSTRUCTOR

    val isStandaloneConstructedModule: Boolean
        get() = origin in CONSTRUCTOR_ORIGINS

    val isLocalizationModule: Boolean
        get() = origin in LOCALIZATION_ORIGINS

    val isBuiltinLocalization: Boolean
        get() = origin == MODULE_ORIGIN_BUILTIN_LOCALIZATION

    val filterType: CustomModuleFilterType
        get() = when (origin) {
            MODULE_ORIGIN_LOCALIZATION,
            MODULE_ORIGIN_BUILTIN_LOCALIZATION -> CustomModuleFilterType.LOCALIZATION
            MODULE_ORIGIN_RACE_CONSTRUCTOR -> CustomModuleFilterType.RACES
            MODULE_ORIGIN_ABILITY_CONSTRUCTOR -> CustomModuleFilterType.ABILITIES
            MODULE_ORIGIN_EDGE_CONSTRUCTOR -> CustomModuleFilterType.EDGES
            MODULE_ORIGIN_HINDRANCE_CONSTRUCTOR -> CustomModuleFilterType.HINDRANCES
            MODULE_ORIGIN_SKILL_CONSTRUCTOR -> CustomModuleFilterType.SKILLS
            MODULE_ORIGIN_GEAR_CONSTRUCTOR -> CustomModuleFilterType.GEAR
            else -> CustomModuleFilterType.PACKAGES
        }

    fun toBadgeInfo(): ModuleBadgeInfo {
        val resolvedBadge = CustomBadgeColors.sanitizeBadgeText(badgeText)
            .ifBlank { suggestBadgeFromName(name) }
        return ModuleBadgeInfo(
            moduleId = id,
            moduleName = name,
            badgeText = resolvedBadge,
            badgeColorHex = CustomBadgeColors.resolveBadgeColorHex(resolvedBadge, badgeColorHex)
        )
    }

    companion object {
        const val MODULE_ORIGIN_IMPORTED = "imported"
        const val MODULE_ORIGIN_LOCALIZATION = "localization"
        const val MODULE_ORIGIN_BUILTIN_LOCALIZATION = "builtin_localization"
        const val MODULE_ORIGIN_RACE_CONSTRUCTOR = "race_constructor"
        const val MODULE_ORIGIN_ABILITY_CONSTRUCTOR = "ability_constructor"
        const val MODULE_ORIGIN_EDGE_CONSTRUCTOR = "edge_constructor"
        const val MODULE_ORIGIN_HINDRANCE_CONSTRUCTOR = "hindrance_constructor"
        const val MODULE_ORIGIN_SKILL_CONSTRUCTOR = "skill_constructor"
        const val MODULE_ORIGIN_GEAR_CONSTRUCTOR = "gear_constructor"

        val CONSTRUCTOR_ORIGINS: Set<String> = setOf(
            MODULE_ORIGIN_RACE_CONSTRUCTOR,
            MODULE_ORIGIN_ABILITY_CONSTRUCTOR,
            MODULE_ORIGIN_EDGE_CONSTRUCTOR,
            MODULE_ORIGIN_HINDRANCE_CONSTRUCTOR,
            MODULE_ORIGIN_SKILL_CONSTRUCTOR,
            MODULE_ORIGIN_GEAR_CONSTRUCTOR
        )

        val LOCALIZATION_ORIGINS: Set<String> = setOf(
            MODULE_ORIGIN_LOCALIZATION,
            MODULE_ORIGIN_BUILTIN_LOCALIZATION
        )

        fun normalizeOrigin(raw: String?): String {
            val cleaned = raw?.trim().orEmpty()
            return when (cleaned) {
                in CONSTRUCTOR_ORIGINS -> cleaned
                in LOCALIZATION_ORIGINS -> cleaned
                else -> MODULE_ORIGIN_IMPORTED
            }
        }

        fun suggestBadgeFromName(name: String): String {
            val clean = name.trim().replace(Regex("[^\\p{L}\\p{N}]"), "")
            return clean.take(5).ifBlank { "Mod" }
        }
    }
}

data class CustomModulePackage(
    val metadata: CustomModuleMetadata,
    val abilities: List<SwadeAbilityDef> = emptyList(),
    val ancestries: List<SwadeAncestry> = emptyList(),
    val skills: List<SwadeSkillDef> = emptyList(),
    val hindrances: List<SwadeHindranceDef> = emptyList(),
    val edges: List<SwadeEdgeDef> = emptyList(),
    val gear: List<SwadeGearDef> = emptyList(),
    val powers: List<SwadePowerDef> = emptyList()
) {
    fun recomputeCounts(): CustomModuleItemCounts = CustomModuleItemCounts(
        ancestries = ancestries.size,
        abilities = abilities.size,
        skills = skills.size,
        hindrances = hindrances.size,
        edges = edges.size,
        gear = gear.size,
        powers = powers.size
    )

    fun allItemIds(): Set<String> = buildSet {
        abilities.forEach { add(it.id) }
        ancestries.forEach { add(it.id) }
        skills.forEach { add(it.id) }
        hindrances.forEach { add(it.id) }
        edges.forEach { add(it.id) }
        gear.forEach { add(it.id) }
        powers.forEach { add(it.id) }
    }
}

enum class CustomModuleImportFormat {
    UNIFIED_PACKAGE,
    SINGLE_CATEGORY,
    LOCALIZATION_PACKAGE
}

data class CustomModuleParsePreview(
    val format: CustomModuleImportFormat,
    val detectedCategory: CustomModuleCategory?,
    val suggestedName: String,
    val suggestedBadgeText: String,
    val suggestedBadgeColorHex: String,
    val suggestedDescription: String = "",
    val suggestedAuthor: String = "",
    val counts: CustomModuleItemCounts = CustomModuleItemCounts(),
    val warnings: List<String> = emptyList(),
    val errorMessage: String? = null,
    val pkg: CustomModulePackage? = null,
    val localizationPreview: LocalizationPreviewInfo? = null
) {
    val isValid: Boolean
        get() = errorMessage == null && (
            (pkg != null && counts.total > 0) ||
                localizationPreview != null
            )
}
