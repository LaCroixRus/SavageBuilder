package com.savagebuilder.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.ContainerPlacement

@Composable
fun PurseManageDialog(
    currentMoney: Long,
    onAdd: (Long) -> Unit,
    onSubtract: (Long) -> Unit,
    onSet: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val parsedAmount = inputText.trim().toLongOrNull()?.coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.inv_purse_dialog_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.inv_purse_balance, currentMoney),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw -> inputText = raw.filter { it.isDigit() }.take(9) },
                    label = { Text(stringResource(R.string.inv_purse_amount_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("purse_amount_input")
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
                            .testTag("purse_add_btn")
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
                            .testTag("purse_sub_btn")
                    ) {
                        Text(stringResource(R.string.inv_purse_subtract), maxLines = 1)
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
                        .testTag("purse_set_btn")
                ) {
                    Text(stringResource(R.string.inv_purse_set_exact))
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddContainerDialog(
    onCreate: (String, ContainerPlacement) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var placement by remember { mutableStateOf(ContainerPlacement.WORN) }
    val quickSuggestions = listOf(
        stringResource(R.string.inv_container_preset_belt) to ContainerPlacement.WORN,
        stringResource(R.string.inv_container_preset_quiver) to ContainerPlacement.WORN,
        stringResource(R.string.inv_container_preset_saddle) to ContainerPlacement.BACKPACK,
        stringResource(R.string.inv_container_preset_base) to ContainerPlacement.BACKPACK
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.inv_container_dialog_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text(stringResource(R.string.inv_container_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_container_name_input")
                )
                Text(
                    text = stringResource(R.string.inv_container_placement_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = placement == ContainerPlacement.WORN,
                        onClick = { placement = ContainerPlacement.WORN },
                        label = { Text(stringResource(R.string.inv_container_placement_worn)) },
                        leadingIcon = if (placement == ContainerPlacement.WORN) {
                            { Icon(Icons.Default.Check, contentDescription = null) }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_container_placement_worn")
                    )
                    FilterChip(
                        selected = placement == ContainerPlacement.BACKPACK,
                        onClick = { placement = ContainerPlacement.BACKPACK },
                        label = { Text(stringResource(R.string.inv_container_placement_backpack)) },
                        leadingIcon = if (placement == ContainerPlacement.BACKPACK) {
                            { Icon(Icons.Default.Check, contentDescription = null) }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_container_placement_backpack")
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickSuggestions.forEach { (suggestion, suggestedPlacement) ->
                        AssistChip(
                            onClick = {
                                name = suggestion
                                placement = suggestedPlacement
                            },
                            label = { Text(suggestion) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isNotEmpty()) {
                        onCreate(name, placement)
                        onDismiss()
                    }
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_new_container_btn")
            ) {
                Text(stringResource(R.string.common_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
