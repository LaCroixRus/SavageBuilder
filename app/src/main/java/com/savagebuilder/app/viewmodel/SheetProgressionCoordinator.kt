package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.AdvanceRewardAction
import com.savagebuilder.app.model.SwadeAdvancementEngine
import com.savagebuilder.app.model.SwadeHandRules
import kotlinx.coroutines.launch

internal class SheetProgressionCoordinator(
    private val host: SheetCoordinatorHost,
    private val repository: CharacterRepository
) {
    fun renameCharacter(newName: String, onRenamed: () -> Unit = {}) {
        val trimmed = newName.trim().take(60)
        if (trimmed.isEmpty()) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_empty_name",
                    "Character name cannot be empty",
                    "Имя персонажа не может быть пустым"
                )
            )
            return
        }
        val current = host.currentCharacter
        if (trimmed == current.name) {
            onRenamed()
            return
        }
        val message = LocalizationCatalog.tr(
            "model_sheet_vm_msg_renamed",
            "Character renamed to \"%s\"",
            "Персонаж переименован в «%s»",
            args = arrayOf(trimmed)
        )
        host.persistUpdatedCharacter(
            updated = current.copy(name = trimmed),
            toastMessage = message
        )
        onRenamed()
    }

    fun updateCharacterIdentity(
        newName: String,
        newConcept: String,
        newBackground: String,
        onSaved: () -> Unit = {}
    ) {
        val trimmedName = newName.trim().take(60)
        if (trimmedName.isEmpty()) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_sheet_vm_err_empty_name",
                    "Character name cannot be empty",
                    "Имя персонажа не может быть пустым"
                )
            )
            return
        }
        val trimmedConcept = newConcept.trim().take(80)
        val trimmedBackground = newBackground.trim().take(1000)
        val current = host.currentCharacter
        if (
            trimmedName == current.name &&
            trimmedConcept == current.concept &&
            trimmedBackground == current.background
        ) {
            onSaved()
            return
        }
        val message = LocalizationCatalog.tr(
            "model_sheet_vm_msg_identity_updated",
            "Character details updated",
            "Данные персонажа обновлены"
        )
        host.persistUpdatedCharacter(
            updated = current.copy(
                name = trimmedName,
                concept = trimmedConcept,
                background = trimmedBackground
            ),
            toastMessage = message
        )
        onSaved()
    }

    fun updatePortrait(croppedJpeg: ByteArray, fullJpeg: ByteArray) {
        val charId = host.currentCharacter.id.ifBlank { host.fallbackCharacterId }
        host.scope.launch {
            repository.savePortraitBytes(charId, croppedJpeg, fullJpeg)
                .onSuccess { (croppedPath, fullPath) ->
                    val latest = host.currentCharacter.copy(
                        portraitCroppedPath = croppedPath,
                        portraitFullPath = fullPath,
                        portraitCroppedBase64 = null,
                        portraitFullBase64 = null
                    )
                    host.persistUpdatedCharacter(
                        latest,
                        LocalizationCatalog.tr(
                            "model_sheet_vm_msg_portrait_updated",
                            "Portrait updated",
                            "Портрет обновлён"
                        )
                    )
                }
                .onFailure { err ->
                    host.emitError(
                        err.localizedMessage
                            ?: LocalizationCatalog.tr(
                                "model_sheet_vm_err_portrait_save",
                                "Failed to save portrait",
                                "Не удалось сохранить портрет"
                            )
                    )
                }
        }
    }

    fun removePortrait() {
        val char = host.currentCharacter
        if (char.portraitCroppedPath == null && char.portraitFullPath == null &&
            char.portraitCroppedBase64 == null && char.portraitFullBase64 == null
        ) {
            return
        }
        val targetId = char.id.ifBlank { host.fallbackCharacterId }
        host.scope.launch {
            repository.deletePortraitFiles(targetId)
            val latest = host.currentCharacter.copy(
                portraitCroppedPath = null,
                portraitFullPath = null,
                portraitCroppedBase64 = null,
                portraitFullBase64 = null
            )
            host.persistUpdatedCharacter(
                latest,
                LocalizationCatalog.tr(
                    "model_sheet_vm_msg_portrait_removed",
                    "Portrait removed",
                    "Портрет удалён"
                )
            )
        }
    }

    fun deferNextAdvance() {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        val (updated, msg) = SwadeAdvancementEngine.deferNextAdvance(char, lang)
        host.persistUpdatedCharacter(updated, toastMessage = msg)
    }

    fun applyAdvanceReward(
        targetStepIndex: Int,
        action: AdvanceRewardAction,
        onApplied: () -> Unit = {}
    ) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        SwadeAdvancementEngine.applyAdvanceReward(char, targetStepIndex, action, lang)
            .onSuccess { (updated, msg) ->
                host.persistUpdatedCharacter(SwadeHandRules.sanitizeHandLoadout(updated), toastMessage = msg)
                onApplied()
            }
            .onFailure { err ->
                host.emitError(
                    err.localizedMessage
                        ?: LocalizationCatalog.tr(
                            key = "model_sheet_vm_err_adv_apply",
                            defaultEn = "Failed to apply advance",
                            legacyRu = "Не удалось применить продвижение",
                            lang = lang
                        )
                )
            }
    }

    fun cancelDeferredLatestAdvance(
        stepIndex: Int,
        onCancelled: () -> Unit = {}
    ) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        SwadeAdvancementEngine.cancelDeferredLatestAdvance(char, stepIndex, lang)
            .onSuccess { (updated, msg) ->
                host.persistUpdatedCharacter(updated, toastMessage = msg)
                onCancelled()
            }
            .onFailure { err ->
                host.emitError(
                    err.localizedMessage
                        ?: LocalizationCatalog.tr(
                            key = "model_sheet_vm_err_adv_cancel",
                            defaultEn = "Failed to cancel advance",
                            legacyRu = "Не удалось отменить продвижение",
                            lang = lang
                        )
                )
            }
    }

    fun revertLatestAdvance(onReverted: () -> Unit = {}) {
        val lang = AppLanguageHolder.current
        val char = host.currentCharacter
        SwadeAdvancementEngine.revertLatestAdvance(char, lang)
            .onSuccess { (updated, msg) ->
                host.persistUpdatedCharacter(SwadeHandRules.sanitizeHandLoadout(updated), toastMessage = msg)
                onReverted()
            }
            .onFailure { err ->
                host.emitError(
                    err.localizedMessage
                        ?: LocalizationCatalog.tr(
                            key = "model_sheet_vm_err_adv_revert",
                            defaultEn = "Failed to revert advance",
                            legacyRu = "Не удалось откатить продвижение",
                            lang = lang
                        )
                )
            }
    }
}
