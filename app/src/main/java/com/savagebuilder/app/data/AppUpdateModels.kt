package com.savagebuilder.app.data

import org.json.JSONObject
import java.util.Locale

data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: List<String> = emptyList()
) : Comparable<SemVer> {

    override fun compareTo(other: SemVer): Int {
        val majorCmp = major.compareTo(other.major)
        if (majorCmp != 0) return majorCmp
        val minorCmp = minor.compareTo(other.minor)
        if (minorCmp != 0) return minorCmp
        val patchCmp = patch.compareTo(other.patch)
        if (patchCmp != 0) return patchCmp

        // Per SemVer 2.0.0: a version without pre-release has higher precedence than one with pre-release.
        if (preRelease.isEmpty() && other.preRelease.isEmpty()) return 0
        if (preRelease.isEmpty()) return 1
        if (other.preRelease.isEmpty()) return -1

        val maxLen = minOf(preRelease.size, other.preRelease.size)
        for (i in 0 until maxLen) {
            val a = preRelease[i]
            val b = other.preRelease[i]
            if (a == b) continue
            val aNum = a.toLongOrNull()
            val bNum = b.toLongOrNull()
            return when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1 // Numeric identifiers always have lower precedence than non-numeric.
                bNum != null -> 1
                else -> a.compareTo(b)
            }
        }
        return preRelease.size.compareTo(other.preRelease.size)
    }

    fun formatCanonical(): String {
        val core = "$major.$minor.$patch"
        return if (preRelease.isEmpty()) core else "$core-${preRelease.joinToString(".")}"
    }

    companion object {
        private val SEMVER_REGEX = Regex(
            """^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$"""
        )

        fun parse(raw: String?): SemVer? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            val match = SEMVER_REGEX.matchEntire(trimmed) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val patch = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val pre = match.groupValues[4]
                .takeIf { it.isNotEmpty() }
                ?.split('.')
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            return SemVer(major, minor, patch, pre)
        }

        fun normalizeDisplayVersion(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            return if (trimmed.startsWith("v", ignoreCase = true) && trimmed.length > 1 && trimmed[1].isDigit()) {
                trimmed.substring(1)
            } else {
                trimmed
            }
        }

        fun isNewer(candidateRaw: String?, currentRaw: String?): Boolean {
            val candidate = parse(candidateRaw) ?: return false
            val current = parse(currentRaw) ?: return false
            return candidate > current
        }
    }
}

enum class Sha256Source {
    GITHUB_DIGEST,
    RELEASE_BODY,
    NONE
}

data class ApkAssetInfo(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha256Hex: String?,
    val sha256Source: Sha256Source
)

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val isPrerelease: Boolean,
    val apkAsset: ApkAssetInfo?
) {
    val parsedVersion: SemVer?
        get() = SemVer.parse(tagName) ?: SemVer.parse(versionName)
}

data class UpdateCacheState(
    val lastCheckEpochMs: Long = 0L,
    val etag: String? = null,
    val lastModified: String? = null,
    val cachedReleaseJson: String? = null,
    val cachedChannel: String? = null,
    val rateLimitResetEpochMs: Long = 0L,
    val dismissedVersion: String? = null
) {
    companion object {
        const val CHANNEL_STABLE = "stable"
        const val CHANNEL_ALL = "all"
    }
}

enum class UpdateErrorKind {
    NO_INTERNET,
    RATE_LIMITED,
    FORBIDDEN,
    REPO_NOT_FOUND,
    NO_STABLE_RELEASE,
    SERVER_ERROR,
    INVALID_RESPONSE,
    NO_APK_ASSET,
    INSECURE_URL,
    DOWNLOAD_FAILED,
    SIZE_MISMATCH,
    SHA256_MISMATCH,
    PACKAGE_MISMATCH,
    SIGNATURE_MISMATCH,
    DOWNGRADE_BLOCKED,
    INVALID_ARCHIVE,
    PERMISSION_DENIED,
    INSTALLER_NOT_FOUND,
    FILE_MISSING
}

sealed interface ApkVerificationResult {
    data class VerifiedWithSha256(
        val sizeBytes: Long,
        val sha256Hex: String,
        val source: Sha256Source,
        val apkVersionCode: Long,
        val apkVersionName: String?
    ) : ApkVerificationResult

    data class VerifiedSizeOnly(
        val sizeBytes: Long,
        val apkVersionCode: Long,
        val apkVersionName: String?
    ) : ApkVerificationResult

    data class Failed(
        val kind: UpdateErrorKind,
        val detail: String = "",
        val canSaveForManualReinstall: Boolean = false
    ) : ApkVerificationResult
}

sealed interface SavedApkLocation {
    val fileName: String

    data class ExternalDataFolder(
        val folderLabel: String,
        override val fileName: String
    ) : SavedApkLocation

    data class Downloads(
        override val fileName: String
    ) : SavedApkLocation

    data class CustomDocument(
        override val fileName: String
    ) : SavedApkLocation
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(
        val release: ReleaseInfo,
        val fromCache: Boolean
    ) : UpdateCheckResult

    data class UpToDate(
        val release: ReleaseInfo?,
        val fromCache: Boolean
    ) : UpdateCheckResult

    data class SkippedThrottled(
        val cachedRelease: ReleaseInfo?
    ) : UpdateCheckResult

    data class Failure(
        val kind: UpdateErrorKind,
        val retryAfterEpochMs: Long = 0L,
        val detail: String = ""
    ) : UpdateCheckResult
}

object Sha256Extractor {
    private val DIGEST_PREFIX_REGEX = Regex("""^sha256:([0-9a-fA-F]{64})$""")
    private val HEX64_REGEX = Regex("""(?<![0-9a-fA-F])([0-9a-fA-F]{64})(?![0-9a-fA-F])""")
    private val SHA256_LABEL_REGEX = Regex(
        """sha[\s-]?256[^\r\n0-9a-fA-F]{0,20}([0-9a-fA-F]{64})""",
        RegexOption.IGNORE_CASE
    )

    fun fromGitHubDigest(rawDigest: String?): String? {
        if (rawDigest.isNullOrBlank()) return null
        val match = DIGEST_PREFIX_REGEX.matchEntire(rawDigest.trim()) ?: return null
        return match.groupValues[1].lowercase(Locale.ROOT)
    }

    fun fromReleaseBody(body: String?, assetName: String?): String? {
        if (body.isNullOrBlank()) return null
        val lines = body.lineSequence().toList()

        // First prefer lines that mention the specific APK filename along with a 64-hex hash.
        if (!assetName.isNullOrBlank()) {
            for (line in lines) {
                if (line.contains(assetName, ignoreCase = true)) {
                    val match = HEX64_REGEX.find(line)
                    if (match != null) return match.groupValues[1].lowercase(Locale.ROOT)
                }
            }
            val assetIndex = lines.indexOfFirst { it.contains(assetName, ignoreCase = true) }
            if (assetIndex >= 0 && assetIndex + 1 < lines.size) {
                val nextLineMatch = SHA256_LABEL_REGEX.find(lines[assetIndex + 1])
                if (nextLineMatch != null) return nextLineMatch.groupValues[1].lowercase(Locale.ROOT)
            }
        }

        // Fallback: look for an explicitly labeled SHA-256 hash anywhere in release notes.
        val labeled = SHA256_LABEL_REGEX.find(body)
        return labeled?.groupValues?.get(1)?.lowercase(Locale.ROOT)
    }
}

object GitHubReleaseParser {
    fun parseRelease(jsonText: String): ReleaseInfo? = runCatching {
        parseReleaseObject(JSONObject(jsonText))
    }.getOrNull()

    fun parseReleasesList(jsonText: String, includeDrafts: Boolean = false): List<ReleaseInfo> =
        runCatching {
            val array = org.json.JSONArray(jsonText)
            val result = ArrayList<ReleaseInfo>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (!includeDrafts && obj.optBoolean("draft", false)) continue
                parseReleaseObject(obj)?.let(result::add)
            }
            result
        }.getOrDefault(emptyList())

    fun pickLatestRelease(
        releases: List<ReleaseInfo>,
        includePrerelease: Boolean
    ): ReleaseInfo? {
        val candidates = if (includePrerelease) {
            releases
        } else {
            releases.filterNot { it.isPrerelease }
        }
        if (candidates.isEmpty()) return null
        val versioned = candidates.filter { it.parsedVersion != null }
        return if (versioned.isNotEmpty()) {
            versioned.maxWithOrNull(
                compareBy<ReleaseInfo> { it.parsedVersion }
                    .thenBy { it.publishedAt }
            )
        } else {
            candidates.maxByOrNull { it.publishedAt }
        }
    }

    internal fun pickLatestReleaseWithJson(
        jsonArrayText: String,
        includePrerelease: Boolean
    ): Pair<ReleaseInfo, String>? = runCatching {
        val array = org.json.JSONArray(jsonArrayText)
        val parsed = ArrayList<Pair<ReleaseInfo, String>>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            val info = parseReleaseObject(obj) ?: continue
            if (!includePrerelease && info.isPrerelease) continue
            parsed.add(info to obj.toString())
        }
        if (parsed.isEmpty()) return null
        val versioned = parsed.filter { it.first.parsedVersion != null }
        if (versioned.isNotEmpty()) {
            versioned.maxWithOrNull(
                compareBy<Pair<ReleaseInfo, String>> { it.first.parsedVersion }
                    .thenBy { it.first.publishedAt }
            )
        } else {
            parsed.maxByOrNull { it.first.publishedAt }
        }
    }.getOrNull()

    private fun parseReleaseObject(obj: JSONObject): ReleaseInfo? {
        val tagName = obj.optString("tag_name", "").trim()
        if (tagName.isEmpty()) return null

        val name = obj.optString("name", "").trim().ifEmpty { tagName }
        val body = if (obj.isNull("body")) "" else obj.optString("body", "").trim()
        val htmlUrl = if (obj.isNull("html_url")) "" else obj.optString("html_url", "").trim()
        val publishedAt = if (obj.isNull("published_at")) "" else obj.optString("published_at", "").trim()
        val isPrerelease = obj.optBoolean("prerelease", false)

        val assetsArray = obj.optJSONArray("assets")
        var apkAsset: ApkAssetInfo? = null
        if (assetsArray != null) {
            for (i in 0 until assetsArray.length()) {
                val assetObj = assetsArray.optJSONObject(i) ?: continue
                val assetName = assetObj.optString("name", "").trim()
                if (!assetName.endsWith(".apk", ignoreCase = true)) continue
                val state = assetObj.optString("state", "uploaded")
                if (!state.equals("uploaded", ignoreCase = true)) continue
                val downloadUrl = assetObj.optString("browser_download_url", "").trim()
                if (downloadUrl.isEmpty()) continue
                val sizeBytes = assetObj.optLong("size", -1L)

                val digestRaw = if (assetObj.isNull("digest")) null else assetObj.optString("digest", "")
                val digestHash = Sha256Extractor.fromGitHubDigest(digestRaw)
                val bodyHash = if (digestHash == null) Sha256Extractor.fromReleaseBody(body, assetName) else null
                val (sha256, source) = when {
                    digestHash != null -> digestHash to Sha256Source.GITHUB_DIGEST
                    bodyHash != null -> bodyHash to Sha256Source.RELEASE_BODY
                    else -> null to Sha256Source.NONE
                }

                apkAsset = ApkAssetInfo(
                    name = assetName,
                    downloadUrl = downloadUrl,
                    sizeBytes = sizeBytes,
                    sha256Hex = sha256,
                    sha256Source = source
                )
                break
            }
        }

        return ReleaseInfo(
            tagName = tagName,
            versionName = SemVer.normalizeDisplayVersion(tagName),
            title = name,
            releaseNotes = body,
            htmlUrl = htmlUrl,
            publishedAt = publishedAt,
            isPrerelease = isPrerelease,
            apkAsset = apkAsset
        )
    }
}
