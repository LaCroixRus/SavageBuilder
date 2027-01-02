package com.savagebuilder.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeGearDef
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GearDetailsBlock(
    entry: InventoryEntry,
    catalogGear: SwadeGearDef?,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val profile = entry.resolvedProfile(lang)
    val sourceBadge = entry.catalogGearId?.let { catalogState.itemBadges[it] }
    val isCatalogMissing = entry.catalogGearId != null && entry.catalogGearId !in catalogState.gearMap
    val categoryLabel = buildString {
        append(entry.resolvedCategory().title(lang))
        val group = catalogGear?.group(lang).orEmpty()
        if (group.isNotBlank()) append(" • $group")
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = categoryLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (profile.isModified) {
            ModifiedGearBadge()
        }
        when {
            sourceBadge != null -> ModuleSourceBadge(badge = sourceBadge)
            isCatalogMissing -> DisabledModuleBadge()
        }
    }

    val isNormAmmo = entry.isAmmoNormalized && entry.resolvedCategory() == GearCategory.AMMO
    val statBadges = buildList {
        if (isNormAmmo) {
            val packSize = SwadeAmmoRules.ammoPackSize(entry.catalogGearId)
            add(stringResource(R.string.gear_detail_qty_pcs, entry.quantity))
            val unitCost = entry.resolvedUnitCost()
            if (unitCost > 0) add(stringResource(R.string.gear_detail_pack_price, packSize, unitCost))
            val totalWeight = entry.resolvedUnitWeightKg() * entry.quantity
            if (totalWeight > 0.0) {
                add(
                    stringResource(
                        R.string.gear_detail_weight_pcs,
                        entry.quantity,
                        formatInventoryWeight(totalWeight)
                    )
                )
            }
        } else {
            add(stringResource(R.string.gear_detail_qty, entry.quantity))
            val unitCost = entry.resolvedUnitCost()
            if (unitCost > 0) add(stringResource(R.string.gear_detail_price, unitCost))
            val unitWeight = entry.resolvedUnitWeightKg()
            if (unitWeight > 0.0) {
                add(stringResource(R.string.gear_detail_weight, formatInventoryWeight(unitWeight)))
            }
        }
        profile.fullDamageText?.takeIf { it.isNotBlank() && it != "—" }?.let { dmg ->
            add(stringResource(R.string.gear_badge_damage, dmg))
        }
        profile.range?.takeIf { it.isNotBlank() }?.let { rng ->
            add(stringResource(R.string.gear_badge_range, rng))
        }
        profile.ap?.takeIf { it > 0 }?.let { ap ->
            add(stringResource(R.string.gear_badge_ap, ap))
        }
        profile.rof?.takeIf { it > 0 }?.let { rof ->
            add(stringResource(R.string.gear_badge_rof, rof))
        }
        profile.shots?.takeIf { it > 0 }?.let { shots ->
            add(stringResource(R.string.gear_badge_shots, shots))
        }
        profile.minStr?.takeIf { it.isNotBlank() }?.let { ms ->
            add(stringResource(R.string.gear_badge_min_str, ms))
        }
        if (profile.armorBonus > 0) add(stringResource(R.string.gear_badge_armor, profile.armorBonus))
        if (profile.parryBonus != 0) add(stringResource(R.string.gear_badge_parry, profile.parryBonus))
        profile.coverage(lang)?.takeIf { it.isNotBlank() }?.let { cov ->
            add(stringResource(R.string.gear_badge_coverage, cov))
        }
        profile.handedness?.let { hand ->
            add(hand.shortLabel(lang))
        }
    }

    if (statBadges.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            statBadges.forEach { badge ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CutCornerShape(5.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }

    if (profile.activeUpgrades.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            profile.activeUpgrades.forEach { up ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    shape = CutCornerShape(5.dp)
                ) {
                    Text(
                        text = up.summaryText(lang),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }

    val description = profile.notes
        ?.takeIf { it.isNotBlank() }
        ?: if (entry.catalogGearId == null) {
            stringResource(R.string.inv_custom_item_desc)
        } else {
            null
        }

    if (description != null) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = CutCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
}

@Composable
fun PaceWithRunTile(
    pace: Int,
    runningDieSides: Int,
    onRollRunning: () -> Unit,
    modifier: Modifier = Modifier,
    runningModifier: Int = 0
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.48f),
                MaterialTheme.shapes.medium
            )
            .artDecoInnerFrame(
                lineColor = MaterialTheme.colorScheme.outline,
                inset = 3.dp,
                cutSize = 6.dp,
                alpha = 0.32f
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(R.string.sheet_stat_pace).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$pace",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (runningModifier < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                val runModSuffix = when {
                    runningModifier > 0 -> " +$runningModifier"
                    runningModifier < 0 -> " −${-runningModifier}"
                    else -> ""
                }
                Text(
                    text = stringResource(R.string.combat_running_label, runningDieSides, runModSuffix),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (runningModifier < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRollRunning,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("roll_running_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                    contentDescription = stringResource(R.string.combat_roll_running_cd, pace, runningDieSides)
                )
            }
        }
    }
}
