package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AllyNaturalWeapon
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.NaturalWeaponDef
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeNaturalWeapons
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@Composable
internal fun AllyMiniSheetCombatTab(
    ally: SwadeAlly,
    derived: DerivedStats,
    onOpenShop: () -> Unit,
    onOpenManualGear: () -> Unit,
    onOpenAddNatural: () -> Unit,
    onRemoveNatural: (String) -> Unit,
    onRollRacialNaturalAttack: (NaturalWeaponDef) -> Unit,
    onRollRacialNaturalDamage: (NaturalWeaponDef, Boolean) -> Unit,
    onRollCustomNaturalAttack: (AllyNaturalWeapon) -> Unit,
    onRollCustomNaturalDamage: (AllyNaturalWeapon, Boolean) -> Unit,
    onEquipToHand: (String, EquippedHandState?) -> Unit,
    onStowToBelt: (String) -> Unit,
    onRollWeaponAttack: (InventoryEntry, CombatRangeBand, Boolean) -> Unit,
    onRollWeaponDamage: (InventoryEntry, Boolean, CombatRangeBand?, Boolean) -> Unit,
    onReloadWeapon: (InventoryEntry) -> Unit,
    onSwitchShotgunAmmo: (InventoryEntry) -> Unit = {},
    onSelectAmmoVariant: (InventoryEntry, AmmoVariantOption) -> Unit = { _, _ -> },
    onRemoveItem: (String) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val racialNaturals = remember(
        catalogState.revision,
        ally.character.ancestryId,
        ally.character.ancestrySnapshot?.contentHash,
        ally.character.useEmbeddedAncestrySnapshot,
        lang
    ) {
        SwadeNaturalWeapons.forCharacter(ally.character)
    }
    val partitionedItems = remember(ally.character.inventoryItems) {
        val wpns = mutableListOf<InventoryEntry>()
        val other = mutableListOf<InventoryEntry>()
        ally.character.inventoryItems.forEach { entry ->
            if (entry.quantity <= 0) return@forEach
            if (entry.isWeapon()) wpns.add(entry) else other.add(entry)
        }
        wpns to other
    }
    val weapons = partitionedItems.first
    val otherGear = partitionedItems.second

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("ally_sheet_combat_tab")
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onOpenShop,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("ally_open_shop_btn")
                ) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ally_add_from_shop), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenManualGear,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("ally_add_manual_gear_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ally_add_manual_gear), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CutCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    AllyMiniStatPill(stringResource(R.string.ally_stat_pace), "${derived.pace}")
                    AllyMiniStatPill(stringResource(R.string.ally_stat_parry), "${derived.parry}")
                    AllyMiniStatPill(stringResource(R.string.ally_stat_toughness), "${derived.toughness}")
                    AllyMiniStatPill(stringResource(R.string.ally_stat_armor), "+${derived.armor}")
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.ally_section_natural_weapons),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = onOpenAddNatural,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_add_natural_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.common_add))
                }
            }
        }

        if (racialNaturals.isEmpty() && ally.customNaturalWeapons.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.ally_none_placeholder),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(racialNaturals, key = { "rnw_${it.id}" }, contentType = { "ally_racial_natural" }) { nw ->
                NaturalWeaponCard(
                    title = nw.name(lang),
                    subtitle = nw.damage(lang),
                    tagPrefix = "ally_rnw_${nw.id}",
                    onAttack = { onRollRacialNaturalAttack(nw) },
                    onDamage = { onRollRacialNaturalDamage(nw, false) },
                    onRaise = { onRollRacialNaturalDamage(nw, true) },
                    onDelete = null
                )
            }
            items(ally.customNaturalWeapons, key = { "cnw_${it.id}" }, contentType = { "ally_custom_natural" }) { nw ->
                val meta = remember(nw, lang) {
                    listOfNotNull(
                        nw.attackType.title(lang),
                        nw.damage,
                        nw.notes.ifBlank { null }
                    ).joinToString(" • ")
                }
                NaturalWeaponCard(
                    title = nw.name,
                    subtitle = meta,
                    tagPrefix = "ally_cnw_${nw.id}",
                    onAttack = { onRollCustomNaturalAttack(nw) },
                    onDamage = { onRollCustomNaturalDamage(nw, false) },
                    onRaise = { onRollCustomNaturalDamage(nw, true) },
                    onDelete = { onRemoveNatural(nw.id) }
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.ally_section_weapons),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (weapons.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.ally_none_placeholder),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(weapons, key = { "wpn_${it.uid}" }, contentType = { "ally_weapon_card" }) { entry ->
                AllyWeaponCard(
                    entry = entry,
                    inventoryItems = ally.character.inventoryItems,
                    character = ally.character,
                    catalogRevision = catalogState.revision,
                    ambidextrous = com.savagebuilder.app.model.SwadeHandRules.hasAmbidextrous(ally.character),
                    // Pass null so SwadeHandRules picks BOTH_HANDS for 2H weapons and obeys One Arm.
                    onEquipToHand = { onEquipToHand(entry.uid, null) },
                    onStowToBelt = { onStowToBelt(entry.uid) },
                    onRollAttack = { band, doubleBarrel -> onRollWeaponAttack(entry, band, doubleBarrel) },
                    onRollDamage = { raise, rangeOverride, doubleBarrel ->
                        onRollWeaponDamage(entry, raise, rangeOverride, doubleBarrel)
                    },
                    onReload = { onReloadWeapon(entry) },
                    onSwitchShotgunAmmo = { onSwitchShotgunAmmo(entry) },
                    onSelectAmmoVariant = { opt -> onSelectAmmoVariant(entry, opt) },
                    onRemove = { onRemoveItem(entry.uid) }
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.ally_section_armor_gear),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (otherGear.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.ally_none_placeholder),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(otherGear, key = { "gear_${it.uid}" }, contentType = { "ally_gear_row" }) { entry ->
                val cat = entry.resolvedCategory()
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (entry.quantity > 1) "${entry.displayName(lang)} ×${entry.quantity}" else entry.displayName(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            val stats = buildList {
                                add(cat.title(lang))
                                val arm = entry.resolvedArmorBonus()
                                val par = entry.resolvedParryBonus()
                                if (arm > 0) add("${stringResource(R.string.ally_stat_armor)} +$arm")
                                if (par != 0) add("${stringResource(R.string.ally_stat_parry)} ${if (par > 0) "+$par" else par}")
                            }.joinToString(" • ")
                            Text(text = stats, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (cat == GearCategory.SHIELD) {
                            TextButton(
                                onClick = {
                                    if (entry.isHeldInHand()) onStowToBelt(entry.uid)
                                    else onEquipToHand(entry.uid, EquippedHandState.OFF_HAND)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    stringResource(
                                        if (entry.isHeldInHand()) R.string.ally_stow_belt
                                        else R.string.ally_equip_off_hand
                                    )
                                )
                            }
                        }
                        IconButton(
                            onClick = { onRemoveItem(entry.uid) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.ally_remove_item_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AllyMiniStatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}
