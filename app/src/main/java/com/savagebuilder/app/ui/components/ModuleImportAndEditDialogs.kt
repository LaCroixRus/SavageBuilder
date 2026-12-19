package com.savagebuilder.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomModuleCategory
import com.savagebuilder.app.model.CustomModuleImportFormat
import com.savagebuilder.app.model.CustomModuleMetadata
import com.savagebuilder.app.model.CustomModuleParsePreview
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModuleImportSetupDialog(
    preview: CustomModuleParsePreview,
    onChangeCategory: (CustomModuleCategory) -> Unit,
    onConfirmInstall: (name: String, badgeText: String, badgeColorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    var name by remember(preview.suggestedName) { mutableStateOf(preview.suggestedName) }
    var badgeText by remember(preview.suggestedBadgeText) {
        mutableStateOf(CustomBadgeColors.sanitizeBadgeText(preview.suggestedBadgeText))
    }
    var badgeColorHex by remember(preview.suggestedBadgeColorHex) {
        mutableStateOf(preview.suggestedBadgeColorHex)
    }
    var hexInput by remember(preview.suggestedBadgeColorHex) {
        mutableStateOf(preview.suggestedBadgeColorHex)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("module_import_setup_dialog"),
        title = {
            ArtDecoSectionHeader(title = stringResource(R.string.modules_import_setup_title))
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = when (preview.format) {
                        CustomModuleImportFormat.UNIFIED_PACKAGE -> stringResource(R.string.modules_format_package)
                        CustomModuleImportFormat.SINGLE_CATEGORY -> stringResource(R.string.modules_format_single)
                        CustomModuleImportFormat.LOCALIZATION_PACKAGE -> stringResource(R.string.modules_format_localization)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                if (preview.format == CustomModuleImportFormat.SINGLE_CATEGORY) {
                    Text(
                        text = stringResource(R.string.modules_category_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CustomModuleCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = preview.detectedCategory == cat,
                                onClick = { onChangeCategory(cat) },
                                shape = CutCornerShape(6.dp),
                                label = { Text(cat.title(lang)) },
                                modifier = Modifier.testTag("module_category_chip_${cat.jsonKey}")
                            )
                        }
                    }
                }

                if (!preview.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = CutCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = preview.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else if (preview.localizationPreview != null) {
                    val loc = preview.localizationPreview
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(
                                R.string.modules_loc_lang_code_label,
                                loc.languageName,
                                loc.languageCode,
                                loc.shortCode
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(
                                R.string.modules_loc_stats_summary,
                                loc.uiStringCount,
                                loc.catalogEntryCount
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val c = preview.counts
                    Text(
                        text = stringResource(
                            R.string.modules_counts_summary,
                            c.ancestries,
                            c.abilities,
                            c.skills,
                            c.hindrances,
                            c.edges,
                            c.gear,
                            c.powers
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (preview.warnings.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CutCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.modules_warnings_title, preview.warnings.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            preview.warnings.take(4).forEach { warn ->
                                Text(
                                    text = "• $warn",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.modules_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("module_name_input")
                )

                OutlinedTextField(
                    value = badgeText,
                    onValueChange = { raw ->
                        badgeText = raw.replace("\n", "").take(CustomBadgeColors.MAX_BADGE_LENGTH)
                    },
                    label = { Text(stringResource(R.string.modules_badge_text_label)) },
                    supportingText = {
                        Text(stringResource(R.string.modules_badge_counter, badgeText.length))
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("module_badge_text_input")
                )

                BadgeColorPalettePicker(
                    selectedHex = badgeColorHex,
                    hexInput = hexInput,
                    onSelectHex = { hex ->
                        badgeColorHex = hex
                        hexInput = hex
                    },
                    onHexInputChange = { raw ->
                        hexInput = raw.take(7)
                        CustomBadgeColors.normalizeHexColor(raw)?.let { validHex ->
                            badgeColorHex = validHex
                        }
                    }
                )

                ModuleBadgeLivePreview(
                    moduleName = name,
                    badgeText = badgeText,
                    badgeColorHex = badgeColorHex
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmInstall(name, badgeText, badgeColorHex) },
                enabled = preview.isValid && name.isNotBlank() && badgeText.isNotBlank(),
                modifier = Modifier.testTag("module_confirm_install_button")
            ) {
                Text(stringResource(R.string.modules_import_confirm))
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
internal fun ModuleMetadataEditDialog(
    module: CustomModuleMetadata,
    onConfirmSave: (name: String, badgeText: String, badgeColorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(module.id) { mutableStateOf(module.name) }
    var badgeText by remember(module.id) { mutableStateOf(module.badgeText) }
    var badgeColorHex by remember(module.id) { mutableStateOf(module.badgeColorHex) }
    var hexInput by remember(module.id) { mutableStateOf(module.badgeColorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("module_edit_dialog"),
        title = {
            ArtDecoSectionHeader(title = stringResource(R.string.modules_edit_title))
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.modules_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("module_edit_name_input")
                )

                OutlinedTextField(
                    value = badgeText,
                    onValueChange = { raw ->
                        badgeText = raw.replace("\n", "").take(CustomBadgeColors.MAX_BADGE_LENGTH)
                    },
                    label = { Text(stringResource(R.string.modules_badge_text_label)) },
                    supportingText = {
                        Text(stringResource(R.string.modules_badge_counter, badgeText.length))
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("module_edit_badge_input")
                )

                BadgeColorPalettePicker(
                    selectedHex = badgeColorHex,
                    hexInput = hexInput,
                    onSelectHex = { hex ->
                        badgeColorHex = hex
                        hexInput = hex
                    },
                    onHexInputChange = { raw ->
                        hexInput = raw.take(7)
                        CustomBadgeColors.normalizeHexColor(raw)?.let { validHex ->
                            badgeColorHex = validHex
                        }
                    }
                )

                ModuleBadgeLivePreview(
                    moduleName = name,
                    badgeText = badgeText,
                    badgeColorHex = badgeColorHex
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSave(name, badgeText, badgeColorHex) },
                enabled = name.isNotBlank() && badgeText.isNotBlank(),
                modifier = Modifier.testTag("module_edit_save_button")
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
