package com.savagebuilder.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AncestryConflictChoice
import com.savagebuilder.app.model.TraitConflictItem
import com.savagebuilder.app.model.TraitSnapshotCategory
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedImportConflictDialog(
    conflicts: List<TraitConflictItem>,
    onConfirm: (Map<String, AncestryConflictChoice>) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val choices = remember(conflicts) {
        mutableStateMapOf<String, AncestryConflictChoice>().apply {
            conflicts.forEach { put(it.key, AncestryConflictChoice.USE_SNAPSHOT) }
        }
    }
    val expandedKeys = remember(conflicts) {
        mutableStateMapOf<String, Boolean>().apply {
            if (conflicts.size == 1) put(conflicts.first().key, true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("unified_conflict_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.trait_conflict_unified_title, conflicts.size),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
            ) {
                item(key = "_header") {
                    Text(
                        text = stringResource(R.string.trait_conflict_unified_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (conflicts.size > 1) {
                    item(key = "_quick_apply") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.trait_conflict_apply_all_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            QuickApplyChip(
                                label = stringResource(R.string.trait_conflict_apply_all_local),
                                tag = "conflict_apply_all_local",
                                onClick = { conflicts.forEach { choices[it.key] = AncestryConflictChoice.KEEP_LOCAL } }
                            )
                            QuickApplyChip(
                                label = stringResource(R.string.trait_conflict_apply_all_snapshot),
                                tag = "conflict_apply_all_snapshot",
                                onClick = { conflicts.forEach { choices[it.key] = AncestryConflictChoice.USE_SNAPSHOT } }
                            )
                            QuickApplyChip(
                                label = stringResource(R.string.trait_conflict_apply_all_new),
                                tag = "conflict_apply_all_new",
                                onClick = { conflicts.forEach { choices[it.key] = AncestryConflictChoice.SAVE_AS_NEW_MODULE } }
                            )
                        }
                    }
                }

                items(items = conflicts, key = { it.key }, contentType = { "snapshot_conflict_row" }) { conflict ->
                    val selected = choices[conflict.key] ?: AncestryConflictChoice.USE_SNAPSHOT
                    val isExpanded = expandedKeys[conflict.key] == true
                    val categoryLabel = when (conflict.category) {
                        TraitSnapshotCategory.ANCESTRY -> stringResource(R.string.trait_category_ancestry)
                        TraitSnapshotCategory.SKILL -> stringResource(R.string.trait_category_skill)
                        TraitSnapshotCategory.HINDRANCE -> stringResource(R.string.trait_category_hindrance)
                        TraitSnapshotCategory.EDGE -> stringResource(R.string.trait_category_edge)
                        TraitSnapshotCategory.POWER -> stringResource(R.string.trait_category_power)
                        TraitSnapshotCategory.GEAR -> stringResource(R.string.trait_category_gear)
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("conflict_item_${conflict.itemId}")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = CutCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = categoryLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = conflict.displayName(lang),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                conflict.sourceBadge?.let { ModuleSourceBadge(badge = it) }
                            }
                            if (conflict.ownerLabels.isNotEmpty()) {
                                Text(
                                    text = conflict.ownerLabels.joinToString(", "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(4.dp))
                                    .minimumInteractiveComponentSize()
                                    .clickable { expandedKeys[conflict.key] = !isExpanded }
                                    .testTag("conflict_toggle_diff_${conflict.itemId}")
                            ) {
                                Text(
                                    text = stringResource(R.string.ancestry_conflict_diff_toggle, conflict.diff.items.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            AnimatedVisibility(
                                visible = isExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    conflict.diff.items.forEach { diffItem ->
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = diffItem.label(lang),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${stringResource(R.string.ancestry_conflict_local_label)}: ${diffItem.localValue}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                text = "${stringResource(R.string.ancestry_conflict_imported_label)}: ${diffItem.importedValue}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                    }
                                }
                            }

                            ConflictChoiceRow(
                                label = stringResource(R.string.ancestry_conflict_keep_local),
                                selected = selected == AncestryConflictChoice.KEEP_LOCAL,
                                tag = "conflict_choice_local_${conflict.itemId}",
                                onClick = { choices[conflict.key] = AncestryConflictChoice.KEEP_LOCAL }
                            )
                            ConflictChoiceRow(
                                label = stringResource(R.string.ancestry_conflict_use_snapshot),
                                selected = selected == AncestryConflictChoice.USE_SNAPSHOT,
                                tag = "conflict_choice_snapshot_${conflict.itemId}",
                                onClick = { choices[conflict.key] = AncestryConflictChoice.USE_SNAPSHOT }
                            )
                            ConflictChoiceRow(
                                label = stringResource(R.string.ancestry_conflict_save_new_module),
                                selected = selected == AncestryConflictChoice.SAVE_AS_NEW_MODULE,
                                tag = "conflict_choice_new_${conflict.itemId}",
                                onClick = { choices[conflict.key] = AncestryConflictChoice.SAVE_AS_NEW_MODULE }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(choices.toMap()) },
                modifier = Modifier.testTag("unified_conflict_confirm_button")
            ) {
                Text(stringResource(R.string.trait_conflict_confirm_import))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("unified_conflict_cancel_button")
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
private fun QuickApplyChip(
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    val shape = CutCornerShape(6.dp)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = shape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ConflictChoiceRow(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(4.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
