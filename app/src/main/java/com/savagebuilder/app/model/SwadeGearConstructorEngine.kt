package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

data class CustomGearDraft(
    val moduleId: String? = null,
    val category: GearCategory = GearCategory.MELEE,
    val name: String = "",
    val group: String = "",
    val cost: Int = 100,
    val weightKg: Double = 1.0,
    val description: String = "",
    val damage: String = "Str+d6",
    val range: String = "",
    val ap: Int? = null,
    val rof: Int? = null,
    val shots: Int? = null,
    val minStr: String? = "d6",
    val handedness: GearHandedness? = GearHandedness.ONE_HANDED,
    val isThrownWeapon: Boolean = false,
    val ammoGearIds: List<String> = emptyList(),
    val armorBonus: Int = 0,
    val parryBonus: Int = 0,
    val coverageZones: Set<ArmorBodyZone> = setOf(ArmorBodyZone.TORSO, ArmorBodyZone.ARMS),
    val ammoPackSize: Int = 20,
    val ammoModifiers: AmmoModifiers = AmmoModifiers()
)

data class GearDraftValidation(
    val isValid: Boolean,
    val issues: List<String> = emptyList()
)

object SwadeGearConstructorEngine {

    val SUPPORTED_CATEGORIES: List<GearCategory> = listOf(
        GearCategory.MELEE,
        GearCategory.RANGED,
        GearCategory.ARMOR,
        GearCategory.SHIELD,
        GearCategory.AMMO
    )

    val RANGE_PRESETS: List<String> = listOf(
        "3/6/12",
        "5/10/20",
        "12/24/48",
        "15/30/60",
        "24/48/96"
    )

    val MIN_STR_OPTIONS: List<String?> = listOf(null, "d4", "d6", "d8", "d10", "d12")

    fun formatCoveragePair(zones: Set<ArmorBodyZone>): Pair<String?, String?> {
        if (zones.isEmpty()) return null to null
        if (zones.size == ArmorBodyZone.entries.size) {
            return "Всё тело" to "Full body"
        }
        val ordered = ArmorBodyZone.entries.filter { it in zones }
        val ru = ordered.joinToString(", ") { it.titleRu }
        val en = ordered.joinToString(", ") { it.titleEn.ifBlank { it.titleRu } }
        return ru to en
    }

    fun formatCoverage(
        zones: Set<ArmorBodyZone>,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        if (zones.isEmpty()) return ""
        if (zones.size == ArmorBodyZone.entries.size) {
            return LocalizationCatalog.tr("model_gear_full_body", "Full body", "Всё тело", lang)
        }
        val ordered = ArmorBodyZone.entries.filter { it in zones }
        return ordered.joinToString(", ") { it.title(lang) }
    }

    fun buildEffectsForDraft(draft: CustomGearDraft): List<StatEffect> = buildList {
        when (draft.category) {
            GearCategory.ARMOR -> {
                if (draft.armorBonus != 0) {
                    add(StatEffect("derived:armor", "add", draft.armorBonus.toDouble()))
                }
                if (draft.parryBonus != 0) {
                    add(StatEffect("derived:parry", "add", draft.parryBonus.toDouble()))
                }
            }
            GearCategory.SHIELD -> {
                if (draft.armorBonus != 0) {
                    add(StatEffect("derived:armor", "add", draft.armorBonus.toDouble()))
                }
                if (draft.parryBonus != 0) {
                    add(StatEffect("derived:parry", "add", draft.parryBonus.toDouble()))
                }
            }
            GearCategory.MELEE,
            GearCategory.RANGED -> {
                if (draft.parryBonus != 0) {
                    add(StatEffect("derived:parry", "add", draft.parryBonus.toDouble()))
                }
            }
            else -> Unit
        }
    }

    fun validateDraft(
        draft: CustomGearDraft,
        lang: AppLanguage = AppLanguageHolder.current
    ): GearDraftValidation {
        val issues = mutableListOf<String>()
        if (draft.name.trim().isEmpty()) {
            issues += LocalizationCatalog.tr(
                key = "model_gear_err_name",
                defaultEn = "Enter item name",
                legacyRu = "Укажите название предмета",
                lang = lang
            )
        }
        when (draft.category) {
            GearCategory.MELEE -> {
                if (!SwadeDiceRoller.canRollDamage(draft.damage)) {
                    issues += LocalizationCatalog.tr(
                        key = "model_gear_err_damage_melee",
                        defaultEn = "Enter a valid damage formula (e.g. Str+d6)",
                        legacyRu = "Укажите формулу урона (напр., Сил+d6)",
                        lang = lang
                    )
                }
            }
            GearCategory.RANGED -> {
                if (!SwadeDiceRoller.canRollDamage(draft.damage)) {
                    issues += LocalizationCatalog.tr(
                        key = "model_gear_err_damage_ranged",
                        defaultEn = "Enter a valid damage formula (e.g. 2d6)",
                        legacyRu = "Укажите формулу урона (напр., 2d6)",
                        lang = lang
                    )
                }
                val rng = draft.range.trim()
                if (rng.isEmpty() || !Regex("""^\d+\s*/\s*\d+\s*/\s*\d+$""").matches(rng)) {
                    issues += LocalizationCatalog.tr(
                        key = "model_gear_err_range",
                        defaultEn = "Range must use Short/Med/Long format (e.g. 12/24/48)",
                        legacyRu = "Дистанция должна быть в формате К/С/Д (напр., 12/24/48)",
                        lang = lang
                    )
                }
            }
            GearCategory.ARMOR -> {
                if (draft.armorBonus <= 0) {
                    issues += LocalizationCatalog.tr(
                        key = "model_gear_err_armor_bonus",
                        defaultEn = "Armor bonus must be at least +1",
                        legacyRu = "Бонус брони должен быть не меньше +1",
                        lang = lang
                    )
                }
                if (draft.coverageZones.isEmpty()) {
                    issues += LocalizationCatalog.tr(
                        key = "model_gear_err_coverage",
                        defaultEn = "Select at least one protected body zone",
                        legacyRu = "Выберите хотя бы одну зону защиты",
                        lang = lang
                    )
                }
            }
            GearCategory.SHIELD -> {
                if (draft.parryBonus <= 0 && draft.armorBonus <= 0) {
                    issues += LocalizationCatalog.tr(
                        key = "model_gear_err_shield_bonus",
                        defaultEn = "Shield should grant at least +1 Parry",
                        legacyRu = "Щит должен давать хотя бы +1 к Парированию",
                        lang = lang
                    )
                }
            }
            else -> Unit
        }
        return GearDraftValidation(isValid = issues.isEmpty(), issues = issues)
    }

    fun buildGearPackage(
        draft: CustomGearDraft,
        lang: AppLanguage = AppLanguageHolder.current
    ): CustomModulePackage {
        val cleanName = draft.name.trim().take(60).ifBlank { "Custom Gear" }
        val moduleId = draft.moduleId?.takeIf { it.isNotBlank() }
            ?: buildGearModuleId(cleanName)

        val isWeapon = draft.category == GearCategory.MELEE || draft.category == GearCategory.RANGED
        val isRanged = draft.category == GearCategory.RANGED
        val isArmor = draft.category == GearCategory.ARMOR

        val cleanDamage = draft.damage.trim().takeIf { isWeapon && it.isNotBlank() }
        val normalizedDamageRu = cleanDamage
        val normalizedDamageEn = cleanDamage?.let { toEnglishDamageFormula(it) }

        val cleanRange = draft.range.trim().replace(Regex("\\s*/\\s*"), "/").takeIf { isRanged && it.isNotBlank() }
        val (covRu, covEn) = if (isArmor) formatCoveragePair(draft.coverageZones) else (null to null)

        val baseDesc = draft.description.trim()
        val thrownHintRu = if (isRanged && draft.isThrownWeapon && !baseDesc.contains("Атлетика", ignoreCase = true)) {
            if (baseDesc.isBlank()) "Метательное оружие (навык Атлетика)." else "$baseDesc\nМетательное оружие (навык Атлетика)."
        } else {
            baseDesc
        }
        val thrownHintEn = if (isRanged && draft.isThrownWeapon && !baseDesc.contains("Athletics", ignoreCase = true)) {
            if (baseDesc.isBlank()) "Thrown weapon (Athletics)." else "$baseDesc\nThrown weapon (Athletics)."
        } else {
            baseDesc
        }

        val finalDescRu = thrownHintRu.ifBlank { cleanName }
        val finalDescEn = thrownHintEn.ifBlank { cleanName }
        val cleanGroup = draft.group.trim().take(40)
        val effects = buildEffectsForDraft(draft)

        val gear = SwadeGearDef(
            id = "$moduleId:gear",
            nameRu = cleanName,
            category = draft.category,
            cost = draft.cost.coerceAtLeast(0),
            weightKg = draft.weightKg.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0,
            effects = effects,
            descriptionRu = finalDescRu,
            groupRu = cleanGroup,
            damageRu = normalizedDamageRu,
            rangeRu = cleanRange,
            ap = if (isWeapon) draft.ap?.takeIf { it > 0 } else null,
            rof = if (isRanged) (draft.rof ?: 1).coerceIn(1, 10) else null,
            shots = if (isRanged) draft.shots?.takeIf { it > 0 } else null,
            minStr = if (draft.category == GearCategory.AMMO) null else draft.minStr?.takeIf { it.isNotBlank() },
            coverageRu = covRu,
            nameEn = cleanName,
            descriptionEn = finalDescEn,
            groupEn = cleanGroup,
            damageEn = normalizedDamageEn,
            rangeEn = cleanRange,
            coverageEn = covEn,
            ammoPackSize = if (draft.category == GearCategory.AMMO) draft.ammoPackSize.coerceIn(1, 999) else null,
            ammoGearIds = if (isRanged && !draft.isThrownWeapon) draft.ammoGearIds.distinct() else emptyList(),
            handedness = if (draft.category == GearCategory.ARMOR || draft.category == GearCategory.AMMO) null else draft.handedness,
            ammoModifiers = if (draft.category == GearCategory.AMMO) draft.ammoModifiers.takeIf { !it.isEmpty } else null
        )

        val summaryBits = buildList {
            add(draft.category.title(lang))
            cleanDamage?.let { add(it) }
            if (gear.armorBonus > 0) {
                add(
                    LocalizationCatalog.tr(
                        key = "model_gear_ctor_armor_summary",
                        defaultEn = "Armor +%1\$d",
                        legacyRu = "Броня +%1\$d",
                        lang = lang,
                        gear.armorBonus
                    )
                )
            }
            if (gear.parryBonus > 0) {
                add(
                    LocalizationCatalog.tr(
                        key = "model_gear_ctor_parry_summary",
                        defaultEn = "Parry +%1\$d",
                        legacyRu = "Парир. +%1\$d",
                        lang = lang,
                        gear.parryBonus
                    )
                )
            }
            gear.handedness?.let { add(it.shortLabel(lang)) }
            if (draft.category == GearCategory.AMMO) {
                add("×${gear.ammoPackSize ?: 1}")
                gear.ammoModifiers?.summaryText(lang, includeShotgunMode = true)?.takeIf { it.isNotBlank() }?.let(::add)
            }
            add("$${gear.cost}")
        }

        val metadata = CustomModuleMetadata(
            id = moduleId,
            name = cleanName,
            badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
            badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX,
            enabled = true,
            importedAt = System.currentTimeMillis(),
            description = summaryBits.joinToString(" • ").take(200),
            origin = CustomModuleMetadata.MODULE_ORIGIN_GEAR_CONSTRUCTOR,
            counts = CustomModuleItemCounts(gear = 1)
        )
        return CustomModulePackage(
            metadata = metadata,
            gear = listOf(gear)
        )
    }

    fun extractGearDraft(pkg: CustomModulePackage): CustomGearDraft? {
        val gear = pkg.gear.firstOrNull() ?: return null
        val zones = SwadeArmorZones.parseCoverageZones(gear.coverageRu ?: gear.coverageEn)
            .ifEmpty { setOf(ArmorBodyZone.TORSO) }
        val isThrown = gear.category == GearCategory.RANGED && (
            gear.descriptionRu.contains("Атлетика", ignoreCase = true) ||
                gear.descriptionEn.contains("Athletics", ignoreCase = true) ||
                gear.groupRu.contains("метатель", ignoreCase = true) ||
                gear.groupEn.contains("thrown", ignoreCase = true)
            )
        val lang = AppLanguageHolder.current
        return CustomGearDraft(
            moduleId = pkg.metadata.id,
            category = if (gear.category in SUPPORTED_CATEGORIES) gear.category else GearCategory.MELEE,
            name = gear.name(lang),
            group = gear.group(lang),
            cost = gear.cost,
            weightKg = gear.weightKg,
            description = gear.description(lang),
            damage = gear.damage(lang).orEmpty().ifBlank {
                if (gear.category == GearCategory.RANGED) {
                    "2d6"
                } else {
                    LocalizationCatalog.tr("model_gear_ctor_default_melee_dmg", "Str+d6", "Сил+d6", lang)
                }
            },
            range = gear.range(lang).orEmpty(),
            ap = gear.ap,
            rof = gear.rof,
            shots = gear.shots,
            minStr = gear.minStr,
            handedness = gear.handedness,
            isThrownWeapon = isThrown,
            ammoGearIds = gear.ammoGearIds,
            armorBonus = gear.armorBonus,
            parryBonus = gear.parryBonus,
            coverageZones = zones,
            ammoPackSize = gear.ammoPackSize?.coerceIn(1, 999) ?: 20,
            ammoModifiers = gear.ammoModifiers ?: AmmoModifiers()
        )
    }

    fun toEnglishDamageFormula(raw: String): String {
        return raw
            .replace(Regex("""(?i)\bсила\b"""), "Str")
            .replace(Regex("""(?i)\bсил\b"""), "Str")
            .replace("Сила", "Str", ignoreCase = true)
            .replace("Сил", "Str", ignoreCase = true)
    }

    private fun buildGearModuleId(rawName: String): String {
        val asciiSlug = SwadeIdUtils.buildSafeAsciiSlug(
            raw = rawName,
            maxLength = 28,
            fallbackPrefix = "item"
        )
        return "custom_gear_$asciiSlug"
    }
}
