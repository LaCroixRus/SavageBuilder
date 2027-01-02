package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AmmoPresetDef
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.ArmorBodyZone
import com.savagebuilder.app.model.GearHandedness
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeAmmoVariantEngine
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeGearConstructorEngine
import com.savagebuilder.app.model.SwadeGearDef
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
    isAmmo: Boolean = false,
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
    onTrademarkWeaponChange: (Boolean) -> Unit = {},
    ammoCatalogItems: List<SwadeGearDef> = emptyList(),
    userAmmoVariants: List<AmmoVariantOption> = emptyList(),
    catalogDefaultAmmoIds: List<String> = emptyList(),
    ammoGearIdsOverride: List<String>? = null,
    character: SwadeCharacter? = null,
    onToggleAmmoGearId: (String) -> Unit = {},
    onResetAmmoGearIds: () -> Unit = {},
    ammoCatalogGearId: String? = null,
    isShotgun12GAmmo: Boolean = false,
    selectedAmmoPresetId: String? = null,
    onSelectAmmoPreset: (AmmoPresetDef?) -> Unit = {}
) {
    val lang = LocalAppLanguage.current

    if (isAmmo) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
            shape = CutCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.item_mod_ammo_stack_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(10.dp)
            )
        }
        AmmoPresetDropdown(
            selectedPresetId = selectedAmmoPresetId,
            catalogGearId = ammoCatalogGearId,
            isShotgun12G = isShotgun12GAmmo,
            onSelectPreset = onSelectAmmoPreset,
            testTagPrefix = "item_mod_ammo_preset"
        )
    }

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

        if (isRanged && (ammoCatalogItems.isNotEmpty() || userAmmoVariants.isNotEmpty())) {
            val activeIds = ammoGearIdsOverride ?: catalogDefaultAmmoIds
            val activeIdSet = remember(activeIds) { activeIds.toSet() }
            var ammoDropdownExpanded by remember { mutableStateOf(false) }
            val selectedNames = remember(activeIds, ammoCatalogItems, userAmmoVariants, lang) {
                val catalogMap = ammoCatalogItems.associateBy { it.id }
                val userNameById = userAmmoVariants.associate { it.catalogGearId to it.displayName }
                activeIds.mapNotNull { id ->
                    catalogMap[id]?.let { SwadeAmmoRules.ammoCleanName(it, lang) }
                        ?: userNameById[id]
                }
            }
            val summaryText = when {
                ammoGearIdsOverride == null ->
                    stringResource(R.string.item_mod_compat_ammo_summary_default, activeIds.size)
                activeIds.isEmpty() ->
                    stringResource(R.string.item_mod_compat_ammo_summary_none)
                selectedNames.isNotEmpty() ->
                    stringResource(R.string.item_mod_compat_ammo_summary_selected, selectedNames.joinToString(", "))
                else ->
                    stringResource(R.string.item_mod_compat_ammo_summary_selected, activeIds.size.toString())
            }
            val dropdownCd = stringResource(R.string.item_mod_compat_ammo_dropdown_cd)
            val dropdownShape = CutCornerShape(8.dp)

            Text(
                text = stringResource(R.string.item_mod_compat_ammo_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.item_mod_compat_ammo_custom_hint, activeIds.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = dropdownShape,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (ammoDropdownExpanded) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clip(dropdownShape)
                        .clickable(role = Role.DropdownList) { ammoDropdownExpanded = true }
                        .semantics { contentDescription = dropdownCd }
                        .testTag("item_mod_compat_ammo_dropdown")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (activeIds.isEmpty() && ammoGearIdsOverride != null) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = ammoDropdownExpanded,
                    onDismissRequest = { ammoDropdownExpanded = false },
                    modifier = Modifier
                        .widthIn(min = 260.dp, max = 380.dp)
                        .heightIn(max = 360.dp)
                        .testTag("item_mod_compat_ammo_menu")
                ) {
                    val isDefault = ammoGearIdsOverride == null
                    DropdownMenuItem(
                        leadingIcon = {
                            if (isDefault) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Spacer(modifier = Modifier.size(18.dp))
                            }
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.item_mod_compat_ammo_catalog_default),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isDefault) FontWeight.Bold else FontWeight.Medium,
                                color = if (isDefault) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        },
                        onClick = {
                            onResetAmmoGearIds()
                            ammoDropdownExpanded = false
                        },
                        modifier = Modifier.testTag("item_mod_ammo_reset_default")
                    )

                    if (ammoCatalogItems.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.item_mod_compat_ammo_modules_section),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            },
                            enabled = false,
                            onClick = {}
                        )
                        ammoCatalogItems.forEach { ammo ->
                            val selected = ammo.id in activeIdSet
                            val cleanName = SwadeAmmoRules.ammoCleanName(ammo, lang)
                            val modBadge = remember(ammo.id) { SwadeCatalog.badgeForItem(ammo.id) }
                            val baseMods = remember(ammo.id, character) {
                                SwadeAmmoVariantEngine.catalogBaseModifiers(ammo.id, character)
                            }
                            val modSummary = remember(baseMods, lang) {
                                baseMods.summaryText(lang, includeShotgunMode = true)
                            }
                            DropdownMenuItem(
                                leadingIcon = {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.size(18.dp))
                                    }
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = cleanName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (modBadge != null) {
                                                Text(
                                                    text = modBadge.badgeText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        if (modSummary.isNotBlank()) {
                                            Text(
                                                text = modSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                },
                                onClick = { onToggleAmmoGearId(ammo.id) },
                                modifier = Modifier.testTag("item_mod_compat_ammo_${ammo.id}")
                            )
                        }
                    }

                    if (userAmmoVariants.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.item_mod_compat_ammo_user_section),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            },
                            enabled = false,
                            onClick = {}
                        )
                        userAmmoVariants.forEachIndexed { idx, opt ->
                            val selected = opt.catalogGearId in activeIdSet
                            val qtyLabel = stringResource(R.string.weapon_ammo_dropdown_qty, opt.availableCount)
                            val modSummary = remember(opt.modifiers, lang) {
                                opt.modifiers.summaryText(lang, includeShotgunMode = false)
                            }
                            DropdownMenuItem(
                                leadingIcon = {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.size(18.dp))
                                    }
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = opt.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.tertiary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Text(
                                                text = qtyLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (modSummary.isNotBlank()) {
                                            Text(
                                                text = modSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                },
                                onClick = { onToggleAmmoGearId(opt.catalogGearId) },
                                modifier = Modifier.testTag("item_mod_compat_ammo_user_$idx")
                            )
                        }
                    }
                }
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

    if (!isArmor && !isAmmo) {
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
