package com.savagebuilder.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.DiceRollResult
import com.savagebuilder.app.model.SwadeDie
import kotlinx.coroutines.delay

@Composable
fun DieBadge(
    dieSides: Int,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val label = SwadeDie.formatSides(dieSides)
    if (dieSides <= 0) {
        val badgeShape = CutCornerShape(6.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .then(
                    if (onClick != null) {
                        Modifier
                            .minimumInteractiveComponentSize()
                            .clip(badgeShape)
                            .clickable(onClick = onClick)
                    } else {
                        Modifier.clip(badgeShape)
                    }
                )
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = badgeShape
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        return
    }

    val shapeSides = minOf(dieSides, 12)
    val coreLabel = "d$shapeSides"
    val bonusSuffix = if (dieSides > 12) "+${dieSides - 12}" else null

    val fillStart = when {
        highlighted -> MaterialTheme.colorScheme.primary
        dieSides >= 10 -> MaterialTheme.colorScheme.secondaryContainer
        dieSides >= 8 -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fillEnd = when {
        highlighted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.80f)
        dieSides >= 10 -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.32f)
        dieSides >= 8 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val rimColor = when {
        highlighted -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
        dieSides >= 10 -> MaterialTheme.colorScheme.secondary
        dieSides >= 8 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    }
    val facetColor = when {
        highlighted -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.26f)
        dieSides >= 10 -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)
        dieSides >= 8 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    }
    val contentColor = when {
        highlighted -> MaterialTheme.colorScheme.onPrimary
        dieSides >= 10 -> MaterialTheme.colorScheme.onSecondaryContainer
        dieSides >= 8 -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val bonusTextColor = when {
        highlighted -> MaterialTheme.colorScheme.primary
        dieSides >= 10 -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val dieSize = 38.dp
    val opticalYOffset = when {
        shapeSides <= 4 -> 4.dp
        shapeSides == 10 -> (-1).dp
        else -> 0.dp
    }
    val dieFontSize = when {
        shapeSides <= 4 -> 10.sp
        shapeSides >= 10 -> 10.5.sp
        else -> 11.5.sp
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CutCornerShape(6.dp))
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = false) {
                contentDescription = label
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(dieSize)
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val geometry = buildArtDecoPolyDieGeometry(
                            sides = shapeSides,
                            width = size.width,
                            height = size.height,
                            dieRadius = size.minDimension * 0.45f,
                            fillStart = fillStart,
                            fillEnd = fillEnd,
                            rimColor = rimColor,
                            facetColor = facetColor,
                            outerStrokePx = 1.4.dp.toPx(),
                            facetStrokePx = 0.75.dp.toPx(),
                            drawShadow = false
                        )
                        onDrawBehind {
                            drawCachedArtDecoPolyDieShape(geometry)
                        }
                    }
            )
            Text(
                text = coreLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = dieFontSize,
                    lineHeight = dieFontSize,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
                modifier = Modifier.offset(y = opticalYOffset)
            )
        }
        if (bonusSuffix != null) {
            Text(
                text = bonusSuffix,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = bonusTextColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DieStepper(
    dieSides: Int,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    decrementModifier: Modifier = Modifier,
    incrementModifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
    ) {
        IconButton(
            onClick = onDecrement,
            enabled = canDecrement,
            modifier = decrementModifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = stringResource(R.string.die_stepper_dec_cd)
            )
        }
        DieBadge(
            dieSides = dieSides,
            modifier = Modifier.width(66.dp)
        )
        IconButton(
            onClick = onIncrement,
            enabled = canIncrement,
            modifier = incrementModifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.die_stepper_inc_cd)
            )
        }
    }
}

@Composable
fun BuilderStepChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    isWarning: Boolean = false,
    isComplete: Boolean = false
) {
    val bgColor = when {
        isWarning -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
        isComplete -> MaterialTheme.colorScheme.tertiaryContainer
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val textColor = when {
        isWarning -> MaterialTheme.colorScheme.error
        isComplete -> MaterialTheme.colorScheme.onTertiaryContainer
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderStroke = if (selected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, textColor.copy(alpha = 0.28f))
    }

    val chipShape = CutCornerShape(6.dp)
    Surface(
        onClick = onClick,
        color = bgColor,
        shape = chipShape,
        border = borderStroke,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 1
            )
            if (valueText != null) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun DerivedStatTile(
    title: String,
    value: String,
    subtitle: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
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
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DiceRollFloatingPopup(
    result: DiceRollResult?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    autoDismissMs: Long? = 3500L,
    onCheckExtraCritFail: ((String) -> Unit)? = null
) {
    var displayedResult by remember { mutableStateOf<DiceRollResult?>(null) }
    if (result != null) {
        displayedResult = result
    }

    LaunchedEffect(result?.rollId, autoDismissMs) {
        if (result != null && autoDismissMs != null) {
            delay(autoDismissMs)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = result != null,
        enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 240),
            initialOffsetX = { fullWidth -> fullWidth }
        ) + fadeIn(animationSpec = tween(durationMillis = 180)),
        exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 220),
            targetOffsetX = { fullWidth -> fullWidth }
        ) + fadeOut(animationSpec = tween(durationMillis = 160)),
        modifier = modifier
    ) {
        val active = displayedResult ?: return@AnimatedVisibility
        val dualHands = active.dualHandRolls?.takeIf { it.size >= 2 }
        val outcomeText = when {
            active.isDamageRoll -> stringResource(R.string.dice_outcome_damage)
            active.isRunningRoll -> stringResource(R.string.dice_outcome_running)
            dualHands != null -> {
                val anyCrit = dualHands.any { it.isCriticalFailure }
                val maxRaises = dualHands.maxOf { it.raises }
                val anySuccess = dualHands.any { !it.isCriticalFailure && it.finalResult >= 4 }
                when {
                    anyCrit -> stringResource(R.string.dice_outcome_crit_fail)
                    maxRaises > 0 -> stringResource(R.string.dice_outcome_raises, maxRaises)
                    anySuccess -> stringResource(R.string.dice_outcome_success)
                    else -> stringResource(R.string.dice_outcome_failure)
                }
            }
            active.isCriticalFailure -> stringResource(R.string.dice_outcome_crit_fail)
            active.raises > 0 -> stringResource(R.string.dice_outcome_raises, active.raises)
            active.finalResult >= 4 -> stringResource(R.string.dice_outcome_success)
            else -> stringResource(R.string.dice_outcome_failure)
        }
        val outcomeColor = when {
            active.isDamageRoll -> MaterialTheme.colorScheme.primary
            active.isRunningRoll -> MaterialTheme.colorScheme.tertiary
            dualHands != null -> {
                val anyCrit = dualHands.any { it.isCriticalFailure }
                val maxRaises = dualHands.maxOf { it.raises }
                val anySuccess = dualHands.any { !it.isCriticalFailure && it.finalResult >= 4 }
                when {
                    anyCrit -> MaterialTheme.colorScheme.error
                    maxRaises > 0 -> MaterialTheme.colorScheme.primary
                    anySuccess -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.secondary
                }
            }
            active.isCriticalFailure -> MaterialTheme.colorScheme.error
            active.raises > 0 -> MaterialTheme.colorScheme.primary
            active.finalResult >= 4 -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.secondary
        }
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .border(
                    1.5.dp,
                    outcomeColor.copy(alpha = 0.85f),
                    MaterialTheme.shapes.large
                )
                .artDecoInnerFrame(
                    lineColor = outcomeColor,
                    inset = 4.dp,
                    cutSize = 8.dp,
                    alpha = 0.4f
                )
                .testTag("dice_roll_popup")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(ArtDecoOctagonShape)
                        .background(outcomeColor.copy(alpha = 0.18f))
                        .border(1.dp, outcomeColor.copy(alpha = 0.6f), ArtDecoOctagonShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Casino,
                        contentDescription = null,
                        tint = outcomeColor
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val headerText = when {
                        dualHands != null -> stringResource(R.string.combat_dual_attack_summary_title)
                        active.isDamageRoll -> "${active.label} • $outcomeText"
                        active.isRunningRoll -> stringResource(R.string.dice_header_running, active.traitDieSides, outcomeText)
                        else -> "${active.label} (${SwadeDie.formatSides(active.traitDieSides)}) • $outcomeText"
                    }
                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.titleSmall,
                        color = outcomeColor,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    if (dualHands != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            dualHands.forEachIndexed { idx, hand ->
                                val handShort = if (idx == 0) {
                                    stringResource(R.string.combat_hand_main_short)
                                } else {
                                    stringResource(R.string.combat_hand_off_short)
                                }
                                val handOutcome = when {
                                    hand.isCriticalFailure -> stringResource(R.string.dice_outcome_crit_fail)
                                    hand.raises > 0 -> stringResource(R.string.dice_outcome_raises, hand.raises)
                                    hand.finalResult >= 4 -> stringResource(R.string.dice_outcome_success)
                                    else -> stringResource(R.string.dice_outcome_failure)
                                }
                                val modStr = when {
                                    hand.modifier > 0 -> " +${hand.modifier}"
                                    hand.modifier < 0 -> " ${hand.modifier}"
                                    else -> ""
                                }
                                val rolledDieSides = minOf(hand.dieSides, 12)
                                val rollBase = stringResource(
                                    R.string.dice_breakdown_format,
                                    rolledDieSides,
                                    hand.traitRolls.joinToString("+"),
                                    modStr,
                                    hand.traitTotal,
                                    hand.wildRolls.joinToString("+"),
                                    hand.wildTotal
                                )
                                Text(
                                    text = "$handShort: ${hand.weaponName} → ${hand.finalResult} ($handOutcome)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hand.isCriticalFailure) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = buildString {
                                        append(rollBase)
                                        if (!hand.modifierBreakdown.isNullOrBlank()) {
                                            append(" • ")
                                            append(hand.modifierBreakdown)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        val breakdownText = if (active.isDamageRoll || active.isRunningRoll) {
                            active.detailText ?: stringResource(R.string.dice_total_fallback, active.finalResult)
                        } else {
                            val modStr = when {
                                active.modifier > 0 -> " +${active.modifier}"
                                active.modifier < 0 -> " ${active.modifier}"
                                else -> ""
                            }
                            val rolledDieSides = minOf(active.traitDieSides, 12)
                            val base = if (active.wildRolls.isEmpty()) {
                                stringResource(
                                    R.string.ally_extra_roll_breakdown,
                                    rolledDieSides,
                                    active.traitRolls.joinToString("+"),
                                    modStr,
                                    active.traitTotal
                                )
                            } else {
                                stringResource(
                                    R.string.dice_breakdown_format,
                                    rolledDieSides,
                                    active.traitRolls.joinToString("+"),
                                    modStr,
                                    active.traitTotal,
                                    active.wildRolls.joinToString("+"),
                                    active.wildTotal
                                )
                            }
                            if (!active.detailText.isNullOrBlank()) "$base\n${active.detailText}" else base
                        }
                        Text(
                            text = breakdownText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (active.canCheckExtraCritFail && onCheckExtraCritFail != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onCheckExtraCritFail(active.label) },
                                shape = CutCornerShape(6.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dice_popup_extra_crit_check_btn")
                            ) {
                                Text(
                                    text = stringResource(R.string.ally_extra_crit_check_btn),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    if (!active.magazineWarning.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val warnContainer = if (active.isMagazineEmptyWarning) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                        val warnContent = if (active.isMagazineEmptyWarning) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        Surface(
                            color = warnContainer,
                            shape = CutCornerShape(5.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active.isMagazineEmptyWarning) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {}
                                .testTag("dice_popup_magazine_warning")
                        ) {
                            Text(
                                text = active.magazineWarning,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = warnContent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                val scoreText = if (dualHands != null) {
                    stringResource(
                        R.string.combat_dual_attack_popup_scores,
                        dualHands[0].finalResult,
                        dualHands[1].finalResult
                    )
                } else {
                    "${active.finalResult}"
                }
                Text(
                    text = scoreText,
                    style = if (dualHands != null) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.headlineMedium
                    },
                    fontWeight = FontWeight.Bold,
                    color = outcomeColor,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dice_popup_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.dice_close_cd)
                    )
                }
            }
        }
    }
}
