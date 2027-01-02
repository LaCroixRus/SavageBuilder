package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CharacterBudgetSummary
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearSortOption
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeGearRequirements
import com.savagebuilder.app.ui.components.GearCatalogCard
import com.savagebuilder.app.ui.components.filterAndSortCatalogGear
import com.savagebuilder.app.ui.components.formatInventoryWeight
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.viewmodel.BuilderViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun GearStep(
    character: SwadeCharacter,
    budget: CharacterBudgetSummary,
    viewModel: BuilderViewModel
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<GearCategory?>(null) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var showOwnedOnly by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(GearSortOption.DEFAULT) }

    val itemCounts = remember(character.gearIds) {
        character.gearIds.groupingBy { it }.eachCount()
    }
    val latestItemCounts by rememberUpdatedState(itemCounts)
    var sortCountsSnapshot by remember { mutableStateOf(itemCounts) }
    var gearEditTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(searchQuery, selectedCategory, selectedGroup, showOwnedOnly, sortOption, lang, langCode, locRev) {
        sortCountsSnapshot = latestItemCounts
    }

    LaunchedEffect(gearEditTick) {
        if (gearEditTick > 0) {
            delay(2500L)
            sortCountsSnapshot = latestItemCounts
        }
    }

    val categoryCounts = remember(catalogState.revision) {
        catalogState.gear.groupingBy { it.category }.eachCount()
    }
    val availableGroups = remember(selectedCategory, lang, langCode, locRev, catalogState.revision) {
        val cat = selectedCategory ?: return@remember emptyList()
        catalogState.gear
            .filter { it.category == cat && it.groupRu.isNotBlank() }
            .distinctBy { it.groupRu }
            .map { it.groupRu to it.group(lang) }
    }
    val gearList = remember(
        searchQuery,
        selectedCategory,
        selectedGroup,
        showOwnedOnly,
        sortOption,
        sortCountsSnapshot,
        lang,
        langCode,
        locRev,
        catalogState.revision
    ) {
        filterAndSortCatalogGear(
            searchQuery = searchQuery,
            selectedCategory = selectedCategory,
            selectedGroup = selectedGroup,
            showOwnedOnly = showOwnedOnly,
            sortOption = sortOption,
            ownedSnapshot = sortCountsSnapshot,
            lang = lang
        )
    }
    val remainingFunds = budget.startingWealth - budget.wealthSpent
    val ownedTotalCount = character.gearIds.size

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (remainingFunds >= 0) {
                                stringResource(R.string.builder_gear_wealth_left, remainingFunds)
                            } else {
                                stringResource(R.string.builder_gear_wealth_overspent, -remainingFunds)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (remainingFunds < 0) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(
                                R.string.builder_gear_wealth_spent,
                                budget.wealthSpent,
                                budget.startingWealth
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = {
                            if (budget.startingWealth <= 0) 1f
                            else (budget.wealthSpent.toFloat() / budget.startingWealth).coerceIn(0f, 1f)
                        },
                        color = if (remainingFunds < 0) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val overloadSuffix = if (budget.isOverloaded) {
                        stringResource(R.string.builder_gear_overloaded_suffix)
                    } else ""
                    Text(
                        text = stringResource(
                            R.string.builder_gear_weight,
                            formatInventoryWeight(budget.totalWeight),
                            "%.0f".format(Locale.US, budget.loadLimit)
                        ) + overloadSuffix,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (budget.isOverloaded) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.builder_gear_search_placeholder)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.common_clear_search))
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gear_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null && !showOwnedOnly,
                        onClick = {
                            selectedCategory = null
                            selectedGroup = null
                            showOwnedOnly = false
                        },
                        label = { Text(stringResource(R.string.builder_gear_all_count, catalogState.gear.size)) }
                    )
                }
                item {
                    FilterChip(
                        selected = showOwnedOnly,
                        onClick = { showOwnedOnly = !showOwnedOnly },
                        label = { Text(stringResource(R.string.builder_gear_owned_count, ownedTotalCount)) }
                    )
                }
                items(GearCategory.entries, key = { "cat_${it.name}" }, contentType = { "gear_cat_chip" }) { cat ->
                    val countInCat = categoryCounts[cat] ?: 0
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = if (selectedCategory == cat) null else cat
                            selectedGroup = null
                        },
                        label = { Text("${cat.title(lang)} ($countInCat)") }
                    )
                }
            }
        }

        if (availableGroups.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedGroup == null,
                            onClick = { selectedGroup = null },
                            label = { Text(stringResource(R.string.builder_gear_all_subgroups)) }
                        )
                    }
                    items(availableGroups, key = { "grp_${it.first}" }, contentType = { "gear_group_chip" }) { (groupKey, groupLabel) ->
                        FilterChip(
                            selected = selectedGroup == groupKey,
                            onClick = {
                                selectedGroup = if (selectedGroup == groupKey) null else groupKey
                            },
                            label = { Text(groupLabel) }
                        )
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GearSortOption.entries, key = { "sort_${it.name}" }, contentType = { "sort_chip" }) { opt ->
                    FilterChip(
                        selected = sortOption == opt,
                        onClick = { sortOption = opt },
                        label = { Text(opt.title(lang)) },
                        modifier = Modifier.testTag("gear_sort_${opt.name.lowercase()}")
                    )
                }
            }
        }

        if (gearList.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            if (showOwnedOnly && ownedTotalCount == 0) R.string.builder_gear_empty_owned
                            else R.string.builder_gear_empty_filter
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        items(gearList, key = { it.id }, contentType = { "gear_catalog_card" }) { item ->
            val count = itemCounts[item.id] ?: 0
            val warning = remember(item, character.strengthDie, character.skills, lang, langCode, locRev, catalogState.revision) {
                SwadeGearRequirements.evaluate(item, character, lang)
            }
            GearCatalogCard(
                item = item,
                count = count,
                warning = warning,
                onAdd = {
                    viewModel.addGear(item.id)
                    gearEditTick++
                },
                onRemove = {
                    viewModel.removeGear(item.id)
                    gearEditTick++
                },
                cardTestTag = "gear_card_${item.id}",
                catalogState = catalogState,
                modifier = Modifier.animateItem()
            )
        }
    }
}
