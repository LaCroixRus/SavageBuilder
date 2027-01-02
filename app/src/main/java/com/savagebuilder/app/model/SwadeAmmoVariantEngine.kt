package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import java.util.UUID

/**
 * Represents a grouped, selectable ammo variant currently present in character inventory
 * (identical catalog ID + display name + effective modifiers are merged across containers).
 */
data class AmmoVariantOption(
    val snapshot: LoadedAmmoSnapshot,
    val availableCount: Int,
    val isDefaultCatalog: Boolean
) {
    val variantKey: String get() = snapshot.variantKey
    val catalogGearId: String get() = snapshot.catalogGearId
    val displayName: String get() = snapshot.displayName
    val modifiers: AmmoModifiers get() = snapshot.modifiers
}

sealed class UniversalAmmoSwitchOutcome {
    data object NotEligible : UniversalAmmoSwitchOutcome()
    data object AlreadySelected : UniversalAmmoSwitchOutcome()
    data class Success(
        val updatedCharacter: SwadeCharacter,
        val message: String,
        val newSnapshot: LoadedAmmoSnapshot,
        val returnedRounds: Int
    ) : UniversalAmmoSwitchOutcome()
}

data class AmmoDeductionResult(
    val updatedItems: List<InventoryEntry>,
    val loadedCount: Int,
    val sourceLabels: List<String>
)

/**
 * Universal hybrid ammo variant engine for all ranged weapons (including shotguns):
 * - Combines catalog/module `ammoModifiers` with per-stack inventory edits (`overrides` / `upgrades`).
 * - Groups identical variants across containers by `variantKey`.
 * - Matches reload/deduction/return strictly by `variantKey` so modified ammo never mixes with standard ammo.
 * - Keeps already-loaded rounds intact while `mag > 0`, and auto-switches when `mag == 0 && reserve == 0`.
 */
object SwadeAmmoVariantEngine {

    fun compatibleAmmoIds(
        weapon: InventoryEntry,
        character: SwadeCharacter? = null
    ): List<String> {
        val overrideIds = weapon.overrides?.ammoGearIdsOverride
        if (overrideIds != null) {
            return overrideIds.filter { it.isNotBlank() }.distinct()
        }
        val catalogId = weapon.catalogGearId ?: return emptyList()
        val def = if (character != null) SwadeCatalog.resolveGear(character, catalogId)
        else SwadeCatalog.gearById(catalogId)
        return def?.ammoGearIds.orEmpty().filter { it.isNotBlank() }.distinct()
    }

    fun defaultCatalogAmmoId(
        weapon: InventoryEntry,
        character: SwadeCharacter? = null
    ): String? {
        if (SwadeShotgunRules.isFixedBuckshotShotgun(weapon)) {
            return SwadeShotgunRules.SHOT_POWDER_GEAR_ID
        }
        return compatibleAmmoIds(weapon, character).firstOrNull()
    }

    fun defaultShotgunProfileMode(
        catalogGearId: String?,
        catalogGear: SwadeGearDef? = null
    ): ShotgunProfileMode {
        val fromCatalog = catalogGear?.ammoModifiers?.shotgunProfileMode
        if (fromCatalog != null && fromCatalog != ShotgunProfileMode.WEAPON_DEFAULT) {
            return fromCatalog
        }
        return when (catalogGearId) {
            SwadeShotgunRules.BUCKSHOT_GEAR_ID,
            SwadeShotgunRules.SHOT_POWDER_GEAR_ID -> ShotgunProfileMode.BUCKSHOT
            SwadeShotgunRules.SLUG_GEAR_ID -> ShotgunProfileMode.SLUGS
            else -> ShotgunProfileMode.WEAPON_DEFAULT
        }
    }

    fun catalogBaseModifiers(
        catalogGearId: String?,
        character: SwadeCharacter? = null
    ): AmmoModifiers {
        if (catalogGearId.isNullOrBlank()) return AmmoModifiers()
        val def = if (character != null) SwadeCatalog.resolveGear(character, catalogGearId)
        else SwadeCatalog.gearById(catalogGearId)
        val base = def?.ammoModifiers ?: AmmoModifiers()
        val resolvedSg = if (base.shotgunProfileMode != ShotgunProfileMode.WEAPON_DEFAULT) {
            base.shotgunProfileMode
        } else {
            defaultShotgunProfileMode(catalogGearId, def)
        }
        return if (resolvedSg == base.shotgunProfileMode) base else base.copy(shotgunProfileMode = resolvedSg)
    }

    fun effectiveModifiersForAmmoEntry(
        entry: InventoryEntry,
        character: SwadeCharacter? = null
    ): AmmoModifiers {
        val base = catalogBaseModifiers(entry.catalogGearId, character)
        val activeUpgrades = entry.upgrades.filter { it.enabled }
        if (activeUpgrades.isEmpty()) return base

        var apDelta = 0
        var dmgDelta = 0
        var stepDelta = 0
        var atkDelta = 0
        var elemType = base.damageType
        var customElem = base.customDamageType

        activeUpgrades.forEach { up ->
            when (up.kind) {
                GearUpgradeKind.AP_BONUS -> apDelta += up.value
                GearUpgradeKind.FLAT_DAMAGE -> dmgDelta += up.value
                GearUpgradeKind.DAMAGE_DIE_STEP -> stepDelta += up.value
                GearUpgradeKind.ATTACK_BONUS -> atkDelta += up.value
                else -> Unit
            }
            if (up.damageType != DamageElementType.NONE) {
                elemType = up.damageType
                customElem = up.customDamageType.trim().take(32)
            }
        }

        return AmmoModifiers(
            apBonus = (base.apBonus + apDelta).coerceIn(-20, 20),
            flatDamage = (base.flatDamage + dmgDelta).coerceIn(-20, 20),
            damageDieStep = (base.damageDieStep + stepDelta).coerceIn(-6, 6),
            attackBonus = (base.attackBonus + atkDelta).coerceIn(-12, 12),
            damageType = elemType,
            customDamageType = customElem,
            shotgunProfileMode = base.shotgunProfileMode
        )
    }

    fun defaultDisplayNameForCatalogAmmo(
        catalogGearId: String,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): String = when (catalogGearId) {
        SwadeShotgunRules.BUCKSHOT_GEAR_ID -> ShotgunAmmoType.BUCKSHOT.shortLabel(lang)
        SwadeShotgunRules.SLUG_GEAR_ID -> ShotgunAmmoType.SLUGS.shortLabel(lang)
        else -> SwadeAmmoRules.ammoShortLabel(catalogGearId, lang, character)
    }

    fun displayNameForAmmoEntry(
        entry: InventoryEntry,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): String {
        val overrideName = entry.overrides?.displayNameOverride?.trim()?.takeIf { it.isNotBlank() }
        if (overrideName != null) return overrideName
        val gid = entry.catalogGearId
        if (!gid.isNullOrBlank()) return defaultDisplayNameForCatalogAmmo(gid, lang, character)
        return entry.customName.ifBlank {
            LocalizationCatalog.tr("model_gear_default_item", "Ammo", "Патроны", lang)
        }
    }

    fun variantKeyFor(
        catalogGearId: String,
        displayName: String,
        modifiers: AmmoModifiers
    ): String = "$catalogGearId|${displayName.trim().lowercase()}|${modifiers.fingerprint()}"

    fun snapshotForAmmoEntry(
        entry: InventoryEntry,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): LoadedAmmoSnapshot? {
        val gid = entry.catalogGearId?.takeIf { it.isNotBlank() } ?: return null
        val displayName = displayNameForAmmoEntry(entry, lang, character)
        val mods = effectiveModifiersForAmmoEntry(entry, character)
        return LoadedAmmoSnapshot(
            catalogGearId = gid,
            variantKey = variantKeyFor(gid, displayName, mods),
            displayName = displayName,
            modifiers = mods
        )
    }

    fun defaultSnapshotForCatalogId(
        catalogGearId: String,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): LoadedAmmoSnapshot {
        val displayName = defaultDisplayNameForCatalogAmmo(catalogGearId, lang, character)
        val mods = catalogBaseModifiers(catalogGearId, character)
        return LoadedAmmoSnapshot(
            catalogGearId = catalogGearId,
            variantKey = variantKeyFor(catalogGearId, displayName, mods),
            displayName = displayName,
            modifiers = mods
        )
    }

    fun resolveActiveSnapshot(
        weapon: InventoryEntry,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): LoadedAmmoSnapshot? {
        if (SwadeShotgunRules.isFixedBuckshotShotgun(weapon)) {
            return defaultSnapshotForCatalogId(SwadeShotgunRules.SHOT_POWDER_GEAR_ID, lang, character)
        }
        weapon.loadedAmmoSnapshot?.let { return it }
        val explicitId = weapon.loadedAmmoTypeId?.takeIf { it.isNotBlank() }
        if (explicitId != null) {
            return defaultSnapshotForCatalogId(explicitId, lang, character)
        }
        val defaultId = defaultCatalogAmmoId(weapon, character) ?: return null
        return defaultSnapshotForCatalogId(defaultId, lang, character)
    }

    fun availableVariantsForWeapon(
        inventoryItems: List<InventoryEntry>,
        weapon: InventoryEntry,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): List<AmmoVariantOption> {
        val compatIds = if (SwadeShotgunRules.isFixedBuckshotShotgun(weapon)) {
            listOf(SwadeShotgunRules.SHOT_POWDER_GEAR_ID)
        } else {
            compatibleAmmoIds(weapon, character)
        }
        if (compatIds.isEmpty()) return emptyList()
        val compatSet = compatIds.toSet()
        val defaultId = compatIds.first()

        val grouped = linkedMapOf<String, Pair<LoadedAmmoSnapshot, Int>>()
        inventoryItems.forEach { entry ->
            if (entry.quantity <= 0) return@forEach
            val gid = entry.catalogGearId ?: return@forEach
            if (gid !in compatSet) return@forEach
            val snap = snapshotForAmmoEntry(entry, lang, character) ?: return@forEach
            val rounds = if (entry.isAmmoNormalized) entry.quantity
            else entry.quantity * SwadeAmmoRules.ammoPackSize(gid, character)
            if (rounds <= 0) return@forEach
            val existing = grouped[snap.variantKey]
            grouped[snap.variantKey] = if (existing == null) {
                snap to rounds
            } else {
                existing.first to (existing.second + rounds)
            }
        }

        return grouped.values
            .map { (snap, count) ->
                val baseMods = catalogBaseModifiers(snap.catalogGearId, character)
                val isDefault = snap.catalogGearId == defaultId &&
                    snap.modifiers.fingerprint() == baseMods.fingerprint() &&
                    snap.displayName.equals(defaultDisplayNameForCatalogAmmo(defaultId, lang, character), ignoreCase = true)
                AmmoVariantOption(
                    snapshot = snap,
                    availableCount = count,
                    isDefaultCatalog = isDefault
                )
            }
            .sortedWith(
                compareByDescending<AmmoVariantOption> { it.isDefaultCatalog }
                    .thenBy { compatIds.indexOf(it.catalogGearId).let { idx -> if (idx >= 0) idx else Int.MAX_VALUE } }
                    .thenBy { it.displayName.lowercase() }
            )
    }

    fun availableCountForVariant(
        inventoryItems: List<InventoryEntry>,
        variantKey: String,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): Int = inventoryItems.sumOf { entry ->
        if (entry.quantity <= 0) return@sumOf 0
        val snap = snapshotForAmmoEntry(entry, lang, character) ?: return@sumOf 0
        if (snap.variantKey != variantKey) return@sumOf 0
        if (entry.isAmmoNormalized) entry.quantity
        else entry.quantity * SwadeAmmoRules.ammoPackSize(entry.catalogGearId, character)
    }

    fun isModifiedVariant(
        snapshot: LoadedAmmoSnapshot?,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): Boolean {
        if (snapshot == null) return false
        val baseMods = catalogBaseModifiers(snapshot.catalogGearId, character)
        if (snapshot.modifiers.fingerprint() != baseMods.fingerprint()) return true
        val baseName = defaultDisplayNameForCatalogAmmo(snapshot.catalogGearId, lang, character)
        return !snapshot.displayName.equals(baseName, ignoreCase = true)
    }

    /**
     * Keeps loaded rounds intact while `mag > 0`.
     * When `mag == 0 && reserve == 0` for the selected variant, switches to the next available
     * compatible variant in inventory, or resets to the weapon's standard default ammo if none exist.
     */
    fun reconcileEmptyMagAmmoSelection(
        weapon: InventoryEntry,
        inventoryItems: List<InventoryEntry>,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): InventoryEntry {
        if (weapon.category != GearCategory.RANGED && weapon.resolvedCatalogGear(character)?.category != GearCategory.RANGED) {
            return weapon
        }
        if (SwadeShotgunRules.isFixedBuckshotShotgun(weapon)) return weapon
        val compatIds = compatibleAmmoIds(weapon, character)
        if (compatIds.isEmpty()) return weapon
        val mag = weapon.effectiveLoadedAmmo() ?: return weapon
        if (mag > 0) return weapon

        val variants = availableVariantsForWeapon(inventoryItems, weapon, lang, character)
        val activeSnap = resolveActiveSnapshot(weapon, lang, character)
        if (activeSnap != null && variants.any { it.variantKey == activeSnap.variantKey }) {
            return weapon
        }

        val fallbackVariant = variants.firstOrNull()
        return if (fallbackVariant != null) {
            if (weapon.loadedAmmoTypeId == fallbackVariant.catalogGearId &&
                weapon.loadedAmmoSnapshot == fallbackVariant.snapshot
            ) {
                weapon
            } else {
                weapon.copy(
                    loadedAmmoTypeId = fallbackVariant.catalogGearId,
                    loadedAmmoSnapshot = fallbackVariant.snapshot
                )
            }
        } else {
            val defaultId = compatIds.first()
            val defaultSnap = defaultSnapshotForCatalogId(defaultId, lang, character)
            val needsClearSnapshot = weapon.loadedAmmoSnapshot != null && weapon.loadedAmmoSnapshot != defaultSnap
            val needsResetId = weapon.loadedAmmoTypeId != defaultId
            if (!needsClearSnapshot && !needsResetId) {
                weapon
            } else {
                weapon.copy(
                    loadedAmmoTypeId = defaultId,
                    loadedAmmoSnapshot = null
                )
            }
        }
    }

    fun reconcileAllWeaponsAfterInventoryChange(
        items: List<InventoryEntry>,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): List<InventoryEntry> {
        var changed = false
        val updated = items.map { entry ->
            val next = reconcileEmptyMagAmmoSelection(entry, items, lang, character)
            if (next !== entry && next != entry) {
                changed = true
                next
            } else entry
        }
        return if (changed) updated else items
    }

    /**
     * Switches a ranged weapon to the requested ammo variant:
     * - Unloads remaining rounds strictly into a stack with the same `variantKey`
     *   (creating a normalized stack preserving custom name/modifiers if needed).
     * - Leaves magazine at `0/N` ready for reloading with the new variant.
     */
    fun switchWeaponAmmoVariant(
        character: SwadeCharacter,
        weaponUid: String,
        targetVariant: AmmoVariantOption,
        lang: AppLanguage = AppLanguageHolder.current
    ): UniversalAmmoSwitchOutcome {
        val items = character.inventoryItems
        val idx = items.indexOfFirst { it.uid == weaponUid }
        if (idx < 0) return UniversalAmmoSwitchOutcome.NotEligible
        val weapon = items[idx]
        if (SwadeShotgunRules.isFixedBuckshotShotgun(weapon)) return UniversalAmmoSwitchOutcome.NotEligible
        val compatIds = compatibleAmmoIds(weapon, character)
        if (targetVariant.catalogGearId !in compatIds) return UniversalAmmoSwitchOutcome.NotEligible

        val oldSnap = resolveActiveSnapshot(weapon, lang, character)
        if (oldSnap != null && oldSnap.variantKey == targetVariant.variantKey) {
            return UniversalAmmoSwitchOutcome.AlreadySelected
        }

        val returned = (weapon.effectiveLoadedAmmo() ?: 0).coerceAtLeast(0)
        val updatedItems = items.toMutableList()
        updatedItems[idx] = weapon.copy(
            loadedAmmo = 0,
            loadedAmmoTypeId = targetVariant.catalogGearId,
            loadedAmmoSnapshot = targetVariant.snapshot
        )

        if (returned > 0 && oldSnap != null) {
            val normalized = InventoryContainers.normalizeAmmoEntries(updatedItems).toMutableList()
            val matchIdx = normalized.indexOfFirst { entry ->
                entry.quantity > 0 &&
                    snapshotForAmmoEntry(entry, lang, character)?.variantKey == oldSnap.variantKey
            }
            if (matchIdx >= 0) {
                val existing = normalized[matchIdx]
                normalized[matchIdx] = existing.copy(
                    quantity = (existing.quantity + returned).coerceIn(1, 9999),
                    isAmmoNormalized = true
                )
            } else {
                normalized.add(
                    createNormalizedReturnStack(
                        snapshot = oldSnap,
                        quantity = returned,
                        lang = lang,
                        character = character
                    )
                )
            }
            updatedItems.clear()
            updatedItems.addAll(normalized)
        }

        val updatedChar = character.copy(
            inventoryItems = updatedItems,
            gearIds = InventoryContainers.syncGearIdsFromInventory(updatedItems)
        )
        val weaponName = weapon.displayName(lang)
        val oldLabel = oldSnap?.displayName ?: "—"
        val newLabel = targetVariant.displayName
        val msg = if (returned > 0) {
            LocalizationCatalog.tr(
                "model_shotgun_switched_returned",
                "%1\$s unloaded (%2\$d %3\$s returned). Ammo: %4\$s",
                "%1\$s разряжен (возвращено %2\$d: %3\$s). Патроны: %4\$s",
                lang,
                weaponName,
                returned,
                oldLabel,
                newLabel
            )
        } else {
            LocalizationCatalog.tr(
                "model_shotgun_switched_empty",
                "%1\$s ammo switched to: %2\$s",
                "%1\$s: выбран тип патронов — %2\$s",
                lang,
                weaponName,
                newLabel
            )
        }
        return UniversalAmmoSwitchOutcome.Success(
            updatedCharacter = updatedChar,
            message = msg,
            newSnapshot = targetVariant.snapshot,
            returnedRounds = returned
        )
    }

    /**
     * Deducts up to [needed] rounds strictly matching [targetVariantKey] across containers
     * using the 4-tier priority: worn/belt -> equipped bag/backpack -> other carried -> storage.
     */
    fun deductAmmoVariantRounds(
        items: List<InventoryEntry>,
        containers: List<InventoryContainer>,
        targetVariantKey: String,
        needed: Int,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): AmmoDeductionResult {
        if (needed <= 0) return AmmoDeductionResult(items, 0, emptyList())
        val containerMap = containers.associateBy { it.id }

        fun priorityTier(entry: InventoryEntry): Int {
            val container = containerMap[entry.containerId]
            return when {
                entry.containerId == InventoryContainers.WORN_ID -> 0
                container?.placement == ContainerPlacement.WORN -> 1
                entry.containerId == InventoryContainers.BACKPACK_ID -> 2
                else -> 3
            }
        }

        val working = items.toMutableList()
        val eligibleIndices = working.indices
            .filter { idx ->
                val e = working[idx]
                e.quantity > 0 && snapshotForAmmoEntry(e, lang, character)?.variantKey == targetVariantKey
            }
            .sortedBy { priorityTier(working[it]) }

        var remaining = needed
        var loaded = 0
        val takenSources = linkedMapOf<String, Int>()

        for (idx in eligibleIndices) {
            if (remaining <= 0) break
            val entry = working[idx]
            val available = if (entry.isAmmoNormalized) entry.quantity
            else entry.quantity * SwadeAmmoRules.ammoPackSize(entry.catalogGearId, character)
            if (available <= 0) continue

            val take = minOf(remaining, available)
            val newQty = available - take
            val srcName = containerMap[entry.containerId]?.name ?: entry.containerId
            takenSources[srcName] = (takenSources[srcName] ?: 0) + take

            working[idx] = entry.copy(
                quantity = newQty,
                isAmmoNormalized = true
            )
            remaining -= take
            loaded += take
        }

        val cleaned = working.filter { it.quantity > 0 }
        val labels = takenSources.map { (name, count) -> "$name: $count" }
        return AmmoDeductionResult(cleaned, loaded, labels)
    }

    private fun createNormalizedReturnStack(
        snapshot: LoadedAmmoSnapshot,
        quantity: Int,
        lang: AppLanguage,
        character: SwadeCharacter
    ): InventoryEntry {
        val ammoDef = SwadeCatalog.resolveGear(character, snapshot.catalogGearId)
        val packSize = SwadeAmmoRules.ammoPackSize(snapshot.catalogGearId, character).coerceAtLeast(1)
        val perRoundCost = ammoDef?.let { (it.cost + packSize - 1) / packSize } ?: 0
        val perRoundWeight = ammoDef?.let { it.weightKg / packSize.toDouble() } ?: 0.0

        val baseName = defaultDisplayNameForCatalogAmmo(snapshot.catalogGearId, lang, character)
        val customNameOverride = snapshot.displayName.takeIf {
            it.isNotBlank() && !it.equals(baseName, ignoreCase = true)
        }
        val baseMods = catalogBaseModifiers(snapshot.catalogGearId, character)
        val deltaUpgrades = buildDeltaUpgrades(baseMods, snapshot.modifiers)
        val overrides = customNameOverride?.let { ItemCustomOverrides(displayNameOverride = it) }

        return InventoryEntry(
            uid = UUID.randomUUID().toString(),
            catalogGearId = snapshot.catalogGearId,
            customName = if (ammoDef != null) SwadeAmmoRules.ammoCleanName(ammoDef, lang) else snapshot.displayName,
            category = GearCategory.AMMO,
            quantity = quantity.coerceIn(1, 9999),
            unitCost = perRoundCost,
            unitWeightKg = perRoundWeight,
            containerId = InventoryContainers.WORN_ID,
            isAmmoNormalized = true,
            overrides = overrides,
            upgrades = deltaUpgrades
        )
    }

    private fun buildDeltaUpgrades(
        base: AmmoModifiers,
        target: AmmoModifiers
    ): List<GearUpgradeModifier> {
        val list = mutableListOf<GearUpgradeModifier>()
        val elemChanged = target.damageType != base.damageType ||
            target.customDamageType.trim() != base.customDamageType.trim()

        val apDiff = target.apBonus - base.apBonus
        val dmgDiff = target.flatDamage - base.flatDamage
        val stepDiff = target.damageDieStep - base.damageDieStep
        val atkDiff = target.attackBonus - base.attackBonus

        var elemAttached = false
        if (dmgDiff != 0) {
            list += GearUpgradeModifier(
                kind = GearUpgradeKind.FLAT_DAMAGE,
                value = dmgDiff,
                damageType = if (elemChanged) target.damageType else DamageElementType.NONE,
                customDamageType = if (elemChanged) target.customDamageType else ""
            )
            if (elemChanged) elemAttached = true
        }
        if (apDiff != 0) {
            list += GearUpgradeModifier(kind = GearUpgradeKind.AP_BONUS, value = apDiff)
        }
        if (stepDiff != 0) {
            list += GearUpgradeModifier(kind = GearUpgradeKind.DAMAGE_DIE_STEP, value = stepDiff)
        }
        if (atkDiff != 0) {
            list += GearUpgradeModifier(kind = GearUpgradeKind.ATTACK_BONUS, value = atkDiff)
        }
        if (elemChanged && !elemAttached) {
            list += GearUpgradeModifier(
                kind = GearUpgradeKind.FLAT_DAMAGE,
                value = 0,
                damageType = target.damageType,
                customDamageType = target.customDamageType
            )
        }
        return list
    }
}
