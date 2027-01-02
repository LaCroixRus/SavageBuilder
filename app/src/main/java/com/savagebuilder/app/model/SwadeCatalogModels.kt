package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

private fun pickLocalized(ru: String, en: String, lang: AppLanguage): String =
    if (lang == AppLanguage.EN && en.isNotBlank()) en else ru

private fun pickLocalizedOrNull(ru: String?, en: String?, lang: AppLanguage): String? =
    if (lang == AppLanguage.EN && !en.isNullOrBlank()) en else ru

enum class SwadeDie(val sides: Int) {
    D4(4),
    D6(6),
    D8(8),
    D10(10),
    D12(12),
    D12_PLUS_1(13),
    D12_PLUS_2(14);

    val rollDieSides: Int get() = minOf(sides, 12)
    val rollModifier: Int get() = (sides - 12).coerceAtLeast(0)

    companion object {
        fun fromSides(sides: Int): SwadeDie = when (sides) {
            13 -> D12_PLUS_1
            14 -> D12_PLUS_2
            else -> entries.firstOrNull { it.sides == sides } ?: D4
        }

        fun formatSides(sides: Int): String = when {
            sides <= 0 -> "—"
            sides == 13 -> "d12+1"
            sides == 14 -> "d12+2"
            sides > 14 -> "d12+${sides - 12}"
            else -> "d$sides"
        }
    }
}

enum class SwadeRank(
    val id: String,
    val titleRu: String,
    val minAdvances: Int,
    val titleEn: String = ""
) {
    NOVICE("novice", "Новичок", 0, "Novice"),
    SEASONED("seasoned", "Закалённый", 4, "Seasoned"),
    VETERAN("veteran", "Ветеран", 8, "Veteran"),
    HEROIC("heroic", "Герой", 12, "Heroic"),
    LEGENDARY("legendary", "Легенда", 16, "Legendary");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_rank_$id", titleEn, titleRu, lang)

    companion object {
        fun fromId(id: String): SwadeRank =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NOVICE

        fun fromAdvances(advances: Int): SwadeRank = when {
            advances >= 16 -> LEGENDARY
            advances >= 12 -> HEROIC
            advances >= 8 -> VETERAN
            advances >= 4 -> SEASONED
            else -> NOVICE
        }
    }
}

enum class SwadeAttribute(
    val id: String,
    val titleRu: String,
    val shortRu: String,
    val descriptionRu: String,
    val titleEn: String = "",
    val shortEn: String = "",
    val descriptionEn: String = ""
) {
    AGILITY(
        id = "swade_core:attr_agility",
        titleRu = "Ловкость",
        shortRu = "Лвк",
        descriptionRu = "Быстрота, координация и мелкая моторика.",
        titleEn = "Agility",
        shortEn = "Agi",
        descriptionEn = "Nimbleness, quickness, and dexterity."
    ),
    SMARTS(
        id = "swade_core:attr_smarts",
        titleRu = "Смекалка",
        shortRu = "Смк",
        descriptionRu = "Логика, знания и острота ума.",
        titleEn = "Smarts",
        shortEn = "Sma",
        descriptionEn = "Wit, knowledge, and mental sharpness."
    ),
    SPIRIT(
        id = "swade_core:attr_spirit",
        titleRu = "Характер",
        shortRu = "Хар",
        descriptionRu = "Воля, уверенность и внутренняя сила.",
        titleEn = "Spirit",
        shortEn = "Spi",
        descriptionEn = "Willpower, grit, and inner strength."
    ),
    STRENGTH(
        id = "swade_core:attr_strength",
        titleRu = "Сила",
        shortRu = "Сил",
        descriptionRu = "Физическая мощь. Определяет грузоподъёмность и урон в ближнем бою.",
        titleEn = "Strength",
        shortEn = "Str",
        descriptionEn = "Raw physical power. Determines load limit and melee damage."
    ),
    VIGOR(
        id = "swade_core:attr_vigor",
        titleRu = "Выносливость",
        shortRu = "Вын",
        descriptionRu = "Стойкость, здоровье и сопротивление урону.",
        titleEn = "Vigor",
        shortEn = "Vig",
        descriptionEn = "Endurance, health, and resistance to damage."
    );

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_attr_${name.lowercase()}_title", titleEn, titleRu, lang)

    fun short(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_attr_${name.lowercase()}_short", shortEn, shortRu, lang)

    fun description(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_attr_${name.lowercase()}_desc", descriptionEn, descriptionRu, lang)

    companion object {
        fun fromId(id: String): SwadeAttribute? = entries.firstOrNull { it.id == id }
    }
}

data class StatEffect(
    val key: String,
    val operator: String = "add",
    val value: Double
)

data class SwadeAbilityDef(
    val id: String,
    val nameRu: String,
    val descriptionRu: String,
    val origin: String,
    val polarity: String,
    val maxRepeats: Int?,
    val costPointsLabel: String,
    val effects: List<StatEffect> = emptyList(),
    val nameEn: String = "",
    val descriptionEn: String = "",
    val costPointsLabelEn: String = ""
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.name }, nameEn, nameRu, lang)

    fun description(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.description }, descriptionEn, descriptionRu, lang)

    fun costPoints(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.costPointsLabel }, costPointsLabelEn, costPointsLabel, lang)
}

data class RacialAbilityEntry(
    val abilityId: String,
    val nameRu: String,
    val descriptionRu: String,
    val polarity: String,
    val targetId: String? = null,
    val nameEn: String = "",
    val descriptionEn: String = "",
    val naturalWeaponDamageRu: String? = null,
    val naturalWeaponDamageEn: String? = null,
    val costPoints: Int = 0,
    val maxRepeats: Int? = null,
    val tierKey: String? = null,
    val customEffects: List<StatEffect> = emptyList(),
    val isCustomAbility: Boolean = false
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(abilityId, { it.name }, nameEn, nameRu, lang)

    fun description(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(abilityId, { it.description }, descriptionEn, descriptionRu, lang)

    fun name(ancestryId: String, abilityIndex: Int, lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveAncestryAbilityField(
            ancestryId = ancestryId,
            abilityIndex = abilityIndex,
            abilityId = abilityId,
            selector = { it.name },
            defaultEn = nameEn,
            legacyRu = nameRu,
            lang = lang
        )

    fun description(ancestryId: String, abilityIndex: Int, lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveAncestryAbilityField(
            ancestryId = ancestryId,
            abilityIndex = abilityIndex,
            abilityId = abilityId,
            selector = { it.description },
            defaultEn = descriptionEn,
            legacyRu = descriptionRu,
            lang = lang
        )

    fun naturalWeaponDamage(ancestryId: String, abilityIndex: Int, lang: AppLanguage = AppLanguageHolder.current): String? =
        LocalizationCatalog.resolveAncestryAbilityFieldOrNull(
            ancestryId = ancestryId,
            abilityIndex = abilityIndex,
            abilityId = abilityId,
            selector = { it.naturalWeaponDamage },
            defaultEn = naturalWeaponDamageEn,
            legacyRu = naturalWeaponDamageRu,
            lang = lang
        )
}

data class SwadeAncestry(
    val id: String,
    val nameRu: String,
    val summaryRu: String,
    val attributeStarts: Map<SwadeAttribute, Int> = emptyMap(),
    val attributeMaxOverrides: Map<SwadeAttribute, Int> = emptyMap(),
    val skillStarts: Map<String, Int> = emptyMap(),
    val skillMaxOverrides: Map<String, Int> = emptyMap(),
    val bonusEdges: Int = 0,
    val racialEdgeIds: List<String> = emptyList(),
    val racialHindranceIds: List<String> = emptyList(),
    val paceModifier: Int = 0,
    val toughnessModifier: Int = 0,
    val naturalArmor: Int = 0,
    val persuasionModifier: Int = 0,
    val hasHeritageChoice: Boolean = false,
    val abilities: List<RacialAbilityEntry> = emptyList(),
    val nameEn: String = "",
    val summaryEn: String = "",
    val parryModifier: Int = 0,
    val sizeModifier: Int = 0,
    val runningDieModifier: Int = 0,
    val skillModifiers: Map<String, Int> = emptyMap(),
    val attributePenalties: Map<SwadeAttribute, Int> = emptyMap(),
    val disabledCoreSkillIds: List<String> = emptyList(),
    val racialPowerIds: List<String> = emptyList()
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.name }, nameEn, nameRu, lang)

    fun summary(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.summary }, summaryEn, summaryRu, lang)
}

data class SwadeSkillDef(
    val id: String,
    val nameRu: String,
    val linkedAttribute: SwadeAttribute,
    val isCore: Boolean = false,
    val descriptionRu: String,
    val nameEn: String = "",
    val descriptionEn: String = ""
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.name }, nameEn, nameRu, lang)

    fun description(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.description }, descriptionEn, descriptionRu, lang)
}

enum class HindranceSeverity(
    val id: String,
    val titleRu: String,
    val points: Int,
    val titleEn: String = ""
) {
    MINOR("minor", "Мелкий", 1, "Minor"),
    MAJOR("major", "Крупный", 2, "Major");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_hindrance_severity_$id", titleEn, titleRu, lang)
}

data class HindranceCreationBudget(
    val attributePoints: Int? = null,
    val skillPoints: Int? = null,
    val skillPointBonus: Int = 0,
    val skillPointBonusAttribute: SwadeAttribute? = null
)

data class SwadeHindranceDef(
    val id: String,
    val groupId: String,
    val nameRu: String,
    val level: HindranceSeverity,
    val descriptionRu: String,
    val creationBudget: HindranceCreationBudget? = null,
    val effects: List<StatEffect> = emptyList(),
    val nameEn: String = "",
    val descriptionEn: String = "",
    val conflictsWithIds: List<String> = emptyList()
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.name }, nameEn, nameRu, lang)

    fun description(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.description }, descriptionEn, descriptionRu, lang)
}

enum class EdgeCategory(
    val id: String,
    val titleRu: String,
    val titleEn: String = ""
) {
    BACKGROUND("background", "Предыстории", "Background"),
    COMBAT("combat", "Боевые", "Combat"),
    LEADERSHIP("leadership", "Лидерские", "Leadership"),
    POWER("power", "Мистические", "Power"),
    PROFESSIONAL("professional", "Профессиональные", "Professional"),
    SOCIAL("social", "Социальные", "Social"),
    WEIRD("weird", "Сверхъестественные", "Weird"),
    LEGENDARY("legendary", "Легендарные", "Legendary");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_edge_category_$id", titleEn, titleRu, lang)

    companion object {
        fun fromId(id: String): EdgeCategory =
            entries.firstOrNull { it.id == id } ?: BACKGROUND
    }
}

sealed interface EdgeRequirement {
    data class RankReq(val minRank: SwadeRank) : EdgeRequirement
    data object WildCardReq : EdgeRequirement
    data class AttrReq(val attr: SwadeAttribute, val minDie: Int) : EdgeRequirement
    data class SkillReq(val skillId: String, val minDie: Int) : EdgeRequirement
    data class EdgeReq(val edgeId: String) : EdgeRequirement
    data class HindranceReq(val hindranceId: String) : EdgeRequirement
    data class OrReq(val children: List<EdgeRequirement>) : EdgeRequirement
}

data class CustomArcaneTraditionDef(
    val skillId: String,
    val startingPowers: Int = 2,
    val startingPp: Int = 10,
    val nameRu: String = "",
    val nameEn: String = ""
) {
    fun name(edgeId: String, lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(edgeId, { it.arcaneTraditionName }, nameEn, nameRu, lang)
}

data class SwadeEdgeDef(
    val id: String,
    val nameRu: String,
    val category: EdgeCategory,
    val requirements: List<EdgeRequirement> = emptyList(),
    val effects: List<StatEffect> = emptyList(),
    val reqSummaryRu: String,
    val descriptionRu: String,
    val nameEn: String = "",
    val reqSummaryEn: String = "",
    val descriptionEn: String = "",
    val arcaneTradition: CustomArcaneTraditionDef? = null,
    val conflictsWithIds: List<String> = emptyList()
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.name }, nameEn, nameRu, lang)

    fun reqSummary(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.reqSummary }, reqSummaryEn, reqSummaryRu, lang)

    fun description(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.description }, descriptionEn, descriptionRu, lang)
}

enum class GearCategory(
    val id: String,
    val titleRu: String,
    val titleEn: String = ""
) {
    MELEE("melee", "Ближний бой", "Melee"),
    RANGED("ranged", "Дальний бой", "Ranged"),
    ARMOR("armor", "Доспехи", "Armor"),
    SHIELD("shield", "Щиты", "Shields"),
    AMMO("ammo", "Боеприпасы", "Ammunition"),
    MISC("misc", "Снаряжение", "Adventuring Gear");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_gear_category_$id", titleEn, titleRu, lang)
}

enum class GearHandedness(
    val id: String,
    val shortRu: String,
    val shortEn: String,
    val titleRu: String,
    val titleEn: String
) {
    ONE_HANDED("one_handed", "1Р", "1H", "Одноручное", "One-handed"),
    TWO_HANDED("two_handed", "2Р", "2H", "Двуручное", "Two-handed");

    fun shortLabel(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_gear_handedness_${id}_short", shortEn, shortRu, lang)

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_gear_handedness_$id", titleEn, titleRu, lang)

    companion object {
        fun fromId(raw: String?): GearHandedness? {
            if (raw.isNullOrBlank()) return null
            val norm = raw.trim().lowercase()
            return when (norm) {
                "one_handed", "1h", "1p", "1р", "one", "single" -> ONE_HANDED
                "two_handed", "2h", "2p", "2р", "two", "double" -> TWO_HANDED
                else -> entries.firstOrNull { it.id.equals(norm, ignoreCase = true) }
            }
        }
    }
}

data class SwadeGearDef(
    val id: String,
    val nameRu: String,
    val category: GearCategory,
    val cost: Int,
    val weightKg: Double,
    val effects: List<StatEffect> = emptyList(),
    val descriptionRu: String,
    val groupRu: String = "",
    val damageRu: String? = null,
    val rangeRu: String? = null,
    val ap: Int? = null,
    val rof: Int? = null,
    val shots: Int? = null,
    val minStr: String? = null,
    val coverageRu: String? = null,
    val nameEn: String = "",
    val descriptionEn: String = "",
    val groupEn: String = "",
    val damageEn: String? = null,
    val rangeEn: String? = null,
    val coverageEn: String? = null,
    val ammoPackSize: Int? = null,
    val ammoGearIds: List<String> = emptyList(),
    val handedness: GearHandedness? = null,
    val ammoModifiers: AmmoModifiers? = null
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.name }, nameEn, nameRu, lang)

    fun description(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.description }, descriptionEn, descriptionRu, lang)

    fun group(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.group }, groupEn, groupRu, lang)

    fun damage(lang: AppLanguage = AppLanguageHolder.current): String? =
        LocalizationCatalog.resolveCatalogFieldOrNull(id, { it.damage }, damageEn, damageRu, lang)

    fun range(lang: AppLanguage = AppLanguageHolder.current): String? =
        LocalizationCatalog.resolveCatalogFieldOrNull(id, { it.range }, rangeEn, rangeRu, lang)

    fun coverage(lang: AppLanguage = AppLanguageHolder.current): String? =
        LocalizationCatalog.resolveCatalogFieldOrNull(id, { it.coverage }, coverageEn, coverageRu, lang)

    val armorBonus: Int
        get() = effects.filter { it.key == "derived:armor" && it.operator == "add" }
            .sumOf { it.value.toInt() }

    val parryBonus: Int
        get() = effects.filter { it.key == "derived:parry" && it.operator == "add" }
            .sumOf { it.value.toInt() }
}

data class PowerCastOption(
    val labelRu: String,
    val ppCost: Int,
    val damageOverride: String? = null,
    val noteRu: String? = null,
    val labelEn: String = "",
    val noteEn: String? = null
) {
    fun label(lang: AppLanguage = AppLanguageHolder.current): String =
        pickLocalized(labelRu, labelEn, lang)

    fun note(lang: AppLanguage = AppLanguageHolder.current): String? =
        pickLocalizedOrNull(noteRu, noteEn, lang)

    fun label(powerId: String, optionIndex: Int, lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolvePowerCastOptionField(powerId, optionIndex, { it.label }, labelEn, labelRu, lang)

    fun note(powerId: String, optionIndex: Int, lang: AppLanguage = AppLanguageHolder.current): String? =
        LocalizationCatalog.resolvePowerCastOptionFieldOrNull(powerId, optionIndex, { it.note }, noteEn, noteRu, lang)
}

data class SwadePowerDef(
    val id: String,
    val nameRu: String,
    val nameEn: String,
    val rank: SwadeRank,
    val ppCost: Int,
    val ppCostLabel: String,
    val rangeRu: String,
    val durationRu: String,
    val requirementsRu: String,
    val isCombat: Boolean,
    val damageRu: String? = null,
    val summaryRu: String,
    val descriptionRu: String,
    val modifiersRu: List<String> = emptyList(),
    val castOptions: List<PowerCastOption> = emptyList(),
    val ppCostLabelEn: String? = null,
    val rangeEn: String = "",
    val durationEn: String = "",
    val requirementsEn: String = "",
    val damageEn: String? = null,
    val summaryEn: String = "",
    val descriptionEn: String = "",
    val modifiersEn: List<String> = emptyList()
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.name }, nameEn, nameRu, lang)

    fun ppCostText(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.ppCostLabel }, ppCostLabelEn.orEmpty(), ppCostLabel, lang)

    fun range(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.range }, rangeEn, rangeRu, lang)

    fun duration(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.duration }, durationEn, durationRu, lang)

    fun requirements(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.requirements }, requirementsEn, requirementsRu, lang)

    fun damage(lang: AppLanguage = AppLanguageHolder.current): String? =
        LocalizationCatalog.resolveCatalogFieldOrNull(id, { it.damage }, damageEn, damageRu, lang)

    fun summary(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.summary }, summaryEn, summaryRu, lang)

    fun description(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.resolveCatalogField(id, { it.description }, descriptionEn, descriptionRu, lang)

    fun modifiers(lang: AppLanguage = AppLanguageHolder.current): List<String> =
        LocalizationCatalog.resolveCatalogList(id, { it.modifiers }, modifiersEn, modifiersRu, lang)
}

