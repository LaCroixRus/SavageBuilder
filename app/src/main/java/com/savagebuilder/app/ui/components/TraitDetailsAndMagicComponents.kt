package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import androidx.compose.material.icons.filled.Extension
import com.savagebuilder.app.model.MissingEmbeddedBundle
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeAncestry
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.theme.LocalAppLanguage

data class TraitDetailInfo(
    val title: String,
    val badge: String,
    val meta: String? = null,
    val description: String,
    val sourceBadge: ModuleBadgeInfo? = null,
    val itemId: String? = null,
    val isEmbedded: Boolean = false,
    val saveBundle: MissingEmbeddedBundle? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TraitsInteractiveCard(
    character: SwadeCharacter,
    ancestry: SwadeAncestry?,
    onSelectTrait: (TraitDetailInfo) -> Unit,
    onNotesChange: ((String) -> Unit)? = null,
    onOpenNotesEditor: (() -> Unit)? = null
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val snapHash = character.traitSnapshots?.contentHash
    val useEmbeddedIds = character.traitSnapshots?.useEmbeddedIds
    val effectiveHindranceIds = remember(character.ancestryId, character.hindrances, catalogState.revision) {
        SwadeCalculator.effectiveHindranceIds(character)
    }
    val hindrances = remember(effectiveHindranceIds, snapHash, useEmbeddedIds, catalogState.revision) {
        effectiveHindranceIds.mapNotNull { SwadeCatalog.resolveHindrance(character, it) }
    }
    val missingHindranceIds = remember(effectiveHindranceIds, snapHash, useEmbeddedIds, catalogState.revision) {
        effectiveHindranceIds.filter { SwadeCatalog.resolveHindrance(character, it) == null }
    }
    val effectiveEdgeIds = remember(character.ancestryId, character.edgeIds, catalogState.revision) {
        SwadeCalculator.effectiveEdgeIds(character)
    }
    val edges = remember(effectiveEdgeIds, snapHash, useEmbeddedIds, catalogState.revision) {
        effectiveEdgeIds.mapNotNull { SwadeCatalog.resolveEdge(character, it) }
    }
    val missingEdgeIds = remember(effectiveEdgeIds, snapHash, useEmbeddedIds, catalogState.revision) {
        effectiveEdgeIds.filter { SwadeCatalog.resolveEdge(character, it) == null }
    }

    ArtDecoFramedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ArtDecoSectionHeader(
                    title = stringResource(R.string.traits_card_title)
                )
                Text(
                    text = stringResource(R.string.traits_card_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (ancestry != null && ancestry.abilities.isNotEmpty()) {
                val heritageLabel = if (ancestry.hasHeritageChoice) {
                    if (character.halfElfHeritage == "elven") {
                        stringResource(R.string.traits_racial_elven)
                    } else {
                        stringResource(R.string.traits_racial_human)
                    }
                } else {
                    stringResource(R.string.traits_racial_abilities)
                }
                Text(
                    text = heritageLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val abilityBadge = stringResource(R.string.traits_ability_badge, ancestry.name(lang))
                    val ancestrySourceBadge = catalogState.itemBadges[ancestry.id]
                    ancestry.abilities.forEachIndexed { idx, ability ->
                        val abilityTitle = if (
                            ability.abilityId == "swade_core:ability_grant_hindrance" &&
                            ability.targetId != null
                        ) {
                            SwadeCatalog.resolveHindrance(character, ability.targetId)?.name(lang)
                                ?: ability.name(ancestry.id, idx, lang)
                        } else {
                            ability.name(ancestry.id, idx, lang)
                        }
                        val sourceBadge = catalogState.itemBadges[ability.abilityId] ?: ancestrySourceBadge
                        TraitChipButton(
                            label = abilityTitle,
                            sourceBadge = sourceBadge,
                            onClick = {
                                onSelectTrait(
                                    TraitDetailInfo(
                                        title = abilityTitle,
                                        badge = abilityBadge,
                                        meta = null,
                                        description = ability.description(ancestry.id, idx, lang),
                                        sourceBadge = sourceBadge
                                    )
                                )
                            },
                            tag = "trait_ability_${ability.targetId ?: ability.abilityId}"
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.builder_budget_hindrances),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hindrances.isEmpty() && missingHindranceIds.isEmpty()) {
                Text(stringResource(R.string.common_none), style = MaterialTheme.typography.bodyMedium)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    hindrances.forEach { h ->
                        val hindBadge = stringResource(R.string.traits_hindrance_badge, h.level.title(lang))
                        val hindPts = stringResource(R.string.traits_hindrance_pts, h.level.points)
                        val isEmbedded = SwadeCatalog.isUsingEmbeddedHindrance(character, h.id)
                        val sourceBadge = if (isEmbedded) null else SwadeCatalog.badgeForCharacterItem(character, h.id)
                        val saveBundle = if (isEmbedded) {
                            character.traitSnapshots?.hindranceEntry(h.id)?.let {
                                MissingEmbeddedBundle(hindrances = listOf(it))
                            }
                        } else null
                        TraitChipButton(
                            label = "${h.name(lang)} (${h.level.title(lang)})",
                            sourceBadge = sourceBadge,
                            isEmbedded = isEmbedded,
                            onClick = {
                                onSelectTrait(
                                    TraitDetailInfo(
                                        title = h.name(lang),
                                        badge = hindBadge,
                                        meta = hindPts,
                                        description = h.description(lang),
                                        sourceBadge = SwadeCatalog.badgeForCharacterItem(character, h.id),
                                        itemId = h.id,
                                        isEmbedded = isEmbedded,
                                        saveBundle = saveBundle
                                    )
                                )
                            },
                            tag = "trait_hindrance_${h.id}"
                        )
                    }
                    missingHindranceIds.forEach { missingId ->
                        DisabledTraitChip(
                            id = missingId,
                            tag = "trait_hindrance_missing_$missingId"
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.builder_budget_edges),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (edges.isEmpty() && missingEdgeIds.isEmpty()) {
                Text(stringResource(R.string.common_none), style = MaterialTheme.typography.bodyMedium)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    edges.forEach { e ->
                        val edgeBadge = stringResource(R.string.traits_edge_badge, e.category.title(lang))
                        val edgeReqs = if (e.reqSummary(lang).isNotBlank()) {
                            stringResource(R.string.traits_edge_reqs, e.reqSummary(lang))
                        } else null
                        val isEmbedded = SwadeCatalog.isUsingEmbeddedEdge(character, e.id)
                        val sourceBadge = if (isEmbedded) null else SwadeCatalog.badgeForCharacterItem(character, e.id)
                        val saveBundle = if (isEmbedded) {
                            character.traitSnapshots?.edgeEntry(e.id)?.let {
                                MissingEmbeddedBundle(edges = listOf(it))
                            }
                        } else null
                        TraitChipButton(
                            label = e.name(lang),
                            sourceBadge = sourceBadge,
                            isEmbedded = isEmbedded,
                            onClick = {
                                onSelectTrait(
                                    TraitDetailInfo(
                                        title = e.name(lang),
                                        badge = edgeBadge,
                                        meta = edgeReqs,
                                        description = e.description(lang),
                                        sourceBadge = SwadeCatalog.badgeForCharacterItem(character, e.id),
                                        itemId = e.id,
                                        isEmbedded = isEmbedded,
                                        saveBundle = saveBundle
                                    )
                                )
                            },
                            tag = "trait_edge_${e.id}"
                        )
                    }
                    missingEdgeIds.forEach { missingId ->
                        DisabledTraitChip(
                            id = missingId,
                            tag = "trait_edge_missing_$missingId"
                        )
                    }
                }
            }

            if (onNotesChange != null) {
                PlayerNotesPreviewCard(
                    notes = character.notes,
                    onNotesChange = onNotesChange,
                    onOpenEditor = { onOpenNotesEditor?.invoke() }
                )
            }
        }
    }
}

@Composable
private fun TraitChipButton(
    label: String,
    sourceBadge: ModuleBadgeInfo? = null,
    isEmbedded: Boolean = false,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CutCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (isEmbedded) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CutCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (isEmbedded) {
                EmbeddedTraitBadge()
            } else if (sourceBadge != null) {
                ModuleSourceBadge(badge = sourceBadge)
            }
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = stringResource(R.string.traits_show_desc_cd, label),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun DisabledTraitChip(
    id: String,
    tag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = CutCornerShape(6.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier.testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = id.substringAfter(':'),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DisabledModuleBadge()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TraitDetailDialog(
    trait: TraitDetailInfo,
    onSaveAsModule: ((MissingEmbeddedBundle) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = trait.badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = trait.title,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (trait.isEmbedded) {
                        EmbeddedTraitBadge(
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    } else if (trait.sourceBadge != null) {
                        ModuleSourceBadge(
                            badge = trait.sourceBadge,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (trait.isEmbedded) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = CutCornerShape(6.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trait_embedded_readonly_banner")
                    ) {
                        Text(
                            text = stringResource(R.string.trait_embedded_readonly_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (!trait.meta.isNullOrBlank()) {
                    Text(
                        text = trait.meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider()
                Text(
                    text = trait.description.ifBlank { stringResource(R.string.common_no_description) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (trait.isEmbedded && trait.saveBundle != null && onSaveAsModule != null) {
                    Button(
                        onClick = { onSaveAsModule(trait.saveBundle) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .testTag("trait_save_as_module_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Extension,
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp)
                                .padding(end = 4.dp)
                        )
                        Text(stringResource(R.string.ancestry_save_as_module_button))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        }
    )
}
