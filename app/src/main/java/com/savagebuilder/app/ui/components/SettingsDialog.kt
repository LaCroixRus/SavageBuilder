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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppSettings
import com.savagebuilder.app.data.AppThemeMode
import com.savagebuilder.app.data.AvailableLanguageOption
import com.savagebuilder.app.data.DataFolderSyncStatus
import com.savagebuilder.app.data.DataFolderUiState
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.LocalizationCatalogState
import com.savagebuilder.app.data.RollPopupDuration
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.viewmodel.UpdateCheckStatus
import com.savagebuilder.app.viewmodel.UpdateSettingsSummary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    settings: AppSettings,
    onSelectTheme: (AppThemeMode) -> Unit,
    onToggleFullscreenDice: (Boolean) -> Unit,
    onSelectPopupDuration: (RollPopupDuration) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    availableLanguages: List<AvailableLanguageOption> = listOf(LocalizationCatalogState.ENGLISH_DEFAULT_OPTION),
    activeLanguageCode: String = settings.languageCode,
    onSelectLanguageCode: (String) -> Unit = { code -> onSelectLanguage(AppLanguage.fromCode(code)) },
    onOpenModules: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    updateSummary: UpdateSettingsSummary? = null,
    onToggleAutoUpdateCheck: (Boolean) -> Unit = {},
    onToggleIncludePrerelease: (Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    dataFolderState: DataFolderUiState? = null,
    onChooseDataFolder: () -> Unit = {},
    onSyncDataFolderNow: () -> Unit = {},
    onDisconnectDataFolder: () -> Unit = {},
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("settings_dialog"),
        title = {
            ArtDecoSectionHeader(title = stringResource(R.string.settings_title))
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.settings_language_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableLanguages.forEach { option ->
                        FilterChip(
                            selected = activeLanguageCode.equals(option.code, ignoreCase = true),
                            onClick = { onSelectLanguageCode(option.code) },
                            shape = CutCornerShape(6.dp),
                            label = { Text(option.displayName) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_lang_${option.code}")
                        )
                    }
                }
                if (availableLanguages.size <= 1) {
                    Text(
                        text = stringResource(R.string.settings_lang_only_english_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.settings_theme_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            AppThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                            AppThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                            AppThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                        }
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            shape = CutCornerShape(6.dp),
                            label = { Text(label) },
                            modifier = Modifier.testTag("settings_theme_${mode.id}")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.settings_dice_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                SettingsToggleRow(
                    title = stringResource(R.string.settings_fullscreen_dice_title),
                    subtitle = stringResource(R.string.settings_fullscreen_dice_desc),
                    checked = settings.fullscreenDiceEnabled,
                    onCheckedChange = onToggleFullscreenDice,
                    switchTestTag = "settings_fullscreen_dice_switch"
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.settings_popup_duration_title),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RollPopupDuration.entries.forEach { duration ->
                            val label = when (duration) {
                                RollPopupDuration.SHORT -> stringResource(R.string.settings_popup_duration_short)
                                RollPopupDuration.NORMAL -> stringResource(R.string.settings_popup_duration_normal)
                                RollPopupDuration.LONG -> stringResource(R.string.settings_popup_duration_long)
                                RollPopupDuration.MANUAL -> stringResource(R.string.settings_popup_duration_manual)
                            }
                            FilterChip(
                                selected = settings.popupDuration == duration,
                                onClick = { onSelectPopupDuration(duration) },
                                shape = CutCornerShape(6.dp),
                                label = { Text(label) },
                                modifier = Modifier.testTag("settings_popup_duration_${duration.id}")
                            )
                        }
                    }
                }

                SettingsToggleRow(
                    title = stringResource(R.string.settings_haptic_title),
                    subtitle = stringResource(R.string.settings_haptic_desc),
                    checked = settings.hapticEnabled,
                    onCheckedChange = onToggleHaptic,
                    switchTestTag = "settings_haptic_switch"
                )

                SettingsToggleRow(
                    title = stringResource(R.string.settings_sound_title),
                    subtitle = stringResource(R.string.settings_sound_desc),
                    checked = settings.soundEnabled,
                    onCheckedChange = onToggleSound,
                    switchTestTag = "settings_sound_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.settings_modules_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedButton(
                    onClick = onOpenModules,
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_modules_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Extension,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_modules_button))
                }

                OutlinedButton(
                    onClick = onOpenAbout,
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_about_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_about_button))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.settings_data_folder_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                val effectiveFolder = dataFolderState ?: DataFolderUiState(
                    isConfigured = !settings.dataFolderUri.isNullOrBlank(),
                    folderLabel = settings.dataFolderLabel,
                    status = if (settings.dataFolderUri.isNullOrBlank()) {
                        DataFolderSyncStatus.UNCONFIGURED
                    } else {
                        DataFolderSyncStatus.IDLE
                    },
                    lastSyncEpochMs = settings.dataFolderLastSyncEpochMs
                )
                val folderPathText = if (effectiveFolder.isConfigured) {
                    stringResource(
                        R.string.settings_data_folder_connected,
                        effectiveFolder.folderLabel.orEmpty()
                    )
                } else {
                    stringResource(R.string.settings_data_folder_internal)
                }
                Text(
                    text = folderPathText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (effectiveFolder.isConfigured) {
                    val statusLine = when (effectiveFolder.status) {
                        DataFolderSyncStatus.SYNCING -> stringResource(R.string.data_folder_status_syncing)
                        DataFolderSyncStatus.ACCESS_LOST -> stringResource(R.string.data_folder_status_access_lost)
                        DataFolderSyncStatus.ERROR -> stringResource(R.string.data_folder_status_error)
                        DataFolderSyncStatus.SYNCED, DataFolderSyncStatus.IDLE -> {
                            if (effectiveFolder.lastSyncEpochMs > 0L) {
                                stringResource(
                                    R.string.data_folder_status_last_sync,
                                    formatUpdateTimestamp(
                                        effectiveFolder.lastSyncEpochMs,
                                        LocalizationCatalog.localeForCode(LocalAppLanguageCode.current)
                                    )
                                )
                            } else {
                                stringResource(R.string.data_folder_status_ready)
                            }
                        }
                        DataFolderSyncStatus.UNCONFIGURED -> null
                    }
                    if (statusLine != null) {
                        val statusColor = when (effectiveFolder.status) {
                            DataFolderSyncStatus.ACCESS_LOST, DataFolderSyncStatus.ERROR -> MaterialTheme.colorScheme.error
                            DataFolderSyncStatus.SYNCED -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.settings_data_folder_internal_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(
                    onClick = onChooseDataFolder,
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_choose_data_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (effectiveFolder.isConfigured) {
                            stringResource(R.string.settings_change_data_folder_button)
                        } else {
                            stringResource(R.string.settings_select_data_folder_button)
                        }
                    )
                }

                if (effectiveFolder.isConfigured) {
                    val isSyncing = effectiveFolder.status == DataFolderSyncStatus.SYNCING
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onSyncDataFolderNow,
                            enabled = !isSyncing,
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_sync_data_folder_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_sync_data_folder_button))
                        }
                        OutlinedButton(
                            onClick = onDisconnectDataFolder,
                            enabled = !isSyncing,
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_disconnect_data_folder_button")
                        ) {
                            Text(stringResource(R.string.settings_disconnect_data_folder_button))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.settings_updates_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                SettingsToggleRow(
                    title = stringResource(R.string.settings_auto_update_title),
                    subtitle = stringResource(R.string.settings_auto_update_desc),
                    checked = settings.autoUpdateCheckEnabled,
                    onCheckedChange = onToggleAutoUpdateCheck,
                    switchTestTag = "settings_auto_update_switch"
                )

                SettingsToggleRow(
                    title = stringResource(R.string.settings_include_prerelease_title),
                    subtitle = stringResource(R.string.settings_include_prerelease_desc),
                    checked = settings.includePrereleaseUpdates,
                    onCheckedChange = onToggleIncludePrerelease,
                    switchTestTag = "settings_include_prerelease_switch"
                )

                val channelChanged = updateSummary?.channelChangedNeedsCheck == true
                if (channelChanged) {
                    Text(
                        text = stringResource(R.string.update_channel_changed_hint),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("settings_channel_changed_hint")
                    )
                }

                if (updateSummary != null && !channelChanged) {
                    val lastCheckLine = if (updateSummary.lastCheckEpochMs > 0L) {
                        stringResource(
                            R.string.update_status_last_checked,
                            formatUpdateTimestamp(
                                updateSummary.lastCheckEpochMs,
                                LocalizationCatalog.localeForCode(LocalAppLanguageCode.current)
                            )
                        )
                    } else {
                        stringResource(R.string.update_status_never_checked)
                    }
                    Text(
                        text = lastCheckLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val statusText = when (updateSummary.status) {
                        UpdateCheckStatus.IDLE, UpdateCheckStatus.CHECKING -> null
                        UpdateCheckStatus.UP_TO_DATE -> stringResource(R.string.update_status_up_to_date)
                        UpdateCheckStatus.UPDATE_AVAILABLE -> stringResource(
                            R.string.update_status_available,
                            updateSummary.latestKnownVersion.orEmpty()
                        )
                        UpdateCheckStatus.REPO_NOT_FOUND -> stringResource(R.string.update_status_repo_not_found)
                        UpdateCheckStatus.NO_STABLE_RELEASE -> {
                            if (settings.includePrereleaseUpdates) {
                                stringResource(R.string.update_status_no_releases)
                            } else {
                                stringResource(R.string.update_status_no_stable)
                            }
                        }
                        UpdateCheckStatus.RATE_LIMITED -> stringResource(R.string.update_status_rate_limited)
                        UpdateCheckStatus.OFFLINE_OR_ERROR -> stringResource(R.string.update_status_error)
                    }
                    if (statusText != null) {
                        val statusColor = when (updateSummary.status) {
                            UpdateCheckStatus.UP_TO_DATE -> MaterialTheme.colorScheme.tertiary
                            UpdateCheckStatus.UPDATE_AVAILABLE -> MaterialTheme.colorScheme.primary
                            UpdateCheckStatus.REPO_NOT_FOUND,
                            UpdateCheckStatus.RATE_LIMITED,
                            UpdateCheckStatus.OFFLINE_OR_ERROR -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = statusColor
                        )
                    }
                }

                val isCheckingUpdates = updateSummary?.isChecking == true
                if (channelChanged) {
                    Button(
                        onClick = onCheckForUpdates,
                        enabled = !isCheckingUpdates,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_check_updates_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_check_updates_button))
                    }
                } else {
                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = !isCheckingUpdates,
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_check_updates_button")
                    ) {
                        if (isCheckingUpdates) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_checking_updates))
                        } else {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_check_updates_button))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_close_button")
            ) {
                Text(stringResource(R.string.common_done))
            }
        }
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTestTag)
        )
    }
}
