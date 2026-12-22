package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Replacement for [kotlin.runCatching] inside suspend functions and coroutine workflows
 * so structured concurrency cancellation signals are never swallowed.
 */
inline fun <R> runCancellableCatching(block: () -> R): Result<R> {
    return try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        Result.failure(t)
    }
}

/**
 * Zero-dependency pre-parse and structural guardrails for untrusted JSON payloads.
 * Checks UTF-8 byte length, container nesting depth, and approximate node count
 * before DOM allocation (`JSONObject(raw)`) to prevent stack overflow and OOM DoS.
 */
object SnapshotJsonGuard {
    const val MAX_CHARACTER_JSON_BYTES = 12_000_000
    const val MAX_CHARACTER_JSON_DEPTH = 32
    const val MAX_CHARACTER_JSON_NODES = 60_000

    const val MAX_SNAPSHOT_JSON_BYTES = 180_000
    const val MAX_SNAPSHOT_NODES = 10_000
    const val MAX_TRAIT_SNAPSHOTS_JSON_BYTES = 300_000
    const val MAX_TRAIT_SNAPSHOTS_NODES = 18_000

    fun checkRawJsonLimits(
        raw: String,
        maxBytes: Int = MAX_CHARACTER_JSON_BYTES,
        maxDepth: Int = MAX_CHARACTER_JSON_DEPTH,
        maxNodes: Int = MAX_CHARACTER_JSON_NODES
    ): Boolean {
        // Quick lower-bound check: every UTF-16 char produces at least 1 UTF-8 byte
        // except the trailing half of a surrogate pair (pair = 2 chars -> 4 bytes).
        if (raw.length > maxBytes) return false

        var bytes = 0L
        var depth = 0
        var nodes = 0
        var inString = false
        var escaped = false
        var i = 0
        val len = raw.length

        while (i < len) {
            val ch = raw[i]
            val code = ch.code
            when {
                code < 0x80 -> bytes += 1
                code < 0x800 -> bytes += 2
                Character.isHighSurrogate(ch) && i + 1 < len && Character.isLowSurrogate(raw[i + 1]) -> {
                    bytes += 4
                    i++
                    if (bytes > maxBytes) return false
                    if (inString) escaped = false
                    i++
                    continue
                }
                else -> bytes += 3
            }
            if (bytes > maxBytes) return false

            if (inString) {
                when {
                    escaped -> escaped = false
                    ch == '\\' -> escaped = true
                    ch == '"' -> inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{', '[' -> {
                        depth++
                        nodes++
                        if (depth > maxDepth || nodes > maxNodes) return false
                    }
                    '}', ']' -> {
                        depth--
                        if (depth < 0) return false
                    }
                    ',', ':' -> {
                        nodes++
                        if (nodes > maxNodes) return false
                    }
                }
            }
            i++
        }
        return !inString && depth == 0
    }

    fun checkStructureLimits(
        value: Any?,
        maxDepth: Int,
        maxNodes: Int
    ): Boolean {
        val counter = intArrayOf(0)
        return checkNode(value, depth = 0, maxDepth = maxDepth, counter = counter, maxNodes = maxNodes)
    }

    private fun checkNode(
        value: Any?,
        depth: Int,
        maxDepth: Int,
        counter: IntArray,
        maxNodes: Int
    ): Boolean {
        if (depth > maxDepth) return false
        counter[0]++
        if (counter[0] > maxNodes) return false
        return when (value) {
            is JSONObject -> {
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (!checkNode(value.opt(key), depth + 1, maxDepth, counter, maxNodes)) return false
                }
                true
            }
            is JSONArray -> {
                for (i in 0 until value.length()) {
                    if (!checkNode(value.opt(i), depth + 1, maxDepth, counter, maxNodes)) return false
                }
                true
            }
            is Double -> value.isFinite()
            is Float -> value.isFinite()
            else -> true
        }
    }

    fun utf8ByteLength(text: String): Long {
        var bytes = 0L
        var i = 0
        val len = text.length
        while (i < len) {
            val ch = text[i]
            val code = ch.code
            when {
                code < 0x80 -> bytes += 1
                code < 0x800 -> bytes += 2
                Character.isHighSurrogate(ch) && i + 1 < len && Character.isLowSurrogate(rawChar(text, i + 1)) -> {
                    bytes += 4
                    i++
                }
                else -> bytes += 3
            }
            i++
        }
        return bytes
    }

    private fun rawChar(text: String, idx: Int): Char = text[idx]
}

/**
 * Shared JSON conversion, sanitization, canonical hashing, badge resolution, and
 * human-readable requirement formatting utilities for ancestry and trait snapshots.
 */
object SnapshotJsonCodec {
    private const val MAX_SANITIZE_DEPTH = 14

    fun safeOptString(obj: JSONObject, key: String, fallback: String = ""): String {
        if (!obj.has(key) || obj.isNull(key)) return fallback
        return obj.optString(key, fallback)
    }

    fun safeOptString(arr: JSONArray, index: Int, fallback: String = ""): String {
        if (index < 0 || index >= arr.length() || arr.isNull(index)) return fallback
        return arr.optString(index, fallback)
    }

    fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k)
            map[k] = if (v == JSONObject.NULL) null else jsonValueToAny(v)
        }
        return map
    }

    fun jsonValueToAny(v: Any?): Any? = when (v) {
        is JSONObject -> jsonObjectToMap(v)
        is JSONArray -> List(v.length()) { i ->
            val elem = v.opt(i)
            if (elem == JSONObject.NULL) null else jsonValueToAny(elem)
        }
        is Double -> normalizeDouble(v)
        is Float -> normalizeFloat(v)
        else -> v
    }

    fun sanitizeMap(
        map: Map<String, Any?>,
        maxStringLength: Int,
        maxListEntries: Int
    ): Map<String, Any?> = sanitizeMapDepth(map, maxStringLength, maxListEntries, depth = 0)

    private fun sanitizeMapDepth(
        map: Map<String, Any?>,
        maxStringLength: Int,
        maxListEntries: Int,
        depth: Int
    ): Map<String, Any?> {
        if (depth > MAX_SANITIZE_DEPTH) return emptyMap()
        return map.mapValues { (_, v) ->
            sanitizeValue(v, maxStringLength, maxListEntries, depth + 1)
        }
    }

    private fun sanitizeValue(
        value: Any?,
        maxStringLength: Int,
        maxListEntries: Int,
        depth: Int
    ): Any? {
        if (depth > MAX_SANITIZE_DEPTH) return null
        return when (value) {
            is String -> value.take(maxStringLength)
            is Double -> normalizeDouble(value)
            is Float -> normalizeFloat(value)
            is Map<*, *> -> {
                val out = linkedMapOf<String, Any?>()
                value.entries.forEach { (k, v) ->
                    val safeKey = k?.toString()?.take(maxStringLength) ?: return@forEach
                    out[safeKey] = sanitizeValue(v, maxStringLength, maxListEntries, depth + 1)
                }
                out
            }
            is List<*> -> value.take(maxListEntries).map { elem ->
                sanitizeValue(elem, maxStringLength, maxListEntries, depth + 1)
            }
            else -> value
        }
    }

    fun sortMapRecursively(value: Any?): Any? = when (value) {
        is Map<*, *> -> {
            val sorted = linkedMapOf<String, Any?>()
            value.entries
                .map { it.key.toString() to sortMapRecursively(it.value) }
                .sortedBy { it.first }
                .forEach { (k, v) -> sorted[k] = v }
            sorted
        }
        is List<*> -> value.map(::sortMapRecursively)
        is Double -> normalizeDouble(value)
        is Float -> normalizeFloat(value)
        else -> value
    }

    fun toJsonValue(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is Double -> {
            require(value.isFinite()) { "Non-finite Double in snapshot JSON" }
            if (value == 0.0) 0.0 else value
        }
        is Float -> {
            require(value.isFinite()) { "Non-finite Float in snapshot JSON" }
            if (value == 0f) 0f else value
        }
        is Map<*, *> -> JSONObject().apply {
            value.forEach { (k, v) -> put(k.toString(), toJsonValue(v)) }
        }
        is List<*> -> JSONArray().apply {
            value.forEach { put(toJsonValue(it)) }
        }
        else -> value
    }

    fun sha256Hex(canonical: String, byteCount: Int = 16): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.take(byteCount).joinToString("") { "%02x".format(it) }
    }

    fun hashCanonicalMap(map: Map<String, Any?>): String {
        val canonical = toJsonValue(sortMapRecursively(map)).toString()
        return sha256Hex(canonical)
    }

    fun toModuleBadgeInfo(
        sourceModuleId: String?,
        sourceModuleName: String?,
        sourceBadgeText: String?,
        sourceBadgeColorHex: String?
    ): ModuleBadgeInfo? {
        val badgeText = sourceBadgeText?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val moduleId = sourceModuleId?.trim()?.takeIf { it.isNotBlank() } ?: "embedded"
        val moduleName = sourceModuleName?.trim()?.takeIf { it.isNotBlank() } ?: badgeText
        val color = CustomBadgeColors.normalizeHexColor(sourceBadgeColorHex.orEmpty())
            ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX
        return ModuleBadgeInfo(
            moduleId = moduleId,
            moduleName = moduleName,
            badgeText = CustomBadgeColors.sanitizeBadgeText(badgeText),
            badgeColorHex = color
        )
    }

    fun formatEdgeRequirement(
        req: EdgeRequirement,
        lang: AppLanguage = AppLanguageHolder.current
    ): String = when (req) {
        EdgeRequirement.WildCardReq -> LocalizationCatalog.tr(
            key = "model_trait_wildcard",
            defaultEn = "Wild Card",
            legacyRu = "Дикая карта",
            lang = lang
        )
        is EdgeRequirement.RankReq -> req.minRank.title(lang)
        is EdgeRequirement.AttrReq -> "${req.attr.title(lang)} ${SwadeDie.formatSides(req.minDie)}+"
        is EdgeRequirement.SkillReq -> {
            val skillLabel = SwadeCatalog.skillById(req.skillId)?.name(lang) ?: req.skillId.substringAfter(':')
            "$skillLabel ${SwadeDie.formatSides(req.minDie)}+"
        }
        is EdgeRequirement.EdgeReq -> {
            val edgeLabel = SwadeCatalog.edgeById(req.edgeId)?.name(lang) ?: req.edgeId.substringAfter(':')
            if (lang == AppLanguage.RU) "Черта «$edgeLabel»" else "Edge \"$edgeLabel\""
        }
        is EdgeRequirement.HindranceReq -> {
            val hindLabel = SwadeCatalog.hindranceById(req.hindranceId)?.name(lang) ?: req.hindranceId.substringAfter(':')
            if (lang == AppLanguage.RU) "Изъян «$hindLabel»" else "Hindrance \"$hindLabel\""
        }
        is EdgeRequirement.OrReq -> {
            val sep = LocalizationCatalog.tr("model_prereq_or_sep", " or ", " или ", lang)
            "(${req.children.joinToString(sep) { formatEdgeRequirement(it, lang) }})"
        }
    }

    private fun normalizeDouble(v: Double): Double {
        require(v.isFinite()) { "Non-finite Double in snapshot JSON" }
        return if (v == 0.0) 0.0 else v
    }

    private fun normalizeFloat(v: Float): Float {
        require(v.isFinite()) { "Non-finite Float in snapshot JSON" }
        return if (v == 0f) 0f else v
    }
}
