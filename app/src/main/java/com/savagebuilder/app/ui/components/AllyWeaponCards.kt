package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearHandedness
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeAmmoVariantEngine
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeHandRules
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AllyWeaponCard(
    entry: InventoryEntry,
    inventoryItems: List<InventoryEntry> = emptyList(),
    character: SwadeCharacter? = null,
    catalogRevision: Long,
    ambidextrous: Boolean = false,
    onEquipToHand: () -> Unit,
    onStowToBelt: () -> Unit,
    onRollAttack: (CombatRangeBand, Boolean) -> Unit,
    onRollDamage: (Boolean, CombatRangeBand?, Boolean) -> Unit,
    onReload: () -> Unit,
    onSwitchShotgunAmmo: () -> Unit = {},
    onSelectAmmoVariant: (AmmoVariantOption) -> Unit = {},
    onRemove: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val profile = remember(entry, catalogRevision, lang) { entry.resolvedProfile(lang) }
    val usesShotgunBallistics = remember(
        entry.catalogGearId,
        entry.loadedAmmoTypeId,
        entry.loadedAmmoSnapshot,
        catalogRevision
    ) { SwadeShotgunRules.usesShotgunBallistics(entry) }
    val isDoubleBarrel = remember(entry.catalogGearId, catalogRevision) { SwadeShotgunRules.isDoubleBarrel(entry) }
    var doubleBarrelMode by remember(entry.uid) { mutableStateOf(false) }
    val useDoubleBarrel = doubleBarrelMode && isDoubleBarrel
    val canFireDoubleNow = !useDoubleBarrel || SwadeShotgunRules.canFireDoubleBarrel(entry)
    val isRanged = entry.resolvedCategory() == GearCategory.RANGED
    val handedness = remember(entry, catalogRevision) { SwadeHandRules.effectiveHandedness(entry) }
    val inHand = entry.isHeldInHand()
    val magCap = remember(entry, catalogRevision) { entry.magazineCapacity() }
    val loaded = remember(entry, catalogRevision) { entry.effectiveLoadedAmmo() }
    val currentMag = if (magCap != null) (loaded ?: magCap) else null
    val isEmptyMag = magCap != null && currentMag == 0
    val activeAmmoSnap = remember(
        entry.catalogGearId,
        entry.loadedAmmoTypeId,
        entry.loadedAmmoSnapshot,
        entry.overrides?.ammoGearIdsOverride,
        lang,
        catalogRevision
    ) {
        SwadeAmmoVariantEngine.resolveActiveSnapshot(entry, lang, character)
    }
    val ammoCount = remember(
        inventoryItems,
        entry.catalogGearId,
        entry.loadedAmmoTypeId,
        entry.loadedAmmoSnapshot,
        entry.overrides?.ammoGearIdsOverride,
        activeAmmoSnap,
        usesShotgunBallistics,
        lang,
        catalogRevision
    ) {
        when {
            activeAmmoSnap != null -> SwadeAmmoVariantEngine.availableCountForVariant(
                inventoryItems,
                activeAmmoSnap.variantKey,
                lang,
                character
            )
            usesShotgunBallistics -> SwadeShotgunRules.availableAmmoForActiveType(inventoryItems, entry, lang, character)
            SwadeAmmoRules.requirementForWeaponEntry(entry, lang, character) != null ->
                SwadeAmmoRules.availableCountForWeapon(inventoryItems, entry.catalogGearId)
            else -> null
        }
    }
    val hasReserveAmmo = ammoCount == null || ammoCount > 0
    val canReload = magCap != null && currentMag != null && currentMag < magCap && hasReserveAmmo
    val damageDisplay = if (usesShotgunBallistics) {
        SwadeShotgunRules.damageDisplaySummary(entry)
    } else {
        profile.fullDamageText?.takeIf { it.isNotBlank() } ?: profile.baseDamage
    }
    val beltBadge = stringResource(R.string.ally_weapon_belt_badge)
    val ammoMetaLabel = activeAmmoSnap?.displayName
        ?: if (usesShotgunBallistics) SwadeShotgunRules.ammoInventoryLabel(entry, lang) else null
    val meta = remember(inHand, beltBadge, damageDisplay, profile.range, profile.ap, magCap, currentMag, handedness, ammoCount, usesShotgunBallistics, ammoMetaLabel, entry.loadedAmmoTypeId, entry.loadedAmmoSnapshot, lang) {
        buildList {
            if (!inHand) add(beltBadge)
            if (handedness == GearHandedness.TWO_HANDED) add(handedness.shortLabel(lang))
            damageDisplay?.takeIf { it.isNotBlank() }?.let { add(it) }
            profile.range?.takeIf { it.isNotBlank() }?.let { add(it) }
            profile.ap?.takeIf { it > 0 }?.let { add("AP $it") }
            if (magCap != null && currentMag != null) add("$currentMag/$magCap")
            if (ammoCount != null && ammoMetaLabel != null && (usesShotgunBallistics || SwadeAmmoVariantEngine.isModifiedVariant(activeAmmoSnap, lang, character))) {
                add("$ammoMetaLabel: $ammoCount")
            }
        }.joinToString(" • ")
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = CutCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (inHand) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth().testTag("ally_weapon_${entry.uid}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (inHand) {
                        EquippedHandBadge(
                            handState = entry.handState,
                            ambidextrous = ambidextrous
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        if (usesShotgunBallistics || isRanged) {
                            WeaponAmmoDropdownButton(
                                entry = entry,
                                inventoryItems = inventoryItems,
                                character = character,
                                onSelectAmmoVariant = onSelectAmmoVariant,
                                testTag = "ally_weapon_switch_ammo_${entry.uid}",
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                        if (isDoubleBarrel) {
                            DoubleBarrelModeToggle(
                                doubleBarrelMode = doubleBarrelMode,
                                onToggle = { doubleBarrelMode = !doubleBarrelMode },
                                testTag = "ally_weapon_double_barrel_toggle_${entry.uid}",
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ally_weapon_menu_${entry.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.ally_weapon_menu_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (inHand) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ally_stow_belt)) },
                                onClick = {
                                    menuExpanded = false
                                    onStowToBelt()
                                },
                                modifier = Modifier.testTag("ally_weapon_stow_${entry.uid}")
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.ally_card_delete),
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRemove()
                            },
                            modifier = Modifier.testTag("ally_weapon_delete_${entry.uid}")
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                var rangeMenuExpanded by remember(entry.uid) { mutableStateOf(false) }
                LaunchedEffect(inHand, isEmptyMag, isRanged) {
                    if ((!inHand || isEmptyMag || !isRanged) && rangeMenuExpanded) {
                        rangeMenuExpanded = false
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    when {
                        !inHand -> {
                            Button(
                                onClick = onEquipToHand,
                                shape = CutCornerShape(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ally_weapon_equip_${entry.uid}")
                            ) {
                                Text(stringResource(R.string.ally_equip_main_hand), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        isEmptyMag -> {
                            EmptyMagazineReloadButton(
                                entry = entry,
                                currentMag = currentMag ?: 0,
                                maxShots = magCap ?: 0,
                                canReload = canReload,
                                hasReserveAmmo = hasReserveAmmo,
                                onReload = onReload,
                                reloadTag = "ally_weapon_reload_${entry.uid}",
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        isRanged -> {
                            Surface(
                                color = if (canFireDoubleNow) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (canFireDoubleNow) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                shape = CutCornerShape(6.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clickable { onRollAttack(CombatRangeBand.SHORT, useDoubleBarrel) }
                                            .padding(start = 8.dp, end = 2.dp)
                                            .testTag("ally_weapon_atk_${entry.uid}")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ally_attack_btn),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    VerticalDivider(
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.28f),
                                        modifier = Modifier.padding(vertical = 10.dp).width(1.dp)
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .fillMaxHeight()
                                            .clickable { rangeMenuExpanded = true }
                                            .testTag("ally_weapon_atk_menu_${entry.uid}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = stringResource(R.string.combat_range_menu_cd),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            Button(
                                onClick = { onRollAttack(CombatRangeBand.SHORT, false) },
                                shape = CutCornerShape(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ally_weapon_atk_${entry.uid}")
                            ) {
                                Text(stringResource(R.string.ally_attack_btn), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (isRanged) {
                        DropdownMenu(
                            expanded = rangeMenuExpanded && inHand && !isEmptyMag,
                            onDismissRequest = { rangeMenuExpanded = false },
                            modifier = Modifier.testTag("ally_weapon_range_dropdown_${entry.uid}")
                        ) {
                            WeaponAttackRangeMenuItems(
                                entry = entry,
                                profile = profile,
                                tagPrefix = "ally_weapon",
                                doubleBarrelMode = useDoubleBarrel,
                                onDismiss = { rangeMenuExpanded = false },
                                onSelectAttack = onRollAttack
                            )
                        }
                    }
                }
                AllySplitDamageButton(
                    damageLabel = stringResource(R.string.ally_damage_btn),
                    onRollDamage = { onRollDamage(false, null, useDoubleBarrel) },
                    onRollDamageRaise = { onRollDamage(true, null, useDoubleBarrel) },
                    tagPrefix = "ally_weapon_dmg_${entry.uid}",
                    enabled = !damageDisplay.isNullOrBlank(),
                    modifier = Modifier.weight(1f),
                    menuContent = if (usesShotgunBallistics) {
                        { dismiss ->
                            WeaponDamageMenuItems(
                                entry = entry,
                                tagPrefix = "ally_weapon_dmg",
                                doubleBarrelMode = useDoubleBarrel,
                                onDismiss = dismiss,
                                onSelectDamage = onRollDamage
                            )
                        }
                    } else null
                )
                if (magCap != null && currentMag != null && currentMag < magCap && !(inHand && isEmptyMag)) {
                    IconButton(
                        onClick = onReload,
                        enabled = canReload,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ally_weapon_reload_${entry.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.ally_reload_btn)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun NaturalWeaponCard(
    title: String,
    subtitle: String,
    tagPrefix: String,
    onAttack: () -> Unit,
    onDamage: () -> Unit,
    onRaise: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = CutCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}_delete")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.ally_remove_item_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onAttack,
                    shape = CutCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${tagPrefix}_atk")
                ) {
                    Text(stringResource(R.string.ally_attack_btn), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                AllySplitDamageButton(
                    damageLabel = stringResource(R.string.ally_damage_btn),
                    onRollDamage = onDamage,
                    onRollDamageRaise = onRaise,
                    tagPrefix = "${tagPrefix}_dmg",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
