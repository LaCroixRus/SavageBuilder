package com.savagebuilder.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.data.LocalizationCatalogState
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.PowerCastOption
import com.savagebuilder.app.model.SwadeDiceRoller
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.model.SwadePowerDef
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnedPowerCard(
    power: SwadePowerDef,
    arcaneSkillName: String,
    arcaneSkillDie: Int,
    arcaneSkillMod: Int,
    availablePp: Int,
    onCast: (cost: Int, optionLabel: String?) -> Unit,
    onRollDamage: (damageSpecOverride: String?, optionLabel: String?, withRaise: Boolean) -> Unit,
    onRemovePower: () -> Unit,
    sourceBadge: ModuleBadgeInfo? = null,
    isEmbedded: Boolean = false
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    var expandedSpoiler by remember(power.id) { mutableStateOf(false) }
    var castMenuExpanded by remember(power.id) { mutableStateOf(false) }
    var damageMenuExpanded by remember(power.id) { mutableStateOf(false) }
    var lastSelectedOption by remember(power.id) { mutableStateOf<PowerCastOption?>(null) }
    var lastSelectedOptionIndex by remember(power.id) { mutableStateOf<Int?>(null) }

    val skillLabel = if (arcaneSkillDie < 4) {
        stringResource(R.string.combat_skill_untrained_label, arcaneSkillName)
    } else {
        val modStr = when {
            arcaneSkillMod > 0 -> " +$arcaneSkillMod"
            arcaneSkillMod < 0 -> " $arcaneSkillMod"
            else -> ""
        }
        "$arcaneSkillName: ${SwadeDie.formatSides(arcaneSkillDie)}$modStr"
    }

    val activeDamageSpec = lastSelectedOption?.damageOverride ?: power.damage(lang)
    val canRollDmg = SwadeDiceRoller.canRollDamage(activeDamageSpec)
    val hasOptionsMenu = power.castOptions.size > 1

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            1.dp,
            if (power.isCombat) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("magic_power_card_${power.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            // Header row: Name, Rank & Type badge, Remove button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = power.name(lang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (sourceBadge != null) {
                            ModuleSourceBadge(badge = sourceBadge)
                        }
                        if (isEmbedded) {
                            EmbeddedTraitBadge()
                        }
                    }
                    if (langCode != LocalizationCatalogState.DEFAULT_LANGUAGE_CODE && power.nameEn.isNotBlank()) {
                        Text(
                            text = power.nameEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onRemovePower,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("magic_power_remove_btn_${power.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.magic_remove_power_cd, power.name(lang)),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Stats & Requirements line (always visible)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = skillLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "• ${stringResource(R.string.magic_param_pp, power.ppCostText(lang))}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (availablePp >= power.ppCost) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
                Text(
                    text = "• ${stringResource(R.string.magic_param_range, power.range(lang))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "• ${stringResource(R.string.magic_param_duration, power.duration(lang))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!activeDamageSpec.isNullOrBlank()) {
                    Text(
                        text = "• ${stringResource(R.string.magic_param_damage, activeDamageSpec)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = stringResource(R.string.magic_reqs_prefix, power.requirements(lang)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = power.summary(lang),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Spoiler for full description & modifiers
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(6.dp))
                    .clickable { expandedSpoiler = !expandedSpoiler }
                    .padding(vertical = 4.dp)
                    .testTag("magic_power_spoiler_btn_${power.id}")
            ) {
                Icon(
                    imageVector = if (expandedSpoiler) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (expandedSpoiler) R.string.magic_spoiler_hide else R.string.magic_spoiler_show
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = expandedSpoiler) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            text = power.description(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val mods = power.modifiers(lang)
                        if (mods.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            Text(
                                text = stringResource(R.string.magic_modifiers_header),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            mods.forEach { modLine ->
                                Text(
                                    text = "• $modLine",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Cast & Damage action buttons (like WeaponsCombatCard)
            val mainActionText = if (power.isCombat) {
                stringResource(R.string.magic_attack_button, power.ppCost)
            } else {
                stringResource(R.string.magic_cast_button, power.ppCost)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (hasOptionsMenu) {
                    Box(modifier = Modifier.weight(if (power.isCombat) 1.06f else 1f)) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("magic_power_cast_btn_${power.id}")
                                        .clickable {
                                            lastSelectedOption = null
                                            lastSelectedOptionIndex = null
                                            onCast(power.ppCost, null)
                                        }
                                        .padding(start = 12.dp, end = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (power.isCombat) Icons.Default.MyLocation else Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = mainActionText,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                VerticalDivider(
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.28f),
                                    modifier = Modifier
                                        .padding(vertical = 10.dp)
                                        .width(1.dp)
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .fillMaxHeight()
                                        .clickable { castMenuExpanded = true }
                                        .testTag("magic_power_cast_menu_${power.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = stringResource(R.string.magic_cast_options_cd),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = castMenuExpanded,
                            onDismissRequest = { castMenuExpanded = false }
                        ) {
                            power.castOptions.forEachIndexed { idx, opt ->
                                val noteSuffix = opt.note(power.id, idx, lang)?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                                val optLabel = opt.label(power.id, idx, lang)
                                val itemTitle = stringResource(
                                    R.string.magic_cast_option_fmt,
                                    optLabel,
                                    opt.ppCost,
                                    noteSuffix
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = itemTitle,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    },
                                    onClick = {
                                        castMenuExpanded = false
                                        lastSelectedOption = opt
                                        lastSelectedOptionIndex = idx
                                        onCast(opt.ppCost, optLabel)
                                    },
                                    modifier = Modifier.testTag("magic_power_cast_option_${power.id}_$idx")
                                )
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            lastSelectedOption = null
                            lastSelectedOptionIndex = null
                            onCast(power.ppCost, null)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("magic_power_cast_btn_${power.id}")
                    ) {
                        Icon(
                            imageVector = if (power.isCombat) Icons.Default.MyLocation else Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(mainActionText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (power.isCombat) {
                    val dmgWeight = if (hasOptionsMenu) 0.94f else 1f
                    if (canRollDmg) {
                        Box(modifier = Modifier.weight(dmgWeight)) {
                            Surface(
                                color = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.primary,
                                shape = CutCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clickable {
                                                val optLabel = lastSelectedOptionIndex?.let { idx ->
                                                    lastSelectedOption?.label(power.id, idx, lang)
                                                } ?: lastSelectedOption?.label(lang)
                                                onRollDamage(activeDamageSpec, optLabel, false)
                                            }
                                            .padding(start = 10.dp, end = 4.dp)
                                            .testTag("magic_power_damage_btn_${power.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Bolt,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${stringResource(R.string.combat_damage_button)} ($activeDamageSpec)",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    VerticalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .padding(vertical = 10.dp)
                                            .width(1.dp)
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .fillMaxHeight()
                                            .clickable { damageMenuExpanded = true }
                                            .testTag("magic_power_damage_menu_${power.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = stringResource(R.string.combat_damage_menu_cd),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = damageMenuExpanded,
                                onDismissRequest = { damageMenuExpanded = false },
                                modifier = Modifier.testTag("magic_power_damage_dropdown_${power.id}")
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.combat_damage_raise_option),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    onClick = {
                                        damageMenuExpanded = false
                                        val optLabel = lastSelectedOptionIndex?.let { idx ->
                                            lastSelectedOption?.label(power.id, idx, lang)
                                        } ?: lastSelectedOption?.label(lang)
                                        onRollDamage(activeDamageSpec, optLabel, true)
                                    },
                                    modifier = Modifier.testTag("magic_power_damage_raise_${power.id}")
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier
                                .weight(dmgWeight)
                                .height(48.dp)
                                .testTag("magic_power_damage_btn_${power.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.combat_no_damage),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
