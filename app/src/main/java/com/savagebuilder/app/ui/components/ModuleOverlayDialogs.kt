package com.savagebuilder.app.ui.components

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.model.CustomAbilityDraft
import com.savagebuilder.app.model.CustomEdgeDraft
import com.savagebuilder.app.model.CustomHindranceDraft
import com.savagebuilder.app.model.CustomModuleImportFormat
import com.savagebuilder.app.model.CustomModuleMetadata
import com.savagebuilder.app.model.CustomModuleParsePreview
import com.savagebuilder.app.model.CustomModuleParser
import com.savagebuilder.app.model.CustomSkillDraft
import com.savagebuilder.app.model.CustomTraitModuleBuilder
import com.savagebuilder.app.ui.theme.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun ModuleOverlayDialogs(
    lang: AppLanguage,
    context: Context,
    scope: CoroutineScope,
    moduleRepo: CustomModuleRepository,
    settingsRepo: AppSettingsRepository,
    showGuideDialog: Boolean,
    onDismissGuide: () -> Unit,
    pendingRawImport: Pair<String, String?>?,
    pendingPreview: CustomModuleParsePreview?,
    onUpdatePreview: (CustomModuleParsePreview?) -> Unit,
    onClearPendingImport: () -> Unit,
    moduleToEdit: CustomModuleMetadata?,
    onClearModuleToEdit: () -> Unit,
    editingAbilityDraft: CustomAbilityDraft?,
    onClearAbilityDraft: () -> Unit,
    editingEdgeDraft: CustomEdgeDraft?,
    onClearEdgeDraft: () -> Unit,
    editingHindranceDraft: CustomHindranceDraft?,
    onClearHindranceDraft: () -> Unit,
    editingSkillDraft: CustomSkillDraft?,
    onClearSkillDraft: () -> Unit,
    moduleToDelete: CustomModuleMetadata?,
    onClearModuleToDelete: () -> Unit,
    onMessage: (String) -> Unit,
    onInlineError: (String?) -> Unit
) {
    if (showGuideDialog) {
        ModuleGuideDialog(
            onMessage = onMessage,
            onSampleInstalled = { },
            onDismiss = onDismissGuide
        )
    }

    if (pendingRawImport != null && pendingPreview != null) {
        ModuleImportSetupDialog(
            preview = pendingPreview,
            onChangeCategory = { chosenCategory ->
                onUpdatePreview(
                    CustomModuleParser.parsePreview(
                        rawSource = pendingRawImport.first,
                        fileNameHint = pendingRawImport.second,
                        forcedCategory = chosenCategory,
                        lang = lang
                    )
                )
            },
            onConfirmInstall = { finalName, finalBadge, finalColor ->
                scope.launch {
                    val locPreview = pendingPreview.localizationPreview
                    if (pendingPreview.format == CustomModuleImportFormat.LOCALIZATION_PACKAGE && locPreview != null) {
                        moduleRepo.importLocalizationModule(
                            parsedLocalization = locPreview.localizationPackage,
                            name = finalName,
                            badgeText = finalBadge,
                            badgeColorHex = finalColor
                        ).onSuccess { savedMeta ->
                            onMessage(context.getString(R.string.modules_imported_msg, savedMeta.name))
                            onClearPendingImport()
                        }.onFailure { err ->
                            onInlineError(err.localizedMessage)
                            onClearPendingImport()
                        }
                    } else {
                        val pkg = pendingPreview.pkg ?: return@launch
                        moduleRepo.importModule(
                            parsedPackage = pkg,
                            name = finalName,
                            badgeText = finalBadge,
                            badgeColorHex = finalColor
                        ).onSuccess { savedMeta ->
                            onMessage(context.getString(R.string.modules_imported_msg, savedMeta.name))
                            onClearPendingImport()
                        }.onFailure { err ->
                            onInlineError(err.localizedMessage)
                            onClearPendingImport()
                        }
                    }
                }
            },
            onDismiss = onClearPendingImport
        )
    }

    if (moduleToEdit != null) {
        ModuleMetadataEditDialog(
            module = moduleToEdit,
            onConfirmSave = { newName, newBadge, newColor ->
                scope.launch {
                    moduleRepo.updateModuleMetadata(
                        moduleId = moduleToEdit.id,
                        name = newName,
                        badgeText = newBadge,
                        badgeColorHex = newColor
                    ).onSuccess { updated ->
                        onMessage(context.getString(R.string.modules_updated_msg, updated.name))
                        onClearModuleToEdit()
                    }
                }
            },
            onDismiss = onClearModuleToEdit
        )
    }

    if (editingAbilityDraft != null) {
        CustomAbilityModuleEditorDialog(
            initialDraft = editingAbilityDraft,
            onConfirm = { updatedDraft ->
                onClearAbilityDraft()
                val pkg = CustomTraitModuleBuilder.buildAbilityPackage(updatedDraft)
                scope.launch {
                    moduleRepo.saveConstructedTraitModule(
                        existingModuleId = updatedDraft.moduleId,
                        parsedPackage = pkg
                    ).onSuccess { savedMeta ->
                        onMessage(context.getString(R.string.modules_updated_msg, savedMeta.name))
                    }
                }
            },
            onDismiss = onClearAbilityDraft
        )
    }

    if (editingEdgeDraft != null) {
        CustomEdgeEditorDialog(
            initialDraft = editingEdgeDraft,
            onConfirm = { updatedDraft ->
                onClearEdgeDraft()
                val pkg = CustomTraitModuleBuilder.buildEdgePackage(updatedDraft)
                scope.launch {
                    moduleRepo.saveConstructedTraitModule(
                        existingModuleId = updatedDraft.moduleId,
                        parsedPackage = pkg
                    ).onSuccess { savedMeta ->
                        onMessage(context.getString(R.string.modules_updated_msg, savedMeta.name))
                    }
                }
            },
            onDismiss = onClearEdgeDraft
        )
    }

    if (editingHindranceDraft != null) {
        CustomHindranceEditorDialog(
            initialDraft = editingHindranceDraft,
            onConfirm = { updatedDraft ->
                onClearHindranceDraft()
                val pkg = CustomTraitModuleBuilder.buildHindrancePackage(updatedDraft)
                scope.launch {
                    moduleRepo.saveConstructedTraitModule(
                        existingModuleId = updatedDraft.moduleId,
                        parsedPackage = pkg
                    ).onSuccess { savedMeta ->
                        onMessage(context.getString(R.string.modules_updated_msg, savedMeta.name))
                    }
                }
            },
            onDismiss = onClearHindranceDraft
        )
    }

    if (editingSkillDraft != null) {
        CustomSkillEditorDialog(
            initialDraft = editingSkillDraft,
            onConfirm = { updatedDraft ->
                onClearSkillDraft()
                val pkg = CustomTraitModuleBuilder.buildSkillPackage(updatedDraft)
                scope.launch {
                    moduleRepo.saveConstructedTraitModule(
                        existingModuleId = updatedDraft.moduleId,
                        parsedPackage = pkg
                    ).onSuccess { savedMeta ->
                        onMessage(context.getString(R.string.modules_updated_msg, savedMeta.name))
                    }
                }
            },
            onDismiss = onClearSkillDraft
        )
    }

    if (moduleToDelete != null) {
        AlertDialog(
            onDismissRequest = onClearModuleToDelete,
            title = { Text(stringResource(R.string.modules_delete_title)) },
            text = { Text(stringResource(R.string.modules_delete_message, moduleToDelete.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            moduleRepo.deleteModule(moduleToDelete.id)
                                .onSuccess {
                                    onMessage(context.getString(R.string.modules_deleted_msg, moduleToDelete.name))
                                    if (settingsRepo.syncAvailableLanguageOrFallback() != null) {
                                        onMessage(context.getString(R.string.modules_loc_reset_to_en_msg))
                                    }
                                }
                                .onFailure { err ->
                                    onInlineError(err.localizedMessage ?: context.getString(R.string.roster_error_read_file))
                                }
                            onClearModuleToDelete()
                        }
                    },
                    modifier = Modifier.testTag("module_delete_confirm_button")
                ) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = onClearModuleToDelete) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
