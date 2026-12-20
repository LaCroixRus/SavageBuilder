package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.ArmorBodyZone
import com.savagebuilder.app.model.GearHandedness
import com.savagebuilder.app.model.SwadeGearConstructorEngine
import com.savagebuilder.app.model.WeaponAttackSkillOverride
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.ItemModifierParamsTab(
    isWeapon: Boolean,
    isRanged: Boolean,
    isArmor: Boolean,
    isShield: Boolean,
    nameInput: String,
    onNameChange: (String) -> Unit,
    notesInput: String,
    onNotesChange: (String) -> Unit,
    costInput: String,
    onCostChange: (String) -> Unit,
    weightInput: String,
    onWeightChange: (String) -> Unit,
    damageInput: String,
    onDamageChange: (String) -> Unit,
    apInput: String,
    onApChange: (String) -> Unit,
    parryInput: String,
    onParryChange: (String) -> Unit,
    rangeInput: String,
    onRangeChange: (String) -> Unit,
    shotsInput: String,
    onShotsChange: (String) -> Unit,
    rofInput: String,
    onRofChange: (String) -> Unit,
    attackSkillSelected: WeaponAttackSkillOverride,
    onAttackSkillSelect: (WeaponAttackSkillOverride) -> Unit,
    armorInput: String,
    onArmorChange: (String) -> Unit,
    coverageZones: Set<ArmorBodyZone>,
    onToggleCoverageZone: (ArmorBodyZone) -> Unit,
    handednessSelected: GearHandedness?,
    onHandednessSelect: (GearHandedness?) -> Unit,
    minStrSelected: String?,
    onMinStrSelect: (String?) -> Unit,
    showTrademarkWeaponToggle: Boolean = false,
    isTrademarkWeapon: Boolean = false,
    trademarkWeaponBonus: Int = 1,
    onTrademarkWeaponChange: (Boolean) -> Unit = {}
) {
    val lang = LocalAppLanguage.current

    OutlinedTextField(
        value = nameInput,
        onValueChange = onNameChange,
        label = { Text(stringResource(R.string.item_mod_name_label)) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("item_mod_name_input")
    )

    OutlinedTextField(
        value = notesInput,
        onValueChange = onNotesChange,
        label = { Text(stringResource(R.string.item_mod_notes_label)) },
        placeholder = { Text(stringResource(R.string.item_mod_notes_hint)) },
        minLines = 2,
        maxLines = 3,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("item_mod_notes_input")
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = costInput,
            onValueChange = onCostChange,
            label = { Text(stringResource(R.string.item_mod_cost_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .weight(1f)
                .testTag("item_mod_cost_input")
        )
        OutlinedTextField(
            value = weightInput,
            onValueChange = onWeightChange,
            label = { Text(stringResource(R.string.item_mod_weight_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .weight(1f)
                .testTag("item_mod_weight_input")
        )
    }

    if (isWeapon) {
        if (showTrademarkWeaponToggle) {
            Surface(
                color = if (isTrademarkWeapon) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = CutCornerShape(8.dp),
                border = BorderStroke(
                    width = if (isTrademarkWeapon) 1.5.dp else 1.dp,
                    color = if (isTrademarkWeapon) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("item_mod_trademark_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.item_mod_trademark_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(
                                R.string.item_mod_trademark_hint,
                                trademarkWeaponBonus
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isTrademarkWeapon,
                        onCheckedChange = onTrademarkWeaponChange,
                        modifier = Modifier.testTag("item_mod_trademark_switch")
                    )
                }
            }
        }

        OutlinedTextField(
            value = damageInput,
            onValueChange = onDamageChange,
            label = { Text(stringResource(R.string.gear_ctor_damage_label)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("item_mod_damage_input")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = apInput,
                onValueChange = onApChange,
                label = { Text(stringResource(R.string.gear_ctor_ap_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("item_mod_ap_input")
            )
            OutlinedTextField(
                value = parryInput,
                onValueChange = onParryChange,
                label = { Text(stringResource(R.string.gear_ctor_parry_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("item_mod_parry_input")
            )
        }

        if (isRanged) {
            OutlinedTextField(
                value = rangeInput,
                onValueChange = onRangeChange,
                label = { Text(stringResource(R.string.gear_ctor_range_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("item_mod_range_input")
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = shotsInput,
                    onValueChange = onShotsChange,
                    label = { Text(stringResource(R.string.gear_ctor_shots_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("item_mod_shots_input")
                )
                OutlinedTextField(
                    value = rofInput,
                    onValueChange = onRofChange,
                    label = { Text(stringResource(R.string.gear_ctor_rof_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("item_mod_rof_input")
                )
            }
        }

        Text(
            text = stringResource(R.string.item_mod_attack_skill_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            WeaponAttackSkillOverride.entries.forEach { opt ->
                FilterChip(
                    selected = attackSkillSelected == opt,
                    onClick = { onAttackSkillSelect(opt) },
                    label = { Text(opt.title(lang)) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }
    }

    if (isArmor || isShield) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = armorInput,
                onValueChange = onArmorChange,
                label = { Text(stringResource(R.string.gear_ctor_armor_bonus_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("item_mod_armor_input")
            )
            OutlinedTextField(
                value = parryInput,
                onValueChange = onParryChange,
                label = { Text(stringResource(R.string.gear_ctor_parry_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("item_mod_parry_input")
            )
        }
    }

    if (isArmor) {
        Text(
            text = stringResource(R.string.gear_ctor_coverage_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ArmorBodyZone.entries.forEach { zone ->
                val selected = zone in coverageZones
                FilterChip(
                    selected = selected,
                    onClick = { onToggleCoverageZone(zone) },
                    label = { Text(zone.title(lang)) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }
    }

    if (!isArmor) {
        Text(
            text = stringResource(R.string.gear_ctor_handedness_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            GearHandedness.entries.forEach { hand ->
                FilterChip(
                    selected = handednessSelected == hand,
                    onClick = { onHandednessSelect(hand) },
                    label = { Text("${hand.shortLabel(lang)} • ${hand.title(lang)}") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
            FilterChip(
                selected = handednessSelected == null,
                onClick = { onHandednessSelect(null) },
                label = { Text(stringResource(R.string.gear_ctor_handedness_none)) },
                modifier = Modifier.minimumInteractiveComponentSize()
            )
        }

        Text(
            text = stringResource(R.string.gear_ctor_min_str_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SwadeGearConstructorEngine.MIN_STR_OPTIONS.forEach { opt ->
                FilterChip(
                    selected = minStrSelected == opt,
                    onClick = { onMinStrSelect(opt) },
                    label = { Text(opt ?: stringResource(R.string.gear_ctor_min_str_none)) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }
    }
}
