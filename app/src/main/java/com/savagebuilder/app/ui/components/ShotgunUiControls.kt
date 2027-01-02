package com.savagebuilder.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ResolvedGearProfile
import com.savagebuilder.app.model.ShotgunAmmoType
import com.savagebuilder.app.model.ShotgunProfileMode
import com.savagebuilder.app.model.SwadeAmmoVariantEngine
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.model.parseRangeTriple
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

/**
 * Shared badge showing the full hand state above equipped weapon titles:
 * "Ведущая рука", "Вторая рука (−2 к атаке)" / "Вторая рука (Амбидекстр: 0)", or "В обеих руках".
 */
@Composable
internal fun EquippedHandBadge(
    handState: EquippedHandState,
    ambidextrous: Boolean,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val isPenalizedOffHand = handState == EquippedHandState.OFF_HAND && !ambidextrous
    val label = when (handState) {
        EquippedHandState.OFF_HAND -> {
            val penLabel = if (ambidextrous) {
                stringResource(R.string.combat_hand_ambidextrous_badge)
            } else {
                stringResource(R.string.combat_hand_off_penalty_full_badge)
            }
            "${handState.title(lang)} ($penLabel)"
        }
        else -> handState.title(lang)
    }
    Surface(
        color = if (isPenalizedOffHand) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        shape = CutCornerShape(4.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isPenalizedOffHand) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

/**
 * Unified art-deco button displaying the swap-arrows icon and the active shotgun ammo type
 * (without the "+2" suffix; the +2 Shooting bonus remains active in combat rules).
 * Maintains a full 48.dp minimum interactive touch target.
 */
@Composable
internal fun ShotgunAmmoSwitchButton(
    entry: InventoryEntry,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val ammoType = SwadeShotgunRules.effectiveAmmoType(entry)
    val isBuckshot = ammoType == ShotgunAmmoType.BUCKSHOT
    val label = ammoType.shortLabel(lang)
    val cd = stringResource(R.string.shotgun_switch_ammo_cd, label)
    val containerColor = if (isBuckshot) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (isBuckshot) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val borderColor = if (isBuckshot) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
    }
    val shape = CutCornerShape(6.dp)
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = cd }
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Art-deco badge displaying fixed shotgun ammo type (e.g. blunderbuss) without the "+2" suffix.
 */
@Composable
internal fun ShotgunAmmoBadge(
    entry: InventoryEntry,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val ammoType = SwadeShotgunRules.effectiveAmmoType(entry)
    val isBuckshot = ammoType == ShotgunAmmoType.BUCKSHOT
    val label = ammoType.shortLabel(lang)
    val borderColor = if (isBuckshot) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
    }
    Surface(
        color = if (isBuckshot) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        },
        shape = CutCornerShape(6.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.testTag("weapon_shotgun_ammo_badge_${entry.uid}")
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isBuckshot) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

/**
 * Unified art-deco ammo type dropdown button for ALL ranged weapons (including shotguns).
 * Lists only compatible ammo variants currently present in character inventory, grouped across containers.
 * Falls back to a static chip when the weapon has only one/no choice and is a shotgun or uses modified ammo.
 */
@Composable
internal fun WeaponAmmoDropdownButton(
    entry: InventoryEntry,
    inventoryItems: List<InventoryEntry>,
    character: SwadeCharacter? = null,
    onSelectAmmoVariant: (AmmoVariantOption) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val usesShotgunBallistics = remember(
        entry.catalogGearId,
        entry.loadedAmmoTypeId,
        entry.loadedAmmoSnapshot,
        catalogState.revision
    ) {
        SwadeShotgunRules.usesShotgunBallistics(entry)
    }
    val isFixedBuckshot = remember(entry.catalogGearId, catalogState.revision) {
        SwadeShotgunRules.isFixedBuckshotShotgun(entry)
    }
    if (isFixedBuckshot) {
        ShotgunAmmoBadge(entry = entry, modifier = modifier)
        return
    }

    val activeSnap = remember(
        entry.catalogGearId,
        entry.loadedAmmoTypeId,
        entry.loadedAmmoSnapshot,
        entry.overrides?.ammoGearIdsOverride,
        lang,
        catalogState.revision
    ) {
        SwadeAmmoVariantEngine.resolveActiveSnapshot(entry, lang, character)
    }
    val variants = remember(
        inventoryItems,
        entry.catalogGearId,
        entry.overrides?.ammoGearIdsOverride,
        lang,
        catalogState.revision
    ) {
        SwadeAmmoVariantEngine.availableVariantsForWeapon(inventoryItems, entry, lang, character)
    }
    if (activeSnap == null && variants.isEmpty()) return

    val isModified = remember(activeSnap, lang, catalogState.revision) {
        SwadeAmmoVariantEngine.isModifiedVariant(activeSnap, lang, character)
    }
    val isSlugMode = SwadeShotgunRules.effectiveProfileMode(entry) == ShotgunProfileMode.SLUGS
    val useAccentTertiary = isSlugMode || isModified
    val label = activeSnap?.displayName ?: variants.firstOrNull()?.displayName.orEmpty()
    val canOpenDropdown = variants.size >= 2 ||
        (variants.size == 1 && variants.first().variantKey != activeSnap?.variantKey)
    var expanded by remember(entry.uid) { mutableStateOf(false) }
    LaunchedEffect(canOpenDropdown) {
        if (!canOpenDropdown && expanded) {
            expanded = false
        }
    }

    val containerColor = if (useAccentTertiary) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (useAccentTertiary) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val borderColor = if (useAccentTertiary) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = if (canOpenDropdown) 0.85f else 0.7f)
    } else {
        MaterialTheme.colorScheme.secondary.copy(alpha = if (canOpenDropdown) 0.85f else 0.7f)
    }
    val shape = CutCornerShape(6.dp)
    val cd = stringResource(R.string.weapon_ammo_dropdown_cd, entry.displayName(lang))

    // Keep DropdownMenu mounted in a persistent Box so dismissing on selection never destroys
    // its Popup window mid-transaction when canOpenDropdown flips to false.
    Box(modifier = modifier) {
        if (!canOpenDropdown) {
            if (usesShotgunBallistics || isModified) {
                Surface(
                    color = containerColor,
                    contentColor = contentColor,
                    shape = shape,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.testTag("weapon_ammo_badge_${entry.uid}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        } else {
            Surface(
                color = containerColor,
                contentColor = contentColor,
                shape = shape,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(shape)
                    .clickable(role = Role.DropdownList, onClick = { expanded = true })
                    .semantics { contentDescription = cd }
                    .testTag(testTag)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(start = 7.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        DropdownMenu(
            expanded = expanded && canOpenDropdown,
            onDismissRequest = { expanded = false },
            modifier = Modifier.testTag("${testTag}_menu")
        ) {
            variants.forEachIndexed { idx, opt ->
                val isActive = opt.variantKey == activeSnap?.variantKey
                val modSummary = remember(opt.modifiers, lang) {
                    opt.modifiers.summaryText(lang, includeShotgunMode = false)
                }
                val qtyLabel = stringResource(R.string.weapon_ammo_dropdown_qty, opt.availableCount)
                DropdownMenuItem(
                    leadingIcon = {
                        if (isActive) {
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
                                    text = opt.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
                            if (opt.modifiers.hasCombatBonuses && modSummary.isNotBlank()) {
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
                    onClick = {
                        expanded = false
                        if (!isActive) {
                            onSelectAmmoVariant(opt)
                        }
                    },
                    modifier = Modifier.testTag("${testTag}_opt_$idx")
                )
            }
        }
    }
}

/**
 * Art-deco toggle switching a double-barrel shotgun between Single barrel and Both barrels (Дуплет).
 * Kept toggleable even when loaded shells drop below 2 so the player can roll double-barrel damage
 * right after emptying both barrels (0/2).
 */
@Composable
internal fun DoubleBarrelModeToggle(
    doubleBarrelMode: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val singleLabel = stringResource(R.string.shotgun_fire_mode_single)
    val doubleLabel = stringResource(R.string.shotgun_fire_mode_double)
    val currentLabel = if (doubleBarrelMode) doubleLabel else singleLabel
    val cd = stringResource(R.string.shotgun_fire_mode_toggle_cd, currentLabel)
    val bgColor by animateColorAsState(
        targetValue = if (doubleBarrelMode) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = 160),
        label = "doubleBarrelBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (doubleBarrelMode) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 160),
        label = "doubleBarrelFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (doubleBarrelMode) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        },
        animationSpec = tween(durationMillis = 160),
        label = "doubleBarrelBorder"
    )
    val shape = CutCornerShape(6.dp)
    Surface(
        color = bgColor,
        contentColor = fgColor,
        shape = shape,
        border = BorderStroke(if (doubleBarrelMode) 1.25.dp else 1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(role = Role.Switch, onClick = onToggle)
            .semantics { contentDescription = cd }
            .testTag(testTag)
    ) {
        Text(
            text = currentLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (doubleBarrelMode) FontWeight.Bold else FontWeight.SemiBold,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

/**
 * Shared Reload button that replaces the Attack button when magazine reaches 0/N.
 */
@Composable
internal fun EmptyMagazineReloadButton(
    entry: InventoryEntry,
    currentMag: Int,
    maxShots: Int,
    canReload: Boolean,
    hasReserveAmmo: Boolean,
    onReload: () -> Unit,
    reloadTag: String,
    modifier: Modifier = Modifier,
    magTextTag: String? = null,
    compact: Boolean = false
) {
    val lang = LocalAppLanguage.current
    val borderColor = MaterialTheme.colorScheme.error.copy(alpha = if (canReload) 0.9f else 0.55f)
    val text = if (hasReserveAmmo) {
        stringResource(R.string.weapon_reload_empty_btn, currentMag, maxShots)
    } else {
        stringResource(R.string.weapon_reload_no_ammo)
    }
    OutlinedButton(
        onClick = onReload,
        enabled = canReload,
        shape = CutCornerShape(if (compact) 6.dp else 8.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.error,
            disabledContentColor = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(horizontal = if (compact) 8.dp else 10.dp),
        modifier = modifier
            .height(48.dp)
            .testTag(reloadTag)
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = stringResource(R.string.combat_weapon_reload_cd, entry.displayName(lang)),
            modifier = Modifier.size(if (compact) 16.dp else 18.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (magTextTag != null) Modifier.testTag(magTextTag) else Modifier
        )
    }
}

/**
 * Shared dropdown items for ranged attack menu: range bands (filtered for buckshot),
 * honoring the active double-barrel firing mode toggle.
 */
@Composable
internal fun WeaponAttackRangeMenuItems(
    entry: InventoryEntry,
    profile: ResolvedGearProfile,
    tagPrefix: String,
    doubleBarrelMode: Boolean = false,
    onDismiss: () -> Unit,
    onSelectAttack: (CombatRangeBand, Boolean) -> Unit
) {
    val lang = LocalAppLanguage.current
    val parsedRanges = remember(profile.range) { parseRangeTriple(profile.range) }
    val allowedBands = remember(entry.catalogGearId, entry.loadedAmmoTypeId, entry.loadedAmmoSnapshot) {
        SwadeShotgunRules.allowedRangeBands(entry)
    }
    val useDoubleBarrel = doubleBarrelMode && SwadeShotgunRules.isDoubleBarrel(entry)
    val canFireDoubleNow = SwadeShotgunRules.canFireDoubleBarrel(entry)
    val doubleSuffix = stringResource(R.string.shotgun_double_barrel_range_attack_suffix)

    if (useDoubleBarrel && !canFireDoubleNow) {
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.shotgun_double_barrel_need_two_hint),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error
                )
            },
            enabled = false,
            onClick = {},
            modifier = Modifier.testTag("${tagPrefix}_double_barrel_hint_${entry.uid}")
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }

    allowedBands.forEach { band ->
        val distHint = parsedRanges?.let { (s, m, l) ->
            when (band) {
                CombatRangeBand.SHORT -> stringResource(R.string.combat_range_short_hint, s)
                CombatRangeBand.MEDIUM -> stringResource(R.string.combat_range_medium_hint, s + 1, m)
                CombatRangeBand.LONG -> stringResource(R.string.combat_range_long_hint, m + 1, l)
                CombatRangeBand.EXTREME -> stringResource(R.string.combat_range_extreme_hint, l)
            }
        }
        val penStr = if (band.penalty == 0) "0" else "−${-band.penalty}"
        val baseTitle = if (distHint != null) {
            "${band.title(lang)} ($distHint) • $penStr"
        } else {
            "${band.title(lang)} ($penStr)"
        }
        val itemTitle = if (useDoubleBarrel) "$baseTitle • $doubleSuffix" else baseTitle
        val itemEnabled = !useDoubleBarrel || canFireDoubleNow
        DropdownMenuItem(
            text = {
                Text(
                    text = itemTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = when {
                        useDoubleBarrel && itemEnabled -> FontWeight.Bold
                        band == CombatRangeBand.SHORT -> FontWeight.Medium
                        else -> FontWeight.SemiBold
                    },
                    color = when {
                        !itemEnabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        useDoubleBarrel -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            },
            enabled = itemEnabled,
            onClick = {
                onDismiss()
                onSelectAttack(band, useDoubleBarrel)
            },
            modifier = Modifier.testTag(
                if (useDoubleBarrel) "${tagPrefix}_range_db_${band.id}_${entry.uid}"
                else "${tagPrefix}_range_${band.id}_${entry.uid}"
            )
        )
    }
}

/**
 * Shared dropdown items for weapon damage menu: up to 6 concise entries for buckshot
 * (switched between Single barrel and Both barrels (+4) via the firing-mode toggle).
 */
@Composable
internal fun WeaponDamageMenuItems(
    entry: InventoryEntry,
    tagPrefix: String,
    doubleBarrelMode: Boolean = false,
    onDismiss: () -> Unit,
    onSelectDamage: (withRaise: Boolean, rangeBandOverride: CombatRangeBand?, doubleBarrel: Boolean) -> Unit
) {
    val isBuckshot = SwadeShotgunRules.effectiveProfileMode(entry) == ShotgunProfileMode.BUCKSHOT
    val isDoubleBarrel = SwadeShotgunRules.isDoubleBarrel(entry)
    val useDoubleBarrel = doubleBarrelMode && isDoubleBarrel

    when {
        isBuckshot && useDoubleBarrel -> {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_double_barrel_damage_short_opt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium) },
                onClick = { onDismiss(); onSelectDamage(false, CombatRangeBand.SHORT, true) },
                modifier = Modifier.testTag("${tagPrefix}_db_dmg_short_${entry.uid}")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_double_barrel_damage_medium_opt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium) },
                onClick = { onDismiss(); onSelectDamage(false, CombatRangeBand.MEDIUM, true) },
                modifier = Modifier.testTag("${tagPrefix}_db_dmg_medium_${entry.uid}")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_double_barrel_damage_long_opt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium) },
                onClick = { onDismiss(); onSelectDamage(false, CombatRangeBand.LONG, true) },
                modifier = Modifier.testTag("${tagPrefix}_db_dmg_long_${entry.uid}")
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_double_barrel_damage_short_raise_opt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onSelectDamage(true, CombatRangeBand.SHORT, true) },
                modifier = Modifier.testTag("${tagPrefix}_db_dmg_short_raise_${entry.uid}")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_double_barrel_damage_medium_raise_opt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onSelectDamage(true, CombatRangeBand.MEDIUM, true) },
                modifier = Modifier.testTag("${tagPrefix}_db_dmg_medium_raise_${entry.uid}")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_double_barrel_damage_long_raise_opt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onSelectDamage(true, CombatRangeBand.LONG, true) },
                modifier = Modifier.testTag("${tagPrefix}_db_dmg_long_raise_${entry.uid}")
            )
        }
        isBuckshot -> {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_damage_short_opt), style = MaterialTheme.typography.bodyMedium) },
                onClick = { onDismiss(); onSelectDamage(false, CombatRangeBand.SHORT, false) },
                modifier = Modifier.testTag("${tagPrefix}_dmg_short_${entry.uid}")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_damage_medium_opt), style = MaterialTheme.typography.bodyMedium) },
                onClick = { onDismiss(); onSelectDamage(false, CombatRangeBand.MEDIUM, false) },
                modifier = Modifier.testTag("${tagPrefix}_dmg_medium_${entry.uid}")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_damage_long_opt), style = MaterialTheme.typography.bodyMedium) },
                onClick = { onDismiss(); onSelectDamage(false, CombatRangeBand.LONG, false) },
                modifier = Modifier.testTag("${tagPrefix}_dmg_long_${entry.uid}")
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_damage_short_raise_opt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                onClick = { onDismiss(); onSelectDamage(true, CombatRangeBand.SHORT, false) },
                modifier = Modifier.testTag("${tagPrefix}_dmg_short_raise_${entry.uid}")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_damage_medium_raise_opt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                onClick = { onDismiss(); onSelectDamage(true, CombatRangeBand.MEDIUM, false) },
                modifier = Modifier.testTag("${tagPrefix}_dmg_medium_raise_${entry.uid}")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shotgun_damage_long_raise_opt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                onClick = { onDismiss(); onSelectDamage(true, CombatRangeBand.LONG, false) },
                modifier = Modifier.testTag("${tagPrefix}_dmg_long_raise_${entry.uid}")
            )
        }
        useDoubleBarrel -> {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.shotgun_double_barrel_damage),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                onClick = { onDismiss(); onSelectDamage(false, null, true) },
                modifier = Modifier.testTag("${tagPrefix}_double_barrel_dmg_${entry.uid}")
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.shotgun_double_barrel_damage_raise),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                onClick = { onDismiss(); onSelectDamage(true, null, true) },
                modifier = Modifier.testTag("${tagPrefix}_double_barrel_dmg_raise_${entry.uid}")
            )
        }
        else -> {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.combat_damage_raise_option),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                onClick = { onDismiss(); onSelectDamage(true, null, false) },
                modifier = Modifier.testTag("${tagPrefix}_raise_${entry.uid}")
            )
        }
    }
}
