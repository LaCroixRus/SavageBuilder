package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.RollKind
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeDiceRoller
import com.savagebuilder.app.model.SwadeMagicRules
import com.savagebuilder.app.model.SwadePowerDef

internal class SheetMagicCoordinator(
    private val host: SheetCoordinatorHost
) {
    fun togglePowerSelection(power: SwadePowerDef) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val powerName = power.name(lang)
        if (power.id in SwadeMagicRules.autoGrantedPowerIds(char)) {
            host.emitMessage(
                LocalizationCatalog.tr(
                    "model_sheet_vm_msg_power_innate",
                    "Power \"%s\" is innate to your ancestry",
                    "Сила «%s» является врождённой особенностью расы",
                    lang,
                    powerName
                )
            )
            return
        }
        if (power.id in char.powerIds) {
            val nextPowers = char.powerIds.filterNot { it == power.id }
            host.persistUpdatedCharacter(char.copy(powerIds = nextPowers))
            return
        }

        val (allowed, reason) = SwadeMagicRules.canLearnPower(power, char, lang)
        if (!allowed) {
            host.emitError(
                reason ?: LocalizationCatalog.tr(
                    "model_sheet_vm_err_power_unavailable",
                    "Power \"%s\" is unavailable",
                    "Сила «%s» недоступна",
                    lang,
                    powerName
                )
            )
            return
        }

        val nextPowers = char.powerIds + power.id
        val limit = SwadeMagicRules.powerLimit(char)
        val msg = if (nextPowers.size > limit) {
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_power_over_limit",
                "Added power \"%s\" (over limit: %d/%d)",
                "Добавлена сила «%s» (сверх лимита: %d/%d)",
                lang,
                powerName,
                nextPowers.size,
                limit
            )
        } else {
            null
        }
        host.persistUpdatedCharacter(char.copy(powerIds = nextPowers), toastMessage = msg)
    }

    fun castPower(
        power: SwadePowerDef,
        castCost: Int = power.ppCost,
        optionLabel: String? = null,
        skillIdOverride: String? = null
    ) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val traditions = SwadeMagicRules.arcaneTraditions(char)
        if (traditions.isEmpty()) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_no_arcane_bg",
                    "Arcane Background Edge required to cast powers",
                    "Нет черты «Мистический дар» для сотворения сил",
                    lang
                )
            )
            return
        }

        val derived = SwadeCalculator.calculateDerivedStats(char)
        val availablePp = SwadeMagicRules.availablePowerPoints(char, derived.maxPowerPoints)
        val cost = castCost.coerceAtLeast(0)
        if (availablePp < cost) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_not_enough_pp",
                    "Not enough Power Points: need %d PP, available %d PP",
                    "Недостаточно Пунктов Силы: нужно %d ПС, доступно %d ПС",
                    lang,
                    cost,
                    availablePp
                )
            )
            return
        }

        val chosenTradition = traditions.firstOrNull { it.skillId == skillIdOverride }
            ?: SwadeMagicRules.primaryArcaneTradition(char)
            ?: traditions.first()
        val skillId = chosenTradition.skillId
        val rawSkillDie = char.skillDie(skillId)
        val isUntrained = rawSkillDie < 4
        val dieToRoll = if (isUntrained) 4 else rawSkillDie
        val untrainedPenalty = if (isUntrained) -2 else 0
        val skillMod = derived.skillModifiers[skillId] ?: 0
        val woundPenalty = SwadeCalculator.woundPenalty(char)
        val fatiguePenalty = -char.fatigue.toInt().coerceAtMost(2)
        val distractedPenalty = if (char.distracted) -2 else 0

        val nextUsed = (char.powerPointsUsed + cost.toLong()).coerceIn(-999L, 999L)
        val remainingAfter = (derived.maxPowerPoints - nextUsed.toInt()).coerceAtLeast(0)

        val skillLabel = buildString {
            append(chosenTradition.skillName(lang))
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
        val actionLabel = if (power.isCombat) {
            LocalizationCatalog.tr("model_sheet_vm_verb_attack", "Attack", "Попадание", lang)
        } else {
            LocalizationCatalog.tr("model_sheet_vm_verb_cast", "Cast", "Применение", lang)
        }
        val costNote = LocalizationCatalog.tr(
            "model_sheet_vm_pp_spent",
            "Spent: −%d PP (%d left)",
            "Списано: −%d ПС (осталось %d)",
            lang,
            cost,
            remainingAfter
        )
        val detail = listOfNotNull(optionLabel?.takeIf { it.isNotBlank() }, costNote)
            .joinToString(" • ")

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
        val roll = SwadeDiceRoller.rollTrait(
            label = "${power.name(lang)} — $actionLabel ($skillLabel)",
            dieSides = dieToRoll,
            modifier = untrainedPenalty + skillMod + woundPenalty + fatiguePenalty + distractedPenalty
        ).copy(
            rollKind = RollKind.POWER_CAST,
            detailText = detail,
            modifierBreakdown = breakdown
        )

        host.recordRollResult(
            result = roll,
            updatedCharacter = char.copy(powerPointsUsed = nextUsed)
        )
    }

    fun rollPowerDamage(
        power: SwadePowerDef,
        damageSpecOverride: String? = null,
        optionLabel: String? = null,
        withRaise: Boolean = false
    ) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val powerName = power.name(lang)
        val spec = (damageSpecOverride ?: power.damage(lang))
            ?.trim()
            ?.takeIf { SwadeDiceRoller.canRollDamage(it) }
        if (spec == null) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_power_no_dmg",
                    "Power \"%s\" has no rollable damage formula",
                    "У силы «%s» нет числовой формулы урона",
                    lang,
                    powerName
                )
            )
            return
        }
        val baseRoll = SwadeDiceRoller.rollWeaponDamage(
            weaponName = powerName,
            damageSpec = spec,
            strengthDieSides = char.strengthDie.toInt(),
            withRaise = withRaise,
            lang = lang
        )
        val detail = listOfNotNull(optionLabel?.takeIf { it.isNotBlank() }, baseRoll.detailText)
            .joinToString(" • ")
            .ifBlank { null }
        host.recordRollResult(baseRoll.copy(detailText = detail))
    }

    fun addPowerPoints(amount: Long) {
        if (amount <= 0L) return
        val char = host.currentCharacter
        val maxPp = SwadeCalculator.calculateDerivedStats(char).maxPowerPoints.toLong()
        val currentAvailable = SwadeMagicRules.availablePowerPoints(char, maxPp.toInt()).toLong()
        val nextAvailable = (currentAvailable + amount).coerceIn(0L, 999L)
        val nextUsed = (maxPp - nextAvailable).coerceIn(-999L, 999L)
        host.persistUpdatedCharacter(char.copy(powerPointsUsed = nextUsed))
    }

    fun subtractPowerPoints(amount: Long) {
        if (amount <= 0L) return
        val char = host.currentCharacter
        val maxPp = SwadeCalculator.calculateDerivedStats(char).maxPowerPoints.toLong()
        val currentAvailable = SwadeMagicRules.availablePowerPoints(char, maxPp.toInt()).toLong()
        val nextAvailable = (currentAvailable - amount).coerceAtLeast(0L)
        val nextUsed = (maxPp - nextAvailable).coerceIn(-999L, 999L)
        host.persistUpdatedCharacter(char.copy(powerPointsUsed = nextUsed))
    }

    fun setPowerPoints(amount: Long) {
        val char = host.currentCharacter
        val maxPp = SwadeCalculator.calculateDerivedStats(char).maxPowerPoints.toLong()
        val clamped = amount.coerceIn(0L, 999L)
        val nextUsed = (maxPp - clamped).coerceIn(-999L, 999L)
        host.persistUpdatedCharacter(char.copy(powerPointsUsed = nextUsed))
    }

    fun restorePowerPointsWithBenny() {
        val char = host.currentCharacter
        if (char.bennies <= 0L) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_no_bennies_pp",
                    "Not enough Bennies to restore Power Points",
                    "Недостаточно Фишек для восстановления Пунктов Силы"
                )
            )
            return
        }
        if (char.powerPointsUsed <= 0L) return
        val nextUsed = (char.powerPointsUsed - 5L).coerceAtLeast(0L)
        val nextBennies = (char.bennies - 1L).coerceAtLeast(0L)
        host.persistUpdatedCharacter(
            char.copy(
                powerPointsUsed = nextUsed,
                bennies = nextBennies
            )
        )
    }

    fun restoreFullPowerPoints() {
        val char = host.currentCharacter
        if (char.powerPointsUsed == 0L) return
        host.persistUpdatedCharacter(char.copy(powerPointsUsed = 0L))
    }
}
