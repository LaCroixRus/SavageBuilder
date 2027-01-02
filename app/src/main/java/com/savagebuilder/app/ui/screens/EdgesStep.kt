package com.savagebuilder.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.model.CharacterBudgetSummary
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomTraitModuleBuilder
import com.savagebuilder.app.model.EdgeCategory
import com.savagebuilder.app.model.EdgeRequirement
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.components.CustomEdgeEditorDialog
import com.savagebuilder.app.ui.components.ModuleSourceBadge
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.viewmodel.BuilderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class EdgeSortOption(@param:StringRes val labelRes: Int) {
    DEFAULT(R.string.sort_default),
    NAME(R.string.sort_name),
    RANK(R.string.sort_rank),
    ELIGIBLE(R.string.sort_eligible)
}

@Composable
fun EdgesStep(
    character: SwadeCharacter,
    budget: CharacterBudgetSummary,
    viewModel: BuilderViewModel
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val moduleRepo = remember(context) { CustomModuleRepository.getInstance(context) }
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    var edgeQuery by remember { mutableStateOf("") }
    var selectedEdgeCategory by remember { mutableStateOf<EdgeCategory?>(null) }
    var onlyEligible by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(EdgeSortOption.DEFAULT) }
    var showCreateEdgeDialog by remember { mutableStateOf(false) }

    val autoGrantedEdges = remember(character, catalogState.revision) {
        SwadeCalculator.autoGrantedEdgeIds(character)
    }

    val edgeEligibility = remember(character, lang, langCode, locRev, catalogState.revision) {
        catalogState.edges.associate { edge ->
            edge.id to SwadeCalculator.checkEdgePrerequisites(edge, character, lang)
        }
    }
    val eligibleCount = remember(edgeEligibility) {
        edgeEligibility.values.count { it.first }
    }

    val latestEdgeIds by rememberUpdatedState(character.edgeIds)
    val latestAutoGranted by rememberUpdatedState(autoGrantedEdges)
    val latestEligibility by rememberUpdatedState(edgeEligibility)

    var sortEdgeIdsSnapshot by remember { mutableStateOf(character.edgeIds) }
    var sortAutoGrantedSnapshot by remember { mutableStateOf(autoGrantedEdges) }
    var sortEligibilitySnapshot by remember { mutableStateOf(edgeEligibility) }
    var edgeEditTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(edgeQuery, selectedEdgeCategory, onlyEligible, sortOption, character.ancestryId, langCode, locRev) {
        sortEdgeIdsSnapshot = latestEdgeIds
        sortAutoGrantedSnapshot = latestAutoGranted
        sortEligibilitySnapshot = latestEligibility
    }

    LaunchedEffect(edgeEditTick) {
        if (edgeEditTick > 0) {
            delay(2500L)
            sortEdgeIdsSnapshot = latestEdgeIds
            sortAutoGrantedSnapshot = latestAutoGranted
            sortEligibilitySnapshot = latestEligibility
        }
    }

    val edges = remember(
        selectedEdgeCategory,
        edgeQuery,
        onlyEligible,
        sortOption,
        sortEligibilitySnapshot,
        sortEdgeIdsSnapshot,
        sortAutoGrantedSnapshot,
        lang,
        langCode,
        locRev,
        catalogState.revision
    ) {
        val base = catalogState.edges.filter { edge ->
            val matchesCat = selectedEdgeCategory == null || edge.category == selectedEdgeCategory
            val matchesQuery = edgeQuery.isBlank() ||
                edge.name(lang).contains(edgeQuery, ignoreCase = true) ||
                edge.description(lang).contains(edgeQuery, ignoreCase = true) ||
                edge.reqSummary(lang).contains(edgeQuery, ignoreCase = true)
            val isEligible = sortEligibilitySnapshot[edge.id]?.first == true
            val matchesEligibility = !onlyEligible || isEligible ||
                edge.id in sortEdgeIdsSnapshot || edge.id in sortAutoGrantedSnapshot
            matchesCat && matchesQuery && matchesEligibility
        }
        base.sortedWith { a, b ->
            val aTaken = a.id in sortEdgeIdsSnapshot || a.id in sortAutoGrantedSnapshot
            val bTaken = b.id in sortEdgeIdsSnapshot || b.id in sortAutoGrantedSnapshot
            if (aTaken != bTaken) {
                return@sortedWith if (aTaken) -1 else 1
            }
            when (sortOption) {
                EdgeSortOption.DEFAULT -> 0
                EdgeSortOption.NAME -> a.name(lang).compareTo(b.name(lang), ignoreCase = true)
                EdgeSortOption.RANK -> {
                    val aRank = a.requirements.filterIsInstance<EdgeRequirement.RankReq>()
                        .maxOfOrNull { it.minRank.ordinal } ?: 0
                    val bRank = b.requirements.filterIsInstance<EdgeRequirement.RankReq>()
                        .maxOfOrNull { it.minRank.ordinal } ?: 0
                    val cmp = aRank.compareTo(bRank)
                    if (cmp != 0) cmp else a.name(lang).compareTo(b.name(lang), ignoreCase = true)
                }
                EdgeSortOption.ELIGIBLE -> {
                    val aOk = sortEligibilitySnapshot[a.id]?.first == true
                    val bOk = sortEligibilitySnapshot[b.id]?.first == true
                    if (aOk != bOk) {
                        if (aOk) -1 else 1
                    } else {
                        a.name(lang).compareTo(b.name(lang), ignoreCase = true)
                    }
                }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            EdgesSummaryCard(budget = budget)
        }

        item {
            OutlinedTextField(
                value = edgeQuery,
                onValueChange = { edgeQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.builder_edges_search_placeholder, catalogState.edges.size)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edges_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedEdgeCategory == null && !onlyEligible,
                        onClick = {
                            selectedEdgeCategory = null
                            onlyEligible = false
                        },
                        label = { Text(stringResource(R.string.builder_edges_all_count, catalogState.edges.size)) }
                    )
                }
                item {
                    FilterChip(
                        selected = onlyEligible,
                        onClick = { onlyEligible = !onlyEligible },
                        label = { Text(stringResource(R.string.builder_edges_eligible_count, eligibleCount)) },
                        modifier = Modifier.testTag("edges_filter_eligible")
                    )
                }
                items(EdgeCategory.entries, key = { it.name }, contentType = { "edge_cat_chip" }) { cat ->
                    FilterChip(
                        selected = selectedEdgeCategory == cat,
                        onClick = {
                            selectedEdgeCategory = if (selectedEdgeCategory == cat) null else cat
                        },
                        label = { Text(cat.title(lang)) }
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EdgeSortOption.entries, key = { it.name }, contentType = { "sort_chip" }) { opt ->
                    FilterChip(
                        selected = sortOption == opt,
                        onClick = { sortOption = opt },
                        label = { Text(stringResource(opt.labelRes)) },
                        modifier = Modifier.testTag("edges_sort_${opt.name.lowercase()}")
                    )
                }
            }
        }

        item {
            val thirdBadgePreview = remember {
                ModuleBadgeInfo(
                    moduleId = "preview_3rd_edge",
                    moduleName = "3rd",
                    badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
                    badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX
                )
            }
            OutlinedButton(
                onClick = { showCreateEdgeDialog = true },
                shape = CutCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edges_create_custom_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.AddCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.builder_create_custom_edge),
                    modifier = Modifier.weight(1f)
                )
                ModuleSourceBadge(badge = thirdBadgePreview)
            }
        }

        items(edges, key = { it.id }, contentType = { "edge_card" }) { edge ->
            val isPurchased = edge.id in character.edgeIds
            val isAutoGranted = edge.id in autoGrantedEdges
            val isTaken = isPurchased || isAutoGranted
            val (prereqOk, reason) = edgeEligibility[edge.id]
                ?: SwadeCalculator.checkEdgePrerequisites(edge, character, lang)

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isTaken) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    when {
                        isTaken -> MaterialTheme.colorScheme.primary
                        prereqOk -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    }
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .testTag("edge_card_${edge.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val edgeBadge = catalogState.itemBadges[edge.id]
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = edge.name(lang),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (edgeBadge != null) {
                                    ModuleSourceBadge(badge = edgeBadge)
                                }
                            }
                            Text(
                                text = "${edge.category.title(lang)} • ${edge.reqSummary(lang)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (prereqOk || isTaken) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error
                            )
                        }
                        FilterChip(
                            selected = isTaken,
                            enabled = !isAutoGranted,
                            onClick = {
                                viewModel.toggleEdge(edge)
                                edgeEditTick++
                            },
                            label = {
                                Text(
                                    stringResource(
                                        when {
                                            isAutoGranted -> R.string.builder_edge_free
                                            isPurchased -> R.string.builder_edge_taken
                                            else -> R.string.builder_edge_take
                                        }
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = when {
                                        isTaken -> Icons.Default.Check
                                        !prereqOk -> Icons.Default.Lock
                                        else -> Icons.Default.Add
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("edge_toggle_${edge.id}")
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = edge.description(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!prereqOk && !isTaken && reason != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.builder_edge_unavailable, reason),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showCreateEdgeDialog) {
        CustomEdgeEditorDialog(
            initialDraft = null,
            onConfirm = { draft ->
                showCreateEdgeDialog = false
                val pkg = CustomTraitModuleBuilder.buildEdgePackage(draft)
                scope.launch {
                    moduleRepo.saveConstructedTraitModule(existingModuleId = null, parsedPackage = pkg)
                        .onSuccess { savedMeta ->
                            viewModel.notifyMessage(
                                context.getString(R.string.builder_custom_edge_saved, savedMeta.name)
                            )
                        }
                }
            },
            onDismiss = { showCreateEdgeDialog = false }
        )
    }
}

@Composable
private fun EdgesSummaryCard(
    budget: CharacterBudgetSummary
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("edges_summary_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = stringResource(R.string.builder_edges_summary_base, budget.edgeSpent, budget.edgeBudget),
                style = MaterialTheme.typography.titleSmall,
                color = if (budget.edgeSpent > budget.edgeBudget) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            )

            Text(
                text = stringResource(R.string.builder_edges_hint_auto),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
