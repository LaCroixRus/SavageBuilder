package com.savagebuilder.app.ui.screens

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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.PsychologyAlt
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AllyStatusMessages
import com.savagebuilder.app.ui.theme.CombatStatusColors
import com.savagebuilder.app.ui.theme.stringResource

@Composable
internal fun AllyQuickStatusGrid(
    allyId: String,
    wounds: Long,
    maxWounds: Int,
    shaken: Boolean,
    distracted: Boolean,
    vulnerable: Boolean,
    onUpdateWounds: (Long) -> Unit,
    onToggleShaken: (Boolean) -> Unit,
    onToggleDistracted: (Boolean) -> Unit,
    onToggleVulnerable: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeMax = maxWounds.coerceAtLeast(1)
    val woundCount = wounds.toInt().coerceIn(0, safeMax)
    val woundedTitle = stringResource(R.string.combat_status_wounded)
    val woundedLabel = if (woundCount > 0) {
        stringResource(R.string.ally_wounds_short_count, woundCount, safeMax)
    } else {
        woundedTitle
    }
    val woundedCd = stringResource(R.string.ally_status_wounded_cd, woundedTitle, woundCount, safeMax)

    val shakenTitle = stringResource(R.string.combat_status_shaken)
    val distractedTitle = stringResource(R.string.combat_status_distracted)
    val vulnerableTitle = stringResource(R.string.combat_status_vulnerable)
    val stateActive = stringResource(R.string.combat_status_toggle_active)
    val stateIdle = stringResource(R.string.combat_status_toggle_idle)

    val woundedButton: @Composable (Modifier) -> Unit = { m ->
        AllyCompactStatusButton(
            label = woundedLabel,
            contentDescription = woundedCd,
            active = woundCount > 0,
            activeColor = MaterialTheme.colorScheme.error,
            icon = Icons.Default.LocalHospital,
            tag = "ally_card_status_wounded_$allyId",
            onClick = { onUpdateWounds(AllyStatusMessages.nextCycledWounds(wounds, safeMax)) },
            modifier = m
        )
    }
    val shakenButton: @Composable (Modifier) -> Unit = { m ->
        AllyCompactStatusButton(
            label = shakenTitle,
            contentDescription = stringResource(
                R.string.combat_status_toggle_cd,
                shakenTitle,
                if (shaken) stateActive else stateIdle
            ),
            active = shaken,
            activeColor = CombatStatusColors.Shaken,
            icon = Icons.Default.Bolt,
            tag = "ally_card_status_shaken_$allyId",
            onClick = { onToggleShaken(!shaken) },
            modifier = m
        )
    }
    val distractedButton: @Composable (Modifier) -> Unit = { m ->
        AllyCompactStatusButton(
            label = distractedTitle,
            contentDescription = stringResource(
                R.string.combat_status_toggle_cd,
                distractedTitle,
                if (distracted) stateActive else stateIdle
            ),
            active = distracted,
            activeColor = CombatStatusColors.Distracted,
            icon = Icons.Default.PsychologyAlt,
            tag = "ally_card_status_distracted_$allyId",
            onClick = { onToggleDistracted(!distracted) },
            modifier = m
        )
    }
    val vulnerableButton: @Composable (Modifier) -> Unit = { m ->
        AllyCompactStatusButton(
            label = vulnerableTitle,
            contentDescription = stringResource(
                R.string.combat_status_toggle_cd,
                vulnerableTitle,
                if (vulnerable) stateActive else stateIdle
            ),
            active = vulnerable,
            activeColor = CombatStatusColors.Vulnerable,
            icon = Icons.Default.GppBad,
            tag = "ally_card_status_vulnerable_$allyId",
            onClick = { onToggleVulnerable(!vulnerable) },
            modifier = m
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth >= 460.dp) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                woundedButton(Modifier.weight(1f))
                shakenButton(Modifier.weight(1f))
                distractedButton(Modifier.weight(1f))
                vulnerableButton(Modifier.weight(1f))
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    woundedButton(Modifier.weight(1f))
                    shakenButton(Modifier.weight(1f))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    distractedButton(Modifier.weight(1f))
                    vulnerableButton(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AllyCompactStatusButton(
    label: String,
    contentDescription: String,
    active: Boolean,
    activeColor: Color,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (active) {
        activeColor.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (active) {
        activeColor.copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }
    val contentColor = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = CutCornerShape(8.dp)

    Surface(
        color = bgColor,
        shape = shape,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) contentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
