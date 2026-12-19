package com.savagebuilder.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.FolderTreeHelper
import com.savagebuilder.app.ui.theme.stringResource
import com.savagebuilder.app.viewmodel.RosterFolderFilter
import com.savagebuilder.app.viewmodel.RosterUiContent

@Composable
fun RosterFolderBar(
    content: RosterUiContent,
    onSelectAll: () -> Unit,
    onSelectFolder: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onCreateFolder: (parentId: String?) -> Unit,
    onEditFolder: (CharacterFolder) -> Unit,
    onDeleteFolder: (CharacterFolder) -> Unit,
    onOpenSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    var folderMenuExpanded by remember { mutableStateOf(false) }
    val flattenedFolders = remember(content.allFolders) {
        FolderTreeHelper.flattenTree(content.allFolders)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("folder_bar_row")
        ) {
            if (content.isSearchActive) {
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    runCatching { focusRequester.requestFocus() }
                }
                OutlinedTextField(
                    value = content.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.folder_search_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = onCloseSearch,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("folder_search_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.folder_search_close_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("folder_search_input")
                )
            } else {
                val activeFolder = content.currentFolder
                val triggerAccent = activeFolder?.accentColor?.themedColor()
                    ?: MaterialTheme.colorScheme.primary
                val triggerIcon = activeFolder?.let { folderIconVector(it.iconOption) }
                    ?: Icons.Default.FolderOpen
                val triggerLabel = activeFolder?.name ?: stringResource(R.string.folder_all)
                val triggerCount = if (activeFolder != null) {
                    content.subtreeCharacterCounts[activeFolder.id] ?: 0
                } else {
                    content.totalCharacterCount
                }

                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { folderMenuExpanded = true },
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.2.dp, triggerAccent.copy(alpha = 0.65f)),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("folder_dropdown_trigger")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = triggerIcon,
                                contentDescription = null,
                                tint = triggerAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = triggerLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = triggerAccent.copy(alpha = 0.16f),
                                shape = CutCornerShape(4.dp)
                            ) {
                                Text(
                                    text = triggerCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = triggerAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = folderMenuExpanded,
                        onDismissRequest = { folderMenuExpanded = false },
                        modifier = Modifier
                            .widthIn(min = 240.dp, max = 340.dp)
                            .heightIn(max = 360.dp)
                            .testTag("folder_dropdown_menu")
                    ) {
                        val allSelected = content.filter == RosterFolderFilter.All
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.folder_all),
                                        fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = content.totalCharacterCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            trailingIcon = if (allSelected) {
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
                                folderMenuExpanded = false
                                onSelectAll()
                            },
                            modifier = Modifier.testTag("folder_dropdown_option_all")
                        )

                        if (flattenedFolders.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )
                        }

                        flattenedFolders.forEach { node ->
                            val isSelected = content.currentFolder?.id == node.folder.id
                            val nodeAccent = node.folder.accentColor.themedColor()
                            val count = content.subtreeCharacterCounts[node.folder.id] ?: 0
                            val indent = ((node.depth - 1).coerceAtLeast(0) * 14).dp
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = indent)
                                    ) {
                                        Icon(
                                            imageVector = folderIconVector(node.folder.iconOption),
                                            contentDescription = null,
                                            tint = nodeAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = node.folder.name,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = nodeAccent
                                        )
                                    }
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = stringResource(R.string.builder_selected_cd),
                                            tint = nodeAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    folderMenuExpanded = false
                                    onSelectFolder(node.folder.id)
                                },
                                modifier = Modifier.testTag("folder_dropdown_option_${node.folder.id}")
                            )
                        }

                        if (content.canCreateSubfolder) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )
                            val isSub = content.currentFolder != null
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(
                                            if (isSub) R.string.folder_new_subfolder_short else R.string.folder_menu_create
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.CreateNewFolder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    folderMenuExpanded = false
                                    onCreateFolder(content.currentFolder?.id)
                                },
                                modifier = Modifier.testTag("folder_dropdown_create")
                            )
                        }
                    }
                }

                if (content.canCreateSubfolder) {
                    Surface(
                        onClick = { onCreateFolder(content.currentFolder?.id) },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        ),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("folder_create_icon_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = stringResource(R.string.folder_create_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Surface(
                    onClick = onOpenSearch,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    ),
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("folder_search_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.folder_search_open_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = !content.isSearchActive && content.currentFolder != null) {
            val currentFolder = content.currentFolder
            if (currentFolder != null) {
                FolderBreadcrumbStrip(
                    currentFolder = currentFolder,
                    breadcrumbs = content.breadcrumbs,
                    onSelectAll = onSelectAll,
                    onSelectFolder = onSelectFolder,
                    onNavigateUp = onNavigateUp,
                    onEditFolder = onEditFolder,
                    onDeleteFolder = onDeleteFolder
                )
            }
        }
    }
}
