package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearHandedness
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeHandRules
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun OneArmRestrictionBanner(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
        shape = CutCornerShape(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("one_arm_restriction_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.combat_one_arm_banner),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
fun HandSlotMiniCard(
    slotTitle: String,
    badgeText: String?,
    badgeIsPositive: Boolean,
    entry: InventoryEntry?,
    isLocked: Boolean,
    lockedLabel: String?,
    onStow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val borderColor = when {
        isLocked -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        entry != null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.68f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    }
    val containerColor = when {
        isLocked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        entry != null -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        color = containerColor,
        shape = CutCornerShape(8.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Text(
                text = slotTitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = if (badgeIsPositive) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    shape = CutCornerShape(4.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = if (badgeIsPositive) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }

            when {
                isLocked -> {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = lockedLabel.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                entry != null -> {
                    Icon(
                        imageVector = handItemIcon(entry),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = entry.displayName(lang),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(CutCornerShape(6.dp))
                            .clickable(
                                role = Role.Button,
                                onClick = onStow
                            )
                            .testTag("hand_stow_${entry.uid}")
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CutCornerShape(6.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Backpack,
                                    contentDescription = stringResource(
                                        R.string.combat_stow_to_belt_cd,
                                        entry.displayName(lang)
                                    ),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.combat_stow_to_belt_btn),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                else -> {
                    Icon(
                        imageVector = Icons.Default.FrontHand,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.combat_hand_empty),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun TwoHandedGripSideCard(
    slotTitle: String,
    badgeText: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        shape = CutCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            Text(
                text = slotTitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Default.FrontHand,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = CutCornerShape(4.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun BothHandsMiniBanner(
    entry: InventoryEntry,
    onStow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        shape = CutCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hand_slot_both")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = handItemIcon(entry),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.combat_hand_both),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = CutCornerShape(4.dp)
                        ) {
                            Text(
                                text = GearHandedness.TWO_HANDED.shortLabel(lang),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = entry.displayName(lang),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onStow,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("hand_stow_${entry.uid}")
            ) {
                Icon(
                    imageVector = Icons.Default.Backpack,
                    contentDescription = stringResource(
                        R.string.combat_stow_to_belt_cd,
                        entry.displayName(lang)
                    ),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun DualAttackActionCard(
    character: SwadeCharacter,
    onRollDualAttack: () -> Unit,
    modifier: Modifier = Modifier,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val ambidextrous = remember(
        character.edgeIds,
        character.ancestryId,
        character.advanceHistory,
        character.halfElfHeritage,
        catalogState.revision
    ) {
        SwadeHandRules.hasAmbidextrous(character)
    }
    val (dualReady, dualReason) = remember(
        character.edgeIds,
        character.hindrances,
        character.ancestryId,
        character.advanceHistory,
        character.halfElfHeritage,
        character.inventoryItems,
        catalogState.revision,
        lang,
        langCode,
        locRev
    ) {
        SwadeHandRules.dualAttackStatus(character, lang)
    }
    val offPenStr = if (ambidextrous) {
        stringResource(R.string.combat_hand_ambidextrous_badge)
    } else {
        stringResource(R.string.combat_hand_off_penalty_badge)
    }

    Surface(
        color = if (dualReady) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = CutCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (dualReady) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dual_attack_action_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Button(
                onClick = onRollDualAttack,
                enabled = dualReady,
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("dual_attack_roll_button")
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.combat_dual_attack_btn),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (dualReady) {
                    stringResource(R.string.combat_dual_attack_ready_hint, offPenStr)
                } else {
                    dualReason.orEmpty()
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (dualReady) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
fun CompactSideHandButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accentPrimary: Boolean = false
) {
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        accentPrimary -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerLow
        accentPrimary -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        accentPrimary -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(CutCornerShape(6.dp))
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Surface(
            color = bgColor,
            shape = CutCornerShape(6.dp),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 34.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = fgColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnBeltGearCard(
    entry: InventoryEntry,
    containerName: String,
    character: SwadeCharacter,
    oneArmActive: Boolean,
    onEquipToHand: (InventoryEntry, EquippedHandState?) -> Unit,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val profile = remember(entry, lang, langCode, locRev, catalogState.revision) { entry.resolvedProfile(lang) }
    val handedness = remember(entry, catalogState.revision) {
        SwadeHandRules.effectiveHandedness(entry) ?: GearHandedness.ONE_HANDED
    }
    val badge = entry.catalogGearId?.let { catalogState.itemBadges[it] }
    val isMissing = entry.catalogGearId != null && entry.catalogGearId !in catalogState.gearMap

    val ammoReq = remember(entry.catalogGearId, lang, langCode, locRev, catalogState.revision) {
        SwadeAmmoRules.requirementForWeapon(entry.catalogGearId, lang)
    }
    val ammoCount = remember(ammoReq, character.inventoryItems, entry.catalogGearId, catalogState.revision) {
        if (ammoReq != null) {
            SwadeAmmoRules.availableCountForWeapon(character.inventoryItems, entry.catalogGearId)
        } else null
    }
    val maxShots = remember(entry, catalogState.revision) { entry.magazineCapacity() }
    val currentMag = if (maxShots != null) entry.effectiveLoadedAmmo() else null

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("belt_row_${entry.uid}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (entry.quantity > 1) "${entry.displayName(lang)} ×${entry.quantity}" else entry.displayName(lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (profile.isModified) {
                        ModifiedGearBadge()
                    }
                    when {
                        badge != null -> ModuleSourceBadge(badge = badge)
                        isMissing -> DisabledModuleBadge()
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CutCornerShape(4.dp)
                    ) {
                        Text(
                            text = handedness.shortLabel(lang),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CutCornerShape(4.dp)
                    ) {
                        Text(
                            text = containerName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (entry.isShield()) {
                        Text(
                            text = stringResource(R.string.combat_shield_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (profile.parryBonus != 0) {
                            Text(
                                text = "• ${stringResource(R.string.inv_item_parry_fmt, profile.parryBonus)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (profile.armorBonus > 0) {
                            Text(
                                text = "• ${stringResource(R.string.inv_item_armor_fmt, profile.armorBonus)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "• ${stringResource(R.string.combat_shield_belt_hint)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        profile.fullDamageText?.takeIf { it.isNotBlank() }?.let { dmg ->
                            Text(
                                text = stringResource(R.string.gear_badge_damage, dmg),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        profile.range?.takeIf { it.isNotBlank() }?.let { rng ->
                            Text(
                                text = stringResource(R.string.combat_inline_range, rng),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (profile.ap != null && profile.ap > 0) {
                            Text(
                                text = stringResource(R.string.combat_inline_ap, profile.ap),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (ammoReq != null && ammoCount != null) {
                            Text(
                                text = stringResource(R.string.combat_inline_ammo_pcs, ammoReq.caliberLabel, ammoCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ammoCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                        }
                        if (maxShots != null && currentMag != null) {
                            Text(
                                text = "• ${stringResource(R.string.combat_weapon_mag_ratio, currentMag, maxShots)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (currentMag == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.End,
                modifier = Modifier.width(96.dp)
            ) {
                if (handedness == GearHandedness.TWO_HANDED) {
                    CompactSideHandButton(
                        text = if (oneArmActive) {
                            stringResource(R.string.combat_hand_locked_one_arm)
                        } else {
                            stringResource(R.string.combat_equip_both_btn)
                        },
                        enabled = !oneArmActive,
                        icon = Icons.Default.FrontHand,
                        accentPrimary = !oneArmActive,
                        onClick = { onEquipToHand(entry, EquippedHandState.BOTH_HANDS) },
                        modifier = Modifier.testTag("belt_equip_both_${entry.uid}")
                    )
                } else {
                    CompactSideHandButton(
                        text = stringResource(R.string.combat_equip_main_btn),
                        accentPrimary = true,
                        onClick = { onEquipToHand(entry, EquippedHandState.MAIN_HAND) },
                        modifier = Modifier.testTag("belt_equip_main_${entry.uid}")
                    )
                    CompactSideHandButton(
                        text = stringResource(R.string.combat_equip_off_btn),
                        enabled = !oneArmActive,
                        onClick = { onEquipToHand(entry, EquippedHandState.OFF_HAND) },
                        modifier = Modifier.testTag("belt_equip_off_${entry.uid}")
                    )
                }
            }
        }
    }
}

private fun handItemIcon(entry: InventoryEntry): ImageVector = when {
    entry.isShield() -> Icons.Default.Shield
    entry.resolvedCategory() == GearCategory.RANGED -> Icons.Default.MyLocation
    entry.resolvedCategory() == GearCategory.MELEE -> Icons.Default.Bolt
    else -> Icons.Default.PanTool
}
