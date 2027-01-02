package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import java.util.UUID

enum class GearSortOption(
    val titleRu: String,
    val titleEn: String = ""
) {
    DEFAULT("По умолч.", "Default"),
    NAME("Название", "Name"),
    PRICE_ASC("Цена ↑", "Cost ↑"),
    PRICE_DESC("Цена ↓", "Cost ↓"),
    WEIGHT_ASC("Вес ↑", "Weight ↑"),
    WEIGHT_DESC("Вес ↓", "Weight ↓");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_gear_sort_${name.lowercase()}", titleEn.ifBlank { titleRu }, titleRu, lang)
}

enum class ContainerPlacement(
    val titleRu: String,
    val titleEn: String = ""
) {
    WORN("На себе", "Worn"),
    BACKPACK("В рюкзаке", "In Backpack");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_container_placement_${name.lowercase()}", titleEn.ifBlank { titleRu }, titleRu, lang)
}

enum class EquippedHandState(
    val id: String,
    val titleRu: String,
    val titleEn: String,
    val shortRu: String,
    val shortEn: String
) {
    ON_BELT("on_belt", "На ремне", "On Belt", "На ремне", "On Belt"),
    MAIN_HAND("main_hand", "Ведущая рука", "Main Hand", "Ведущая", "Main"),
    OFF_HAND("off_hand", "Вторая рука", "Off-Hand", "Вторая", "Off-hand"),
    BOTH_HANDS("both_hands", "В обеих руках", "Both Hands", "Обе руки", "Both");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_hand_state_${id}", titleEn, titleRu, lang)

    fun shortLabel(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_hand_state_${id}_short", shortEn, shortRu, lang)

    companion object {
        fun fromId(raw: String?): EquippedHandState {
            if (raw.isNullOrBlank()) return ON_BELT
            val norm = raw.trim().lowercase()
            return entries.firstOrNull { it.id.equals(norm, ignoreCase = true) || it.name.equals(norm, ignoreCase = true) }
                ?: ON_BELT
        }
    }
}

data class InventoryContainer(
    val id: String,
    val name: String,
    val isSystem: Boolean = false,
    val placement: ContainerPlacement = inferDefaultPlacement(id, name)
) {
    companion object {
        fun inferDefaultPlacement(id: String, name: String): ContainerPlacement {
            if (id == InventoryContainers.WORN_ID) return ContainerPlacement.WORN
            if (id == InventoryContainers.BACKPACK_ID) return ContainerPlacement.BACKPACK
            val lower = name.trim().lowercase()
            return if (
                lower.contains("пояс") ||
                lower.contains("колчан") ||
                lower.contains("кобур") ||
                lower.contains("на себе") ||
                lower.contains("разгруз") ||
                lower.contains("подсумок") ||
                lower.contains("belt") ||
                lower.contains("quiver") ||
                lower.contains("holster") ||
                lower.contains("worn") ||
                lower.contains("rig") ||
                lower.contains("pouch") ||
                lower.contains("bandolier") ||
                lower.contains("vest") ||
                lower.contains("harness") ||
                lower.contains("sling")
            ) {
                ContainerPlacement.WORN
            } else {
                ContainerPlacement.BACKPACK
            }
        }
    }
}

data class InventoryEntry(
    val uid: String = UUID.randomUUID().toString(),
    val catalogGearId: String? = null,
    val customName: String = "",
    val category: GearCategory = GearCategory.MISC,
    val quantity: Int = 1,
    val unitCost: Int = 0,
    val unitWeightKg: Double = 0.0,
    val containerId: String = InventoryContainers.WORN_ID,
    val parryBonus: Int = 0,
    val armorBonus: Int = 0,
    val isAmmoNormalized: Boolean = false,
    val loadedAmmo: Int? = null,
    val loadedAmmoTypeId: String? = null,
    val loadedAmmoSnapshot: LoadedAmmoSnapshot? = null,
    val handState: EquippedHandState = EquippedHandState.ON_BELT,
    val overrides: ItemCustomOverrides? = null,
    val upgrades: List<GearUpgradeModifier> = emptyList()
) {
    val isModified: Boolean
        get() = (overrides != null && !overrides.isEmpty) || upgrades.isNotEmpty()

    fun resolvedCatalogGear(character: SwadeCharacter? = null): SwadeGearDef? =
        catalogGearId?.let { id ->
            if (character != null) SwadeCatalog.resolveGear(character, id) else SwadeCatalog.gearById(id)
        }

    fun resolvedProfile(
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): ResolvedGearProfile =
        SwadeGearModifier.resolve(this, lang, character)

    fun displayName(
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): String =
        SwadeGearModifier.resolve(this, lang, character).displayName

    fun resolvedCategory(character: SwadeCharacter? = null): GearCategory =
        resolvedCatalogGear(character)?.category ?: category

    fun resolvedUnitCost(character: SwadeCharacter? = null): Int =
        overrides?.costOverride?.coerceAtLeast(0)
            ?: resolvedCatalogGear(character)?.cost
            ?: unitCost.coerceAtLeast(0)

    fun resolvedUnitWeightKg(character: SwadeCharacter? = null): Double {
        overrides?.weightOverrideKg?.takeIf { it.isFinite() }?.coerceAtLeast(0.0)?.let { return it }
        val gear = resolvedCatalogGear(character)
        if (gear != null) {
            val packSize = if (isAmmoNormalized && gear.category == GearCategory.AMMO) {
                SwadeAmmoRules.ammoPackSize(gear.id, character)
            } else {
                1
            }
            return gear.weightKg / packSize.coerceAtLeast(1)
        }
        return unitWeightKg.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
    }

    fun resolvedParryBonus(character: SwadeCharacter? = null): Int =
        SwadeGearModifier.resolve(this, character = character).parryBonus

    fun resolvedArmorBonus(character: SwadeCharacter? = null): Int =
        SwadeGearModifier.resolve(this, character = character).armorBonus

    fun isWeapon(character: SwadeCharacter? = null): Boolean {
        val cat = resolvedCategory(character)
        return cat == GearCategory.MELEE || cat == GearCategory.RANGED
    }

    fun isShield(character: SwadeCharacter? = null): Boolean =
        resolvedCategory(character) == GearCategory.SHIELD

    fun isCombatGear(character: SwadeCharacter? = null): Boolean {
        val cat = resolvedCategory(character)
        return cat == GearCategory.MELEE || cat == GearCategory.RANGED || cat == GearCategory.SHIELD
    }

    fun isHeldInHand(): Boolean = handState != EquippedHandState.ON_BELT && quantity > 0

    fun isModifiableGear(character: SwadeCharacter? = null): Boolean {
        val cat = resolvedCategory(character)
        return cat == GearCategory.MELEE ||
            cat == GearCategory.RANGED ||
            cat == GearCategory.ARMOR ||
            cat == GearCategory.SHIELD ||
            cat == GearCategory.AMMO
    }

    fun magazineCapacity(character: SwadeCharacter? = null): Int? =
        SwadeGearModifier.resolve(this, character = character).shots

    fun effectiveLoadedAmmo(character: SwadeCharacter? = null): Int? {
        val capacity = magazineCapacity(character) ?: return null
        return (loadedAmmo ?: capacity).coerceIn(0, capacity)
    }
}

object InventoryContainers {
    const val WORN_ID = "worn"
    const val BACKPACK_ID = "backpack"
    const val WORN_NAME = "На себе"
    const val BACKPACK_NAME = "Рюкзак"
    const val BACKPACK_NAME_EN = "Backpack"
    const val BACKPACK_GEAR_ID = "swade_core:gear_backpack"

    fun hasBackpack(entries: List<InventoryEntry>): Boolean {
        return entries.any { entry ->
            entry.quantity > 0 && (
                entry.catalogGearId == BACKPACK_GEAR_ID ||
                    entry.customName.trim().equals(BACKPACK_NAME, ignoreCase = true) ||
                    entry.customName.trim().equals(BACKPACK_NAME_EN, ignoreCase = true) ||
                    entry.containerId == BACKPACK_ID
                )
        }
    }

    fun effectiveContainers(character: SwadeCharacter): List<InventoryContainer> {
        val result = mutableListOf(
            InventoryContainer(
                id = WORN_ID,
                name = WORN_NAME,
                isSystem = true,
                placement = ContainerPlacement.WORN
            )
        )
        val showBackpack = hasBackpack(character.inventoryItems) ||
            character.inventoryContainers.any { it.id == BACKPACK_ID }
        if (showBackpack) {
            result.add(
                InventoryContainer(
                    id = BACKPACK_ID,
                    name = BACKPACK_NAME,
                    isSystem = true,
                    placement = ContainerPlacement.BACKPACK
                )
            )
        }
        character.inventoryContainers
            .filter { it.id != WORN_ID && it.id != BACKPACK_ID && it.name.isNotBlank() }
            .forEach { result.add(it.copy(isSystem = false)) }
        return result
    }

    fun containerDisplayName(
        container: InventoryContainer,
        lang: AppLanguage = AppLanguageHolder.current
    ): String = when (container.id) {
        WORN_ID -> LocalizationCatalog.tr("model_container_worn", "Worn", WORN_NAME, lang)
        BACKPACK_ID -> LocalizationCatalog.tr("model_container_backpack", "Backpack", BACKPACK_NAME, lang)
        else -> container.name
    }

    fun defaultContainerFor(category: GearCategory, hasBackpack: Boolean): String {
        return when (category) {
            GearCategory.ARMOR,
            GearCategory.SHIELD,
            GearCategory.MELEE,
            GearCategory.RANGED -> WORN_ID
            GearCategory.AMMO,
            GearCategory.MISC -> if (hasBackpack) BACKPACK_ID else WORN_ID
        }
    }

    fun normalizeAmmoEntries(entries: List<InventoryEntry>): List<InventoryEntry> {
        return entries.map { entry ->
            val gear = entry.resolvedCatalogGear()
            if (gear != null && gear.category == GearCategory.AMMO && !entry.isAmmoNormalized) {
                val packSize = SwadeAmmoRules.ammoPackSize(gear.id)
                entry.copy(
                    customName = SwadeAmmoRules.ammoCleanName(gear),
                    quantity = (entry.quantity * packSize).coerceIn(1, 9999),
                    isAmmoNormalized = true
                )
            } else {
                entry
            }
        }
    }

    fun ensureFinishedState(character: SwadeCharacter): SwadeCharacter {
        val rawItems = if (character.inventoryItems.isNotEmpty()) {
            character.inventoryItems
        } else {
            migrateGearIdsToInventory(character.gearIds)
        }
        val migratedItems = normalizeAmmoEntries(rawItems)

        val initialPurse = character.purseMoney ?: run {
            val budget = SwadeCalculator.calculateBudget(character.copy(inventoryItems = emptyList(), isFinalized = false))
            (budget.startingWealth - budget.wealthSpent).coerceAtLeast(0).toLong()
        }

        val initialBennies = if (!character.isFinalized) {
            SwadeCalculator.calculateDerivedStats(character).maxBennies.toLong().coerceAtLeast(1L)
        } else {
            character.bennies.coerceIn(0L, 10L)
        }

        val syncedGearIds = syncGearIdsFromInventory(migratedItems)

        val draftFinalized = character.copy(
            isFinalized = true,
            bennies = initialBennies,
            purseMoney = initialPurse.coerceAtLeast(0L),
            inventoryItems = migratedItems,
            gearIds = syncedGearIds
        )
        return SwadeHandRules.autoEquipInitialHandsIfNeeded(draftFinalized)
    }

    fun migrateGearIdsToInventory(gearIds: List<String>): List<InventoryEntry> {
        if (gearIds.isEmpty()) return emptyList()
        val hasBackpack = gearIds.any { it == BACKPACK_GEAR_ID }
        val counts = linkedMapOf<String, Int>()
        gearIds.forEach { id ->
            counts[id] = (counts[id] ?: 0) + 1
        }
        return counts.entries.mapNotNull { (gearId, qty) ->
            val def = SwadeCatalog.gearById(gearId) ?: return@mapNotNull null
            val targetContainer = if (gearId == BACKPACK_GEAR_ID) {
                WORN_ID
            } else {
                defaultContainerFor(def.category, hasBackpack)
            }
            val isAmmo = def.category == GearCategory.AMMO
            val packSize = if (isAmmo) SwadeAmmoRules.ammoPackSize(def.id) else 1
            InventoryEntry(
                uid = "migrated_${gearId.substringAfterLast(':')}",
                catalogGearId = gearId,
                customName = if (isAmmo) SwadeAmmoRules.ammoCleanName(def) else def.nameRu,
                category = def.category,
                quantity = (qty * packSize).coerceIn(1, 9999),
                unitCost = def.cost,
                unitWeightKg = def.weightKg,
                containerId = targetContainer,
                parryBonus = def.parryBonus,
                armorBonus = def.armorBonus,
                isAmmoNormalized = isAmmo
            )
        }
    }

    fun syncGearIdsFromInventory(items: List<InventoryEntry>): List<String> {
        if (items.isEmpty()) return emptyList()
        return buildList {
            items.forEach { entry ->
                val gearId = entry.catalogGearId
                if (gearId != null && entry.quantity > 0) {
                    val packCount = if (entry.isAmmoNormalized && entry.resolvedCategory() == GearCategory.AMMO) {
                        val packSize = SwadeAmmoRules.ammoPackSize(gearId).coerceAtLeast(1)
                        ((entry.quantity + packSize - 1) / packSize).coerceIn(1, 60)
                    } else {
                        entry.quantity.coerceAtMost(60)
                    }
                    repeat(packCount) {
                        add(gearId)
                    }
                }
            }
        }
    }
}
