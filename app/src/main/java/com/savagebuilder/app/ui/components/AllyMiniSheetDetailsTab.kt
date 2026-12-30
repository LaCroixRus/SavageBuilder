package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AllyDetailsTab(
    ally: SwadeAlly,
    notesDraft: String,
    onNotesChange: (String) -> Unit,
    onEditIdentity: () -> Unit,
    onPickAncestry: () -> Unit,
    onSelectHeritage: (String) -> Unit,
    onOpenEdges: () -> Unit,
    onOpenHindrances: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val lang = LocalAppLanguage.current
    val char = ally.character
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val ancestry = remember(
        catalogState.revision,
        char.ancestryId,
        char.ancestrySnapshot?.contentHash,
        char.useEmbeddedAncestrySnapshot,
        lang
    ) {
        SwadeCatalog.resolveAncestry(char)
    }
    val ancestryName = remember(ancestry, lang) { ancestry.name(lang) }
    val racialBadge = stringResource(R.string.ally_racial_badge)
    val racialEdgeIds = remember(ancestry) { ancestry.racialEdgeIds.distinct() }
    val racialEdgeSet = remember(racialEdgeIds) { racialEdgeIds.toSet() }
    val userEdgeIds = remember(char.edgeIds, racialEdgeSet) { char.edgeIds.filterNot { it in racialEdgeSet } }
    val racialHindranceIds = remember(ancestry) { ancestry.racialHindranceIds.distinct() }
    val racialHindranceSet = remember(racialHindranceIds) { racialHindranceIds.toSet() }
    val userHindranceIds = remember(char.hindrances, racialHindranceSet) { char.hindrances.filterNot { it in racialHindranceSet } }

    var infoPopup by remember(ally.id) { mutableStateOf<AllyDetailInfoPopup?>(null) }
    infoPopup?.let { popup ->
        AllyTraitInfoDialog(
            title = popup.title,
            subtitle = popup.subtitle,
            badge = popup.badge,
            requirements = popup.requirements,
            description = popup.description,
            tagPrefix = "ally_detail_info",
            onDismiss = { infoPopup = null }
        )
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("ally_sheet_details_tab")
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = CutCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = char.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            val meta = listOfNotNull(
                                char.concept.ifBlank { null },
                                stringResource(if (ally.isWildCard) R.string.ally_role_wild_card else R.string.ally_role_extra)
                            ).joinToString(" • ")
                            Text(text = meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onEditIdentity, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.ally_edit_identity_title))
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.ally_ancestry_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = ancestryName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = onPickAncestry,
                            shape = CutCornerShape(6.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_details_ancestry_btn")
                        ) {
                            Text(stringResource(R.string.ally_change_ancestry_btn))
                        }
                    }

                    if (ancestry.hasHeritageChoice) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.ally_heritage_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = char.halfElfHeritage != "elven",
                                    onClick = { onSelectHeritage("human") },
                                    label = { Text(stringResource(R.string.ally_heritage_human)) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_heritage_human_chip")
                                )
                                FilterChip(
                                    selected = char.halfElfHeritage == "elven",
                                    onClick = { onSelectHeritage("elven") },
                                    label = { Text(stringResource(R.string.ally_heritage_elven)) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_heritage_elven_chip")
                                )
                            }
                        }
                    }
                }
            }
        }

        if (ancestry.abilities.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.ally_section_racial_abilities),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ancestry.abilities.forEachIndexed { idx, ability ->
                        val abName = ability.name(ancestry.id, idx, lang)
                        val abDesc = ability.description(ancestry.id, idx, lang)
                        val borderColor = when (ability.polarity.lowercase()) {
                            "negative" -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            "positive" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = CutCornerShape(6.dp),
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    infoPopup = AllyDetailInfoPopup(
                                        title = abName,
                                        subtitle = ancestryName,
                                        badge = racialBadge,
                                        description = abDesc
                                    )
                                }
                                .testTag("ally_racial_ability_chip_$idx")
                        ) {
                            Text(
                                text = abName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.ally_section_edges),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onOpenEdges, modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_edit_edges_btn")) {
                    Text(stringResource(R.string.ally_add_edge))
                }
            }
            if (racialEdgeIds.isEmpty() && userEdgeIds.isEmpty()) {
                Text(stringResource(R.string.ally_none_placeholder), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    racialEdgeIds.forEach { id ->
                        val edgeDef = SwadeCatalog.resolveEdge(char, id)
                        val edgeName = edgeDef?.name(lang) ?: id.substringAfter(':')
                        val racialNote = stringResource(R.string.ally_info_racial_source)
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                            shape = CutCornerShape(6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    val baseDesc = edgeDef?.description(lang).orEmpty()
                                    val fullDesc = if (baseDesc.isNotBlank()) "$baseDesc\n\n$racialNote" else racialNote
                                    infoPopup = AllyDetailInfoPopup(
                                        title = edgeName,
                                        subtitle = edgeDef?.category?.title(lang),
                                        badge = racialBadge,
                                        requirements = edgeDef?.reqSummary(lang)?.ifBlank { null },
                                        description = fullDesc
                                    )
                                }
                                .testTag("ally_detail_edge_racial_$id")
                        ) {
                            Text(
                                text = "$edgeName ($racialBadge)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    userEdgeIds.forEach { id ->
                        val edgeDef = SwadeCatalog.resolveEdge(char, id)
                        val edgeName = edgeDef?.name(lang) ?: id.substringAfter(':')
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = CutCornerShape(6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    infoPopup = AllyDetailInfoPopup(
                                        title = edgeName,
                                        subtitle = edgeDef?.category?.title(lang),
                                        requirements = edgeDef?.reqSummary(lang)?.ifBlank { null },
                                        description = edgeDef?.description(lang).orEmpty()
                                    )
                                }
                                .testTag("ally_detail_edge_$id")
                        ) {
                            Text(
                                text = edgeName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.ally_section_hindrances),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onOpenHindrances, modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_edit_hindrances_btn")) {
                    Text(stringResource(R.string.ally_add_hindrance))
                }
            }
            if (racialHindranceIds.isEmpty() && userHindranceIds.isEmpty()) {
                Text(stringResource(R.string.ally_none_placeholder), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    racialHindranceIds.forEach { id ->
                        val def = SwadeCatalog.resolveHindrance(char, id)
                        val name = def?.name(lang) ?: id.substringAfter(':')
                        val label = def?.let { "$name (${it.level.title(lang)}, $racialBadge)" } ?: "$name ($racialBadge)"
                        val racialNote = stringResource(R.string.ally_info_racial_source)
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            shape = CutCornerShape(6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    val baseDesc = def?.description(lang).orEmpty()
                                    val fullDesc = if (baseDesc.isNotBlank()) "$baseDesc\n\n$racialNote" else racialNote
                                    infoPopup = AllyDetailInfoPopup(
                                        title = name,
                                        subtitle = def?.level?.title(lang),
                                        badge = racialBadge,
                                        description = fullDesc
                                    )
                                }
                                .testTag("ally_detail_hind_racial_$id")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    userHindranceIds.forEach { id ->
                        val def = SwadeCatalog.resolveHindrance(char, id)
                        val name = def?.name(lang) ?: id.substringAfter(':')
                        val label = def?.let { "$name (${it.level.title(lang)})" } ?: name
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = CutCornerShape(6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    infoPopup = AllyDetailInfoPopup(
                                        title = name,
                                        subtitle = def?.level?.title(lang),
                                        description = def?.description(lang).orEmpty()
                                    )
                                }
                                .testTag("ally_detail_hind_$id")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.ally_section_notes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = notesDraft,
                onValueChange = onNotesChange,
                placeholder = { Text(stringResource(R.string.ally_notes_placeholder)) },
                minLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("ally_notes_input")
            )
        }
    }
}

private data class AllyDetailInfoPopup(
    val title: String,
    val subtitle: String? = null,
    val badge: String? = null,
    val requirements: String? = null,
    val description: String = ""
)
