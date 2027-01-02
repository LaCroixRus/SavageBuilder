package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearUpgradeKind
import com.savagebuilder.app.model.GearUpgradeModifier
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ItemCustomOverrides
import com.savagebuilder.app.model.LoadedAmmoSnapshot
import com.savagebuilder.app.model.SwadeAmmoPresets
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeAmmoVariantEngine
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeGearModifier
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemModifierDialog(
    entry: InventoryEntry,
    onSave: (
        overrides: ItemCustomOverrides?,
        upgrades: List<GearUpgradeModifier>,
        splitSingleFromStack: Boolean,
        newCost: Int?,
        newWeightKg: Double?
    ) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    trademarkWeaponBonus: Int = 0,
    characterInventory: List<InventoryEntry> = emptyList(),
    character: SwadeCharacter? = null
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val catalogGear = remember(entry.catalogGearId, character, catalogState.revision) {
        entry.resolvedCatalogGear(character)
    }
    val baseCategory = remember(entry.uid, catalogGear) { catalogGear?.category ?: entry.category }
    val origDisplayName = remember(entry.uid, catalogGear, lang, langCode, locRev) {
        catalogGear?.name(lang) ?: entry.customName
    }

    val form = rememberItemModifierFormState(
        entry = entry,
        catalogGear = catalogGear,
        origDisplayName = origDisplayName,
        lang = lang
    )
    val isAmmo = baseCategory == GearCategory.AMMO
    LaunchedEffect(entry.uid, entry.quantity, isAmmo) {
        form.splitSingleFromStack = entry.quantity > 1 && !isAmmo
    }

    val ammoPackSize = remember(entry.uid, entry.isAmmoNormalized, catalogGear, character) {
        if (entry.isAmmoNormalized && catalogGear?.category == GearCategory.AMMO) {
            SwadeAmmoRules.ammoPackSize(catalogGear.id, character).coerceAtLeast(1)
        } else {
            1
        }
    }
    val basePackOrUnitCost = remember(entry.uid, catalogGear) {
        catalogGear?.cost ?: entry.unitCost
    }
    val origCost = remember(entry.uid, basePackOrUnitCost, ammoPackSize, isAmmo, entry.isAmmoNormalized) {
        if (isAmmo && entry.isAmmoNormalized && catalogGear != null) {
            SwadeAmmoPresets.computePackAwareCost(basePackOrUnitCost, ammoPackSize, 1)
        } else {
            basePackOrUnitCost
        }
    }
    val isShotgun12GAmmo = remember(entry.catalogGearId, catalogGear, character) {
        SwadeAmmoPresets.isShotgun12GAmmo(
            catalogGearId = entry.catalogGearId,
            shotgunProfileMode = catalogGear?.ammoModifiers?.shotgunProfileMode
        )
    }
    val origWeight = remember(entry.uid, entry.isAmmoNormalized, catalogGear) {
        if (catalogGear != null) {
            val packSize = if (entry.isAmmoNormalized && catalogGear.category == GearCategory.AMMO) {
                SwadeAmmoRules.ammoPackSize(catalogGear.id).coerceAtLeast(1)
            } else {
                1
            }
            catalogGear.weightKg / packSize
        } else {
            entry.unitWeightKg
        }
    }
    val origWeightFormatted = remember(origWeight) { formatInventoryWeight(origWeight) }

    val draftOverrides = remember(
        form.nameInput,
        form.notesInput,
        form.damageInput,
        form.rangeInput,
        form.apInput,
        form.rofInput,
        form.shotsInput,
        form.minStrSelected,
        form.handednessSelected,
        form.attackSkillSelected,
        form.isTrademarkWeaponSelected,
        form.armorInput,
        form.parryInput,
        form.coverageZones,
        form.ammoGearIdsOverride,
        form.costInput,
        form.weightInput,
        origCost,
        origWeight,
        origWeightFormatted,
        origDisplayName,
        catalogGear,
        entry,
        baseCategory,
        lang
    ) {
        form.buildOverrides(
            entry = entry,
            catalogGear = catalogGear,
            baseCategory = baseCategory,
            origDisplayName = origDisplayName,
            origCost = origCost,
            origWeight = origWeight,
            origWeightFormatted = origWeightFormatted,
            lang = lang
        )
    }

    val parsedCost = form.parsedCost
    val parsedWeight = form.parsedWeight
    val previewEntry = remember(entry, draftOverrides, form.upgrades, parsedCost, parsedWeight) {
        entry.copy(
            unitCost = parsedCost ?: entry.unitCost,
            unitWeightKg = parsedWeight ?: entry.unitWeightKg,
            overrides = draftOverrides,
            upgrades = form.upgrades
        )
    }
    val previewProfile = remember(previewEntry, lang, langCode, locRev) {
        SwadeGearModifier.resolve(previewEntry, lang)
    }

    val isWeapon = baseCategory == GearCategory.MELEE || baseCategory == GearCategory.RANGED
    val isRanged = baseCategory == GearCategory.RANGED
    val isArmor = baseCategory == GearCategory.ARMOR
    val isShield = baseCategory == GearCategory.SHIELD
    val ammoCatalogItems = remember(isRanged, catalogState.revision) {
        if (isRanged) SwadeCatalog.gear.filter { it.category == GearCategory.AMMO }
        else emptyList()
    }
    val userAmmoVariants = remember(isRanged, characterInventory, character, lang, langCode, locRev, catalogState.revision) {
        if (!isRanged || characterInventory.isEmpty()) {
            emptyList()
        } else {
            val grouped = linkedMapOf<String, Pair<LoadedAmmoSnapshot, Int>>()
            characterInventory.forEach { item ->
                if (item.quantity <= 0) return@forEach
                val gid = item.catalogGearId?.takeIf { it.isNotBlank() } ?: return@forEach
                if (item.resolvedCategory() != GearCategory.AMMO) return@forEach
                val snap = SwadeAmmoVariantEngine.snapshotForAmmoEntry(item, lang, character) ?: return@forEach
                if (!SwadeAmmoVariantEngine.isModifiedVariant(snap, lang, character)) return@forEach
                val rounds = if (item.isAmmoNormalized) item.quantity
                else item.quantity * SwadeAmmoRules.ammoPackSize(gid, character)
                if (rounds <= 0) return@forEach
                val existing = grouped[snap.variantKey]
                grouped[snap.variantKey] = if (existing == null) {
                    snap to rounds
                } else {
                    existing.first to (existing.second + rounds)
                }
            }
            grouped.values
                .map { (snap, count) ->
                    AmmoVariantOption(
                        snapshot = snap,
                        availableCount = count,
                        isDefaultCatalog = false
                    )
                }
                .sortedBy { it.displayName.lowercase() }
        }
    }
    val catalogDefaultAmmoIds = remember(catalogGear) {
        catalogGear?.ammoGearIds.orEmpty().filter { it.isNotBlank() }.distinct()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = CutCornerShape(14.dp),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .heightIn(max = 760.dp)
                .testTag("item_modifier_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.item_mod_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                ItemModifierSummaryHeader(
                    previewProfile = previewProfile,
                    lang = lang,
                    trademarkWeaponBonus = trademarkWeaponBonus
                )

                if (entry.quantity > 1 && !isAmmo) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.item_mod_split_stack, entry.quantity),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = form.splitSingleFromStack,
                                onCheckedChange = { form.splitSingleFromStack = it },
                                modifier = Modifier.testTag("item_mod_split_switch")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                PrimaryTabRow(
                    selectedTabIndex = form.selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = form.selectedTab == 0,
                        onClick = { form.selectedTab = 0 },
                        text = { Text(stringResource(R.string.item_mod_tab_params)) },
                        modifier = Modifier.testTag("item_mod_tab_params")
                    )
                    Tab(
                        selected = form.selectedTab == 1,
                        onClick = { form.selectedTab = 1 },
                        text = { Text(stringResource(R.string.item_mod_tab_upgrades, form.upgrades.size)) },
                        modifier = Modifier.testTag("item_mod_tab_upgrades")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (form.selectedTab == 0) {
                        ItemModifierParamsTab(
                            isWeapon = isWeapon,
                            isRanged = isRanged,
                            isArmor = isArmor,
                            isShield = isShield,
                            isAmmo = isAmmo,
                            nameInput = form.nameInput,
                            onNameChange = { form.nameInput = it.take(80) },
                            notesInput = form.notesInput,
                            onNotesChange = { form.notesInput = it.take(400) },
                            costInput = form.costInput,
                            onCostChange = { form.costInput = it.filter { c -> c.isDigit() }.take(7) },
                            weightInput = form.weightInput,
                            onWeightChange = { raw ->
                                form.weightInput = raw.replace(',', '.').filter { c -> c.isDigit() || c == '.' }.take(7)
                            },
                            damageInput = form.damageInput,
                            onDamageChange = { form.damageInput = it.take(40) },
                            apInput = form.apInput,
                            onApChange = { form.apInput = it.filter { c -> c.isDigit() }.take(3) },
                            parryInput = form.parryInput,
                            onParryChange = { form.parryInput = it.filter { c -> c.isDigit() || c == '-' }.take(3) },
                            rangeInput = form.rangeInput,
                            onRangeChange = { form.rangeInput = it.take(24) },
                            shotsInput = form.shotsInput,
                            onShotsChange = { form.shotsInput = it.filter { c -> c.isDigit() }.take(4) },
                            rofInput = form.rofInput,
                            onRofChange = { form.rofInput = it.filter { c -> c.isDigit() }.take(2) },
                            attackSkillSelected = form.attackSkillSelected,
                            onAttackSkillSelect = { form.attackSkillSelected = it },
                            armorInput = form.armorInput,
                            onArmorChange = { form.armorInput = it.filter { c -> c.isDigit() }.take(3) },
                            coverageZones = form.coverageZones,
                            onToggleCoverageZone = form::toggleCoverageZone,
                            handednessSelected = form.handednessSelected,
                            onHandednessSelect = { form.handednessSelected = it },
                            minStrSelected = form.minStrSelected,
                            onMinStrSelect = { form.minStrSelected = it },
                            showTrademarkWeaponToggle = trademarkWeaponBonus > 0,
                            isTrademarkWeapon = form.isTrademarkWeaponSelected,
                            trademarkWeaponBonus = trademarkWeaponBonus.coerceAtLeast(1),
                            onTrademarkWeaponChange = { form.isTrademarkWeaponSelected = it },
                            ammoCatalogItems = ammoCatalogItems,
                            userAmmoVariants = userAmmoVariants,
                            catalogDefaultAmmoIds = catalogDefaultAmmoIds,
                            ammoGearIdsOverride = form.ammoGearIdsOverride,
                            character = character,
                            onToggleAmmoGearId = { id -> form.toggleAmmoGearId(id, catalogDefaultAmmoIds) },
                            onResetAmmoGearIds = form::resetAmmoGearIdsOverride,
                            ammoCatalogGearId = entry.catalogGearId,
                            isShotgun12GAmmo = isShotgun12GAmmo,
                            selectedAmmoPresetId = form.selectedAmmoPresetId,
                            onSelectAmmoPreset = { preset ->
                                form.applyAmmoPreset(
                                    preset = preset,
                                    baseName = origDisplayName,
                                    basePackOrUnitCost = basePackOrUnitCost,
                                    packSize = ammoPackSize,
                                    isShotgun12G = isShotgun12GAmmo,
                                    lang = lang
                                )
                            }
                        )
                    } else {
                        Button(
                            onClick = {
                                val defaultKind = when {
                                    isAmmo -> GearUpgradeKind.AP_BONUS
                                    isWeapon -> GearUpgradeKind.EXTRA_DAMAGE_DIE
                                    isArmor -> GearUpgradeKind.ARMOR_BONUS
                                    isShield -> GearUpgradeKind.PARRY_BONUS
                                    else -> GearUpgradeKind.FLAT_DAMAGE
                                }
                                form.editingUpgrade = true to GearUpgradeModifier(kind = defaultKind)
                            },
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("item_mod_add_upgrade_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.item_mod_add_upgrade_btn))
                        }

                        if (form.upgrades.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CutCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.item_mod_upgrades_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            form.upgrades.forEach { up ->
                                UpgradeModifierCard(
                                    upgrade = up,
                                    lang = lang,
                                    onToggle = { enabled -> form.toggleUpgrade(up.id, enabled) },
                                    onEdit = { form.editingUpgrade = false to up },
                                    onDelete = { form.deleteUpgrade(up.id) }
                                )
                            }
                        }
                    }

                    if (entry.isModified) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        OutlinedButton(
                            onClick = { form.showResetConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("item_mod_reset_btn")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.item_mod_reset_btn))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("item_mod_cancel_btn")
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val saveCost = if (draftOverrides?.costOverride != null) parsedCost else origCost
                            val saveWeight = if (draftOverrides?.weightOverrideKg != null) parsedWeight else origWeight
                            onSave(
                                draftOverrides,
                                form.upgrades,
                                if (isAmmo) false else form.splitSingleFromStack,
                                saveCost,
                                saveWeight
                            )
                        },
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("item_mod_save_btn")
                    ) {
                        Text(stringResource(R.string.common_save))
                    }
                }
            }
        }
    }

    val targetUpgradeEdit = form.editingUpgrade
    if (targetUpgradeEdit != null) {
        val (isNew, initialUpgrade) = targetUpgradeEdit
        UpgradeModifierEditorDialog(
            category = baseCategory,
            isNew = isNew,
            initial = initialUpgrade,
            onConfirm = { savedUpgrade -> form.saveUpgrade(isNew, savedUpgrade) },
            onDismiss = { form.editingUpgrade = null }
        )
    }

    if (form.showResetConfirm) {
        AlertDialog(
            onDismissRequest = { form.showResetConfirm = false },
            title = { Text(stringResource(R.string.item_mod_reset_confirm_title)) },
            text = { Text(stringResource(R.string.item_mod_reset_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        form.showResetConfirm = false
                        onReset()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("item_mod_reset_confirm_btn")
                ) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { form.showResetConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
