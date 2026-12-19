package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearSortOption
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeGearRequirements
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.viewmodel.GearShopChange
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullscreenGearShopDialog(
    character: SwadeCharacter,
    containers: List<InventoryContainer>,
    onApplyTransaction: (changes: List<GearShopChange>, purchase: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val purseMoney = (character.purseMoney ?: 0L).coerceAtLeast(0L)

    var purchaseMode by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<GearCategory?>(null) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var showOwnedOnly by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(GearSortOption.DEFAULT) }
    var selectedContainerOverride by remember { mutableStateOf<String?>(null) }

    val buyDeltas = remember { mutableStateMapOf<String, Int>() }
    val lootDeltas = remember { mutableStateMapOf<String, Int>() }

    val ownedRawCounts = remember(character.inventoryItems) {
        character.inventoryItems
            .filter { it.quantity > 0 && it.catalogGearId != null }
            .groupBy { it.catalogGearId!! }
            .mapValues { (_, entries) ->
                entries.sumOf { entry ->
                    if (entry.resolvedCategory() == GearCategory.AMMO && !entry.isAmmoNormalized) {
                        entry.quantity * SwadeAmmoRules.ammoPackSize(entry.catalogGearId)
                    } else {
                        entry.quantity
                    }
                }
            }
    }

    val basePackCounts = remember(ownedRawCounts, catalogState.revision) {
        catalogState.gear.associate { item ->
            val raw = ownedRawCounts[item.id] ?: 0
            val packCount = if (item.category == GearCategory.AMMO) {
                raw / SwadeAmmoRules.ammoPackSize(item.id)
            } else {
                raw
            }
            item.id to packCount
        }
    }

    var shopEditTick by remember { mutableIntStateOf(0) }
    val activeDeltas = if (purchaseMode) buyDeltas else lootDeltas
    val effectiveSortOwnedCounts = remember(
        purchaseMode,
        basePackCounts,
        ownedRawCounts,
        catalogState.revision,
        shopEditTick
    ) {
        catalogState.gear.associate { item ->
            val base = basePackCounts[item.id] ?: 0
            val delta = activeDeltas[item.id] ?: 0
            val effective = (base + delta).coerceAtLeast(0)
            val raw = ownedRawCounts[item.id] ?: 0
            val hasLooseAmmo = item.category == GearCategory.AMMO && raw > 0 && delta >= 0
            item.id to if (effective > 0 || hasLooseAmmo) maxOf(effective, 1) else 0
        }
    }

    val latestSortOwnedCounts by rememberUpdatedState(effectiveSortOwnedCounts)
    var sortCountsSnapshot by remember { mutableStateOf(effectiveSortOwnedCounts) }

    LaunchedEffect(
        searchQuery,
        selectedCategory,
        selectedGroup,
        showOwnedOnly,
        sortOption,
        purchaseMode,
        lang,
        langCode,
        locRev
    ) {
        if (!purchaseMode && (sortOption == GearSortOption.PRICE_ASC || sortOption == GearSortOption.PRICE_DESC)) {
            sortOption = GearSortOption.DEFAULT
        }
        sortCountsSnapshot = latestSortOwnedCounts
    }

    LaunchedEffect(shopEditTick) {
        if (shopEditTick > 0) {
            delay(2500L)
            sortCountsSnapshot = latestSortOwnedCounts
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
    val visibleSortOptions = remember(purchaseMode) {
        if (purchaseMode) {
            GearSortOption.entries
        } else {
            GearSortOption.entries.filter {
                it != GearSortOption.PRICE_ASC && it != GearSortOption.PRICE_DESC
            }
        }
    }

    val filteredGear = remember(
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

    val ownedItemTypeCount = remember(effectiveSortOwnedCounts) {
        effectiveSortOwnedCounts.values.count { it > 0 }
    }
    val activeBuyChanges = remember(shopEditTick) { buyDeltas.filterValues { it != 0 } }
    val activeLootChanges = remember(shopEditTick) { lootDeltas.filterValues { it != 0 } }
    val netBuyCost = remember(activeBuyChanges, catalogState.revision) {
        activeBuyChanges.entries.sumOf { (gearId, delta) ->
            delta.toLong() * (SwadeCatalog.gearById(gearId)?.cost ?: 0)
        }
    }
    val previewPurse = purseMoney - netBuyCost
    val hasActiveChanges = if (purchaseMode) activeBuyChanges.isNotEmpty() else activeLootChanges.isNotEmpty()
    val netLootDelta = remember(activeLootChanges) { activeLootChanges.values.sum() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
        if (!view.isInEditMode) {
            SideEffect {
                val dialogWindow = (view.parent as? DialogWindowProvider)?.window
                if (dialogWindow != null) {
                    WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                    val controller = WindowCompat.getInsetsController(dialogWindow, view)
                    controller.isAppearanceLightStatusBars = !isDarkTheme
                    controller.isAppearanceLightNavigationBars = !isDarkTheme
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("fullscreen_gear_shop_dialog")
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .artDecoSunburst(
                                lineColor = MaterialTheme.colorScheme.primary,
                                originXFraction = 0.5f,
                                originYFraction = 0.0f,
                                rayAlpha = 0.11f,
                                archAlpha = 0.13f,
                                rayCount = 14
                            )
                    ) {
                        TopAppBar(
                            windowInsets = WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                            ),
                            title = {
                                Column {
                                    Text(
                                        text = stringResource(R.string.inv_shop_dialog_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (purchaseMode) {
                                        Text(
                                            text = stringResource(R.string.inv_shop_purse_label, purseMoney),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.testTag("gear_shop_purse_label")
                                        )
                                    }
                                }
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("gear_shop_close_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.common_close)
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent
                            )
                        )
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        )
                    }
                },
                bottomBar = {
                    Surface(
                        tonalElevation = 4.dp,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gear_shop_bottom_bar")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(
                                    WindowInsets.navigationBars
                                        .union(WindowInsets.ime)
                                        .union(WindowInsets.displayCutout)
                                        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (purchaseMode) {
                                    when {
                                        !hasActiveChanges -> {
                                            Text(
                                                text = stringResource(R.string.inv_shop_no_changes_hint),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        previewPurse < 0L -> {
                                            Text(
                                                text = stringResource(R.string.inv_shop_insufficient_funds, -previewPurse),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("gear_shop_summary_text")
                                            )
                                        }
                                        else -> {
                                            val deltaText = when {
                                                netBuyCost > 0L -> stringResource(R.string.inv_shop_delta_spend, netBuyCost)
                                                netBuyCost < 0L -> stringResource(R.string.inv_shop_delta_refund, -netBuyCost)
                                                else -> stringResource(R.string.inv_shop_delta_even)
                                            }
                                            Text(
                                                text = deltaText,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (netBuyCost < 0L) {
                                                    MaterialTheme.colorScheme.tertiary
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                },
                                                modifier = Modifier.testTag("gear_shop_summary_text")
                                            )
                                            Text(
                                                text = stringResource(R.string.inv_shop_purse_after, previewPurse),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = if (hasActiveChanges) {
                                            stringResource(R.string.inv_shop_loot_summary, activeLootChanges.size)
                                        } else {
                                            stringResource(R.string.inv_shop_no_changes_hint)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (hasActiveChanges) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.testTag("gear_shop_summary_text")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            val canConfirm = hasActiveChanges && (!purchaseMode || previewPurse >= 0L)
                            val isSellingNetPositive = purchaseMode && netBuyCost < 0L
                            Button(
                                onClick = {
                                    val changes = activeDeltas.entries.mapNotNull { (gearId, delta) ->
                                        if (delta == 0) null
                                        else SwadeCatalog.gearById(gearId)?.let { def ->
                                            GearShopChange(
                                                gear = def,
                                                packDelta = delta,
                                                targetContainerId = selectedContainerOverride
                                            )
                                        }
                                    }
                                    onApplyTransaction(changes, purchaseMode)
                                },
                                enabled = canConfirm,
                                shape = CutCornerShape(8.dp),
                                colors = if (isSellingNetPositive) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                    )
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("gear_shop_confirm_btn")
                            ) {
                                Text(
                                    text = when {
                                        isSellingNetPositive -> stringResource(R.string.inv_shop_sell_btn)
                                        purchaseMode -> stringResource(R.string.inv_shop_buy_btn)
                                        netLootDelta < 0 -> stringResource(R.string.inv_shop_apply_btn)
                                        else -> stringResource(R.string.inv_shop_add_loot_btn)
                                    }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        FilterChip(
                            selected = purchaseMode,
                            onClick = { purchaseMode = true },
                            label = { Text(stringResource(R.string.inv_shop_buy_mode)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("catalog_buy_mode_chip")
                        )
                        FilterChip(
                            selected = !purchaseMode,
                            onClick = { purchaseMode = false },
                            label = { Text(stringResource(R.string.inv_shop_loot_mode)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("catalog_loot_mode_chip")
                        )
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("gear_shop_list")
                    ) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedContainerOverride == null,
                                        onClick = { selectedContainerOverride = null },
                                        label = { Text(stringResource(R.string.inv_shop_auto_container)) }
                                    )
                                }
                                items(containers, key = { it.id }) { c ->
                                    FilterChip(
                                        selected = selectedContainerOverride == c.id,
                                        onClick = { selectedContainerOverride = c.id },
                                        label = { Text(InventoryContainers.containerDisplayName(c, lang)) }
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
                                            Icon(
                                                Icons.Default.Clear,
                                                contentDescription = stringResource(R.string.common_clear_search)
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gear_shop_search_input")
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
                                        label = {
                                            Text(stringResource(R.string.builder_gear_all_count, catalogState.gear.size))
                                        }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = showOwnedOnly,
                                        onClick = { showOwnedOnly = !showOwnedOnly },
                                        label = {
                                            Text(stringResource(R.string.builder_gear_owned_count, ownedItemTypeCount))
                                        }
                                    )
                                }
                                items(GearCategory.entries, key = { it.name }) { cat ->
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
                                    items(availableGroups) { (groupKey, groupLabel) ->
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
                                items(visibleSortOptions, key = { it.name }) { option ->
                                    FilterChip(
                                        selected = sortOption == option,
                                        onClick = { sortOption = option },
                                        label = { Text(option.title(lang)) },
                                        modifier = Modifier.testTag("shop_sort_${option.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        if (filteredGear.isEmpty()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.builder_gear_empty_filter),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        items(filteredGear, key = { it.id }) { item ->
                            val rawOwned = ownedRawCounts[item.id] ?: 0
                            val baseCount = basePackCounts[item.id] ?: 0
                            val delta = activeDeltas[item.id] ?: 0
                            val displayCount = (baseCount + delta).coerceAtLeast(0)
                            val warning = remember(item, character.strengthDie, character.skills, lang, langCode, locRev, catalogState.revision) {
                                SwadeGearRequirements.evaluate(item, character, lang)
                            }
                            val looseHint = if (item.category == GearCategory.AMMO && rawOwned > 0) {
                                stringResource(R.string.inv_shop_owned_loose_pcs, rawOwned)
                            } else {
                                null
                            }

                            GearCatalogCard(
                                item = item,
                                count = displayCount,
                                warning = warning,
                                showPrice = purchaseMode,
                                alwaysShowRemoveButton = true,
                                canRemove = displayCount > 0,
                                ownedRoundsHint = looseHint,
                                addContentDescription = stringResource(R.string.inv_shop_add_cd, item.name(lang)),
                                removeContentDescription = stringResource(R.string.inv_shop_remove_cd, item.name(lang)),
                                cardTestTag = "shop_gear_card_${item.id}",
                                addTestTag = "shop_gear_add_${item.id}",
                                removeTestTag = "shop_gear_remove_${item.id}",
                                onAdd = {
                                    activeDeltas[item.id] = delta + 1
                                    shopEditTick++
                                },
                                onRemove = {
                                    if (displayCount > 0) {
                                        val nextDelta = delta - 1
                                        if (nextDelta == 0) activeDeltas.remove(item.id)
                                        else activeDeltas[item.id] = nextDelta
                                        shopEditTick++
                                    }
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}
