package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.model.DamageElementType
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearUpgradeKind
import com.savagebuilder.app.model.GearUpgradeModifier
import com.savagebuilder.app.model.ResolvedGearProfile
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource
import java.util.UUID

@Composable
fun ModifiedGearBadge(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = CutCornerShape(4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
        modifier = modifier.testTag("gear_modified_badge")
    ) {
        Text(
            text = stringResource(R.string.gear_mod_badge),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun TrademarkWeaponBadge(
    bonus: Int = 1,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CutCornerShape(4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
        modifier = modifier.testTag("weapon_trademark_badge")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = stringResource(R.string.weapon_trademark_badge, bonus),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun StatMiniTag(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = CutCornerShape(4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemModifierSummaryHeader(
    previewProfile: ResolvedGearProfile,
    lang: AppLanguage,
    trademarkWeaponBonus: Int = 0
) {
    val activeTmBonus = if (previewProfile.isTrademarkWeapon && trademarkWeaponBonus > 0) {
        trademarkWeaponBonus
    } else {
        0
    }
    val effectiveParry = previewProfile.parryBonus + activeTmBonus
    val effectiveAttack = previewProfile.attackBonus + activeTmBonus

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CutCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = previewProfile.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                if (activeTmBonus > 0) {
                    TrademarkWeaponBadge(
                        bonus = activeTmBonus,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                if (previewProfile.isModified) {
                    ModifiedGearBadge(
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (effectiveAttack != 0) {
                    StatMiniTag(text = stringResource(R.string.gear_badge_attack, effectiveAttack))
                }
                previewProfile.fullDamageText?.let { dmg ->
                    StatMiniTag(text = stringResource(R.string.gear_badge_damage, dmg))
                }
                previewProfile.range?.let { rng ->
                    StatMiniTag(text = stringResource(R.string.gear_badge_range, rng))
                }
                previewProfile.ap?.let { ap ->
                    StatMiniTag(text = stringResource(R.string.gear_badge_ap, ap))
                }
                previewProfile.shots?.let { shots ->
                    StatMiniTag(text = stringResource(R.string.gear_badge_shots, shots))
                }
                if (previewProfile.armorBonus > 0) {
                    StatMiniTag(text = stringResource(R.string.gear_badge_armor, previewProfile.armorBonus))
                }
                if (effectiveParry != 0) {
                    StatMiniTag(text = stringResource(R.string.gear_badge_parry, effectiveParry))
                }
                previewProfile.handedness?.let { h ->
                    StatMiniTag(text = h.shortLabel(lang))
                }
            }
        }
    }
}

@Composable
internal fun UpgradeModifierCard(
    upgrade: GearUpgradeModifier,
    lang: AppLanguage,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val elementLabel = upgrade.elementLabel(lang)
    Surface(
        color = if (upgrade.enabled) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        shape = CutCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (upgrade.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upgrade_card_${upgrade.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            if (elementLabel != null) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CutCornerShape(2.dp))
                        .background(Color(upgrade.damageType.badgeColorHex))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = upgrade.summaryText(lang),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (upgrade.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = upgrade.kind.title(lang),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = upgrade.enabled,
                onCheckedChange = onToggle
            )
            IconButton(
                onClick = onEdit,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(R.string.item_mod_upgrade_edit_title),
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.common_delete),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UpgradeModifierEditorDialog(
    category: GearCategory,
    isNew: Boolean,
    initial: GearUpgradeModifier,
    onConfirm: (GearUpgradeModifier) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val allowedKinds = remember(category) {
        when (category) {
            GearCategory.MELEE,
            GearCategory.RANGED -> listOf(
                GearUpgradeKind.EXTRA_DAMAGE_DIE,
                GearUpgradeKind.FLAT_DAMAGE,
                GearUpgradeKind.DAMAGE_DIE_STEP,
                GearUpgradeKind.ATTACK_BONUS,
                GearUpgradeKind.AP_BONUS,
                GearUpgradeKind.MAGAZINE_BONUS,
                GearUpgradeKind.PARRY_BONUS
            )
            GearCategory.AMMO -> listOf(
                GearUpgradeKind.AP_BONUS,
                GearUpgradeKind.FLAT_DAMAGE,
                GearUpgradeKind.DAMAGE_DIE_STEP,
                GearUpgradeKind.ATTACK_BONUS
            )
            GearCategory.ARMOR -> listOf(
                GearUpgradeKind.ARMOR_BONUS,
                GearUpgradeKind.PARRY_BONUS
            )
            GearCategory.SHIELD -> listOf(
                GearUpgradeKind.PARRY_BONUS,
                GearUpgradeKind.ARMOR_BONUS,
                GearUpgradeKind.EXTRA_DAMAGE_DIE,
                GearUpgradeKind.FLAT_DAMAGE,
                GearUpgradeKind.ATTACK_BONUS
            )
            else -> GearUpgradeKind.entries
        }
    }

    var kind by remember {
        mutableStateOf(if (initial.kind in allowedKinds) initial.kind else allowedKinds.first())
    }
    var label by remember { mutableStateOf(initial.label) }
    var valueText by remember { mutableStateOf(initial.value.toString()) }
    var dieCount by remember { mutableIntStateOf(initial.dieCount.coerceIn(1, 6)) }
    var dieSides by remember { mutableIntStateOf(initial.dieSides.coerceIn(4, 20)) }
    var damageType by remember { mutableStateOf(initial.damageType) }
    var customDamageType by remember { mutableStateOf(initial.customDamageType) }

    val supportsElement = category == GearCategory.AMMO ||
        kind == GearUpgradeKind.EXTRA_DAMAGE_DIE ||
        kind == GearUpgradeKind.FLAT_DAMAGE
    val parsedValue = valueText.trim().toIntOrNull() ?: 1

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isNew) R.string.item_mod_upgrade_dialog_title
                    else R.string.item_mod_upgrade_edit_title
                )
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.item_mod_upgrade_kind_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allowedKinds.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(k.title(lang)) },
                            leadingIcon = if (kind == k) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("upgrade_kind_${k.id}")
                        )
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(50) },
                    label = { Text(stringResource(R.string.item_mod_upgrade_label)) },
                    placeholder = { Text(stringResource(R.string.item_mod_upgrade_label_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upgrade_label_input")
                )

                if (kind == GearUpgradeKind.EXTRA_DAMAGE_DIE) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.item_mod_upgrade_dice_count),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { dieCount = (dieCount - 1).coerceAtLeast(1) },
                                enabled = dieCount > 1,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = null)
                            }
                            Text(
                                text = "$dieCount",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { dieCount = (dieCount + 1).coerceAtMost(6) },
                                enabled = dieCount < 6,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.item_mod_upgrade_die_sides),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(4, 6, 8, 10, 12).forEach { sides ->
                            FilterChip(
                                selected = dieSides == sides,
                                onClick = { dieSides = sides },
                                label = { Text("d$sides") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("upgrade_die_d$sides")
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it.filter { c -> c.isDigit() || c == '-' }.take(4) },
                        label = { Text(stringResource(R.string.item_mod_upgrade_value_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upgrade_value_input")
                    )
                }

                if (supportsElement) {
                    Text(
                        text = stringResource(R.string.item_mod_upgrade_element_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DamageElementType.entries.forEach { el ->
                            FilterChip(
                                selected = damageType == el,
                                onClick = { damageType = el },
                                label = { Text(el.title(lang)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("upgrade_element_${el.id}")
                            )
                        }
                    }

                    if (damageType == DamageElementType.CUSTOM) {
                        OutlinedTextField(
                            value = customDamageType,
                            onValueChange = { customDamageType = it.take(32) },
                            label = { Text(stringResource(R.string.item_mod_upgrade_custom_element_label)) },
                            placeholder = { Text(stringResource(R.string.item_mod_upgrade_custom_element_hint)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upgrade_custom_element_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = GearUpgradeModifier(
                        id = if (isNew) UUID.randomUUID().toString() else initial.id,
                        label = label.trim(),
                        kind = kind,
                        value = parsedValue,
                        dieCount = dieCount,
                        dieSides = dieSides,
                        damageType = if (supportsElement) damageType else DamageElementType.NONE,
                        customDamageType = if (supportsElement && damageType == DamageElementType.CUSTOM) {
                            customDamageType.trim()
                        } else "",
                        enabled = initial.enabled
                    )
                    onConfirm(result)
                },
                modifier = Modifier.testTag("upgrade_save_btn")
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
