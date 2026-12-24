package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppSettings
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.AvailableLanguageOption
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.data.DataFolderUiState
import com.savagebuilder.app.model.AncestryImportResolution
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.CharacterImportResolution
import com.savagebuilder.app.model.FolderTreeHelper
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.components.AboutAppDialog
import com.savagebuilder.app.ui.components.FanProductLicenseDialog
import com.savagebuilder.app.ui.components.UnifiedImportConflictDialog
import com.savagebuilder.app.ui.components.FolderCreateEditDialog
import com.savagebuilder.app.ui.components.FolderDeleteDialog
import com.savagebuilder.app.ui.components.ImportTargetFolderDialog
import com.savagebuilder.app.ui.components.ModuleManagementDialog
import com.savagebuilder.app.ui.components.MoveCharacterFolderDialog
import com.savagebuilder.app.ui.components.SettingsDialog
import com.savagebuilder.app.ui.theme.stringResource
import com.savagebuilder.app.viewmodel.RosterUiContent
import com.savagebuilder.app.viewmodel.RosterViewModel
import com.savagebuilder.app.viewmodel.UpdateSettingsSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal sealed interface FolderDialogRequest {
    data class Create(
        val initialParentId: String?,
        val purpose: FolderCreatePurpose = FolderCreatePurpose.BROWSE
    ) : FolderDialogRequest

    data class Edit(val folder: CharacterFolder) : FolderDialogRequest
}

internal enum class FolderCreatePurpose {
    BROWSE,
    MOVE_CHARACTER,
    IMPORT_CHARACTER
}

internal data class PendingImportPayload(
    val rawJson: String,
    val heroName: String,
    val targetFolderId: String?,
    val ancestryResolution: AncestryImportResolution = AncestryImportResolution.Matched,
    val importResolution: CharacterImportResolution = CharacterImportResolution(),
    val awaitingConflictChoice: Boolean = false
)

@Composable
internal fun RosterOverlayDialogs(
    viewModel: RosterViewModel,
    settingsRepository: AppSettingsRepository,
    appSettings: AppSettings,
    availableLanguages: List<AvailableLanguageOption>,
    activeLanguageCode: String,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    successData: RosterUiContent?,
    folderDialogRequest: FolderDialogRequest?,
    onFolderDialogRequestChange: (FolderDialogRequest?) -> Unit,
    folderToDelete: CharacterFolder?,
    onFolderToDeleteChange: (CharacterFolder?) -> Unit,
    characterToMove: SwadeCharacter?,
    onCharacterToMoveChange: (SwadeCharacter?) -> Unit,
    pendingImport: PendingImportPayload?,
    onPendingImportChange: (PendingImportPayload?) -> Unit,
    showSettingsDialog: Boolean,
    onShowSettingsChange: (Boolean) -> Unit,
    showModulesDialog: Boolean,
    onShowModulesChange: (Boolean) -> Unit,
    showAboutDialog: Boolean,
    onShowAboutChange: (Boolean) -> Unit,
    showLicenseDialog: Boolean,
    onShowLicenseChange: (Boolean) -> Unit,
    showConstructorChoiceDialog: Boolean,
    onShowConstructorChoiceChange: (Boolean) -> Unit,
    characterToDelete: SwadeCharacter?,
    onCharacterToDeleteChange: (SwadeCharacter?) -> Unit,
    onOpenRaceConstructor: (moduleId: String?) -> Unit,
    onOpenGearConstructor: (moduleId: String?) -> Unit,
    updateSummary: UpdateSettingsSummary? = null,
    onToggleIncludePrerelease: (Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    dataFolderState: DataFolderUiState? = null,
    onChooseDataFolder: () -> Unit = {},
    onSyncDataFolderNow: () -> Unit = {},
    onDisconnectDataFolder: () -> Unit = {}
) {
    val allFolders = successData?.allFolders.orEmpty()

    if (folderDialogRequest != null) {
        when (folderDialogRequest) {
            is FolderDialogRequest.Create -> {
                FolderCreateEditDialog(
                    allFolders = allFolders,
                    editingFolder = null,
                    initialParentId = folderDialogRequest.initialParentId,
                    onConfirm = { name, parentId, colorKey, iconKey ->
                        onFolderDialogRequestChange(null)
                        viewModel.createFolder(
                            name = name,
                            parentId = parentId,
                            colorKey = colorKey,
                            iconKey = iconKey,
                            openCreated = folderDialogRequest.purpose == FolderCreatePurpose.BROWSE,
                            onCreated = { created ->
                                when (folderDialogRequest.purpose) {
                                    FolderCreatePurpose.BROWSE -> Unit
                                    FolderCreatePurpose.MOVE_CHARACTER -> {
                                        characterToMove?.let { targetChar ->
                                            viewModel.moveCharacterToFolder(targetChar, created.id)
                                            onCharacterToMoveChange(null)
                                        }
                                    }
                                    FolderCreatePurpose.IMPORT_CHARACTER -> {
                                        onPendingImportChange(pendingImport?.copy(targetFolderId = created.id))
                                    }
                                }
                            }
                        )
                    },
                    onDismiss = { onFolderDialogRequestChange(null) }
                )
            }

            is FolderDialogRequest.Edit -> {
                FolderCreateEditDialog(
                    allFolders = allFolders,
                    editingFolder = folderDialogRequest.folder,
                    initialParentId = folderDialogRequest.folder.parentId,
                    onConfirm = { name, parentId, colorKey, iconKey ->
                        onFolderDialogRequestChange(null)
                        viewModel.updateFolder(
                            folderId = folderDialogRequest.folder.id,
                            name = name,
                            parentId = parentId,
                            colorKey = colorKey,
                            iconKey = iconKey
                        )
                    },
                    onDismiss = { onFolderDialogRequestChange(null) }
                )
            }
        }
    }

    if (folderToDelete != null && successData != null) {
        val childrenByParent = remember(allFolders) { allFolders.groupBy { it.parentId } }
        val subtreeIds = remember(folderToDelete.id, childrenByParent) {
            FolderTreeHelper.descendantIds(folderToDelete.id, childrenByParent)
        }
        val affectedSubfolderCount = (subtreeIds.size - 1).coerceAtLeast(0)
        val affectedCharacterCount = successData.subtreeCharacterCounts[folderToDelete.id] ?: 0

        FolderDeleteDialog(
            folder = folderToDelete,
            allFolders = allFolders,
            affectedCharacterCount = affectedCharacterCount,
            affectedSubfolderCount = affectedSubfolderCount,
            onDeleteEmpty = {
                onFolderToDeleteChange(null)
                viewModel.deleteFolderWithCharacters(folderToDelete.id)
            },
            onDeleteMovingContents = { moveTargetId ->
                onFolderToDeleteChange(null)
                viewModel.deleteFolderMovingContents(folderToDelete.id, moveTargetId)
            },
            onDeleteCascade = {
                onFolderToDeleteChange(null)
                viewModel.deleteFolderWithCharacters(folderToDelete.id)
            },
            onDismiss = { onFolderToDeleteChange(null) }
        )
    }

    if (characterToMove != null && folderDialogRequest == null) {
        MoveCharacterFolderDialog(
            heroName = characterToMove.name,
            folders = allFolders,
            initialFolderId = characterToMove.folderId,
            onConfirmMove = { targetId ->
                onCharacterToMoveChange(null)
                viewModel.moveCharacterToFolder(characterToMove, targetId)
            },
            onCreateNewFolder = {
                val parentForNew = successData?.let {
                    if (it.canCreateSubfolder) it.currentFolder?.id else null
                }
                onFolderDialogRequestChange(
                    FolderDialogRequest.Create(
                        initialParentId = parentForNew,
                        purpose = FolderCreatePurpose.MOVE_CHARACTER
                    )
                )
            },
            onDismiss = { onCharacterToMoveChange(null) }
        )
    }

    if (pendingImport != null && folderDialogRequest == null) {
        val allConflicts = pendingImport.importResolution.traitConflicts
        if (pendingImport.awaitingConflictChoice && allConflicts.isNotEmpty()) {
            val context = LocalContext.current
            val moduleRepo = remember(context) { CustomModuleRepository.getInstance(context) }
            UnifiedImportConflictDialog(
                conflicts = allConflicts,
                onConfirm = { choices ->
                    val payload = pendingImport
                    onPendingImportChange(null)
                    viewModel.resolveUnifiedConflictsAndImport(
                        rawJson = payload.rawJson,
                        targetFolderId = payload.targetFolderId,
                        conflicts = allConflicts,
                        choices = choices,
                        moduleRepository = moduleRepo
                    )
                },
                onDismiss = { onPendingImportChange(null) }
            )
        } else {
            ImportTargetFolderDialog(
                heroName = pendingImport.heroName,
                folders = allFolders,
                selectedFolderId = pendingImport.targetFolderId,
                onSelectFolder = { targetId ->
                    onPendingImportChange(pendingImport.copy(targetFolderId = targetId))
                },
                onRequestCreateFolder = {
                    val parentForNew = successData?.let {
                        if (it.canCreateSubfolder) it.currentFolder?.id else null
                    }
                    onFolderDialogRequestChange(
                        FolderDialogRequest.Create(
                            initialParentId = parentForNew,
                            purpose = FolderCreatePurpose.IMPORT_CHARACTER
                        )
                    )
                },
                onConfirmImport = {
                    val payload = pendingImport
                    if (payload.importResolution.hasConflicts) {
                        onPendingImportChange(payload.copy(awaitingConflictChoice = true))
                    } else {
                        onPendingImportChange(null)
                        viewModel.importCharacterJson(
                            rawJson = payload.rawJson,
                            targetFolderId = payload.targetFolderId
                        )
                    }
                },
                onDismiss = { onPendingImportChange(null) }
            )
        }
    }

    if (showSettingsDialog) {
        SettingsDialog(
            settings = appSettings,
            onSelectTheme = settingsRepository::setThemeMode,
            onToggleFullscreenDice = settingsRepository::setFullscreenDiceEnabled,
            onSelectPopupDuration = settingsRepository::setPopupDuration,
            onToggleHaptic = settingsRepository::setHapticEnabled,
            onToggleSound = settingsRepository::setSoundEnabled,
            availableLanguages = availableLanguages,
            activeLanguageCode = activeLanguageCode,
            onSelectLanguageCode = settingsRepository::setLanguageCode,
            onOpenModules = {
                onShowSettingsChange(false)
                onShowModulesChange(true)
            },
            onOpenAbout = {
                onShowSettingsChange(false)
                onShowAboutChange(true)
            },
            updateSummary = updateSummary,
            onToggleAutoUpdateCheck = settingsRepository::setAutoUpdateCheckEnabled,
            onToggleIncludePrerelease = { enabled ->
                settingsRepository.setIncludePrereleaseUpdates(enabled)
                onToggleIncludePrerelease(enabled)
            },
            onCheckForUpdates = onCheckForUpdates,
            dataFolderState = dataFolderState,
            onChooseDataFolder = onChooseDataFolder,
            onSyncDataFolderNow = onSyncDataFolderNow,
            onDisconnectDataFolder = onDisconnectDataFolder,
            onDismiss = { onShowSettingsChange(false) }
        )
    }

    if (showModulesDialog) {
        ModuleManagementDialog(
            onMessage = { msg ->
                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onEditCustomRace = { moduleId ->
                onShowModulesChange(false)
                onOpenRaceConstructor(moduleId)
            },
            onEditCustomGear = { moduleId ->
                onShowModulesChange(false)
                onOpenGearConstructor(moduleId)
            },
            onDismiss = { onShowModulesChange(false) }
        )
    }

    if (showAboutDialog) {
        AboutAppDialog(
            onOpenLicense = {
                onShowAboutChange(false)
                onShowLicenseChange(true)
            },
            onDismiss = { onShowAboutChange(false) }
        )
    }

    if (showLicenseDialog) {
        FanProductLicenseDialog(
            onDismiss = { onShowLicenseChange(false) }
        )
    }

    if (showConstructorChoiceDialog) {
        AlertDialog(
            onDismissRequest = { onShowConstructorChoiceChange(false) },
            modifier = Modifier.testTag("constructor_choice_dialog"),
            title = { Text(stringResource(R.string.roster_menu_constructor)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.constructor_choice_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        shape = CutCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onShowConstructorChoiceChange(false)
                                onOpenRaceConstructor(null)
                            }
                            .testTag("constructor_choice_race")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.constructor_choice_race_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.constructor_choice_race_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                        shape = CutCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onShowConstructorChoiceChange(false)
                                onOpenGearConstructor(null)
                            }
                            .testTag("constructor_choice_weapon")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.constructor_choice_weapon_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.constructor_choice_weapon_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onShowConstructorChoiceChange(false) }) {
                    Text(stringResource(R.string.common_close))
                }
            }
        )
    }

    if (characterToDelete != null) {
        AlertDialog(
            onDismissRequest = { onCharacterToDeleteChange(null) },
            title = { Text(stringResource(R.string.roster_delete_title)) },
            text = { Text(stringResource(R.string.roster_delete_message, characterToDelete.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCharacter(characterToDelete.id)
                        onCharacterToDeleteChange(null)
                    }
                ) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { onCharacterToDeleteChange(null) }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
