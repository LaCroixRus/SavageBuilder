package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.FolderAccentColor
import com.savagebuilder.app.model.FolderIconOption
import com.savagebuilder.app.model.FolderTreeHelper
import com.savagebuilder.app.model.MAX_FOLDER_DEPTH
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderCreateEditDialog(
    allFolders: List<CharacterFolder>,
    editingFolder: CharacterFolder? = null,
    initialParentId: String? = null,
    onConfirm: (name: String, parentId: String?, colorKey: String, iconKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    var name by remember(editingFolder?.id) { mutableStateOf(editingFolder?.name.orEmpty()) }
    var parentId by remember(editingFolder?.id, initialParentId) {
        mutableStateOf(editingFolder?.parentId ?: initialParentId)
    }
    var colorKey by remember(editingFolder?.id) {
        mutableStateOf(editingFolder?.colorKey ?: FolderAccentColor.GOLD.key)
    }
    var iconKey by remember(editingFolder?.id) {
        mutableStateOf(editingFolder?.iconKey ?: FolderIconOption.FOLDER.key)
    }

    val validParents = remember(allFolders, editingFolder?.id) {
        FolderTreeHelper.flattenTree(allFolders).filter { node ->
            FolderTreeHelper.canSetParent(editingFolder?.id, node.folder.id, allFolders)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("folder_create_edit_dialog"),
        title = {
            Text(
                text = stringResource(
                    if (editingFolder == null) R.string.folder_create_title else R.string.folder_edit_title
                )
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text(stringResource(R.string.folder_name_label)) },
                    placeholder = { Text(stringResource(R.string.folder_name_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.folder_parent_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FolderDropdownSelector(
                        selectedFolderId = parentId,
                        folders = allFolders,
                        nodes = validParents,
                        nullOptionLabel = stringResource(R.string.folder_parent_root),
                        nullOptionIcon = Icons.Default.FolderOpen,
                        onSelectFolder = { parentId = it },
                        testTagPrefix = "folder_parent_dropdown",
                        triggerTestTag = "folder_parent_selector"
                    )
                    Text(
                        text = stringResource(R.string.folder_depth_limit_hint, MAX_FOLDER_DEPTH),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.folder_color_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FolderAccentColor.entries.forEach { option ->
                            val selected = option.key == colorKey
                            val swatchColor = option.themedColor()
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CutCornerShape(8.dp))
                                    .background(swatchColor.copy(alpha = if (selected) 0.30f else 0.14f))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) swatchColor else swatchColor.copy(alpha = 0.45f),
                                        shape = CutCornerShape(8.dp)
                                    )
                                    .clickable { colorKey = option.key }
                                    .testTag("folder_color_${option.key}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CutCornerShape(4.dp))
                                        .background(swatchColor)
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = option.title(lang),
                                            tint = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.folder_icon_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val activeAccent = FolderAccentColor.fromKey(colorKey).themedColor()
                        FolderIconOption.entries.forEach { option ->
                            val selected = option.key == iconKey
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CutCornerShape(8.dp))
                                    .background(
                                        if (selected) activeAccent.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                    .border(
                                        width = if (selected) 1.8.dp else 1.dp,
                                        color = if (selected) activeAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                        shape = CutCornerShape(8.dp)
                                    )
                                    .clickable { iconKey = option.key }
                                    .testTag("folder_icon_${option.key}")
                            ) {
                                Icon(
                                    imageVector = folderIconVector(option),
                                    contentDescription = option.title(lang),
                                    tint = if (selected) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotEmpty()) {
                        onConfirm(clean, parentId, colorKey, iconKey)
                    }
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("folder_save_button")
            ) {
                Text(
                    stringResource(
                        if (editingFolder == null) R.string.common_create else R.string.common_save
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
fun FolderDeleteDialog(
    folder: CharacterFolder,
    allFolders: List<CharacterFolder>,
    affectedCharacterCount: Int,
    affectedSubfolderCount: Int,
    onDeleteEmpty: () -> Unit,
    onDeleteMovingContents: (targetFolderId: String?) -> Unit,
    onDeleteCascade: () -> Unit,
    onDismiss: () -> Unit
) {
    val childrenByParent = remember(allFolders) { allFolders.groupBy { it.parentId } }
    val excludedIds = remember(folder.id, childrenByParent) {
        FolderTreeHelper.descendantIds(folder.id, childrenByParent)
    }
    val validTargets = remember(allFolders, excludedIds) {
        FolderTreeHelper.flattenTree(allFolders.filter { it.id !in excludedIds })
    }

    var moveTargetId by remember(folder.id) {
        mutableStateOf(folder.parentId?.takeIf { it !in excludedIds })
    }

    if (affectedCharacterCount == 0 && affectedSubfolderCount == 0) {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.testTag("folder_delete_empty_dialog"),
            title = { Text(stringResource(R.string.folder_delete_empty_title)) },
            text = { Text(stringResource(R.string.folder_delete_empty_message, folder.name)) },
            confirmButton = {
                Button(
                    onClick = onDeleteEmpty,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("folder_delete_confirm_empty")
                ) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.testTag("folder_delete_choice_dialog"),
            title = { Text(stringResource(R.string.folder_delete_choice_title, folder.name)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(
                            R.string.folder_delete_choice_summary,
                            affectedCharacterCount,
                            affectedSubfolderCount
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    Text(
                        text = stringResource(R.string.folder_delete_move_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    FolderDropdownSelector(
                        selectedFolderId = moveTargetId,
                        folders = allFolders,
                        nodes = validTargets,
                        nullOptionLabel = stringResource(R.string.folder_default),
                        onSelectFolder = { moveTargetId = it },
                        testTagPrefix = "folder_delete_target_dropdown",
                        triggerTestTag = "folder_delete_move_target_button"
                    )

                    Button(
                        onClick = { onDeleteMovingContents(moveTargetId) },
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("folder_delete_move_confirm")
                    ) {
                        Text(stringResource(R.string.folder_delete_move_cta))
                    }

                    OutlinedButton(
                        onClick = onDeleteCascade,
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("folder_delete_cascade_confirm")
                    ) {
                        Text(stringResource(R.string.folder_delete_cascade_cta))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
fun MoveCharacterFolderDialog(
    heroName: String,
    folders: List<CharacterFolder>,
    initialFolderId: String?,
    onConfirmMove: (String?) -> Unit,
    onCreateNewFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFolderId by remember(heroName, initialFolderId) { mutableStateOf(initialFolderId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("move_character_folder_dialog"),
        title = { Text(stringResource(R.string.folder_picker_move_title, heroName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.folder_picker_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FolderDropdownSelector(
                    selectedFolderId = selectedFolderId,
                    folders = folders,
                    nullOptionLabel = stringResource(R.string.folder_default),
                    onSelectFolder = { selectedFolderId = it },
                    onCreateNewFolder = onCreateNewFolder,
                    testTagPrefix = "move_folder_dropdown",
                    triggerTestTag = "move_folder_dropdown_trigger"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmMove(selectedFolderId) },
                modifier = Modifier.testTag("move_folder_confirm_button")
            ) {
                Text(stringResource(R.string.folder_move_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
fun ImportTargetFolderDialog(
    heroName: String,
    folders: List<CharacterFolder>,
    selectedFolderId: String?,
    onSelectFolder: (String?) -> Unit,
    onRequestCreateFolder: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("import_target_folder_dialog"),
        title = { Text(stringResource(R.string.folder_import_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.folder_import_hero_preview, heroName),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                FolderDropdownSelector(
                    selectedFolderId = selectedFolderId,
                    folders = folders,
                    nullOptionLabel = stringResource(R.string.folder_default),
                    onSelectFolder = onSelectFolder,
                    onCreateNewFolder = onRequestCreateFolder,
                    testTagPrefix = "import_folder_dropdown",
                    triggerTestTag = "import_folder_dropdown_trigger"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmImport,
                modifier = Modifier.testTag("import_confirm_button")
            ) {
                Text(stringResource(R.string.folder_import_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
