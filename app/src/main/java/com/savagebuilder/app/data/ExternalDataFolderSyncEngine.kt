package com.savagebuilder.app.data

import java.io.File
import java.util.Locale

enum class DataFolderConflictMode {
    LOAD_FROM_EXTERNAL,
    MERGE_NEWEST,
    OVERWRITE_EXTERNAL
}

data class DataFolderInspection(
    val localCharCount: Int,
    val externalCharCount: Int,
    val localModuleCount: Int,
    val externalModuleCount: Int
) {
    val hasLocalData: Boolean get() = localCharCount > 0 || localModuleCount > 0
    val hasExternalData: Boolean get() = externalCharCount > 0 || externalModuleCount > 0
    val hasConflict: Boolean get() = hasLocalData && hasExternalData
}

data class DataFolderSyncReport(
    val uploaded: Int = 0,
    val downloaded: Int = 0,
    val deleted: Int = 0,
    val errors: Int = 0,
    val charactersChanged: Boolean = false,
    val modulesChanged: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

object ExternalDataFolderSyncEngine {
    const val LOCAL_CHARACTERS_DIR = "characters"
    const val LOCAL_PORTRAITS_DIR = "portraits"
    const val LOCAL_MODULES_DIR = "custom_modules"
    const val FOLDERS_FILE = "folders.json"
    const val MANIFEST_FILE = ExternalDataFolderNaming.MANIFEST_FILE

    const val EXT_CHARACTERS_DIR = "characters"
    const val EXT_PORTRAITS_DIR = "portraits"
    const val EXT_MODULES_DIR = "modules"

    private const val MIME_JSON = "application/json"
    private const val MIME_JPEG = "image/jpeg"

    fun inspect(localRoot: File, external: DataFolderTreeAdapter): DataFolderInspection {
        val localChars = File(localRoot, LOCAL_CHARACTERS_DIR)
            .listFiles { _, name -> name.endsWith(".json", ignoreCase = true) }?.size ?: 0
        val extChars = external.findSubdir(EXT_CHARACTERS_DIR)
            ?.listEntries()
            ?.count { !it.isDirectory && ExternalDataFolderNaming.isJsonEntityFile(it.name, SyncEntityKind.CHARACTER) } ?: 0

        val localModules = File(localRoot, LOCAL_MODULES_DIR)
            .listFiles { _, name -> ExternalDataFolderNaming.isJsonEntityFile(name, SyncEntityKind.MODULE) }?.size ?: 0
        val extModules = external.findSubdir(EXT_MODULES_DIR)
            ?.listEntries()
            ?.count { !it.isDirectory && ExternalDataFolderNaming.isJsonEntityFile(it.name, SyncEntityKind.MODULE) } ?: 0

        return DataFolderInspection(
            localCharCount = localChars,
            externalCharCount = extChars,
            localModuleCount = localModules,
            externalModuleCount = extModules
        )
    }

    fun syncInitial(
        localRoot: File,
        external: DataFolderTreeAdapter,
        mode: DataFolderConflictMode,
        nowMs: Long = System.currentTimeMillis()
    ): DataFolderSyncReport = when (mode) {
        DataFolderConflictMode.OVERWRITE_EXTERNAL -> pushAll(localRoot, external, clearExternalExtras = true, nowMs = nowMs)
        DataFolderConflictMode.LOAD_FROM_EXTERNAL -> pullAll(localRoot, external, replaceLocalExtras = true, nowMs = nowMs)
        DataFolderConflictMode.MERGE_NEWEST -> mergeNewest(localRoot, external, nowMs = nowMs)
    }

    fun pushRelativeFile(
        localRoot: File,
        external: DataFolderTreeAdapter,
        localRelativePath: String
    ): Boolean {
        val mapping = mapLocalRelativePath(localRelativePath) ?: return false
        val localFile = File(localRoot, localRelativePath)
        if (!localFile.isFile) return false
        val targetDir = if (mapping.extSubdir == null) external else external.ensureSubdir(mapping.extSubdir) ?: return false
        val bytes = runCatching { localFile.readBytes() }.getOrNull() ?: return false

        if (!ExternalDataFolderNaming.isJsonEntityFile(mapping.fileName, mapping.kind)) {
            return targetDir.writeBytes(mapping.fileName, mapping.mimeType, bytes)
        }

        val localMeta = ExternalDataFolderNaming.parseItemMeta(bytes, mapping.fileName, mapping.kind)
        val scan = scanExternalEntities(targetDir, mapping.kind)
        val namesById = linkedMapOf<String, String?>()
        scan.itemsById.forEach { (id, item) -> namesById[id] = item.meta.displayName }
        namesById[localMeta.id] = localMeta.displayName

        val reserved = reservedLowerNamesFor(mapping.kind) + scan.unreadableNames.map { it.lowercase(Locale.ROOT) }
        val resolved = ExternalDataFolderNaming.resolveExternalFileNames(namesById, reserved)
        val desiredName = resolved[localMeta.id] ?: ExternalDataFolderNaming.localFileNameForId(localMeta.id)

        val oldNames = scan.allNamesById[localMeta.id].orEmpty().filter { it != desiredName }
        if (!targetDir.writeBytes(desiredName, mapping.mimeType, bytes)) return false
        oldNames.forEach { oldName -> targetDir.deleteEntry(oldName) }
        return true
    }

    fun deleteRelativeFile(
        external: DataFolderTreeAdapter,
        localRelativePath: String
    ): Boolean {
        val mapping = mapLocalRelativePath(localRelativePath) ?: return false
        val targetDir = if (mapping.extSubdir == null) external else external.findSubdir(mapping.extSubdir) ?: return true

        if (!ExternalDataFolderNaming.isJsonEntityFile(mapping.fileName, mapping.kind)) {
            return targetDir.deleteEntry(mapping.fileName)
        }

        val targetId = mapping.fileName.removeSuffix(".json")
        val matches = mutableSetOf<String>()
        val entries = targetDir.listEntries().filter {
            !it.isDirectory && !it.name.endsWith(".tmp") &&
                ExternalDataFolderNaming.isJsonEntityFile(it.name, mapping.kind)
        }
        for (entry in entries) {
            if (entry.name == mapping.fileName) {
                matches.add(entry.name)
                continue
            }
            val bytes = targetDir.readBytes(entry.name) ?: continue
            val meta = ExternalDataFolderNaming.parseItemMeta(bytes, entry.name, mapping.kind)
            if (meta.id == targetId || ExternalDataFolderNaming.localFileNameForId(meta.id) == mapping.fileName) {
                matches.add(entry.name)
            }
        }
        if (matches.isEmpty()) return true
        var allOk = true
        for (name in matches) {
            if (!targetDir.deleteEntry(name)) allOk = false
        }
        return allOk
    }

    fun pushAll(
        localRoot: File,
        external: DataFolderTreeAdapter,
        clearExternalExtras: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): DataFolderSyncReport {
        var uploaded = 0
        var deleted = 0
        var errors = 0

        val extChars = external.ensureSubdir(EXT_CHARACTERS_DIR)
        if (extChars != null) {
            val res = pushEntityDir(File(localRoot, LOCAL_CHARACTERS_DIR), extChars, SyncEntityKind.CHARACTER, clearExternalExtras)
            uploaded += res.uploaded; deleted += res.deleted; errors += res.errors
        } else {
            errors++
        }

        val extPortraits = external.ensureSubdir(EXT_PORTRAITS_DIR)
        if (extPortraits != null) {
            val res = pushRawDir(File(localRoot, LOCAL_PORTRAITS_DIR), extPortraits, MIME_JPEG, clearExternalExtras)
            uploaded += res.uploaded; deleted += res.deleted; errors += res.errors
        } else {
            errors++
        }

        val extModules = external.ensureSubdir(EXT_MODULES_DIR)
        if (extModules != null) {
            val res = pushEntityDir(File(localRoot, LOCAL_MODULES_DIR), extModules, SyncEntityKind.MODULE, clearExternalExtras)
            uploaded += res.uploaded; deleted += res.deleted; errors += res.errors
        } else {
            errors++
        }

        val localFolders = File(localRoot, FOLDERS_FILE)
        if (localFolders.isFile) {
            val bytes = runCatching { localFolders.readBytes() }.getOrNull()
            if (bytes != null && external.writeBytes(FOLDERS_FILE, MIME_JSON, bytes)) {
                uploaded++
            } else {
                errors++
            }
        } else if (clearExternalExtras && errors == 0 && external.listEntries().any { !it.isDirectory && it.name == FOLDERS_FILE }) {
            if (external.deleteEntry(FOLDERS_FILE)) deleted++ else errors++
        }

        return DataFolderSyncReport(
            uploaded = uploaded,
            downloaded = 0,
            deleted = deleted,
            errors = errors,
            charactersChanged = false,
            modulesChanged = false,
            timestampMs = nowMs
        )
    }

    fun pullAll(
        localRoot: File,
        external: DataFolderTreeAdapter,
        replaceLocalExtras: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): DataFolderSyncReport {
        var downloaded = 0
        var deleted = 0
        var errors = 0
        var charsChanged = false
        var modulesChanged = false

        val extChars = external.findSubdir(EXT_CHARACTERS_DIR)
        if (extChars != null) {
            val res = pullEntityDir(extChars, File(localRoot, LOCAL_CHARACTERS_DIR), SyncEntityKind.CHARACTER, replaceLocalExtras)
            downloaded += res.downloaded; deleted += res.deleted; errors += res.errors
            if (res.downloaded > 0 || res.deleted > 0) charsChanged = true
        }

        val extPortraits = external.findSubdir(EXT_PORTRAITS_DIR)
        if (extPortraits != null) {
            val res = pullRawDir(extPortraits, File(localRoot, LOCAL_PORTRAITS_DIR), replaceLocalExtras)
            downloaded += res.downloaded; deleted += res.deleted; errors += res.errors
            if (res.downloaded > 0 || res.deleted > 0) {
                charsChanged = true
                PortraitBitmapCache.clear()
            }
        }

        val extModules = external.findSubdir(EXT_MODULES_DIR)
        if (extModules != null) {
            val res = pullEntityDir(extModules, File(localRoot, LOCAL_MODULES_DIR), SyncEntityKind.MODULE, replaceLocalExtras)
            downloaded += res.downloaded; deleted += res.deleted; errors += res.errors
            if (res.downloaded > 0 || res.deleted > 0) modulesChanged = true
        }

        val extFolders = external.readBytes(FOLDERS_FILE)
        if (extFolders != null) {
            if (writeLocalAtomic(File(localRoot, FOLDERS_FILE), extFolders)) {
                downloaded++
                charsChanged = true
            } else {
                errors++
            }
        }

        return DataFolderSyncReport(
            uploaded = 0,
            downloaded = downloaded,
            deleted = deleted,
            errors = errors,
            charactersChanged = charsChanged,
            modulesChanged = modulesChanged,
            timestampMs = nowMs
        )
    }

    fun mergeNewest(
        localRoot: File,
        external: DataFolderTreeAdapter,
        nowMs: Long = System.currentTimeMillis()
    ): DataFolderSyncReport {
        var uploaded = 0
        var downloaded = 0
        var errors = 0
        var charsChanged = false
        var modulesChanged = false

        val extChars = external.ensureSubdir(EXT_CHARACTERS_DIR)
        if (extChars != null) {
            val res = mergeEntityDir(File(localRoot, LOCAL_CHARACTERS_DIR), extChars, SyncEntityKind.CHARACTER)
            uploaded += res.uploaded; downloaded += res.downloaded; errors += res.errors
            if (res.downloaded > 0) charsChanged = true
        } else {
            errors++
        }

        val extPortraits = external.ensureSubdir(EXT_PORTRAITS_DIR)
        if (extPortraits != null) {
            val res = mergeRawDir(File(localRoot, LOCAL_PORTRAITS_DIR), extPortraits, MIME_JPEG)
            uploaded += res.uploaded; downloaded += res.downloaded; errors += res.errors
            if (res.downloaded > 0) {
                charsChanged = true
                PortraitBitmapCache.clear()
            }
        } else {
            errors++
        }

        val extModules = external.ensureSubdir(EXT_MODULES_DIR)
        if (extModules != null) {
            val res = mergeEntityDir(File(localRoot, LOCAL_MODULES_DIR), extModules, SyncEntityKind.MODULE)
            uploaded += res.uploaded; downloaded += res.downloaded; errors += res.errors
            if (res.downloaded > 0) modulesChanged = true
        } else {
            errors++
        }

        val localFoldersFile = File(localRoot, FOLDERS_FILE)
        val extFoldersBytes = external.readBytes(FOLDERS_FILE)
        val localFoldersBytes = localFoldersFile.takeIf { it.isFile }?.let { runCatching { it.readBytes() }.getOrNull() }
        when {
            localFoldersBytes != null && extFoldersBytes == null -> {
                if (external.writeBytes(FOLDERS_FILE, MIME_JSON, localFoldersBytes)) uploaded++ else errors++
            }
            localFoldersBytes == null && extFoldersBytes != null -> {
                if (writeLocalAtomic(localFoldersFile, extFoldersBytes)) {
                    downloaded++; charsChanged = true
                } else {
                    errors++
                }
            }
            localFoldersBytes != null && extFoldersBytes != null -> {
                val localFolders = FolderJsonSerializer.fromJson(localFoldersBytes.toString(Charsets.UTF_8)).getOrDefault(emptyList())
                val extFolders = FolderJsonSerializer.fromJson(extFoldersBytes.toString(Charsets.UTF_8)).getOrDefault(emptyList())
                val mergedMap = linkedMapOf<String, com.savagebuilder.app.model.CharacterFolder>()
                localFolders.forEach { mergedMap[it.id] = it }
                extFolders.forEach { ext ->
                    val existing = mergedMap[ext.id]
                    if (existing == null || ext.updatedAt > existing.updatedAt) {
                        mergedMap[ext.id] = ext
                    }
                }
                val mergedList = mergedMap.values.sortedWith(compareBy({ it.name.lowercase() }, { it.createdAt }))
                val mergedJson = FolderJsonSerializer.toJson(mergedList).toByteArray(Charsets.UTF_8)
                if (mergedList != localFolders) {
                    if (writeLocalAtomic(localFoldersFile, mergedJson)) {
                        downloaded++; charsChanged = true
                    } else {
                        errors++
                    }
                }
                if (mergedList != extFolders) {
                    if (external.writeBytes(FOLDERS_FILE, MIME_JSON, mergedJson)) uploaded++ else errors++
                }
            }
        }

        return DataFolderSyncReport(
            uploaded = uploaded,
            downloaded = downloaded,
            deleted = 0,
            errors = errors,
            charactersChanged = charsChanged,
            modulesChanged = modulesChanged,
            timestampMs = nowMs
        )
    }

    private data class DirStats(val uploaded: Int = 0, val downloaded: Int = 0, val deleted: Int = 0, val errors: Int = 0)

    private data class LocalEntityItem(
        val file: File,
        val bytes: ByteArray,
        val meta: SyncItemMeta
    ) {
        val effectiveTimeMs: Long get() = meta.logicalTimeMs ?: file.lastModified()
    }

    private data class ExternalEntityItem(
        val entry: DataFolderEntry,
        val bytes: ByteArray,
        val meta: SyncItemMeta
    ) {
        val effectiveTimeMs: Long get() = meta.logicalTimeMs ?: entry.lastModifiedMs
    }

    private data class LocalScanResult(
        val itemsById: Map<String, LocalEntityItem>,
        val readErrors: Int
    )

    private data class ExternalScanResult(
        val itemsById: Map<String, ExternalEntityItem>,
        val allNamesById: Map<String, List<String>>,
        val unreadableNames: Set<String>,
        val readErrors: Int
    )

    private fun scanLocalEntities(localDir: File, kind: SyncEntityKind): LocalScanResult {
        var errors = 0
        val byId = linkedMapOf<String, LocalEntityItem>()
        val files = localDir.takeIf { it.isDirectory }
            ?.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") && ExternalDataFolderNaming.isJsonEntityFile(f.name, kind) }
            .orEmpty()
        for (file in files.sortedBy { it.name }) {
            val bytes = runCatching { file.readBytes() }.getOrNull()
            if (bytes == null) {
                errors++
                continue
            }
            val meta = ExternalDataFolderNaming.parseItemMeta(bytes, file.name, kind)
            val candidate = LocalEntityItem(file, bytes, meta)
            val existing = byId[meta.id]
            if (existing == null || candidate.effectiveTimeMs >= existing.effectiveTimeMs) {
                byId[meta.id] = candidate
            }
        }
        return LocalScanResult(byId, errors)
    }

    private fun scanExternalEntities(extDir: DataFolderTreeAdapter, kind: SyncEntityKind): ExternalScanResult {
        var errors = 0
        val byId = linkedMapOf<String, ExternalEntityItem>()
        val allNames = linkedMapOf<String, MutableList<String>>()
        val unreadable = linkedSetOf<String>()
        val entries = extDir.listEntries().filter {
            !it.isDirectory && !it.name.endsWith(".tmp") && ExternalDataFolderNaming.isJsonEntityFile(it.name, kind)
        }
        for (entry in entries.sortedBy { it.name }) {
            val bytes = extDir.readBytes(entry.name)
            if (bytes == null) {
                errors++
                unreadable.add(entry.name)
                continue
            }
            val meta = ExternalDataFolderNaming.parseItemMeta(bytes, entry.name, kind)
            allNames.getOrPut(meta.id) { mutableListOf() }.add(entry.name)
            val candidate = ExternalEntityItem(entry, bytes, meta)
            val existing = byId[meta.id]
            if (existing == null || candidate.effectiveTimeMs >= existing.effectiveTimeMs) {
                byId[meta.id] = candidate
            }
        }
        return ExternalScanResult(byId, allNames, unreadable, errors)
    }

    private fun pushEntityDir(
        localDir: File,
        extDir: DataFolderTreeAdapter,
        kind: SyncEntityKind,
        clearExternalExtras: Boolean
    ): DirStats {
        var uploaded = 0
        var deleted = 0
        val localScan = scanLocalEntities(localDir, kind)
        val extScan = scanExternalEntities(extDir, kind)
        var errors = localScan.readErrors + extScan.readErrors

        val reserved = reservedLowerNamesFor(kind) + extScan.unreadableNames.map { it.lowercase(Locale.ROOT) }
        val namesById = localScan.itemsById.mapValues { it.value.meta.displayName }
        val desiredExtNames = ExternalDataFolderNaming.resolveExternalFileNames(namesById, reserved)
        val activeExtNames = mutableSetOf<String>()

        for ((id, item) in localScan.itemsById) {
            val desiredName = desiredExtNames.getValue(id)
            activeExtNames.add(desiredName)
            if (item.file.name in extScan.unreadableNames) {
                continue
            }
            if (extDir.writeBytes(desiredName, MIME_JSON, item.bytes)) {
                uploaded++
                val oldNames = extScan.allNamesById[id].orEmpty().filter { it != desiredName }
                for (oldName in oldNames) {
                    if (extDir.deleteEntry(oldName)) deleted++ else errors++
                }
            } else {
                errors++
            }
        }

        if (kind == SyncEntityKind.MODULE) {
            val manifestFile = File(localDir, MANIFEST_FILE)
            if (manifestFile.isFile) {
                activeExtNames.add(MANIFEST_FILE)
                val bytes = runCatching { manifestFile.readBytes() }.getOrNull()
                if (bytes != null && extDir.writeBytes(MANIFEST_FILE, MIME_JSON, bytes)) uploaded++ else errors++
            }
        }

        if (clearExternalExtras && errors == 0) {
            extDir.listEntries()
                .filter { !it.isDirectory && it.name !in activeExtNames }
                .forEach { entry ->
                    if (extDir.deleteEntry(entry.name)) deleted++ else errors++
                }
        }
        return DirStats(uploaded = uploaded, deleted = deleted, errors = errors)
    }

    private fun pullEntityDir(
        extDir: DataFolderTreeAdapter,
        localDir: File,
        kind: SyncEntityKind,
        replaceLocalExtras: Boolean
    ): DirStats {
        var downloaded = 0
        var deleted = 0
        val extScan = scanExternalEntities(extDir, kind)
        var errors = extScan.readErrors
        val activeLocalNames = mutableSetOf<String>()

        for ((id, item) in extScan.itemsById) {
            val localName = ExternalDataFolderNaming.localFileNameForId(id)
            activeLocalNames.add(localName)
            if (writeLocalAtomic(File(localDir, localName), item.bytes)) {
                downloaded++
            } else {
                errors++
            }
        }

        if (kind == SyncEntityKind.MODULE) {
            val hasManifest = extDir.listEntries().any { !it.isDirectory && it.name == MANIFEST_FILE }
            if (hasManifest) {
                activeLocalNames.add(MANIFEST_FILE)
                val bytes = extDir.readBytes(MANIFEST_FILE)
                if (bytes != null && writeLocalAtomic(File(localDir, MANIFEST_FILE), bytes)) {
                    downloaded++
                } else {
                    errors++
                }
            }
        }

        if (replaceLocalExtras && errors == 0 && localDir.isDirectory) {
            localDir.listFiles { f -> f.isFile && f.name !in activeLocalNames }?.forEach { file ->
                if (file.delete()) deleted++ else errors++
            }
        }
        return DirStats(downloaded = downloaded, deleted = deleted, errors = errors)
    }

    private fun mergeEntityDir(
        localDir: File,
        extDir: DataFolderTreeAdapter,
        kind: SyncEntityKind
    ): DirStats {
        var uploaded = 0
        var downloaded = 0
        val localScan = scanLocalEntities(localDir, kind)
        val extScan = scanExternalEntities(extDir, kind)
        var errors = localScan.readErrors + extScan.readErrors

        val allIds = (localScan.itemsById.keys + extScan.itemsById.keys).sorted()
        val winnerNames = linkedMapOf<String, String?>()
        for (id in allIds) {
            val local = localScan.itemsById[id]
            val ext = extScan.itemsById[id]
            winnerNames[id] = when {
                local != null && ext != null -> if (ext.effectiveTimeMs > local.effectiveTimeMs) ext.meta.displayName else local.meta.displayName
                local != null -> local.meta.displayName
                else -> ext?.meta?.displayName
            }
        }

        val reserved = reservedLowerNamesFor(kind) + extScan.unreadableNames.map { it.lowercase(Locale.ROOT) }
        val desiredExtNames = ExternalDataFolderNaming.resolveExternalFileNames(winnerNames, reserved)

        for (id in allIds) {
            val local = localScan.itemsById[id]
            val ext = extScan.itemsById[id]
            val desiredName = desiredExtNames.getValue(id)
            when {
                local != null && ext == null -> {
                    if (local.file.name in extScan.unreadableNames) continue
                    if (extDir.writeBytes(desiredName, MIME_JSON, local.bytes)) uploaded++ else errors++
                }
                local == null && ext != null -> {
                    val localTarget = File(localDir, ExternalDataFolderNaming.localFileNameForId(id))
                    if (writeLocalAtomic(localTarget, ext.bytes)) {
                        downloaded++
                        migrateExternalEntityNameIfNeeded(extDir, ext.bytes, desiredName, extScan.allNamesById[id].orEmpty())
                    } else {
                        errors++
                    }
                }
                local != null && ext != null -> {
                    val oldNames = extScan.allNamesById[id].orEmpty()
                    if (local.bytes.contentEquals(ext.bytes)) {
                        migrateExternalEntityNameIfNeeded(extDir, local.bytes, desiredName, oldNames)
                        continue
                    }
                    if (ext.effectiveTimeMs > local.effectiveTimeMs) {
                        if (writeLocalAtomic(local.file, ext.bytes)) {
                            downloaded++
                            migrateExternalEntityNameIfNeeded(extDir, ext.bytes, desiredName, oldNames)
                        } else {
                            errors++
                        }
                    } else if (local.effectiveTimeMs > ext.effectiveTimeMs) {
                        if (extDir.writeBytes(desiredName, MIME_JSON, local.bytes)) {
                            uploaded++
                            oldNames.filter { it != desiredName }.forEach { extDir.deleteEntry(it) }
                        } else {
                            errors++
                        }
                    }
                }
            }
        }

        if (kind == SyncEntityKind.MODULE) {
            val manifestStats = mergeSingleRawFile(File(localDir, MANIFEST_FILE), extDir, MANIFEST_FILE, MIME_JSON)
            uploaded += manifestStats.uploaded
            downloaded += manifestStats.downloaded
            errors += manifestStats.errors
        }
        return DirStats(uploaded = uploaded, downloaded = downloaded, errors = errors)
    }

    private fun migrateExternalEntityNameIfNeeded(
        extDir: DataFolderTreeAdapter,
        bytes: ByteArray,
        desiredName: String,
        existingNamesForId: List<String>
    ) {
        val obsolete = existingNamesForId.filter { it != desiredName }
        if (obsolete.isEmpty()) return
        val hasDesired = desiredName in existingNamesForId
        val ready = hasDesired || extDir.writeBytes(desiredName, MIME_JSON, bytes)
        if (ready) {
            obsolete.forEach { extDir.deleteEntry(it) }
        }
    }

    private fun mergeRawDir(localDir: File, extDir: DataFolderTreeAdapter, mimeType: String): DirStats {
        var uploaded = 0
        var downloaded = 0
        var errors = 0
        val localFiles = localDir.takeIf { it.isDirectory }
            ?.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") }
            ?.associateBy { it.name }
            .orEmpty()
        val extEntries = extDir.listEntries()
            .filter { !it.isDirectory && !it.name.endsWith(".tmp") }
            .associateBy { it.name }

        for (name in (localFiles.keys + extEntries.keys).sorted()) {
            val stats = mergeSingleRawFile(localFiles[name] ?: File(localDir, name), extDir, name, mimeType, extEntries[name])
            uploaded += stats.uploaded
            downloaded += stats.downloaded
            errors += stats.errors
        }
        return DirStats(uploaded = uploaded, downloaded = downloaded, errors = errors)
    }

    private fun mergeSingleRawFile(
        localFile: File,
        extDir: DataFolderTreeAdapter,
        fileName: String,
        mimeType: String,
        knownExtEntry: DataFolderEntry? = extDir.listEntries().firstOrNull { !it.isDirectory && it.name == fileName }
    ): DirStats {
        val hasLocal = localFile.isFile
        val hasExt = knownExtEntry != null
        return when {
            hasLocal && !hasExt -> {
                val bytes = runCatching { localFile.readBytes() }.getOrNull()
                if (bytes != null && extDir.writeBytes(fileName, mimeType, bytes)) DirStats(uploaded = 1) else DirStats(errors = 1)
            }
            !hasLocal && hasExt -> {
                val bytes = extDir.readBytes(fileName)
                if (bytes != null && writeLocalAtomic(localFile, bytes)) DirStats(downloaded = 1) else DirStats(errors = 1)
            }
            hasLocal && hasExt -> {
                val localBytes = runCatching { localFile.readBytes() }.getOrNull() ?: return DirStats(errors = 1)
                val extBytes = extDir.readBytes(fileName) ?: return DirStats(errors = 1)
                if (localBytes.contentEquals(extBytes)) return DirStats()
                val localTime = localFile.lastModified()
                val extTime = knownExtEntry?.lastModifiedMs ?: 0L
                when {
                    extTime > localTime -> if (writeLocalAtomic(localFile, extBytes)) DirStats(downloaded = 1) else DirStats(errors = 1)
                    localTime > extTime -> if (extDir.writeBytes(fileName, mimeType, localBytes)) DirStats(uploaded = 1) else DirStats(errors = 1)
                    else -> DirStats()
                }
            }
            else -> DirStats()
        }
    }

    private fun pushRawDir(
        localDir: File,
        extDir: DataFolderTreeAdapter,
        mimeType: String,
        clearExternalExtras: Boolean
    ): DirStats {
        var uploaded = 0
        var deleted = 0
        var errors = 0
        val localFiles = localDir.takeIf { it.isDirectory }
            ?.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") }
            .orEmpty()
        val localNames = localFiles.mapTo(HashSet()) { it.name }
        for (file in localFiles) {
            val bytes = runCatching { file.readBytes() }.getOrNull()
            if (bytes != null && extDir.writeBytes(file.name, mimeType, bytes)) uploaded++ else errors++
        }
        if (clearExternalExtras && errors == 0) {
            extDir.listEntries()
                .filter { !it.isDirectory && it.name !in localNames }
                .forEach { entry ->
                    if (extDir.deleteEntry(entry.name)) deleted++ else errors++
                }
        }
        return DirStats(uploaded = uploaded, deleted = deleted, errors = errors)
    }

    private fun pullRawDir(
        extDir: DataFolderTreeAdapter,
        localDir: File,
        replaceLocalExtras: Boolean
    ): DirStats {
        var downloaded = 0
        var deleted = 0
        var errors = 0
        val extEntries = extDir.listEntries().filter { !it.isDirectory && !it.name.endsWith(".tmp") }
        val extNames = extEntries.mapTo(HashSet()) { it.name }
        for (entry in extEntries) {
            val bytes = extDir.readBytes(entry.name)
            if (bytes != null && writeLocalAtomic(File(localDir, entry.name), bytes)) downloaded++ else errors++
        }
        if (replaceLocalExtras && errors == 0 && localDir.isDirectory) {
            localDir.listFiles { f -> f.isFile && f.name !in extNames }?.forEach { file ->
                if (file.delete()) deleted++ else errors++
            }
        }
        return DirStats(downloaded = downloaded, deleted = deleted, errors = errors)
    }

    private fun reservedLowerNamesFor(kind: SyncEntityKind): Set<String> =
        if (kind == SyncEntityKind.MODULE) setOf(MANIFEST_FILE.lowercase(Locale.ROOT)) else emptySet()

    private data class PathMapping(
        val extSubdir: String?,
        val fileName: String,
        val mimeType: String,
        val kind: SyncEntityKind
    )

    private fun mapLocalRelativePath(localRelativePath: String): PathMapping? {
        val clean = localRelativePath.replace('\\', '/').trimStart('/')
        return when {
            clean == FOLDERS_FILE -> PathMapping(null, FOLDERS_FILE, MIME_JSON, SyncEntityKind.RAW)
            clean.startsWith("$LOCAL_CHARACTERS_DIR/") -> {
                val name = clean.removePrefix("$LOCAL_CHARACTERS_DIR/")
                if (name.isBlank() || '/' in name) null else PathMapping(EXT_CHARACTERS_DIR, name, MIME_JSON, SyncEntityKind.CHARACTER)
            }
            clean.startsWith("$LOCAL_PORTRAITS_DIR/") -> {
                val name = clean.removePrefix("$LOCAL_PORTRAITS_DIR/")
                if (name.isBlank() || '/' in name) null else PathMapping(EXT_PORTRAITS_DIR, name, MIME_JPEG, SyncEntityKind.RAW)
            }
            clean.startsWith("$LOCAL_MODULES_DIR/") -> {
                val name = clean.removePrefix("$LOCAL_MODULES_DIR/")
                if (name.isBlank() || '/' in name) null else PathMapping(EXT_MODULES_DIR, name, MIME_JSON, SyncEntityKind.MODULE)
            }
            else -> null
        }
    }

    private fun writeLocalAtomic(target: File, bytes: ByteArray): Boolean = runCatching {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(parent, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
        true
    }.getOrDefault(false)
}
