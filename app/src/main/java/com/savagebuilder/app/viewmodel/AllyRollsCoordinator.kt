package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.AllyNaturalAttackType
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.NaturalWeaponDef
import com.savagebuilder.app.model.RollKind
import com.savagebuilder.app.model.ShotgunAmmoType
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDiceRoller
import com.savagebuilder.app.model.SwadeShotgunRules

internal class AllyRollsCoordinator(
    private val host: SheetCoordinatorHost,
    private val weaponCombat: SheetWeaponCombatCoordinator,
    private val findAlly: (String) -> SwadeAlly?,
    private val sanitizeAllyCharacter: (SwadeCharacter) -> SwadeCharacter
) {
    private fun prefixLabel(ally: SwadeAlly, rawLabel: String): String {
        val name = ally.character.name.trim()
        return if (name.isNotBlank()) "$name: $rawLabel" else rawLabel
    }

    private fun buildAttributeDiceMap(char: SwadeCharacter): Map<SwadeAttribute, Int> = mapOf(
        SwadeAttribute.AGILITY to char.agilityDie.toInt(),
        SwadeAttribute.SMARTS to char.smartsDie.toInt(),
        SwadeAttribute.SPIRIT to char.spiritDie.toInt(),
        SwadeAttribute.STRENGTH to char.strengthDie.toInt(),
        SwadeAttribute.VIGOR to char.vigorDie.toInt()
    )

    private fun needsExtendedAttributeDice(damageSpec: String): Boolean {
        val lower = damageSpec.lowercase()
        return lower.any { it.isLetter() && it != 'd' }
    }

    fun rollAllyTrait(allyId: String, label: String, dieSides: Int, bonusModifier: Int = 0) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        val char = ally.character
        val woundPenalty = SwadeCalculator.woundPenalty(char, ally.isWildCard)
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
            label = prefixLabel(ally, label),
            dieSides = dieSides,
            modifier = bonusModifier + woundPenalty + fatiguePenalty + distractedPenalty,
            includeWildDie = ally.isWildCard
        ).copy(
            rollKind = RollKind.TRAIT,
            modifierBreakdown = breakdown
        )
        host.recordRollResult(result)
    }

    fun rollAllyExtraCritFailCheck(sourceLabel: String) {
        val lang = AppLanguageHolder.current
        val checkSuffix = LocalizationCatalog.tr(
            "model_roll_extra_crit_label",
            "Crit Fail Check",
            "Проверка крит. провала",
            lang
        )
        val result = SwadeDiceRoller.rollExtraCritFailCheck(
            label = "$sourceLabel — $checkSuffix",
            lang = lang
        )
        host.recordRollResult(result)
    }

    fun rollAllyRunning(allyId: String) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        val derived = SwadeCalculator.calculateDerivedStats(ally.character, ally.isWildCard)
        val result = SwadeDiceRoller.rollRunning(
            pace = derived.pace,
            runningDieSides = derived.runningDieSides,
            runningModifier = derived.runningModifier,
            lang = lang
        )
        host.recordRollResult(result.copy(label = prefixLabel(ally, result.label)))
    }

    fun rollAllyWeaponAttack(
        allyId: String,
        entry: InventoryEntry,
        rangeBand: CombatRangeBand = CombatRangeBand.SHORT,
        doubleBarrel: Boolean = false
    ) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        val liveEntry = ally.character.inventoryItems.firstOrNull { it.uid == entry.uid } ?: entry
        if (!liveEntry.isHeldInHand()) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_weapon_on_belt",
                    "Equip \"%s\" into a hand before attacking",
                    "Возьмите «%s» в руку перед атакой",
                    lang,
                    liveEntry.displayName(lang)
                )
            )
            return
        }
        when (val outcome = weaponCombat.executeWeaponAttackStep(ally.character, liveEntry, rangeBand, lang, ally.isWildCard, doubleBarrel, scopeKey = allyId)) {
            is SheetWeaponCombatCoordinator.WeaponAttackOutcome.Error -> host.emitError(outcome.message)
            is SheetWeaponCombatCoordinator.WeaponAttackOutcome.Success -> {
                val appliedBand = if (SwadeShotgunRules.usesShotgunBallistics(liveEntry)) {
                    SwadeShotgunRules.clampRangeBand(liveEntry, rangeBand)
                } else {
                    rangeBand
                }
                weaponCombat.recordLastAttackRange(allyId, liveEntry.uid, appliedBand)
                val current = host.currentCharacter
                val idx = current.allies.indexOfFirst { it.id == allyId }
                val liveAlly = if (idx >= 0) {
                    val sanitized = sanitizeAllyCharacter(outcome.updatedCharacter)
                    current.allies[idx].copy(character = sanitized)
                } else {
                    ally
                }
                val nextHero = if (idx >= 0) {
                    val nextAllies = current.allies.toMutableList().apply { set(idx, liveAlly) }
                    current.copy(allies = nextAllies)
                } else {
                    current
                }
                host.recordRollResult(
                    result = outcome.result.copy(label = prefixLabel(liveAlly, outcome.result.label)),
                    updatedCharacter = nextHero
                )
            }
        }
    }

    fun rollAllyWeaponDamage(
        allyId: String,
        entry: InventoryEntry,
        withRaise: Boolean = false,
        rangeBandOverride: CombatRangeBand? = null,
        doubleBarrel: Boolean = false
    ) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        val char = ally.character
        val rawLiveEntry = char.inventoryItems.firstOrNull { it.uid == entry.uid } ?: entry
        val magNow = rawLiveEntry.effectiveLoadedAmmo()
        val lastFired = if (magNow == 0 || (rawLiveEntry.magazineCapacity() == null && com.savagebuilder.app.model.SwadeAmmoVariantEngine.availableCountForVariant(char.inventoryItems, com.savagebuilder.app.model.SwadeAmmoVariantEngine.resolveActiveSnapshot(rawLiveEntry, lang, char)?.variantKey.orEmpty(), lang, char) == 0)) {
            weaponCombat.lastFiredAmmo(allyId, rawLiveEntry.uid)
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
            SwadeShotgunRules.clampRangeBand(
                liveEntry,
                rangeBandOverride ?: weaponCombat.lastAttackRange(allyId, liveEntry.uid)
            )
        } else {
            CombatRangeBand.SHORT
        }
        val effectiveBase = if (isShotgun) SwadeShotgunRules.damageFormula(liveEntry, effectiveBand) else profile.baseDamage
        val hasBase = SwadeDiceRoller.canRollDamage(effectiveBase)
        val hasExtra = profile.extraDamageDice.isNotEmpty()
        if (!hasBase && !hasExtra) {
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
        val spec = effectiveBase?.takeIf { hasBase } ?: "0"
        val derived = SwadeCalculator.calculateDerivedStats(char, ally.isWildCard)
        val attrDice = if (needsExtendedAttributeDice(spec)) buildAttributeDiceMap(char) else emptyMap()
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
            damageSpec = spec,
            strengthDieSides = char.strengthDie.toInt(),
            withRaise = withRaise,
            lang = lang,
            meleeStrengthPenalty = derived.attributeModifiers[SwadeAttribute.STRENGTH] ?: 0,
            extraDamageDice = profile.extraDamageDice,
            flatDamageBonuses = flatBonuses,
            attributeDice = attrDice,
            attributePenalties = derived.attributeModifiers
        )
        host.recordRollResult(result.copy(label = prefixLabel(ally, result.label)))
    }

    fun rollAllyNaturalWeaponAttack(
        allyId: String,
        name: String,
        attackType: AllyNaturalAttackType = AllyNaturalAttackType.MELEE
    ) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        val char = ally.character
        val derived = SwadeCalculator.calculateDerivedStats(char, ally.isWildCard)
        val skillId = attackType.skillId
        val rawSkillDie = char.skillDie(skillId)
        val isUntrained = rawSkillDie < 4
        val dieToRoll = if (isUntrained) 4 else rawSkillDie
        val untrainedPenalty = if (isUntrained) -2 else 0
        val skillMod = derived.skillModifiers[skillId] ?: 0
        val woundPenalty = SwadeCalculator.woundPenalty(char, ally.isWildCard)
        val fatiguePenalty = -char.fatigue.toInt().coerceAtMost(2)
        val distractedPenalty = if (char.distracted) -2 else 0
        val skillName = SwadeCatalog.resolveSkill(char, skillId)?.name(lang) ?: attackType.title(lang)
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
            label = prefixLabel(ally, "$name — $attackVerb ($skillName)"),
            dieSides = dieToRoll,
            modifier = untrainedPenalty + skillMod + woundPenalty + fatiguePenalty + distractedPenalty,
            includeWildDie = ally.isWildCard
        ).copy(
            rollKind = RollKind.ATTACK,
            modifierBreakdown = breakdown
        )
        host.recordRollResult(result)
    }

    fun rollAllyNaturalWeaponDamage(
        allyId: String,
        name: String,
        damageSpec: String,
        withRaise: Boolean = false
    ) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        val char = ally.character
        val derived = SwadeCalculator.calculateDerivedStats(char, ally.isWildCard)
        val attrDice = if (needsExtendedAttributeDice(damageSpec)) buildAttributeDiceMap(char) else emptyMap()
        val result = SwadeDiceRoller.rollWeaponDamage(
            weaponName = name,
            damageSpec = damageSpec,
            strengthDieSides = char.strengthDie.toInt(),
            withRaise = withRaise,
            lang = lang,
            meleeStrengthPenalty = derived.attributeModifiers[SwadeAttribute.STRENGTH] ?: 0,
            attributeDice = attrDice,
            attributePenalties = derived.attributeModifiers
        )
        host.recordRollResult(result.copy(label = prefixLabel(ally, result.label)))
    }

    fun rollAllyRacialNaturalAttack(allyId: String, nw: NaturalWeaponDef) =
        rollAllyNaturalWeaponAttack(allyId, nw.name(AppLanguageHolder.current), AllyNaturalAttackType.MELEE)

    fun rollAllyRacialNaturalDamage(allyId: String, nw: NaturalWeaponDef, withRaise: Boolean = false) {
        val lang = AppLanguageHolder.current
        rollAllyNaturalWeaponDamage(allyId, nw.name(lang), nw.damage(lang), withRaise)
    }
}
