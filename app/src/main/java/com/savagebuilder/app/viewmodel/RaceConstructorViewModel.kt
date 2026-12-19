package com.savagebuilder.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.CustomAbilityDraft
import com.savagebuilder.app.model.CustomRaceAbilitySpec
import com.savagebuilder.app.model.CustomTraitModuleBuilder
import com.savagebuilder.app.model.RaceAbilityParamType
import com.savagebuilder.app.model.RaceAbilitySelection
import com.savagebuilder.app.model.RaceAbilityTemplate
import com.savagebuilder.app.model.SwadeRaceConstructorCatalog
import com.savagebuilder.app.model.SwadeRaceConstructorEngine
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class RaceAbilityFilter {
    ALL,
    POSITIVE,
    NEGATIVE,
    SELECTED
}

sealed interface RaceConstructorDialog {
    data class ConfigureTemplate(
        val template: RaceAbilityTemplate,
        val editingSelection: RaceAbilitySelection? = null
    ) : RaceConstructorDialog

    data class CustomAbilityEditor(
        val editingSelection: RaceAbilitySelection? = null
    ) : RaceConstructorDialog
}

data class RaceConstructorUiState(
    val editingModuleId: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val raceName: String = "",
    val raceSummary: String = "",
    val selections: List<RaceAbilitySelection> = emptyList(),
    val searchQuery: String = "",
    val filter: RaceAbilityFilter = RaceAbilityFilter.ALL,
    val activeDialog: RaceConstructorDialog? = null,
    val showBalanceWarningDialog: Boolean = false
)

class RaceConstructorViewModel(
    private val moduleRepository: CustomModuleRepository,
    editingModuleId: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RaceConstructorUiState(
            editingModuleId = editingModuleId?.takeIf { it.isNotBlank() },
            isLoading = !editingModuleId.isNullOrBlank()
        )
    )
    val uiState: StateFlow<RaceConstructorUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    init {
        val idToLoad = editingModuleId?.takeIf { it.isNotBlank() }
        if (idToLoad != null) {
            loadExistingRace(idToLoad)
        }
    }

    private fun emitMessage(message: String, isError: Boolean = false) {
        _uiEvents.trySend(UiEvent.ShowMessage(message = message, isError = isError))
    }

    private fun loadExistingRace(moduleId: String) {
        viewModelScope.launch {
            val lang = AppLanguageHolder.current
            val pkg = moduleRepository.loadPackageForModule(moduleId)
            val draft = pkg?.let { SwadeRaceConstructorEngine.decompileAncestryModule(it) }
            if (draft != null) {
                _uiState.update {
                    it.copy(
                        editingModuleId = draft.moduleId ?: moduleId,
                        isLoading = false,
                        raceName = draft.raceName,
                        raceSummary = draft.raceSummary,
                        selections = draft.selections
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false) }
                emitMessage(
                    LocalizationCatalog.tr(
                        key = "model_race_ctor_err_load",
                        defaultEn = "Could not load custom race for editing",
                        legacyRu = "Не удалось загрузить расу для редактирования",
                        lang = lang
                    ),
                    isError = true
                )
            }
        }
    }

    fun updateRaceName(name: String) {
        _uiState.update { it.copy(raceName = name.take(60)) }
    }

    fun updateRaceSummary(summary: String) {
        _uiState.update { it.copy(raceSummary = summary.take(400)) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query.take(80)) }
    }

    fun setFilter(filter: RaceAbilityFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun onTemplateAction(template: RaceAbilityTemplate) {
        val lang = AppLanguageHolder.current
        if (template.paramType == RaceAbilityParamType.NONE) {
            val (allowed, reason) = SwadeRaceConstructorEngine.canAddSelection(
                selections = _uiState.value.selections,
                template = template,
                lang = lang
            )
            if (!allowed) {
                if (!reason.isNullOrBlank()) emitMessage(reason, isError = true)
                return
            }
            val newSelection = RaceAbilitySelection(templateId = template.id)
            _uiState.update { it.copy(selections = it.selections + newSelection) }
        } else {
            val (allowed, reason) = SwadeRaceConstructorEngine.canAddSelection(
                selections = _uiState.value.selections,
                template = template,
                lang = lang
            )
            if (!allowed) {
                if (!reason.isNullOrBlank()) emitMessage(reason, isError = true)
                return
            }
            _uiState.update {
                it.copy(activeDialog = RaceConstructorDialog.ConfigureTemplate(template = template))
            }
        }
    }

    fun openEditSelection(selection: RaceAbilitySelection) {
        if (selection.isCustom) {
            _uiState.update {
                it.copy(activeDialog = RaceConstructorDialog.CustomAbilityEditor(editingSelection = selection))
            }
            return
        }
        val tpl = SwadeRaceConstructorCatalog.templateById(selection.templateId) ?: return
        if (tpl.paramType == RaceAbilityParamType.NONE) return
        _uiState.update {
            it.copy(
                activeDialog = RaceConstructorDialog.ConfigureTemplate(
                    template = tpl,
                    editingSelection = selection
                )
            )
        }
    }

    fun openCustomAbilityCreator() {
        _uiState.update {
            it.copy(activeDialog = RaceConstructorDialog.CustomAbilityEditor(editingSelection = null))
        }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(activeDialog = null) }
    }

    fun confirmTemplateSelection(
        template: RaceAbilityTemplate,
        editingUid: String?,
        targetId: String?,
        tierKey: String?,
        focusText: String?
    ) {
        val lang = AppLanguageHolder.current
        val (allowed, reason) = SwadeRaceConstructorEngine.canAddSelection(
            selections = _uiState.value.selections,
            template = template,
            targetId = targetId,
            editingUid = editingUid,
            lang = lang
        )
        if (!allowed) {
            if (!reason.isNullOrBlank()) emitMessage(reason, isError = true)
            return
        }

        val updatedSelection = RaceAbilitySelection(
            uid = editingUid ?: UUID.randomUUID().toString(),
            templateId = template.id,
            targetId = targetId,
            tierKey = tierKey,
            focusText = focusText?.trim()?.takeIf { it.isNotBlank() }
        )

        _uiState.update { state ->
            val nextList = if (editingUid != null) {
                state.selections.map { if (it.uid == editingUid) updatedSelection else it }
            } else {
                state.selections + updatedSelection
            }
            state.copy(selections = nextList, activeDialog = null)
        }
    }

    fun confirmCustomAbility(
        editingUid: String?,
        spec: CustomRaceAbilitySpec
    ) {
        val cleanName = spec.name.trim().take(60)
        val lang = AppLanguageHolder.current
        if (cleanName.isBlank()) {
            emitMessage(
                LocalizationCatalog.tr(
                    key = "model_race_ctor_err_ability_name",
                    defaultEn = "Enter a name for the custom ability",
                    legacyRu = "Введите название особенности",
                    lang = lang
                ),
                isError = true
            )
            return
        }
        val cleanSpec = spec.copy(
            name = cleanName,
            description = spec.description.trim().take(300)
        )
        val newSel = RaceAbilitySelection(
            uid = editingUid ?: UUID.randomUUID().toString(),
            templateId = "custom:${cleanSpec.customId}",
            customSpec = cleanSpec
        )
        _uiState.update { state ->
            val nextList = if (editingUid != null) {
                state.selections.map { if (it.uid == editingUid) newSel else it }
            } else {
                state.selections + newSel
            }
            state.copy(selections = nextList, activeDialog = null)
        }
    }

    fun saveCustomAbilityModule(draft: CustomAbilityDraft) {
        val lang = AppLanguageHolder.current
        val cleanName = draft.name.trim().take(60)
        if (cleanName.isBlank()) {
            emitMessage(
                LocalizationCatalog.tr(
                    key = "model_race_ctor_err_ability_name",
                    defaultEn = "Enter a name for the custom ability",
                    legacyRu = "Введите название особенности",
                    lang = lang
                ),
                isError = true
            )
            return
        }
        _uiState.update { it.copy(activeDialog = null) }
        val pkg = CustomTraitModuleBuilder.buildAbilityPackage(
            draft.copy(
                name = cleanName,
                description = draft.description.trim().take(300)
            )
        )
        viewModelScope.launch {
            moduleRepository.saveConstructedTraitModule(
                existingModuleId = draft.moduleId,
                parsedPackage = pkg
            ).onSuccess { savedMeta ->
                emitMessage(
                    LocalizationCatalog.tr(
                        key = "model_race_ctor_msg_ability_saved",
                        defaultEn = "Racial ability “%1\$s” added to catalog with 3rd badge",
                        legacyRu = "Особенность «%1\$s» добавлена в каталог с бейджем 3rd",
                        lang = lang,
                        savedMeta.name
                    )
                )
            }.onFailure { err ->
                emitMessage(
                    err.localizedMessage ?: LocalizationCatalog.tr(
                        key = "model_race_ctor_err_save_ability",
                        defaultEn = "Failed to save custom ability",
                        legacyRu = "Не удалось сохранить особенность",
                        lang = lang
                    ),
                    isError = true
                )
            }
        }
    }

    fun removeSelection(uid: String) {
        _uiState.update { state ->
            state.copy(selections = state.selections.filterNot { it.uid == uid })
        }
    }

    fun removeLastOfTemplate(templateId: String) {
        _uiState.update { state ->
            val idx = state.selections.indexOfLast { it.templateId == templateId }
            if (idx < 0) state
            else {
                val mutable = state.selections.toMutableList()
                mutable.removeAt(idx)
                state.copy(selections = mutable)
            }
        }
    }

    fun requestSave(onSaved: () -> Unit) {
        val state = _uiState.value
        val lang = AppLanguageHolder.current
        if (state.raceName.trim().isBlank()) {
            emitMessage(
                LocalizationCatalog.tr(
                    key = "model_race_ctor_err_race_name",
                    defaultEn = "Enter a name for your race",
                    legacyRu = "Введите название расы",
                    lang = lang
                ),
                isError = true
            )
            return
        }
        if (state.selections.isEmpty()) {
            emitMessage(
                LocalizationCatalog.tr(
                    key = "model_race_ctor_err_no_abilities",
                    defaultEn = "Select at least one racial ability",
                    legacyRu = "Выберите хотя бы одну особенность расы",
                    lang = lang
                ),
                isError = true
            )
            return
        }
        val budget = SwadeRaceConstructorEngine.calculateBudget(state.selections)
        if (!budget.isBalanced) {
            _uiState.update { it.copy(showBalanceWarningDialog = true) }
            return
        }
        performSave(onSaved)
    }

    fun dismissBalanceWarning() {
        _uiState.update { it.copy(showBalanceWarningDialog = false) }
    }

    fun confirmSaveWithImbalance(onSaved: () -> Unit) {
        _uiState.update { it.copy(showBalanceWarningDialog = false) }
        performSave(onSaved)
    }

    private fun performSave(onSaved: () -> Unit) {
        val state = _uiState.value
        val lang = AppLanguageHolder.current
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val compiled = SwadeRaceConstructorEngine.compileAncestryModule(
                existingModuleId = state.editingModuleId,
                raceName = state.raceName,
                raceSummary = state.raceSummary,
                selections = state.selections
            )
            moduleRepository.saveConstructedRaceModule(
                existingModuleId = state.editingModuleId,
                parsedPackage = compiled
            ).onSuccess { savedMeta ->
                _uiState.update {
                    it.copy(
                        editingModuleId = savedMeta.id,
                        isSaving = false
                    )
                }
                emitMessage(
                    LocalizationCatalog.tr(
                        key = "model_race_ctor_msg_race_saved",
                        defaultEn = "Race \"%1\$s\" saved as a 3rd module",
                        legacyRu = "Раса «%1\$s» сохранена как модуль 3rd",
                        lang = lang,
                        savedMeta.name
                    )
                )
                onSaved()
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false) }
                emitMessage(
                    err.localizedMessage ?: LocalizationCatalog.tr(
                        key = "model_race_ctor_err_save_race",
                        defaultEn = "Failed to save race",
                        legacyRu = "Не удалось сохранить расу",
                        lang = lang
                    ),
                    isError = true
                )
            }
        }
    }
}
