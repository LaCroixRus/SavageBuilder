package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.PsychologyAlt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.theme.CombatStatusColors
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun CombatConditionTopRow(
    character: SwadeCharacter,
    onToggleShaken: (Boolean) -> Unit,
    onToggleDistracted: (Boolean) -> Unit,
    onToggleVulnerable: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        CompactStatusTogglePill(
            title = stringResource(R.string.combat_status_shaken),
            subtitle = if (character.shaken) {
                stringResource(R.string.combat_status_shaken_active)
            } else {
                stringResource(R.string.combat_status_shaken_idle)
            },
            active = character.shaken,
            activeColor = CombatStatusColors.Shaken,
            icon = Icons.Default.Bolt,
            tag = "status_chip_shaken",
            onClick = { onToggleShaken(!character.shaken) },
            modifier = Modifier.weight(1f)
        )
        CompactStatusTogglePill(
            title = stringResource(R.string.combat_status_distracted),
            subtitle = if (character.distracted) {
                stringResource(R.string.combat_status_distracted_active)
            } else {
                stringResource(R.string.combat_status_distracted_idle)
            },
            active = character.distracted,
            activeColor = CombatStatusColors.Distracted,
            icon = Icons.Default.PsychologyAlt,
            tag = "status_chip_distracted",
            onClick = { onToggleDistracted(!character.distracted) },
            modifier = Modifier.weight(1f)
        )
        CompactStatusTogglePill(
            title = stringResource(R.string.combat_status_vulnerable),
            subtitle = if (character.vulnerable) {
                stringResource(R.string.combat_status_vulnerable_active)
            } else {
                stringResource(R.string.combat_status_vulnerable_idle)
            },
            active = character.vulnerable,
            activeColor = CombatStatusColors.Vulnerable,
            icon = Icons.Default.GppBad,
            tag = "status_chip_vulnerable",
            onClick = { onToggleVulnerable(!character.vulnerable) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun CombatVitalsBottomRow(
    character: SwadeCharacter,
    derived: DerivedStats,
    onIncrementWounds: () -> Unit,
    onDecrementWounds: () -> Unit,
    onIncrementFatigue: () -> Unit,
    onDecrementFatigue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val woundCount = character.wounds.toInt().coerceAtLeast(0)
    val fatigueCount = character.fatigue.toInt().coerceAtLeast(0)
    val woundPenaltyMag = -SwadeCalculator.woundPenalty(character)

    val woundSubtitle = when {
        woundCount == 0 -> stringResource(R.string.combat_status_wounded_zero, derived.maxWounds)
        woundCount >= derived.maxWounds -> stringResource(R.string.combat_status_wounded_incap, woundCount, derived.maxWounds)
        woundPenaltyMag == 0 -> stringResource(R.string.combat_status_wounded_nopenalty, woundCount, derived.maxWounds)
        else -> stringResource(R.string.combat_status_wounded_penalty, woundCount, derived.maxWounds, woundPenaltyMag)
    }
    val fatigueSubtitle = when (fatigueCount) {
        0 -> stringResource(R.string.combat_status_fatigued_zero)
        1 -> stringResource(R.string.combat_status_fatigued_1)
        2 -> stringResource(R.string.combat_status_fatigued_2)
        else -> stringResource(R.string.combat_status_fatigued_3)
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val sideBySide = maxWidth >= 280.dp
        if (sideBySide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusCounterPill(
                    title = stringResource(R.string.combat_status_wounded),
                    count = woundCount,
                    maxCount = derived.maxWounds,
                    subtitle = woundSubtitle,
                    activeColor = MaterialTheme.colorScheme.error,
                    icon = Icons.Default.LocalHospital,
                    pillTag = "status_chip_wounded",
                    decTag = "status_wounded_dec",
                    onIncrement = onIncrementWounds,
                    onDecrement = onDecrementWounds,
                    modifier = Modifier.weight(1f)
                )
                StatusCounterPill(
                    title = stringResource(R.string.combat_status_fatigued),
                    count = fatigueCount,
                    maxCount = 3,
                    subtitle = fatigueSubtitle,
                    activeColor = CombatStatusColors.Fatigued,
                    icon = Icons.Default.BatteryAlert,
                    pillTag = "status_chip_fatigued",
                    decTag = "status_fatigued_dec",
                    onIncrement = onIncrementFatigue,
                    onDecrement = onDecrementFatigue,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusCounterPill(
                    title = stringResource(R.string.combat_status_wounded),
                    count = woundCount,
                    maxCount = derived.maxWounds,
                    subtitle = woundSubtitle,
                    activeColor = MaterialTheme.colorScheme.error,
                    icon = Icons.Default.LocalHospital,
                    pillTag = "status_chip_wounded",
                    decTag = "status_wounded_dec",
                    onIncrement = onIncrementWounds,
                    onDecrement = onDecrementWounds,
                    modifier = Modifier.fillMaxWidth()
                )
                StatusCounterPill(
                    title = stringResource(R.string.combat_status_fatigued),
                    count = fatigueCount,
                    maxCount = 3,
                    subtitle = fatigueSubtitle,
                    activeColor = CombatStatusColors.Fatigued,
                    icon = Icons.Default.BatteryAlert,
                    pillTag = "status_chip_fatigued",
                    decTag = "status_fatigued_dec",
                    onIncrement = onIncrementFatigue,
                    onDecrement = onDecrementFatigue,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun StatusCounterPill(
    title: String,
    count: Int,
    maxCount: Int,
    subtitle: String,
    activeColor: Color,
    icon: ImageVector,
    pillTag: String,
    decTag: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = count > 0
    val bgColor = if (active) activeColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor = if (active) activeColor.copy(alpha = 0.9f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val contentColor = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        color = bgColor,
        shape = CutCornerShape(8.dp),
        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(CutCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                    .clickable(enabled = count < maxCount, onClick = onIncrement)
                    .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
                    .testTag(pillTag)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(R.string.combat_status_counter_cd, title, count, maxCount),
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = if (active) "$title ($count)" else title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) contentColor else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (active) contentColor.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onDecrement,
                enabled = count > 0,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(decTag)
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = stringResource(R.string.combat_status_dec_cd, title),
                    tint = if (count > 0) contentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
            }
        }
    }
}

@Composable
private fun CompactStatusTogglePill(
    title: String,
    subtitle: String,
    active: Boolean,
    activeColor: Color,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (active) activeColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor = if (active) activeColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val contentColor = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
    val stateLabel = if (active) {
        stringResource(R.string.combat_status_toggle_active)
    } else {
        stringResource(R.string.combat_status_toggle_idle)
    }

    Surface(
        color = bgColor,
        shape = CutCornerShape(8.dp),
        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CutCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(R.string.combat_status_toggle_cd, title, stateLabel),
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (active) contentColor else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (active) contentColor.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
