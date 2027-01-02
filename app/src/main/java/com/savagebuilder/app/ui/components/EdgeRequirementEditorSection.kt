package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomTraitModuleBuilder
import com.savagebuilder.app.model.EdgeRequirement
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource

private sealed interface EdgeReqTargetOption {
    val key: String
    val label: String
    val requiresDie: Boolean

    data class Attr(
        override val key: String,
        override val label: String,
        val attr: SwadeAttribute
    ) : EdgeReqTargetOption {
        override val requiresDie: Boolean = true
    }

    data class Skill(
        override val key: String,
        override val label: String,
        val skillId: String
    ) : EdgeReqTargetOption {
        override val requiresDie: Boolean = true
    }

    data class Hindrance(
        override val key: String,
        override val label: String,
        val hindranceId: String
    ) : EdgeReqTargetOption {
        override val requiresDie: Boolean = false
    }

    data class Edge(
        override val key: String,
        override val label: String,
        val edgeId: String
    ) : EdgeReqTargetOption {
        override val requiresDie: Boolean = false
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EdgeRequirementsEditorSection(
    extraRequirements: SnapshotStateList<EdgeRequirement>,
    excludeEdgeId: String?,
    tagPrefix: String
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()

    val attrPrefix = stringResource(R.string.custom_edge_req_attr_prefix)
    val skillPrefix = stringResource(R.string.custom_edge_req_skill_prefix)
    val hindrancePrefix = stringResource(R.string.custom_edge_req_hindrance_prefix)
    val edgePrefix = stringResource(R.string.custom_edge_req_edge_prefix)
    val dieNaLabel = stringResource(R.string.custom_edge_req_die_na)

    val targetOptions = remember(catalogState.revision, lang, langCode, locRev, excludeEdgeId) {
        buildList<EdgeReqTargetOption> {
            SwadeAttribute.entries.forEach { attr ->
                add(
                    EdgeReqTargetOption.Attr(
                        key = "attr:${attr.id}",
                        label = "$attrPrefix: ${attr.title(lang)}",
                        attr = attr
                    )
                )
            }
            catalogState.skills.forEach { sk ->
                add(
                    EdgeReqTargetOption.Skill(
                        key = "skill:${sk.id}",
                        label = "$skillPrefix: ${sk.name(lang)}",
                        skillId = sk.id
                    )
                )
            }
            val groupCounts = catalogState.hindrances.groupingBy { it.groupId }.eachCount()
            catalogState.hindrances.forEach { h ->
                val suffix = if ((groupCounts[h.groupId] ?: 1) > 1) " (${h.level.title(lang)})" else ""
                add(
                    EdgeReqTargetOption.Hindrance(
                        key = "hindrance:${h.id}",
                        label = "$hindrancePrefix: ${h.name(lang)}$suffix",
                        hindranceId = h.id
                    )
                )
            }
            catalogState.edges
                .filter { excludeEdgeId == null || it.id != excludeEdgeId }
                .forEach { ed ->
                    add(
                        EdgeReqTargetOption.Edge(
                            key = "edge:${ed.id}",
                            label = "$edgePrefix: ${ed.name(lang)}",
                            edgeId = ed.id
                        )
                    )
                }
        }
    }

    var selectedTargetKey by remember { mutableStateOf("attr:${SwadeAttribute.STRENGTH.id}") }
    var selectedDie by remember { mutableIntStateOf(6) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var showDieMenu by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val selectedTarget = targetOptions.firstOrNull { it.key == selectedTargetKey }
        ?: targetOptions.firstOrNull()
    val dieSteps = remember { listOf(4, 6, 8, 10, 12) }

    val filteredOptions = remember(targetOptions, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) targetOptions
        else targetOptions.filter { it.label.contains(q, ignoreCase = true) }
    }

    Text(
        text = stringResource(R.string.custom_edge_req_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )

    if (extraRequirements.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            extraRequirements.forEachIndexed { idx, req ->
                val chipLabel = CustomTraitModuleBuilder.formatSingleEdgeRequirement(req, lang)
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = CutCornerShape(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Text(
                            text = chipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        IconButton(
                            onClick = { extraRequirements.removeAt(idx) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${tagPrefix}_remove_req_$idx")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.common_delete),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedButton(
            onClick = { showTargetPicker = !showTargetPicker },
            shape = CutCornerShape(8.dp),
            modifier = Modifier
                .weight(1.6f)
                .height(48.dp)
                .testTag("${tagPrefix}_req_target_picker_btn")
        ) {
            Text(
                text = selectedTarget?.label ?: stringResource(R.string.custom_edge_req_param_label),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }

        Box(modifier = Modifier.weight(0.75f)) {
            val dieEnabled = selectedTarget?.requiresDie == true
            OutlinedButton(
                onClick = { if (dieEnabled) showDieMenu = true },
                enabled = dieEnabled,
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("${tagPrefix}_req_die_picker_btn")
            ) {
                Text(
                    text = if (dieEnabled) SwadeDie.formatSides(selectedDie) else dieNaLabel,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = showDieMenu,
                onDismissRequest = { showDieMenu = false }
            ) {
                dieSteps.forEach { die ->
                    DropdownMenuItem(
                        text = { Text("${SwadeDie.formatSides(die)}+") },
                        onClick = {
                            selectedDie = die
                            showDieMenu = false
                        },
                        modifier = Modifier.testTag("${tagPrefix}_req_die_opt_$die")
                    )
                }
            }
        }
    }

    if (showTargetPicker) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = CutCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(50) },
                    placeholder = { Text(stringResource(R.string.custom_edge_req_search_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_clear))
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        .testTag("${tagPrefix}_req_search_input")
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                ) {
                    items(filteredOptions, key = { it.key }, contentType = { "edge_req_option" }) { option ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    selectedTargetKey = option.key
                                    showTargetPicker = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (option.key == selectedTarget?.key) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    Button(
        onClick = {
            val target = selectedTarget ?: return@Button
            val newReq: EdgeRequirement = when (target) {
                is EdgeReqTargetOption.Attr -> EdgeRequirement.AttrReq(target.attr, selectedDie)
                is EdgeReqTargetOption.Skill -> EdgeRequirement.SkillReq(target.skillId, selectedDie)
                is EdgeReqTargetOption.Hindrance -> EdgeRequirement.HindranceReq(target.hindranceId)
                is EdgeReqTargetOption.Edge -> EdgeRequirement.EdgeReq(target.edgeId)
            }
            val existingIdx = extraRequirements.indexOfFirst { existing ->
                when {
                    existing is EdgeRequirement.AttrReq && newReq is EdgeRequirement.AttrReq ->
                        existing.attr == newReq.attr
                    existing is EdgeRequirement.SkillReq && newReq is EdgeRequirement.SkillReq ->
                        existing.skillId == newReq.skillId
                    existing is EdgeRequirement.HindranceReq && newReq is EdgeRequirement.HindranceReq ->
                        existing.hindranceId == newReq.hindranceId
                    existing is EdgeRequirement.EdgeReq && newReq is EdgeRequirement.EdgeReq ->
                        existing.edgeId == newReq.edgeId
                    else -> false
                }
            }
            if (existingIdx >= 0) {
                extraRequirements[existingIdx] = newReq
            } else {
                extraRequirements.add(newReq)
            }
            showTargetPicker = false
        },
        enabled = selectedTarget != null,
        shape = CutCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("${tagPrefix}_add_req_btn")
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.custom_edge_req_add_btn))
    }
}
