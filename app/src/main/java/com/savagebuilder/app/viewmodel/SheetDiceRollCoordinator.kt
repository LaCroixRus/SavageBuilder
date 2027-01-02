package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.DiceRollResult
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.NaturalWeaponDef
import com.savagebuilder.app.model.RollKind
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDiceRoller
import com.savagebuilder.app.model.SwadeDie
import kotlinx.coroutines.CoroutineScope

internal interface SheetCoordinatorHost {
    val currentCharacter: SwadeCharacter
    val fallbackCharacterId: String
    val scope: CoroutineScope
    fun emitMessage(message: String)
    fun emitError(message: String)
    fun persistUpdatedCharacter(
        updated: SwadeCharacter,
        toastMessage: String? = null,
        diceRoll: DiceRollResult? = null
    )

    fun recordRollResult(
        result: DiceRollResult,
        updatedCharacter: SwadeCharacter = currentCharacter
    )
}

internal fun buildRollModifierBreakdown(
    lang: AppLanguage,
    dieSides: Int,
    bonusModifier: Int = 0,
    bonusLabel: String = LocalizationCatalog.tr("model_sheet_vm_mod_bonus", "Bonus", "Бонус", lang),
    untrainedPenalty: Int = 0,
    woundPenalty: Int = 0,
    fatiguePenalty: Int = 0,
    distractedPenalty: Int = 0,
    rangePenalty: Int = 0,
    offHandPenalty: Int = 0,
    isOffHand: Boolean = false,
    itemBonus: Int = 0,
    shotgunBonus: Int = 0,
    trademarkBonus: Int = 0
): String? {
    fun fmt(value: Int): String = if (value > 0) "+$value" else "−${-value}"
    val parts = mutableListOf<String>()
    val dieMod = SwadeDie.fromSides(dieSides).rollModifier
    if (dieMod != 0) {
        parts.add("${SwadeDie.formatSides(dieSides)} (${fmt(dieMod)})")
    }
    if (untrainedPenalty != 0) {
        parts.add(
            LocalizationCatalog.tr(
                "model_sheet_vm_mod_untrained",
                "Untrained %s",
                "Неизуч. %s",
                lang,
                fmt(untrainedPenalty)
            )
        )
    }
    if (bonusModifier != 0) {
        parts.add("$bonusLabel ${fmt(bonusModifier)}")
    }
    if (itemBonus != 0) {
        parts.add(
            LocalizationCatalog.tr(
                "model_sheet_vm_mod_item",
                "Mod %s",
                "Улучш. %s",
                lang,
                fmt(itemBonus)
            )
        )
    }
    if (shotgunBonus != 0) {
        parts.add(
            LocalizationCatalog.tr(
                "model_shotgun_mod_buckshot",
                "Buckshot %s",
                "Картечь %s",
                lang,
                fmt(shotgunBonus)
            )
        )
    }
    if (trademarkBonus != 0) {
        parts.add(
            LocalizationCatalog.tr(
                "model_sheet_vm_mod_trademark",
                "Trademark %s",
                "Именное %s",
                lang,
                fmt(trademarkBonus)
            )
        )
    }
    if (offHandPenalty != 0) {
        parts.add(
            LocalizationCatalog.tr(
                "model_sheet_vm_mod_off_hand",
                "Off-hand %s",
                "Вторая рука %s",
                lang,
                fmt(offHandPenalty)
            )
        )
    } else if (isOffHand) {
        parts.add(
            LocalizationCatalog.tr(
                "model_sheet_vm_mod_off_hand_ambi",
                "Off-hand 0 (Ambidextrous)",
                "Вторая рука 0 (Амбидекстр)",
                lang
            )
        )
    }
    if (woundPenalty != 0) {
        parts.add(
            LocalizationCatalog.tr(
                "model_sheet_vm_mod_wounds",
                "Wounds %s",
                "Раны %s",
                lang,
                fmt(woundPenalty)
            )
        )
    }
    if (fatiguePenalty != 0) {
        parts.add(
            LocalizationCatalog.tr(
                "model_sheet_vm_mod_fatigue",
                "Fatigue %s",
                "Усталость %s",
                lang,
                fmt(fatiguePenalty)
            )
        )
    }
    if (distractedPenalty != 0) {
        parts.add(
            LocalizationCatalog.tr(
                "model_sheet_vm_mod_distracted",
                "Distracted %s",
                "Отвлечён %s",
                lang,
                fmt(distractedPenalty)
            )
        )
    }
    if (rangePenalty != 0) {
        parts.add(
            LocalizationCatalog.tr(
                "model_sheet_vm_mod_range",
                "Range %s",
                "Дистанция %s",
                lang,
                fmt(rangePenalty)
            )
        )
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
}

internal class SheetDiceRollCoordinator(
    private val host: SheetCoordinatorHost,
    private val lastAttackRangeProvider: (String) -> CombatRangeBand = { CombatRangeBand.SHORT },
    private val lastFiredAmmoSnapshotProvider: (String) -> com.savagebuilder.app.model.LoadedAmmoSnapshot? = { null }
) {
    fun rollDice(label: String, dieSides: Int, bonusModifier: Int = 0) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val woundPenalty = SwadeCalculator.woundPenalty(char)
        val fatiguePenalty = -char.fatigue.toInt().coerceAtMost(2)
        val distractedPenalty = if (char.distracted) -2 else 0
        val breakdown = buildRollModifierBreakdown(
            lang = lang,
            dieSides = dieSides,
            bonusModifier = bonusModifier,
            woundPenalty = woundPenalty,
            fatiguePenalty = fatiguePenalty,
            distractedPenalty = distractedPenalty
        )
        val result = SwadeDiceRoller.rollTrait(
            label = label,
            dieSides = dieSides,
            modifier = bonusModifier + woundPenalty + fatiguePenalty + distractedPenalty
        ).copy(
            rollKind = RollKind.TRAIT,
            modifierBreakdown = breakdown
        )
        host.recordRollResult(result)
    }

    fun rollNaturalWeaponAttack(naturalWeapon: NaturalWeaponDef) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val derived = SwadeCalculator.calculateDerivedStats(char)
        val skillId = "swade_core:skill_fighting"
        val skillDef = SwadeCatalog.resolveSkill(char, skillId)
        val rawSkillDie = char.skillDie(skillId)
        val isUntrained = rawSkillDie < 4
        val dieToRoll = if (isUntrained) 4 else rawSkillDie
        val untrainedPenalty = if (isUntrained) -2 else 0
        val skillMod = derived.skillModifiers[skillId] ?: 0
        val woundPenalty = SwadeCalculator.woundPenalty(char)
        val fatiguePenalty = -char.fatigue.toInt().coerceAtMost(2)
        val distractedPenalty = if (char.distracted) -2 else 0

        val skillLabel = buildString {
            append(
                skillDef?.name(lang) ?: LocalizationCatalog.tr(
                    "model_sheet_vm_fallback_fighting",
                    "Fighting",
                    "Драка",
                    lang
                )
            )
            if (isUntrained) {
                append(
                    LocalizationCatalog.tr(
                        "model_sheet_vm_untrained_suffix",
                        ", untrained",
                        ", неизуч.",
                        lang
                    )
                )
            }
        }
        val attackVerb = LocalizationCatalog.tr("model_sheet_vm_verb_attack", "Attack", "Попадание", lang)
        val breakdown = buildRollModifierBreakdown(
            lang = lang,
            dieSides = dieToRoll,
            bonusModifier = skillMod,
            bonusLabel = LocalizationCatalog.tr("model_sheet_vm_mod_skill", "Skill", "Навык", lang),
            untrainedPenalty = untrainedPenalty,
            woundPenalty = woundPenalty,
            fatiguePenalty = fatiguePenalty,
            distractedPenalty = distractedPenalty
        )
        val result = SwadeDiceRoller.rollTrait(
            label = "${naturalWeapon.name(lang)} — $attackVerb ($skillLabel)",
            dieSides = dieToRoll,
            modifier = untrainedPenalty + skillMod + woundPenalty + fatiguePenalty + distractedPenalty
        ).copy(
            rollKind = RollKind.ATTACK,
            modifierBreakdown = breakdown
        )
        host.recordRollResult(result)
    }

    fun rollNaturalWeaponDamage(naturalWeapon: NaturalWeaponDef, withRaise: Boolean = false) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val derived = SwadeCalculator.calculateDerivedStats(char)
        val strengthPenalty = derived.attributeModifiers[SwadeAttribute.STRENGTH] ?: 0
        val result = SwadeDiceRoller.rollWeaponDamage(
            weaponName = naturalWeapon.name(lang),
            damageSpec = naturalWeapon.damage(lang),
            strengthDieSides = char.strengthDie.toInt(),
            withRaise = withRaise,
            lang = lang,
            meleeStrengthPenalty = strengthPenalty
        )
        host.recordRollResult(result)
    }

    fun rollWeaponDamage(
        entry: InventoryEntry,
        withRaise: Boolean = false,
        rangeBandOverride: CombatRangeBand? = null,
        doubleBarrel: Boolean = false
    ) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val rawLiveEntry = char.inventoryItems.firstOrNull { it.uid == entry.uid } ?: entry
        val magNow = rawLiveEntry.effectiveLoadedAmmo()
        val lastFired = if (magNow == 0 || (rawLiveEntry.magazineCapacity() == null && com.savagebuilder.app.model.SwadeAmmoVariantEngine.availableCountForVariant(char.inventoryItems, com.savagebuilder.app.model.SwadeAmmoVariantEngine.resolveActiveSnapshot(rawLiveEntry, lang, char)?.variantKey.orEmpty(), lang, char) == 0)) {
            lastFiredAmmoSnapshotProvider(rawLiveEntry.uid)
        } else null
        val liveEntry = if (lastFired != null) {
            rawLiveEntry.copy(loadedAmmoTypeId = lastFired.catalogGearId, loadedAmmoSnapshot = lastFired)
        } else {
            rawLiveEntry
        }
        val activeSnap = com.savagebuilder.app.model.SwadeAmmoVariantEngine.resolveActiveSnapshot(liveEntry, lang, char)
        val profile = liveEntry.resolvedProfile(lang)
        val isShotgun = SwadeShotgunRules.usesShotgunBallistics(liveEntry)
        val effectiveBand = if (isShotgun) {
            SwadeShotgunRules.clampRangeBand(liveEntry, rangeBandOverride ?: lastAttackRangeProvider(liveEntry.uid))
        } else {
            CombatRangeBand.SHORT
        }
        val baseSpec = if (isShotgun) SwadeShotgunRules.damageFormula(liveEntry, effectiveBand) else profile.baseDamage
        val hasBase = SwadeDiceRoller.canRollDamage(baseSpec)
        val hasExtraDice = profile.extraDamageDice.isNotEmpty()
        if (!hasBase && !hasExtraDice) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_weapon_no_dmg",
                    "Weapon \"%s\" has no rollable damage formula",
                    "У оружия «%s» нет числовой формулы урона",
                    lang,
                    profile.displayName
                )
            )
            return
        }
        val derived = SwadeCalculator.calculateDerivedStats(char)
        val strengthPenalty = derived.attributeModifiers[SwadeAttribute.STRENGTH] ?: 0
        val flatBonuses = if (doubleBarrel && SwadeShotgunRules.isDoubleBarrel(liveEntry)) {
            profile.flatDamageBonuses + SwadeShotgunRules.doubleBarrelDamageBonus(lang)
        } else {
            profile.flatDamageBonuses
        }
        val rollName = if (isShotgun) {
            val ammoLabel = activeSnap?.displayName?.takeIf { it.isNotBlank() }
                ?: SwadeShotgunRules.effectiveAmmoType(liveEntry).shortLabel(lang)
            val rangeLabel = if (SwadeShotgunRules.effectiveProfileMode(liveEntry) == com.savagebuilder.app.model.ShotgunProfileMode.BUCKSHOT) {
                ", ${effectiveBand.title(lang)}"
            } else ""
            val barrelSuffix = if (doubleBarrel && SwadeShotgunRules.isDoubleBarrel(liveEntry)) {
                " • " + LocalizationCatalog.tr("model_shotgun_double_barrel_label", "Both barrels", "Дуплет", lang)
            } else ""
            "${profile.displayName} ($ammoLabel$rangeLabel)$barrelSuffix"
        } else if (activeSnap != null && com.savagebuilder.app.model.SwadeAmmoVariantEngine.isModifiedVariant(activeSnap, lang, char)) {
            "${profile.displayName} (${activeSnap.displayName})"
        } else {
            profile.displayName
        }
        val result = SwadeDiceRoller.rollWeaponDamage(
            weaponName = rollName,
            damageSpec = baseSpec?.takeIf { hasBase } ?: "0",
            strengthDieSides = char.strengthDie.toInt(),
            withRaise = withRaise,
            lang = lang,
            meleeStrengthPenalty = strengthPenalty,
            extraDamageDice = profile.extraDamageDice,
            flatDamageBonuses = flatBonuses
        )
        host.recordRollResult(result)
    }

    fun rollRunning() {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val derived = SwadeCalculator.calculateDerivedStats(char)
        val result = SwadeDiceRoller.rollRunning(
            pace = derived.pace,
            runningDieSides = derived.runningDieSides,
            runningModifier = derived.runningModifier,
            lang = lang
        )
        host.recordRollResult(result)
    }
}
