package com.savagebuilder.app.data

import org.json.JSONObject
import java.io.File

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
    const val MANIFEST_FILE = "manifest.json"

    const val EXT_CHARACTERS_DIR = "characters"
    const val EXT_PORTRAITS_DIR = "portraits"
    const val EXT_MODULES_DIR = "modules"

    private const val MIME_JSON = "application/json"
    private const val MIME_JPEG = "image/jpeg"

    fun inspect(localRoot: File, external: DataFolderTreeAdapter): DataFolderInspection {
        val localChars = File(localRoot, LOCAL_CHARACTERS_DIR)
            .listFiles { _, name -> name.endsWith(".json") }?.size ?: 0
        val extChars = external.findSubdir(EXT_CHARACTERS_DIR)
            ?.listEntries()
            ?.count { !it.isDirectory && it.name.endsWith(".json") } ?: 0

        val localModules = File(localRoot, LOCAL_MODULES_DIR)
            .listFiles { _, name -> name.endsWith(".json") && name != MANIFEST_FILE }?.size ?: 0
        val extModules = external.findSubdir(EXT_MODULES_DIR)
            ?.listEntries()
            ?.count { !it.isDirectory && it.name.endsWith(".json") && it.name != MANIFEST_FILE } ?: 0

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
        return targetDir.writeBytes(mapping.fileName, mapping.mimeType, bytes)
    }

    fun deleteRelativeFile(
        external: DataFolderTreeAdapter,
        localRelativePath: String
    ): Boolean {
        val mapping = mapLocalRelativePath(localRelativePath) ?: return false
        val targetDir = if (mapping.extSubdir == null) external else external.findSubdir(mapping.extSubdir) ?: return true
        return targetDir.deleteEntry(mapping.fileName)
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
            val res = pushDir(File(localRoot, LOCAL_CHARACTERS_DIR), extChars, MIME_JSON, clearExternalExtras)
            uploaded += res.first; deleted += res.second; errors += res.third
        } else {
            errors++
        }

        val extPortraits = external.ensureSubdir(EXT_PORTRAITS_DIR)
        if (extPortraits != null) {
            val res = pushDir(File(localRoot, LOCAL_PORTRAITS_DIR), extPortraits, MIME_JPEG, clearExternalExtras)
            uploaded += res.first; deleted += res.second; errors += res.third
        } else {
            errors++
        }

        val extModules = external.ensureSubdir(EXT_MODULES_DIR)
        if (extModules != null) {
            val res = pushDir(File(localRoot, LOCAL_MODULES_DIR), extModules, MIME_JSON, clearExternalExtras)
            uploaded += res.first; deleted += res.second; errors += res.third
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
        } else if (clearExternalExtras && external.listEntries().any { !it.isDirectory && it.name == FOLDERS_FILE }) {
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
            val res = pullDir(extChars, File(localRoot, LOCAL_CHARACTERS_DIR), replaceLocalExtras)
            downloaded += res.first; deleted += res.second; errors += res.third
            if (res.first > 0 || res.second > 0) charsChanged = true
        }

        val extPortraits = external.findSubdir(EXT_PORTRAITS_DIR)
        if (extPortraits != null) {
            val res = pullDir(extPortraits, File(localRoot, LOCAL_PORTRAITS_DIR), replaceLocalExtras)
            downloaded += res.first; deleted += res.second; errors += res.third
            if (res.first > 0 || res.second > 0) {
                charsChanged = true
                PortraitBitmapCache.clear()
            }
        }

        val extModules = external.findSubdir(EXT_MODULES_DIR)
        if (extModules != null) {
            val res = pullDir(extModules, File(localRoot, LOCAL_MODULES_DIR), replaceLocalExtras)
            downloaded += res.first; deleted += res.second; errors += res.third
            if (res.first > 0 || res.second > 0) modulesChanged = true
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
            val res = mergeDir(
                localDir = File(localRoot, LOCAL_CHARACTERS_DIR),
                extDir = extChars,
                mimeType = MIME_JSON,
                extractLogicalTimeMs = ::extractCharacterUpdatedAt
            )
            uploaded += res.uploaded; downloaded += res.downloaded; errors += res.errors
            if (res.downloaded > 0) charsChanged = true
        } else {
            errors++
        }

        val extPortraits = external.ensureSubdir(EXT_PORTRAITS_DIR)
        if (extPortraits != null) {
            val res = mergeDir(
                localDir = File(localRoot, LOCAL_PORTRAITS_DIR),
                extDir = extPortraits,
                mimeType = MIME_JPEG,
                extractLogicalTimeMs = { null }
            )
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
            val res = mergeDir(
                localDir = File(localRoot, LOCAL_MODULES_DIR),
                extDir = extModules,
                mimeType = MIME_JSON,
                extractLogicalTimeMs = { bytes ->
                    extractModuleTimestamp(bytes)
                }
            )
            uploaded += res.uploaded; downloaded += res.downloaded; errors += res.errors
            if (res.downloaded > 0) modulesChanged = true
        } else {
            errors++
        }

        // Merge folders.json by latest modification time or union of folder IDs.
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
                val changedLocal = mergedList != localFolders
                val changedExt = mergedList != extFolders
                if (changedLocal) {
                    if (writeLocalAtomic(localFoldersFile, mergedJson)) {
                        downloaded++; charsChanged = true
                    } else {
                        errors++
                    }
                }
                if (changedExt) {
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

    private data class DirMergeResult(val uploaded: Int, val downloaded: Int, val errors: Int)

    private fun mergeDir(
        localDir: File,
        extDir: DataFolderTreeAdapter,
        mimeType: String,
        extractLogicalTimeMs: (ByteArray) -> Long?
    ): DirMergeResult {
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

        val allNames = (localFiles.keys + extEntries.keys).sorted()
        for (name in allNames) {
            val localFile = localFiles[name]
            val extEntry = extEntries[name]
            when {
                localFile != null && extEntry == null -> {
                    val bytes = runCatching { localFile.readBytes() }.getOrNull()
                    if (bytes != null && extDir.writeBytes(name, mimeType, bytes)) uploaded++ else errors++
                }
                localFile == null && extEntry != null -> {
                    val bytes = extDir.readBytes(name)
                    if (bytes != null && writeLocalAtomic(File(localDir, name), bytes)) {
                        downloaded++
                    } else {
                        errors++
                    }
                }
                localFile != null && extEntry != null -> {
                    val localBytes = runCatching { localFile.readBytes() }.getOrNull()
                    if (localBytes == null) {
                        errors++
                        continue
                    }
                    val extBytes = extDir.readBytes(name)
                    if (extBytes == null) {
                        errors++
                        continue
                    }
                    if (localBytes.contentEquals(extBytes)) continue
                    val localTime = extractLogicalTimeMs(localBytes) ?: localFile.lastModified()
                    val extTime = extractLogicalTimeMs(extBytes) ?: extEntry.lastModifiedMs
                    if (extTime > localTime) {
                        if (writeLocalAtomic(localFile, extBytes)) downloaded++ else errors++
                    } else if (localTime > extTime) {
                        if (extDir.writeBytes(name, mimeType, localBytes)) uploaded++ else errors++
                    }
                }
            }
        }
        return DirMergeResult(uploaded, downloaded, errors)
    }

    private fun pushDir(
        localDir: File,
        extDir: DataFolderTreeAdapter,
        mimeType: String,
        clearExternalExtras: Boolean
    ): Triple<Int, Int, Int> {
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
        if (clearExternalExtras) {
            extDir.listEntries()
                .filter { !it.isDirectory && it.name !in localNames }
                .forEach { entry ->
                    if (extDir.deleteEntry(entry.name)) deleted++ else errors++
                }
        }
        return Triple(uploaded, deleted, errors)
    }

    private fun pullDir(
        extDir: DataFolderTreeAdapter,
        localDir: File,
        replaceLocalExtras: Boolean
    ): Triple<Int, Int, Int> {
        var downloaded = 0
        var deleted = 0
        var errors = 0
        val extEntries = extDir.listEntries().filter { !it.isDirectory && !it.name.endsWith(".tmp") }
        val extNames = extEntries.mapTo(HashSet()) { it.name }
        for (entry in extEntries) {
            val bytes = extDir.readBytes(entry.name)
            if (bytes != null && writeLocalAtomic(File(localDir, entry.name), bytes)) downloaded++ else errors++
        }
        if (replaceLocalExtras && localDir.isDirectory) {
            localDir.listFiles { f -> f.isFile && f.name !in extNames }?.forEach { file ->
                if (file.delete()) deleted++ else errors++
            }
        }
        return Triple(downloaded, deleted, errors)
    }

    private data class PathMapping(
        val extSubdir: String?,
        val fileName: String,
        val mimeType: String
    )

    private fun mapLocalRelativePath(localRelativePath: String): PathMapping? {
        val clean = localRelativePath.replace('\\', '/').trimStart('/')
        return when {
            clean == FOLDERS_FILE -> PathMapping(null, FOLDERS_FILE, MIME_JSON)
            clean.startsWith("$LOCAL_CHARACTERS_DIR/") -> {
                val name = clean.removePrefix("$LOCAL_CHARACTERS_DIR/")
                if (name.isBlank() || '/' in name) null else PathMapping(EXT_CHARACTERS_DIR, name, MIME_JSON)
            }
            clean.startsWith("$LOCAL_PORTRAITS_DIR/") -> {
                val name = clean.removePrefix("$LOCAL_PORTRAITS_DIR/")
                if (name.isBlank() || '/' in name) null else PathMapping(EXT_PORTRAITS_DIR, name, MIME_JPEG)
            }
            clean.startsWith("$LOCAL_MODULES_DIR/") -> {
                val name = clean.removePrefix("$LOCAL_MODULES_DIR/")
                if (name.isBlank() || '/' in name) null else PathMapping(EXT_MODULES_DIR, name, MIME_JSON)
            }
            else -> null
        }
    }

    private fun extractCharacterUpdatedAt(bytes: ByteArray): Long? = runCatching {
        val obj = JSONObject(bytes.toString(Charsets.UTF_8))
        val updated = obj.optLong("updatedAt", 0L)
        val created = obj.optLong("createdAt", 0L)
        maxOf(updated, created).takeIf { it > 0L }
    }.getOrNull()

    private fun extractModuleTimestamp(bytes: ByteArray): Long? = runCatching {
        val obj = JSONObject(bytes.toString(Charsets.UTF_8))
        val meta = obj.optJSONObject("metadata") ?: obj
        meta.optLong("importedAt", 0L).takeIf { it > 0L }
    }.getOrNull()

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
