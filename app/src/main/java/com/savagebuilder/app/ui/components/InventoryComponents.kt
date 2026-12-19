package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.ContainerPlacement
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PurseCard(
    purseMoney: Long,
    totalWeightKg: Double,
    loadLimitKg: Double,
    isOverloaded: Boolean,
    onLongPressPurse: () -> Unit,
    onAddFromCatalog: () -> Unit,
    onAddCustomItem: () -> Unit,
    onAddContainer: () -> Unit
) {
    ArtDecoFramedCard(
        modifier = Modifier.fillMaxWidth()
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
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.inv_purse_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.inv_purse_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clip(CutCornerShape(8.dp))
                        .combinedClickable(
                            onClick = onLongPressPurse,
                            onLongClick = onLongPressPurse
                        )
                        .testTag("purse_amount_badge")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Text(
                            text = "$$purseMoney",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        IconButton(
                            onClick = onLongPressPurse,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("purse_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.inv_purse_edit_cd),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            val weightStr = stringResource(
                R.string.inv_total_weight,
                formatInventoryWeight(totalWeightKg),
                "%.0f".format(Locale.US, loadLimitKg)
            ) + if (isOverloaded) stringResource(R.string.inv_overload_suffix) else ""
            Text(
                text = weightStr,
                style = MaterialTheme.typography.bodySmall,
                color = if (isOverloaded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onAddFromCatalog,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("inventory_add_catalog_button")
                ) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.inv_shop_button), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onAddCustomItem,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("inventory_add_custom_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.inv_custom_button), maxLines = 1)
                }
            }

            TextButton(
                onClick = onAddContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("inventory_add_container_button")
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.inv_add_container_button))
            }
        }
    }
}

@Composable
fun InventoryContainerCard(
    container: InventoryContainer,
    items: List<InventoryEntry>,
    onDecrementItem: (InventoryEntry) -> Unit,
    onIncrementItem: (InventoryEntry) -> Unit,
    onLongPressItem: (InventoryEntry) -> Unit,
    onDeleteContainer: (() -> Unit)? = null
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val containerWeight = remember(items, catalogState.revision) {
        items.sumOf { it.resolvedUnitWeightKg() * it.quantity.coerceAtLeast(0) }
    }
    val containerIcon = when (container.id) {
        InventoryContainers.WORN_ID -> Icons.Default.Shield
        InventoryContainers.BACKPACK_ID -> Icons.Default.Backpack
        else -> Icons.Default.Inventory2
    }
    val subtitleText = when (container.id) {
        InventoryContainers.WORN_ID -> stringResource(R.string.inv_container_worn_sub)
        InventoryContainers.BACKPACK_ID -> stringResource(R.string.inv_container_backpack_sub)
        else -> when (container.placement) {
            ContainerPlacement.WORN -> stringResource(R.string.inv_container_custom_worn_sub)
            ContainerPlacement.BACKPACK -> stringResource(R.string.inv_container_custom_backpack_sub)
        }
    }

    ArtDecoFramedCard(
        borderColor = MaterialTheme.colorScheme.outline,
        borderAlpha = 0.5f,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("container_card_${container.id}")
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = containerIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${InventoryContainers.containerDisplayName(container, lang)} (${items.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(
                            R.string.inv_container_weight_fmt,
                            subtitleText,
                            formatInventoryWeight(containerWeight)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onDeleteContainer != null && !container.isSystem) {
                    IconButton(
                        onClick = onDeleteContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_container_${container.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = stringResource(R.string.inv_delete_container_cd),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (items.isEmpty()) {
                Text(
                    text = stringResource(R.string.inv_container_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            } else {
                items.forEachIndexed { index, entry ->
                    key(entry.uid) {
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        InventoryItemRow(
                            entry = entry,
                            catalogRevision = catalogState.revision,
                            sourceBadge = entry.catalogGearId?.let { catalogState.itemBadges[it] },
                            isCatalogMissing = entry.catalogGearId != null && entry.catalogGearId !in catalogState.gearMap,
                            onDecrement = { onDecrementItem(entry) },
                            onIncrement = { onIncrementItem(entry) },
                            onLongPress = { onLongPressItem(entry) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun InventoryItemRow(
    entry: InventoryEntry,
    catalogRevision: Long,
    sourceBadge: ModuleBadgeInfo?,
    isCatalogMissing: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onLongPress: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val totalWeight = remember(entry, catalogRevision) {
        entry.resolvedUnitWeightKg() * entry.quantity
    }
    val profile = remember(entry, lang, langCode, locRev, catalogRevision) {
        entry.resolvedProfile(lang)
    }
    val armor = profile.armorBonus
    val parry = profile.parryBonus

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(6.dp))
            .combinedClickable(
                onClick = onLongPress,
                onLongClick = onLongPress
            )
            .padding(vertical = 4.dp)
            .testTag("inventory_item_${entry.uid}")
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = entry.displayName(lang),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (profile.isModified) {
                    ModifiedGearBadge()
                }
                when {
                    sourceBadge != null -> ModuleSourceBadge(badge = sourceBadge)
                    isCatalogMissing -> DisabledModuleBadge()
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (totalWeight > 0.0) {
                    Text(
                        text = stringResource(R.string.inv_item_weight_fmt, formatInventoryWeight(totalWeight)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (armor > 0) {
                    Text(
                        text = stringResource(R.string.inv_item_armor_fmt, armor),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (parry != 0) {
                    Text(
                        text = stringResource(R.string.inv_item_parry_fmt, parry),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                profile.handedness?.let { hand ->
                    Text(
                        text = hand.shortLabel(lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (entry.isHeldInHand()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CutCornerShape(4.dp),
                        modifier = Modifier.testTag("inv_hand_badge_${entry.uid}")
                    ) {
                        Text(
                            text = stringResource(R.string.inv_in_hand_badge, entry.handState.shortLabel(lang)),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                if (entry.isAmmoNormalized && entry.resolvedCategory() == GearCategory.AMMO) {
                    val packSize = SwadeAmmoRules.ammoPackSize(entry.catalogGearId)
                    Text(
                        text = stringResource(R.string.inv_ammo_pack_hint, packSize),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (entry.catalogGearId == null) {
                    Text(
                        text = stringResource(R.string.inv_custom_item_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        IconButton(
            onClick = onDecrement,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("inv_dec_${entry.uid}")
        ) {
            Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.inv_dec_qty_cd))
        }
        Text(
            text = "${entry.quantity}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        IconButton(
            onClick = onIncrement,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("inv_inc_${entry.uid}")
        ) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.inv_inc_qty_cd))
        }
        IconButton(
            onClick = onLongPress,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("inv_menu_${entry.uid}")
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.inv_item_menu_cd)
            )
        }
    }
}

fun formatInventoryWeight(weightKg: Double): String {
    return if (weightKg % 1.0 == 0.0) {
        "%.0f".format(Locale.US, weightKg)
    } else if ((weightKg * 10) % 1.0 == 0.0) {
        "%.1f".format(Locale.US, weightKg)
    } else {
        "%.2f".format(Locale.US, weightKg)
    }
}
