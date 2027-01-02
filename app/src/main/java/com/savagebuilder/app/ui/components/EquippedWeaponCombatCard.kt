package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeAmmoVariantEngine
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDiceRoller
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.model.SwadeHandRules
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EquippedWeaponCombatCard(
    entry: InventoryEntry,
    character: SwadeCharacter,
    derived: DerivedStats,
    containerNameMap: Map<String, String>,
    oneArm: Boolean,
    ambidextrous: Boolean,
    onEquipToHand: (InventoryEntry, EquippedHandState?) -> Unit,
    onStowToBelt: (InventoryEntry) -> Unit,
    onRollAttack: (InventoryEntry, CombatRangeBand, Boolean) -> Unit,
    onRollDamage: (InventoryEntry, Boolean, CombatRangeBand?, Boolean) -> Unit,
    onReloadWeapon: (InventoryEntry) -> Unit,
    onSwitchShotgunAmmo: (InventoryEntry) -> Unit = {},
    onSelectAmmoVariant: (InventoryEntry, AmmoVariantOption) -> Unit = { _, _ -> },
    onModifyWeapon: ((InventoryEntry) -> Unit)?,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current

    val profile = remember(entry, character.traitSnapshots?.contentHash, character.traitSnapshots?.useEmbeddedIds, lang, langCode, locRev, catalogState.revision) {
        entry.resolvedProfile(lang, character)
    }
    val usesShotgunBallistics = remember(
        entry.catalogGearId,
        entry.loadedAmmoTypeId,
        entry.loadedAmmoSnapshot,
        catalogState.revision
    ) {
        SwadeShotgunRules.usesShotgunBallistics(entry)
    }
    val handedness = remember(entry, catalogState.revision) {
        SwadeHandRules.effectiveHandedness(entry)
    }
    val containerName = containerNameMap[entry.containerId]
        ?: containerNameMap[InventoryContainers.WORN_ID]
        ?: InventoryContainers.WORN_NAME
    val weaponBadge = entry.catalogGearId?.let { SwadeCatalog.badgeForCharacterItem(character, it) }
    val isWeaponEmbedded = entry.catalogGearId?.let { SwadeCatalog.isUsingEmbeddedGear(character, it) } == true
    val isWeaponMissing = entry.catalogGearId != null && SwadeCatalog.resolveGear(character, entry.catalogGearId) == null
    val isDoubleBarrel = remember(entry.catalogGearId, catalogState.revision) {
        SwadeShotgunRules.isDoubleBarrel(entry)
    }
    var doubleBarrelMode by remember(entry.uid) { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weapon_row_${entry.uid}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                // Full hand state badge above weapon title, leaving clearance for top-right gear icon
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (onModifyWeapon != null) 42.dp else 0.dp)
                ) {
                    EquippedHandBadge(
                        handState = entry.handState,
                        ambidextrous = ambidextrous
                    )
                }

                // Weapon title, source/upgrade badges, unified ammo button, and double-barrel toggle
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (onModifyWeapon != null) 38.dp else 0.dp)
                ) {
                    Text(
                        text = if (entry.quantity > 1) "${entry.displayName(lang)} ×${entry.quantity}" else entry.displayName(lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    val tmBadgeBonus = remember(character.edgeIds, character.ancestryId, entry, catalogState.revision) {
                        SwadeCalculator.trademarkBonusForEntry(character, entry)
                    }
                    if (tmBadgeBonus > 0) {
                        TrademarkWeaponBadge(
                            bonus = tmBadgeBonus,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                    if (profile.isModified) {
                        ModifiedGearBadge(modifier = Modifier.align(Alignment.CenterVertically))
                    }
                    if (weaponBadge != null) {
                        ModuleSourceBadge(badge = weaponBadge)
                    }
                    when {
                        isWeaponEmbedded -> EmbeddedTraitBadge()
                        isWeaponMissing -> DisabledModuleBadge()
                    }
                    if (usesShotgunBallistics || entry.resolvedCategory() == GearCategory.RANGED) {
                        WeaponAmmoDropdownButton(
                            entry = entry,
                            inventoryItems = character.inventoryItems,
                            character = character,
                            onSelectAmmoVariant = { opt -> onSelectAmmoVariant(entry, opt) },
                            testTag = "weapon_switch_ammo_${entry.uid}",
                            modifier = Modifier.align(Alignment.CenterVertically),
                            catalogState = catalogState
                        )
                    }
                    if (isDoubleBarrel) {
                        DoubleBarrelModeToggle(
                            doubleBarrelMode = doubleBarrelMode,
                            onToggle = { doubleBarrelMode = !doubleBarrelMode },
                            testTag = "weapon_double_barrel_toggle_${entry.uid}",
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {

                if (entry.isShield()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.combat_shield_held_stats, profile.parryBonus) +
                                    if (profile.armorBonus > 0) {
                                        stringResource(R.string.combat_shield_armor_stats, profile.armorBonus)
                                    } else "",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        handedness?.let { hand ->
                            Text(
                                text = hand.shortLabel(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = containerName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val skillId = profile.attackSkillId
                    val skillDef = remember(skillId, catalogState.revision) {
                        SwadeCatalog.skillById(skillId)
                    }
                    val skillName = skillDef?.name(lang) ?: stringResource(R.string.combat_skill_default_name)
                    val skillDie = remember(character.skills, skillId) { character.skillDie(skillId) }
                    val offPenalty = SwadeHandRules.offHandAttackPenalty(character, entry)
                    val shotgunBonus = if (usesShotgunBallistics) SwadeShotgunRules.attackBonus(entry) else 0
                    val trademarkBonus = remember(character.edgeIds, character.ancestryId, entry, catalogState.revision) {
                        SwadeCalculator.trademarkBonusForEntry(character, entry)
                    }
                    val skillMod = (derived.skillModifiers[skillId] ?: 0) + profile.attackBonus +
                        trademarkBonus + offPenalty + shotgunBonus
                    val modStr = when {
                        skillMod > 0 -> " +$skillMod"
                        skillMod < 0 -> " $skillMod"
                        else -> ""
                    }
                    val skillText = if (skillDie < 4) {
                        stringResource(R.string.combat_skill_untrained_label, skillName) + modStr
                    } else {
                        "$skillName: ${SwadeDie.formatSides(skillDie)}$modStr"
                    }
                    val damageSpec = if (usesShotgunBallistics) {
                        SwadeShotgunRules.damageDisplaySummary(entry)
                    } else {
                        profile.fullDamageText
                    }
                    val canRollDmg = usesShotgunBallistics || remember(profile.baseDamage, profile.extraDamageDice) {
                        SwadeDiceRoller.canRollDamage(profile.baseDamage) ||
                            profile.extraDamageDice.isNotEmpty()
                    }
                    val ammoReq = remember(
                        entry.catalogGearId,
                        entry.overrides?.ammoGearIdsOverride,
                        lang,
                        langCode,
                        locRev,
                        catalogState.revision
                    ) {
                        SwadeAmmoRules.requirementForWeaponEntry(entry, lang, character)
                    }
                    val activeAmmoSnap = remember(
                        entry.catalogGearId,
                        entry.loadedAmmoTypeId,
                        entry.loadedAmmoSnapshot,
                        entry.overrides?.ammoGearIdsOverride,
                        lang,
                        catalogState.revision
                    ) {
                        SwadeAmmoVariantEngine.resolveActiveSnapshot(entry, lang, character)
                    }
                    val ammoCount = remember(
                        ammoReq,
                        activeAmmoSnap,
                        character.inventoryItems,
                        entry.catalogGearId,
                        entry.loadedAmmoTypeId,
                        entry.loadedAmmoSnapshot,
                        entry.overrides?.ammoGearIdsOverride,
                        usesShotgunBallistics,
                        lang,
                        catalogState.revision
                    ) {
                        when {
                            activeAmmoSnap != null -> SwadeAmmoVariantEngine.availableCountForVariant(
                                character.inventoryItems,
                                activeAmmoSnap.variantKey,
                                lang,
                                character
                            )
                            usesShotgunBallistics -> SwadeShotgunRules.availableAmmoForActiveType(
                                character.inventoryItems,
                                entry,
                                lang,
                                character
                            )
                            ammoReq != null -> SwadeAmmoRules.availableCountForWeapon(
                                character.inventoryItems,
                                entry.catalogGearId
                            )
                            else -> null
                        }
                    }
                    val ammoLabel = when {
                        activeAmmoSnap != null -> activeAmmoSnap.displayName
                        usesShotgunBallistics -> SwadeShotgunRules.ammoInventoryLabel(entry, lang)
                        else -> ammoReq?.caliberLabel
                    }
                    val maxShots = remember(entry, catalogState.revision) { entry.magazineCapacity() }
                    val currentMag = if (maxShots != null) entry.effectiveLoadedAmmo() else null
                    val hasReserve = ammoCount == null || ammoCount > 0
                    val canReload = maxShots != null && currentMag != null && currentMag < maxShots && hasReserve
                    val isEmptyMag = maxShots != null && currentMag != null && currentMag == 0

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = skillText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (offPenalty < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        if (!damageSpec.isNullOrBlank()) {
                            Text(
                                text = stringResource(R.string.combat_inline_damage, damageSpec),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val gearRange = profile.range
                        if (!gearRange.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = CutCornerShape(4.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .testTag("weapon_range_chip_${entry.uid}")
                            ) {
                                Text(
                                    text = stringResource(R.string.combat_chip_range, gearRange),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (profile.ap != null && profile.ap > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = CutCornerShape(4.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .testTag("weapon_ap_chip_${entry.uid}")
                            ) {
                                Text(
                                    text = stringResource(R.string.combat_chip_ap, profile.ap),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        handedness?.let { hand ->
                            Text(
                                text = hand.shortLabel(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                        if (ammoLabel != null && ammoCount != null) {
                            Text(
                                text = stringResource(R.string.combat_inline_ammo_pcs, ammoLabel, ammoCount),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (ammoCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .testTag("weapon_ammo_${entry.uid}")
                            )
                        }
                        if (maxShots != null && currentMag != null && currentMag >= maxShots) {
                            Text(
                                text = stringResource(R.string.combat_inline_mag_count, currentMag, maxShots),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .testTag("weapon_mag_${entry.uid}")
                            )
                        }
                    }

                    if (profile.activeUpgrades.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            profile.activeUpgrades.forEach { up ->
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                    shape = CutCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = up.summaryText(lang),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    WeaponAttackDamageControls(
                        entry = entry,
                        profile = profile,
                        canRollDmg = canRollDmg,
                        damageSpec = damageSpec,
                        currentMag = currentMag,
                        maxShots = maxShots,
                        canReload = canReload,
                        hasReserveAmmo = hasReserve,
                        doubleBarrelMode = doubleBarrelMode,
                        onReloadWeapon = onReloadWeapon,
                        onRollAttack = onRollAttack,
                        onRollDamage = onRollDamage
                    )

                    if (maxShots != null && currentMag != null && !isEmptyMag && currentMag < maxShots) {
                        val isLastRound = currentMag == 1 && maxShots >= 2
                        val reloadBorderColor = when {
                            isLastRound && canReload -> MaterialTheme.colorScheme.primary
                            canReload -> MaterialTheme.colorScheme.outline
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        }
                        val reloadContentColor = when {
                            isLastRound && canReload -> MaterialTheme.colorScheme.primary
                            canReload -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        OutlinedButton(
                            onClick = { onReloadWeapon(entry) },
                            enabled = canReload,
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(1.dp, reloadBorderColor),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = reloadContentColor,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("weapon_reload_${entry.uid}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.combat_weapon_reload_cd, entry.displayName(lang)),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.combat_weapon_reload_btn_mag, currentMag, maxShots),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("weapon_mag_${entry.uid}")
                            )
                        }
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.End,
                modifier = Modifier.width(96.dp)
            ) {
                if (entry.handState == EquippedHandState.MAIN_HAND && !oneArm) {
                    CompactSideHandButton(
                        text = stringResource(R.string.combat_equip_off_btn),
                        onClick = { onEquipToHand(entry, EquippedHandState.OFF_HAND) },
                        modifier = Modifier.testTag("hand_switch_off_${entry.uid}")
                    )
                } else if (entry.handState == EquippedHandState.OFF_HAND) {
                    CompactSideHandButton(
                        text = stringResource(R.string.combat_equip_main_btn),
                        accentPrimary = true,
                        onClick = { onEquipToHand(entry, EquippedHandState.MAIN_HAND) },
                        modifier = Modifier.testTag("hand_switch_main_${entry.uid}")
                    )
                }
                CompactSideHandButton(
                    text = stringResource(R.string.combat_stow_to_belt_btn),
                    icon = Icons.Default.Backpack,
                    onClick = { onStowToBelt(entry) },
                    modifier = Modifier.testTag("hand_stow_card_${entry.uid}")
                )
            }
        }
        }

        if (onModifyWeapon != null) {
            IconButton(
                onClick = { onModifyWeapon(entry) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .testTag("weapon_modify_${entry.uid}")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(
                        R.string.combat_weapon_modify_cd,
                        entry.displayName(lang)
                    ),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
}
