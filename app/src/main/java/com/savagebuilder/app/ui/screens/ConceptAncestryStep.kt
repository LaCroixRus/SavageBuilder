package com.savagebuilder.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.components.FolderCreateEditDialog
import com.savagebuilder.app.ui.components.FolderDropdownSelector
import com.savagebuilder.app.ui.components.ModuleSourceBadge
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.viewmodel.BuilderViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConceptAndAncestryStep(
    character: SwadeCharacter,
    viewModel: BuilderViewModel
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    var showCreateFolderDialog by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.builder_concept_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = character.name,
                        onValueChange = viewModel::updateName,
                        label = { Text(stringResource(R.string.builder_name_label)) },
                        placeholder = { Text(stringResource(R.string.builder_name_placeholder)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("character_name_input")
                    )
                    OutlinedTextField(
                        value = character.concept,
                        onValueChange = viewModel::updateConcept,
                        label = { Text(stringResource(R.string.builder_concept_label)) },
                        placeholder = { Text(stringResource(R.string.builder_concept_placeholder)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("character_concept_input")
                    )
                    OutlinedTextField(
                        value = character.background,
                        onValueChange = viewModel::updateBackground,
                        label = { Text(stringResource(R.string.builder_background_label)) },
                        placeholder = { Text(stringResource(R.string.builder_background_placeholder)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.builder_folder_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FolderDropdownSelector(
                            selectedFolderId = character.folderId,
                            folders = folders,
                            nullOptionLabel = stringResource(R.string.folder_default),
                            onSelectFolder = viewModel::updateFolderId,
                            onCreateNewFolder = { showCreateFolderDialog = true },
                            testTagPrefix = "builder_folder_dropdown",
                            triggerTestTag = "builder_folder_selector"
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.builder_ancestry_header, catalogState.ancestries.size),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        items(catalogState.ancestries, key = { it.id }, contentType = { "ancestry_card" }) { ancestry ->
            val selected = character.ancestryId == ancestry.id
            val ancestryBadge = catalogState.itemBadges[ancestry.id]
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.selectAncestry(ancestry.id) }
                    .testTag("ancestry_card_${ancestry.id}")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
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
                                text = ancestry.name(lang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (ancestryBadge != null) {
                                ModuleSourceBadge(badge = ancestryBadge)
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = stringResource(R.string.builder_selected_cd),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Icon(
                                imageVector = if (selected) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = stringResource(
                                    if (selected) R.string.builder_abilities_expanded_cd
                                    else R.string.builder_abilities_expand_cd
                                ),
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = ancestry.summary(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!selected) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.builder_abilities_spoiler_hint, ancestry.abilities.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                        )
                    }

                    AnimatedVisibility(
                        visible = selected,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            HorizontalDivider(color = alphaDividerColor())
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.builder_racial_abilities_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            ancestry.abilities.forEachIndexed { idx, ab ->
                                val abilityTitle = if (
                                    ab.abilityId == "swade_core:ability_grant_hindrance" &&
                                    ab.targetId != null
                                ) {
                                    SwadeCatalog.hindranceById(ab.targetId)?.name(lang) ?: ab.name(ancestry.id, idx, lang)
                                } else {
                                    ab.name(ancestry.id, idx, lang)
                                }
                                val sign = if (ab.polarity == "negative") "−" else "+"
                                val tint = if (ab.polarity == "negative") {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                                Text(
                                    text = "$sign $abilityTitle: ${ab.description(ancestry.id, idx, lang)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tint.copy(alpha = 0.9f),
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }

                            if (ancestry.hasHeritageChoice) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.builder_half_elf_heritage_prompt),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = character.halfElfHeritage == "human",
                                        onClick = { viewModel.setHalfElfHeritage("human") },
                                        label = { Text(stringResource(R.string.builder_half_elf_human)) }
                                    )
                                    FilterChip(
                                        selected = character.halfElfHeritage == "elven",
                                        onClick = { viewModel.setHalfElfHeritage("elven") },
                                        label = { Text(stringResource(R.string.builder_half_elf_elven)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        FolderCreateEditDialog(
            allFolders = folders,
            editingFolder = null,
            initialParentId = character.folderId,
            onConfirm = { name, parentId, colorKey, iconKey ->
                showCreateFolderDialog = false
                viewModel.createFolderAndSelect(
                    name = name,
                    parentId = parentId,
                    colorKey = colorKey,
                    iconKey = iconKey
                )
            },
            onDismiss = { showCreateFolderDialog = false }
        )
    }
}

@Composable
private fun alphaDividerColor() = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
