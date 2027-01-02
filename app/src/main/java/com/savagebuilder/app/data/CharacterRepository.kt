package com.savagebuilder.app.data

import android.content.Context
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.FolderAccentColor
import com.savagebuilder.app.model.FolderIconOption
import com.savagebuilder.app.model.FolderTreeHelper
import com.savagebuilder.app.model.MAX_FOLDER_DEPTH
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.runCancellableCatching
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class CharacterRepository(
    private val storageDir: File,
    private val shareCacheDir: File,
    private val portraitsDir: File = File(storageDir.parentFile ?: storageDir, "portraits"),
    private val foldersFile: File = File(storageDir.parentFile ?: storageDir, "folders.json"),
    private val appContext: Context? = null,
    eagerLoadSync: Boolean = true
) {
    private val portraitStorage = PortraitStorage(portraitsDir)
    private val mutex = Mutex()
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingFlushesLock = Any()
    private val pendingFlushJobs = HashMap<String, Job>()

    @Volatile
    private var loaded: Boolean = eagerLoadSync
    private val _isLoaded = MutableStateFlow(eagerLoadSync)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val foldersFlow = MutableStateFlow(
        if (eagerLoadSync) loadAllFoldersSorted() else emptyList()
    )
    private val charactersFlow = MutableStateFlow(
        if (eagerLoadSync) loadAllSorted(foldersFlow.value) else emptyList()
    )

    init {
        if (!eagerLoadSync) {
            repoScope.launch {
                ensureLoaded()
            }
        }
    }

    suspend fun ensureLoaded() {
        if (loaded) return
        withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureLoadedLocked()
            }
        }
    }

    private suspend fun ensureLoadedLocked() {
        if (loaded) return
        appContext?.let { com.savagebuilder.app.model.SwadeCatalog.initAsync(it) }
        refreshLocked()
        loaded = true
        _isLoaded.value = true
    }

    suspend fun reloadFromDisk() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                appContext?.let { com.savagebuilder.app.model.SwadeCatalog.initAsync(it) }
                refreshLocked()
                loaded = true
                _isLoaded.value = true
            }
        }
    }

    fun flushCharacterAsync(character: SwadeCharacter) {
        if (character.id.isBlank()) return
        synchronized(pendingFlushesLock) {
            val previous = pendingFlushJobs[character.id]
            val job = repoScope.launch {
                previous?.join()
                updateCharacter(character)
            }
            pendingFlushJobs[character.id] = job
            job.invokeOnCompletion {
                synchronized(pendingFlushesLock) {
                    if (pendingFlushJobs[character.id] === job) {
                        pendingFlushJobs.remove(character.id)
                    }
                }
            }
        }
    }

    fun observeCharacters(): Flow<List<SwadeCharacter>> = charactersFlow.asStateFlow()

    fun observeFolders(): Flow<List<CharacterFolder>> = foldersFlow.asStateFlow()

    suspend fun getCharacter(characterId: String): Result<SwadeCharacter?> = withContext(Dispatchers.IO) {
        val pendingFlush = synchronized(pendingFlushesLock) { pendingFlushJobs[characterId] }
        pendingFlush?.join()
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                val file = fileForId(characterId)
                if (!file.exists()) return@runCatching null
                val validFolderIds = foldersFlow.value.mapTo(HashSet()) { it.id }
                loadCharacterFromFile(file, characterId, validFolderIds)
            }
        }
    }

    suspend fun createCharacter(character: SwadeCharacter): Result<String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                ensureDirectories()
                val newId = UUID.randomUUID().toString()
                val now = System.currentTimeMillis()
                val validFolderIds = foldersFlow.value.mapTo(HashSet()) { it.id }
                val targetFolderId = character.folderId?.takeIf { it in validFolderIds }
                val (croppedPath, fullPath) = when {
                    !character.portraitCroppedBase64.isNullOrBlank() || !character.portraitFullBase64.isNullOrBlank() ->
                        portraitStorage.savePortraitsFromBase64(
                            characterId = newId,
                            croppedBase64 = character.portraitCroppedBase64,
                            fullBase64 = character.portraitFullBase64
                        )
                    !character.portraitCroppedPath.isNullOrBlank() || !character.portraitFullPath.isNullOrBlank() ->
                        portraitStorage.copyPortraits(
                            sourceCroppedPath = character.portraitCroppedPath,
                            sourceFullPath = character.portraitFullPath,
                            targetCharacterId = newId
                        )
                    else -> null to null
                }
                val sanitized = sanitizeForSave(
                    character = character.copy(
                        id = newId,
                        folderId = targetFolderId,
                        portraitCroppedPath = croppedPath,
                        portraitFullPath = fullPath,
                        portraitCroppedBase64 = null,
                        portraitFullBase64 = null,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                writeAtomic(fileForId(newId), CharacterJsonSerializer.toJson(sanitized, includePortraitBase64 = false))
                ExternalDataFolderManager.maybeNotifyPortraitPathWritten(appContext, croppedPath)
                ExternalDataFolderManager.maybeNotifyPortraitPathWritten(appContext, fullPath)
                refreshLocked()
                newId
            }
        }
    }

    suspend fun updateCharacter(character: SwadeCharacter): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                require(character.id.isNotBlank()) {
                    LocalizationCatalog.tr("model_repo_err_missing_char_id", "Character ID is missing", "Идентификатор персонажа не задан")
                }
                ensureDirectories()
                val now = System.currentTimeMillis()
                val validFolderIds = foldersFlow.value.mapTo(HashSet()) { it.id }
                val targetFolderId = character.folderId?.takeIf { it in validFolderIds }
                val (croppedPath, fullPath) = if (
                    !character.portraitCroppedBase64.isNullOrBlank() || !character.portraitFullBase64.isNullOrBlank()
                ) {
                    portraitStorage.savePortraitsFromBase64(
                        characterId = character.id,
                        croppedBase64 = character.portraitCroppedBase64,
                        fullBase64 = character.portraitFullBase64
                    )
                } else {
                    portraitStorage.resolveExistingFile(character.portraitCroppedPath)?.absolutePath to
                        portraitStorage.resolveExistingFile(character.portraitFullPath)?.absolutePath
                }
                val sanitized = sanitizeForSave(
                    character = character.copy(
                        folderId = targetFolderId,
                        portraitCroppedPath = croppedPath,
                        portraitFullPath = fullPath,
                        portraitCroppedBase64 = null,
                        portraitFullBase64 = null,
                        createdAt = character.createdAt ?: now,
                        updatedAt = now
                    )
                )
                writeAtomic(
                    fileForId(sanitized.id),
                    CharacterJsonSerializer.toJson(sanitized, includePortraitBase64 = false)
                )
                if (!character.portraitCroppedBase64.isNullOrBlank() || !character.portraitFullBase64.isNullOrBlank()) {
                    ExternalDataFolderManager.maybeNotifyPortraitPathWritten(appContext, croppedPath)
                    ExternalDataFolderManager.maybeNotifyPortraitPathWritten(appContext, fullPath)
                }
                refreshLocked()
            }
        }
    }

    suspend fun moveCharacterToFolder(
        characterId: String,
        targetFolderId: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                require(characterId.isNotBlank()) {
                    LocalizationCatalog.tr("model_repo_err_missing_char_id", "Character ID is missing", "Идентификатор персонажа не задан")
                }
                val validFolderIds = foldersFlow.value.mapTo(HashSet()) { it.id }
                if (targetFolderId != null) {
                    require(targetFolderId in validFolderIds) {
                        LocalizationCatalog.tr("model_repo_err_target_folder_missing", "Target folder not found", "Целевая папка не найдена")
                    }
                }
                val file = fileForId(characterId)
                if (!file.exists()) {
                    error(LocalizationCatalog.tr("model_repo_err_char_file_missing", "Local character file not found", "Локальный файл персонажа не найден"))
                }
                val existing = loadCharacterFromFile(file, characterId, validFolderIds)
                val updated = existing.copy(
                    folderId = targetFolderId,
                    updatedAt = System.currentTimeMillis()
                )
                writeAtomic(file, CharacterJsonSerializer.toJson(updated, includePortraitBase64 = false))
                refreshLocked()
            }
        }
    }

    suspend fun createFolder(
        name: String,
        parentId: String? = null,
        colorKey: String = FolderAccentColor.GOLD.key,
        iconKey: String = FolderIconOption.FOLDER.key
    ): Result<CharacterFolder> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                val cleanName = name.trim().take(40)
                require(cleanName.isNotEmpty()) {
                    LocalizationCatalog.tr("model_repo_err_empty_folder_name", "Enter a folder name", "Введите название папки")
                }
                val currentFolders = loadAllFoldersSorted()
                val byId = currentFolders.associateBy { it.id }
                val cleanParent = parentId?.trim()?.takeIf { it.isNotEmpty() }
                if (cleanParent != null) {
                    require(cleanParent in byId) {
                        LocalizationCatalog.tr("model_repo_err_parent_folder_missing", "Parent folder not found", "Родительская папка не найдена")
                    }
                    val parentDepth = FolderTreeHelper.depthOf(cleanParent, byId)
                    require(parentDepth + 1 <= MAX_FOLDER_DEPTH) {
                        LocalizationCatalog.tr(
                            key = "model_repo_err_folder_max_depth",
                            defaultEn = "Maximum folder nesting depth (%1\$d levels) reached",
                            legacyRu = "Достигнута максимальная глубина вложенности папок (%1\$d уровней)",
                            args = arrayOf(MAX_FOLDER_DEPTH)
                        )
                    }
                }
                ensureDirectories()
                val now = System.currentTimeMillis()
                val created = CharacterFolder(
                    id = UUID.randomUUID().toString(),
                    name = cleanName,
                    parentId = cleanParent,
                    colorKey = FolderAccentColor.fromKey(colorKey).key,
                    iconKey = FolderIconOption.fromKey(iconKey).key,
                    createdAt = now,
                    updatedAt = now
                )
                val updatedList = FolderTreeHelper.sanitizeTree(currentFolders + created)
                saveFoldersLocked(updatedList)
                refreshLocked()
                updatedList.first { it.id == created.id }
            }
        }
    }

    suspend fun updateFolder(
        folderId: String,
        name: String,
        parentId: String? = null,
        colorKey: String,
        iconKey: String
    ): Result<CharacterFolder> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                val cleanName = name.trim().take(40)
                require(cleanName.isNotEmpty()) {
                    LocalizationCatalog.tr("model_repo_err_empty_folder_name", "Enter a folder name", "Введите название папки")
                }
                val currentFolders = loadAllFoldersSorted()
                val existing = currentFolders.firstOrNull { it.id == folderId }
                    ?: error(LocalizationCatalog.tr("model_repo_err_folder_not_found", "Folder not found", "Папка не найдена"))
                val cleanParent = parentId?.trim()?.takeIf { it.isNotEmpty() }
                require(FolderTreeHelper.canSetParent(folderId, cleanParent, currentFolders)) {
                    LocalizationCatalog.tr(
                        key = "model_repo_err_folder_move_depth",
                        defaultEn = "Cannot move folder here (max depth %1\$d levels or invalid parent)",
                        legacyRu = "Нельзя переместить папку сюда (максимальная глубина — %1\$d уровней)",
                        args = arrayOf(MAX_FOLDER_DEPTH)
                    )
                }
                val now = System.currentTimeMillis()
                val updated = existing.copy(
                    name = cleanName,
                    parentId = cleanParent,
                    colorKey = FolderAccentColor.fromKey(colorKey).key,
                    iconKey = FolderIconOption.fromKey(iconKey).key,
                    updatedAt = now
                )
                val updatedList = FolderTreeHelper.sanitizeTree(
                    currentFolders.map { if (it.id == folderId) updated else it }
                )
                saveFoldersLocked(updatedList)
                refreshLocked()
                updatedList.first { it.id == folderId }
            }
        }
    }

    suspend fun deleteFolderMovingContents(
        folderId: String,
        targetFolderId: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                val currentFolders = loadAllFoldersSorted()
                val byId = currentFolders.associateBy { it.id }
                require(folderId in byId) {
                    LocalizationCatalog.tr("model_repo_err_folder_not_found", "Folder not found", "Папка не найдена")
                }
                val childrenByParent = currentFolders.groupBy { it.parentId }
                val subtreeIds = FolderTreeHelper.descendantIds(folderId, childrenByParent)
                val cleanTarget = targetFolderId?.trim()?.takeIf { it.isNotEmpty() }
                if (cleanTarget != null) {
                    require(cleanTarget in byId && cleanTarget !in subtreeIds) {
                        LocalizationCatalog.tr("model_repo_err_invalid_target_folder", "Invalid target folder", "Некорректная целевая папка")
                    }
                }

                // Re-parent direct children of folderId to cleanTarget; drop any subfolder nodes
                // that would exceed MAX_FOLDER_DEPTH under cleanTarget and move their heroes to cleanTarget.
                val targetDepth = FolderTreeHelper.depthOf(cleanTarget, byId)
                val remappedFolders = ArrayList<CharacterFolder>()
                val droppedSubfolderIds = HashSet<String>()
                val now = System.currentTimeMillis()

                // First mark depths of nodes inside subtree excluding folderId itself
                val survivingSubtreeMap = HashMap<String, CharacterFolder>()
                fun processChildSubtree(node: CharacterFolder, newParentId: String?, newDepth: Int) {
                    if (newDepth <= MAX_FOLDER_DEPTH) {
                        survivingSubtreeMap[node.id] = node.copy(
                            parentId = newParentId,
                            updatedAt = if (node.parentId != newParentId) now else node.updatedAt
                        )
                        childrenByParent[node.id].orEmpty().forEach { grandChild ->
                            processChildSubtree(grandChild, node.id, newDepth + 1)
                        }
                    } else {
                        droppedSubfolderIds.add(node.id)
                        childrenByParent[node.id].orEmpty().forEach { grandChild ->
                            processChildSubtree(grandChild, newParentId, newDepth)
                        }
                    }
                }
                childrenByParent[folderId].orEmpty().forEach { child ->
                    processChildSubtree(child, cleanTarget, targetDepth + 1)
                }

                for (folder in currentFolders) {
                    when {
                        folder.id == folderId -> Unit // deleted
                        folder.id in droppedSubfolderIds -> Unit // flattened into cleanTarget
                        folder.id in survivingSubtreeMap -> remappedFolders.add(survivingSubtreeMap.getValue(folder.id))
                        else -> remappedFolders.add(folder)
                    }
                }

                val foldersToReassignCharsFrom = droppedSubfolderIds + folderId
                val validRemainingIds = remappedFolders.mapTo(HashSet()) { it.id }
                val currentChars = loadAllSorted(currentFolders)
                for (ch in currentChars) {
                    if (ch.folderId in foldersToReassignCharsFrom) {
                        val updatedChar = ch.copy(
                            folderId = cleanTarget?.takeIf { it in validRemainingIds },
                            updatedAt = now
                        )
                        writeAtomic(
                            fileForId(ch.id),
                            CharacterJsonSerializer.toJson(updatedChar, includePortraitBase64 = false)
                        )
                    }
                }

                saveFoldersLocked(FolderTreeHelper.sanitizeTree(remappedFolders))
                refreshLocked()
            }
        }
    }

    suspend fun deleteFolderWithCharacters(folderId: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                val currentFolders = loadAllFoldersSorted()
                val byId = currentFolders.associateBy { it.id }
                require(folderId in byId) {
                    LocalizationCatalog.tr("model_repo_err_folder_not_found", "Folder not found", "Папка не найдена")
                }
                val childrenByParent = currentFolders.groupBy { it.parentId }
                val idsToDelete = FolderTreeHelper.descendantIds(folderId, childrenByParent)

                val currentChars = loadAllSorted(currentFolders)
                for (ch in currentChars) {
                    if (ch.folderId in idsToDelete) {
                        val file = fileForId(ch.id)
                        if (file.exists()) {
                            file.delete()
                            ExternalDataFolderManager.maybeNotifyFileDeleted(appContext, file)
                        }
                        deletePortraitFilesWithSync(ch.id)
                    }
                }

                val remainingFolders = currentFolders.filter { it.id !in idsToDelete }
                saveFoldersLocked(remainingFolders)
                refreshLocked()
            }
        }
    }

    suspend fun savePortraitBytes(
        characterId: String,
        croppedJpeg: ByteArray,
        fullJpeg: ByteArray
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                require(characterId.isNotBlank()) {
                    LocalizationCatalog.tr("model_repo_err_missing_char_id", "Character ID is missing", "Идентификатор персонажа не задан")
                }
                val saved = portraitStorage.savePortraits(characterId, croppedJpeg, fullJpeg)
                ExternalDataFolderManager.maybeNotifyPortraitPathWritten(appContext, saved.first)
                ExternalDataFolderManager.maybeNotifyPortraitPathWritten(appContext, saved.second)
                saved
            }
        }
    }

    suspend fun deletePortraitFiles(characterId: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                deletePortraitFilesWithSync(characterId)
            }
        }
    }

    suspend fun deleteCharacter(characterId: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                require(characterId.isNotBlank()) {
                    LocalizationCatalog.tr("model_repo_err_missing_char_id", "Character ID is missing", "Идентификатор персонажа не задан")
                }
                val file = fileForId(characterId)
                if (file.exists() && !file.delete()) {
                    error(LocalizationCatalog.tr("model_repo_err_delete_char_failed", "Could not delete character file", "Не удалось удалить файл персонажа"))
                }
                ExternalDataFolderManager.maybeNotifyFileDeleted(appContext, file)
                deletePortraitFilesWithSync(characterId)
                refreshLocked()
            }
        }
    }

    suspend fun importFromJson(
        rawJson: String,
        targetFolderId: String? = null
    ): Result<SwadeCharacter> = importFromJsonWithWarnings(rawJson, targetFolderId).map { it.character }

    suspend fun importFromJsonWithWarnings(
        rawJson: String,
        targetFolderId: String? = null,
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
    ): Result<CharacterImportResult> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCancellableCatching {
                ensureLoadedLocked()
                val importResult = CharacterJsonSerializer.fromJsonWithWarnings(rawJson).getOrThrow()
                val parsed = importResult.character
                ensureDirectories()
                val newId = UUID.randomUUID().toString()
                val now = System.currentTimeMillis()
                val validFolderIds = foldersFlow.value.mapTo(HashSet()) { it.id }
                val resolvedFolderId = targetFolderId?.takeIf { it in validFolderIds }
                val (croppedPath, fullPath) = portraitStorage.savePortraitsFromBase64(
                    characterId = newId,
                    croppedBase64 = parsed.portraitCroppedBase64,
                    fullBase64 = parsed.portraitFullBase64
                )
                fun applyResolution(
                    src: SwadeCharacter,
                    explicitOverrideAncestryId: String?,
                    explicitClearAncestry: Boolean,
                    explicitUseEmbeddedAncestry: Boolean?
                ): SwadeCharacter {
                    val mappedAncestry = explicitOverrideAncestryId?.takeIf { it.isNotBlank() }
                        ?: ancestryIdRemap[src.ancestryId]
                        ?: src.ancestryId
                    val shouldClearAnc = explicitClearAncestry ||
                        src.ancestryId in clearAncestrySnapshotIds ||
                        src.ancestryId in ancestryIdRemap.keys
                    val resolvedSnapshot = if (shouldClearAnc) null else src.ancestrySnapshot
                    val resolvedUseEmbedded = if (shouldClearAnc) {
                        false
                    } else {
                        explicitUseEmbeddedAncestry
                            ?: if (src.ancestryId in useEmbeddedAncestryIds) true else src.useEmbeddedAncestrySnapshot
                    }
                    val remappedSkills = if (skillIdRemap.isEmpty()) {
                        src.skills
                    } else {
                        val merged = linkedMapOf<String, Long>()
                        src.skills.forEach { (k, v) ->
                            val targetKey = skillIdRemap[k] ?: k
                            val existingDie = merged[targetKey]
                            merged[targetKey] = if (existingDie == null) v else maxOf(existingDie, v)
                        }
                        merged
                    }
                    val remappedHindrances = if (hindranceIdRemap.isEmpty()) src.hindrances
                    else src.hindrances.map { hindranceIdRemap[it] ?: it }.distinct()
                    val remappedEdges = if (edgeIdRemap.isEmpty()) src.edgeIds
                    else src.edgeIds.map { edgeIdRemap[it] ?: it }.distinct()
                    val remappedPowers = if (powerIdRemap.isEmpty()) src.powerIds
                    else src.powerIds.map { powerIdRemap[it] ?: it }.distinct()
                    val remappedGear = if (gearIdRemap.isEmpty()) src.gearIds
                    else src.gearIds.map { gearIdRemap[it] ?: it }.distinct()
                    val remappedInventory = if (gearIdRemap.isEmpty()) src.inventoryItems
                    else src.inventoryItems.map { item ->
                        val nextSnap = item.loadedAmmoSnapshot?.let { snap ->
                            val newId = gearIdRemap[snap.catalogGearId] ?: snap.catalogGearId
                            if (newId == snap.catalogGearId) snap
                            else snap.copy(
                                catalogGearId = newId,
                                variantKey = if (snap.variantKey.startsWith("${snap.catalogGearId}|")) {
                                    "$newId|${snap.variantKey.removePrefix("${snap.catalogGearId}|")}"
                                } else newId
                            )
                        }
                        val nextOv = item.overrides?.ammoGearIdsOverride?.let { list ->
                            item.overrides.copy(ammoGearIdsOverride = list.map { gearIdRemap[it] ?: it }.distinct())
                        } ?: item.overrides
                        item.copy(
                            catalogGearId = item.catalogGearId?.let { gearIdRemap[it] ?: it },
                            loadedAmmoTypeId = item.loadedAmmoTypeId?.let { gearIdRemap[it] ?: it },
                            loadedAmmoSnapshot = nextSnap,
                            overrides = nextOv
                        )
                    }
                    val adjustedTraitSnaps = src.traitSnapshots?.let { snaps ->
                        val allRemappedKeys = skillIdRemap.keys + hindranceIdRemap.keys + edgeIdRemap.keys +
                            powerIdRemap.keys + gearIdRemap.keys
                        val keptSkills = snaps.skills.filter { it.item.id !in clearTraitSnapshotIds && it.item.id !in skillIdRemap.keys }
                        val keptHindrances = snaps.hindrances.filter { it.item.id !in clearTraitSnapshotIds && it.item.id !in hindranceIdRemap.keys }
                        val keptEdges = snaps.edges.filter { it.item.id !in clearTraitSnapshotIds && it.item.id !in edgeIdRemap.keys }
                        val keptPowers = snaps.powers.filter { it.item.id !in clearTraitSnapshotIds && it.item.id !in powerIdRemap.keys }
                        val keptGear = snaps.gear.filter { it.item.id !in clearTraitSnapshotIds && it.item.id !in gearIdRemap.keys }
                        val keptIds = HashSet<String>(
                            keptSkills.size + keptHindrances.size + keptEdges.size + keptPowers.size + keptGear.size
                        ).apply {
                            keptSkills.forEach { add(it.item.id) }
                            keptHindrances.forEach { add(it.item.id) }
                            keptEdges.forEach { add(it.item.id) }
                            keptPowers.forEach { add(it.item.id) }
                            keptGear.forEach { add(it.item.id) }
                        }
                        val nextUseEmbedded = ((snaps.useEmbeddedIds - clearTraitSnapshotIds - allRemappedKeys) + useEmbeddedTraitIds)
                            .filterTo(LinkedHashSet()) { it in keptIds }
                        if (keptSkills.isEmpty() && keptHindrances.isEmpty() && keptEdges.isEmpty() &&
                            keptPowers.isEmpty() && keptGear.isEmpty()
                        ) null
                        else snaps.copy(
                            skills = keptSkills,
                            hindrances = keptHindrances,
                            edges = keptEdges,
                            powers = keptPowers,
                            gear = keptGear,
                            useEmbeddedIds = nextUseEmbedded
                        ).withComputedHash()
                    }
                    return src.copy(
                        ancestryId = mappedAncestry,
                        ancestrySnapshot = resolvedSnapshot,
                        useEmbeddedAncestrySnapshot = resolvedUseEmbedded,
                        skills = remappedSkills,
                        hindrances = remappedHindrances,
                        edgeIds = remappedEdges,
                        powerIds = remappedPowers,
                        gearIds = remappedGear,
                        inventoryItems = remappedInventory,
                        traitSnapshots = adjustedTraitSnaps
                    )
                }

                val resolvedHero = applyResolution(
                    src = parsed,
                    explicitOverrideAncestryId = overrideAncestryId,
                    explicitClearAncestry = clearAncestrySnapshot,
                    explicitUseEmbeddedAncestry = useEmbeddedAncestrySnapshot
                )
                val resolvedAllies = parsed.allies.map { ally ->
                    ally.copy(
                        character = applyResolution(
                            src = ally.character,
                            explicitOverrideAncestryId = null,
                            explicitClearAncestry = false,
                            explicitUseEmbeddedAncestry = null
                        )
                    )
                }
                val imported = sanitizeForSave(
                    resolvedHero.copy(
                        id = newId,
                        allies = resolvedAllies,
                        folderId = resolvedFolderId,
                        portraitCroppedPath = croppedPath,
                        portraitFullPath = fullPath,
                        portraitCroppedBase64 = null,
                        portraitFullBase64 = null,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                writeAtomic(
                    fileForId(newId),
                    CharacterJsonSerializer.toJson(imported, includePortraitBase64 = false, prettyPrint = false)
                )
                ExternalDataFolderManager.maybeNotifyPortraitPathWritten(appContext, croppedPath)
                ExternalDataFolderManager.maybeNotifyPortraitPathWritten(appContext, fullPath)
                refreshLocked()
                CharacterImportResult(
                    character = imported,
                    warnings = importResult.warnings,
                    schemaVersion = importResult.schemaVersion,
                    ancestryResolution = importResult.ancestryResolution,
                    importResolution = importResult.importResolution
                )
            }
        }
    }

    fun exportToJson(character: SwadeCharacter): String {
        return CharacterJsonSerializer.toJson(
            character = buildPortableCharacter(character),
            includePortraitBase64 = true,
            forceFullSnapshots = true
        )
    }

    suspend fun prepareShareFile(character: SwadeCharacter): Result<File> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                if (!shareCacheDir.exists()) shareCacheDir.mkdirs()
                shareCacheDir.listFiles()
                    ?.filter { it.isFile && it.name.endsWith(".json") }
                    ?.forEach { it.delete() }
                val fileName = CharacterJsonSerializer.suggestedFileName(character)
                val target = File(shareCacheDir, fileName)
                val json = CharacterJsonSerializer.toJson(
                    character = buildPortableCharacter(character),
                    includePortraitBase64 = true,
                    forceFullSnapshots = true
                )
                writeAtomic(target, json)
                target
            }
        }
    }

    private fun buildPortableCharacter(character: SwadeCharacter): SwadeCharacter {
        val sanitized = sanitizeForSave(character, forceFullSnapshots = true)
        val croppedB64 = sanitized.portraitCroppedBase64?.takeIf { it.isNotBlank() }
            ?: portraitStorage.readPortraitAsBase64(sanitized.portraitCroppedPath)
        val fullB64 = sanitized.portraitFullBase64?.takeIf { it.isNotBlank() }
            ?: portraitStorage.readPortraitAsBase64(sanitized.portraitFullPath)
        return sanitized.copy(
            folderId = null,
            portraitCroppedPath = null,
            portraitFullPath = null,
            portraitCroppedBase64 = croppedB64,
            portraitFullBase64 = fullB64
        )
    }

    private fun loadCharacterFromFile(
        file: File,
        characterId: String,
        validFolderIds: Set<String>
    ): SwadeCharacter {
        val parsed = CharacterJsonSerializer.fromJson(
            rawJson = file.readText(Charsets.UTF_8),
            preserveUnresolvedCatalogIds = true
        )
            .getOrThrow()
            .let { loaded ->
                loaded.copy(
                    id = characterId,
                    folderId = loaded.folderId?.takeIf { it in validFolderIds }
                )
            }
        val hasLegacyBase64 = !parsed.portraitCroppedBase64.isNullOrBlank() ||
            !parsed.portraitFullBase64.isNullOrBlank()
        return if (hasLegacyBase64) {
            val (migratedCropped, migratedFull) = portraitStorage.savePortraitsFromBase64(
                characterId = characterId,
                croppedBase64 = parsed.portraitCroppedBase64,
                fullBase64 = parsed.portraitFullBase64
            )
            val resolvedCropped = migratedCropped
                ?: portraitStorage.resolveExistingFile(parsed.portraitCroppedPath)?.absolutePath
            val resolvedFull = migratedFull
                ?: portraitStorage.resolveExistingFile(parsed.portraitFullPath)?.absolutePath
            val migrated = parsed.copy(
                portraitCroppedPath = resolvedCropped,
                portraitFullPath = resolvedFull,
                portraitCroppedBase64 = null,
                portraitFullBase64 = null
            )
            runCatching {
                writeAtomic(file, CharacterJsonSerializer.toJson(migrated, includePortraitBase64 = false))
            }
            migrated
        } else {
            parsed.copy(
                portraitCroppedPath = portraitStorage.resolveExistingFile(parsed.portraitCroppedPath)?.absolutePath,
                portraitFullPath = portraitStorage.resolveExistingFile(parsed.portraitFullPath)?.absolutePath
            )
        }
    }

    private fun ensureDirectories() {
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }
        if (!portraitsDir.exists()) {
            portraitsDir.mkdirs()
        }
    }

    private fun fileForId(characterId: String): File {
        val safeId = characterId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(storageDir, "$safeId.json")
    }

    private fun sanitizeForSave(
        character: SwadeCharacter,
        forceFullSnapshots: Boolean = false
    ): SwadeCharacter {
        val defaultName = LocalizationCatalog.tr("model_char_default_new_hero", "New Hero", "Новый герой")
        val includeCore = forceFullSnapshots || character.isFinalized
        val resolvedSnapshot = when {
            character.useEmbeddedAncestrySnapshot && character.ancestrySnapshot != null ->
                character.ancestrySnapshot
            includeCore || !com.savagebuilder.app.model.AncestrySnapshotHelper.isCoreAncestryId(character.ancestryId) ->
                com.savagebuilder.app.model.AncestrySnapshotHelper.buildFromCatalog(
                    ancestryId = character.ancestryId,
                    includeCore = includeCore
                ) ?: character.ancestrySnapshot
            else -> character.ancestrySnapshot
        }
        val resolvedTraitSnapshots = com.savagebuilder.app.model.TraitSnapshotsHelper.buildForCharacter(
            character = character.copy(
                ancestrySnapshot = resolvedSnapshot,
                useEmbeddedAncestrySnapshot = character.useEmbeddedAncestrySnapshot && resolvedSnapshot != null
            ),
            includeCore = includeCore
        )
        val resolvedAllies = character.allies.map { ally ->
            val aChar = ally.character
            val allyAncSnap = when {
                aChar.useEmbeddedAncestrySnapshot && aChar.ancestrySnapshot != null -> aChar.ancestrySnapshot
                else -> com.savagebuilder.app.model.AncestrySnapshotHelper.buildFromCatalog(
                    ancestryId = aChar.ancestryId,
                    includeCore = true
                ) ?: aChar.ancestrySnapshot
            }
            val allyTraitSnaps = com.savagebuilder.app.model.TraitSnapshotsHelper.buildForCharacter(
                character = aChar.copy(
                    ancestrySnapshot = allyAncSnap,
                    useEmbeddedAncestrySnapshot = aChar.useEmbeddedAncestrySnapshot && allyAncSnap != null
                ),
                includeCore = true
            )
            ally.copy(
                character = aChar.copy(
                    ancestrySnapshot = allyAncSnap,
                    useEmbeddedAncestrySnapshot = aChar.useEmbeddedAncestrySnapshot && allyAncSnap != null,
                    traitSnapshots = allyTraitSnaps
                )
            )
        }
        return character.copy(
            name = character.name.trim().ifEmpty { defaultName }.take(60),
            concept = character.concept.trim().take(80),
            background = character.background.trim().take(1000),
            halfElfHeritage = character.halfElfHeritage.takeIf { it == "human" || it == "elven" } ?: "human",
            ancestrySnapshot = resolvedSnapshot,
            useEmbeddedAncestrySnapshot = character.useEmbeddedAncestrySnapshot && resolvedSnapshot != null,
            traitSnapshots = resolvedTraitSnapshots,
            allies = resolvedAllies,
            wounds = character.wounds.coerceIn(0L, 5L),
            fatigue = character.fatigue.coerceIn(0L, 3L),
            bennies = character.bennies.coerceIn(0L, 10L),
            powerPointsUsed = character.powerPointsUsed.coerceIn(-999L, 999L),
            notes = character.notes.take(1000),
            rollHistory = character.rollHistory.take(com.savagebuilder.app.model.RollHistoryEntry.MAX_HISTORY_SIZE)
        )
    }

    private fun deletePortraitFilesWithSync(characterId: String) {
        val cropped = portraitStorage.croppedFileForId(characterId)
        val full = portraitStorage.fullFileForId(characterId)
        portraitStorage.deletePortraits(characterId)
        ExternalDataFolderManager.maybeNotifyFileDeleted(appContext, cropped)
        ExternalDataFolderManager.maybeNotifyFileDeleted(appContext, full)
    }

    private fun writeAtomic(target: File, content: String) {
        AtomicFileWriter.writeText(target, content)
        ExternalDataFolderManager.maybeNotifyFileWritten(appContext, target)
    }

    private fun loadAllFoldersSorted(): List<CharacterFolder> {
        if (!foldersFile.exists()) return emptyList()
        val parsed = runCatching {
            FolderJsonSerializer.fromJson(foldersFile.readText(Charsets.UTF_8)).getOrThrow()
        }.getOrDefault(emptyList())
        return parsed.sortedWith(compareBy<CharacterFolder> { it.name.lowercase() }.thenBy { it.createdAt })
    }

    private fun saveFoldersLocked(folders: List<CharacterFolder>) {
        writeAtomic(foldersFile, FolderJsonSerializer.toJson(folders))
    }

    private fun loadAllSorted(folders: List<CharacterFolder> = loadAllFoldersSorted()): List<SwadeCharacter> {
        if (!storageDir.exists()) return emptyList()
        val validFolderIds = folders.mapTo(HashSet()) { it.id }
        val files = storageDir.listFiles { _, name -> name.endsWith(".json") } ?: return emptyList()
        return files.mapNotNull { file ->
            val id = file.nameWithoutExtension
            runCatching { loadCharacterFromFile(file, id, validFolderIds) }.getOrNull()
        }.sortedByDescending { it.updatedAt ?: it.createdAt ?: 0L }
    }

    private fun refreshLocked() {
        val folders = loadAllFoldersSorted()
        foldersFlow.value = folders
        charactersFlow.value = loadAllSorted(folders)
    }

    companion object {
        @Volatile
        private var instance: CharacterRepository? = null

        fun getInstance(context: Context): CharacterRepository {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appContext = context.applicationContext
                    com.savagebuilder.app.model.SwadeCatalog.prepareAsyncInitialization(appContext)
                    val charsDir = File(appContext.filesDir, "characters")
                    val shareDir = File(appContext.cacheDir, "shared_characters")
                    val portraitsDir = File(appContext.filesDir, "portraits")
                    val foldersFile = File(appContext.filesDir, "folders.json")
                    CharacterRepository(
                        storageDir = charsDir,
                        shareCacheDir = shareDir,
                        portraitsDir = portraitsDir,
                        foldersFile = foldersFile,
                        appContext = appContext,
                        eagerLoadSync = false
                    ).also { instance = it }
                }
            }
        }
    }
}
