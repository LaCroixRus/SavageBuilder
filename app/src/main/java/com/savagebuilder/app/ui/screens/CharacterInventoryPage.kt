package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CharacterBudgetSummary
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryEntry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.components.ArtDecoFramedCard
import com.savagebuilder.app.ui.components.InventoryContainerCard
import com.savagebuilder.app.ui.components.PurseCard
import com.savagebuilder.app.ui.theme.stringResource
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel

@Composable
fun CharacterInventoryPage(
    character: SwadeCharacter,
    budget: CharacterBudgetSummary,
    containers: List<InventoryContainer>,
    itemsByContainer: Map<String, List<InventoryEntry>>,
    viewModel: CharacterSheetViewModel,
    onShowPurseDialog: () -> Unit,
    onShowCatalogPicker: () -> Unit,
    onShowCustomItemDialog: () -> Unit,
    onShowAddContainerDialog: () -> Unit,
    onSelectItemActions: (InventoryEntry) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize()
    ) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 840.dp)
            .fillMaxWidth()
            .testTag("sheet_page_inventory")
    ) {
        item(key = "inventory_purse_card") {
            PurseCard(
                purseMoney = character.purseMoney ?: 0L,
                totalWeightKg = budget.totalWeight,
                loadLimitKg = budget.loadLimit,
                isOverloaded = budget.isOverloaded,
                onLongPressPurse = onShowPurseDialog,
                onAddFromCatalog = onShowCatalogPicker,
                onAddCustomItem = onShowCustomItemDialog,
                onAddContainer = onShowAddContainerDialog
            )
        }

        if (containers.isEmpty()) {
            item(key = "inventory_empty_hint") {
                ArtDecoFramedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.inventory_empty_containers_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                }
            }
        } else {
            items(containers, key = { it.id }, contentType = { "inventory_container_card" }) { container ->
                InventoryContainerCard(
                    container = container,
                    items = itemsByContainer[container.id].orEmpty(),
                    onDecrementItem = { entry -> viewModel.adjustItemQuantity(entry.uid, -1) },
                    onIncrementItem = { entry ->
                        val step = if (
                            entry.isAmmoNormalized &&
                            entry.resolvedCategory() == GearCategory.AMMO
                        ) {
                            SwadeAmmoRules.ammoPackSize(entry.catalogGearId)
                        } else {
                            1
                        }
                        viewModel.adjustItemQuantity(entry.uid, +step)
                    },
                    onLongPressItem = onSelectItemActions,
                    onDeleteContainer = if (!container.isSystem) {
                        { viewModel.deleteCustomContainer(container.id) }
                    } else null,
                    catalogState = catalogState
                )
            }
        }

        item(key = "inventory_bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    }
}
