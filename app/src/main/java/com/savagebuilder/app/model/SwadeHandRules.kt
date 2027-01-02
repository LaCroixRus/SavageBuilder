package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import java.util.UUID
import kotlin.math.abs

object SwadeHandRules {
    const val EDGE_AMBIDEXTROUS = "swade_core:edge_ambidextrous"
    const val EDGE_TWO_FISTED = "swade_core:edge_two_fisted"
    const val EDGE_TWO_GUN_KID = "swade_core:edge_two_gun_kid"
    const val HINDRANCE_ONE_ARM = "swade_core:hindrance_one_arm_major"

    fun hasOneArm(character: SwadeCharacter): Boolean =
        HINDRANCE_ONE_ARM in SwadeCalculator.effectiveHindranceIds(character)

    fun hasAmbidextrous(character: SwadeCharacter): Boolean =
        EDGE_AMBIDEXTROUS in SwadeCalculator.effectiveEdgeIds(character)

    fun hasTwoFisted(character: SwadeCharacter): Boolean =
        EDGE_TWO_FISTED in SwadeCalculator.effectiveEdgeIds(character)

    fun hasTwoGunKid(character: SwadeCharacter): Boolean =
        EDGE_TWO_GUN_KID in SwadeCalculator.effectiveEdgeIds(character)

    fun hasDualAttackEdge(character: SwadeCharacter): Boolean =
        hasTwoFisted(character) || hasTwoGunKid(character)

    fun effectiveHandedness(entry: InventoryEntry): GearHandedness? {
        val profile = entry.resolvedProfile()
        profile.handedness?.let { return it }
        return when (profile.category) {
            GearCategory.MELEE,
            GearCategory.RANGED,
            GearCategory.SHIELD -> GearHandedness.ONE_HANDED
            GearCategory.ARMOR,
            GearCategory.AMMO,
            GearCategory.MISC -> null
        }
    }

    fun mainHandItem(character: SwadeCharacter): InventoryEntry? =
        character.inventoryItems.firstOrNull {
            it.quantity > 0 && it.handState == EquippedHandState.MAIN_HAND && it.containerId == InventoryContainers.WORN_ID
        }

    fun offHandItem(character: SwadeCharacter): InventoryEntry? =
        character.inventoryItems.firstOrNull {
            it.quantity > 0 && it.handState == EquippedHandState.OFF_HAND && it.containerId == InventoryContainers.WORN_ID
        }

    fun bothHandsItem(character: SwadeCharacter): InventoryEntry? =
        character.inventoryItems.firstOrNull {
            it.quantity > 0 && it.handState == EquippedHandState.BOTH_HANDS && it.containerId == InventoryContainers.WORN_ID
        }

    fun offHandAttackPenalty(character: SwadeCharacter, entry: InventoryEntry): Int {
        if (entry.handState != EquippedHandState.OFF_HAND) return 0
        return if (hasAmbidextrous(character)) 0 else -2
    }

    fun canWeaponBeUsedInDualAttack(character: SwadeCharacter, entry: InventoryEntry): Boolean {
        if (entry.quantity <= 0 || !entry.isWeapon()) return false
        val skillId = entry.resolvedProfile().attackSkillId
        return when (skillId) {
            "swade_core:skill_fighting" -> hasTwoFisted(character)
            "swade_core:skill_shooting",
            "swade_core:skill_athletics" -> hasTwoGunKid(character)
            else -> false
        }
    }

    fun dualAttackStatus(
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<Boolean, String?> {
        if (!hasDualAttackEdge(character)) {
            return false to LocalizationCatalog.tr(
                "model_hands_err_dual_no_edge",
                "Requires Two-Fisted or Two-Gun Kid Edge",
                "Требуется черта «Два клинка» или «Два ствола»",
                lang
            )
        }
        if (hasOneArm(character)) {
            return false to LocalizationCatalog.tr(
                "model_hands_err_dual_one_arm",
                "Dual attack is unavailable with the One Arm hindrance",
                "Парная атака недоступна с изъяном «Отсутствие руки»",
                lang
            )
        }
        val main = mainHandItem(character)
        val off = offHandItem(character)
        if (main == null || off == null) {
            return false to LocalizationCatalog.tr(
                "model_hands_err_dual_need_two_weapons",
                "Equip a weapon in both the Main Hand and Off-Hand",
                "Возьмите по оружию в ведущую и вторую руку",
                lang
            )
        }
        if (!main.isWeapon() || !off.isWeapon()) {
            return false to LocalizationCatalog.tr(
                "model_hands_err_dual_shield",
                "Dual attack requires weapons in both hands (shields cannot attack)",
                "Для парной атаки нужно оружие в обеих руках (щит не атакует)",
                lang
            )
        }
        if (!canWeaponBeUsedInDualAttack(character, main) || !canWeaponBeUsedInDualAttack(character, off)) {
            return false to LocalizationCatalog.tr(
                "model_hands_err_dual_skill_mismatch",
                "Equipped weapons do not match your Two-Fisted / Two-Gun Kid Edge",
                "Выбранное оружие не подходит под вашу черту «Два клинка» / «Два ствола»",
                lang
            )
        }
        return true to null
    }

    fun equipItemToHand(
        character: SwadeCharacter,
        entryUid: String,
        requestedHand: EquippedHandState? = null,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<SwadeCharacter, String?> {
        val sanitizedBase = sanitizeHandLoadout(character)
        val targetIndex = sanitizedBase.inventoryItems.indexOfFirst { it.uid == entryUid }
        if (targetIndex < 0) return sanitizedBase to null
        val target = sanitizedBase.inventoryItems[targetIndex]
        if (target.quantity <= 0 || !target.isCombatGear()) return sanitizedBase to null

        val handedness = effectiveHandedness(target) ?: GearHandedness.ONE_HANDED
        val oneArm = hasOneArm(sanitizedBase)

        if (oneArm && handedness == GearHandedness.TWO_HANDED) {
            return sanitizedBase to LocalizationCatalog.tr(
                "model_hands_err_one_arm_two_handed",
                "Cannot wield two-handed gear with the One Arm hindrance",
                "С изъяном «Отсутствие руки» нельзя использовать двуручное оружие",
                lang
            )
        }
        if (oneArm && (requestedHand == EquippedHandState.OFF_HAND || requestedHand == EquippedHandState.BOTH_HANDS)) {
            return sanitizedBase to LocalizationCatalog.tr(
                "model_hands_err_one_arm_off_hand",
                "Off-hand is unavailable with the One Arm hindrance",
                "Вторая рука недоступна с изъяном «Отсутствие руки»",
                lang
            )
        }

        val targetHand = if (handedness == GearHandedness.TWO_HANDED) {
            EquippedHandState.BOTH_HANDS
        } else {
            when (requestedHand) {
                EquippedHandState.MAIN_HAND,
                EquippedHandState.OFF_HAND -> requestedHand
                else -> {
                    val currentMain = mainHandItem(sanitizedBase)
                    val currentOff = offHandItem(sanitizedBase)
                    when {
                        currentMain == null -> EquippedHandState.MAIN_HAND
                        currentOff == null && !oneArm -> EquippedHandState.OFF_HAND
                        else -> EquippedHandState.MAIN_HAND
                    }
                }
            }
        }

        if (target.quantity == 1 && target.handState == targetHand && target.containerId == InventoryContainers.WORN_ID) {
            return sanitizedBase.copy(handsInitialized = true) to null
        }

        val newHeldUid = if (target.quantity > 1) UUID.randomUUID().toString() else target.uid
        val intermediate = mutableListOf<InventoryEntry>()

        sanitizedBase.inventoryItems.forEach { entry ->
            if (entry.uid == target.uid) {
                if (entry.quantity > 1) {
                    intermediate.add(entry.copy(quantity = entry.quantity - 1, handState = EquippedHandState.ON_BELT))
                    intermediate.add(
                        entry.copy(
                            uid = newHeldUid,
                            quantity = 1,
                            containerId = InventoryContainers.WORN_ID,
                            handState = targetHand
                        )
                    )
                } else {
                    intermediate.add(
                        entry.copy(
                            containerId = InventoryContainers.WORN_ID,
                            handState = targetHand
                        )
                    )
                }
            } else {
                val shouldStow = when (targetHand) {
                    EquippedHandState.BOTH_HANDS -> entry.handState != EquippedHandState.ON_BELT
                    EquippedHandState.MAIN_HAND ->
                        entry.handState == EquippedHandState.MAIN_HAND || entry.handState == EquippedHandState.BOTH_HANDS
                    EquippedHandState.OFF_HAND ->
                        entry.handState == EquippedHandState.OFF_HAND || entry.handState == EquippedHandState.BOTH_HANDS
                    EquippedHandState.ON_BELT -> false
                }
                intermediate.add(
                    if (shouldStow) entry.copy(handState = EquippedHandState.ON_BELT) else entry
                )
            }
        }

        val merged = mergeMatchingBeltEntries(intermediate)
        val result = sanitizeHandLoadout(
            sanitizedBase.copy(
                handsInitialized = true,
                inventoryItems = merged,
                gearIds = InventoryContainers.syncGearIdsFromInventory(merged)
            )
        )
        return result to null
    }

    fun stowItemToBelt(character: SwadeCharacter, entryUid: String): SwadeCharacter {
        val target = character.inventoryItems.firstOrNull { it.uid == entryUid } ?: return character
        if (target.handState == EquippedHandState.ON_BELT) {
            return character.copy(handsInitialized = true)
        }
        val stowedList = character.inventoryItems.map { entry ->
            if (entry.uid == entryUid) entry.copy(handState = EquippedHandState.ON_BELT) else entry
        }
        val merged = mergeMatchingBeltEntries(stowedList)
        return sanitizeHandLoadout(
            character.copy(
                handsInitialized = true,
                inventoryItems = merged,
                gearIds = InventoryContainers.syncGearIdsFromInventory(merged)
            )
        )
    }

    fun sanitizeHandLoadout(character: SwadeCharacter): SwadeCharacter {
        if (character.inventoryItems.isEmpty()) return character
        val oneArm = hasOneArm(character)
        val working = mutableListOf<InventoryEntry>()

        character.inventoryItems.forEach { rawEntry ->
            if (rawEntry.quantity <= 0) return@forEach
            val isEligibleInHand = rawEntry.isCombatGear() && rawEntry.containerId == InventoryContainers.WORN_ID
            if (!isEligibleInHand || rawEntry.handState == EquippedHandState.ON_BELT) {
                working.add(
                    if (rawEntry.handState == EquippedHandState.ON_BELT) rawEntry
                    else rawEntry.copy(handState = EquippedHandState.ON_BELT)
                )
                return@forEach
            }

            val handedness = effectiveHandedness(rawEntry) ?: GearHandedness.ONE_HANDED
            val correctedState = when {
                handedness == GearHandedness.TWO_HANDED && oneArm -> EquippedHandState.ON_BELT
                handedness == GearHandedness.TWO_HANDED -> EquippedHandState.BOTH_HANDS
                oneArm && rawEntry.handState != EquippedHandState.MAIN_HAND -> EquippedHandState.ON_BELT
                rawEntry.handState == EquippedHandState.BOTH_HANDS -> EquippedHandState.MAIN_HAND
                else -> rawEntry.handState
            }

            if (correctedState == EquippedHandState.ON_BELT) {
                working.add(rawEntry.copy(handState = EquippedHandState.ON_BELT))
            } else if (rawEntry.quantity > 1) {
                working.add(
                    rawEntry.copy(
                        uid = UUID.randomUUID().toString(),
                        quantity = 1,
                        handState = correctedState
                    )
                )
                working.add(
                    rawEntry.copy(
                        quantity = rawEntry.quantity - 1,
                        handState = EquippedHandState.ON_BELT
                    )
                )
            } else {
                working.add(rawEntry.copy(handState = correctedState))
            }
        }

        // Enforce at most one BOTH_HANDS OR at most one MAIN_HAND + one OFF_HAND
        var hasBoth = false
        var hasMain = false
        var hasOff = false
        val deduplicated = working.map { entry ->
            when (entry.handState) {
                EquippedHandState.BOTH_HANDS -> {
                    if (!hasBoth && !hasMain && !hasOff) {
                        hasBoth = true
                        entry
                    } else {
                        entry.copy(handState = EquippedHandState.ON_BELT)
                    }
                }
                EquippedHandState.MAIN_HAND -> {
                    if (!hasBoth && !hasMain) {
                        hasMain = true
                        entry
                    } else {
                        entry.copy(handState = EquippedHandState.ON_BELT)
                    }
                }
                EquippedHandState.OFF_HAND -> {
                    if (!hasBoth && !hasOff) {
                        hasOff = true
                        entry
                    } else {
                        entry.copy(handState = EquippedHandState.ON_BELT)
                    }
                }
                EquippedHandState.ON_BELT -> entry
            }
        }

        val merged = mergeMatchingBeltEntries(deduplicated)
        return character.copy(
            inventoryItems = merged,
            gearIds = InventoryContainers.syncGearIdsFromInventory(merged)
        )
    }

    fun autoEquipInitialHandsIfNeeded(character: SwadeCharacter): SwadeCharacter {
        val sanitized = sanitizeHandLoadout(character)
        if (sanitized.handsInitialized) return sanitized

        val alreadyHolding = sanitized.inventoryItems.any { it.isHeldInHand() }
        if (alreadyHolding) {
            return sanitized.copy(handsInitialized = true)
        }

        val oneArm = hasOneArm(sanitized)
        val candidates = sanitized.inventoryItems.filter {
            it.quantity > 0 &&
                it.containerId == InventoryContainers.WORN_ID &&
                it.isCombatGear() &&
                !(oneArm && (effectiveHandedness(it) == GearHandedness.TWO_HANDED))
        }
        val preferred = candidates.firstOrNull { it.isWeapon() } ?: candidates.firstOrNull()
        return if (preferred != null) {
            equipItemToHand(sanitized.copy(handsInitialized = true), preferred.uid).first
        } else {
            sanitized.copy(handsInitialized = true)
        }
    }

    fun autoEquipFirstWeaponIfHandsEmpty(character: SwadeCharacter): SwadeCharacter {
        val sanitized = sanitizeHandLoadout(character)
        if (sanitized.inventoryItems.any { it.isHeldInHand() }) {
            return sanitized
        }
        val oneArm = hasOneArm(sanitized)
        val preferred = sanitized.inventoryItems.firstOrNull {
            it.quantity > 0 &&
                it.containerId == InventoryContainers.WORN_ID &&
                it.isWeapon() &&
                !(oneArm && effectiveHandedness(it) == GearHandedness.TWO_HANDED)
        } ?: return sanitized
        return equipItemToHand(sanitized, preferred.uid).first
    }

    fun mergeMatchingBeltEntries(items: List<InventoryEntry>): List<InventoryEntry> {
        val merged = mutableListOf<InventoryEntry>()
        items.forEach { candidate ->
            val matchIdx = merged.indexOfFirst { existing ->
                beltEntriesCanMerge(existing, candidate)
            }
            if (matchIdx >= 0) {
                val existing = merged[matchIdx]
                merged[matchIdx] = existing.copy(
                    quantity = (existing.quantity + candidate.quantity).coerceIn(1, 9999),
                    isAmmoNormalized = existing.isAmmoNormalized || candidate.isAmmoNormalized,
                    loadedAmmo = existing.effectiveLoadedAmmo() ?: candidate.effectiveLoadedAmmo()
                )
            } else {
                merged.add(candidate)
            }
        }
        return merged
    }

    fun beltEntriesCanMerge(existing: InventoryEntry, candidate: InventoryEntry): Boolean {
        if (existing.handState != EquippedHandState.ON_BELT || candidate.handState != EquippedHandState.ON_BELT) {
            return false
        }
        if (existing.containerId != candidate.containerId) return false
        if (existing.isModified || candidate.isModified) return false
        if (existing.effectiveLoadedAmmo() != candidate.effectiveLoadedAmmo()) return false
        if (existing.loadedAmmoTypeId != candidate.loadedAmmoTypeId) return false
        if (existing.loadedAmmoSnapshot?.variantKey != candidate.loadedAmmoSnapshot?.variantKey) return false
        return if (candidate.catalogGearId != null) {
            existing.catalogGearId == candidate.catalogGearId &&
                existing.isAmmoNormalized == candidate.isAmmoNormalized &&
                existing.unitCost == candidate.unitCost &&
                abs(existing.unitWeightKg - candidate.unitWeightKg) < 0.0001
        } else {
            existing.catalogGearId == null &&
                existing.customName.equals(candidate.customName, ignoreCase = true) &&
                existing.category == candidate.category &&
                existing.unitCost == candidate.unitCost &&
                abs(existing.unitWeightKg - candidate.unitWeightKg) < 0.0001
        }
    }
}
