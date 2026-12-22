package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.ContainerPlacement
import com.savagebuilder.app.model.DiceRollResult
import com.savagebuilder.app.model.DualHandRollSummary
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.RollKind
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDiceRoller
import com.savagebuilder.app.model.SwadeHandRules

internal class SheetWeaponCombatCoordinator(
    private val host: SheetCoordinatorHost
) {
    private sealed class WeaponAttackOutcome {
        data class Success(val updatedCharacter: SwadeCharacter, val result: DiceRollResult) : WeaponAttackOutcome()
        data class Error(val message: String) : WeaponAttackOutcome()
    }

    fun rollWeaponAttack(
        entry: InventoryEntry,
        rangeBand: CombatRangeBand = CombatRangeBand.SHORT
    ) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val liveEntry = char.inventoryItems.firstOrNull { it.uid == entry.uid } ?: entry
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
        when (val outcome = executeWeaponAttackStep(char, liveEntry, rangeBand, lang)) {
            is WeaponAttackOutcome.Error -> host.emitError(outcome.message)
            is WeaponAttackOutcome.Success -> {
                host.recordRollResult(
                    result = outcome.result,
                    updatedCharacter = outcome.updatedCharacter
                )
            }
        }
    }

    fun rollDualAttack(
        mainRangeBand: CombatRangeBand = CombatRangeBand.SHORT,
        offRangeBand: CombatRangeBand = CombatRangeBand.SHORT
    ) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val (allowed, errorMsg) = SwadeHandRules.dualAttackStatus(char, lang)
        if (!allowed) {
            host.emitError(
                errorMsg ?: LocalizationCatalog.tr(
                    "model_hands_err_dual_no_edge",
                    "Requires Two-Fisted or Two-Gun Kid Edge",
                    "Требуется черта «Два клинка» или «Два ствола»",
                    lang
                )
            )
            return
        }
        val mainEntry = SwadeHandRules.mainHandItem(char) ?: return
        val offEntry = SwadeHandRules.offHandItem(char) ?: return

        val mainOutcome = executeWeaponAttackStep(char, mainEntry, mainRangeBand, lang)
        if (mainOutcome is WeaponAttackOutcome.Error) {
            host.emitError(mainOutcome.message)
            return
        }
        val mainSuccess = mainOutcome as WeaponAttackOutcome.Success
        val charAfterMain = mainSuccess.updatedCharacter

        val liveOff = charAfterMain.inventoryItems.firstOrNull { it.uid == offEntry.uid } ?: offEntry
        when (val offOutcome = executeWeaponAttackStep(charAfterMain, liveOff, offRangeBand, lang)) {
            is WeaponAttackOutcome.Error -> {
                host.recordRollResult(
                    result = mainSuccess.result,
                    updatedCharacter = charAfterMain
                )
                host.emitError(offOutcome.message)
            }
            is WeaponAttackOutcome.Success -> {
                val mainRes = mainSuccess.result
                val offRes = offOutcome.result
                val mainShort = LocalizationCatalog.tr("model_hands_hand_main_short", "Main", "Вед.", lang)
                val offShort = LocalizationCatalog.tr("model_hands_hand_off_short", "Off", "2-я", lang)
                val mainFull = LocalizationCatalog.tr("model_hands_hand_main_full", "Main Hand", "Ведущая рука", lang)
                val offFull = LocalizationCatalog.tr("model_hands_hand_off_full", "Off-Hand", "Вторая рука", lang)
                val dualTitle = LocalizationCatalog.tr("model_hands_dual_roll_title", "Dual Attack", "Парная атака", lang)
                val mainName = mainEntry.displayName(lang)
                val offName = liveOff.displayName(lang)

                val dualSummaries = listOf(
                    DualHandRollSummary(
                        handLabel = mainFull,
                        weaponName = mainName,
                        dieSides = mainRes.traitDieSides,
                        traitRolls = mainRes.traitRolls,
                        wildRolls = mainRes.wildRolls,
                        modifier = mainRes.modifier,
                        traitTotal = mainRes.traitTotal,
                        wildTotal = mainRes.wildTotal,
                        finalResult = mainRes.finalResult,
                        isCriticalFailure = mainRes.isCriticalFailure,
                        raises = mainRes.raises,
                        modifierBreakdown = mainRes.modifierBreakdown,
                        detailText = mainRes.detailText,
                        magazineWarning = mainRes.magazineWarning,
                        isMagazineEmptyWarning = mainRes.isMagazineEmptyWarning
                    ),
                    DualHandRollSummary(
                        handLabel = offFull,
                        weaponName = offName,
                        dieSides = offRes.traitDieSides,
                        traitRolls = offRes.traitRolls,
                        wildRolls = offRes.wildRolls,
                        modifier = offRes.modifier,
                        traitTotal = offRes.traitTotal,
                        wildTotal = offRes.wildTotal,
                        finalResult = offRes.finalResult,
                        isCriticalFailure = offRes.isCriticalFailure,
                        raises = offRes.raises,
                        modifierBreakdown = offRes.modifierBreakdown,
                        detailText = offRes.detailText,
                        magazineWarning = offRes.magazineWarning,
                        isMagazineEmptyWarning = offRes.isMagazineEmptyWarning
                    )
                )

                val combinedVisualDice = mainRes.visualDice.map { it.copy(customTag = mainShort) } +
                    offRes.visualDice.map { it.copy(customTag = offShort) }

                val combinedMagWarn = listOfNotNull(
                    mainRes.magazineWarning?.let { "$mainShort ($mainName): $it" },
                    offRes.magazineWarning?.let { "$offShort ($offName): $it" }
                ).joinToString("\n").ifBlank { null }

                val detailLine = LocalizationCatalog.tr(
                    "model_hands_dual_detail_line",
                    "%1\$s: %2\$s (%3\$d) • %4\$s: %5\$s (%6\$d)",
                    "%1\$s: %2\$s (%3\$d) • %4\$s: %5\$s (%6\$d)",
                    lang,
                    mainShort, mainName, mainRes.finalResult,
                    offShort, offName, offRes.finalResult
                )
                val breakdownLine = LocalizationCatalog.tr(
                    "model_hands_dual_breakdown",
                    "%1\$s: %2\$s | %3\$s: %4\$s",
                    "%1\$s: %2\$s | %3\$s: %4\$s",
                    lang,
                    mainShort, mainRes.modifierBreakdown ?: "0",
                    offShort, offRes.modifierBreakdown ?: "0"
                )

                val unifiedResult = DiceRollResult(
                    label = dualTitle,
                    traitDieSides = maxOf(mainRes.traitDieSides, offRes.traitDieSides),
                    traitRolls = mainRes.traitRolls,
                    wildRolls = mainRes.wildRolls,
                    modifier = offRes.modifier,
                    traitTotal = mainRes.finalResult,
                    wildTotal = offRes.finalResult,
                    finalResult = maxOf(mainRes.finalResult, offRes.finalResult),
                    isCriticalFailure = mainRes.isCriticalFailure || offRes.isCriticalFailure,
                    raises = maxOf(mainRes.raises, offRes.raises),
                    rollKind = RollKind.ATTACK,
                    detailText = detailLine,
                    modifierBreakdown = breakdownLine,
                    magazineWarning = combinedMagWarn,
                    isMagazineEmptyWarning = mainRes.isMagazineEmptyWarning || offRes.isMagazineEmptyWarning,
                    visualDice = combinedVisualDice,
                    dualHandRolls = dualSummaries
                )
                host.recordRollResult(
                    result = unifiedResult,
                    updatedCharacter = offOutcome.updatedCharacter
                )
            }
        }
    }

    private fun executeWeaponAttackStep(
        char: SwadeCharacter,
        liveEntry: InventoryEntry,
        rangeBand: CombatRangeBand,
        lang: AppLanguage
    ): WeaponAttackOutcome {
        val profile = liveEntry.resolvedProfile(lang)
        val derived = SwadeCalculator.calculateDerivedStats(char)
        val isRangedWeapon = profile.category == GearCategory.RANGED
        val appliedRange = if (isRangedWeapon) rangeBand else CombatRangeBand.SHORT
        val ammoReq = SwadeAmmoRules.requirementForWeapon(liveEntry.catalogGearId, lang)
        val magazineCap = profile.shots
        val shotsToConsume = (profile.rof ?: 1).coerceAtLeast(1)

        var workingChar = char
        var ammoNote: String? = null
        var magazineWarning: String? = null
        var isMagazineEmptyWarning = false

        if (magazineCap != null) {
            val magBefore = liveEntry.effectiveLoadedAmmo() ?: magazineCap
            val magAfter = (magBefore - shotsToConsume).coerceAtLeast(0)
            val updatedItems = char.inventoryItems.map { item ->
                if (item.uid == liveEntry.uid) item.copy(loadedAmmo = magAfter) else item
            }
            ammoNote = LocalizationCatalog.tr(
                "model_sheet_vm_ammo_magazine",
                "Magazine: %d/%d",
                "Магазин: %d/%d",
                lang,
                magAfter,
                magazineCap
            )
            when (magAfter) {
                0 -> {
                    magazineWarning = LocalizationCatalog.tr(
                        "model_sheet_vm_ammo_empty_warn",
                        "Out of ammo, reload required.",
                        "Патроны закончились, нужна перезарядка.",
                        lang
                    )
                    isMagazineEmptyWarning = true
                }
                1 -> {
                    magazineWarning = LocalizationCatalog.tr(
                        "model_sheet_vm_ammo_last_warn",
                        "Last round in magazine!",
                        "Последний патрон в магазине!",
                        lang
                    )
                    isMagazineEmptyWarning = false
                }
            }
            workingChar = char.copy(
                inventoryItems = updatedItems,
                gearIds = InventoryContainers.syncGearIdsFromInventory(updatedItems)
            )
        } else if (ammoReq != null) {
            val available = SwadeAmmoRules.availableCountForWeapon(char.inventoryItems, liveEntry.catalogGearId)
            if (available <= 0) {
                return WeaponAttackOutcome.Error(
                    LocalizationCatalog.tr(
                        "model_sheet_vm_err_out_of_ammo",
                        "Shot failed: out of ammo (%s)",
                        "Выстрел не удался: отсутствуют боеприпасы (%s)",
                        lang,
                        ammoReq.caliberLabel
                    )
                )
            }
            val spent = minOf(available, shotsToConsume)
            val updatedItems = deductAmmoRounds(
                items = char.inventoryItems,
                allowedAmmoIds = ammoReq.ammoGearIds,
                amountToDeduct = spent,
                containers = char.inventoryContainers
            )
            val remainingAfter = (available - spent).coerceAtLeast(0)
            ammoNote = LocalizationCatalog.tr(
                "model_sheet_vm_ammo_spent",
                "Ammo: −%d (%d left)",
                "Боеприпасы: −%d (осталось %d)",
                lang,
                spent,
                remainingAfter
            )
            workingChar = char.copy(
                inventoryItems = updatedItems,
                gearIds = InventoryContainers.syncGearIdsFromInventory(updatedItems)
            )
        }

        val skillId = profile.attackSkillId
        val skillDef = SwadeCatalog.resolveSkill(workingChar, skillId)
        val rawSkillDie = workingChar.skillDie(skillId)
        val isUntrained = rawSkillDie < 4
        val dieToRoll = if (isUntrained) 4 else rawSkillDie
        val untrainedPenalty = if (isUntrained) -2 else 0
        val skillMod = derived.skillModifiers[skillId] ?: 0
        val weaponAttackMod = profile.attackBonus
        val trademarkAttackBonus = SwadeCalculator.trademarkBonusForEntry(workingChar, liveEntry)
        val offHandPenalty = SwadeHandRules.offHandAttackPenalty(workingChar, liveEntry)
        val woundPenalty = SwadeCalculator.woundPenalty(workingChar)
        val fatiguePenalty = -workingChar.fatigue.toInt().coerceAtMost(2)
        val distractedPenalty = if (workingChar.distracted) -2 else 0

        val rangeNote = if (isRangedWeapon && appliedRange != CombatRangeBand.SHORT) {
            LocalizationCatalog.tr(
                "model_sheet_vm_range_note",
                "Range: %s (%d)",
                "Дистанция: %s (%d)",
                lang,
                appliedRange.title(lang),
                appliedRange.penalty
            )
        } else null
        val handNote = if (liveEntry.handState == EquippedHandState.OFF_HAND) {
            if (offHandPenalty < 0) {
                LocalizationCatalog.tr(
                    "model_sheet_vm_off_hand_note",
                    "Off-hand (%d)",
                    "Вторая рука (%d)",
                    lang,
                    offHandPenalty
                )
            } else {
                LocalizationCatalog.tr(
                    "model_sheet_vm_off_hand_ambi_note",
                    "Off-hand (Ambidextrous: 0)",
                    "Вторая рука (Амбидекстр: 0)",
                    lang
                )
            }
        } else null
        val combinedDetail = listOfNotNull(handNote, rangeNote, ammoNote).joinToString(" • ").ifBlank { null }

        val skillLabel = buildString {
            append(
                skillDef?.name(lang) ?: LocalizationCatalog.tr(
                    "model_sheet_vm_fallback_attack",
                    "Attack",
                    "Атака",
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
            distractedPenalty = distractedPenalty,
            rangePenalty = appliedRange.penalty,
            offHandPenalty = offHandPenalty,
            isOffHand = liveEntry.handState == EquippedHandState.OFF_HAND,
            itemBonus = weaponAttackMod,
            trademarkBonus = trademarkAttackBonus
        )
        val result = SwadeDiceRoller.rollTrait(
            label = "${profile.displayName} — $attackVerb ($skillLabel)",
            dieSides = dieToRoll,
            modifier = untrainedPenalty + skillMod + weaponAttackMod + trademarkAttackBonus + offHandPenalty +
                woundPenalty + fatiguePenalty + distractedPenalty + appliedRange.penalty
        ).copy(
            rollKind = RollKind.ATTACK,
            detailText = combinedDetail,
            modifierBreakdown = breakdown,
            magazineWarning = magazineWarning,
            isMagazineEmptyWarning = isMagazineEmptyWarning
        )
        return WeaponAttackOutcome.Success(workingChar, result)
    }

    fun reloadWeapon(entry: InventoryEntry) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val liveEntry = char.inventoryItems.firstOrNull { it.uid == entry.uid } ?: return
        val maxShots = liveEntry.magazineCapacity() ?: return
        val currentLoaded = liveEntry.effectiveLoadedAmmo() ?: 0
        if (currentLoaded >= maxShots) {
            host.emitMessage(
                LocalizationCatalog.tr(
                    "model_sheet_vm_msg_mag_full",
                    "Magazine is already full (%d/%d)",
                    "Магазин уже заряжен (%d/%d)",
                    lang,
                    currentLoaded,
                    maxShots
                )
            )
            return
        }

        val ammoReq = SwadeAmmoRules.requirementForWeapon(liveEntry.catalogGearId, lang)
        val (nextLoaded, itemsAfterDeduct) = if (ammoReq != null) {
            val available = SwadeAmmoRules.availableCountForWeapon(char.inventoryItems, liveEntry.catalogGearId)
            if (available <= 0) {
                host.emitError(
                    LocalizationCatalog.tr(
                        "model_sheet_vm_err_no_ammo_reload",
                        "No ammo to reload (%s)",
                        "Нет боеприпасов для перезарядки (%s)",
                        lang,
                        ammoReq.caliberLabel
                    )
                )
                return
            }
            val needed = (maxShots - currentLoaded).coerceAtLeast(0)
            val toLoad = minOf(needed, available)
            val deducted = deductAmmoRounds(
                items = char.inventoryItems,
                allowedAmmoIds = ammoReq.ammoGearIds,
                amountToDeduct = toLoad,
                containers = char.inventoryContainers
            )
            (currentLoaded + toLoad).coerceAtMost(maxShots) to deducted
        } else {
            maxShots to char.inventoryItems
        }

        val updatedItems = itemsAfterDeduct.map { item ->
            if (item.uid == liveEntry.uid) item.copy(loadedAmmo = nextLoaded) else item
        }
        val updated = char.copy(
            inventoryItems = updatedItems,
            gearIds = InventoryContainers.syncGearIdsFromInventory(updatedItems)
        )
        host.persistUpdatedCharacter(
            updated = updated,
            toastMessage = LocalizationCatalog.tr(
                "model_sheet_vm_msg_reloaded",
                "Reloaded: %s (%d/%d)",
                "Перезаряжено: %s (%d/%d)",
                lang,
                liveEntry.displayName(lang),
                nextLoaded,
                maxShots
            )
        )
    }

    private fun deductAmmoRounds(
        items: List<InventoryEntry>,
        allowedAmmoIds: List<String>,
        amountToDeduct: Int,
        containers: List<InventoryContainer> = emptyList()
    ): List<InventoryEntry> {
        var remaining = amountToDeduct.coerceAtLeast(0)
        if (remaining == 0) return items

        val containerPlacementMap = containers.associate { it.id to it.placement }
        val normalized = InventoryContainers.normalizeAmmoEntries(items).toMutableList()
        val priorityIndices = normalized.indices.sortedBy { idx ->
            val entry = normalized[idx]
            when (entry.containerId) {
                InventoryContainers.WORN_ID -> 0
                InventoryContainers.BACKPACK_ID -> 2
                else -> {
                    val placement = containerPlacementMap[entry.containerId]
                        ?: InventoryContainer.inferDefaultPlacement(entry.containerId, "")
                    if (placement == ContainerPlacement.WORN) 1 else 3
                }
            }
        }

        for (idx in priorityIndices) {
            if (remaining <= 0) break
            val entry = normalized[idx]
            if (entry.quantity > 0 && entry.catalogGearId in allowedAmmoIds) {
                val take = minOf(entry.quantity, remaining)
                remaining -= take
                normalized[idx] = entry.copy(quantity = (entry.quantity - take).coerceAtLeast(0))
            }
        }

        return normalized.filter { it.quantity > 0 }
    }
}
