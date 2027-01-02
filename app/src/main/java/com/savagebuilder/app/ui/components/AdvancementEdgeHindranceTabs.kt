package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AdvanceRewardAction
import com.savagebuilder.app.model.EdgeCategory
import com.savagebuilder.app.model.HindranceSeverity
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeAdvancementEngine
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeEdgeDef
import com.savagebuilder.app.model.SwadeHindranceDef
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource

internal data class EdgeEligibilityItem(
    val edge: SwadeEdgeDef,
    val eligible: Boolean,
    val reason: String?
)

@Composable
internal fun EdgeRewardTab(
    evalChar: SwadeCharacter,
    targetStepIndex: Int,
    selectedEdgeId: String?,
    onSelectEdge: (String) -> Unit,
    isWildCard: Boolean = true
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<EdgeCategory?>(null) }

    val items = remember(evalChar, targetStepIndex, query, selectedCategory, isWildCard, lang, langCode, locRev, catalogState.revision) {
        catalogState.edges
            .asSequence()
            .filter { edge ->
                val matchesCat = selectedCategory == null || edge.category == selectedCategory
                val matchesQuery = query.isBlank() ||
                    edge.name(lang).contains(query, ignoreCase = true) ||
                    edge.description(lang).contains(query, ignoreCase = true)
                matchesCat && matchesQuery
            }
            .map { edge ->
                val (ok, reason) = SwadeAdvancementEngine.edgeEligibility(
                    evalChar,
                    targetStepIndex,
                    edge,
                    lang,
                    isWildCard
                )
                EdgeEligibilityItem(edge, ok, reason)
            }
            .sortedWith(
                compareByDescending<EdgeEligibilityItem> { it.eligible }
                    .thenBy { edgeMinRank(it.edge).minAdvances }
                    .thenBy { it.edge.name(lang) }
            )
            .toList()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("adv_edge_list")
    ) {
        item {
            Text(
                text = stringResource(R.string.adv_edge_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.adv_edge_search_placeholder),
                testTag = "adv_edge_search_input"
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text(stringResource(R.string.common_all)) }
                    )
                }
                items(EdgeCategory.entries, key = { "edge_cat_${it.id}" }, contentType = { "edge_category_chip" }) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                        label = { Text(category.title(lang)) }
                    )
                }
            }
        }
        if (items.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.adv_edge_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        } else {
            items(items, key = { it.edge.id }, contentType = { "adv_edge_card" }) { entry ->
                val isSelected = selectedEdgeId == entry.edge.id
                SelectableOptionCard(
                    selected = isSelected,
                    enabled = entry.eligible,
                    onClick = { onSelectEdge(entry.edge.id) },
                    testTag = "adv_edge_item_${entry.edge.id}"
                ) {
                    val edgeBadge = catalogState.itemBadges[entry.edge.id]
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = entry.edge.name(lang),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (entry.eligible) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                },
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (edgeBadge != null) {
                                ModuleSourceBadge(badge = edgeBadge)
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = CutCornerShape(4.dp)
                        ) {
                            Text(
                                text = edgeMinRank(entry.edge).title(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${entry.edge.category.title(lang)} • ${entry.edge.reqSummary(lang)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = entry.edge.description(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!entry.eligible && entry.reason != null) {
                        LockReasonRow(reason = entry.reason)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HindranceRewardTab(
    character: SwadeCharacter,
    evalChar: SwadeCharacter,
    targetStepIndex: Int,
    isNewStep: Boolean,
    selectedAction: AdvanceRewardAction?,
    onSelectAction: (AdvanceRewardAction) -> Unit
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val ancestry = remember(evalChar.ancestryId, evalChar.ancestrySnapshot?.contentHash, evalChar.useEmbeddedAncestrySnapshot, catalogState.revision) {
        SwadeCatalog.resolveAncestry(evalChar)
    }
    val acquiredHindrances = remember(evalChar.hindrances, ancestry.racialHindranceIds, catalogState.revision) {
        evalChar.hindrances
            .filterNot { it in ancestry.racialHindranceIds }
            .mapNotNull { SwadeCatalog.hindranceById(it) }
    }
    val minorHindrances = remember(acquiredHindrances) {
        acquiredHindrances.filter { it.level == HindranceSeverity.MINOR }
    }
    val majorHindrances = remember(acquiredHindrances) {
        acquiredHindrances.filter { it.level == HindranceSeverity.MAJOR }
    }
    val deferredAll = remember(character) { SwadeAdvancementEngine.deferredStepIndices(character) }
    val partnerSteps = remember(deferredAll, targetStepIndex) {
        deferredAll.filter { it != targetStepIndex }
    }
    val canSpendTwoDeferred = !isNewStep && partnerSteps.isNotEmpty()
    var chosenPartnerStep by remember(partnerSteps, targetStepIndex) {
        mutableStateOf(partnerSteps.firstOrNull())
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("adv_hindrance_list")
    ) {
        if (acquiredHindrances.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.adv_hindrance_none_removable),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(R.string.adv_hindrance_racial_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            if (minorHindrances.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.adv_hindrance_minor_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(minorHindrances, key = { "minor_${it.id}" }, contentType = { "adv_minor_hindrance" }) { def ->
                    val action = AdvanceRewardAction.RemoveMinorHindrance(def.id)
                    HindranceOptionCard(
                        def = def,
                        sourceBadge = catalogState.itemBadges[def.id],
                        actionLabel = stringResource(R.string.adv_hindrance_remove_minor_btn),
                        selected = selectedAction == action,
                        enabled = true,
                        lockReason = null,
                        onClick = { onSelectAction(action) },
                        testTag = "adv_hind_remove_minor_${def.id}"
                    )
                }
            }

            if (majorHindrances.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.adv_hindrance_reduce_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(majorHindrances, key = { "reduce_${it.id}" }, contentType = { "adv_reduce_hindrance" }) { def ->
                    val minorVariant = SwadeAdvancementEngine.minorVersionForMajor(def)
                    val action = AdvanceRewardAction.ReduceMajorHindrance(def.id)
                    HindranceOptionCard(
                        def = def,
                        sourceBadge = catalogState.itemBadges[def.id],
                        actionLabel = if (minorVariant != null) {
                            stringResource(
                                R.string.adv_hindrance_reduce_major_btn,
                                minorVariant.name(lang)
                            )
                        } else {
                            stringResource(R.string.adv_hindrance_reduce_section)
                        },
                        selected = selectedAction == action,
                        enabled = minorVariant != null,
                        lockReason = if (minorVariant == null) {
                            stringResource(R.string.adv_hindrance_no_reduce_variant)
                        } else null,
                        onClick = { onSelectAction(action) },
                        testTag = "adv_hind_reduce_major_${def.id}"
                    )
                }

                item {
                    Text(
                        text = stringResource(R.string.adv_hindrance_remove_major_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (canSpendTwoDeferred && partnerSteps.size > 1) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.adv_hindrance_partner_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                partnerSteps.forEach { step ->
                                    val stepRank = SwadeAdvancementEngine.rankForStep(step)
                                    FilterChip(
                                        selected = chosenPartnerStep == step,
                                        onClick = {
                                            chosenPartnerStep = step
                                            val cur = selectedAction
                                            if (cur is AdvanceRewardAction.RemoveMajorHindrancePair) {
                                                onSelectAction(cur.copy(partnerStepIndex = step))
                                            }
                                        },
                                        label = {
                                            Text(
                                                stringResource(
                                                    R.string.adv_hindrance_partner_chip,
                                                    step,
                                                    SwadeAdvancementEngine.rankLetter(stepRank, lang)
                                                )
                                            )
                                        },
                                        modifier = Modifier.testTag("adv_partner_step_$step")
                                    )
                                }
                            }
                        }
                    }
                }

                items(majorHindrances, key = { "pair_${it.id}" }, contentType = { "adv_pair_hindrance" }) { def ->
                    val partner = chosenPartnerStep
                    val action = if (canSpendTwoDeferred && partner != null) {
                        AdvanceRewardAction.RemoveMajorHindrancePair(def.id, partner)
                    } else null
                    HindranceOptionCard(
                        def = def,
                        sourceBadge = catalogState.itemBadges[def.id],
                        actionLabel = stringResource(R.string.adv_hindrance_remove_major_btn),
                        selected = action != null && selectedAction == action,
                        enabled = canSpendTwoDeferred && partner != null,
                        lockReason = if (!canSpendTwoDeferred) {
                            stringResource(R.string.adv_hindrance_need_two_deferred, deferredAll.size)
                        } else null,
                        onClick = { if (action != null) onSelectAction(action) },
                        testTag = "adv_hind_remove_major_pair_${def.id}"
                    )
                }
            }
        }
    }
}

@Composable
internal fun HindranceOptionCard(
    def: SwadeHindranceDef,
    sourceBadge: ModuleBadgeInfo? = null,
    actionLabel: String,
    selected: Boolean,
    enabled: Boolean,
    lockReason: String?,
    onClick: () -> Unit,
    testTag: String
) {
    val lang = LocalAppLanguage.current
    SelectableOptionCard(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        testTag = testTag
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = def.name(lang),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                },
                modifier = Modifier.weight(1f, fill = false)
            )
            if (sourceBadge != null) {
                ModuleSourceBadge(badge = sourceBadge)
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = def.description(lang),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!enabled && lockReason != null) {
            LockReasonRow(reason = lockReason)
        }
    }
}
