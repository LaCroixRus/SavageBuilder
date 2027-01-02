package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import java.util.UUID

enum class ShotgunAmmoType(
    val id: String,
    val gearId: String,
    val shortLabelRu: String,
    val shortLabelEn: String
) {
    BUCKSHOT("buckshot", SwadeShotgunRules.BUCKSHOT_GEAR_ID, "Картечь", "Buckshot"),
    SLUGS("slugs", SwadeShotgunRules.SLUG_GEAR_ID, "Пули", "Slugs");

    fun shortLabel(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_shotgun_ammo_${id}_short", shortLabelEn, shortLabelRu, lang)

    fun opposite(): ShotgunAmmoType = when (this) {
        BUCKSHOT -> SLUGS
        SLUGS -> BUCKSHOT
    }

    companion object {
        fun fromGearId(gearId: String?): ShotgunAmmoType = when (gearId) {
            SwadeShotgunRules.SLUG_GEAR_ID -> SLUGS
            else -> BUCKSHOT
        }
    }
}

object SwadeShotgunRules {

    const val BUCKSHOT_GEAR_ID = "swade_core:gear_shotgun_buckshot"
    const val SLUG_GEAR_ID = "swade_core:gear_shotgun_slugs"
    const val SHOT_POWDER_GEAR_ID = "swade_core:gear_shot_powder"
    const val BLUNDERBUSS_GEAR_ID = "swade_core:gear_blunderbuss"
    const val DOUBLE_BARREL_BONUS_DAMAGE = 4

    val SHOTGUN_AMMO_IDS: Set<String> = setOf(BUCKSHOT_GEAR_ID, SLUG_GEAR_ID)

    val FIXED_BUCKSHOT_GEAR_IDS: Set<String> = setOf(
        BLUNDERBUSS_GEAR_ID
    )

    val DOUBLE_BARREL_GEAR_IDS: Set<String> = setOf(
        "swade_core:gear_double_barrel_shotgun",
        "swade_core:gear_sawed_off_shotgun"
    )

    private val BUCKSHOT_RANGES = listOf(
        CombatRangeBand.SHORT,
        CombatRangeBand.MEDIUM,
        CombatRangeBand.LONG
    )

    private val SLUG_RANGES = listOf(
        CombatRangeBand.SHORT,
        CombatRangeBand.MEDIUM,
        CombatRangeBand.LONG,
        CombatRangeBand.EXTREME
    )

    sealed class SwitchAmmoOutcome {
        data object NotShotgun : SwitchAmmoOutcome()
        data class Success(
            val updatedCharacter: SwadeCharacter,
            val message: String,
            val newAmmoType: ShotgunAmmoType,
            val returnedRounds: Int
        ) : SwitchAmmoOutcome()
    }

    fun isFixedBuckshotShotgun(catalogGearId: String?): Boolean =
        catalogGearId in FIXED_BUCKSHOT_GEAR_IDS

    fun isFixedBuckshotShotgun(entry: InventoryEntry): Boolean =
        isFixedBuckshotShotgun(entry.catalogGearId)

    fun isShotgunGearId(catalogGearId: String?, character: SwadeCharacter? = null): Boolean {
        if (catalogGearId.isNullOrBlank()) return false
        if (catalogGearId in FIXED_BUCKSHOT_GEAR_IDS) return true
        val def = if (character != null) SwadeCatalog.resolveGear(character, catalogGearId)
        else SwadeCatalog.gearById(catalogGearId)
        val ammoIds = def?.ammoGearIds.orEmpty()
        return BUCKSHOT_GEAR_ID in ammoIds && SLUG_GEAR_ID in ammoIds
    }

    fun isShotgun(entry: InventoryEntry): Boolean = isShotgunGearId(entry.catalogGearId)

    fun canSwitchAmmoType(entry: InventoryEntry): Boolean =
        isShotgun(entry) && !isFixedBuckshotShotgun(entry)

    fun isDoubleBarrel(entry: InventoryEntry): Boolean =
        entry.catalogGearId in DOUBLE_BARREL_GEAR_IDS

    fun canFireDoubleBarrel(entry: InventoryEntry): Boolean =
        isDoubleBarrel(entry) && (entry.effectiveLoadedAmmo() ?: 0) >= 2

    fun usesShotgunBallistics(entry: InventoryEntry): Boolean =
        isShotgun(entry) || effectiveProfileMode(entry) != ShotgunProfileMode.WEAPON_DEFAULT

    fun effectiveProfileMode(entry: InventoryEntry): ShotgunProfileMode {
        if (isFixedBuckshotShotgun(entry)) return ShotgunProfileMode.BUCKSHOT
        val snapMode = entry.loadedAmmoSnapshot?.modifiers?.shotgunProfileMode
        if (snapMode != null) return snapMode
        val explicitId = entry.loadedAmmoTypeId?.takeIf { it.isNotBlank() }
        if (explicitId != null) {
            return when (explicitId) {
                SLUG_GEAR_ID -> ShotgunProfileMode.SLUGS
                BUCKSHOT_GEAR_ID, SHOT_POWDER_GEAR_ID -> ShotgunProfileMode.BUCKSHOT
                else -> SwadeAmmoVariantEngine.defaultShotgunProfileMode(explicitId)
            }
        }
        return if (isShotgun(entry)) ShotgunProfileMode.BUCKSHOT else ShotgunProfileMode.WEAPON_DEFAULT
    }

    fun effectiveAmmoType(entry: InventoryEntry): ShotgunAmmoType =
        when (effectiveProfileMode(entry)) {
            ShotgunProfileMode.SLUGS -> ShotgunAmmoType.SLUGS
            ShotgunProfileMode.BUCKSHOT, ShotgunProfileMode.WEAPON_DEFAULT -> ShotgunAmmoType.BUCKSHOT
        }

    fun effectiveAmmoGearId(entry: InventoryEntry): String =
        if (isFixedBuckshotShotgun(entry)) SHOT_POWDER_GEAR_ID
        else entry.loadedAmmoSnapshot?.catalogGearId
            ?: entry.loadedAmmoTypeId?.takeIf { it.isNotBlank() }
            ?: effectiveAmmoType(entry).gearId

    fun ammoInventoryLabel(entry: InventoryEntry, lang: AppLanguage = AppLanguageHolder.current): String =
        if (isFixedBuckshotShotgun(entry)) {
            SwadeAmmoRules.ammoShortLabel(SHOT_POWDER_GEAR_ID, lang)
        } else {
            effectiveAmmoType(entry).shortLabel(lang)
        }

    fun attackBonus(entry: InventoryEntry): Int {
        if (!usesShotgunBallistics(entry)) return 0
        return when (effectiveProfileMode(entry)) {
            ShotgunProfileMode.BUCKSHOT -> 2
            ShotgunProfileMode.SLUGS, ShotgunProfileMode.WEAPON_DEFAULT -> 0
        }
    }

    fun allowedRangeBands(entry: InventoryEntry): List<CombatRangeBand> {
        if (!usesShotgunBallistics(entry)) return CombatRangeBand.entries
        return when (effectiveProfileMode(entry)) {
            ShotgunProfileMode.BUCKSHOT -> BUCKSHOT_RANGES
            ShotgunProfileMode.SLUGS, ShotgunProfileMode.WEAPON_DEFAULT -> SLUG_RANGES
        }
    }

    fun clampRangeBand(entry: InventoryEntry, band: CombatRangeBand): CombatRangeBand {
        val allowed = allowedRangeBands(entry)
        return if (band in allowed) band else CombatRangeBand.LONG
    }

    private fun totalDieStepForShotgun(entry: InventoryEntry): Int {
        val weaponStep = entry.upgrades
            .filter { it.enabled && it.kind == GearUpgradeKind.DAMAGE_DIE_STEP }
            .sumOf { it.value }
        val ammoStep = entry.loadedAmmoSnapshot?.modifiers?.damageDieStep ?: 0
        return weaponStep + ammoStep
    }

    fun damageFormula(entry: InventoryEntry, rangeBand: CombatRangeBand): String {
        if (!usesShotgunBallistics(entry)) return entry.resolvedProfile().baseDamage.orEmpty()
        val raw = when (effectiveProfileMode(entry)) {
            ShotgunProfileMode.SLUGS -> "2d10"
            ShotgunProfileMode.BUCKSHOT -> when (rangeBand) {
                CombatRangeBand.SHORT -> "3d6"
                CombatRangeBand.MEDIUM -> "2d6"
                CombatRangeBand.LONG, CombatRangeBand.EXTREME -> "1d6"
            }
            ShotgunProfileMode.WEAPON_DEFAULT -> entry.overrides?.damageOverride?.takeIf { it.isNotBlank() }
                ?: entry.resolvedCatalogGear()?.damageRu?.takeIf { it.isNotBlank() && it != "—" }
                ?: "2d10"
        }
        val step = totalDieStepForShotgun(entry)
        return if (step != 0) SwadeAmmoStepMath.shiftDamageFormula(raw, step) ?: raw else raw
    }

    fun damageDisplaySummary(entry: InventoryEntry): String {
        if (!usesShotgunBallistics(entry)) return entry.resolvedProfile().fullDamageText.orEmpty()
        val mode = effectiveProfileMode(entry)
        val raw = when (mode) {
            ShotgunProfileMode.BUCKSHOT -> "3d6/2d6/1d6"
            ShotgunProfileMode.SLUGS -> "2d10"
            ShotgunProfileMode.WEAPON_DEFAULT -> return entry.resolvedProfile().fullDamageText.orEmpty()
        }
        val step = totalDieStepForShotgun(entry)
        val shifted = if (step != 0) SwadeAmmoStepMath.shiftDamageFormula(raw, step) ?: raw else raw
        val profile = entry.resolvedProfile()
        val ammoMods = entry.loadedAmmoSnapshot?.modifiers
        val baseFull = SwadeGearModifier.formatCombinedDamage(
            baseDamage = shifted,
            extraDice = profile.extraDamageDice,
            flatBonuses = profile.flatDamageBonuses
        ) ?: shifted
        val elemTag = if (ammoMods != null && ammoMods.flatDamage == 0) ammoMods.elementLabel() else null
        return if (elemTag != null) "$baseFull ($elemTag)" else baseFull
    }

    fun availableAmmoForActiveType(
        inventoryItems: List<InventoryEntry>,
        entry: InventoryEntry,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): Int {
        val snap = SwadeAmmoVariantEngine.resolveActiveSnapshot(entry, lang, character)
        if (snap != null) {
            return SwadeAmmoVariantEngine.availableCountForVariant(inventoryItems, snap.variantKey, lang, character)
        }
        val targetGearId = effectiveAmmoGearId(entry)
        val packSize = SwadeAmmoRules.ammoPackSize(targetGearId, character)
        return inventoryItems
            .filter { it.quantity > 0 && it.catalogGearId == targetGearId }
            .sumOf { item ->
                if (item.isAmmoNormalized) item.quantity
                else item.quantity * packSize
            }
    }

    /**
     * Unloads all remaining shells from a shotgun back into inventory under the previous
     * ammo type (merging into an existing stack or adding a new normalized entry),
     * switches the active ammo type to its opposite, and leaves the magazine at 0/N.
     */
    fun switchAmmoType(
        character: SwadeCharacter,
        entryUid: String,
        lang: AppLanguage = AppLanguageHolder.current
    ): SwitchAmmoOutcome {
        val items = character.inventoryItems
        val idx = items.indexOfFirst { it.uid == entryUid }
        if (idx < 0) return SwitchAmmoOutcome.NotShotgun
        val weapon = items[idx]
        if (!canSwitchAmmoType(weapon)) return SwitchAmmoOutcome.NotShotgun

        val oldType = effectiveAmmoType(weapon)
        val newType = oldType.opposite()
        val returned = (weapon.effectiveLoadedAmmo() ?: 0).coerceAtLeast(0)

        val updatedItems = items.toMutableList()
        updatedItems[idx] = weapon.copy(
            loadedAmmo = 0,
            loadedAmmoTypeId = newType.gearId
        )

        if (returned > 0) {
            val normalized = InventoryContainers.normalizeAmmoEntries(updatedItems).toMutableList()
            val matchIdx = normalized.indexOfFirst { it.catalogGearId == oldType.gearId && it.quantity > 0 }
            if (matchIdx >= 0) {
                val existing = normalized[matchIdx]
                normalized[matchIdx] = existing.copy(
                    quantity = (existing.quantity + returned).coerceIn(1, 9999),
                    isAmmoNormalized = true
                )
            } else {
                val ammoDef = SwadeCatalog.gearById(oldType.gearId)
                val packSize = SwadeAmmoRules.ammoPackSize(oldType.gearId).coerceAtLeast(1)
                val perRoundCost = ammoDef?.let { (it.cost + packSize - 1) / packSize } ?: 0
                val perRoundWeight = ammoDef?.let { it.weightKg / packSize.toDouble() } ?: 0.0
                normalized.add(
                    InventoryEntry(
                        uid = UUID.randomUUID().toString(),
                        catalogGearId = oldType.gearId,
                        customName = "",
                        category = GearCategory.AMMO,
                        quantity = returned.coerceIn(1, 9999),
                        unitCost = perRoundCost,
                        unitWeightKg = perRoundWeight,
                        containerId = InventoryContainers.WORN_ID,
                        isAmmoNormalized = true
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
        val oldLabel = oldType.shortLabel(lang)
        val newLabel = newType.shortLabel(lang)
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
        return SwitchAmmoOutcome.Success(
            updatedCharacter = updatedChar,
            message = msg,
            newAmmoType = newType,
            returnedRounds = returned
        )
    }

    fun doubleBarrelDamageBonus(lang: AppLanguage = AppLanguageHolder.current): FlatDamageBonusSpec =
        FlatDamageBonusSpec(
            value = DOUBLE_BARREL_BONUS_DAMAGE,
            typeLabel = null,
            sourceLabel = LocalizationCatalog.tr(
                "model_shotgun_double_barrel_label",
                "Both barrels",
                "Дуплет",
                lang
            ),
            colorHex = null
        )
}
