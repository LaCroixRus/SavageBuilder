package com.savagebuilder.app.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savagebuilder.app.data.CharacterImportResult
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.AncestryConflictChoice
import com.savagebuilder.app.model.AncestryImportResolution
import com.savagebuilder.app.model.AncestrySnapshot
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.CharacterImportResolution
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomModuleMetadata
import com.savagebuilder.app.model.MissingEmbeddedBundle
import com.savagebuilder.app.model.TraitConflictItem
import com.savagebuilder.app.model.TraitSnapshotCategory
import com.savagebuilder.app.model.FolderTreeHelper
import com.savagebuilder.app.model.MAX_FOLDER_DEPTH
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface RosterFolderFilter {
    data object All : RosterFolderFilter
    data class Folder(val folderId: String) : RosterFolderFilter
}

data class FolderSearchHit(
    val folder: CharacterFolder,
    val pathLabel: String,
    val subtreeCount: Int
)

data class RosterUiContent(
    val filter: RosterFolderFilter,
    val allCharacters: List<SwadeCharacter>,
    val visibleCharacters: List<SwadeCharacter>,
    val allFolders: List<CharacterFolder>,
    val foldersById: Map<String, CharacterFolder>,
    val breadcrumbs: List<CharacterFolder>,
    val currentFolder: CharacterFolder?,
    val currentDepth: Int,
    val canCreateSubfolder: Boolean,
    val subtreeCharacterCounts: Map<String, Int>,
    val totalCharacterCount: Int,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val matchingSearchFolders: List<FolderSearchHit> = emptyList()
) {
    val activeCreateFolderId: String?
        get() = (filter as? RosterFolderFilter.Folder)?.folderId
}

class RosterViewModel(
    private val repository: CharacterRepository
) : ViewModel() {

    private val _folderFilter = MutableStateFlow<RosterFolderFilter>(RosterFolderFilter.All)
    private val _isSearchActive = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")

    val rosterState: StateFlow<UiState<RosterUiContent>> =
        combine(
            combine(SwadeCatalog.isLoaded, repository.isLoaded) { catalogReady, repoReady ->
                catalogReady && repoReady
            },
            repository.observeCharacters(),
            repository.observeFolders(),
            _folderFilter,
            combine(_isSearchActive, _searchQuery) { active, query -> active to query }
        ) { isReady, characters, folders, rawFilter, (isSearchActive, searchQuery) ->
            if (!isReady) {
                return@combine UiState.Loading
            }
            val byId = folders.associateBy { it.id }
            val resolvedFilter = when (rawFilter) {
                is RosterFolderFilter.Folder -> {
                    if (rawFilter.folderId in byId) rawFilter else RosterFolderFilter.All
                }
                RosterFolderFilter.All -> RosterFolderFilter.All
            }

            val currentFolder = (resolvedFilter as? RosterFolderFilter.Folder)?.let { byId[it.folderId] }
            val breadcrumbs = if (currentFolder != null) {
                FolderTreeHelper.breadcrumbs(currentFolder.id, byId)
            } else {
                emptyList()
            }
            val currentDepth = breadcrumbs.size
            val subtreeCounts = FolderTreeHelper.subtreeCharacterCounts(folders, characters)
            val trimmedQuery = searchQuery.trim()

            val matchingFolders = if (trimmedQuery.isNotEmpty()) {
                FolderTreeHelper.flattenTree(folders)
                    .filter { it.folder.name.contains(trimmedQuery, ignoreCase = true) }
                    .map { node ->
                        val path = FolderTreeHelper.breadcrumbs(node.folder.id, byId)
                            .joinToString(" › ") { it.name }
                            .ifBlank { node.folder.name }
                        FolderSearchHit(
                            folder = node.folder,
                            pathLabel = path,
                            subtreeCount = subtreeCounts[node.folder.id] ?: 0
                        )
                    }
            } else {
                emptyList()
            }

            val visibleCharacters = if (trimmedQuery.isNotEmpty()) {
                characters.filter { it.name.contains(trimmedQuery, ignoreCase = true) }
            } else {
                when (resolvedFilter) {
                    RosterFolderFilter.All -> characters
                    is RosterFolderFilter.Folder -> characters.filter { it.folderId == resolvedFilter.folderId }
                }
            }

            UiState.Success(
                RosterUiContent(
                    filter = resolvedFilter,
                    allCharacters = characters,
                    visibleCharacters = visibleCharacters,
                    allFolders = folders,
                    foldersById = byId,
                    breadcrumbs = breadcrumbs,
                    currentFolder = currentFolder,
                    currentDepth = currentDepth,
                    canCreateSubfolder = currentFolder == null || currentDepth < MAX_FOLDER_DEPTH,
                    subtreeCharacterCounts = subtreeCounts,
                    totalCharacterCount = characters.size,
                    isSearchActive = isSearchActive,
                    searchQuery = searchQuery,
                    matchingSearchFolders = matchingFolders
                )
            ) as UiState<RosterUiContent>
        }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing local characters/folders", error)
                emit(
                    UiState.Error(
                        error.localizedMessage
                            ?: LocalizationCatalog.tr("model_roster_err_load", "Failed to load characters", "Не удалось загрузить персонажей")
                    )
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    fun selectAll() {
        _folderFilter.value = RosterFolderFilter.All
    }

    fun selectFolder(folderId: String) {
        _folderFilter.value = RosterFolderFilter.Folder(folderId)
    }

    fun openSearch() {
        _isSearchActive.value = true
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query.take(60)
    }

    fun closeSearch() {
        _isSearchActive.value = false
        _searchQuery.value = ""
    }

    fun selectFolderFromSearch(folderId: String) {
        _folderFilter.value = RosterFolderFilter.Folder(folderId)
        _isSearchActive.value = false
        _searchQuery.value = ""
    }

    fun navigateUp(): Boolean {
        if (_isSearchActive.value) {
            closeSearch()
            return true
        }
        val successState = (rosterState.value as? UiState.Success)?.data
        val current = successState?.filter ?: _folderFilter.value
        return when (current) {
            is RosterFolderFilter.Folder -> {
                val folder = successState?.foldersById?.get(current.folderId)
                val parentId = folder?.parentId
                _folderFilter.value = if (parentId != null) {
                    RosterFolderFilter.Folder(parentId)
                } else {
                    RosterFolderFilter.All
                }
                true
            }
            RosterFolderFilter.All -> {
                if (_folderFilter.value != RosterFolderFilter.All) {
                    _folderFilter.value = RosterFolderFilter.All
                }
                false
            }
        }
    }

    fun activeCreateFolderId(): String? =
        (rosterState.value as? UiState.Success)?.data?.activeCreateFolderId
            ?: (_folderFilter.value as? RosterFolderFilter.Folder)?.folderId

    fun createFolder(
        name: String,
        parentId: String?,
        colorKey: String,
        iconKey: String,
        openCreated: Boolean = false,
        onCreated: (CharacterFolder) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createFolder(
                name = name,
                parentId = parentId,
                colorKey = colorKey,
                iconKey = iconKey
            )
                .onSuccess { created ->
                    if (openCreated) {
                        _folderFilter.value = RosterFolderFilter.Folder(created.id)
                    }
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            LocalizationCatalog.tr(
                                key = "model_vm_folder_created",
                                defaultEn = "Folder \"%1\$s\" created",
                                legacyRu = "Папка «%1\$s» создана",
                                args = arrayOf(created.name)
                            )
                        )
                    )
                    onCreated(created)
                }
                .onFailure { err ->
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            message = err.localizedMessage
                                ?: LocalizationCatalog.tr("model_vm_err_create_folder", "Failed to create folder", "Не удалось создать папку"),
                            isError = true
                        )
                    )
                }
        }
    }

    fun updateFolder(
        folderId: String,
        name: String,
        parentId: String?,
        colorKey: String,
        iconKey: String
    ) {
        viewModelScope.launch {
            repository.updateFolder(
                folderId = folderId,
                name = name,
                parentId = parentId,
                colorKey = colorKey,
                iconKey = iconKey
            )
                .onSuccess { updated ->
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            LocalizationCatalog.tr(
                                key = "model_vm_folder_updated",
                                defaultEn = "Folder \"%1\$s\" updated",
                                legacyRu = "Папка «%1\$s» обновлена",
                                args = arrayOf(updated.name)
                            )
                        )
                    )
                }
                .onFailure { err ->
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            message = err.localizedMessage
                                ?: LocalizationCatalog.tr("model_vm_err_update_folder", "Failed to update folder", "Не удалось обновить папку"),
                            isError = true
                        )
                    )
                }
        }
    }

    fun deleteFolderMovingContents(
        folderId: String,
        targetFolderId: String?
    ) {
        viewModelScope.launch {
            val currentContent = (rosterState.value as? UiState.Success)?.data
            val parentFallback = currentContent?.foldersById?.get(folderId)?.parentId
            repository.deleteFolderMovingContents(folderId, targetFolderId)
                .onSuccess {
                    val active = _folderFilter.value
                    if (active is RosterFolderFilter.Folder && active.folderId == folderId) {
                        _folderFilter.value = when {
                            targetFolderId != null -> RosterFolderFilter.Folder(targetFolderId)
                            parentFallback != null -> RosterFolderFilter.Folder(parentFallback)
                            else -> RosterFolderFilter.All
                        }
                    }
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            LocalizationCatalog.tr(
                                key = "model_vm_folder_deleted_moved",
                                defaultEn = "Folder deleted and heroes moved",
                                legacyRu = "Папка удалена, герои перенесены"
                            )
                        )
                    )
                }
                .onFailure { err ->
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            message = err.localizedMessage
                                ?: LocalizationCatalog.tr("model_vm_err_delete_folder", "Failed to delete folder", "Не удалось удалить папку"),
                            isError = true
                        )
                    )
                }
        }
    }

    fun deleteFolderWithCharacters(folderId: String) {
        viewModelScope.launch {
            val currentContent = (rosterState.value as? UiState.Success)?.data
            val parentFallback = currentContent?.foldersById?.get(folderId)?.parentId
            repository.deleteFolderWithCharacters(folderId)
                .onSuccess {
                    val active = _folderFilter.value
                    if (active is RosterFolderFilter.Folder && active.folderId == folderId) {
                        _folderFilter.value = if (parentFallback != null) {
                            RosterFolderFilter.Folder(parentFallback)
                        } else {
                            RosterFolderFilter.All
                        }
                    }
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            LocalizationCatalog.tr(
                                key = "model_vm_folder_deleted_all",
                                defaultEn = "Folder and its heroes deleted",
                                legacyRu = "Папка и её персонажи удалены"
                            )
                        )
                    )
                }
                .onFailure { err ->
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            message = err.localizedMessage
                                ?: LocalizationCatalog.tr("model_vm_err_delete_folder", "Failed to delete folder", "Не удалось удалить папку"),
                            isError = true
                        )
                    )
                }
        }
    }

    fun moveCharacterToFolder(character: SwadeCharacter, targetFolderId: String?) {
        viewModelScope.launch {
            val noFolderLabel = LocalizationCatalog.tr("model_vm_no_folder", "No Folder", "Без папки")
            val folderName = if (targetFolderId == null) {
                noFolderLabel
            } else {
                (rosterState.value as? UiState.Success)?.data?.foldersById?.get(targetFolderId)?.name ?: noFolderLabel
            }
            repository.moveCharacterToFolder(character.id, targetFolderId)
                .onSuccess {
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            LocalizationCatalog.tr(
                                key = "model_vm_char_moved_folder",
                                defaultEn = "Moved \"%1\$s\" to \"%2\$s\"",
                                legacyRu = "Персонаж «%1\$s» перемещён в «%2\$s»",
                                args = arrayOf(character.name, folderName)
                            )
                        )
                    )
                }
                .onFailure { err ->
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            message = err.localizedMessage
                                ?: LocalizationCatalog.tr("model_vm_err_move_char", "Failed to move character", "Не удалось переместить персонажа"),
                            isError = true
                        )
                    )
                }
        }
    }

    fun deleteCharacter(characterId: String) {
        viewModelScope.launch {
            repository.deleteCharacter(characterId)
                .onFailure { err ->
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            message = err.localizedMessage
                                ?: LocalizationCatalog.tr("model_vm_err_delete_char", "Error deleting character", "Ошибка удаления персонажа"),
                            isError = true
                        )
                    )
                }
        }
    }

    fun duplicateCharacter(character: SwadeCharacter) {
        viewModelScope.launch {
            val suffix = LocalizationCatalog.tr("model_vm_copy_suffix", " (copy)", " (копия)")
            val copy = character.copy(
                id = "",
                name = "${character.name}$suffix".take(60),
                createdAt = null,
                updatedAt = null
            )
            repository.createCharacter(copy)
                .onSuccess {
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            LocalizationCatalog.tr(
                                key = "model_vm_copy_created",
                                defaultEn = "Created copy \"%1\$s\"",
                                legacyRu = "Создана копия «%1\$s»",
                                args = arrayOf(copy.name)
                            )
                        )
                    )
                }
                .onFailure { err ->
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            message = err.localizedMessage
                                ?: LocalizationCatalog.tr("model_vm_err_copy_char", "Error copying character", "Ошибка копирования персонажа"),
                            isError = true
                        )
                    )
                }
        }
    }

    fun parseImportPreview(rawJson: String): Result<SwadeCharacter> {
        return CharacterJsonSerializer.fromJson(rawJson)
    }

    suspend fun parseImportPreviewAsync(rawJson: String): Result<CharacterImportResult> =
        withContext(Dispatchers.Default) {
            CharacterJsonSerializer.fromJsonWithWarnings(rawJson)
        }

    fun importCharacterJson(
        rawJson: String,
        targetFolderId: String? = activeCreateFolderId(),
        overrideAncestryId: String? = null,
        clearAncestrySnapshot: Boolean = false,
        useEmbeddedAncestrySnapshot: Boolean? = null,
        skillIdRemap: Map<String, String> = emptyMap(),
        hindranceIdRemap: Map<String, String> = emptyMap(),
        edgeIdRemap: Map<String, String> = emptyMap(),
        powerIdRemap: Map<String, String> = emptyMap(),
        gearIdRemap: Map<String, String> = emptyMap(),
        ancestryIdRemap: Map<String, String> = emptyMap(),
        clearAncestrySnapshotIds: Set<String> = emptySet(),
        useEmbeddedAncestryIds: Set<String> = emptySet(),
        clearTraitSnapshotIds: Set<String> = emptySet(),
        useEmbeddedTraitIds: Set<String> = emptySet()
    ) {
        viewModelScope.launch {
            importCharacterJsonSuspend(
                rawJson = rawJson,
                targetFolderId = targetFolderId,
                overrideAncestryId = overrideAncestryId,
                clearAncestrySnapshot = clearAncestrySnapshot,
                useEmbeddedAncestrySnapshot = useEmbeddedAncestrySnapshot,
                skillIdRemap = skillIdRemap,
                hindranceIdRemap = hindranceIdRemap,
                edgeIdRemap = edgeIdRemap,
                powerIdRemap = powerIdRemap,
                gearIdRemap = gearIdRemap,
                ancestryIdRemap = ancestryIdRemap,
                clearAncestrySnapshotIds = clearAncestrySnapshotIds,
                useEmbeddedAncestryIds = useEmbeddedAncestryIds,
                clearTraitSnapshotIds = clearTraitSnapshotIds,
                useEmbeddedTraitIds = useEmbeddedTraitIds
            )
        }
    }

    private suspend fun importCharacterJsonSuspend(
        rawJson: String,
        targetFolderId: String?,
        overrideAncestryId: String? = null,
        clearAncestrySnapshot: Boolean = false,
        useEmbeddedAncestrySnapshot: Boolean? = null,
        skillIdRemap: Map<String, String> = emptyMap(),
        hindranceIdRemap: Map<String, String> = emptyMap(),
        edgeIdRemap: Map<String, String> = emptyMap(),
        powerIdRemap: Map<String, String> = emptyMap(),
        gearIdRemap: Map<String, String> = emptyMap(),
        ancestryIdRemap: Map<String, String> = emptyMap(),
        clearAncestrySnapshotIds: Set<String> = emptySet(),
        useEmbeddedAncestryIds: Set<String> = emptySet(),
        clearTraitSnapshotIds: Set<String> = emptySet(),
        useEmbeddedTraitIds: Set<String> = emptySet(),
        emitFailureEvent: Boolean = true
    ): Result<CharacterImportResult> {
        val importResult = repository.importFromJsonWithWarnings(
            rawJson = rawJson,
            targetFolderId = targetFolderId,
            overrideAncestryId = overrideAncestryId,
            clearAncestrySnapshot = clearAncestrySnapshot,
            useEmbeddedAncestrySnapshot = useEmbeddedAncestrySnapshot,
            skillIdRemap = skillIdRemap,
            hindranceIdRemap = hindranceIdRemap,
            edgeIdRemap = edgeIdRemap,
            powerIdRemap = powerIdRemap,
            gearIdRemap = gearIdRemap,
            ancestryIdRemap = ancestryIdRemap,
            clearAncestrySnapshotIds = clearAncestrySnapshotIds,
            useEmbeddedAncestryIds = useEmbeddedAncestryIds,
            clearTraitSnapshotIds = clearTraitSnapshotIds,
            useEmbeddedTraitIds = useEmbeddedTraitIds
        )
        importResult
            .onSuccess { result ->
                val baseMessage = LocalizationCatalog.tr(
                    key = "model_vm_char_imported",
                    defaultEn = "Imported hero \"%1\$s\"",
                    legacyRu = "Персонаж «%1\$s» импортирован",
                    args = arrayOf(result.character.name)
                )
                val notes = buildList {
                    addAll(result.warnings)
                    val missingTotal = result.importResolution.missingEmbeddedCount
                    if (missingTotal > 1) {
                        add(
                            LocalizationCatalog.tr(
                                key = "trait_embedded_imported_count_hint",
                                defaultEn = "%1\$d embedded custom item(s) preserved (read-only). Open the character sheet to save them as a module.",
                                legacyRu = "Сохранено встроенных пользовательских элементов: %1\$d (только чтение). Откройте лист персонажа, чтобы сохранить их как модуль.",
                                args = arrayOf(missingTotal)
                            )
                        )
                    } else {
                        val missingSnap = result.ancestryResolution as? AncestryImportResolution.MissingWithSnapshot
                        if (missingSnap != null) {
                            add(
                                LocalizationCatalog.tr(
                                    key = "ancestry_embedded_imported_hint",
                                    defaultEn = "Embedded ancestry \"%1\$s\" preserved (read-only). Open the ancestry card to save it as a module.",
                                    legacyRu = "Встроенная раса «%1\$s» сохранена (только чтение). Откройте карточку расы, чтобы сохранить её как модуль.",
                                    args = arrayOf(missingSnap.snapshot.ancestry.name())
                                )
                            )
                        } else if (missingTotal == 1) {
                            add(
                                LocalizationCatalog.tr(
                                    key = "trait_embedded_imported_count_hint",
                                    defaultEn = "%1\$d embedded custom item(s) preserved (read-only). Open the character sheet to save them as a module.",
                                    legacyRu = "Сохранено встроенных пользовательских элементов: %1\$d (только чтение). Откройте лист персонажа, чтобы сохранить их как модуль.",
                                    args = arrayOf(1)
                                )
                            )
                        }
                    }
                }
                val fullMessage = if (notes.isEmpty()) baseMessage else "$baseMessage\n${notes.joinToString("\n")}"
                _uiEvents.trySend(UiEvent.ShowMessage(fullMessage))
            }
            .onFailure { err ->
                if (emitFailureEvent) {
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            message = err.localizedMessage
                                ?: LocalizationCatalog.tr("model_vm_err_import_json", "Failed to import JSON file", "Не удалось импортировать JSON-файл"),
                            isError = true
                        )
                    )
                }
            }
        return importResult
    }



    fun resolveUnifiedConflictsAndImport(
        rawJson: String,
        targetFolderId: String?,
        conflicts: List<TraitConflictItem>,
        choices: Map<String, AncestryConflictChoice>,
        moduleRepository: CustomModuleRepository
    ) {
        val clearAncestryIds = mutableSetOf<String>()
        val useEmbeddedAncestryIds = mutableSetOf<String>()
        val clearTraitIds = mutableSetOf<String>()
        val useEmbeddedTraitIds = mutableSetOf<String>()

        var bundleAncestry: AncestrySnapshot? = null
        val bundleSkills = mutableListOf<com.savagebuilder.app.model.TraitSnapshotEntry<com.savagebuilder.app.model.SwadeSkillDef>>()
        val bundleHindrances = mutableListOf<com.savagebuilder.app.model.TraitSnapshotEntry<com.savagebuilder.app.model.SwadeHindranceDef>>()
        val bundleEdges = mutableListOf<com.savagebuilder.app.model.TraitSnapshotEntry<com.savagebuilder.app.model.SwadeEdgeDef>>()
        val bundlePowers = mutableListOf<com.savagebuilder.app.model.TraitSnapshotEntry<com.savagebuilder.app.model.SwadePowerDef>>()
        val bundleGear = mutableListOf<com.savagebuilder.app.model.TraitSnapshotEntry<com.savagebuilder.app.model.SwadeGearDef>>()

        conflicts.forEach { item ->
            val choice = choices[item.key] ?: AncestryConflictChoice.USE_SNAPSHOT
            when (item.category) {
                TraitSnapshotCategory.ANCESTRY -> when (choice) {
                    AncestryConflictChoice.KEEP_LOCAL -> clearAncestryIds += item.itemId
                    AncestryConflictChoice.USE_SNAPSHOT -> useEmbeddedAncestryIds += item.itemId
                    AncestryConflictChoice.SAVE_AS_NEW_MODULE -> {
                        if (bundleAncestry == null) {
                            bundleAncestry = item.ancestryConflict?.snapshot
                        }
                    }
                }
                TraitSnapshotCategory.SKILL -> when (choice) {
                    AncestryConflictChoice.KEEP_LOCAL -> clearTraitIds += item.itemId
                    AncestryConflictChoice.USE_SNAPSHOT -> useEmbeddedTraitIds += item.itemId
                    AncestryConflictChoice.SAVE_AS_NEW_MODULE -> item.skillSnapshot?.let(bundleSkills::add)
                }
                TraitSnapshotCategory.HINDRANCE -> when (choice) {
                    AncestryConflictChoice.KEEP_LOCAL -> clearTraitIds += item.itemId
                    AncestryConflictChoice.USE_SNAPSHOT -> useEmbeddedTraitIds += item.itemId
                    AncestryConflictChoice.SAVE_AS_NEW_MODULE -> item.hindranceSnapshot?.let(bundleHindrances::add)
                }
                TraitSnapshotCategory.EDGE -> when (choice) {
                    AncestryConflictChoice.KEEP_LOCAL -> clearTraitIds += item.itemId
                    AncestryConflictChoice.USE_SNAPSHOT -> useEmbeddedTraitIds += item.itemId
                    AncestryConflictChoice.SAVE_AS_NEW_MODULE -> item.edgeSnapshot?.let(bundleEdges::add)
                }
                TraitSnapshotCategory.POWER -> when (choice) {
                    AncestryConflictChoice.KEEP_LOCAL -> clearTraitIds += item.itemId
                    AncestryConflictChoice.USE_SNAPSHOT -> useEmbeddedTraitIds += item.itemId
                    AncestryConflictChoice.SAVE_AS_NEW_MODULE -> item.powerSnapshot?.let(bundlePowers::add)
                }
                TraitSnapshotCategory.GEAR -> when (choice) {
                    AncestryConflictChoice.KEEP_LOCAL -> clearTraitIds += item.itemId
                    AncestryConflictChoice.USE_SNAPSHOT -> useEmbeddedTraitIds += item.itemId
                    AncestryConflictChoice.SAVE_AS_NEW_MODULE -> item.gearSnapshot?.let(bundleGear::add)
                }
            }
        }

        val bundle = MissingEmbeddedBundle(
            ancestry = bundleAncestry,
            skills = bundleSkills,
            hindrances = bundleHindrances,
            edges = bundleEdges,
            powers = bundlePowers,
            gear = bundleGear
        )
        if (bundle.isEmpty) {
            importCharacterJson(
                rawJson = rawJson,
                targetFolderId = targetFolderId,
                clearAncestrySnapshotIds = clearAncestryIds,
                useEmbeddedAncestryIds = useEmbeddedAncestryIds,
                clearTraitSnapshotIds = clearTraitIds,
                useEmbeddedTraitIds = useEmbeddedTraitIds
            )
            return
        }

        viewModelScope.launch {
            val defaultModuleLabel = LocalizationCatalog.tr(
                key = "trait_default_module_name",
                defaultEn = "Custom Module",
                legacyRu = "Пользовательский модуль"
            )
            val baseName = bundle.ancestry?.ancestry?.name()
                ?.ifBlank { bundle.ancestry.ancestry.id.substringAfter(':') }
                ?: bundle.edges.firstOrNull()?.item?.name()
                ?: bundle.hindrances.firstOrNull()?.item?.name()
                ?: bundle.skills.firstOrNull()?.item?.name()
                ?: bundle.powers.firstOrNull()?.item?.name()
                ?: bundle.gear.firstOrNull()?.item?.name()
                ?: defaultModuleLabel
            val importedSuffix = LocalizationCatalog.tr(
                key = "module_imported_suffix",
                defaultEn = "Imported",
                legacyRu = "Импорт"
            )
            val moduleName = "$baseName ($importedSuffix)"
            val badgeText = CustomBadgeColors.sanitizeBadgeText(
                (bundle.ancestry?.sourceBadgeText
                    ?: bundle.edges.firstOrNull()?.sourceBadgeText
                    ?: bundle.hindrances.firstOrNull()?.sourceBadgeText
                    ?: bundle.skills.firstOrNull()?.sourceBadgeText
                    ?: bundle.powers.firstOrNull()?.sourceBadgeText
                    ?: bundle.gear.firstOrNull()?.sourceBadgeText).orEmpty()
                    .ifBlank { CustomModuleMetadata.suggestBadgeFromName(baseName) }
            )
            val colorHex = CustomBadgeColors.resolveBadgeColorHex(
                badgeText = badgeText,
                rawColorHex = (bundle.ancestry?.sourceBadgeColorHex
                    ?: bundle.edges.firstOrNull()?.sourceBadgeColorHex
                    ?: bundle.hindrances.firstOrNull()?.sourceBadgeColorHex
                    ?: bundle.skills.firstOrNull()?.sourceBadgeColorHex
                    ?: bundle.powers.firstOrNull()?.sourceBadgeColorHex
                    ?: bundle.gear.firstOrNull()?.sourceBadgeColorHex).orEmpty()
            )

            moduleRepository.saveExtractedBundleModule(
                bundle = bundle,
                name = moduleName,
                badgeText = badgeText,
                badgeColorHex = colorHex,
                forceNewIds = true
            ).onSuccess { saved ->
                val importOutcome = importCharacterJsonSuspend(
                    rawJson = rawJson,
                    targetFolderId = targetFolderId,
                    ancestryIdRemap = saved.ancestryIdMap,
                    clearAncestrySnapshotIds = clearAncestryIds + saved.ancestryIdMap.keys,
                    useEmbeddedAncestryIds = useEmbeddedAncestryIds - saved.ancestryIdMap.keys,
                    skillIdRemap = saved.skillIdMap,
                    hindranceIdRemap = saved.hindranceIdMap,
                    edgeIdRemap = saved.edgeIdMap,
                    powerIdRemap = saved.powerIdMap,
                    gearIdRemap = saved.gearIdMap,
                    clearTraitSnapshotIds = clearTraitIds,
                    useEmbeddedTraitIds = useEmbeddedTraitIds
                )
                if (importOutcome.isFailure) {
                    // Roll back the newly created module so a failed import does not leave an orphan.
                    moduleRepository.deleteModule(saved.metadata.id)
                } else {
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            LocalizationCatalog.tr(
                                key = "module_save_success",
                                defaultEn = "Saved module \"%1\$s\"",
                                legacyRu = "Модуль «%1\$s» сохранён",
                                args = arrayOf(saved.metadata.name)
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _uiEvents.trySend(
                    UiEvent.ShowMessage(
                        message = err.localizedMessage
                            ?: LocalizationCatalog.tr(
                                key = "ancestry_save_module_error",
                                defaultEn = "Failed to save custom module",
                                legacyRu = "Не удалось сохранить пользовательский модуль"
                            ),
                        isError = true
                    )
                )
            }
        }
    }

    fun exportCharacterJson(character: SwadeCharacter): String {
        return repository.exportToJson(character)
    }

    suspend fun prepareShareJsonFile(character: SwadeCharacter): Result<File> {
        return repository.prepareShareFile(character)
    }

    private companion object {
        const val TAG = "RosterVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
