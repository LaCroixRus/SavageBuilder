package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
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
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ResolvedGearProfile
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.ui.components.AllySplitDamageButton
import com.savagebuilder.app.ui.components.DoubleBarrelModeToggle
import com.savagebuilder.app.ui.components.EmptyMagazineReloadButton
import com.savagebuilder.app.ui.components.EquippedHandBadge
import com.savagebuilder.app.ui.components.WeaponAmmoDropdownButton
import com.savagebuilder.app.ui.components.WeaponAttackRangeMenuItems
import com.savagebuilder.app.ui.components.WeaponDamageMenuItems
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AllyCardQuickWeaponRow(
    title: String,
    meta: String,
    tagPrefix: String,
    onAttack: (CombatRangeBand, Boolean) -> Unit,
    onDamage: (Boolean, CombatRangeBand?, Boolean) -> Unit,
    damageEnabled: Boolean = true,
    entry: InventoryEntry? = null,
    profile: ResolvedGearProfile? = null,
    ambidextrous: Boolean = false,
    currentMag: Int? = null,
    maxShots: Int? = null,
    canReload: Boolean = false,
    hasReserveAmmo: Boolean = true,
    onReload: (() -> Unit)? = null,
    onSwitchShotgunAmmo: (() -> Unit)? = null,
    inventoryItems: List<InventoryEntry> = emptyList(),
    character: SwadeCharacter? = null,
    onSelectAmmoVariant: ((AmmoVariantOption) -> Unit)? = null
) {
    val shotgunEntry = entry?.takeIf { SwadeShotgunRules.isShotgun(it) }
    val shotgunBallisticsEntry = entry?.takeIf { SwadeShotgunRules.usesShotgunBallistics(it) }
    val isDoubleBarrel = shotgunEntry != null && SwadeShotgunRules.isDoubleBarrel(shotgunEntry)
    var doubleBarrelMode by remember(entry?.uid ?: tagPrefix) { mutableStateOf(false) }
    val useDoubleBarrel = doubleBarrelMode && isDoubleBarrel
    val canFireDoubleNow = !useDoubleBarrel || (shotgunEntry != null && SwadeShotgunRules.canFireDoubleBarrel(shotgunEntry))
    val rangedEntry = entry?.takeIf { it.resolvedCategory() == GearCategory.RANGED }
    val hasEmptyMag = entry != null && maxShots != null && currentMag == 0

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (entry != null && entry.isHeldInHand()) {
            EquippedHandBadge(
                handState = entry.handState,
                ambidextrous = ambidextrous
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            if (rangedEntry != null && onSelectAmmoVariant != null) {
                WeaponAmmoDropdownButton(
                    entry = rangedEntry,
                    inventoryItems = inventoryItems,
                    character = character,
                    onSelectAmmoVariant = onSelectAmmoVariant,
                    testTag = "${tagPrefix}_switch_ammo",
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
            if (shotgunEntry != null && isDoubleBarrel) {
                DoubleBarrelModeToggle(
                    doubleBarrelMode = doubleBarrelMode,
                    onToggle = { doubleBarrelMode = !doubleBarrelMode },
                    testTag = "${tagPrefix}_double_barrel_toggle",
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            var rangeMenuExpanded by remember(entry?.uid ?: tagPrefix) { mutableStateOf(false) }
            val hasRangeMenu = rangedEntry != null && profile != null
            LaunchedEffect(hasEmptyMag, hasRangeMenu) {
                if ((hasEmptyMag || !hasRangeMenu) && rangeMenuExpanded) {
                    rangeMenuExpanded = false
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                when {
                    hasEmptyMag && onReload != null -> {
                        EmptyMagazineReloadButton(
                            entry = entry,
                            currentMag = currentMag,
                            maxShots = maxShots,
                            canReload = canReload,
                            hasReserveAmmo = hasReserveAmmo,
                            onReload = onReload,
                            reloadTag = "${tagPrefix}_reload",
                            compact = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    rangedEntry != null && profile != null -> {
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
                                        .clickable { onAttack(CombatRangeBand.SHORT, useDoubleBarrel) }
                                        .padding(start = 8.dp, end = 2.dp)
                                        .testTag("${tagPrefix}_atk")
                                ) {
                                    Text(
                                        text = stringResource(R.string.ally_attack_btn),
                                        style = MaterialTheme.typography.labelMedium,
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
                                        .testTag("${tagPrefix}_atk_menu")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = stringResource(R.string.combat_range_menu_cd),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Button(
                            onClick = { onAttack(CombatRangeBand.SHORT, false) },
                            shape = CutCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("${tagPrefix}_atk")
                        ) {
                            Text(
                                text = stringResource(R.string.ally_attack_btn),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (rangedEntry != null && profile != null) {
                    DropdownMenu(
                        expanded = rangeMenuExpanded && !(hasEmptyMag && onReload != null),
                        onDismissRequest = { rangeMenuExpanded = false },
                        modifier = Modifier.testTag("${tagPrefix}_range_dropdown")
                    ) {
                        WeaponAttackRangeMenuItems(
                            entry = rangedEntry,
                            profile = profile,
                            tagPrefix = tagPrefix,
                            doubleBarrelMode = useDoubleBarrel,
                            onDismiss = { rangeMenuExpanded = false },
                            onSelectAttack = onAttack
                        )
                    }
                }
            }
            AllySplitDamageButton(
                damageLabel = stringResource(R.string.ally_damage_btn),
                onRollDamage = { onDamage(false, null, useDoubleBarrel) },
                onRollDamageRaise = { onDamage(true, null, useDoubleBarrel) },
                tagPrefix = "${tagPrefix}_dmg",
                enabled = damageEnabled,
                showIcon = false,
                compact = true,
                modifier = Modifier.weight(1f),
                menuContent = if (shotgunBallisticsEntry != null) {
                    { dismiss ->
                        WeaponDamageMenuItems(
                            entry = shotgunBallisticsEntry,
                            tagPrefix = "${tagPrefix}_dmg",
                            doubleBarrelMode = useDoubleBarrel,
                            onDismiss = dismiss,
                            onSelectDamage = onDamage
                        )
                    }
                } else null
            )
        }
    }
}
