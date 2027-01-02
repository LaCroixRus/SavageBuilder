package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import java.util.UUID

enum class WeaponAttackSkillOverride(
    val id: String,
    val skillId: String?,
    val titleRu: String,
    val titleEn: String
) {
    AUTO("auto", null, "Автоматически", "Automatic"),
    FIGHTING("fighting", "swade_core:skill_fighting", "Драка", "Fighting"),
    SHOOTING("shooting", "swade_core:skill_shooting", "Стрельба", "Shooting"),
    ATHLETICS("athletics", "swade_core:skill_athletics", "Атлетика (метание)", "Athletics (Thrown)");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_attack_skill_$id", titleEn, titleRu, lang)

    companion object {
        fun fromId(raw: String?): WeaponAttackSkillOverride =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class DamageElementType(
    val id: String,
    val titleRu: String,
    val titleEn: String,
    val badgeColorHex: Long
) {
    NONE("none", "Обычный / без типа", "Standard / Untyped", 0xFF787670L),
    FIRE("fire", "Огненный", "Fire", 0xFFD84315L),
    FROST("frost", "Ледяной", "Frost", 0xFF0288D1L),
    LIGHTNING("lightning", "Электрический", "Lightning", 0xFFF9A825L),
    ACID("acid", "Кислотный", "Acid", 0xFF558B2FL),
    POISON("poison", "Ядовитый", "Poison", 0xFF2E7D32L),
    RADIANT("radiant", "Святой / Свет", "Radiant", 0xFFD4AF37L),
    NECROTIC("necrotic", "Тёмный / Некро", "Necrotic", 0xFF6A1B9AL),
    ARCANE("arcane", "Мистический", "Arcane", 0xFF5E35B1L),
    CUSTOM("custom", "Свой тип", "Custom", 0xFF8D6E63L);

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_dmg_elem_$id", titleEn, titleRu, lang)

    fun resolveLabel(
        customLabel: String = "",
        lang: AppLanguage = AppLanguageHolder.current
    ): String? {
        return when (this) {
            NONE -> null
            CUSTOM -> customLabel.trim().take(32).ifBlank { null }
            else -> LocalizationCatalog.tr("model_dmg_elem_$id", titleEn, titleRu, lang)
        }
    }

    companion object {
        fun fromId(raw: String?): DamageElementType =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class GearUpgradeKind(
    val id: String,
    val titleRu: String,
    val titleEn: String
) {
    EXTRA_DAMAGE_DIE("extra_damage_die", "Доп. кубик урона", "Extra Damage Die"),
    FLAT_DAMAGE("flat_damage", "+N к урону", "+N Damage"),
    ATTACK_BONUS("attack_bonus", "+N к попаданию", "+N Attack Roll"),
    AP_BONUS("ap_bonus", "+N к бронебойности (ББ)", "+N Armor Piercing"),
    DAMAGE_DIE_STEP("damage_die_step", "Ступень кубика урона (±)", "Damage Die Step (±)"),
    MAGAZINE_BONUS("magazine_bonus", "+N к магазину", "+N Magazine"),
    ARMOR_BONUS("armor_bonus", "+N к броне", "+N Armor"),
    PARRY_BONUS("parry_bonus", "+N к парированию", "+N Parry");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_upgrade_kind_$id", titleEn, titleRu, lang)

    companion object {
        fun fromId(raw: String?): GearUpgradeKind =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: FLAT_DAMAGE
    }
}

data class GearUpgradeModifier(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "",
    val kind: GearUpgradeKind = GearUpgradeKind.FLAT_DAMAGE,
    val value: Int = 1,
    val dieCount: Int = 1,
    val dieSides: Int = 6,
    val damageType: DamageElementType = DamageElementType.NONE,
    val customDamageType: String = "",
    val enabled: Boolean = true
) {
    fun elementLabel(lang: AppLanguage = AppLanguageHolder.current): String? =
        damageType.resolveLabel(customDamageType, lang)

    fun summaryText(lang: AppLanguage = AppLanguageHolder.current): String {
        val core = when (kind) {
            GearUpgradeKind.EXTRA_DAMAGE_DIE -> {
                val count = dieCount.coerceIn(1, 6)
                val sides = dieSides.coerceIn(4, 20)
                val diceExpr = if (count == 1) "+1d$sides" else "+${count}d$sides"
                val el = elementLabel(lang)
                val dmgWord = LocalizationCatalog.tr("model_upgrade_word_damage", "damage", "урона", lang)
                if (el != null) "$diceExpr ($el)" else "$diceExpr $dmgWord"
            }
            GearUpgradeKind.FLAT_DAMAGE -> {
                val signVal = formatSigned(value)
                val el = elementLabel(lang)
                val dmgWord = LocalizationCatalog.tr("model_upgrade_word_damage", "damage", "урона", lang)
                if (el != null) "$signVal ($el)" else "$signVal $dmgWord"
            }
            GearUpgradeKind.ATTACK_BONUS -> {
                val lbl = LocalizationCatalog.tr("model_upgrade_lbl_attack", "Attack", "Попадание", lang)
                "${formatSigned(value)} $lbl"
            }
            GearUpgradeKind.AP_BONUS -> {
                val lbl = LocalizationCatalog.tr("model_upgrade_lbl_ap", "AP", "ББ", lang)
                "${formatSigned(value)} $lbl"
            }
            GearUpgradeKind.DAMAGE_DIE_STEP -> {
                val lbl = LocalizationCatalog.tr("model_ammo_mod_step", "die step", "ступ.", lang)
                "${formatSigned(value)} $lbl"
            }
            GearUpgradeKind.MAGAZINE_BONUS -> {
                val lbl = LocalizationCatalog.tr("model_upgrade_lbl_magazine", "Magazine", "Магазин", lang)
                "${formatSigned(value)} $lbl"
            }
            GearUpgradeKind.ARMOR_BONUS -> {
                val lbl = LocalizationCatalog.tr("model_upgrade_lbl_armor", "Armor", "Броня", lang)
                "${formatSigned(value)} $lbl"
            }
            GearUpgradeKind.PARRY_BONUS -> {
                val lbl = LocalizationCatalog.tr("model_upgrade_lbl_parry", "Parry", "Парирование", lang)
                "${formatSigned(value)} $lbl"
            }
        }
        val cleanLabel = label.trim()
        return if (cleanLabel.isNotBlank()) "$cleanLabel • $core" else core
    }

    private fun formatSigned(n: Int): String = if (n >= 0) "+$n" else "−${-n}"
}

data class ItemCustomOverrides(
    val displayNameOverride: String? = null,
    val customNotes: String? = null,
    val damageOverride: String? = null,
    val rangeOverride: String? = null,
    val apOverride: Int? = null,
    val rofOverride: Int? = null,
    val shotsOverride: Int? = null,
    val minStrOverride: String? = null,
    val handednessOverride: GearHandedness? = null,
    val attackSkillOverride: WeaponAttackSkillOverride = WeaponAttackSkillOverride.AUTO,
    val coverageOverrideRu: String? = null,
    val coverageOverrideEn: String? = null,
    val armorOverride: Int? = null,
    val parryOverride: Int? = null,
    val costOverride: Int? = null,
    val weightOverrideKg: Double? = null,
    val isTrademarkWeapon: Boolean = false,
    val ammoGearIdsOverride: List<String>? = null
) {
    val isEmpty: Boolean
        get() = displayNameOverride.isNullOrBlank() &&
            customNotes.isNullOrBlank() &&
            damageOverride.isNullOrBlank() &&
            rangeOverride.isNullOrBlank() &&
            apOverride == null &&
            rofOverride == null &&
            shotsOverride == null &&
            minStrOverride.isNullOrBlank() &&
            handednessOverride == null &&
            attackSkillOverride == WeaponAttackSkillOverride.AUTO &&
            coverageOverrideRu.isNullOrBlank() &&
            coverageOverrideEn.isNullOrBlank() &&
            armorOverride == null &&
            parryOverride == null &&
            costOverride == null &&
            weightOverrideKg == null &&
            !isTrademarkWeapon &&
            ammoGearIdsOverride == null
}

data class ExtraDamageDieSpec(
    val count: Int,
    val sides: Int,
    val typeLabel: String?,
    val sourceLabel: String?,
    val colorHex: Long?
)

data class FlatDamageBonusSpec(
    val value: Int,
    val typeLabel: String?,
    val sourceLabel: String?,
    val colorHex: Long?
)

data class ResolvedGearProfile(
    val displayName: String,
    val notes: String?,
    val category: GearCategory,
    val baseDamage: String?,
    val extraDamageDice: List<ExtraDamageDieSpec>,
    val flatDamageBonuses: List<FlatDamageBonusSpec>,
    val fullDamageText: String?,
    val range: String?,
    val ap: Int?,
    val rof: Int?,
    val shots: Int?,
    val minStr: String?,
    val handedness: GearHandedness?,
    val attackSkillId: String,
    val attackBonus: Int,
    val armorBonus: Int,
    val parryBonus: Int,
    val coverageRu: String?,
    val coverageEn: String?,
    val isModified: Boolean,
    val activeUpgrades: List<GearUpgradeModifier>,
    val coverageLocalized: String? = null,
    val isTrademarkWeapon: Boolean = false
) {
    fun coverage(lang: AppLanguage = AppLanguageHolder.current): String? =
        coverageLocalized?.takeIf { it.isNotBlank() }
            ?: if (lang == AppLanguage.EN && !coverageEn.isNullOrBlank()) coverageEn else coverageRu
}

object SwadeGearModifier {

    fun resolve(
        entry: InventoryEntry,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): ResolvedGearProfile {
        val gear = entry.resolvedCatalogGear(character)
        val ov = entry.overrides
        val activeUpgrades = entry.upgrades.filter { it.enabled }

        val category = gear?.category ?: entry.category

        val displayName = ov?.displayNameOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: run {
                if (gear != null) {
                    if (entry.isAmmoNormalized && gear.category == GearCategory.AMMO) {
                        SwadeAmmoRules.ammoCleanName(gear, lang)
                    } else {
                        gear.name(lang)
                    }
                } else {
                    entry.customName.ifBlank {
                        LocalizationCatalog.tr("model_gear_default_item", "Item", "Предмет", lang)
                    }
                }
            }

        val notes = ov?.customNotes?.trim()?.takeIf { it.isNotBlank() }
            ?: gear?.description(lang)?.takeIf { it.isNotBlank() }

        val ammoSnap = if (category == GearCategory.RANGED) entry.loadedAmmoSnapshot else null
        val ammoMods = ammoSnap?.modifiers
        val weaponDieStep = activeUpgrades.filter { it.kind == GearUpgradeKind.DAMAGE_DIE_STEP }.sumOf { it.value }
        val totalDieStep = weaponDieStep + (ammoMods?.damageDieStep ?: 0)
        val rawBaseDamage = ov?.damageOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: gear?.damage(lang)?.takeIf { it.isNotBlank() && it != "—" }
        val baseDamage = if (totalDieStep != 0) {
            SwadeAmmoStepMath.shiftDamageFormula(rawBaseDamage, totalDieStep)
        } else {
            rawBaseDamage
        }

        val extraDice = activeUpgrades
            .filter { it.kind == GearUpgradeKind.EXTRA_DAMAGE_DIE && it.dieCount > 0 && it.dieSides >= 4 }
            .map { up ->
                ExtraDamageDieSpec(
                    count = up.dieCount.coerceIn(1, 6),
                    sides = up.dieSides.coerceIn(4, 20),
                    typeLabel = up.elementLabel(lang),
                    sourceLabel = up.label.trim().takeIf { it.isNotBlank() },
                    colorHex = if (up.damageType != DamageElementType.NONE) up.damageType.badgeColorHex else null
                )
            }

        val weaponFlatDamage = activeUpgrades
            .filter { it.kind == GearUpgradeKind.FLAT_DAMAGE && it.value != 0 }
            .map { up ->
                FlatDamageBonusSpec(
                    value = up.value,
                    typeLabel = up.elementLabel(lang),
                    sourceLabel = up.label.trim().takeIf { it.isNotBlank() },
                    colorHex = if (up.damageType != DamageElementType.NONE) up.damageType.badgeColorHex else null
                )
            }
        val ammoFlatDamage = if (ammoMods != null && ammoMods.flatDamage != 0) {
            listOf(
                FlatDamageBonusSpec(
                    value = ammoMods.flatDamage,
                    typeLabel = ammoMods.elementLabel(lang),
                    sourceLabel = ammoSnap.displayName.takeIf { it.isNotBlank() },
                    colorHex = if (ammoMods.damageType != DamageElementType.NONE) ammoMods.damageType.badgeColorHex else null
                )
            )
        } else emptyList()
        val flatDamage = weaponFlatDamage + ammoFlatDamage

        val baseFullDamageText = formatCombinedDamage(
            baseDamage = baseDamage,
            extraDice = extraDice,
            flatBonuses = flatDamage
        )
        val ammoElemTag = if (ammoMods != null && ammoMods.flatDamage == 0) {
            ammoMods.elementLabel(lang)
        } else null
        val fullDamageText = when {
            baseFullDamageText != null && ammoElemTag != null -> "$baseFullDamageText ($ammoElemTag)"
            else -> baseFullDamageText
        }

        val range = ov?.rangeOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: gear?.range(lang)?.takeIf { it.isNotBlank() }

        val baseAp = ov?.apOverride ?: gear?.ap ?: 0
        val apBonus = activeUpgrades.filter { it.kind == GearUpgradeKind.AP_BONUS }.sumOf { it.value } +
            (ammoMods?.apBonus ?: 0)
        val totalAp = (baseAp + apBonus).coerceAtLeast(0).takeIf { it > 0 }

        val rof = ov?.rofOverride?.coerceAtLeast(1) ?: gear?.rof

        val baseShots = ov?.shotsOverride ?: gear?.shots ?: 0
        val magBonus = activeUpgrades.filter { it.kind == GearUpgradeKind.MAGAZINE_BONUS }.sumOf { it.value }
        val totalShots = (baseShots + magBonus).takeIf { it > 0 }

        val minStr = ov?.minStrOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: gear?.minStr?.takeIf { it.isNotBlank() }

        val handedness = ov?.handednessOverride ?: gear?.handedness

        val attackSkillId = when (ov?.attackSkillOverride ?: WeaponAttackSkillOverride.AUTO) {
            WeaponAttackSkillOverride.AUTO -> SwadeDiceRoller.attackSkillForWeapon(gear, category)
            WeaponAttackSkillOverride.FIGHTING -> "swade_core:skill_fighting"
            WeaponAttackSkillOverride.SHOOTING -> "swade_core:skill_shooting"
            WeaponAttackSkillOverride.ATHLETICS -> "swade_core:skill_athletics"
        }

        val attackBonus = activeUpgrades
            .filter { it.kind == GearUpgradeKind.ATTACK_BONUS }
            .sumOf { it.value } + (ammoMods?.attackBonus ?: 0)

        val baseArmor = ov?.armorOverride ?: gear?.armorBonus ?: entry.armorBonus
        val armorUp = activeUpgrades.filter { it.kind == GearUpgradeKind.ARMOR_BONUS }.sumOf { it.value }
        val totalArmor = (baseArmor + armorUp).coerceAtLeast(0)

        val baseParry = ov?.parryOverride ?: gear?.parryBonus ?: entry.parryBonus
        val parryUp = activeUpgrades.filter { it.kind == GearUpgradeKind.PARRY_BONUS }.sumOf { it.value }
        val totalParry = baseParry + parryUp

        val covRu = ov?.coverageOverrideRu?.trim()?.takeIf { it.isNotBlank() } ?: gear?.coverageRu
        val covEn = ov?.coverageOverrideEn?.trim()?.takeIf { it.isNotBlank() } ?: gear?.coverageEn
        val covLocalized = if (!ov?.coverageOverrideEn.isNullOrBlank() || !ov?.coverageOverrideRu.isNullOrBlank()) {
            if (lang == AppLanguage.EN) covEn ?: covRu else covRu ?: covEn
        } else {
            gear?.coverage(lang)
        }

        val isModified = (ov != null && !ov.isEmpty) || entry.upgrades.isNotEmpty()

        return ResolvedGearProfile(
            displayName = displayName,
            notes = notes,
            category = category,
            baseDamage = baseDamage,
            extraDamageDice = extraDice,
            flatDamageBonuses = flatDamage,
            fullDamageText = fullDamageText,
            range = range,
            ap = totalAp,
            rof = rof,
            shots = totalShots,
            minStr = minStr,
            handedness = handedness,
            attackSkillId = attackSkillId,
            attackBonus = attackBonus,
            armorBonus = totalArmor,
            parryBonus = totalParry,
            coverageRu = covRu,
            coverageEn = covEn,
            isModified = isModified,
            activeUpgrades = activeUpgrades,
            coverageLocalized = covLocalized,
            isTrademarkWeapon = ov?.isTrademarkWeapon == true
        )
    }

    fun formatCombinedDamage(
        baseDamage: String?,
        extraDice: List<ExtraDamageDieSpec>,
        flatBonuses: List<FlatDamageBonusSpec>
    ): String? {
        val parts = mutableListOf<String>()
        if (!baseDamage.isNullOrBlank()) {
            parts += baseDamage
        }
        extraDice.forEach { die ->
            val diceStr = "+${die.count}d${die.sides}"
            parts += if (!die.typeLabel.isNullOrBlank()) "$diceStr (${die.typeLabel})" else diceStr
        }
        flatBonuses.forEach { flat ->
            val signStr = if (flat.value >= 0) "+${flat.value}" else "−${-flat.value}"
            parts += if (!flat.typeLabel.isNullOrBlank()) "$signStr (${flat.typeLabel})" else signStr
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    fun applyModificationToInventory(
        items: List<InventoryEntry>,
        targetUid: String,
        newOverrides: ItemCustomOverrides?,
        newUpgrades: List<GearUpgradeModifier>,
        splitSingleFromStack: Boolean = true,
        newCost: Int? = null,
        newWeightKg: Double? = null
    ): Pair<List<InventoryEntry>, String?> {
        val idx = items.indexOfFirst { it.uid == targetUid }
        if (idx < 0) return items to null
        val original = items[idx]

        val cleanedOverrides = newOverrides?.takeIf { !it.isEmpty }
        val resolvedWeight = newWeightKg?.takeIf { it.isFinite() && it >= 0.0 } ?: original.unitWeightKg
        val resolvedCost = newCost?.coerceAtLeast(0) ?: original.unitCost

        fun buildModifiedCopy(baseEntry: InventoryEntry, newUid: String, qty: Int): InventoryEntry {
            val draft = baseEntry.copy(
                uid = newUid,
                quantity = qty,
                unitCost = resolvedCost,
                unitWeightKg = resolvedWeight,
                overrides = cleanedOverrides,
                upgrades = newUpgrades
            )
            val newCap = resolve(draft).shots
            val adjustedLoaded = when {
                newCap == null || newCap <= 0 -> null
                baseEntry.loadedAmmo == null -> newCap
                else -> baseEntry.loadedAmmo.coerceIn(0, newCap)
            }
            return draft.copy(loadedAmmo = adjustedLoaded)
        }

        val shouldSplit = splitSingleFromStack && original.category != GearCategory.AMMO
        return if (original.quantity > 1 && shouldSplit) {
            val remainder = original.copy(quantity = original.quantity - 1)
            val newUid = UUID.randomUUID().toString()
            val modified = buildModifiedCopy(original, newUid = newUid, qty = 1)
            val updatedList = buildList(items.size + 1) {
                items.forEachIndexed { i, entry ->
                    if (i == idx) {
                        add(remainder)
                        add(modified)
                    } else {
                        add(entry)
                    }
                }
            }
            updatedList to newUid
        } else {
            val modified = buildModifiedCopy(original, newUid = original.uid, qty = original.quantity)
            val updatedList = items.toMutableList().apply { set(idx, modified) }
            updatedList to original.uid
        }
    }

    fun resetModificationInInventory(
        items: List<InventoryEntry>,
        targetUid: String
    ): List<InventoryEntry> {
        return items.map { entry ->
            if (entry.uid != targetUid) return@map entry
            val catalogGear = entry.resolvedCatalogGear()
            val cleared = if (catalogGear != null) {
                val packSize = if (entry.isAmmoNormalized && catalogGear.category == GearCategory.AMMO) {
                    SwadeAmmoRules.ammoPackSize(catalogGear.id).coerceAtLeast(1)
                } else {
                    1
                }
                entry.copy(
                    unitCost = catalogGear.cost,
                    unitWeightKg = catalogGear.weightKg / packSize,
                    overrides = null,
                    upgrades = emptyList()
                )
            } else {
                entry.copy(overrides = null, upgrades = emptyList())
            }
            val origCap = catalogGear?.shots?.takeIf { it > 0 }
            val adjustedLoaded = when {
                origCap == null -> null
                cleared.loadedAmmo == null -> origCap
                else -> cleared.loadedAmmo.coerceIn(0, origCap)
            }
            cleared.copy(loadedAmmo = adjustedLoaded)
        }
    }
}
