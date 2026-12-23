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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.ArcaneTraditionInfo
import com.savagebuilder.app.ui.theme.LocalAppLanguage

@Composable
fun MagicLockedCard() {
    ArtDecoFramedCard(
        showSunburst = true,
        borderColor = MaterialTheme.colorScheme.outline,
        borderAlpha = 0.55f,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("magic_locked_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = ArtDecoOctagonShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.magic_locked_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = stringResource(R.string.magic_locked_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.magic_locked_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MagicHeaderCard(
    availablePp: Int,
    maxPp: Int,
    learnedCount: Int,
    powerLimit: Int,
    traditions: List<ArcaneTraditionInfo>,
    activeTradition: ArcaneTraditionInfo,
    onSelectTradition: (String) -> Unit,
    onDecrementPp: () -> Unit,
    onIncrementPp: () -> Unit,
    onRestoreWithBenny: () -> Unit,
    onOpenPpDialog: () -> Unit,
    onOpenPowerShop: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isOvercapPp = availablePp > maxPp
    val isOverLimit = learnedCount > powerLimit

    ArtDecoFramedCard(
        showSunburst = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("magic_header_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = activeTradition.edgeName(lang),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("magic_active_tradition_title")
                    )
                }

                Surface(
                    color = if (isOverLimit) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = CutCornerShape(6.dp),
                    modifier = Modifier.testTag("magic_powers_count_badge")
                ) {
                    Text(
                        text = stringResource(R.string.magic_powers_count_label, learnedCount, powerLimit),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOverLimit) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (isOverLimit) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.magic_powers_over_limit, learnedCount, powerLimit),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Power Points Panel
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(
                    1.dp,
                    if (isOvercapPp) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(onClick = onOpenPpDialog)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.magic_pp_available),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.magic_pp_ratio, availablePp, maxPp),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        availablePp <= 0 -> MaterialTheme.colorScheme.error
                                        isOvercapPp -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.testTag("magic_pp_value")
                                )
                                if (isOvercapPp) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = CutCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.magic_pp_overcap_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onDecrementPp,
                                enabled = availablePp > 0,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("magic_pp_dec_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = stringResource(R.string.magic_pp_dec_cd)
                                )
                            }
                            IconButton(
                                onClick = onIncrementPp,
                                enabled = availablePp < 999,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("magic_pp_inc_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.magic_pp_inc_cd)
                                )
                            }
                            IconButton(
                                onClick = onOpenPpDialog,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("magic_pp_edit_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = stringResource(R.string.magic_pp_edit_cd),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (availablePp < maxPp) {
                        OutlinedButton(
                            onClick = onRestoreWithBenny,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("magic_pp_restore_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.magic_pp_restore_btn),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            if (traditions.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.magic_active_tradition_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        traditions.forEach { tradition ->
                            FilterChip(
                                selected = activeTradition.skillId == tradition.skillId,
                                onClick = { onSelectTradition(tradition.skillId) },
                                label = { Text("${tradition.edgeName(lang)} (${tradition.skillName(lang)})") }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onOpenPowerShop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("magic_open_shop_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.magic_shop_open_btn))
            }
        }
    }
}

@Composable
fun PowerPointsManageDialog(
    availablePp: Int,
    maxPp: Int,
    onAdd: (Long) -> Unit,
    onSubtract: (Long) -> Unit,
    onSet: (Long) -> Unit,
    onRestoreFull: () -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val parsedAmount = inputText.trim().toLongOrNull()?.coerceIn(0L, 999L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.magic_pp_dialog_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.magic_pp_dialog_balance, availablePp, maxPp),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.magic_pp_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw -> inputText = raw.filter { it.isDigit() }.take(3) },
                    label = { Text(stringResource(R.string.magic_pp_dialog_amount_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("magic_pp_dialog_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            if (parsedAmount != null && parsedAmount > 0) {
                                onAdd(parsedAmount)
                                onDismiss()
                            }
                        },
                        enabled = parsedAmount != null && parsedAmount > 0,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("magic_pp_dialog_add_btn")
                    ) {
                        Text(stringResource(R.string.common_add), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (parsedAmount != null && parsedAmount > 0) {
                                onSubtract(parsedAmount)
                                onDismiss()
                            }
                        },
                        enabled = parsedAmount != null && parsedAmount > 0,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("magic_pp_dialog_sub_btn")
                    ) {
                        Text(stringResource(R.string.magic_pp_dialog_subtract), maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (parsedAmount != null) {
                            onSet(parsedAmount)
                            onDismiss()
                        }
                    },
                    enabled = parsedAmount != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("magic_pp_dialog_set_btn")
                ) {
                    Text(stringResource(R.string.magic_pp_dialog_set_exact))
                }
                OutlinedButton(
                    onClick = {
                        onRestoreFull()
                        onDismiss()
                    },
                    enabled = availablePp != maxPp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("magic_pp_dialog_restore_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.magic_pp_dialog_restore_full, maxPp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        }
    )
}
