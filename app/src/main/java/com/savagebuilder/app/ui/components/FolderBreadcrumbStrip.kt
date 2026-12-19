package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.ui.theme.stringResource

@Composable
internal fun FolderBreadcrumbStrip(
    currentFolder: CharacterFolder,
    breadcrumbs: List<CharacterFolder>,
    onSelectAll: () -> Unit,
    onSelectFolder: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onEditFolder: (CharacterFolder) -> Unit,
    onDeleteFolder: (CharacterFolder) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(
            1.dp,
            currentFolder.accentColor.themedColor().copy(alpha = 0.45f)
        ),
        shape = CutCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = onNavigateUp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("folder_up_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.folder_up_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            val breadcrumbScrollState = rememberScrollState()
            LaunchedEffect(
                breadcrumbs.size,
                currentFolder.id,
                breadcrumbScrollState.maxValue
            ) {
                if (breadcrumbScrollState.maxValue > 0) {
                    breadcrumbScrollState.scrollTo(breadcrumbScrollState.maxValue)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(breadcrumbScrollState)
                    .padding(vertical = 4.dp)
            ) {
                Surface(
                    onClick = onSelectAll,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CutCornerShape(5.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("folder_breadcrumb_root")
                ) {
                    Text(
                        text = stringResource(R.string.folder_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }

                breadcrumbs.forEachIndexed { idx, crumb ->
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    val isCurrent = idx == breadcrumbs.lastIndex
                    val accent = crumb.accentColor.themedColor()
                    Surface(
                        onClick = { if (!isCurrent) onSelectFolder(crumb.id) },
                        color = if (isCurrent) {
                            accent.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (isCurrent) {
                            BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                        } else {
                            null
                        },
                        shape = CutCornerShape(5.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("folder_breadcrumb_${crumb.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = folderIconVector(crumb.iconOption),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = crumb.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = { onEditFolder(currentFolder) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("folder_edit_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(R.string.folder_edit_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = { onDeleteFolder(currentFolder) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("folder_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.folder_delete_cd),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
