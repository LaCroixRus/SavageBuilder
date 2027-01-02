package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ResolvedGearProfile
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.ui.theme.stringResource

@Composable
internal fun WeaponAttackDamageControls(
    entry: InventoryEntry,
    profile: ResolvedGearProfile,
    canRollDmg: Boolean,
    damageSpec: String?,
    currentMag: Int? = null,
    maxShots: Int? = null,
    canReload: Boolean = false,
    hasReserveAmmo: Boolean = true,
    doubleBarrelMode: Boolean = false,
    onReloadWeapon: (InventoryEntry) -> Unit = {},
    onRollAttack: (InventoryEntry, CombatRangeBand, Boolean) -> Unit,
    onRollDamage: (InventoryEntry, Boolean, CombatRangeBand?, Boolean) -> Unit
) {
    val isRanged = entry.resolvedCategory() == GearCategory.RANGED
    val isEmptyMagazine = maxShots != null && currentMag != null && currentMag == 0
    val useDoubleBarrel = doubleBarrelMode && SwadeShotgunRules.isDoubleBarrel(entry)
    val canFireDoubleNow = !useDoubleBarrel || SwadeShotgunRules.canFireDoubleBarrel(entry)

    val attackControl: @Composable (Modifier) -> Unit = { ctrlMod ->
        var rangeMenuExpanded by remember(entry.uid) { mutableStateOf(false) }
        LaunchedEffect(isEmptyMagazine, isRanged) {
            if ((isEmptyMagazine || !isRanged) && rangeMenuExpanded) {
                rangeMenuExpanded = false
            }
        }
        // Keep the Box and range DropdownMenu mounted across isEmptyMagazine flips so firing
        // the final round from the range menu lets the Popup window close cleanly.
        Box(modifier = ctrlMod) {
            when {
                isEmptyMagazine -> {
                    EmptyMagazineReloadButton(
                        entry = entry,
                        currentMag = currentMag,
                        maxShots = maxShots,
                        canReload = canReload,
                        hasReserveAmmo = hasReserveAmmo,
                        onReload = { onReloadWeapon(entry) },
                        reloadTag = "weapon_reload_${entry.uid}",
                        magTextTag = "weapon_mag_${entry.uid}",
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
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { onRollAttack(entry, CombatRangeBand.SHORT, useDoubleBarrel) }
                                    .padding(start = 8.dp, end = 2.dp)
                                    .testTag("weapon_attack_${entry.uid}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MyLocation,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.combat_attack_button),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            VerticalDivider(
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.28f),
                                modifier = Modifier
                                    .padding(vertical = 10.dp)
                                    .width(1.dp)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .fillMaxHeight()
                                    .clickable { rangeMenuExpanded = true }
                                    .testTag("weapon_attack_range_menu_${entry.uid}")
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
                        onClick = { onRollAttack(entry, CombatRangeBand.SHORT, false) },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("weapon_attack_${entry.uid}")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.combat_attack_button),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (isRanged) {
                DropdownMenu(
                    expanded = rangeMenuExpanded && !isEmptyMagazine,
                    onDismissRequest = { rangeMenuExpanded = false },
                    modifier = Modifier.testTag("weapon_range_dropdown_${entry.uid}")
                ) {
                    WeaponAttackRangeMenuItems(
                        entry = entry,
                        profile = profile,
                        tagPrefix = "weapon",
                        doubleBarrelMode = useDoubleBarrel,
                        onDismiss = { rangeMenuExpanded = false },
                        onSelectAttack = { band, doubleBarrel ->
                            onRollAttack(entry, band, doubleBarrel)
                        }
                    )
                }
            }
        }
    }

    val damageControl: @Composable (Modifier) -> Unit = { ctrlMod ->
        if (canRollDmg) {
            var damageMenuExpanded by remember(entry.uid) { mutableStateOf(false) }
            Box(modifier = ctrlMod) {
                Surface(
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { onRollDamage(entry, false, null, useDoubleBarrel) }
                                .padding(start = 8.dp, end = 2.dp)
                                .testTag("weapon_damage_${entry.uid}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = stringResource(R.string.combat_damage_button),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            modifier = Modifier
                                .padding(vertical = 10.dp)
                                .width(1.dp)
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .fillMaxHeight()
                                .clickable { damageMenuExpanded = true }
                                .testTag("weapon_damage_menu_${entry.uid}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.combat_damage_menu_cd),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                DropdownMenu(
                    expanded = damageMenuExpanded,
                    onDismissRequest = { damageMenuExpanded = false },
                    modifier = Modifier.testTag("weapon_damage_dropdown_${entry.uid}")
                ) {
                    WeaponDamageMenuItems(
                        entry = entry,
                        tagPrefix = "weapon_damage",
                        doubleBarrelMode = useDoubleBarrel,
                        onDismiss = { damageMenuExpanded = false },
                        onSelectDamage = { withRaise, rangeOverride, doubleBarrel ->
                            onRollDamage(entry, withRaise, rangeOverride, doubleBarrel)
                        }
                    )
                }
            }
        } else {
            OutlinedButton(
                onClick = {},
                enabled = false,
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = ctrlMod
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("weapon_damage_${entry.uid}")
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = damageSpec ?: stringResource(R.string.combat_no_damage),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= 235.dp) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                attackControl(Modifier.weight(if (isRanged) 1.1f else 1f))
                damageControl(Modifier.weight(if (isRanged) 0.9f else 1f))
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                attackControl(Modifier.fillMaxWidth())
                damageControl(Modifier.fillMaxWidth())
            }
        }
    }
}
