package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ResolvedGearProfile
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.ui.components.AllySplitDamageButton
import com.savagebuilder.app.ui.components.EmptyMagazineReloadButton
import com.savagebuilder.app.ui.components.ShotgunAmmoBadge
import com.savagebuilder.app.ui.components.ShotgunAmmoSwitchButton
import com.savagebuilder.app.ui.components.WeaponAttackRangeMenuItems
import com.savagebuilder.app.ui.components.WeaponDamageMenuItems
import com.savagebuilder.app.ui.theme.stringResource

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
    currentMag: Int? = null,
    maxShots: Int? = null,
    canReload: Boolean = false,
    hasReserveAmmo: Boolean = true,
    onReload: (() -> Unit)? = null,
    onSwitchShotgunAmmo: (() -> Unit)? = null
) {
    val isShotgun = entry != null && SwadeShotgunRules.isShotgun(entry)
    val isRanged = entry != null && entry.resolvedCategory() == GearCategory.RANGED
    val isEmptyMag = entry != null && maxShots != null && currentMag != null && currentMag == 0

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isShotgun && entry != null) {
                ShotgunAmmoBadge(entry = entry)
            }
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            if (entry != null && SwadeShotgunRules.canSwitchAmmoType(entry) && onSwitchShotgunAmmo != null) {
                ShotgunAmmoSwitchButton(
                    entry = entry,
                    onClick = onSwitchShotgunAmmo,
                    testTag = "${tagPrefix}_switch_ammo"
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            when {
                isEmptyMag && entry != null && onReload != null -> {
                    EmptyMagazineReloadButton(
                        entry = entry,
                        currentMag = currentMag ?: 0,
                        maxShots = maxShots ?: 0,
                        canReload = canReload,
                        hasReserveAmmo = hasReserveAmmo,
                        onReload = onReload,
                        reloadTag = "${tagPrefix}_reload",
                        compact = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                isRanged && entry != null && profile != null -> {
                    var rangeMenuExpanded by remember(entry.uid) { mutableStateOf(false) }
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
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
                                        .clickable { onAttack(CombatRangeBand.SHORT, false) }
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
                        DropdownMenu(
                            expanded = rangeMenuExpanded,
                            onDismissRequest = { rangeMenuExpanded = false },
                            modifier = Modifier.testTag("${tagPrefix}_range_dropdown")
                        ) {
                            WeaponAttackRangeMenuItems(
                                entry = entry,
                                profile = profile,
                                tagPrefix = tagPrefix,
                                onDismiss = { rangeMenuExpanded = false },
                                onSelectAttack = onAttack
                            )
                        }
                    }
                }
                else -> {
                    Button(
                        onClick = { onAttack(CombatRangeBand.SHORT, false) },
                        shape = CutCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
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
            AllySplitDamageButton(
                damageLabel = stringResource(R.string.ally_damage_btn),
                onRollDamage = { onDamage(false, null, false) },
                onRollDamageRaise = { onDamage(true, null, false) },
                tagPrefix = "${tagPrefix}_dmg",
                enabled = damageEnabled,
                showIcon = false,
                compact = true,
                modifier = Modifier.weight(1f),
                menuContent = if (isShotgun && entry != null) {
                    { dismiss ->
                        WeaponDamageMenuItems(
                            entry = entry,
                            tagPrefix = "${tagPrefix}_dmg",
                            onDismiss = dismiss,
                            onSelectDamage = onDamage
                        )
                    }
                } else null
            )
        }
    }
}
