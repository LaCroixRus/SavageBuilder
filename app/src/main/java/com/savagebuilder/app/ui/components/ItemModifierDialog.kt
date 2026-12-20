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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.savagebuilder.app.R
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearUpgradeKind
import com.savagebuilder.app.model.GearUpgradeModifier
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ItemCustomOverrides
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeArmorZones
import com.savagebuilder.app.model.SwadeGearConstructorEngine
import com.savagebuilder.app.model.SwadeGearModifier
import com.savagebuilder.app.model.WeaponAttackSkillOverride
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource
import kotlin.math.abs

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
    trademarkWeaponBonus: Int = 0
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogGear = remember(entry.catalogGearId) { entry.resolvedCatalogGear() }
    val baseCategory = remember(entry.uid, catalogGear) { catalogGear?.category ?: entry.category }
    val origDisplayName = remember(entry.uid, catalogGear, lang, langCode, locRev) {
        catalogGear?.name(lang) ?: entry.customName
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var splitSingleFromStack by remember(entry.uid, entry.quantity) {
        mutableStateOf(entry.quantity > 1)
    }

    var nameInput by remember(entry.uid) {
        mutableStateOf(entry.overrides?.displayNameOverride ?: origDisplayName)
    }
    var notesInput by remember(entry.uid) {
        mutableStateOf(entry.overrides?.customNotes.orEmpty())
    }
    var damageInput by remember(entry.uid) {
        mutableStateOf(entry.overrides?.damageOverride ?: catalogGear?.damage(lang).orEmpty())
    }
    var rangeInput by remember(entry.uid) {
        mutableStateOf(entry.overrides?.rangeOverride ?: catalogGear?.range(lang).orEmpty())
    }
    var apInput by remember(entry.uid) {
        mutableStateOf((entry.overrides?.apOverride ?: catalogGear?.ap)?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var rofInput by remember(entry.uid) {
        mutableStateOf((entry.overrides?.rofOverride ?: catalogGear?.rof)?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var shotsInput by remember(entry.uid) {
        mutableStateOf((entry.overrides?.shotsOverride ?: catalogGear?.shots)?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var minStrSelected by remember(entry.uid) {
        mutableStateOf(entry.overrides?.minStrOverride ?: catalogGear?.minStr)
    }
    var handednessSelected by remember(entry.uid) {
        mutableStateOf(entry.overrides?.handednessOverride ?: catalogGear?.handedness)
    }
    var attackSkillSelected by remember(entry.uid) {
        mutableStateOf(entry.overrides?.attackSkillOverride ?: WeaponAttackSkillOverride.AUTO)
    }
    var isTrademarkWeaponSelected by remember(entry.uid) {
        mutableStateOf(entry.overrides?.isTrademarkWeapon == true)
    }
    var armorInput by remember(entry.uid) {
        mutableStateOf((entry.overrides?.armorOverride ?: catalogGear?.armorBonus ?: entry.armorBonus).toString())
    }
    var parryInput by remember(entry.uid) {
        mutableStateOf((entry.overrides?.parryOverride ?: catalogGear?.parryBonus ?: entry.parryBonus).toString())
    }
    var coverageZones by remember(entry.uid) {
        val rawCov = entry.overrides?.coverageOverrideRu
            ?: entry.overrides?.coverageOverrideEn
            ?: catalogGear?.coverage(lang)
        mutableStateOf(SwadeArmorZones.parseCoverageZones(rawCov))
    }
    var costInput by remember(entry.uid) {
        mutableStateOf(entry.resolvedUnitCost().toString())
    }
    var weightInput by remember(entry.uid) {
        mutableStateOf(formatInventoryWeight(entry.resolvedUnitWeightKg()))
    }
    var upgrades by remember(entry.uid) {
        mutableStateOf(entry.upgrades)
    }

    var editingUpgrade by remember { mutableStateOf<Pair<Boolean, GearUpgradeModifier>?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val parsedCost = costInput.trim().toIntOrNull()?.coerceAtLeast(0)
    val parsedWeight = weightInput.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }

    val origCost = remember(entry.uid, catalogGear) {
        catalogGear?.cost ?: entry.unitCost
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
    val normalizedWeightInput = weightInput.trim().replace(',', '.')
    val hasWeightInputChanged = normalizedWeightInput != origWeightFormatted

    val draftOverrides = remember(
        nameInput,
        notesInput,
        damageInput,
        rangeInput,
        apInput,
        rofInput,
        shotsInput,
        minStrSelected,
        handednessSelected,
        attackSkillSelected,
        isTrademarkWeaponSelected,
        armorInput,
        parryInput,
        coverageZones,
        parsedCost,
        parsedWeight,
        hasWeightInputChanged,
        origCost,
        origWeight,
        origDisplayName,
        catalogGear,
        entry,
        lang
    ) {
        val cleanName = nameInput.trim().take(80)
        val nameOverride = cleanName.takeIf { it.isNotEmpty() && it != origDisplayName }

        val cleanNotes = notesInput.trim().take(400).takeIf { it.isNotEmpty() }

        val origDamage = catalogGear?.damage(lang).orEmpty()
        val cleanDamage = damageInput.trim().take(40)
        val damageOverride = cleanDamage.takeIf { it.isNotEmpty() && it != origDamage }

        val origRange = catalogGear?.range(lang).orEmpty()
        val cleanRange = rangeInput.trim().replace(Regex("\\s*/\\s*"), "/").take(24)
        val rangeOverride = cleanRange.takeIf { it.isNotEmpty() && it != origRange }

        val parsedAp = apInput.trim().toIntOrNull()?.coerceAtLeast(0)
        val origAp = catalogGear?.ap
        val apOverride = parsedAp?.takeIf { it != (origAp ?: 0) }

        val parsedRof = rofInput.trim().toIntOrNull()?.coerceIn(1, 10)
        val origRof = catalogGear?.rof
        val rofOverride = parsedRof?.takeIf { it != origRof }

        val parsedShots = shotsInput.trim().toIntOrNull()?.coerceAtLeast(0)
        val origShots = catalogGear?.shots
        val shotsOverride = parsedShots?.takeIf { it != (origShots ?: 0) }

        val minStrOverride = minStrSelected?.takeIf { it != catalogGear?.minStr }
        val handednessOverride = handednessSelected?.takeIf { it != catalogGear?.handedness }

        val parsedArmor = armorInput.trim().toIntOrNull()?.coerceAtLeast(0)
        val origArmor = catalogGear?.armorBonus ?: entry.armorBonus
        val armorOverride = parsedArmor?.takeIf { it != origArmor }

        val parsedParry = parryInput.trim().toIntOrNull()
        val origParry = catalogGear?.parryBonus ?: entry.parryBonus
        val parryOverride = parsedParry?.takeIf { it != origParry }

        val origCovZones = SwadeArmorZones.parseCoverageZones(catalogGear?.coverage(lang))
        val (covRu, covEn) = if (baseCategory == GearCategory.ARMOR && coverageZones != origCovZones && coverageZones.isNotEmpty()) {
            SwadeGearConstructorEngine.formatCoveragePair(coverageZones)
        } else {
            null to null
        }

        val costOverride = parsedCost?.takeIf { it != origCost }
        val weightOverride = parsedWeight?.takeIf { hasWeightInputChanged && abs(it - origWeight) > 1e-6 }

        ItemCustomOverrides(
            displayNameOverride = nameOverride,
            customNotes = cleanNotes,
            damageOverride = damageOverride,
            rangeOverride = rangeOverride,
            apOverride = apOverride,
            rofOverride = rofOverride,
            shotsOverride = shotsOverride,
            minStrOverride = minStrOverride,
            handednessOverride = handednessOverride,
            attackSkillOverride = attackSkillSelected,
            coverageOverrideRu = covRu,
            coverageOverrideEn = covEn,
            armorOverride = armorOverride,
            parryOverride = parryOverride,
            costOverride = costOverride,
            weightOverrideKg = weightOverride,
            isTrademarkWeapon = isTrademarkWeaponSelected
        ).takeIf { !it.isEmpty }
    }

    val previewEntry = remember(entry, draftOverrides, upgrades, parsedCost, parsedWeight) {
        entry.copy(
            unitCost = parsedCost ?: entry.unitCost,
            unitWeightKg = parsedWeight ?: entry.unitWeightKg,
            overrides = draftOverrides,
            upgrades = upgrades
        )
    }
    val previewProfile = remember(previewEntry, lang, langCode, locRev) {
        SwadeGearModifier.resolve(previewEntry, lang)
    }

    val isWeapon = baseCategory == GearCategory.MELEE || baseCategory == GearCategory.RANGED
    val isRanged = baseCategory == GearCategory.RANGED
    val isArmor = baseCategory == GearCategory.ARMOR
    val isShield = baseCategory == GearCategory.SHIELD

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

                if (entry.quantity > 1) {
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
                                checked = splitSingleFromStack,
                                onCheckedChange = { splitSingleFromStack = it },
                                modifier = Modifier.testTag("item_mod_split_switch")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(stringResource(R.string.item_mod_tab_params)) },
                        modifier = Modifier.testTag("item_mod_tab_params")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(stringResource(R.string.item_mod_tab_upgrades, upgrades.size)) },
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
                    if (selectedTab == 0) {
                        ItemModifierParamsTab(
                            isWeapon = isWeapon,
                            isRanged = isRanged,
                            isArmor = isArmor,
                            isShield = isShield,
                            nameInput = nameInput,
                            onNameChange = { nameInput = it.take(80) },
                            notesInput = notesInput,
                            onNotesChange = { notesInput = it.take(400) },
                            costInput = costInput,
                            onCostChange = { costInput = it.filter { c -> c.isDigit() }.take(7) },
                            weightInput = weightInput,
                            onWeightChange = { raw ->
                                weightInput = raw.replace(',', '.').filter { c -> c.isDigit() || c == '.' }.take(7)
                            },
                            damageInput = damageInput,
                            onDamageChange = { damageInput = it.take(40) },
                            apInput = apInput,
                            onApChange = { apInput = it.filter { c -> c.isDigit() }.take(3) },
                            parryInput = parryInput,
                            onParryChange = { parryInput = it.filter { c -> c.isDigit() || c == '-' }.take(3) },
                            rangeInput = rangeInput,
                            onRangeChange = { rangeInput = it.take(24) },
                            shotsInput = shotsInput,
                            onShotsChange = { shotsInput = it.filter { c -> c.isDigit() }.take(4) },
                            rofInput = rofInput,
                            onRofChange = { rofInput = it.filter { c -> c.isDigit() }.take(2) },
                            attackSkillSelected = attackSkillSelected,
                            onAttackSkillSelect = { attackSkillSelected = it },
                            armorInput = armorInput,
                            onArmorChange = { armorInput = it.filter { c -> c.isDigit() }.take(3) },
                            coverageZones = coverageZones,
                            onToggleCoverageZone = { zone ->
                                coverageZones = if (zone in coverageZones) coverageZones - zone else coverageZones + zone
                            },
                            handednessSelected = handednessSelected,
                            onHandednessSelect = { handednessSelected = it },
                            minStrSelected = minStrSelected,
                            onMinStrSelect = { minStrSelected = it },
                            showTrademarkWeaponToggle = trademarkWeaponBonus > 0,
                            isTrademarkWeapon = isTrademarkWeaponSelected,
                            trademarkWeaponBonus = trademarkWeaponBonus.coerceAtLeast(1),
                            onTrademarkWeaponChange = { isTrademarkWeaponSelected = it }
                        )
                    } else {
                        Button(
                            onClick = {
                                val defaultKind = when {
                                    isWeapon -> GearUpgradeKind.EXTRA_DAMAGE_DIE
                                    isArmor -> GearUpgradeKind.ARMOR_BONUS
                                    isShield -> GearUpgradeKind.PARRY_BONUS
                                    else -> GearUpgradeKind.FLAT_DAMAGE
                                }
                                editingUpgrade = true to GearUpgradeModifier(kind = defaultKind)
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

                        if (upgrades.isEmpty()) {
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
                            upgrades.forEach { up ->
                                UpgradeModifierCard(
                                    upgrade = up,
                                    lang = lang,
                                    onToggle = { enabled ->
                                        upgrades = upgrades.map { if (it.id == up.id) it.copy(enabled = enabled) else it }
                                    },
                                    onEdit = { editingUpgrade = false to up },
                                    onDelete = { upgrades = upgrades.filterNot { it.id == up.id } }
                                )
                            }
                        }
                    }

                    if (entry.isModified) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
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
                                upgrades,
                                splitSingleFromStack,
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

    val targetUpgradeEdit = editingUpgrade
    if (targetUpgradeEdit != null) {
        val (isNew, initialUpgrade) = targetUpgradeEdit
        UpgradeModifierEditorDialog(
            category = baseCategory,
            isNew = isNew,
            initial = initialUpgrade,
            onConfirm = { savedUpgrade ->
                upgrades = if (isNew) {
                    upgrades + savedUpgrade
                } else {
                    upgrades.map { if (it.id == savedUpgrade.id) savedUpgrade else it }
                }
                editingUpgrade = null
            },
            onDismiss = { editingUpgrade = null }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.item_mod_reset_confirm_title)) },
            text = { Text(stringResource(R.string.item_mod_reset_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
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
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
