package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.ContainerPlacement
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeHandRules
import java.util.UUID

internal fun normalizeBackpackFallback(items: List<InventoryEntry>): List<InventoryEntry> {
    val stillHasBackpackItem = items.any {
        it.quantity > 0 && (
            it.catalogGearId == InventoryContainers.BACKPACK_GEAR_ID ||
                it.customName.trim().equals(InventoryContainers.BACKPACK_NAME, ignoreCase = true) ||
                it.customName.trim().equals(InventoryContainers.BACKPACK_NAME_EN, ignoreCase = true)
            )
    }
    return if (stillHasBackpackItem) {
        items
    } else {
        val moved = items.map {
            if (it.containerId == InventoryContainers.BACKPACK_ID) {
                it.copy(containerId = InventoryContainers.WORN_ID)
            } else it
        }
        SwadeHandRules.mergeMatchingBeltEntries(moved)
    }
}

internal fun resolveValidContainerId(
    requestedId: String,
    character: SwadeCharacter,
    allowBackpack: Boolean
): String {
    if (requestedId == InventoryContainers.WORN_ID) return InventoryContainers.WORN_ID
    if (requestedId == InventoryContainers.BACKPACK_ID) {
        return if (allowBackpack) InventoryContainers.BACKPACK_ID else InventoryContainers.WORN_ID
    }
    val exists = character.inventoryContainers.any { it.id == requestedId }
    return if (exists) requestedId else InventoryContainers.WORN_ID
}

internal class SheetInventoryCoordinator(
    private val host: SheetCoordinatorHost
) {
    fun equipItemToHand(entryUid: String, targetHand: EquippedHandState? = null) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val (updated, errorMsg) = SwadeHandRules.equipItemToHand(char, entryUid, targetHand, lang)
        if (errorMsg != null) {
            host.emitError(errorMsg)
            return
        }
        host.persistUpdatedCharacter(updated)
    }

    fun stowItemToBelt(entryUid: String) {
        val char = host.currentCharacter
        val updated = SwadeHandRules.stowItemToBelt(char, entryUid)
        host.persistUpdatedCharacter(updated)
    }

    fun addPurseMoney(amount: Long) {
        if (amount <= 0L) return
        val char = host.currentCharacter
        val currentPurse = (char.purseMoney ?: 0L).coerceAtLeast(0L)
        val nextPurse = (currentPurse + amount).coerceAtMost(999_999_999L)
        host.persistUpdatedCharacter(
            char.copy(purseMoney = nextPurse),
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_purse_added",
                "Added $%d to Purse",
                "В Кошелёк добавлено $%d",
                args = arrayOf(amount)
            )
        )
    }

    fun subtractPurseMoney(amount: Long) {
        if (amount <= 0L) return
        val char = host.currentCharacter
        val currentPurse = (char.purseMoney ?: 0L).coerceAtLeast(0L)
        val nextPurse = (currentPurse - amount).coerceAtLeast(0L)
        val msg = if (amount > currentPurse) {
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_purse_emptied",
                "Purse emptied (had $%d)",
                "Кошелёк обнулён (было $%d)",
                args = arrayOf(currentPurse)
            )
        } else {
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_purse_spent",
                "Spent $%d from Purse",
                "Из Кошелька списано $%d",
                args = arrayOf(amount)
            )
        }
        host.persistUpdatedCharacter(char.copy(purseMoney = nextPurse), msg)
    }

    fun setPurseMoney(amount: Long) {
        val char = host.currentCharacter
        val clamped = amount.coerceIn(0L, 999_999_999L)
        host.persistUpdatedCharacter(
            char.copy(purseMoney = clamped),
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_purse_set",
                "Purse balance set to $%d",
                "Баланс Кошелька установлен: $%d",
                args = arrayOf(clamped)
            )
        )
    }

    fun addCustomContainer(
        rawName: String,
        placement: ContainerPlacement = ContainerPlacement.WORN
    ) {
        val cleanName = rawName.trim().take(40)
        if (cleanName.isEmpty()) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_container_empty",
                    "Enter container name",
                    "Введите название категории"
                )
            )
            return
        }
        val char = host.currentCharacter
        val existingContainers = InventoryContainers.effectiveContainers(char)
        if (existingContainers.any { it.name.equals(cleanName, ignoreCase = true) }) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_container_exists",
                    "Container \"%s\" already exists",
                    "Категория «%s» уже существует",
                    args = arrayOf(cleanName)
                )
            )
            return
        }
        val newContainer = InventoryContainer(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            isSystem = false,
            placement = placement
        )
        val updated = char.copy(inventoryContainers = char.inventoryContainers + newContainer)
        host.persistUpdatedCharacter(
            updated,
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_container_added",
                "Container \"%s\" added",
                "Категория «%s» добавлена",
                args = arrayOf(cleanName)
            )
        )
    }

    fun deleteCustomContainer(containerId: String) {
        val char = host.currentCharacter
        val target = char.inventoryContainers.firstOrNull { it.id == containerId && !it.isSystem } ?: return
        val hasBackpack = InventoryContainers.hasBackpack(char.inventoryItems)
        val fallbackId = if (hasBackpack) InventoryContainers.BACKPACK_ID else InventoryContainers.WORN_ID

        val movedEntries = char.inventoryItems.map { entry ->
            if (entry.containerId == containerId) entry.copy(containerId = fallbackId) else entry
        }
        val mergedItems = SwadeHandRules.mergeMatchingBeltEntries(movedEntries)

        val updated = char.copy(
            inventoryContainers = char.inventoryContainers.filterNot { it.id == containerId },
            inventoryItems = mergedItems,
            gearIds = InventoryContainers.syncGearIdsFromInventory(mergedItems)
        )
        host.persistUpdatedCharacter(
            updated,
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_container_deleted",
                "Container \"%s\" deleted",
                "Категория «%s» удалена",
                args = arrayOf(target.name)
            )
        )
    }

    fun addCustomItem(
        rawName: String,
        quantity: Int,
        unitWeightKg: Double,
        unitCost: Int,
        category: GearCategory,
        targetContainerId: String,
        purchase: Boolean
    ) {
        val cleanName = rawName.trim().take(80)
        if (cleanName.isEmpty()) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_item_name_empty",
                    "Enter item name",
                    "Введите название предмета"
                )
            )
            return
        }
        val qty = quantity.coerceIn(1, 999)
        val safeCost = unitCost.coerceAtLeast(0)
        val safeWeight = unitWeightKg.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
        val char = host.currentCharacter
        val currentPurse = (char.purseMoney ?: 0L).coerceAtLeast(0L)
        val totalCost = safeCost.toLong() * qty

        if (purchase && totalCost > currentPurse) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_purse_insufficient",
                    "Not enough money in Purse: need $%d, have $%d",
                    "Недостаточно денег в Кошельке: нужно $%d, есть $%d",
                    args = arrayOf(totalCost, currentPurse)
                )
            )
            return
        }

        val hasBackpackAfterAdd = InventoryContainers.hasBackpack(char.inventoryItems) ||
            cleanName.equals(InventoryContainers.BACKPACK_NAME, ignoreCase = true) ||
            cleanName.equals(InventoryContainers.BACKPACK_NAME_EN, ignoreCase = true)
        val resolvedContainer = resolveValidContainerId(targetContainerId, char, hasBackpackAfterAdd)

        val newEntry = InventoryEntry(
            uid = UUID.randomUUID().toString(),
            catalogGearId = null,
            customName = cleanName,
            category = category,
            quantity = qty,
            unitCost = safeCost,
            unitWeightKg = safeWeight,
            containerId = resolvedContainer
        )
        val updatedItems = char.inventoryItems + newEntry
        val nextPurse = if (purchase) (currentPurse - totalCost).coerceAtLeast(0L) else currentPurse
        val updated = char.copy(
            purseMoney = nextPurse,
            inventoryItems = updatedItems,
            gearIds = InventoryContainers.syncGearIdsFromInventory(updatedItems)
        )
        val msg = if (purchase && totalCost > 0) {
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_custom_purchased",
                "Purchased: %s ×%d (−$%d)",
                "Куплено: %s ×%d (−$%d)",
                args = arrayOf<Any>(cleanName, qty, totalCost)
            )
        } else {
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_custom_added",
                "Added: %s ×%d",
                "Добавлено: %s ×%d",
                args = arrayOf<Any>(cleanName, qty)
            )
        }
        host.persistUpdatedCharacter(updated, msg)
    }

    fun adjustItemQuantity(entryUid: String, delta: Int) {
        val char = host.currentCharacter
        val target = char.inventoryItems.firstOrNull { it.uid == entryUid } ?: return
        setItemQuantity(entryUid, target.quantity + delta, emitToast = false)
    }

    fun setItemQuantity(entryUid: String, newQuantity: Int, emitToast: Boolean = true) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val target = char.inventoryItems.firstOrNull { it.uid == entryUid } ?: return
        val clamped = newQuantity.coerceIn(0, 9999)
        val updatedItems = if (clamped <= 0) {
            char.inventoryItems.filterNot { it.uid == entryUid }
        } else {
            char.inventoryItems.map {
                if (it.uid == entryUid) it.copy(quantity = clamped) else it
            }
        }
        val normalizedItems = normalizeBackpackFallback(updatedItems)
        val updated = SwadeHandRules.sanitizeHandLoadout(
            char.copy(
                inventoryItems = normalizedItems,
                gearIds = InventoryContainers.syncGearIdsFromInventory(normalizedItems)
            )
        )
        val name = target.displayName(lang)
        val toast = if (!emitToast) null else if (clamped <= 0) {
            LocalizationCatalog.tr("model_sheet_vm_msg_item_removed", "Removed: %s", "Удалено: %s", lang, name)
        } else {
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_item_qty",
                "Quantity \"%s\": %d",
                "Количество «%s»: %d",
                lang,
                name,
                clamped
            )
        }
        host.persistUpdatedCharacter(updated, toast)
    }

    fun moveItemToContainer(entryUid: String, targetContainerId: String) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val target = char.inventoryItems.firstOrNull { it.uid == entryUid } ?: return
        if (target.containerId == targetContainerId) return

        val movedTarget = if (targetContainerId != InventoryContainers.WORN_ID) {
            target.copy(containerId = targetContainerId, handState = EquippedHandState.ON_BELT)
        } else {
            target.copy(containerId = targetContainerId)
        }

        val remaining = char.inventoryItems.filterNot { it.uid == entryUid }.toMutableList()
        val mergeIdx = remaining.indexOfFirst { SwadeHandRules.beltEntriesCanMerge(it, movedTarget) }

        if (mergeIdx >= 0) {
            val existing = remaining[mergeIdx]
            remaining[mergeIdx] = existing.copy(
                quantity = (existing.quantity + movedTarget.quantity).coerceIn(1, 9999),
                isAmmoNormalized = existing.isAmmoNormalized || movedTarget.isAmmoNormalized,
                loadedAmmo = existing.effectiveLoadedAmmo() ?: movedTarget.effectiveLoadedAmmo()
            )
        } else {
            remaining.add(movedTarget)
        }

        val updated = SwadeHandRules.sanitizeHandLoadout(
            char.copy(
                inventoryItems = remaining,
                gearIds = InventoryContainers.syncGearIdsFromInventory(remaining)
            )
        )
        val destContainer = InventoryContainers.effectiveContainers(updated)
            .firstOrNull { it.id == targetContainerId }
        val destName = destContainer?.let { InventoryContainers.containerDisplayName(it, lang) }
            ?: targetContainerId
        host.persistUpdatedCharacter(
            updated,
            LocalizationCatalog.tr(
                "model_sheet_vm_msg_item_moved",
                "Moved to \"%s\"",
                "Перемещено в «%s»",
                lang,
                destName
            )
        )
    }

    fun removeItem(entryUid: String) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val target = char.inventoryItems.firstOrNull { it.uid == entryUid } ?: return
        val filteredItems = normalizeBackpackFallback(char.inventoryItems.filterNot { it.uid == entryUid })
        val updatedItems = com.savagebuilder.app.model.SwadeAmmoVariantEngine.reconcileAllWeaponsAfterInventoryChange(
            items = filteredItems,
            lang = lang,
            character = char
        )
        val updated = SwadeHandRules.sanitizeHandLoadout(
            char.copy(
                inventoryItems = updatedItems,
                gearIds = InventoryContainers.syncGearIdsFromInventory(updatedItems)
            )
        )
        val name = target.displayName(lang)
        host.persistUpdatedCharacter(
            updated,
            LocalizationCatalog.tr("model_sheet_vm_msg_item_removed", "Removed: %s", "Удалено: %s", lang, name)
        )
    }
}
