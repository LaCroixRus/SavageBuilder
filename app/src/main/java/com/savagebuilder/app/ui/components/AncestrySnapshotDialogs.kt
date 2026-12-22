package com.savagebuilder.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AncestryConflictChoice
import com.savagebuilder.app.model.AncestryImportResolution
import com.savagebuilder.app.model.AncestrySnapshot
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomModuleMetadata
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun AncestryConflictDialog(
    conflict: AncestryImportResolution.Conflict,
    onResolve: (AncestryConflictChoice) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    var showDiff by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("import_conflict_dialog"),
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
                    text = stringResource(R.string.ancestry_conflict_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(
                        R.string.ancestry_conflict_subtitle,
                        conflict.snapshot.ancestry.id
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CutCornerShape(6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { showDiff = !showDiff }
                        .testTag("import_conflict_diff_toggle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.ancestry_conflict_diff_toggle,
                                conflict.diff.items.size
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (showDiff) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showDiff,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        conflict.diff.items.forEach { item ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                shape = CutCornerShape(6.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Text(
                                        text = item.label(lang),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${stringResource(R.string.ancestry_conflict_local_label)}: ${item.localValue}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${stringResource(R.string.ancestry_conflict_imported_label)}: ${item.importedValue}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                }

                ArtDecoChevronDivider()

                Button(
                    onClick = { onResolve(AncestryConflictChoice.SAVE_AS_NEW_MODULE) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("import_conflict_save_new_module")
                ) {
                    Icon(
                        imageVector = Icons.Default.Extension,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ancestry_conflict_save_new_module))
                }

                OutlinedButton(
                    onClick = { onResolve(AncestryConflictChoice.USE_SNAPSHOT) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("import_conflict_use_snapshot")
                ) {
                    Text(stringResource(R.string.ancestry_conflict_use_snapshot))
                }

                OutlinedButton(
                    onClick = { onResolve(AncestryConflictChoice.KEEP_LOCAL) },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("import_conflict_keep_local")
                ) {
                    Text(stringResource(R.string.ancestry_conflict_keep_local))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("import_conflict_cancel_button")
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
fun SaveAncestryAsModuleDialog(
    snapshot: AncestrySnapshot,
    onConfirmSave: (name: String, badgeText: String, badgeColorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val initialName = remember(snapshot) {
        snapshot.sourceModuleName?.takeIf { it.isNotBlank() }
            ?: snapshot.ancestry.name(lang).ifBlank { snapshot.ancestry.id.substringAfter(':') }
    }
    var nameInput by remember(initialName) { mutableStateOf(initialName.take(60)) }
    var badgeInput by remember(snapshot) {
        mutableStateOf(
            snapshot.sourceBadgeText?.takeIf { it.isNotBlank() }
                ?: CustomModuleMetadata.suggestBadgeFromName(initialName)
        )
    }
    var colorHex by remember(snapshot) {
        mutableStateOf(
            CustomBadgeColors.normalizeHexColor(snapshot.sourceBadgeColorHex.orEmpty())
                ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX
        )
    }
    var hexInput by remember(colorHex) { mutableStateOf(colorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("save_ancestry_module_dialog"),
        title = {
            Text(
                text = stringResource(R.string.ancestry_save_module_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(60) },
                    label = { Text(stringResource(R.string.ancestry_save_module_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_ancestry_module_name_input")
                )
                OutlinedTextField(
                    value = badgeInput,
                    onValueChange = { badgeInput = CustomBadgeColors.sanitizeBadgeText(it) },
                    label = { Text(stringResource(R.string.ancestry_save_module_badge_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_ancestry_module_badge_input")
                )
                BadgeColorPalettePicker(
                    selectedHex = colorHex,
                    hexInput = hexInput,
                    onSelectHex = { selected ->
                        colorHex = selected
                        hexInput = selected
                    },
                    onHexInputChange = { raw ->
                        hexInput = raw.take(7)
                        CustomBadgeColors.normalizeHexColor(raw)?.let { colorHex = it }
                    }
                )
                ModuleBadgeLivePreview(
                    moduleName = nameInput,
                    badgeText = badgeInput,
                    badgeColorHex = colorHex
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = nameInput.trim().ifBlank { initialName }
                    val cleanBadge = CustomBadgeColors.sanitizeBadgeText(badgeInput)
                        .ifBlank { CustomModuleMetadata.suggestBadgeFromName(cleanName) }
                    onConfirmSave(cleanName, cleanBadge, colorHex)
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_ancestry_module_confirm")
            ) {
                Text(stringResource(R.string.ancestry_save_as_module_button))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_ancestry_module_cancel")
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
