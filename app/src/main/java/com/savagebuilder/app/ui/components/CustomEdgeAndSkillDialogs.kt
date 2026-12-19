package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomEdgeDraft
import com.savagebuilder.app.model.CustomSkillDraft
import com.savagebuilder.app.model.EdgeCategory
import com.savagebuilder.app.model.EdgeRequirement
import com.savagebuilder.app.model.StatEffect
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomEdgeEditorDialog(
    initialDraft: CustomEdgeDraft? = null,
    onConfirm: (CustomEdgeDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isEditing = initialDraft?.moduleId != null

    var name by remember(initialDraft?.moduleId) { mutableStateOf(initialDraft?.name.orEmpty()) }
    var category by remember(initialDraft?.moduleId) { mutableStateOf(initialDraft?.category ?: EdgeCategory.BACKGROUND) }
    var minRank by remember(initialDraft?.moduleId) { mutableStateOf(initialDraft?.minRank ?: SwadeRank.NOVICE) }
    val extraRequirements = remember(initialDraft?.moduleId) {
        mutableStateListOf<EdgeRequirement>().apply {
            initialDraft?.extraRequirements?.let { addAll(it) }
        }
    }
    var description by remember(initialDraft?.moduleId) { mutableStateOf(initialDraft?.description.orEmpty()) }
    val effects = remember(initialDraft?.moduleId) {
        mutableStateListOf<StatEffect>().apply {
            initialDraft?.effects?.let { addAll(it) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = CutCornerShape(14.dp),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 600.dp)
                .heightIn(max = 720.dp)
                .testTag("custom_edge_editor_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                ThirdPartyBadgePreviewRow(
                    title = stringResource(
                        if (isEditing) R.string.custom_edge_dialog_edit_title
                        else R.string.custom_edge_dialog_create_title
                    )
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text(stringResource(R.string.custom_edge_name_label)) },
                        placeholder = { Text(stringResource(R.string.custom_edge_name_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_edge_name_input")
                    )

                    Text(
                        text = stringResource(R.string.custom_edge_category_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EdgeCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.title(lang)) },
                                modifier = Modifier.testTag("custom_edge_cat_${cat.id}")
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.custom_edge_rank_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SwadeRank.entries.forEach { rank ->
                            FilterChip(
                                selected = minRank == rank,
                                onClick = { minRank = rank },
                                label = { Text(rank.title(lang)) },
                                modifier = Modifier.testTag("custom_edge_rank_${rank.id}")
                            )
                        }
                    }

                    EdgeRequirementsEditorSection(
                        extraRequirements = extraRequirements,
                        excludeEdgeId = initialDraft?.moduleId?.let { "$it:edge" },
                        tagPrefix = "custom_edge"
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(500) },
                        label = { Text(stringResource(R.string.custom_edge_desc_label)) },
                        placeholder = { Text(stringResource(R.string.custom_edge_desc_hint)) },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_edge_desc_input")
                    )

                    StatEffectsEditorSection(
                        effects = effects,
                        defaultDelta = 1,
                        tagPrefix = "custom_edge"
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("custom_edge_cancel_btn")
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val extras = extraRequirements.toList()
                            onConfirm(
                                CustomEdgeDraft(
                                    moduleId = initialDraft?.moduleId,
                                    name = name.trim(),
                                    category = category,
                                    minRank = minRank,
                                    extraRequirements = extras,
                                    reqSummary = if (extras.isEmpty()) initialDraft?.reqSummary.orEmpty() else "",
                                    description = description.trim(),
                                    effects = effects.toList()
                                )
                            )
                        },
                        enabled = name.trim().isNotBlank() && description.trim().isNotBlank(),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("custom_edge_save_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.common_save))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomSkillEditorDialog(
    initialDraft: CustomSkillDraft? = null,
    onConfirm: (CustomSkillDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isEditing = initialDraft?.moduleId != null

    var name by remember(initialDraft?.moduleId) { mutableStateOf(initialDraft?.name.orEmpty()) }
    var linkedAttribute by remember(initialDraft?.moduleId) {
        mutableStateOf(initialDraft?.linkedAttribute ?: SwadeAttribute.AGILITY)
    }
    var description by remember(initialDraft?.moduleId) {
        mutableStateOf(initialDraft?.description.orEmpty())
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = CutCornerShape(14.dp),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .heightIn(max = 680.dp)
                .testTag("custom_skill_editor_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                ThirdPartyBadgePreviewRow(
                    title = stringResource(
                        if (isEditing) R.string.custom_skill_dialog_edit_title
                        else R.string.custom_skill_dialog_create_title
                    )
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text(stringResource(R.string.custom_skill_name_label)) },
                        placeholder = { Text(stringResource(R.string.custom_skill_name_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_skill_name_input")
                    )

                    Text(
                        text = stringResource(R.string.custom_skill_attr_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SwadeAttribute.entries.forEach { attr ->
                            FilterChip(
                                selected = linkedAttribute == attr,
                                onClick = { linkedAttribute = attr },
                                label = { Text("${attr.title(lang)} (${attr.short(lang)})") },
                                modifier = Modifier.testTag("custom_skill_attr_${attr.id}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(400) },
                        label = { Text(stringResource(R.string.custom_skill_desc_label)) },
                        placeholder = { Text(stringResource(R.string.custom_skill_desc_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_skill_desc_input")
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.custom_skill_core_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("custom_skill_cancel_btn")
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(
                                CustomSkillDraft(
                                    moduleId = initialDraft?.moduleId,
                                    name = name.trim(),
                                    linkedAttribute = linkedAttribute,
                                    description = description.trim()
                                )
                            )
                        },
                        enabled = name.trim().isNotBlank(),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("custom_skill_save_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.common_save))
                    }
                }
            }
        }
    }
}
