package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomModuleFilterType
import com.savagebuilder.app.model.CustomModuleMetadata
import com.savagebuilder.app.ui.theme.stringResource

@Composable
internal fun moduleFilterLabel(filterType: CustomModuleFilterType, count: Int): String =
    when (filterType) {
        CustomModuleFilterType.ALL -> stringResource(R.string.modules_filter_all, count)
        CustomModuleFilterType.LOCALIZATION -> stringResource(R.string.modules_filter_localization, count)
        CustomModuleFilterType.RACES -> stringResource(R.string.modules_filter_races, count)
        CustomModuleFilterType.ABILITIES -> stringResource(R.string.modules_filter_abilities, count)
        CustomModuleFilterType.EDGES -> stringResource(R.string.modules_filter_edges, count)
        CustomModuleFilterType.HINDRANCES -> stringResource(R.string.modules_filter_hindrances, count)
        CustomModuleFilterType.SKILLS -> stringResource(R.string.modules_filter_skills, count)
        CustomModuleFilterType.GEAR -> stringResource(R.string.modules_filter_gear, count)
        CustomModuleFilterType.PACKAGES -> stringResource(R.string.modules_filter_packages, count)
    }

@Composable
internal fun moduleKindChipLabel(filterType: CustomModuleFilterType): String =
    when (filterType) {
        CustomModuleFilterType.LOCALIZATION -> stringResource(R.string.modules_kind_localization)
        CustomModuleFilterType.RACES -> stringResource(R.string.modules_kind_race)
        CustomModuleFilterType.ABILITIES -> stringResource(R.string.modules_kind_ability)
        CustomModuleFilterType.EDGES -> stringResource(R.string.modules_kind_edge)
        CustomModuleFilterType.HINDRANCES -> stringResource(R.string.modules_kind_hindrance)
        CustomModuleFilterType.SKILLS -> stringResource(R.string.modules_kind_skill)
        CustomModuleFilterType.GEAR -> stringResource(R.string.modules_kind_gear)
        CustomModuleFilterType.PACKAGES, CustomModuleFilterType.ALL -> stringResource(R.string.modules_kind_package)
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalizationModuleCard(
    module: CustomModuleMetadata,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onShareJson: () -> Unit,
    onExportJson: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CutCornerShape(10.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (module.enabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("localization_module_card_${module.id}")
    ) {
        val displayName = if (module.isBuiltinLocalization && module.languageCode == "ru") {
            stringResource(R.string.modules_loc_builtin_ru_name)
        } else {
            module.name
        }
        val displayDescription = if (module.isBuiltinLocalization && module.languageCode == "ru") {
            stringResource(R.string.modules_loc_builtin_ru_desc)
        } else {
            module.description
        }
        val displayLangName = if (module.isBuiltinLocalization && module.languageCode == "ru") {
            stringResource(R.string.modules_loc_builtin_ru_lang_name)
        } else {
            module.languageName.ifBlank { displayName }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CutCornerShape(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.modules_kind_localization),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (module.isBuiltinLocalization) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CutCornerShape(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.modules_loc_builtin_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        ModuleSourceBadge(badge = module.toBadgeInfo())
                    }
                    if (!module.enabled) {
                        Text(
                            text = stringResource(R.string.modules_status_disabled),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Switch(
                    checked = module.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("module_toggle_${module.id}")
                )
            }

            if (displayDescription.isNotBlank()) {
                Text(
                    text = displayDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = stringResource(
                    R.string.modules_loc_lang_code_label,
                    displayLangName,
                    module.languageCode,
                    module.shortCode.ifBlank { module.badgeText }
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(
                        R.string.modules_loc_stats_summary,
                        module.locUiCount,
                        module.locCatalogCount
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (!module.isBuiltinLocalization) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onShareJson,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("module_share_${module.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = stringResource(R.string.modules_share_cd, displayName)
                            )
                        }
                        IconButton(
                            onClick = onExportJson,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("module_export_${module.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = stringResource(R.string.modules_export_cd, displayName)
                            )
                        }
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("module_edit_${module.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.modules_edit_cd, displayName)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("module_delete_${module.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.modules_delete_cd, displayName),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ModulesEmptyState() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CutCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("modules_empty_state")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Extension,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(R.string.modules_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.modules_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun ModulesFilterEmptyState() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CutCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("modules_filter_empty_state")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                text = stringResource(R.string.modules_filter_empty_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.modules_filter_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

