package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AllyNaturalAttackType
import com.savagebuilder.app.model.AllyNaturalWeapon
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.NaturalWeaponDef
import com.savagebuilder.app.model.ResolvedGearProfile
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeAmmoVariantEngine
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeNaturalWeapons
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

private data class QuickHeldWeaponInfo(
    val entry: InventoryEntry,
    val profile: ResolvedGearProfile,
    val displayName: String,
    val meta: String,
    val damageEnabled: Boolean,
    val currentMag: Int?,
    val maxShots: Int?,
    val canReload: Boolean,
    val hasReserveAmmo: Boolean
)

@Composable
internal fun AllySummaryCard(
    ally: SwadeAlly,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onUpdateWounds: (Long) -> Unit,
    onToggleShaken: (Boolean) -> Unit,
    onToggleDistracted: (Boolean) -> Unit,
    onToggleVulnerable: (Boolean) -> Unit,
    onRollWeaponAttack: (InventoryEntry, CombatRangeBand, Boolean) -> Unit,
    onRollWeaponDamage: (InventoryEntry, Boolean, CombatRangeBand?, Boolean) -> Unit,
    onReloadWeapon: (InventoryEntry) -> Unit = {},
    onSwitchShotgunAmmo: (InventoryEntry) -> Unit = {},
    onSelectAmmoVariant: (InventoryEntry, AmmoVariantOption) -> Unit = { _, _ -> },
    onRollRacialNaturalAttack: (NaturalWeaponDef) -> Unit,
    onRollRacialNaturalDamage: (NaturalWeaponDef, Boolean) -> Unit,
    onRollCustomNaturalAttack: (AllyNaturalWeapon) -> Unit,
    onRollCustomNaturalDamage: (AllyNaturalWeapon, Boolean) -> Unit,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val c = ally.character
    val derivedKey = remember(c, ally.isWildCard) {
        SwadeCalculator.derivedStatsCacheKey(c, ally.isWildCard)
    }
    val derived = remember(derivedKey) {
        SwadeCalculator.calculateDerivedStats(c, ally.isWildCard)
    }
    val rank = SwadeRank.fromId(c.rank)
    val ancestryName = remember(
        catalogState.revision,
        c.ancestryId,
        c.ancestrySnapshot?.contentHash,
        c.useEmbeddedAncestrySnapshot,
        lang
    ) {
        SwadeCatalog.resolveAncestry(c).name(lang)
    }
    val weaponSummary = remember(c.inventoryItems, catalogState.revision, lang) {
        val held = mutableListOf<QuickHeldWeaponInfo>()
        var totalWeapons = 0
        c.inventoryItems.forEach { entry ->
            if (entry.quantity <= 0 || !entry.isWeapon()) return@forEach
            totalWeapons++
            if (entry.isHeldInHand() && held.size < 2) {
                val profile = entry.resolvedProfile(lang, c)
                val usesShotgunBallistics = SwadeShotgunRules.usesShotgunBallistics(entry)
                val magCap = entry.magazineCapacity()
                val loaded = entry.effectiveLoadedAmmo()
                val currentMag = if (magCap != null) (loaded ?: magCap) else null
                val activeSnap = SwadeAmmoVariantEngine.resolveActiveSnapshot(entry, lang, c)
                val ammoCount = when {
                    activeSnap != null -> SwadeAmmoVariantEngine.availableCountForVariant(
                        c.inventoryItems,
                        activeSnap.variantKey,
                        lang,
                        c
                    )
                    usesShotgunBallistics -> SwadeShotgunRules.availableAmmoForActiveType(c.inventoryItems, entry, lang, c)
                    SwadeAmmoRules.requirementForWeaponEntry(entry, lang, c) != null ->
                        SwadeAmmoRules.availableCountForWeapon(c.inventoryItems, entry.catalogGearId)
                    else -> null
                }
                val hasReserve = ammoCount == null || ammoCount > 0
                val canReload = magCap != null && currentMag != null && currentMag < magCap && hasReserve
                val damageDisplay = if (usesShotgunBallistics) {
                    SwadeShotgunRules.damageDisplaySummary(entry)
                } else {
                    profile.fullDamageText?.takeIf { it.isNotBlank() } ?: profile.baseDamage
                }
                val meta = buildList {
                    damageDisplay?.takeIf { it.isNotBlank() }?.let { add(it) }
                    profile.ap?.takeIf { it > 0 }?.let { add("AP $it") }
                    if (magCap != null && currentMag != null) add("$currentMag/$magCap")
                    if (ammoCount != null && activeSnap != null && (usesShotgunBallistics || SwadeAmmoVariantEngine.isModifiedVariant(activeSnap, lang, c))) {
                        add("${activeSnap.displayName}: $ammoCount")
                    }
                }.joinToString(" • ")
                held.add(
                    QuickHeldWeaponInfo(
                        entry = entry,
                        profile = profile,
                        displayName = profile.displayName,
                        meta = meta,
                        damageEnabled = !damageDisplay.isNullOrBlank(),
                        currentMag = currentMag,
                        maxShots = magCap,
                        canReload = canReload,
                        hasReserveAmmo = hasReserve
                    )
                )
            }
        }
        held to (totalWeapons - held.size).coerceAtLeast(0)
    }
    val heldWeapons = weaponSummary.first
    val extraStowedWeapons = weaponSummary.second
    val racialNaturals = remember(
        catalogState.revision,
        c.ancestryId,
        c.ancestrySnapshot?.contentHash,
        c.useEmbeddedAncestrySnapshot,
        lang
    ) {
        SwadeNaturalWeapons.forCharacter(c)
    }
    val hasAnyQuickWeapon = heldWeapons.isNotEmpty() || racialNaturals.isNotEmpty() || ally.customNaturalWeapons.isNotEmpty()
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = CutCornerShape(10.dp),
        border = BorderStroke(
            width = if (ally.isOutOfAction) 1.5.dp else 1.dp,
            color = when {
                ally.isOutOfAction -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                ally.isWildCard -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("ally_card_${ally.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = c.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = if (ally.isWildCard) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = CutCornerShape(4.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (ally.isWildCard) R.string.ally_role_wild_card
                                    else R.string.ally_role_extra
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ally.isWildCard) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val subtitle = remember(ancestryName, c.concept, rank, lang) {
                        buildList {
                            add(ancestryName)
                            if (c.concept.isNotBlank()) add(c.concept)
                            add(rank.title(lang))
                        }.joinToString(" • ")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_card_menu_${ally.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.ally_menu_cd)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ally_card_open)) },
                            onClick = { menuExpanded = false; onOpen() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ally_card_duplicate)) },
                            onClick = { menuExpanded = false; onDuplicate() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ally_card_delete), color = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }

            val armorSuffix = if (derived.armor > 0) " (${derived.armor})" else ""
            val statusLine = buildList {
                add("${stringResource(R.string.ally_stat_pace)} ${derived.pace}")
                add("${stringResource(R.string.ally_stat_parry)} ${derived.parry}")
                add("${stringResource(R.string.ally_stat_toughness)} ${derived.toughness}$armorSuffix")
                if (ally.isWildCard) add(stringResource(R.string.ally_bennies_short, c.bennies.toInt()))
            }.joinToString(" • ")
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            if (ally.isOutOfAction || c.fatigue > 0L) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (ally.isOutOfAction) {
                        Text(
                            text = stringResource(R.string.ally_out_of_action),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (c.fatigue > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            shape = CutCornerShape(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ally_fatigue_badge, c.fatigue.toInt()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            AllyQuickStatusGrid(
                allyId = ally.id,
                wounds = c.wounds,
                maxWounds = derived.maxWounds,
                shaken = c.shaken,
                distracted = c.distracted,
                vulnerable = c.vulnerable,
                onUpdateWounds = onUpdateWounds,
                onToggleShaken = onToggleShaken,
                onToggleDistracted = onToggleDistracted,
                onToggleVulnerable = onToggleVulnerable
            )

            if (hasAnyQuickWeapon || extraStowedWeapons > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    heldWeapons.forEach { info ->
                        AllyCardQuickWeaponRow(
                            title = info.displayName,
                            meta = info.meta,
                            tagPrefix = "ally_card_wpn_${ally.id}_${info.entry.uid}",
                            damageEnabled = info.damageEnabled,
                            entry = info.entry,
                            profile = info.profile,
                            ambidextrous = com.savagebuilder.app.model.SwadeHandRules.hasAmbidextrous(c),
                            currentMag = info.currentMag,
                            maxShots = info.maxShots,
                            canReload = info.canReload,
                            hasReserveAmmo = info.hasReserveAmmo,
                            onAttack = { band, doubleBarrel ->
                                onRollWeaponAttack(info.entry, band, doubleBarrel)
                            },
                            onDamage = { raise, rangeOverride, doubleBarrel ->
                                onRollWeaponDamage(info.entry, raise, rangeOverride, doubleBarrel)
                            },
                            onReload = { onReloadWeapon(info.entry) },
                            onSwitchShotgunAmmo = { onSwitchShotgunAmmo(info.entry) },
                            inventoryItems = c.inventoryItems,
                            character = c,
                            onSelectAmmoVariant = { opt -> onSelectAmmoVariant(info.entry, opt) }
                        )
                    }
                    racialNaturals.forEach { nw ->
                        val meta = listOf(stringResource(R.string.ally_natural_short_badge), nw.damage(lang))
                            .joinToString(" • ")
                        AllyCardQuickWeaponRow(
                            title = nw.name(lang),
                            meta = meta,
                            tagPrefix = "ally_card_rnw_${ally.id}_${nw.id}",
                            onAttack = { _, _ -> onRollRacialNaturalAttack(nw) },
                            onDamage = { raise, _, _ -> onRollRacialNaturalDamage(nw, raise) }
                        )
                    }
                    ally.customNaturalWeapons.forEach { nw ->
                        val meta = buildList {
                            if (nw.attackType != AllyNaturalAttackType.MELEE) {
                                add(nw.attackType.shortTitle(lang))
                            } else {
                                add(stringResource(R.string.ally_natural_short_badge))
                            }
                            add(nw.damage)
                        }.joinToString(" • ")
                        AllyCardQuickWeaponRow(
                            title = nw.name,
                            meta = meta,
                            tagPrefix = "ally_card_cnw_${ally.id}_${nw.id}",
                            onAttack = { _, _ -> onRollCustomNaturalAttack(nw) },
                            onDamage = { raise, _, _ -> onRollCustomNaturalDamage(nw, raise) }
                        )
                    }
                    if (extraStowedWeapons > 0) {
                        Text(
                            text = stringResource(R.string.ally_more_weapons_hint, extraStowedWeapons),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
