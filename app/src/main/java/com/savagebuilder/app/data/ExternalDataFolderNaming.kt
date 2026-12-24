package com.savagebuilder.app.data

import org.json.JSONObject
import java.util.Locale

internal enum class SyncEntityKind {
    CHARACTER,
    MODULE,
    RAW
}

internal data class SyncItemMeta(
    val id: String,
    val displayName: String?,
    val logicalTimeMs: Long?
)

internal object ExternalDataFolderNaming {
    const val MANIFEST_FILE = "manifest.json"
    private const val MAX_BASE_NAME_LENGTH = 60
    private val INVALID_FILENAME_CHARS = Regex("""[<>:"/\\|?*\u0000-\u001F\u007F]""")
    private val MULTI_WHITESPACE = Regex("""\s+""")
    private val NON_ID_SAFE_CHARS = Regex("""[^a-zA-Z0-9_-]""")
    private val RESERVED_WINDOWS_NAMES = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    )

    fun isJsonEntityFile(name: String, kind: SyncEntityKind): Boolean =
        when (kind) {
            SyncEntityKind.CHARACTER -> name.endsWith(".json", ignoreCase = true)
            SyncEntityKind.MODULE -> name.endsWith(".json", ignoreCase = true) && name != MANIFEST_FILE
            SyncEntityKind.RAW -> false
        }

    fun localFileNameForId(id: String): String {
        val safeId = id.replace(NON_ID_SAFE_CHARS, "_").ifBlank { "item" }
        return "$safeId.json"
    }

    fun parseItemMeta(
        bytes: ByteArray,
        fallbackFileName: String,
        kind: SyncEntityKind
    ): SyncItemMeta {
        val fallbackId = fallbackFileName.removeSuffix(".json").ifBlank { "item" }
        val obj = runCatching {
            JSONObject(bytes.toString(Charsets.UTF_8))
        }.getOrNull() ?: return SyncItemMeta(id = fallbackId, displayName = null, logicalTimeMs = null)

        return when (kind) {
            SyncEntityKind.CHARACTER -> {
                val id = obj.optString("id").trim().ifBlank { fallbackId }
                val name = obj.optString("name").trim().ifBlank { null }
                val updated = obj.optLong("updatedAt", 0L)
                val created = obj.optLong("createdAt", 0L)
                val logicalTime = maxOf(updated, created).takeIf { it > 0L }
                SyncItemMeta(id = id, displayName = name, logicalTimeMs = logicalTime)
            }
            SyncEntityKind.MODULE -> {
                val header = obj.optJSONObject("module") ?: obj.optJSONObject("metadata") ?: obj
                val id = header.optString("id").trim()
                    .ifBlank { obj.optString("id").trim() }
                    .ifBlank { fallbackId }
                val name = header.optString("name").trim()
                    .ifBlank { header.optString("languageName").trim() }
                    .ifBlank { obj.optString("name").trim() }
                    .ifBlank { null }
                val logicalTime = header.optLong("importedAt", 0L).takeIf { it > 0L }
                SyncItemMeta(id = id, displayName = name, logicalTimeMs = logicalTime)
            }
            SyncEntityKind.RAW -> SyncItemMeta(id = fallbackFileName, displayName = null, logicalTimeMs = null)
        }
    }

    fun sanitizeDisplayBaseName(rawName: String?, fallbackId: String): String {
        val fallback = fallbackId.replace(INVALID_FILENAME_CHARS, "_")
            .trim(' ', '.')
            .ifBlank { "item" }
            .take(MAX_BASE_NAME_LENGTH)
        val cleaned = rawName.orEmpty()
            .replace(INVALID_FILENAME_CHARS, " ")
            .replace(MULTI_WHITESPACE, " ")
            .trim(' ', '.')
            .take(MAX_BASE_NAME_LENGTH)
            .trim(' ', '.')
            .ifBlank { fallback }
        return if (cleaned.uppercase(Locale.ROOT) in RESERVED_WINDOWS_NAMES) {
            "${cleaned}_"
        } else {
            cleaned
        }
    }

    fun resolveExternalFileNames(
        items: Map<String, String?>,
        reservedLowerNames: Set<String> = emptySet()
    ): Map<String, String> {
        val baseById = linkedMapOf<String, String>()
        val groups = linkedMapOf<String, MutableList<String>>()
        for (id in items.keys.sorted()) {
            val base = sanitizeDisplayBaseName(items[id], id)
            baseById[id] = base
            val key = base.lowercase(Locale.ROOT)
            groups.getOrPut(key) { mutableListOf() }.add(id)
        }

        val usedLower = reservedLowerNames.toMutableSet()
        val result = linkedMapOf<String, String>()
        for ((key, ids) in groups) {
            if (ids.size == 1 && "$key.json" !in usedLower) {
                val id = ids.first()
                val fileName = "${baseById.getValue(id)}.json"
                result[id] = fileName
                usedLower.add(fileName.lowercase(Locale.ROOT))
            } else {
                for (id in ids) {
                    val base = baseById.getValue(id)
                    val shortCandidate = "$base (${shortIdSuffix(id)}).json"
                    val fileName = if (shortCandidate.lowercase(Locale.ROOT) !in usedLower) {
                        shortCandidate
                    } else {
                        val safeFull = id.replace(NON_ID_SAFE_CHARS, "_").ifBlank { "item" }.take(24)
                        var candidate = "$base ($safeFull).json"
                        var counter = 2
                        while (candidate.lowercase(Locale.ROOT) in usedLower) {
                            candidate = "$base ($safeFull-$counter).json"
                            counter++
                        }
                        candidate
                    }
                    result[id] = fileName
                    usedLower.add(fileName.lowercase(Locale.ROOT))
                }
            }
        }
        return result
    }

    private fun shortIdSuffix(id: String): String {
        val compact = id.replace(Regex("[^a-zA-Z0-9]"), "").lowercase(Locale.ROOT)
        return if (compact.length >= 6) {
            compact.take(6)
        } else {
            val hex = (id.hashCode().toLong() and 0xFFFFFFL).toString(16).padStart(6, '0')
            compact.ifBlank { hex }
        }
    }
}
