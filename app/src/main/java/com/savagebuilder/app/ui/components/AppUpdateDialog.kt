package com.savagebuilder.app.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.data.ApkVerificationResult
import com.savagebuilder.app.data.CharacterFileActions
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.ReleaseInfo
import com.savagebuilder.app.data.SavedApkLocation
import com.savagebuilder.app.data.Sha256Source
import com.savagebuilder.app.data.UpdateErrorKind
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.stringResource
import com.savagebuilder.app.viewmodel.UpdateUiState
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppUpdateDialog(
    state: UpdateUiState,
    onStartDownload: (ReleaseInfo) -> Unit,
    onRemindLater: (ReleaseInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onInstallNow: () -> Unit,
    onSaveApkToDownloads: (String) -> Unit = {},
    onUninstallCurrentApp: () -> Unit = {},
    onDismiss: () -> Unit
) {
    if (state is UpdateUiState.Idle) return
    val context = LocalContext.current
    val dismissible = state !is UpdateUiState.Verifying &&
        !(state is UpdateUiState.ManualReinstallRequired && state.isSaving)

    AlertDialog(
        onDismissRequest = {
            if (dismissible) {
                onDismiss()
            }
        },
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("app_update_dialog"),
        title = {
            val titleText = when (state) {
                is UpdateUiState.UpdateAvailable -> stringResource(R.string.update_dialog_title)
                is UpdateUiState.Downloading -> stringResource(R.string.update_downloading_title)
                is UpdateUiState.Verifying -> stringResource(R.string.update_verifying_title)
                is UpdateUiState.PermissionRequired -> stringResource(R.string.update_permission_title)
                is UpdateUiState.ReadyToInstall -> stringResource(R.string.update_ready_title)
                is UpdateUiState.ManualReinstallRequired -> stringResource(R.string.update_manual_reinstall_title)
                is UpdateUiState.Error -> stringResource(R.string.update_error_title)
                UpdateUiState.Idle -> ""
            }
            ArtDecoSectionHeader(title = titleText)
        },
        text = {
            AnimatedContent(
                targetState = state,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                },
                contentKey = { it::class },
                label = "update_dialog_content"
            ) { current ->
                when (current) {
                    is UpdateUiState.UpdateAvailable -> UpdateAvailableContent(current)
                    is UpdateUiState.Downloading -> DownloadingContent(current)
                    is UpdateUiState.Verifying -> VerifyingContent()
                    is UpdateUiState.PermissionRequired -> PermissionRequiredContent(current)
                    is UpdateUiState.ReadyToInstall -> ReadyToInstallContent(current)
                    is UpdateUiState.ManualReinstallRequired -> ManualReinstallContent(current)
                    is UpdateUiState.Error -> ErrorContent(current)
                    UpdateUiState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            when (state) {
                is UpdateUiState.UpdateAvailable -> {
                    val hasApk = state.release.apkAsset != null
                    if (hasApk) {
                        Button(
                            onClick = { onStartDownload(state.release) },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("update_download_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.update_btn_download))
                        }
                    } else if (state.release.htmlUrl.isNotBlank()) {
                        Button(
                            onClick = {
                                CharacterFileActions.openExternalUrl(context, state.release.htmlUrl)
                                    .onFailure {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.about_open_url_error),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("update_open_release_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.update_btn_open_release))
                        }
                    }
                }

                is UpdateUiState.Downloading -> {
                    OutlinedButton(
                        onClick = onCancelDownload,
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_cancel_download_button")
                    ) {
                        Text(
                            text = stringResource(R.string.common_cancel),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is UpdateUiState.Verifying -> Unit

                is UpdateUiState.PermissionRequired -> {
                    Button(
                        onClick = onOpenPermissionSettings,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.update_btn_open_settings))
                    }
                }

                is UpdateUiState.ReadyToInstall -> {
                    Button(
                        onClick = onInstallNow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_install_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.update_btn_install))
                    }
                }

                is UpdateUiState.ManualReinstallRequired -> {
                    when {
                        state.isSaving -> Unit
                        state.savedLocation != null -> {
                            Button(
                                onClick = onUninstallCurrentApp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_uninstall_current_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteForever,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.update_btn_uninstall_current))
                            }
                        }
                        else -> {
                            Button(
                                onClick = { onSaveApkToDownloads(state.assetName) },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_save_to_downloads_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.update_btn_save_to_downloads))
                            }
                        }
                    }
                }

                is UpdateUiState.Error -> {
                    if (state.canRetryDownload && state.release?.apkAsset != null) {
                        Button(
                            onClick = { onStartDownload(state.release) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("update_retry_button")
                        ) {
                            Text(stringResource(R.string.update_btn_retry))
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("update_error_close_button")
                        ) {
                            Text(stringResource(R.string.common_close))
                        }
                    }
                }

                UpdateUiState.Idle -> Unit
            }
        },
        dismissButton = {
            when (state) {
                is UpdateUiState.UpdateAvailable -> {
                    TextButton(
                        onClick = { onRemindLater(state.release) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_later_button")
                    ) {
                        Text(stringResource(R.string.update_btn_later))
                    }
                }

                is UpdateUiState.PermissionRequired,
                is UpdateUiState.ReadyToInstall -> {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_dismiss_button")
                    ) {
                        Text(stringResource(R.string.update_btn_later))
                    }
                }

                is UpdateUiState.ManualReinstallRequired -> {
                    if (!state.isSaving) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("update_manual_reinstall_close_button")
                        ) {
                            Text(stringResource(R.string.common_close))
                        }
                    }
                }

                is UpdateUiState.Error -> {
                    if (state.canRetryDownload && state.release?.apkAsset != null) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("update_error_cancel_button")
                        ) {
                            Text(stringResource(R.string.common_close))
                        }
                    }
                }

                else -> Unit
            }
        }
    )
}

@Composable
private fun UpdateAvailableContent(state: UpdateUiState.UpdateAvailable) {
    val release = state.release
    val asset = release.apkAsset
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            shape = CutCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(
                            R.string.update_version_transition,
                            state.currentVersion,
                            release.versionName
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (asset != null) {
                        val activeLocale = LocalizationCatalog.localeForCode(LocalAppLanguageCode.current)
                        val sizeText = if (asset.sizeBytes > 0L) {
                            stringResource(R.string.update_apk_size, formatBytes(asset.sizeBytes, activeLocale))
                        } else {
                            stringResource(R.string.update_apk_size_unknown)
                        }
                        Text(
                            text = sizeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (release.isPrerelease) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                shape = CutCornerShape(6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("update_prerelease_badge")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.update_prerelease_badge),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        if (asset != null) {
            val (shaText, shaTint) = when (asset.sha256Source) {
                Sha256Source.GITHUB_DIGEST ->
                    stringResource(R.string.update_sha256_present_github) to MaterialTheme.colorScheme.tertiary
                Sha256Source.RELEASE_BODY ->
                    stringResource(R.string.update_sha256_present_body) to MaterialTheme.colorScheme.tertiary
                Sha256Source.NONE ->
                    stringResource(R.string.update_sha256_missing) to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (asset.sha256Source != Sha256Source.NONE) {
                        Icons.Default.VerifiedUser
                    } else {
                        Icons.Default.Info
                    },
                    contentDescription = null,
                    tint = shaTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = shaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = shaTint
                )
            }
        } else {
            Text(
                text = stringResource(R.string.update_no_apk_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        ArtDecoChevronDivider()

        Text(
            text = stringResource(R.string.update_release_notes_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = release.releaseNotes.ifBlank { stringResource(R.string.update_release_notes_empty) },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DownloadingContent(state: UpdateUiState.Downloading) {
    val hasTotal = state.totalBytes > 0L
    val fraction = if (hasTotal) {
        (state.bytesDownloaded.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = state.release.apkAsset?.name ?: "Savage Builder v${state.release.versionName}",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (hasTotal) {
            LinearProgressIndicator(
                progress = { fraction },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CutCornerShape(4.dp))
                    .testTag("update_download_progress")
            )
            val activeLocale = LocalizationCatalog.localeForCode(LocalAppLanguageCode.current)
            Text(
                text = stringResource(
                    R.string.update_downloading_progress_known,
                    formatBytes(state.bytesDownloaded, activeLocale),
                    formatBytes(state.totalBytes, activeLocale),
                    (fraction * 100f).toInt()
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val activeLocale = LocalizationCatalog.localeForCode(LocalAppLanguageCode.current)
            LinearProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CutCornerShape(4.dp))
                    .testTag("update_download_progress")
            )
            Text(
                text = stringResource(
                    R.string.update_downloading_progress_unknown,
                    formatBytes(state.bytesDownloaded, activeLocale)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VerifyingContent() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp,
            modifier = Modifier.size(28.dp)
        )
        Text(
            text = stringResource(R.string.update_verifying_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PermissionRequiredContent(state: UpdateUiState.PermissionRequired) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        VerificationBadge(state.verification)
        Text(
            text = stringResource(R.string.update_permission_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ReadyToInstallContent(state: UpdateUiState.ReadyToInstall) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        VerificationBadge(state.verification)
        Text(
            text = stringResource(R.string.update_ready_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun VerificationBadge(verification: ApkVerificationResult) {
    val isFullSha = verification is ApkVerificationResult.VerifiedWithSha256
    val accent = if (isFullSha) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val text = if (isFullSha) {
        stringResource(R.string.update_verified_sha256_badge)
    } else {
        stringResource(R.string.update_verified_size_only_badge)
    }
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = CutCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ManualReinstallContent(state: UpdateUiState.ManualReinstallRequired) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = stringResource(R.string.update_manual_reinstall_reason),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        val savedLoc = state.savedLocation
        when {
            state.isSaving -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = stringResource(R.string.update_manual_reinstall_saving),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            savedLoc != null -> {
                val pathText = when (savedLoc) {
                    is SavedApkLocation.ExternalDataFolder ->
                        stringResource(R.string.update_manual_reinstall_saved_folder, savedLoc.folderLabel, savedLoc.fileName)
                    is SavedApkLocation.Downloads ->
                        stringResource(R.string.update_manual_reinstall_saved_downloads, savedLoc.fileName)
                    is SavedApkLocation.CustomDocument ->
                        stringResource(R.string.update_manual_reinstall_saved_custom, savedLoc.fileName)
                }
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_manual_reinstall_saved_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp)
                        )
                        Text(
                            text = pathText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = if (state.hasExternalFolderConfigured) {
                        stringResource(R.string.update_manual_reinstall_steps_with_folder)
                    } else {
                        stringResource(R.string.update_manual_reinstall_steps_no_folder)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            else -> {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (state.hasExternalFolderConfigured) {
                            stringResource(R.string.update_manual_reinstall_fallback_folder_error)
                        } else {
                            stringResource(R.string.update_manual_reinstall_need_save_no_folder)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                if (!state.saveError.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.update_manual_reinstall_save_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorContent(state: UpdateUiState.Error) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Text(
            text = updateErrorMessage(state.kind),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun updateErrorMessage(kind: UpdateErrorKind): String = when (kind) {
    UpdateErrorKind.NO_INTERNET -> stringResource(R.string.update_error_no_internet)
    UpdateErrorKind.RATE_LIMITED -> stringResource(R.string.update_error_rate_limited)
    UpdateErrorKind.FORBIDDEN -> stringResource(R.string.update_error_forbidden)
    UpdateErrorKind.REPO_NOT_FOUND -> stringResource(R.string.update_error_repo_not_found)
    UpdateErrorKind.NO_STABLE_RELEASE -> stringResource(R.string.update_error_no_stable)
    UpdateErrorKind.SERVER_ERROR -> stringResource(R.string.update_error_server)
    UpdateErrorKind.INVALID_RESPONSE -> stringResource(R.string.update_error_invalid_response)
    UpdateErrorKind.NO_APK_ASSET -> stringResource(R.string.update_error_no_apk)
    UpdateErrorKind.INSECURE_URL -> stringResource(R.string.update_error_insecure_url)
    UpdateErrorKind.DOWNLOAD_FAILED -> stringResource(R.string.update_error_download_failed)
    UpdateErrorKind.SIZE_MISMATCH -> stringResource(R.string.update_error_size_mismatch)
    UpdateErrorKind.SHA256_MISMATCH -> stringResource(R.string.update_error_sha256_mismatch)
    UpdateErrorKind.PACKAGE_MISMATCH -> stringResource(R.string.update_error_package_mismatch)
    UpdateErrorKind.SIGNATURE_MISMATCH -> stringResource(R.string.update_error_signature_mismatch)
    UpdateErrorKind.DOWNGRADE_BLOCKED -> stringResource(R.string.update_error_downgrade_blocked)
    UpdateErrorKind.INVALID_ARCHIVE -> stringResource(R.string.update_error_invalid_archive)
    UpdateErrorKind.PERMISSION_DENIED -> stringResource(R.string.update_error_permission_denied)
    UpdateErrorKind.INSTALLER_NOT_FOUND -> stringResource(R.string.update_error_installer_not_found)
    UpdateErrorKind.FILE_MISSING -> stringResource(R.string.update_error_file_missing)
}

fun formatBytes(bytes: Long, locale: Locale = Locale.US): String {
    if (bytes < 0L) return "0 B"
    return when {
        bytes >= 1024L * 1024L -> String.format(locale, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(locale, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}

fun formatUpdateTimestamp(epochMs: Long, locale: Locale = Locale.getDefault()): String {
    if (epochMs <= 0L) return ""
    return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale).format(Date(epochMs))
}
