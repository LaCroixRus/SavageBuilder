package com.savagebuilder.app.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.FolderTreeHelper
import com.savagebuilder.app.model.MAX_FOLDER_DEPTH
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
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

    fun importCharacterJson(
        rawJson: String,
        targetFolderId: String? = activeCreateFolderId()
    ) {
        viewModelScope.launch {
            repository.importFromJsonWithWarnings(rawJson, targetFolderId = targetFolderId)
                .onSuccess { result ->
                    val baseMessage = LocalizationCatalog.tr(
                        key = "model_vm_char_imported",
                        defaultEn = "Imported hero \"%1\$s\"",
                        legacyRu = "Персонаж «%1\$s» импортирован",
                        args = arrayOf(result.character.name)
                    )
                    val fullMessage = if (result.warnings.isEmpty()) {
                        baseMessage
                    } else {
                        "$baseMessage\n${result.warnings.joinToString("\n")}"
                    }
                    _uiEvents.trySend(UiEvent.ShowMessage(fullMessage))
                }
                .onFailure { err ->
                    _uiEvents.trySend(
                        UiEvent.ShowMessage(
                            message = err.localizedMessage
                                ?: LocalizationCatalog.tr("model_vm_err_import_json", "Failed to import JSON file", "Не удалось импортировать JSON-файл"),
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
