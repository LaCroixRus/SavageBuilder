package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AllyNaturalAttackType
import com.savagebuilder.app.model.AllyNaturalWeapon
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AllyAddNaturalWeaponDialog(
    onAdd: (
        name: String,
        damage: String,
        notes: String,
        attackType: AllyNaturalAttackType,
        damageAttribute: SwadeAttribute?,
        damageDieSides: Int,
        damageFlatBonus: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    var name by remember { mutableStateOf("") }
    var attackType by remember { mutableStateOf(AllyNaturalAttackType.MELEE) }
    var selectedAttr by remember { mutableStateOf<SwadeAttribute?>(null) }
    var attrDropdownExpanded by remember { mutableStateOf(false) }
    var selectedDie by remember { mutableIntStateOf(6) }
    var dieDropdownExpanded by remember { mutableStateOf(false) }
    var bonusText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val flatBonus = remember(bonusText) {
        bonusText.toIntOrNull()?.coerceIn(-20, 99) ?: 0
    }
    val formulaPreview = remember(selectedAttr, selectedDie, flatBonus, lang) {
        AllyNaturalWeapon.formatFormula(selectedAttr, selectedDie, flatBonus, lang)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("ally_add_natural_dialog"),
        title = { Text(stringResource(R.string.ally_add_natural_weapon)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.ally_natural_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ally_nat_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.ally_nat_attack_type_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AllyNaturalAttackType.entries.forEach { type ->
                            FilterChip(
                                selected = attackType == type,
                                onClick = { attackType = type },
                                label = { Text(type.title(lang)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ally_nat_type_${type.id}")
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = attrDropdownExpanded,
                    onExpandedChange = { attrDropdownExpanded = !attrDropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedAttr?.title(lang) ?: stringResource(R.string.ally_nat_attr_none),
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text(stringResource(R.string.ally_nat_attr_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = attrDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("ally_nat_attr_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = attrDropdownExpanded,
                        onDismissRequest = { attrDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ally_nat_attr_none)) },
                            onClick = {
                                selectedAttr = null
                                attrDropdownExpanded = false
                            },
                            modifier = Modifier.testTag("ally_nat_attr_opt_none")
                        )
                        SwadeAttribute.entries.forEach { attr ->
                            DropdownMenuItem(
                                text = { Text(attr.title(lang)) },
                                onClick = {
                                    selectedAttr = attr
                                    attrDropdownExpanded = false
                                },
                                modifier = Modifier.testTag("ally_nat_attr_opt_${attr.name.lowercase()}")
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ExposedDropdownMenuBox(
                        expanded = dieDropdownExpanded,
                        onExpandedChange = { dieDropdownExpanded = !dieDropdownExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = "d$selectedDie",
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text(stringResource(R.string.ally_nat_die_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dieDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("ally_nat_die_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = dieDropdownExpanded,
                            onDismissRequest = { dieDropdownExpanded = false }
                        ) {
                            AllyNaturalWeapon.AVAILABLE_DAMAGE_DICE.forEach { sides ->
                                DropdownMenuItem(
                                    text = { Text("d$sides") },
                                    onClick = {
                                        selectedDie = sides
                                        dieDropdownExpanded = false
                                    },
                                    modifier = Modifier.testTag("ally_nat_die_opt_d$sides")
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = bonusText,
                        onValueChange = { raw ->
                            val cleaned = buildString {
                                raw.forEachIndexed { idx, ch ->
                                    if (ch == '-' && idx == 0) append(ch)
                                    else if (ch.isDigit()) append(ch)
                                }
                            }.take(3)
                            bonusText = cleaned
                        },
                        label = { Text(stringResource(R.string.ally_nat_bonus_label)) },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ally_nat_bonus_input")
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    shape = CutCornerShape(6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.ally_nat_formula_preview, formulaPreview),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("ally_nat_formula_preview")
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(160) },
                    label = { Text(stringResource(R.string.ally_natural_notes_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(name, formulaPreview, notes, attackType, selectedAttr, selectedDie, flatBonus)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("ally_nat_add_confirm_btn")
            ) {
                Text(stringResource(R.string.common_add))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllyAddManualGearDialog(
    onAdd: (
        name: String,
        category: GearCategory,
        qty: Int,
        weightKg: Double,
        damage: String?,
        range: String?,
        ap: Int?,
        rof: Int?,
        shots: Int?,
        armorBonus: Int,
        parryBonus: Int,
        notes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val selectableCats = remember {
        listOf(GearCategory.MELEE, GearCategory.RANGED, GearCategory.ARMOR, GearCategory.SHIELD, GearCategory.MISC)
    }
    var category by remember { mutableStateOf(GearCategory.MELEE) }
    var name by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var weightText by remember { mutableStateOf("0") }
    var damage by remember { mutableStateOf("") }
    var range by remember { mutableStateOf("") }
    var apText by remember { mutableStateOf("") }
    var rofText by remember { mutableStateOf("") }
    var shotsText by remember { mutableStateOf("") }
    var armorText by remember { mutableStateOf("") }
    var parryText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("ally_manual_gear_dialog"),
        title = { Text(stringResource(R.string.ally_manual_gear_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    selectableCats.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.title(lang)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text(stringResource(R.string.ally_manual_gear_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (category == GearCategory.MELEE || category == GearCategory.RANGED) {
                    OutlinedTextField(
                        value = damage,
                        onValueChange = { damage = it.take(40) },
                        label = { Text(stringResource(R.string.ally_manual_gear_damage)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (category == GearCategory.RANGED) {
                        OutlinedTextField(
                            value = range,
                            onValueChange = { range = it.take(30) },
                            label = { Text(stringResource(R.string.ally_manual_gear_range)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = shotsText,
                                onValueChange = { shotsText = it.filter(Char::isDigit).take(4) },
                                label = { Text(stringResource(R.string.ally_manual_gear_shots)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rofText,
                                onValueChange = { rofText = it.filter(Char::isDigit).take(2) },
                                label = { Text(stringResource(R.string.ally_manual_gear_rof)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = apText,
                        onValueChange = { apText = it.filter(Char::isDigit).take(3) },
                        label = { Text(stringResource(R.string.ally_manual_gear_ap)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (category == GearCategory.ARMOR || category == GearCategory.SHIELD) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = armorText,
                            onValueChange = { armorText = it.filter(Char::isDigit).take(2) },
                            label = { Text(stringResource(R.string.ally_manual_gear_armor)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = parryText,
                            onValueChange = { parryText = it.filter { ch -> ch.isDigit() || ch == '-' }.take(3) },
                            label = { Text(stringResource(R.string.ally_manual_gear_parry)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter(Char::isDigit).take(3) },
                        label = { Text(stringResource(R.string.ally_manual_gear_qty)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(6) },
                        label = { Text(stringResource(R.string.ally_manual_gear_weight)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(160) },
                    label = { Text(stringResource(R.string.ally_manual_gear_notes)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        name,
                        category,
                        qtyText.toIntOrNull()?.coerceIn(1, 999) ?: 1,
                        weightText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        damage.ifBlank { null },
                        range.ifBlank { null },
                        apText.toIntOrNull(),
                        rofText.toIntOrNull(),
                        shotsText.toIntOrNull(),
                        armorText.toIntOrNull() ?: 0,
                        parryText.toIntOrNull() ?: 0,
                        notes
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("ally_manual_gear_confirm_btn")
            ) {
                Text(stringResource(R.string.common_add))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}
