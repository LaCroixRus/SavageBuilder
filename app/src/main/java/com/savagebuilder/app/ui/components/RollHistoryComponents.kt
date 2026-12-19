package com.savagebuilder.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.DualHandRollSummary
import com.savagebuilder.app.model.RollHistoryEntry
import com.savagebuilder.app.model.RollKind
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RollHistoryTopBarButton(
    history: List<RollHistoryEntry>,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var expandedEntryIds by remember { mutableStateOf(emptySet<String>()) }

    Box(modifier = modifier) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = CutCornerShape(8.dp),
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = if (history.isNotEmpty()) 0.65f else 0.35f)
            ),
            modifier = Modifier
                .padding(end = 6.dp)
                .testTag("topbar_roll_history_button_container")
        ) {
            IconButton(
                onClick = {
                    if (menuExpanded) {
                        menuExpanded = false
                        expandedEntryIds = emptySet()
                    } else {
                        menuExpanded = true
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("topbar_roll_history_button")
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = stringResource(R.string.roll_history_button_cd),
                    tint = if (history.isNotEmpty()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = {
                menuExpanded = false
                expandedEntryIds = emptySet()
            },
            offset = DpOffset(x = 0.dp, y = 4.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = CutCornerShape(10.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)),
            modifier = Modifier
                .widthIn(min = 290.dp, max = 360.dp)
                .testTag("roll_history_popover")
        ) {
            RollHistoryPopoverContent(
                history = history,
                expandedEntryIds = expandedEntryIds,
                onToggleEntry = { id ->
                    expandedEntryIds = if (id in expandedEntryIds) {
                        expandedEntryIds - id
                    } else {
                        expandedEntryIds + id
                    }
                }
            )
        }
    }
}

@Composable
private fun RollHistoryPopoverContent(
    history: List<RollHistoryEntry>,
    expandedEntryIds: Set<String>,
    onToggleEntry: (String) -> Unit
) {
    val scrollState = rememberScrollState()
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val timeFormatter = remember(lang, langCode) { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.roll_history_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("roll_history_popover_title")
            )
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        )

        if (history.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp, horizontal = 12.dp)
                    .testTag("roll_history_empty_state")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(ArtDecoOctagonShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            ArtDecoOctagonShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Casino,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = stringResource(R.string.roll_history_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(scrollState)
                    .testTag("roll_history_list")
            ) {
                history.forEachIndexed { index, entry ->
                    val formattedTime = remember(entry.id, entry.timestampMs) {
                        if (entry.timestampMs > 0L) timeFormatter.format(Date(entry.timestampMs)) else null
                    }
                    RollHistoryEntryCard(
                        index = index,
                        entry = entry,
                        formattedTime = formattedTime,
                        isExpanded = entry.id in expandedEntryIds,
                        onToggle = { onToggleEntry(entry.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RollHistoryEntryCard(
    index: Int,
    entry: RollHistoryEntry,
    formattedTime: String?,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    val dualHands = entry.dualHandRolls?.takeIf { it.size >= 2 }
    val accentColor = rollHistoryAccentColor(entry)
    val kindLabel = rollKindLabel(entry.kind)
    val dieTag = if (!entry.isDamageRoll && dualHands == null && entry.traitDieSides > 0) {
        SwadeDie.formatSides(entry.traitDieSides)
    } else null
    val outcomeLabel = if (!entry.isDamageRoll && !entry.isRunningRoll) {
        if (dualHands != null) {
            "${dualHandOutcomeLabel(dualHands[0])} / ${dualHandOutcomeLabel(dualHands[1])}"
        } else {
            rollOutcomeLabel(entry)
        }
    } else null

    val subtitleParts = buildList {
        add(kindLabel)
        if (dualHands != null) {
            add("${dualHands[0].weaponName} / ${dualHands[1].weaponName}")
        }
        if (dieTag != null) add(dieTag)
        if (outcomeLabel != null) add(outcomeLabel)
        if (formattedTime != null) add(formattedTime)
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "roll_history_chevron"
    )

    val cardShape = CutCornerShape(8.dp)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = cardShape,
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) {
                accentColor.copy(alpha = 0.78f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(onClick = onToggle)
            .minimumInteractiveComponentSize()
            .testTag("roll_history_item_$index")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.isCriticalFailure) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = accentColor.copy(alpha = 0.16f),
                    shape = CutCornerShape(5.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = if (dualHands != null) {
                            stringResource(
                                R.string.combat_dual_attack_popup_scores,
                                dualHands[0].finalResult,
                                dualHands[1].finalResult
                            )
                        } else {
                            "${entry.finalResult}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = stringResource(
                        if (isExpanded) R.string.roll_history_collapse_cd else R.string.roll_history_expand_cd
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = tween(180)) + fadeIn(animationSpec = tween(160)),
                exit = shrinkVertically(animationSpec = tween(160)) + fadeOut(animationSpec = tween(120))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(CutCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .border(
                            0.8.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            CutCornerShape(6.dp)
                        )
                        .padding(horizontal = 9.dp, vertical = 7.dp)
                        .testTag("roll_history_spoiler_$index")
                ) {
                    Text(
                        text = stringResource(R.string.roll_history_calc_header),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (dualHands != null) {
                        dualHands.forEachIndexed { handIdx, hand ->
                            val handModStr = formatSignedModifier(hand.modifier)
                            val handRolledDieLabel = SwadeDie.formatSides(minOf(hand.dieSides, 12))
                            val handTraitExpr = hand.traitRolls.joinToString(" + ").ifEmpty { "0" }
                            val handOutcome = dualHandOutcomeLabel(hand)
                            val handColor = when {
                                hand.isCriticalFailure -> MaterialTheme.colorScheme.error
                                hand.raises > 0 -> MaterialTheme.colorScheme.primary
                                hand.finalResult >= 4 -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.secondary
                            }

                            Text(
                                text = "${hand.handLabel}: ${hand.weaponName} (${SwadeDie.formatSides(hand.dieSides)}) → ${hand.finalResult} ($handOutcome)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = handColor
                            )
                            Text(
                                text = stringResource(
                                    R.string.roll_history_trait_die_fmt,
                                    handRolledDieLabel,
                                    handTraitExpr,
                                    handModStr,
                                    hand.traitTotal
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (hand.wildRolls.isNotEmpty()) {
                                Text(
                                    text = stringResource(
                                        R.string.roll_history_wild_die_fmt,
                                        hand.wildRolls.joinToString(" + "),
                                        handModStr,
                                        hand.wildTotal
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (!hand.modifierBreakdown.isNullOrBlank()) {
                                val handTotalModStr = when {
                                    hand.modifier > 0 -> "+${hand.modifier}"
                                    hand.modifier < 0 -> "−${-hand.modifier}"
                                    else -> "0"
                                }
                                Text(
                                    text = stringResource(
                                        R.string.roll_history_modifiers_fmt,
                                        handTotalModStr,
                                        hand.modifierBreakdown
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!hand.detailText.isNullOrBlank()) {
                                Text(
                                    text = stringResource(R.string.roll_history_notes_fmt, hand.detailText),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (handIdx < dualHands.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 3.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
                                )
                            }
                        }
                    } else if (entry.isDamageRoll || entry.isRunningRoll) {
                        Text(
                            text = entry.detailText
                                ?: stringResource(R.string.dice_total_fallback, entry.finalResult),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        val modStr = formatSignedModifier(entry.modifier)
                        val rolledDieLabel = SwadeDie.formatSides(minOf(entry.traitDieSides, 12))
                        val traitRollExpr = entry.traitRolls.joinToString(" + ").ifEmpty { "0" }
                        Text(
                            text = stringResource(
                                R.string.roll_history_trait_die_fmt,
                                rolledDieLabel,
                                traitRollExpr,
                                modStr,
                                entry.traitTotal
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (entry.wildRolls.isNotEmpty()) {
                            val wildRollExpr = entry.wildRolls.joinToString(" + ")
                            Text(
                                text = stringResource(
                                    R.string.roll_history_wild_die_fmt,
                                    wildRollExpr,
                                    modStr,
                                    entry.wildTotal
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (entry.isCriticalFailure) {
                                    stringResource(R.string.roll_history_crit_fail_calc)
                                } else {
                                    stringResource(
                                        R.string.roll_history_best_choice_fmt,
                                        entry.finalResult,
                                        entry.traitTotal,
                                        entry.wildTotal
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )
                        }
                    }

                    if (dualHands == null && !entry.modifierBreakdown.isNullOrBlank()) {
                        val totalModStr = when {
                            entry.modifier > 0 -> "+${entry.modifier}"
                            entry.modifier < 0 -> "−${-entry.modifier}"
                            else -> "0"
                        }
                        Text(
                            text = stringResource(
                                R.string.roll_history_modifiers_fmt,
                                totalModStr,
                                entry.modifierBreakdown
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (dualHands == null && !entry.isDamageRoll && !entry.isRunningRoll && !entry.detailText.isNullOrBlank()) {
                        Text(
                            text = stringResource(R.string.roll_history_notes_fmt, entry.detailText),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!entry.magazineWarning.isNullOrBlank()) {
                        val warnColor = if (entry.isMagazineEmptyWarning) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                        Text(
                            text = entry.magazineWarning,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = warnColor,
                            modifier = Modifier.semantics(mergeDescendants = true) {}
                        )
                    }
                }
            }
        }
    }
}

private fun formatSignedModifier(modifier: Int): String = when {
    modifier > 0 -> " + $modifier"
    modifier < 0 -> " − ${-modifier}"
    else -> ""
}

@Composable
private fun rollHistoryAccentColor(entry: RollHistoryEntry): Color = when {
    entry.isDamageRoll -> MaterialTheme.colorScheme.primary
    entry.isRunningRoll -> MaterialTheme.colorScheme.tertiary
    entry.isCriticalFailure -> MaterialTheme.colorScheme.error
    entry.raises > 0 -> MaterialTheme.colorScheme.primary
    entry.finalResult >= 4 -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.secondary
}

@Composable
private fun rollKindLabel(kind: RollKind): String = when (kind) {
    RollKind.TRAIT -> stringResource(R.string.roll_history_kind_trait)
    RollKind.ATTACK -> stringResource(R.string.roll_history_kind_attack)
    RollKind.DAMAGE -> stringResource(R.string.roll_history_kind_damage)
    RollKind.RUNNING -> stringResource(R.string.roll_history_kind_running)
    RollKind.POWER_CAST -> stringResource(R.string.roll_history_kind_power)
}

@Composable
private fun rollOutcomeLabel(entry: RollHistoryEntry): String = when {
    entry.isCriticalFailure -> stringResource(R.string.dice_outcome_crit_fail)
    entry.raises > 0 -> stringResource(R.string.dice_outcome_raises, entry.raises)
    entry.finalResult >= 4 -> stringResource(R.string.dice_outcome_success)
    else -> stringResource(R.string.dice_outcome_failure)
}

@Composable
private fun dualHandOutcomeLabel(hand: DualHandRollSummary): String = when {
    hand.isCriticalFailure -> stringResource(R.string.dice_outcome_crit_fail)
    hand.raises > 0 -> stringResource(R.string.dice_outcome_raises, hand.raises)
    hand.finalResult >= 4 -> stringResource(R.string.dice_outcome_success)
    else -> stringResource(R.string.dice_outcome_failure)
}
