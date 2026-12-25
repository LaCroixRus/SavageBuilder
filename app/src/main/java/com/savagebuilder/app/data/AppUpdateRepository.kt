package com.savagebuilder.app.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

interface AppUpdateTransport {
    data class HttpResult(
        val code: Int,
        val body: String,
        val headers: Map<String, String>
    )

    suspend fun getReleaseJson(
        url: String,
        etag: String?,
        lastModified: String?
    ): HttpResult

    fun cancelActiveRequest() {}
}

class OkHttpUpdateTransport(
    private val client: OkHttpClient,
    private val userAgent: String
) : AppUpdateTransport {

    private val activeCallRef = AtomicReference<Call?>(null)

    override suspend fun getReleaseJson(
        url: String,
        etag: String?,
        lastModified: String?
    ): AppUpdateTransport.HttpResult = withContext(Dispatchers.IO) {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", userAgent)
            .get()
        if (!etag.isNullOrBlank()) {
            reqBuilder.header("If-None-Match", etag)
        } else if (!lastModified.isNullOrBlank()) {
            reqBuilder.header("If-Modified-Since", lastModified)
        }

        val call = client.newCall(reqBuilder.build())
        activeCallRef.getAndSet(call)?.cancel()
        try {
            call.execute().use { response ->
                val headers = mutableMapOf<String, String>()
                for (name in response.headers.names()) {
                    val value = response.header(name)
                    if (value != null) {
                        headers[name.lowercase(Locale.ROOT)] = value
                    }
                }
                val body = if (response.code == 304) {
                    ""
                } else {
                    readBoundedUtf8(response.body, AppUpdateRepository.MAX_API_RESPONSE_BYTES)
                }
                AppUpdateTransport.HttpResult(
                    code = response.code,
                    body = body,
                    headers = headers
                )
            }
        } catch (ioe: IOException) {
            if (call.isCanceled()) {
                throw CancellationException("Update check cancelled")
            }
            throw ioe
        } finally {
            activeCallRef.compareAndSet(call, null)
        }
    }

    override fun cancelActiveRequest() {
        activeCallRef.getAndSet(null)?.cancel()
    }
}

class ApiResponseTooLargeException(message: String) : IOException(message)

internal fun readBoundedUtf8(body: okhttp3.ResponseBody?, maxBytes: Long): String {
    if (body == null) return ""
    val declared = body.contentLength()
    if (declared > maxBytes) {
        throw ApiResponseTooLargeException("API response exceeds $maxBytes bytes ($declared)")
    }
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0L
    body.byteStream().use { input ->
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw ApiResponseTooLargeException("API response exceeds $maxBytes bytes")
            }
            out.write(buffer, 0, read)
        }
    }
    return out.toString(Charsets.UTF_8.name())
}

class AppUpdateRepository(
    private val storage: AppUpdateCacheStorage,
    private val transport: AppUpdateTransport,
    private val downloadClient: OkHttpClient,
    private val userAgent: String,
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val latestReleaseUrl: String = LATEST_RELEASE_API_URL,
    private val allReleasesUrl: String = RELEASES_LIST_API_URL
) {

    fun getCacheState(): UpdateCacheState = storage.read()

    fun dismissVersion(version: String) {
        val current = storage.read()
        storage.write(current.copy(dismissedVersion = version))
    }

    fun clearDismissedVersionIfInstalled(currentVersionName: String) {
        val current = storage.read()
        val dismissed = current.dismissedVersion ?: return
        if (!SemVer.isNewer(dismissed, currentVersionName)) {
            storage.write(current.copy(dismissedVersion = null))
        }
    }

    fun clearChannelCache() {
        val current = storage.read()
        storage.write(
            current.copy(
                lastCheckEpochMs = 0L,
                etag = null,
                lastModified = null,
                cachedReleaseJson = null,
                cachedChannel = null,
                dismissedVersion = null
            )
        )
    }

    fun cancelActiveCheck() {
        transport.cancelActiveRequest()
    }

    suspend fun checkForUpdates(
        isManual: Boolean,
        currentVersionName: String,
        includePrerelease: Boolean = false
    ): UpdateCheckResult {
        val now = clockMs()
        val cache = storage.read()
        val targetChannel = if (includePrerelease) {
            UpdateCacheState.CHANNEL_ALL
        } else {
            UpdateCacheState.CHANNEL_STABLE
        }
        val targetUrl = if (includePrerelease) allReleasesUrl else latestReleaseUrl
        // Legacy caches written before cachedChannel existed belonged exclusively to /releases/latest.
        val cacheChannelMatches = cache.cachedChannel == targetChannel ||
            (cache.cachedChannel == null && targetChannel == UpdateCacheState.CHANNEL_STABLE)
        val cachedRelease = if (cacheChannelMatches) {
            cache.cachedReleaseJson?.let(GitHubReleaseParser::parseRelease)
        } else {
            null
        }

        // Always respect active rate-limit backoff so we never hammer GitHub after 403/429.
        if (cache.rateLimitResetEpochMs > now) {
            return UpdateCheckResult.Failure(
                kind = UpdateErrorKind.RATE_LIMITED,
                retryAfterEpochMs = cache.rateLimitResetEpochMs
            )
        }

        // Throttle automatic startup checks to once every 24 hours within the same channel.
        if (!isManual &&
            cacheChannelMatches &&
            cache.lastCheckEpochMs > 0L &&
            (now - cache.lastCheckEpochMs) < CHECK_INTERVAL_MS
        ) {
            return UpdateCheckResult.SkippedThrottled(cachedRelease)
        }

        val httpResult = try {
            transport.getReleaseJson(
                url = targetUrl,
                etag = if (cachedRelease != null && cacheChannelMatches) cache.etag else null,
                lastModified = if (cachedRelease != null && cacheChannelMatches) cache.lastModified else null
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (tooLarge: ApiResponseTooLargeException) {
            return UpdateCheckResult.Failure(
                kind = UpdateErrorKind.INVALID_RESPONSE,
                detail = tooLarge.message.orEmpty()
            )
        } catch (_: UnknownHostException) {
            return UpdateCheckResult.Failure(UpdateErrorKind.NO_INTERNET)
        } catch (_: SocketTimeoutException) {
            return UpdateCheckResult.Failure(UpdateErrorKind.NO_INTERNET)
        } catch (ioe: IOException) {
            return UpdateCheckResult.Failure(
                kind = UpdateErrorKind.NO_INTERNET,
                detail = ioe.message.orEmpty()
            )
        }

        return when (httpResult.code) {
            200 -> {
                val (parsed, jsonToCache) = if (includePrerelease) {
                    val trimmed = httpResult.body.trim()
                    if (!trimmed.startsWith("[")) {
                        return UpdateCheckResult.Failure(UpdateErrorKind.INVALID_RESPONSE)
                    }
                    GitHubReleaseParser.pickLatestReleaseWithJson(
                        jsonArrayText = trimmed,
                        includePrerelease = true
                    ) ?: run {
                        storage.write(
                            cache.copy(
                                lastCheckEpochMs = now,
                                etag = httpResult.headers["etag"],
                                lastModified = httpResult.headers["last-modified"],
                                cachedReleaseJson = null,
                                cachedChannel = targetChannel,
                                rateLimitResetEpochMs = 0L
                            )
                        )
                        return UpdateCheckResult.Failure(UpdateErrorKind.NO_STABLE_RELEASE)
                    }
                } else {
                    val single = GitHubReleaseParser.parseRelease(httpResult.body)
                        ?: return UpdateCheckResult.Failure(UpdateErrorKind.INVALID_RESPONSE)
                    single to httpResult.body
                }

                val newCache = cache.copy(
                    lastCheckEpochMs = now,
                    etag = httpResult.headers["etag"] ?: if (cacheChannelMatches) cache.etag else null,
                    lastModified = httpResult.headers["last-modified"] ?: if (cacheChannelMatches) cache.lastModified else null,
                    cachedReleaseJson = jsonToCache,
                    cachedChannel = targetChannel,
                    rateLimitResetEpochMs = 0L
                )
                storage.write(newCache)

                if (SemVer.isNewer(parsed.tagName, currentVersionName)) {
                    UpdateCheckResult.UpdateAvailable(parsed, fromCache = false)
                } else {
                    UpdateCheckResult.UpToDate(parsed, fromCache = false)
                }
            }

            304 -> {
                // Note: Per GitHub REST API docs, unauthenticated 304 responses may still count
                // toward the 60/hr per-IP limit, so we update lastCheckEpochMs and rely on the
                // 24h throttle as primary quota protection while still saving bandwidth.
                val newCache = cache.copy(
                    lastCheckEpochMs = now,
                    etag = httpResult.headers["etag"] ?: if (cacheChannelMatches) cache.etag else null,
                    lastModified = httpResult.headers["last-modified"] ?: if (cacheChannelMatches) cache.lastModified else null,
                    cachedChannel = targetChannel,
                    rateLimitResetEpochMs = 0L
                )
                storage.write(newCache)

                val release = cachedRelease
                if (release != null && SemVer.isNewer(release.tagName, currentVersionName)) {
                    UpdateCheckResult.UpdateAvailable(release, fromCache = true)
                } else {
                    UpdateCheckResult.UpToDate(release, fromCache = true)
                }
            }

            404 -> {
                // Clear stale cached release metadata so deleted releases never linger.
                // On /releases?per_page=20, GitHub returns 200 [] when public with no releases,
                // so 404 indicates a private, renamed, or deleted repository.
                storage.write(
                    cache.copy(
                        lastCheckEpochMs = now,
                        etag = null,
                        lastModified = null,
                        cachedReleaseJson = null,
                        cachedChannel = targetChannel,
                        rateLimitResetEpochMs = 0L
                    )
                )
                val kind = if (includePrerelease) {
                    UpdateErrorKind.REPO_NOT_FOUND
                } else {
                    UpdateErrorKind.NO_STABLE_RELEASE
                }
                UpdateCheckResult.Failure(kind)
            }

            403, 429 -> {
                val retryAt = parseRateLimitResetEpochMs(httpResult.code, httpResult.headers, now)
                if (retryAt != null) {
                    storage.write(cache.copy(rateLimitResetEpochMs = retryAt))
                    UpdateCheckResult.Failure(
                        kind = UpdateErrorKind.RATE_LIMITED,
                        retryAfterEpochMs = retryAt
                    )
                } else {
                    UpdateCheckResult.Failure(
                        kind = UpdateErrorKind.FORBIDDEN,
                        detail = "HTTP ${httpResult.code}"
                    )
                }
            }

            else -> {
                UpdateCheckResult.Failure(
                    kind = UpdateErrorKind.SERVER_ERROR,
                    detail = "HTTP ${httpResult.code}"
                )
            }
        }
    }

    suspend fun downloadApk(
        asset: ApkAssetInfo,
        targetFile: File,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit,
        onCallCreated: (Call?) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!asset.downloadUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(UpdateDownloadException(UpdateErrorKind.INSECURE_URL))
        }

        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }

        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
        if (partFile.exists()) partFile.delete()
        if (targetFile.exists()) targetFile.delete()

        val request = Request.Builder()
            .url(asset.downloadUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", userAgent)
            .get()
            .build()

        val call = downloadClient.newCall(request)
        onCallCreated(call)

        try {
            val response: Response = call.execute()
            response.use { resp ->
                if (!resp.isSuccessful) {
                    val kind = if (resp.code == 403 || resp.code == 429) {
                        UpdateErrorKind.RATE_LIMITED
                    } else {
                        UpdateErrorKind.DOWNLOAD_FAILED
                    }
                    return@withContext Result.failure(
                        UpdateDownloadException(kind, "HTTP ${resp.code}")
                    )
                }
                val finalUrl = resp.request.url.toString()
                if (!finalUrl.startsWith("https://", ignoreCase = true)) {
                    return@withContext Result.failure(
                        UpdateDownloadException(UpdateErrorKind.INSECURE_URL)
                    )
                }

                val body = resp.body ?: return@withContext Result.failure(
                    UpdateDownloadException(UpdateErrorKind.DOWNLOAD_FAILED, "Empty response body")
                )
                val totalBytes = when {
                    asset.sizeBytes > 0L -> asset.sizeBytes
                    body.contentLength() > 0L -> body.contentLength()
                    else -> -1L
                }

                var downloaded = 0L
                var lastReportMs = 0L
                onProgress(0L, totalBytes)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(STREAM_BUFFER_BYTES)
                        while (true) {
                            val jobActive = coroutineContext[kotlinx.coroutines.Job]?.isActive ?: true
                            if (!jobActive || call.isCanceled()) {
                                throw CancellationException("Download cancelled")
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > MAX_APK_SIZE_BYTES) {
                                throw UpdateDownloadException(
                                    UpdateErrorKind.SIZE_MISMATCH,
                                    "APK exceeds maximum allowed size"
                                )
                            }
                            output.write(buffer, 0, read)
                            val nowMs = System.currentTimeMillis()
                            if (nowMs - lastReportMs >= PROGRESS_THROTTLE_MS ||
                                (totalBytes > 0L && downloaded >= totalBytes)
                            ) {
                                lastReportMs = nowMs
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                if (!partFile.renameTo(targetFile)) {
                    try {
                        partFile.copyTo(targetFile, overwrite = true)
                    } catch (e: Exception) {
                        targetFile.delete()
                        throw e
                    } finally {
                        partFile.delete()
                    }
                }
                Result.success(targetFile)
            }
        } catch (ce: CancellationException) {
            partFile.delete()
            targetFile.delete()
            throw ce
        } catch (ioe: IOException) {
            partFile.delete()
            targetFile.delete()
            if (call.isCanceled()) {
                throw CancellationException("Download cancelled")
            }
            Result.failure(UpdateDownloadException(UpdateErrorKind.DOWNLOAD_FAILED, ioe.message.orEmpty()))
        } finally {
            onCallCreated(null)
        }
    }

    companion object {
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/LaCroixRus/SavageBuilder/releases/latest"
        const val RELEASES_LIST_API_URL =
            "https://api.github.com/repos/LaCroixRus/SavageBuilder/releases?per_page=20"
        const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L // 24 hours
        private const val MIN_RATE_LIMIT_WAIT_MS = 60L * 1000L // 1 minute per GitHub docs
        private const val MAX_RATE_LIMIT_WAIT_MS = 65L * 60L * 1000L // cap at 65 min safety bound
        private const val PROGRESS_THROTTLE_MS = 100L
        private const val STREAM_BUFFER_BYTES = 64 * 1024
        internal const val MAX_API_RESPONSE_BYTES = 5L * 1024L * 1024L // 5 MiB safety cap
        internal const val MAX_APK_SIZE_BYTES = 150L * 1024L * 1024L // 150 MiB safety cap

        internal fun parseRateLimitResetEpochMs(
            statusCode: Int,
            headers: Map<String, String>,
            nowEpochMs: Long
        ): Long? {
            val retryAfterRaw = headers["retry-after"]?.trim()
            val retryAfterSeconds = retryAfterRaw?.toLongOrNull()
            if (retryAfterSeconds != null && retryAfterSeconds >= 0L) {
                val waitMs = (retryAfterSeconds * 1000L)
                    .coerceIn(MIN_RATE_LIMIT_WAIT_MS, MAX_RATE_LIMIT_WAIT_MS)
                return nowEpochMs + waitMs
            }
            if (!retryAfterRaw.isNullOrEmpty()) {
                val parsedDateMs = parseHttpDateEpochMs(retryAfterRaw)
                if (parsedDateMs != null) {
                    val waitMs = (parsedDateMs - nowEpochMs)
                        .coerceIn(MIN_RATE_LIMIT_WAIT_MS, MAX_RATE_LIMIT_WAIT_MS)
                    return nowEpochMs + waitMs
                }
            }

            val remaining = headers["x-ratelimit-remaining"]?.trim()?.toIntOrNull()
            val resetEpochSec = headers["x-ratelimit-reset"]?.trim()?.toLongOrNull()
            if (remaining == 0 && resetEpochSec != null && resetEpochSec > 0L) {
                val targetMs = resetEpochSec * 1000L
                val waitMs = (targetMs - nowEpochMs)
                    .coerceIn(MIN_RATE_LIMIT_WAIT_MS, MAX_RATE_LIMIT_WAIT_MS)
                return nowEpochMs + waitMs
            }

            return if (statusCode == 429) {
                nowEpochMs + MIN_RATE_LIMIT_WAIT_MS
            } else {
                // Distinguish plain 403 Forbidden (no rate-limit indicator) from throttling.
                null
            }
        }

        private fun parseHttpDateEpochMs(raw: String): Long? = runCatching {
            val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("GMT")
                isLenient = false
            }
            fmt.parse(raw)?.time
        }.getOrNull()

        fun create(context: Context, appVersionName: String): AppUpdateRepository {
            val appCtx = context.applicationContext ?: context
            val userAgent = "SavageBuilder-Android/$appVersionName"
            val apiClient = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .callTimeout(30, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(false)
                .build()
            val dlClient = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.MINUTES)
                .followRedirects(true)
                .followSslRedirects(false)
                .build()
            return AppUpdateRepository(
                storage = SharedPrefsAppUpdateCacheStorage.create(appCtx),
                transport = OkHttpUpdateTransport(apiClient, userAgent),
                downloadClient = dlClient,
                userAgent = userAgent
            )
        }
    }
}

class UpdateDownloadException(
    val kind: UpdateErrorKind,
    override val message: String = ""
) : IOException(message)
