package com.savagebuilder.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.ui.theme.LocalAppLanguage

@Composable
fun ItemActionsDialog(
    entry: InventoryEntry,
    containers: List<InventoryContainer>,
    onSetQuantity: (Int) -> Unit,
    onMoveToContainer: (String) -> Unit,
    onDeleteItem: () -> Unit,
    onDismiss: () -> Unit,
    onModifyItem: (() -> Unit)? = null
) {
    val lang = LocalAppLanguage.current
    val destinationContainers = containers.filter { it.id != entry.containerId }
    val catalogGear = entry.resolvedCatalogGear()
    var qtyInput by remember(entry.uid, entry.quantity) { mutableStateOf(entry.quantity.toString()) }
    val parsedQty = qtyInput.trim().toIntOrNull()?.coerceIn(0, 9999)
    val isAmmo = entry.isAmmoNormalized && entry.resolvedCategory() == GearCategory.AMMO

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.displayName(lang)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                GearDetailsBlock(entry = entry, catalogGear = catalogGear)
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = if (isAmmo) {
                        stringResource(R.string.inv_item_qty_manual_ammo)
                    } else {
                        stringResource(R.string.inv_item_qty_manual)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { raw -> qtyInput = raw.filter { it.isDigit() }.take(4) },
                        label = {
                            Text(
                                if (isAmmo) stringResource(R.string.inv_item_qty_label_ammo)
                                else stringResource(R.string.inv_item_qty_label)
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("item_qty_input")
                    )
                    Button(
                        onClick = {
                            if (parsedQty != null) {
                                onSetQuantity(parsedQty)
                                onDismiss()
                            }
                        },
                        enabled = parsedQty != null,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("item_qty_save_btn")
                    ) {
                        Text(stringResource(R.string.common_save))
                    }
                }
                Text(
                    text = stringResource(R.string.inv_item_qty_zero_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (destinationContainers.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        text = stringResource(R.string.inv_item_move_to),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    destinationContainers.forEach { dest ->
                        OutlinedButton(
                            onClick = {
                                onMoveToContainer(dest.id)
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("move_to_${dest.id}")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(InventoryContainers.containerDisplayName(dest, lang))
                        }
                    }
                }
                if (onModifyItem != null && entry.isModifiableGear()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onModifyItem()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("modify_item_btn")
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.inv_item_modify_btn))
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        onDeleteItem()
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_item_btn")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.inv_item_delete_btn))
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

@Composable
fun CustomGearDialog(
    purseMoney: Long,
    containers: List<InventoryContainer>,
    onCreateCustomItem: (
        name: String,
        qty: Int,
        weightKg: Double,
        cost: Int,
        category: GearCategory,
        containerId: String,
        purchase: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    var name by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var weightText by remember { mutableStateOf("0") }
    var costText by remember { mutableStateOf("0") }
    var purchaseMode by remember { mutableStateOf(false) }
    var targetContainerId by remember {
        mutableStateOf(
            if (containers.any { it.id == InventoryContainers.BACKPACK_ID }) {
                InventoryContainers.BACKPACK_ID
            } else {
                InventoryContainers.WORN_ID
            }
        )
    }

    val qty = (qtyText.toIntOrNull() ?: 1).coerceIn(1, 999)
    val weight = weightText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val cost = costText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val totalCost = cost.toLong() * qty
    val canAfford = !purchaseMode || purseMoney >= totalCost

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.inv_custom_dialog_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text(stringResource(R.string.inv_custom_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_item_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text(stringResource(R.string.inv_custom_qty_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.take(6) },
                        label = { Text(stringResource(R.string.inv_custom_weight_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text(stringResource(R.string.inv_custom_cost_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !purchaseMode,
                        onClick = { purchaseMode = false },
                        label = { Text(stringResource(R.string.inv_custom_loot_free)) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = purchaseMode,
                        onClick = { purchaseMode = true },
                        label = { Text(stringResource(R.string.inv_custom_buy_total, totalCost)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!canAfford) {
                    Text(
                        text = stringResource(R.string.inv_custom_not_enough_money, purseMoney),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Text(
                    text = stringResource(R.string.inv_custom_target_container),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(containers, key = { it.id }, contentType = { "container_row" }) { c ->
                        FilterChip(
                            selected = targetContainerId == c.id,
                            onClick = { targetContainerId = c.id },
                            label = { Text(InventoryContainers.containerDisplayName(c, lang)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreateCustomItem(name, qty, weight, cost, GearCategory.MISC, targetContainerId, purchaseMode)
                    onDismiss()
                },
                enabled = name.trim().isNotEmpty() && canAfford,
                modifier = Modifier.testTag("confirm_custom_item_btn")
            ) {
                Text(stringResource(R.string.common_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
