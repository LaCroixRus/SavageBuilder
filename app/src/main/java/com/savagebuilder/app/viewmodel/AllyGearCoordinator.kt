package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.AllyNaturalAttackType
import com.savagebuilder.app.model.AllyNaturalWeapon
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ItemCustomOverrides
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeAllyTemplates
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeHandRules
import com.savagebuilder.app.model.SwadeShotgunRules
import java.util.UUID

internal class AllyGearCoordinator(
    private val host: SheetCoordinatorHost,
    private val weaponCombat: SheetWeaponCombatCoordinator,
    private val findAlly: (String) -> SwadeAlly?,
    private val updateAlly: (String, String?, (SwadeAlly) -> SwadeAlly) -> Boolean
) {
    fun addAllyCustomNaturalWeapon(
        allyId: String,
        name: String,
        damage: String,
        notes: String = "",
        attackType: AllyNaturalAttackType = AllyNaturalAttackType.MELEE,
        damageAttribute: SwadeAttribute? = null,
        damageDieSides: Int? = null,
        damageFlatBonus: Int = 0
    ) {
        val cleanName = name.trim().take(60)
        val cleanDmg = damage.trim().take(40)
        if (cleanName.isBlank() || cleanDmg.isBlank()) return
        updateAlly(allyId, null) { ally ->
            if (ally.customNaturalWeapons.size >= SwadeAllyTemplates.MAX_CUSTOM_NATURAL_WEAPONS) {
                return@updateAlly ally
            }
            val entry = AllyNaturalWeapon(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                damage = cleanDmg,
                notes = notes.trim().take(160),
                attackType = attackType,
                damageAttribute = damageAttribute,
                damageDieSides = damageDieSides?.let(AllyNaturalWeapon::sanitizeDamageDie),
                damageFlatBonus = damageFlatBonus.coerceIn(-20, 99)
            )
            ally.copy(customNaturalWeapons = ally.customNaturalWeapons + entry)
        }
    }

    fun removeAllyCustomNaturalWeapon(allyId: String, naturalWeaponId: String) {
        updateAlly(allyId, null) { ally ->
            ally.copy(customNaturalWeapons = ally.customNaturalWeapons.filterNot { it.id == naturalWeaponId })
        }
    }

    fun applyAllyGearShopTransaction(
        allyId: String,
        changes: List<GearShopChange>,
        targetContainerId: String? = null
    ) {
        if (changes.isEmpty()) return
        val lang = AppLanguageHolder.current
        updateAlly(
            allyId,
            LocalizationCatalog.tr(
                "model_ally_msg_gear_updated",
                "Ally gear updated",
                "Снаряжение союзника обновлено",
                lang
            )
        ) { ally ->
            val validContainerIds = InventoryContainers.effectiveContainers(ally.character).mapTo(HashSet()) { it.id }
            val fallbackContainerId = targetContainerId?.takeIf { it in validContainerIds } ?: InventoryContainers.WORN_ID
            val items = InventoryContainers.normalizeAmmoEntries(ally.character.inventoryItems).toMutableList()
            for (change in changes) {
                val gear = change.gear
                val delta = change.packDelta
                if (delta == 0) continue
                val destContainer = change.targetContainerId?.takeIf { it in validContainerIds } ?: fallbackContainerId
                val isAmmo = gear.category == GearCategory.AMMO
                val packSize = if (isAmmo) SwadeAmmoRules.ammoPackSize(gear.id) else 1
                val unitsDelta = delta * packSize
                val existingIdx = items.indexOfFirst {
                    it.catalogGearId == gear.id && !it.isModified && it.containerId == destContainer
                }
                if (unitsDelta > 0) {
                    if (existingIdx >= 0) {
                        val existing = items[existingIdx]
                        items[existingIdx] = existing.copy(
                            quantity = (existing.quantity + unitsDelta).coerceAtMost(9999)
                        )
                    } else {
                        items.add(
                            InventoryEntry(
                                uid = UUID.randomUUID().toString(),
                                catalogGearId = gear.id,
                                customName = gear.name(lang),
                                category = gear.category,
                                quantity = unitsDelta.coerceIn(1, 9999),
                                unitCost = gear.cost,
                                unitWeightKg = gear.weightKg,
                                containerId = destContainer,
                                parryBonus = gear.parryBonus,
                                armorBonus = gear.armorBonus,
                                isAmmoNormalized = isAmmo
                            )
                        )
                    }
                } else {
                    val removeIdx = if (existingIdx >= 0) {
                        existingIdx
                    } else {
                        items.indexOfFirst { it.catalogGearId == gear.id && !it.isModified }
                    }
                    if (removeIdx >= 0) {
                        val existing = items[removeIdx]
                        val nextQty = existing.quantity + unitsDelta
                        if (nextQty <= 0) items.removeAt(removeIdx)
                        else items[removeIdx] = existing.copy(quantity = nextQty)
                    }
                }
            }
            val merged = SwadeHandRules.mergeMatchingBeltEntries(items)
            val synced = SwadeHandRules.autoEquipFirstWeaponIfHandsEmpty(
                SwadeHandRules.sanitizeHandLoadout(
                    ally.character.copy(
                        inventoryItems = merged,
                        gearIds = InventoryContainers.syncGearIdsFromInventory(merged)
                    )
                )
            )
            ally.copy(character = synced)
        }
    }

    fun addAllyCustomGear(
        allyId: String,
        name: String,
        category: GearCategory,
        quantity: Int = 1,
        weightKg: Double = 0.0,
        damage: String? = null,
        range: String? = null,
        ap: Int? = null,
        rof: Int? = null,
        shots: Int? = null,
        armorBonus: Int = 0,
        parryBonus: Int = 0,
        notes: String = ""
    ) {
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) return
        val ov = ItemCustomOverrides(
            damageOverride = damage?.trim()?.takeIf { it.isNotBlank() },
            rangeOverride = range?.trim()?.takeIf { it.isNotBlank() },
            apOverride = ap,
            rofOverride = rof,
            shotsOverride = shots,
            customNotes = notes.trim().takeIf { it.isNotBlank() }
        ).takeIf { !it.isEmpty }
        updateAlly(allyId, null) { ally ->
            val newEntry = InventoryEntry(
                uid = UUID.randomUUID().toString(),
                catalogGearId = null,
                customName = cleanName,
                category = category,
                quantity = quantity.coerceIn(1, 999),
                unitCost = 0,
                unitWeightKg = weightKg.coerceAtLeast(0.0),
                containerId = InventoryContainers.WORN_ID,
                parryBonus = parryBonus,
                armorBonus = armorBonus,
                overrides = ov
            )
            val nextItems = ally.character.inventoryItems + newEntry
            val synced = SwadeHandRules.autoEquipFirstWeaponIfHandsEmpty(
                SwadeHandRules.sanitizeHandLoadout(
                    ally.character.copy(
                        inventoryItems = nextItems,
                        gearIds = InventoryContainers.syncGearIdsFromInventory(nextItems)
                    )
                )
            )
            ally.copy(character = synced)
        }
    }

    fun equipAllyItemToHand(allyId: String, uid: String, hand: EquippedHandState? = null) {
        val lang = AppLanguageHolder.current
        if (hand == EquippedHandState.ON_BELT) {
            stowAllyItemToBelt(allyId, uid)
            return
        }
        val ally = findAlly(allyId) ?: return
        val (updatedChar, err) = SwadeHandRules.equipItemToHand(
            character = ally.character,
            entryUid = uid,
            requestedHand = hand,
            lang = lang
        )
        if (err != null) {
            host.emitError(err)
            return
        }
        updateAlly(allyId, null) { it.copy(character = updatedChar) }
    }

    fun stowAllyItemToBelt(allyId: String, uid: String) {
        updateAlly(allyId, null) { ally ->
            ally.copy(character = SwadeHandRules.stowItemToBelt(ally.character, uid))
        }
    }

    fun removeAllyItem(allyId: String, uid: String) {
        val lang = AppLanguageHolder.current
        updateAlly(allyId, null) { ally ->
            val filtered = ally.character.inventoryItems.filterNot { it.uid == uid }
            val nextItems = com.savagebuilder.app.model.SwadeAmmoVariantEngine.reconcileAllWeaponsAfterInventoryChange(
                items = filtered,
                lang = lang,
                character = ally.character
            )
            val synced = SwadeHandRules.autoEquipFirstWeaponIfHandsEmpty(
                SwadeHandRules.sanitizeHandLoadout(
                    ally.character.copy(
                        inventoryItems = nextItems,
                        gearIds = InventoryContainers.syncGearIdsFromInventory(nextItems)
                    )
                )
            )
            ally.copy(character = synced)
        }
    }

    fun reloadAllyWeapon(allyId: String, entry: InventoryEntry) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        when (val outcome = weaponCombat.reloadWeaponOnCharacter(ally.character, entry, lang)) {
            is SheetWeaponCombatCoordinator.ReloadOutcome.NotFound -> return
            is SheetWeaponCombatCoordinator.ReloadOutcome.Info -> host.emitMessage(outcome.message)
            is SheetWeaponCombatCoordinator.ReloadOutcome.Error -> host.emitError(outcome.message)
            is SheetWeaponCombatCoordinator.ReloadOutcome.Success -> {
                weaponCombat.clearLastFiredAmmo(allyId, entry.uid)
                updateAlly(allyId, outcome.message) {
                    it.copy(character = outcome.updatedCharacter)
                }
            }
        }
    }

    fun switchAllyShotgunAmmo(allyId: String, entry: InventoryEntry) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        when (val outcome = SwadeShotgunRules.switchAmmoType(ally.character, entry.uid, lang)) {
            is SwadeShotgunRules.SwitchAmmoOutcome.NotShotgun -> return
            is SwadeShotgunRules.SwitchAmmoOutcome.Success -> {
                weaponCombat.clearLastAttackRange(allyId, entry.uid)
                weaponCombat.clearLastFiredAmmo(allyId, entry.uid)
                updateAlly(allyId, outcome.message) {
                    it.copy(character = outcome.updatedCharacter)
                }
            }
        }
    }

    fun switchAllyWeaponAmmoVariant(
        allyId: String,
        entry: InventoryEntry,
        targetVariant: com.savagebuilder.app.model.AmmoVariantOption
    ) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        when (val outcome = com.savagebuilder.app.model.SwadeAmmoVariantEngine.switchWeaponAmmoVariant(ally.character, entry.uid, targetVariant, lang)) {
            is com.savagebuilder.app.model.UniversalAmmoSwitchOutcome.NotEligible,
            is com.savagebuilder.app.model.UniversalAmmoSwitchOutcome.AlreadySelected -> return
            is com.savagebuilder.app.model.UniversalAmmoSwitchOutcome.Success -> {
                weaponCombat.clearLastAttackRange(allyId, entry.uid)
                weaponCombat.clearLastFiredAmmo(allyId, entry.uid)
                updateAlly(allyId, outcome.message) {
                    it.copy(character = outcome.updatedCharacter)
                }
            }
        }
    }
}
