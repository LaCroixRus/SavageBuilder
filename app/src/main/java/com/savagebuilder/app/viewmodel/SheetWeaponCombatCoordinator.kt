package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.ContainerPlacement
import com.savagebuilder.app.model.DiceRollResult
import com.savagebuilder.app.model.DualHandRollSummary
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.LoadedAmmoSnapshot
import com.savagebuilder.app.model.RollKind
import com.savagebuilder.app.model.ShotgunProfileMode
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeAmmoVariantEngine
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDiceRoller
import com.savagebuilder.app.model.SwadeHandRules
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.model.UniversalAmmoSwitchOutcome

internal class SheetWeaponCombatCoordinator(
    private val host: SheetCoordinatorHost
) {
    private val lastAttackRangeByKey = mutableMapOf<String, CombatRangeBand>()
    private val lastFiredAmmoByKey = mutableMapOf<String, LoadedAmmoSnapshot>()

    internal fun recordLastAttackRange(scopeKey: String, entryUid: String, band: CombatRangeBand) {
        lastAttackRangeByKey["$scopeKey:$entryUid"] = band
    }

    internal fun lastAttackRange(scopeKey: String, entryUid: String): CombatRangeBand =
        lastAttackRangeByKey["$scopeKey:$entryUid"] ?: CombatRangeBand.SHORT

    internal fun clearLastAttackRange(scopeKey: String, entryUid: String) {
        lastAttackRangeByKey.remove("$scopeKey:$entryUid")
    }

    internal fun recordLastFiredAmmo(scopeKey: String, entryUid: String, snapshot: LoadedAmmoSnapshot?) {
        val key = "$scopeKey:$entryUid"
        if (snapshot == null) lastFiredAmmoByKey.remove(key)
        else lastFiredAmmoByKey[key] = snapshot
    }

    internal fun lastFiredAmmo(scopeKey: String, entryUid: String): LoadedAmmoSnapshot? =
        lastFiredAmmoByKey["$scopeKey:$entryUid"]

    internal fun clearLastFiredAmmo(scopeKey: String, entryUid: String) {
        lastFiredAmmoByKey.remove("$scopeKey:$entryUid")
    }

    internal sealed class WeaponAttackOutcome {
        data class Success(val updatedCharacter: SwadeCharacter, val result: DiceRollResult) : WeaponAttackOutcome()
        data class Error(val message: String) : WeaponAttackOutcome()
    }

    fun rollWeaponAttack(
        entry: InventoryEntry,
        rangeBand: CombatRangeBand = CombatRangeBand.SHORT,
        doubleBarrel: Boolean = false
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
        when (val outcome = executeWeaponAttackStep(char, liveEntry, rangeBand, lang, doubleBarrel = doubleBarrel)) {
            is WeaponAttackOutcome.Error -> host.emitError(outcome.message)
            is WeaponAttackOutcome.Success -> {
                val appliedBand = if (SwadeShotgunRules.usesShotgunBallistics(liveEntry)) {
                    SwadeShotgunRules.clampRangeBand(liveEntry, rangeBand)
                } else {
                    rangeBand
                }
                recordLastAttackRange("hero", liveEntry.uid, appliedBand)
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

    internal fun executeWeaponAttackStep(
        char: SwadeCharacter,
        liveEntry: InventoryEntry,
        rangeBand: CombatRangeBand,
        lang: AppLanguage,
        isWildCard: Boolean = true,
        doubleBarrel: Boolean = false,
        scopeKey: String = "hero"
    ): WeaponAttackOutcome {
        val firedSnap = SwadeAmmoVariantEngine.resolveActiveSnapshot(liveEntry, lang, char)
        val profile = liveEntry.resolvedProfile(lang)
        val derived = SwadeCalculator.calculateDerivedStats(char, isWildCard = isWildCard)
        val isRangedWeapon = profile.category == GearCategory.RANGED
        val isShotgun = SwadeShotgunRules.usesShotgunBallistics(liveEntry)
        if (isShotgun && rangeBand !in SwadeShotgunRules.allowedRangeBands(liveEntry)) {
            return WeaponAttackOutcome.Error(
                LocalizationCatalog.tr(
                    "model_shotgun_err_extreme_buckshot",
                    "Extreme range is only available with slug ammo",
                    "Предельная дистанция доступна только для пулевых патронов",
                    lang
                )
            )
        }
        if (doubleBarrel && !SwadeShotgunRules.canFireDoubleBarrel(liveEntry)) {
            return WeaponAttackOutcome.Error(
                LocalizationCatalog.tr(
                    "model_shotgun_err_double_need_two",
                    "Firing both barrels requires at least 2 loaded shells",
                    "Для выстрела из двух стволов нужно минимум 2 патрона",
                    lang
                )
            )
        }
        val appliedRange = if (isRangedWeapon) rangeBand else CombatRangeBand.SHORT
        val ammoReq = SwadeAmmoRules.requirementForWeaponEntry(liveEntry, lang, char)
        val magazineCap = profile.shots
        val shotsToConsume = if (doubleBarrel) 2 else (profile.rof ?: 1).coerceAtLeast(1)

        var workingChar = char
        var ammoNote: String? = null
        var magazineWarning: String? = null
        var isMagazineEmptyWarning = false

        if (magazineCap != null) {
            val magBefore = liveEntry.effectiveLoadedAmmo() ?: magazineCap
            val magAfter = (magBefore - shotsToConsume).coerceAtLeast(0)
            val updatedItemsRaw = char.inventoryItems.map { item ->
                if (item.uid == liveEntry.uid) {
                    val afterShot = item.copy(loadedAmmo = magAfter)
                    if (magAfter == 0) {
                        SwadeAmmoVariantEngine.reconcileEmptyMagAmmoSelection(afterShot, char.inventoryItems, lang, char)
                    } else {
                        afterShot
                    }
                } else item
            }
            if (magAfter == 0) {
                recordLastFiredAmmo(scopeKey, liveEntry.uid, firedSnap)
            } else {
                clearLastFiredAmmo(scopeKey, liveEntry.uid)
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
                inventoryItems = updatedItemsRaw,
                gearIds = InventoryContainers.syncGearIdsFromInventory(updatedItemsRaw)
            )
        } else if (ammoReq != null) {
            val activeSnap = firedSnap
            val availableForActive = if (activeSnap != null) {
                SwadeAmmoVariantEngine.availableCountForVariant(char.inventoryItems, activeSnap.variantKey, lang, char)
            } else 0
            if (availableForActive <= 0) {
                return WeaponAttackOutcome.Error(
                    LocalizationCatalog.tr(
                        "model_sheet_vm_err_out_of_ammo",
                        "Shot failed: out of ammo (%s)",
                        "Выстрел не удался: отсутствуют боеприпасы (%s)",
                        lang,
                        activeSnap?.displayName ?: ammoReq.caliberLabel
                    )
                )
            }
            val spent = minOf(availableForActive, shotsToConsume)
            val deducted = SwadeAmmoVariantEngine.deductAmmoVariantRounds(
                items = char.inventoryItems,
                containers = char.inventoryContainers,
                targetVariantKey = activeSnap!!.variantKey,
                needed = spent,
                lang = lang,
                character = char
            )
            val updatedItems = SwadeAmmoVariantEngine.reconcileAllWeaponsAfterInventoryChange(
                items = deducted.updatedItems,
                lang = lang,
                character = char
            )
            val remainingAfter = (availableForActive - spent).coerceAtLeast(0)
            if (remainingAfter == 0) {
                recordLastFiredAmmo(scopeKey, liveEntry.uid, activeSnap)
            } else {
                clearLastFiredAmmo(scopeKey, liveEntry.uid)
            }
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
        val shotgunAttackBonus = if (isShotgun) SwadeShotgunRules.attackBonus(liveEntry) else 0
        val weaponAttackMod = profile.attackBonus + shotgunAttackBonus
        val trademarkAttackBonus = SwadeCalculator.trademarkBonusForEntry(workingChar, liveEntry)
        val offHandPenalty = SwadeHandRules.offHandAttackPenalty(workingChar, liveEntry)
        val woundPenalty = SwadeCalculator.woundPenalty(workingChar, isWildCard = isWildCard)
        val fatiguePenalty = -workingChar.fatigue.toInt().coerceAtMost(2)
        val distractedPenalty = if (workingChar.distracted) -2 else 0

        val shotgunNote = if (isShotgun) {
            val ammoLabel = firedSnap?.displayName?.takeIf { it.isNotBlank() }
                ?: SwadeShotgunRules.effectiveAmmoType(liveEntry).shortLabel(lang)
            val bonusSuffix = if (shotgunAttackBonus > 0) " +$shotgunAttackBonus" else ""
            val barrelSuffix = if (doubleBarrel) {
                " • " + LocalizationCatalog.tr("model_shotgun_double_barrel_label", "Both barrels", "Дуплет", lang)
            } else ""
            "$ammoLabel$bonusSuffix$barrelSuffix"
        } else if (firedSnap != null && (
                SwadeAmmoVariantEngine.isModifiedVariant(firedSnap, lang, char) ||
                    SwadeAmmoVariantEngine.availableVariantsForWeapon(char.inventoryItems, liveEntry, lang, char).size > 1
                )
        ) {
            firedSnap.displayName
        } else null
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
        val combinedDetail = listOfNotNull(shotgunNote, handNote, rangeNote, ammoNote).joinToString(" • ").ifBlank { null }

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
            itemBonus = profile.attackBonus,
            shotgunBonus = shotgunAttackBonus,
            trademarkBonus = trademarkAttackBonus
        )
        val result = SwadeDiceRoller.rollTrait(
            label = "${profile.displayName} — $attackVerb ($skillLabel)",
            dieSides = dieToRoll,
            modifier = untrainedPenalty + skillMod + weaponAttackMod + trademarkAttackBonus + offHandPenalty +
                woundPenalty + fatiguePenalty + distractedPenalty + appliedRange.penalty,
            includeWildDie = isWildCard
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
        when (val outcome = reloadWeaponOnCharacter(char, entry, lang)) {
            is ReloadOutcome.NotFound -> return
            is ReloadOutcome.Info -> host.emitMessage(outcome.message)
            is ReloadOutcome.Error -> host.emitError(outcome.message)
            is ReloadOutcome.Success -> {
                clearLastFiredAmmo("hero", entry.uid)
                host.persistUpdatedCharacter(
                    updated = outcome.updatedCharacter,
                    toastMessage = outcome.message
                )
            }
        }
    }

    internal sealed class ReloadOutcome {
        data object NotFound : ReloadOutcome()
        data class Info(val message: String) : ReloadOutcome()
        data class Error(val message: String) : ReloadOutcome()
        data class Success(val updatedCharacter: SwadeCharacter, val message: String) : ReloadOutcome()
    }

    fun switchShotgunAmmo(entry: InventoryEntry) {
        val lang = AppLanguageHolder.current
        when (val outcome = SwadeShotgunRules.switchAmmoType(host.currentCharacter, entry.uid, lang)) {
            is SwadeShotgunRules.SwitchAmmoOutcome.NotShotgun -> return
            is SwadeShotgunRules.SwitchAmmoOutcome.Success -> {
                clearLastAttackRange("hero", entry.uid)
                clearLastFiredAmmo("hero", entry.uid)
                host.persistUpdatedCharacter(
                    updated = outcome.updatedCharacter,
                    toastMessage = outcome.message
                )
            }
        }
    }

    fun switchWeaponAmmoVariant(entry: InventoryEntry, targetVariant: AmmoVariantOption) {
        val lang = AppLanguageHolder.current
        when (val outcome = SwadeAmmoVariantEngine.switchWeaponAmmoVariant(host.currentCharacter, entry.uid, targetVariant, lang)) {
            is UniversalAmmoSwitchOutcome.NotEligible,
            is UniversalAmmoSwitchOutcome.AlreadySelected -> return
            is UniversalAmmoSwitchOutcome.Success -> {
                clearLastAttackRange("hero", entry.uid)
                clearLastFiredAmmo("hero", entry.uid)
                host.persistUpdatedCharacter(
                    updated = outcome.updatedCharacter,
                    toastMessage = outcome.message
                )
            }
        }
    }

    internal fun reloadWeaponOnCharacter(
        char: SwadeCharacter,
        entry: InventoryEntry,
        lang: AppLanguage
    ): ReloadOutcome {
        val rawLiveEntry = char.inventoryItems.firstOrNull { it.uid == entry.uid } ?: return ReloadOutcome.NotFound
        val liveEntry = SwadeAmmoVariantEngine.reconcileEmptyMagAmmoSelection(
            weapon = rawLiveEntry,
            inventoryItems = char.inventoryItems,
            lang = lang,
            character = char
        )
        val maxShots = liveEntry.magazineCapacity() ?: return ReloadOutcome.NotFound
        val currentLoaded = liveEntry.effectiveLoadedAmmo() ?: 0
        if (currentLoaded >= maxShots) {
            return ReloadOutcome.Info(
                LocalizationCatalog.tr(
                    "model_sheet_vm_msg_mag_full",
                    "Magazine is already full (%d/%d)",
                    "Магазин уже заряжен (%d/%d)",
                    lang,
                    currentLoaded,
                    maxShots
                )
            )
        }

        val activeSnap = SwadeAmmoVariantEngine.resolveActiveSnapshot(liveEntry, lang, char)
        val (nextLoaded, itemsAfterDeduct, reloadedSnap) = if (activeSnap != null) {
            val available = SwadeAmmoVariantEngine.availableCountForVariant(
                inventoryItems = char.inventoryItems,
                variantKey = activeSnap.variantKey,
                lang = lang,
                character = char
            )
            if (available <= 0) {
                return ReloadOutcome.Error(
                    LocalizationCatalog.tr(
                        "model_sheet_vm_err_no_ammo_reload",
                        "No ammo to reload (%s)",
                        "Нет боеприпасов для перезарядки (%s)",
                        lang,
                        activeSnap.displayName
                    )
                )
            }
            val needed = (maxShots - currentLoaded).coerceAtLeast(0)
            val toLoad = minOf(needed, available)
            val deducted = SwadeAmmoVariantEngine.deductAmmoVariantRounds(
                items = char.inventoryItems,
                containers = char.inventoryContainers,
                targetVariantKey = activeSnap.variantKey,
                needed = toLoad,
                lang = lang,
                character = char
            )
            Triple((currentLoaded + toLoad).coerceAtMost(maxShots), deducted.updatedItems, activeSnap)
        } else {
            Triple(maxShots, char.inventoryItems, null)
        }

        val updatedItemsRaw = itemsAfterDeduct.map { item ->
            if (item.uid == liveEntry.uid) {
                item.copy(
                    loadedAmmo = nextLoaded,
                    loadedAmmoTypeId = reloadedSnap?.catalogGearId ?: item.loadedAmmoTypeId,
                    loadedAmmoSnapshot = reloadedSnap ?: item.loadedAmmoSnapshot
                )
            } else item
        }
        val updatedItems = SwadeAmmoVariantEngine.reconcileAllWeaponsAfterInventoryChange(
            items = updatedItemsRaw,
            lang = lang,
            character = char
        )
        val updated = char.copy(
            inventoryItems = updatedItems,
            gearIds = InventoryContainers.syncGearIdsFromInventory(updatedItems)
        )
        val msg = LocalizationCatalog.tr(
            "model_sheet_vm_msg_reloaded",
            "Reloaded: %s (%d/%d)",
            "Перезаряжено: %s (%d/%d)",
            lang,
            liveEntry.displayName(lang),
            nextLoaded,
            maxShots
        )
        return ReloadOutcome.Success(updated, msg)
    }
}
