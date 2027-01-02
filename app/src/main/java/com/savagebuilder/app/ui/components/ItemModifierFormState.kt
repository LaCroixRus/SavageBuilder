package com.savagebuilder.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.model.AmmoPresetDef
import com.savagebuilder.app.model.ArmorBodyZone
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearUpgradeModifier
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ItemCustomOverrides
import com.savagebuilder.app.model.SwadeAmmoPresets
import com.savagebuilder.app.model.SwadeArmorZones
import com.savagebuilder.app.model.SwadeGearConstructorEngine
import com.savagebuilder.app.model.SwadeGearDef
import com.savagebuilder.app.model.WeaponAttackSkillOverride
import kotlin.math.abs

@Stable
internal class ItemModifierFormState(
    entry: InventoryEntry,
    catalogGear: SwadeGearDef?,
    origDisplayName: String,
    lang: AppLanguage
) {
    var selectedTab by mutableIntStateOf(0)
    var splitSingleFromStack by mutableStateOf(entry.quantity > 1 && entry.category != GearCategory.AMMO)
    var nameInput by mutableStateOf(entry.overrides?.displayNameOverride ?: origDisplayName)
    var notesInput by mutableStateOf(entry.overrides?.customNotes.orEmpty())
    var damageInput by mutableStateOf(entry.overrides?.damageOverride ?: catalogGear?.damage(lang).orEmpty())
    var rangeInput by mutableStateOf(entry.overrides?.rangeOverride ?: catalogGear?.range(lang).orEmpty())
    var apInput by mutableStateOf((entry.overrides?.apOverride ?: catalogGear?.ap)?.takeIf { it > 0 }?.toString().orEmpty())
    var rofInput by mutableStateOf((entry.overrides?.rofOverride ?: catalogGear?.rof)?.takeIf { it > 0 }?.toString().orEmpty())
    var shotsInput by mutableStateOf((entry.overrides?.shotsOverride ?: catalogGear?.shots)?.takeIf { it > 0 }?.toString().orEmpty())
    var minStrSelected by mutableStateOf(entry.overrides?.minStrOverride ?: catalogGear?.minStr)
    var handednessSelected by mutableStateOf(entry.overrides?.handednessOverride ?: catalogGear?.handedness)
    var attackSkillSelected by mutableStateOf(entry.overrides?.attackSkillOverride ?: WeaponAttackSkillOverride.AUTO)
    var isTrademarkWeaponSelected by mutableStateOf(entry.overrides?.isTrademarkWeapon == true)
    var armorInput by mutableStateOf((entry.overrides?.armorOverride ?: catalogGear?.armorBonus ?: entry.armorBonus).toString())
    var parryInput by mutableStateOf((entry.overrides?.parryOverride ?: catalogGear?.parryBonus ?: entry.parryBonus).toString())
    var coverageZones by mutableStateOf(
        SwadeArmorZones.parseCoverageZones(
            entry.overrides?.coverageOverrideRu
                ?: entry.overrides?.coverageOverrideEn
                ?: catalogGear?.coverage(lang)
        )
    )
    var ammoGearIdsOverride by mutableStateOf(entry.overrides?.ammoGearIdsOverride)
    var costInput by mutableStateOf(entry.resolvedUnitCost().toString())
    var weightInput by mutableStateOf(formatInventoryWeight(entry.resolvedUnitWeightKg()))
    var upgrades by mutableStateOf(entry.upgrades)
    var selectedAmmoPresetId by mutableStateOf(SwadeAmmoPresets.detectPresetId(entry.upgrades))
    var editingUpgrade by mutableStateOf<Pair<Boolean, GearUpgradeModifier>?>(null)
    var showResetConfirm by mutableStateOf(false)

    val parsedCost: Int?
        get() = costInput.trim().toIntOrNull()?.coerceAtLeast(0)

    val parsedWeight: Double?
        get() = weightInput.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }

    fun toggleCoverageZone(zone: ArmorBodyZone) {
        coverageZones = if (zone in coverageZones) coverageZones - zone else coverageZones + zone
    }

    fun toggleAmmoGearId(ammoId: String, catalogDefaultIds: List<String>) {
        val current = ammoGearIdsOverride ?: catalogDefaultIds
        val next = if (ammoId in current) current - ammoId else (current + ammoId).distinct()
        ammoGearIdsOverride = if (next == catalogDefaultIds) null else next
    }

    fun resetAmmoGearIdsOverride() {
        ammoGearIdsOverride = null
    }

    fun applyAmmoPreset(
        preset: AmmoPresetDef?,
        baseName: String,
        basePackOrUnitCost: Int,
        packSize: Int,
        isShotgun12G: Boolean,
        lang: AppLanguage
    ) {
        selectedAmmoPresetId = preset?.id
        upgrades = SwadeAmmoPresets.replacePresetUpgrades(
            existingUpgrades = upgrades,
            preset = preset,
            isShotgun12G = isShotgun12G,
            lang = lang
        )
        nameInput = SwadeAmmoPresets.applyNameSuffix(
            currentName = nameInput,
            baseName = baseName,
            preset = preset,
            lang = lang
        )
        notesInput = SwadeAmmoPresets.applyNotesPreset(
            currentNotes = notesInput,
            preset = preset,
            lang = lang
        )
        val mult = preset?.costMultiplier ?: 1
        costInput = SwadeAmmoPresets.computePackAwareCost(
            packOrUnitCost = basePackOrUnitCost,
            packSize = packSize,
            multiplier = mult
        ).toString()
    }

    fun saveUpgrade(isNew: Boolean, savedUpgrade: GearUpgradeModifier) {
        upgrades = if (isNew) {
            upgrades + savedUpgrade
        } else {
            upgrades.map { if (it.id == savedUpgrade.id) savedUpgrade else it }
        }
        editingUpgrade = null
    }

    fun toggleUpgrade(id: String, enabled: Boolean) {
        upgrades = upgrades.map { if (it.id == id) it.copy(enabled = enabled) else it }
    }

    fun deleteUpgrade(id: String) {
        upgrades = upgrades.filterNot { it.id == id }
    }

    fun buildOverrides(
        entry: InventoryEntry,
        catalogGear: SwadeGearDef?,
        baseCategory: GearCategory,
        origDisplayName: String,
        origCost: Int,
        origWeight: Double,
        origWeightFormatted: String,
        lang: AppLanguage
    ): ItemCustomOverrides? {
        val cleanName = nameInput.trim().take(80)
        val nameOverride = cleanName.takeIf { it.isNotEmpty() && it != origDisplayName }

        val cleanNotes = notesInput.trim().take(400).takeIf { it.isNotEmpty() }

        val origDamage = catalogGear?.damage(lang).orEmpty()
        val cleanDamage = damageInput.trim().take(40)
        val damageOverride = cleanDamage.takeIf { it.isNotEmpty() && it != origDamage }

        val origRange = catalogGear?.range(lang).orEmpty()
        val cleanRange = rangeInput.trim().replace(RANGE_SEPARATOR_REGEX, "/").take(24)
        val rangeOverride = cleanRange.takeIf { it.isNotEmpty() && it != origRange }

        val parsedAp = apInput.trim().toIntOrNull()?.coerceAtLeast(0)
        val apOverride = parsedAp?.takeIf { it != (catalogGear?.ap ?: 0) }

        val parsedRof = rofInput.trim().toIntOrNull()?.coerceIn(1, 10)
        val rofOverride = parsedRof?.takeIf { it != catalogGear?.rof }

        val parsedShots = shotsInput.trim().toIntOrNull()?.coerceAtLeast(0)
        val shotsOverride = parsedShots?.takeIf { it != (catalogGear?.shots ?: 0) }

        val minStrOverride = minStrSelected?.takeIf { it != catalogGear?.minStr }
        val handednessOverride = handednessSelected?.takeIf { it != catalogGear?.handedness }

        val parsedArmor = armorInput.trim().toIntOrNull()?.coerceAtLeast(0)
        val origArmor = catalogGear?.armorBonus ?: entry.armorBonus
        val armorOverride = parsedArmor?.takeIf { it != origArmor }

        val parsedParry = parryInput.trim().toIntOrNull()
        val origParry = catalogGear?.parryBonus ?: entry.parryBonus
        val parryOverride = parsedParry?.takeIf { it != origParry }

        val origCovZones = SwadeArmorZones.parseCoverageZones(catalogGear?.coverage(lang))
        val (covRu, covEn) = if (baseCategory == GearCategory.ARMOR && coverageZones != origCovZones && coverageZones.isNotEmpty()) {
            SwadeGearConstructorEngine.formatCoveragePair(coverageZones)
        } else {
            null to null
        }

        val normalizedWeightInput = weightInput.trim().replace(',', '.')
        val hasWeightInputChanged = normalizedWeightInput != origWeightFormatted
        val costOverride = parsedCost?.takeIf { it != origCost }
        val weightOverride = parsedWeight?.takeIf { hasWeightInputChanged && abs(it - origWeight) > 1e-6 }

        return ItemCustomOverrides(
            displayNameOverride = nameOverride,
            customNotes = cleanNotes,
            damageOverride = damageOverride,
            rangeOverride = rangeOverride,
            apOverride = apOverride,
            rofOverride = rofOverride,
            shotsOverride = shotsOverride,
            minStrOverride = minStrOverride,
            handednessOverride = handednessOverride,
            attackSkillOverride = attackSkillSelected,
            coverageOverrideRu = covRu,
            coverageOverrideEn = covEn,
            armorOverride = armorOverride,
            parryOverride = parryOverride,
            costOverride = costOverride,
            weightOverrideKg = weightOverride,
            isTrademarkWeapon = isTrademarkWeaponSelected,
            ammoGearIdsOverride = if (baseCategory == GearCategory.RANGED) {
                ammoGearIdsOverride?.takeIf { it != catalogGear?.ammoGearIds.orEmpty() }
            } else null
        ).takeIf { !it.isEmpty }
    }
}

@Composable
internal fun rememberItemModifierFormState(
    entry: InventoryEntry,
    catalogGear: SwadeGearDef?,
    origDisplayName: String,
    lang: AppLanguage
): ItemModifierFormState = remember(entry.uid) {
    ItemModifierFormState(entry, catalogGear, origDisplayName, lang)
}

private val RANGE_SEPARATOR_REGEX = Regex("\\s*/\\s*")
