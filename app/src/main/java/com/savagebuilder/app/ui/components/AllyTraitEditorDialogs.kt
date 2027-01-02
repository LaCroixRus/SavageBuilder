package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.model.SwadeEdgeDef
import com.savagebuilder.app.model.SwadeHindranceDef
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

private val ALLY_DIE_STEPS = listOf(4, 6, 8, 10, 12, 13, 14)

@Composable
fun AllySkillEditorDialog(
    ally: SwadeAlly,
    onSetSkillDie: (skillId: String, dieSides: Int) -> Unit,
    onRemoveSkill: (skillId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val skills = remember(catalogState.revision, query, lang) {
        val needle = query.trim()
        catalogState.skills
            .filter { needle.isBlank() || it.name(lang).contains(needle, ignoreCase = true) }
            .sortedBy { it.name(lang) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("ally_skill_editor_dialog"),
        title = { Text(stringResource(R.string.ally_skill_editor_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.ally_skill_search)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.common_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    items(skills, key = { it.id }, contentType = { "ally_edit_skill" }) { skill ->
                        val currentDie = ally.character.skills[skill.id]?.toInt() ?: 0
                        val hasSkill = currentDie >= 4
                        Surface(
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (hasSkill) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = skill.name(lang), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(text = skill.linkedAttribute.title(lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (hasSkill) {
                                    IconButton(
                                        onClick = {
                                            val idx = ALLY_DIE_STEPS.indexOf(currentDie)
                                            if (idx > 0) onSetSkillDie(skill.id, ALLY_DIE_STEPS[idx - 1])
                                            else onRemoveSkill(skill.id)
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = null)
                                    }
                                    Text(
                                        text = SwadeDie.formatSides(currentDie),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = {
                                            val idx = ALLY_DIE_STEPS.indexOf(currentDie)
                                            if (idx in 0 until ALLY_DIE_STEPS.lastIndex) {
                                                onSetSkillDie(skill.id, ALLY_DIE_STEPS[idx + 1])
                                            }
                                        },
                                        enabled = currentDie < 14,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                    }
                                } else {
                                    IconButton(
                                        onClick = { onSetSkillDie(skill.id, 4) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = skill.name(lang), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllyEdgesEditorDialog(
    ally: SwadeAlly,
    onToggleEdge: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val ancestry = remember(
        catalogState.revision,
        ally.character.ancestryId,
        ally.character.ancestrySnapshot?.contentHash,
        ally.character.useEmbeddedAncestrySnapshot
    ) {
        SwadeCatalog.resolveAncestry(ally.character)
    }
    val racialEdgeIds = remember(ancestry) { ancestry.racialEdgeIds.toSet() }
    val ownedEdgeSet = remember(ally.character.edgeIds) { ally.character.edgeIds.toSet() }
    val racialBadge = stringResource(R.string.ally_racial_badge)
    var query by remember { mutableStateOf("") }
    var infoEdge by remember { mutableStateOf<SwadeEdgeDef?>(null) }

    val edges = remember(catalogState.revision, query, ownedEdgeSet, racialEdgeIds, ally.character, ally.isWildCard, lang) {
        val needle = query.trim()
        catalogState.edges
            .filter { needle.isBlank() || it.name(lang).contains(needle, ignoreCase = true) }
            .sortedWith(
                compareByDescending<SwadeEdgeDef> { it.id in racialEdgeIds }
                    .thenByDescending { it.id in ownedEdgeSet }
                    .thenBy { it.name(lang) }
            )
            .map { edge ->
                val (ok, reason) = SwadeCalculator.checkEdgePrerequisites(edge, ally.character, lang, ally.isWildCard)
                Triple(edge, ok, reason)
            }
    }

    infoEdge?.let { edge ->
        val isRacial = edge.id in racialEdgeIds
        val reqs = edge.reqSummary(lang).ifBlank { null }
        val desc = buildString {
            append(edge.description(lang))
            if (isRacial) {
                if (isNotBlank()) append("\n\n")
                append(stringResource(R.string.ally_info_racial_source))
            }
        }
        AllyTraitInfoDialog(
            title = edge.name(lang),
            subtitle = edge.category.title(lang),
            badge = if (isRacial) racialBadge else null,
            requirements = reqs,
            description = desc,
            tagPrefix = "ally_edge_info",
            onDismiss = { infoEdge = null }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("ally_edges_editor_dialog"),
        title = { Text(stringResource(R.string.ally_edge_editor_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.ally_edge_search)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.common_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    items(edges, key = { it.first.id }, contentType = { "ally_edit_edge" }) { (edge, ok, reason) ->
                        val isRacial = edge.id in racialEdgeIds
                        val owned = isRacial || edge.id in ownedEdgeSet
                        Surface(
                            color = when {
                                isRacial -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                                owned -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.surface
                            },
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isRacial -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
                                    owned -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isRacial) infoEdge = edge else onToggleEdge(edge.id)
                                }
                                .testTag("ally_edge_row_${edge.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (isRacial) "${edge.name(lang)} ($racialBadge)" else edge.name(lang),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (owned) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (!ok && !owned && !reason.isNullOrBlank()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = reason,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                                if (owned) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = if (isRacial) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 2.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { infoEdge = edge },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ally_edge_info_btn_${edge.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = stringResource(R.string.ally_info_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } }
    )
}

@Composable
fun AllyHindrancesEditorDialog(
    ally: SwadeAlly,
    onToggleHindrance: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val ancestry = remember(
        catalogState.revision,
        ally.character.ancestryId,
        ally.character.ancestrySnapshot?.contentHash,
        ally.character.useEmbeddedAncestrySnapshot
    ) {
        SwadeCatalog.resolveAncestry(ally.character)
    }
    val racialHindranceIds = remember(ancestry) { ancestry.racialHindranceIds.toSet() }
    val racialGroupIds = remember(catalogState.revision, racialHindranceIds) {
        racialHindranceIds.mapNotNullTo(HashSet()) { SwadeCatalog.hindranceById(it)?.groupId }
    }
    val ownedSet = remember(ally.character.hindrances) { ally.character.hindrances.toSet() }
    val racialBadge = stringResource(R.string.ally_racial_badge)
    var query by remember { mutableStateOf("") }
    var infoHindrance by remember { mutableStateOf<SwadeHindranceDef?>(null) }

    val hindrances = remember(catalogState.revision, query, ownedSet, racialHindranceIds, lang) {
        val needle = query.trim()
        catalogState.hindrances
            .filter { needle.isBlank() || it.name(lang).contains(needle, ignoreCase = true) }
            .sortedWith(
                compareByDescending<SwadeHindranceDef> { it.id in racialHindranceIds }
                    .thenByDescending { it.id in ownedSet }
                    .thenBy { it.name(lang) }
            )
    }

    infoHindrance?.let { hind ->
        val isRacial = hind.id in racialHindranceIds
        val desc = buildString {
            append(hind.description(lang))
            if (isRacial) {
                if (isNotBlank()) append("\n\n")
                append(stringResource(R.string.ally_info_racial_source))
            }
        }
        AllyTraitInfoDialog(
            title = hind.name(lang),
            subtitle = hind.level.title(lang),
            badge = if (isRacial) racialBadge else null,
            description = desc,
            tagPrefix = "ally_hindrance_info",
            onDismiss = { infoHindrance = null }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("ally_hindrances_editor_dialog"),
        title = { Text(stringResource(R.string.ally_hindrance_editor_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.ally_hindrance_search)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.common_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    items(hindrances, key = { it.id }, contentType = { "ally_edit_hindrance" }) { hind ->
                        val isRacial = hind.id in racialHindranceIds
                        val blockedByRacialGroup = !isRacial && hind.groupId in racialGroupIds
                        val owned = isRacial || hind.id in ownedSet
                        Surface(
                            color = when {
                                isRacial -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                                owned -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                else -> MaterialTheme.colorScheme.surface
                            },
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isRacial -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                                    owned -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isRacial || blockedByRacialGroup) infoHindrance = hind
                                    else onToggleHindrance(hind.id)
                                }
                                .testTag("ally_hindrance_row_${hind.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Text(
                                    text = buildString {
                                        append(hind.name(lang))
                                        append(" (")
                                        append(hind.level.title(lang))
                                        if (isRacial) append(", $racialBadge")
                                        append(")")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (owned) FontWeight.Bold else FontWeight.Normal,
                                    color = if (blockedByRacialGroup) {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                if (owned) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = if (isRacial) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(end = 2.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { infoHindrance = hind },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ally_hindrance_info_btn_${hind.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = stringResource(R.string.ally_info_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } }
    )
}
