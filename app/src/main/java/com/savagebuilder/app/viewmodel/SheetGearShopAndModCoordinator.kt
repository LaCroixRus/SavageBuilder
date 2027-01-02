package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearUpgradeModifier
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ItemCustomOverrides
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeGearDef
import com.savagebuilder.app.model.SwadeGearModifier
import com.savagebuilder.app.model.SwadeHandRules
import java.util.UUID

internal class SheetGearShopAndModCoordinator(
    private val host: SheetCoordinatorHost
) {
    fun addCatalogItem(
        gearDef: SwadeGearDef,
        quantity: Int = 1,
        targetContainerId: String? = null,
        purchase: Boolean = false
    ) {
        val lang = AppLanguageHolder.current
        val qty = quantity.coerceIn(1, 999)
        val char = host.currentCharacter
        val currentPurse = (char.purseMoney ?: 0L).coerceAtLeast(0L)
        val totalCost = gearDef.cost.toLong() * qty

        if (purchase && totalCost > currentPurse) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_purse_insufficient",
                    "Not enough money in Purse: need $%d, have $%d",
                    "Недостаточно денег в Кошельке: нужно $%d, есть $%d",
                    lang,
                    totalCost,
                    currentPurse
                )
            )
            return
        }

        val hasBackpackAfterAdd = InventoryContainers.hasBackpack(char.inventoryItems) ||
            gearDef.id == InventoryContainers.BACKPACK_GEAR_ID
        val resolvedContainer = resolveValidContainerId(
            requestedId = targetContainerId ?: if (gearDef.id == InventoryContainers.BACKPACK_GEAR_ID) {
                InventoryContainers.WORN_ID
            } else {
                InventoryContainers.defaultContainerFor(gearDef.category, hasBackpackAfterAdd)
            },
            character = char,
            allowBackpack = hasBackpackAfterAdd
        )

        val isAmmo = gearDef.category == GearCategory.AMMO
        val packSize = if (isAmmo) SwadeAmmoRules.ammoPackSize(gearDef.id) else 1
        val unitsToAdd = qty * packSize
        val displayTitle = if (isAmmo) SwadeAmmoRules.ammoCleanName(gearDef, lang) else gearDef.name(lang)

        val updatedItems = InventoryContainers.normalizeAmmoEntries(char.inventoryItems).toMutableList()
        val existingIdx = updatedItems.indexOfFirst {
            it.catalogGearId == gearDef.id &&
                it.containerId == resolvedContainer &&
                !it.isModified &&
                it.handState == EquippedHandState.ON_BELT
        }
        if (existingIdx >= 0) {
            val existing = updatedItems[existingIdx]
            updatedItems[existingIdx] = existing.copy(
                quantity = (existing.quantity + unitsToAdd).coerceAtMost(9999),
                isAmmoNormalized = existing.isAmmoNormalized || isAmmo
            )
        } else {
            updatedItems.add(
                InventoryEntry(
                    uid = UUID.randomUUID().toString(),
                    catalogGearId = gearDef.id,
                    customName = displayTitle,
                    category = gearDef.category,
                    quantity = unitsToAdd.coerceAtMost(9999),
                    unitCost = gearDef.cost,
                    unitWeightKg = gearDef.weightKg,
                    containerId = resolvedContainer,
                    parryBonus = gearDef.parryBonus,
                    armorBonus = gearDef.armorBonus,
                    isAmmoNormalized = isAmmo
                )
            )
        }

        val nextPurse = if (purchase) (currentPurse - totalCost).coerceAtLeast(0L) else currentPurse
        val updated = SwadeHandRules.sanitizeHandLoadout(
            char.copy(
                purseMoney = nextPurse,
                inventoryItems = updatedItems,
                gearIds = InventoryContainers.syncGearIdsFromInventory(updatedItems)
            )
        )
        val unitLabel = if (isAmmo) {
            LocalizationCatalog.tr("model_sheet_vm_unit_pcs", "+%d pcs", "+%d шт.", lang, unitsToAdd)
        } else {
            "×$unitsToAdd"
        }
        val msg = if (purchase && totalCost > 0) {
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_item_purchased",
                "Purchased: %s (%s, −$%d)",
                "Куплено: %s (%s, −$%d)",
                lang,
                displayTitle,
                unitLabel,
                totalCost
            )
        } else {
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_item_added",
                "Added: %s (%s)",
                "Добавлено: %s (%s)",
                lang,
                displayTitle,
                unitLabel
            )
        }
        host.persistUpdatedCharacter(updated, msg)
    }

    fun applyGearShopTransaction(
        changes: List<GearShopChange>,
        purchase: Boolean,
        onApplied: () -> Unit = {}
    ) {
        val activeChanges = changes.filter { it.packDelta != 0 }
        if (activeChanges.isEmpty()) {
            onApplied()
            return
        }

        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val currentPurse = (char.purseMoney ?: 0L).coerceAtLeast(0L)
        val netCost = activeChanges.sumOf { it.packDelta.toLong() * it.gear.cost }

        if (purchase && netCost > currentPurse) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_purse_insufficient",
                    "Not enough money in Purse: need $%d, have $%d",
                    "Недостаточно денег в Кошельке: нужно $%d, есть $%d",
                    lang,
                    netCost,
                    currentPurse
                )
            )
            return
        }

        val working = InventoryContainers.normalizeAmmoEntries(char.inventoryItems).toMutableList()
        val additions = activeChanges.filter { it.packDelta > 0 }
        val removals = activeChanges.filter { it.packDelta < 0 }

        for (change in additions) {
            val gear = change.gear
            val isAmmo = gear.category == GearCategory.AMMO
            val packSize = if (isAmmo) SwadeAmmoRules.ammoPackSize(gear.id) else 1
            val unitsToAdd = change.packDelta * packSize
            val displayTitle = if (isAmmo) SwadeAmmoRules.ammoCleanName(gear, lang) else gear.name(lang)
            val hasBackpack = InventoryContainers.hasBackpack(working) ||
                gear.id == InventoryContainers.BACKPACK_GEAR_ID
            val resolvedContainer = resolveValidContainerId(
                requestedId = change.targetContainerId ?: if (gear.id == InventoryContainers.BACKPACK_GEAR_ID) {
                    InventoryContainers.WORN_ID
                } else {
                    InventoryContainers.defaultContainerFor(gear.category, hasBackpack)
                },
                character = char,
                allowBackpack = hasBackpack
            )
            val existingIdx = working.indexOfFirst {
                it.catalogGearId == gear.id &&
                    it.containerId == resolvedContainer &&
                    !it.isModified &&
                    it.handState == EquippedHandState.ON_BELT
            }
            if (existingIdx >= 0) {
                val existing = working[existingIdx]
                working[existingIdx] = existing.copy(
                    quantity = (existing.quantity + unitsToAdd).coerceAtMost(9999),
                    isAmmoNormalized = existing.isAmmoNormalized || isAmmo
                )
            } else {
                working.add(
                    InventoryEntry(
                        uid = UUID.randomUUID().toString(),
                        catalogGearId = gear.id,
                        customName = displayTitle,
                        category = gear.category,
                        quantity = unitsToAdd.coerceAtMost(9999),
                        unitCost = gear.cost,
                        unitWeightKg = gear.weightKg,
                        containerId = resolvedContainer,
                        parryBonus = gear.parryBonus,
                        armorBonus = gear.armorBonus,
                        isAmmoNormalized = isAmmo
                    )
                )
            }
        }

        for (change in removals) {
            val gear = change.gear
            val isAmmo = gear.category == GearCategory.AMMO
            val packSize = if (isAmmo) SwadeAmmoRules.ammoPackSize(gear.id) else 1
            var remainingToRemove = (-change.packDelta) * packSize

            val candidateIndices = working.indices
                .filter { working[it].catalogGearId == gear.id && working[it].quantity > 0 }
                .sortedBy { idx ->
                    val entry = working[idx]
                    val modifiedPenalty = if (entry.isModified) 20 else 0
                    val heldPenalty = if (entry.isHeldInHand()) 10 else 0
                    val cid = entry.containerId
                    modifiedPenalty + heldPenalty + when {
                        change.targetContainerId != null && cid == change.targetContainerId -> 0
                        cid == InventoryContainers.BACKPACK_ID -> 1
                        cid != InventoryContainers.WORN_ID -> 2
                        else -> 3
                    }
                }

            for (idx in candidateIndices) {
                if (remainingToRemove <= 0) break
                val entry = working[idx]
                val take = minOf(entry.quantity, remainingToRemove)
                remainingToRemove -= take
                working[idx] = entry.copy(quantity = (entry.quantity - take).coerceAtLeast(0))
            }
            working.removeAll { it.quantity <= 0 }
        }

        val normalizedItems = normalizeBackpackFallback(working)
        val nextPurse = if (purchase) {
            (currentPurse - netCost).coerceIn(0L, 999_999_999L)
        } else {
            currentPurse
        }
        val updated = SwadeHandRules.sanitizeHandLoadout(
            char.copy(
                purseMoney = nextPurse,
                inventoryItems = normalizedItems,
                gearIds = InventoryContainers.syncGearIdsFromInventory(normalizedItems)
            )
        )
        val msg = when {
            purchase && netCost > 0 ->
                LocalizationCatalog.tr(
                    "model_sheet_vm_msg_shop_purchased",
                    "Purchase complete (−$%d)",
                    "Покупка завершена (−$%d)",
                    lang,
                    netCost
                )
            purchase && netCost < 0 ->
                LocalizationCatalog.tr(
                    "model_sheet_vm_msg_shop_sold",
                    "Sold gear (+$%d)",
                    "Снаряжение продано (+$%d)",
                    lang,
                    -netCost
                )
            purchase ->
                LocalizationCatalog.tr(
                    "model_sheet_vm_msg_shop_exchanged",
                    "Gear exchanged",
                    "Снаряжение обновлено",
                    lang
                )
            else ->
                LocalizationCatalog.tr(
                    "model_sheet_vm_msg_shop_loot",
                    "Loot inventory updated",
                    "Трофеи обновлены",
                    lang
                )
        }
        host.persistUpdatedCharacter(updated, msg)
        onApplied()
    }

    fun modifyInventoryItem(
        targetUid: String,
        overrides: ItemCustomOverrides?,
        upgrades: List<GearUpgradeModifier>,
        splitSingleFromStack: Boolean = true,
        newCost: Int? = null,
        newWeightKg: Double? = null
    ) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val (updatedItems, resultingUid) = SwadeGearModifier.applyModificationToInventory(
            items = char.inventoryItems,
            targetUid = targetUid,
            newOverrides = overrides,
            newUpgrades = upgrades,
            splitSingleFromStack = splitSingleFromStack,
            newCost = newCost,
            newWeightKg = newWeightKg
        )
        val resultEntry = updatedItems.firstOrNull { it.uid == resultingUid } ?: return
        val reconciledItems = com.savagebuilder.app.model.SwadeAmmoVariantEngine.reconcileAllWeaponsAfterInventoryChange(
            items = updatedItems,
            lang = lang,
            character = char
        )
        val updated = SwadeHandRules.sanitizeHandLoadout(
            char.copy(
                inventoryItems = reconciledItems,
                gearIds = InventoryContainers.syncGearIdsFromInventory(reconciledItems)
            )
        )
        val itemName = resultEntry.displayName(lang)
        host.persistUpdatedCharacter(
            updated = updated,
            toastMessage = LocalizationCatalog.tr(
                "model_sheet_vm_msg_item_modified",
                "Updated: %s",
                "Модифицировано: %s",
                lang,
                itemName
            )
        )
    }

    fun resetInventoryItemModifications(targetUid: String) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val updatedItems = SwadeGearModifier.resetModificationInInventory(char.inventoryItems, targetUid)
        val target = updatedItems.firstOrNull { it.uid == targetUid } ?: return
        val reconciledItems = com.savagebuilder.app.model.SwadeAmmoVariantEngine.reconcileAllWeaponsAfterInventoryChange(
            items = updatedItems,
            lang = lang,
            character = char
        )
        val updated = SwadeHandRules.sanitizeHandLoadout(
            char.copy(
                inventoryItems = reconciledItems,
                gearIds = InventoryContainers.syncGearIdsFromInventory(reconciledItems)
            )
        )
        host.persistUpdatedCharacter(
            updated = updated,
            toastMessage = LocalizationCatalog.tr(
                "model_sheet_vm_msg_item_reset",
                "Reset modifications: %s",
                "Модификации сброшены: %s",
                lang,
                target.displayName(lang)
            )
        )
    }
}
