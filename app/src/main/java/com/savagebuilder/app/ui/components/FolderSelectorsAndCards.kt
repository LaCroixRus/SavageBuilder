package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Castle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.FolderAccentColor
import com.savagebuilder.app.model.FolderIconOption
import com.savagebuilder.app.model.FolderTreeHelper
import com.savagebuilder.app.model.FolderTreeNode
import com.savagebuilder.app.ui.theme.stringResource
import com.savagebuilder.app.viewmodel.FolderSearchHit

fun folderIconVector(option: FolderIconOption): ImageVector = when (option) {
    FolderIconOption.FOLDER -> Icons.Default.Folder
    FolderIconOption.SHIELD -> Icons.Default.Shield
    FolderIconOption.SWORD -> Icons.Default.MilitaryTech
    FolderIconOption.CASTLE -> Icons.Default.Castle
    FolderIconOption.CROWN -> Icons.Default.WorkspacePremium
    FolderIconOption.BOOK -> Icons.AutoMirrored.Filled.MenuBook
    FolderIconOption.SKULL -> Icons.Default.Dangerous
    FolderIconOption.STAR -> Icons.Default.Star
    FolderIconOption.COMPASS -> Icons.Default.Explore
    FolderIconOption.FLAME -> Icons.Default.LocalFireDepartment
}

@Composable
fun FolderAccentColor.themedColor(): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return resolve(isDark)
}

@Composable
fun SearchMatchingFolderCard(
    hit: FolderSearchHit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = hit.folder.accentColor.themedColor()
    val hasParentPath = hit.pathLabel.contains(" › ")
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
        shape = CutCornerShape(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .minimumInteractiveComponentSize()
            .testTag("search_folder_result_${hit.folder.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CutCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.45f), CutCornerShape(6.dp))
            ) {
                Icon(
                    imageVector = folderIconVector(hit.folder.iconOption),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = hit.folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasParentPath) {
                    Text(
                        text = hit.pathLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = CutCornerShape(4.dp)
            ) {
                Text(
                    text = hit.subtreeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun FolderDropdownSelector(
    selectedFolderId: String?,
    folders: List<CharacterFolder>,
    nullOptionLabel: String?,
    onSelectFolder: (String?) -> Unit,
    testTagPrefix: String,
    triggerTestTag: String,
    modifier: Modifier = Modifier,
    nodes: List<FolderTreeNode>? = null,
    nullOptionIcon: ImageVector = Icons.Default.Folder,
    onCreateNewFolder: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val flattenedNodes = nodes ?: remember(folders) { FolderTreeHelper.flattenTree(folders) }
    val foldersById = remember(folders) { folders.associateBy { it.id } }
    val selectedFolder = selectedFolderId?.let { foldersById[it] }
    val selectedLabel = selectedFolder?.let {
        FolderTreeHelper.breadcrumbs(it.id, foldersById).joinToString(" › ") { f -> f.name }
            .ifBlank { it.name }
    } ?: (nullOptionLabel ?: stringResource(R.string.folder_default))
    val selectedIcon = selectedFolder?.let { folderIconVector(it.iconOption) } ?: nullOptionIcon
    val selectedAccent = selectedFolder?.accentColor?.themedColor()
        ?: MaterialTheme.colorScheme.onSurfaceVariant

    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            shape = CutCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(triggerTestTag)
        ) {
            Icon(
                imageVector = selectedIcon,
                contentDescription = null,
                tint = selectedAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = selectedLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 240.dp, max = 340.dp)
                .heightIn(max = 320.dp)
                .testTag("${testTagPrefix}_menu")
        ) {
            if (nullOptionLabel != null) {
                val isNullSelected = selectedFolderId == null
                DropdownMenuItem(
                    text = {
                        Text(
                            text = nullOptionLabel,
                            fontWeight = if (isNullSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = nullOptionIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = if (isNullSelected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.builder_selected_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelectFolder(null)
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_option_null")
                )
            }

            flattenedNodes.forEach { node ->
                val isSelected = selectedFolderId == node.folder.id
                val accent = node.folder.accentColor.themedColor()
                val indent = ((node.depth - 1).coerceAtLeast(0) * 14).dp
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = indent)
                        ) {
                            Icon(
                                imageVector = folderIconVector(node.folder.iconOption),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = node.folder.name,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.builder_selected_cd),
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelectFolder(node.folder.id)
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_option_${node.folder.id}")
                )
            }

            if (onCreateNewFolder != null) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.folder_picker_create_inline),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    onClick = {
                        expanded = false
                        onCreateNewFolder()
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_create_new")
                )
            }
        }
    }
}

@Composable
fun CharacterFolderBadgePill(
    folder: CharacterFolder?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = folder?.accentColor?.themedColor() ?: MaterialTheme.colorScheme.onSurfaceVariant
    val label = folder?.name ?: stringResource(R.string.folder_default)
    val icon = folder?.let { folderIconVector(it.iconOption) } ?: Icons.Default.Folder

    Surface(
        onClick = onClick,
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shape = CutCornerShape(6.dp),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                contentDescription = stringResource(R.string.folder_move_character_cd),
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
