package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomModuleMetadata
import com.savagebuilder.app.model.MissingEmbeddedBundle
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun SaveBundleAsModuleDialog(
    bundle: MissingEmbeddedBundle,
    defaultTitle: String,
    onConfirm: (name: String, badgeText: String, badgeColorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val suggestedBadge = remember(bundle, defaultTitle) {
        CustomBadgeColors.sanitizeBadgeText(
            bundle.ancestry?.sourceBadgeText
                ?: bundle.edges.firstOrNull()?.sourceBadgeText
                ?: bundle.hindrances.firstOrNull()?.sourceBadgeText
                ?: bundle.skills.firstOrNull()?.sourceBadgeText
                ?: bundle.powers.firstOrNull()?.sourceBadgeText
                ?: bundle.gear.firstOrNull()?.sourceBadgeText
                ?: CustomModuleMetadata.suggestBadgeFromName(defaultTitle)
        )
    }
    val initialColor = remember(bundle, suggestedBadge) {
        CustomBadgeColors.resolveBadgeColorHex(
            badgeText = suggestedBadge,
            rawColorHex = (bundle.ancestry?.sourceBadgeColorHex
                ?: bundle.edges.firstOrNull()?.sourceBadgeColorHex
                ?: bundle.hindrances.firstOrNull()?.sourceBadgeColorHex
                ?: bundle.skills.firstOrNull()?.sourceBadgeColorHex
                ?: bundle.powers.firstOrNull()?.sourceBadgeColorHex
                ?: bundle.gear.firstOrNull()?.sourceBadgeColorHex).orEmpty()
        )
    }

    var name by remember(defaultTitle) { mutableStateOf(defaultTitle.take(60)) }
    var badgeText by remember(suggestedBadge) { mutableStateOf(suggestedBadge) }
    var badgeColorHex by remember(initialColor) { mutableStateOf(initialColor) }
    var hexInput by remember(initialColor) { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("save_bundle_module_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Extension,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.trait_save_bundle_dialog_title),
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
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = CutCornerShape(6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        bundle.ancestry?.let {
                            Text(
                                text = stringResource(R.string.trait_save_bundle_summary_ancestry, it.ancestry.name(lang)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (bundle.skills.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.trait_save_bundle_summary_skills, bundle.skills.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (bundle.hindrances.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.trait_save_bundle_summary_hindrances, bundle.hindrances.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (bundle.edges.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.trait_save_bundle_summary_edges, bundle.edges.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (bundle.powers.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.trait_save_bundle_summary_powers, bundle.powers.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (bundle.gear.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.trait_save_bundle_summary_gear, bundle.gear.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.ancestry_save_module_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_bundle_module_name_input")
                )
                OutlinedTextField(
                    value = badgeText,
                    onValueChange = { badgeText = CustomBadgeColors.sanitizeBadgeText(it) },
                    label = { Text(stringResource(R.string.ancestry_save_module_badge_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_bundle_module_badge_input")
                )
                Spacer(modifier = Modifier.height(2.dp))
                BadgeColorPalettePicker(
                    selectedHex = badgeColorHex,
                    hexInput = hexInput,
                    onSelectHex = { selected ->
                        badgeColorHex = selected
                        hexInput = selected
                    },
                    onHexInputChange = { raw ->
                        hexInput = raw.take(7)
                        CustomBadgeColors.normalizeHexColor(raw)?.let { badgeColorHex = it }
                    }
                )
                ModuleBadgeLivePreview(
                    moduleName = name,
                    badgeText = badgeText.ifBlank { CustomModuleMetadata.suggestBadgeFromName(name) },
                    badgeColorHex = badgeColorHex
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim().ifBlank { defaultTitle }
                    val cleanBadge = CustomBadgeColors.sanitizeBadgeText(badgeText)
                        .ifBlank { CustomModuleMetadata.suggestBadgeFromName(cleanName) }
                    onConfirm(cleanName, cleanBadge, badgeColorHex)
                },
                modifier = Modifier.testTag("save_bundle_module_confirm_button")
            ) {
                Text(stringResource(R.string.ancestry_save_as_module_button))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("save_bundle_module_cancel_button")
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
