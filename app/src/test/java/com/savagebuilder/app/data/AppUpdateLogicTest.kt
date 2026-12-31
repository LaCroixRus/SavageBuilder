package com.savagebuilder.app.data

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateLogicTest {

    @Test
    fun semVer_comparesCorePrefixShortAndPrerelease() {
        assertTrue(SemVer.isNewer("v1.0.1", "1.0.0"))
        assertTrue(SemVer.isNewer("1.2", "1.1.9"))
        assertTrue(SemVer.isNewer("2.0.0+build.42", "1.9.9"))
        assertFalse(SemVer.isNewer("v1.0.0", "1.0.0"))
        assertFalse(SemVer.isNewer("1.0.0-beta.2", "1.0.0"))
        assertTrue(SemVer.isNewer("1.0.0", "1.0.0-beta.2"))
        assertTrue(SemVer.isNewer("1.0.0-beta.10", "1.0.0-beta.2"))
        assertTrue(SemVer.isNewer("1.0.0-beta.1", "1.0.0-alpha.9"))
        assertFalse(SemVer.isNewer("not-a-version", "1.0.0"))
        assertEquals("1.2.3", SemVer.normalizeDisplayVersion("v1.2.3"))
        assertEquals("1.2.3-rc.1", SemVer.normalizeDisplayVersion("V1.2.3-rc.1"))
    }

    @Test
    fun sha256Extractor_readsGitHubDigestAndBodyFallback() {
        val hash = "a".repeat(64)
        assertEquals(hash, Sha256Extractor.fromGitHubDigest("sha256:${hash.uppercase()}"))
        assertNull(Sha256Extractor.fromGitHubDigest("md5:1234"))
        assertNull(Sha256Extractor.fromGitHubDigest(null))

        val body = """
            Release notes for v1.2.0
            savage-builder-v1.2.0.apk  $hash
            Other text
        """.trimIndent()
        assertEquals(hash, Sha256Extractor.fromReleaseBody(body, "savage-builder-v1.2.0.apk"))

        val labeledBody = "SHA-256: $hash"
        assertEquals(hash, Sha256Extractor.fromReleaseBody(labeledBody, "other.apk"))
        assertNull(Sha256Extractor.fromReleaseBody("Fan product disclaimer only.", "app.apk"))
    }

    @Test
    fun sha256Extractor_matchesCiReleaseBodyContract() {
        val hash = "0123456789abcdef".repeat(4)
        val stableApk = "SavageBuilder.v.1.0.6.apk"
        val signedPreReleaseApk = "SavageBuilder.v.1.1.1.apk"
        val legacyDebugApk = "SavageBuilderDebug.v.1.0.6.apk"

        val stableBody = """
            **Savage Builder — v1.0.6**

            > Stable signed release (`v1.0.6`, branch `Production`).
            > Build / Сборка: `7`

            ### Checksum / Контрольная сумма
            SHA-256 (`$stableApk`): `$hash`
        """.trimIndent()
        assertEquals(hash, Sha256Extractor.fromReleaseBody(stableBody, stableApk))

        val signedPreReleaseBody = """
            **Savage Builder — v1.1.1**

            > Signed pre-release build (`v1.1.1`, branch `Develop`).
            > Предварительная подписанная сборка (`v1.1.1`, ветка `Develop`).
            > Build / Сборка: `12`

            ### Checksum / Контрольная сумма
            SHA-256 (`$signedPreReleaseApk`): `${hash.uppercase()}`
        """.trimIndent()
        assertEquals(hash, Sha256Extractor.fromReleaseBody(signedPreReleaseBody, signedPreReleaseApk))

        val legacyDebugBody = """
            **Savage Builder — v1.0.6**

            ### Checksum / Контрольная сумма
            SHA-256 (`$legacyDebugApk`): `${hash.uppercase()}`
        """.trimIndent()
        assertEquals(hash, Sha256Extractor.fromReleaseBody(legacyDebugBody, legacyDebugApk))
    }

    @Test
    fun parser_extractsFirstApkAndHandlesNullDigestOrMissingApk() {
        val hash = "b".repeat(64)
        val json = """
            {
              "tag_name": "v1.4.0",
              "name": "Savage Builder 1.4.0",
              "body": "Bug fixes",
              "html_url": "https://github.com/LaCroixRus/SavageBuilder/releases/tag/v1.4.0",
              "published_at": "2026-12-01T10:00:00Z",
              "prerelease": false,
              "assets": [
                {
                  "name": "notes.txt",
                  "state": "uploaded",
                  "size": 100,
                  "browser_download_url": "https://example.com/notes.txt"
                },
                {
                  "name": "savage-builder-v1.4.0.apk",
                  "state": "uploaded",
                  "size": 123456,
                  "digest": "sha256:$hash",
                  "browser_download_url": "https://github.com/LaCroixRus/SavageBuilder/releases/download/v1.4.0/savage-builder-v1.4.0.apk"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseParser.parseRelease(json)
        assertNotNull(release)
        assertEquals("1.4.0", release!!.versionName)
        assertEquals("savage-builder-v1.4.0.apk", release.apkAsset?.name)
        assertEquals(123456L, release.apkAsset?.sizeBytes)
        assertEquals(hash, release.apkAsset?.sha256Hex)
        assertEquals(Sha256Source.GITHUB_DIGEST, release.apkAsset?.sha256Source)

        val nullDigestJson = """
            {
              "tag_name": "v1.5.0",
              "body": null,
              "assets": [
                {
                  "name": "app.apk",
                  "state": "uploaded",
                  "size": 500,
                  "digest": null,
                  "browser_download_url": "https://example.com/app.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedNull = GitHubReleaseParser.parseRelease(nullDigestJson)
        assertNotNull(parsedNull)
        assertEquals("", parsedNull!!.releaseNotes)
        assertNull(parsedNull.apkAsset?.sha256Hex)
        assertEquals(Sha256Source.NONE, parsedNull.apkAsset?.sha256Source)
    }

    @Test
    fun repository_throttles24hAndManualCheckBypassesThrottle() = runTest {
        var nowMs = 10_000_000L
        var callCount = 0
        val storage = InMemoryUpdateCacheStorage()
        val releaseJson = """
            {
              "tag_name": "v1.1.0",
              "body": "Update",
              "assets": []
            }
        """.trimIndent()
        val transport = object : AppUpdateTransport {
            override suspend fun getReleaseJson(
                url: String,
                etag: String?,
                lastModified: String?
            ): AppUpdateTransport.HttpResult {
                callCount++
                return if (etag == "\"abc\"") {
                    AppUpdateTransport.HttpResult(304, "", mapOf("etag" to "\"abc\""))
                } else {
                    AppUpdateTransport.HttpResult(200, releaseJson, mapOf("etag" to "\"abc\""))
                }
            }
        }
        val repo = AppUpdateRepository(
            storage = storage,
            transport = transport,
            downloadClient = OkHttpClient(),
            userAgent = "Test",
            clockMs = { nowMs }
        )

        val first = repo.checkForUpdates(isManual = false, currentVersionName = "1.0.0")
        assertTrue(first is UpdateCheckResult.UpdateAvailable)
        assertEquals(1, callCount)

        // Within 24h, automatic check is throttled without hitting transport.
        nowMs += 60_000L
        val throttled = repo.checkForUpdates(isManual = false, currentVersionName = "1.0.0")
        assertTrue(throttled is UpdateCheckResult.SkippedThrottled)
        assertEquals(1, callCount)

        // Manual check ignores 24h throttle and receives 304 using cached ETag.
        val manual304 = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.0")
        assertTrue(manual304 is UpdateCheckResult.UpdateAvailable)
        assertTrue((manual304 as UpdateCheckResult.UpdateAvailable).fromCache)
        assertEquals(2, callCount)

        // After upgrading to 1.1.0, even a 304 cached release reports UpToDate.
        nowMs += AppUpdateRepository.CHECK_INTERVAL_MS + 1_000L
        val afterUpgrade = repo.checkForUpdates(isManual = false, currentVersionName = "1.1.0")
        assertTrue(afterUpgrade is UpdateCheckResult.UpToDate)
    }

    @Test
    fun repository_handles404And403And429RateLimitHeaders() = runTest {
        var nowMs = 1_000_000_000L
        var nextResult = AppUpdateTransport.HttpResult(404, "", emptyMap())
        var calls = 0
        val storage = InMemoryUpdateCacheStorage()
        val transport = object : AppUpdateTransport {
            override suspend fun getReleaseJson(
                url: String,
                etag: String?,
                lastModified: String?
            ): AppUpdateTransport.HttpResult {
                calls++
                return nextResult
            }
        }
        val repo = AppUpdateRepository(
            storage = storage,
            transport = transport,
            downloadClient = OkHttpClient(),
            userAgent = "Test",
            clockMs = { nowMs }
        )

        val noStable = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.0")
        assertEquals(UpdateErrorKind.NO_STABLE_RELEASE, (noStable as UpdateCheckResult.Failure).kind)

        // Plain 403 without rate limit headers -> FORBIDDEN (does not set cooldown).
        nextResult = AppUpdateTransport.HttpResult(403, "", mapOf("x-ratelimit-remaining" to "42"))
        val forbidden = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.0")
        assertEquals(UpdateErrorKind.FORBIDDEN, (forbidden as UpdateCheckResult.Failure).kind)
        assertEquals(0L, storage.read().rateLimitResetEpochMs)

        // 429 with retry-after=120 -> sets 2-minute cooldown and skips subsequent manual request.
        nextResult = AppUpdateTransport.HttpResult(429, "", mapOf("retry-after" to "120"))
        val callsBefore = calls
        val rateLimited = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.0")
        assertEquals(UpdateErrorKind.RATE_LIMITED, (rateLimited as UpdateCheckResult.Failure).kind)
        assertEquals(callsBefore + 1, calls)

        nowMs += 30_000L
        val blockedDuringCooldown = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.0")
        assertEquals(UpdateErrorKind.RATE_LIMITED, (blockedDuringCooldown as UpdateCheckResult.Failure).kind)
        assertEquals(callsBefore + 1, calls)

        // Primary 403 with x-ratelimit-remaining=0 and x-ratelimit-reset.
        nowMs += 120_000L
        val resetSec = (nowMs / 1000L) + 300L
        nextResult = AppUpdateTransport.HttpResult(
            403,
            "",
            mapOf("x-ratelimit-remaining" to "0", "x-ratelimit-reset" to resetSec.toString())
        )
        val primaryLimit = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.0")
        assertEquals(UpdateErrorKind.RATE_LIMITED, (primaryLimit as UpdateCheckResult.Failure).kind)
        assertEquals(resetSec * 1000L, (primaryLimit).retryAfterEpochMs)
    }

    @Test
    fun parser_filtersDraftsAndPicksHighestSemVerAcrossStableAndPrerelease() {
        val listJson = """
            [
              { "tag_name": "v2.0.0-alpha.1", "draft": true, "prerelease": true, "assets": [] },
              { "tag_name": "v1.1.0-beta.2", "draft": false, "prerelease": true, "published_at": "2026-12-20T10:00:00Z", "assets": [] },
              { "tag_name": "v1.0.9", "draft": false, "prerelease": false, "published_at": "2026-12-21T10:00:00Z", "assets": [] },
              { "tag_name": "v1.1.0-beta.1", "draft": false, "prerelease": true, "published_at": "2026-12-19T10:00:00Z", "assets": [] }
            ]
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseReleasesList(listJson)
        assertEquals(3, parsed.size)

        val newestAll = GitHubReleaseParser.pickLatestRelease(parsed, includePrerelease = true)
        assertEquals("v1.1.0-beta.2", newestAll?.tagName)
        assertTrue(newestAll?.isPrerelease == true)

        val newestStable = GitHubReleaseParser.pickLatestRelease(parsed, includePrerelease = false)
        assertEquals("v1.0.9", newestStable?.tagName)
        assertFalse(newestStable?.isPrerelease == true)

        // When stable 1.1.0 is released, it outranks 1.1.0-beta.2 per SemVer 2.0.0.
        val withFinal = parsed + ReleaseInfo(
            tagName = "v1.1.0",
            versionName = "1.1.0",
            title = "1.1.0",
            releaseNotes = "",
            htmlUrl = "",
            publishedAt = "2026-12-24T10:00:00Z",
            isPrerelease = false,
            apkAsset = null
        )
        assertEquals("v1.1.0", GitHubReleaseParser.pickLatestRelease(withFinal, includePrerelease = true)?.tagName)
    }

    @Test
    fun repository_separatesChannelCacheAndClearsOnToggle() = runTest {
        var nowMs = 50_000_000L
        val requestedUrls = mutableListOf<String>()
        val requestedEtags = mutableListOf<String?>()
        val storage = InMemoryUpdateCacheStorage()
        val stableJson = """{ "tag_name": "v1.0.7", "prerelease": false, "assets": [] }"""
        val allJson = """
            [
              { "tag_name": "v1.0.8-beta.1", "draft": false, "prerelease": true, "assets": [] },
              { "tag_name": "v1.0.7", "draft": false, "prerelease": false, "assets": [] }
            ]
        """.trimIndent()
        val transport = object : AppUpdateTransport {
            override suspend fun getReleaseJson(
                url: String,
                etag: String?,
                lastModified: String?
            ): AppUpdateTransport.HttpResult {
                requestedUrls.add(url)
                requestedEtags.add(etag)
                return if (url == AppUpdateRepository.RELEASES_LIST_API_URL) {
                    AppUpdateTransport.HttpResult(200, allJson, mapOf("etag" to "\"all-etag\""))
                } else {
                    AppUpdateTransport.HttpResult(200, stableJson, mapOf("etag" to "\"stable-etag\""))
                }
            }
        }
        val repo = AppUpdateRepository(
            storage = storage,
            transport = transport,
            downloadClient = OkHttpClient(),
            userAgent = "Test",
            clockMs = { nowMs }
        )

        val stableCheck = repo.checkForUpdates(isManual = false, currentVersionName = "1.0.7", includePrerelease = false)
        assertTrue(stableCheck is UpdateCheckResult.UpToDate)
        assertEquals(AppUpdateRepository.LATEST_RELEASE_API_URL, requestedUrls.last())
        assertEquals(UpdateCacheState.CHANNEL_STABLE, storage.read().cachedChannel)

        // Switching to prerelease must NOT reuse stable throttle or stable ETag.
        val allCheck = repo.checkForUpdates(isManual = false, currentVersionName = "1.0.7", includePrerelease = true)
        assertTrue(allCheck is UpdateCheckResult.UpdateAvailable)
        assertEquals("v1.0.8-beta.1", (allCheck as UpdateCheckResult.UpdateAvailable).release.tagName)
        assertEquals(AppUpdateRepository.RELEASES_LIST_API_URL, requestedUrls.last())
        assertNull(requestedEtags.last())
        assertEquals(UpdateCacheState.CHANNEL_ALL, storage.read().cachedChannel)

        // Explicit clearChannelCache resets cache metadata while keeping rate-limit backoff intact.
        val backoff = nowMs + 60_000L
        storage.write(storage.read().copy(rateLimitResetEpochMs = backoff, dismissedVersion = "v1.0.8-beta.1"))
        repo.clearChannelCache()
        val cleared = storage.read()
        assertEquals(0L, cleared.lastCheckEpochMs)
        assertNull(cleared.etag)
        assertNull(cleared.cachedReleaseJson)
        assertNull(cleared.cachedChannel)
        assertNull(cleared.dismissedVersion)
        assertEquals(backoff, cleared.rateLimitResetEpochMs)
    }

    @Test
    fun repository_distinguishes404ListAsRepoNotFoundAndClearsStaleCache() = runTest {
        val nowMs = 100_000_000L
        var nextCode = 404
        var nextBody = ""
        val storage = InMemoryUpdateCacheStorage()
        storage.write(
            UpdateCacheState(
                lastCheckEpochMs = nowMs - 1_000L,
                etag = "\"old-etag\"",
                lastModified = "Mon, 21 Dec 2026 10:00:00 GMT",
                cachedReleaseJson = """{ "tag_name": "v1.2.0", "assets": [] }""",
                cachedChannel = UpdateCacheState.CHANNEL_ALL
            )
        )
        val transport = object : AppUpdateTransport {
            override suspend fun getReleaseJson(
                url: String,
                etag: String?,
                lastModified: String?
            ): AppUpdateTransport.HttpResult = AppUpdateTransport.HttpResult(nextCode, nextBody, emptyMap())
        }
        val repo = AppUpdateRepository(
            storage = storage,
            transport = transport,
            downloadClient = OkHttpClient(),
            userAgent = "Test",
            clockMs = { nowMs }
        )

        val list404 = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.9", includePrerelease = true)
        assertEquals(UpdateErrorKind.REPO_NOT_FOUND, (list404 as UpdateCheckResult.Failure).kind)
        val cleared = storage.read()
        assertNull(cleared.cachedReleaseJson)
        assertNull(cleared.etag)
        assertNull(cleared.lastModified)

        // Empty public releases list (200 []) means no releases yet, NOT repo not found.
        nextCode = 200
        nextBody = "[]"
        val emptyList = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.9", includePrerelease = true)
        assertEquals(UpdateErrorKind.NO_STABLE_RELEASE, (emptyList as UpdateCheckResult.Failure).kind)

        // 404 on /releases/latest stays NO_STABLE_RELEASE and also clears stale cache.
        storage.write(
            storage.read().copy(
                etag = "\"stable-etag\"",
                cachedReleaseJson = """{ "tag_name": "v1.1.0", "assets": [] }""",
                cachedChannel = UpdateCacheState.CHANNEL_STABLE
            )
        )
        nextCode = 404
        nextBody = ""
        val latest404 = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.9", includePrerelease = false)
        assertEquals(UpdateErrorKind.NO_STABLE_RELEASE, (latest404 as UpdateCheckResult.Failure).kind)
        assertNull(storage.read().cachedReleaseJson)
        assertNull(storage.read().etag)
    }

    @Test
    fun repository_parsesHttpDateRetryAfterAndRejectsOversizedApiResponse() = runTest {
        val nowMs = 1_798_156_800_000L // 2026-12-25T00:00:00Z
        val fmt = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("GMT")
        }
        val fiveMinutesLater = fmt.format(java.util.Date(nowMs + 5 * 60_000L))
        val parsed = AppUpdateRepository.parseRateLimitResetEpochMs(
            statusCode = 429,
            headers = mapOf("retry-after" to fiveMinutesLater),
            nowEpochMs = nowMs
        )
        assertEquals(nowMs + 5 * 60_000L, parsed)

        // Oversized streaming body must throw ApiResponseTooLargeException and map to INVALID_RESPONSE.
        val oversized = with(okhttp3.ResponseBody.Companion) { ByteArray(128).toResponseBody(null) }
        var threw = false
        try {
            readBoundedUtf8(oversized, maxBytes = 64L)
        } catch (_: ApiResponseTooLargeException) {
            threw = true
        }
        assertTrue(threw)

        val storage = InMemoryUpdateCacheStorage()
        val transport = object : AppUpdateTransport {
            override suspend fun getReleaseJson(
                url: String,
                etag: String?,
                lastModified: String?
            ): AppUpdateTransport.HttpResult {
                throw ApiResponseTooLargeException("too large")
            }
        }
        val repo = AppUpdateRepository(
            storage = storage,
            transport = transport,
            downloadClient = OkHttpClient(),
            userAgent = "Test",
            clockMs = { nowMs }
        )
        val result = repo.checkForUpdates(isManual = true, currentVersionName = "1.0.9")
        assertEquals(UpdateErrorKind.INVALID_RESPONSE, (result as UpdateCheckResult.Failure).kind)
    }

    @Test
    fun updateViewModel_protectsActiveDialogsFromOverwrite() {
        val release = ReleaseInfo(
            tagName = "v1.1.0",
            versionName = "1.1.0",
            title = "1.1.0",
            releaseNotes = "",
            htmlUrl = "",
            publishedAt = "",
            isPrerelease = false,
            apkAsset = null
        )
        val dummyFile = java.io.File("/tmp/update.apk")
        val verification = ApkVerificationResult.VerifiedSizeOnly(100L, 11L, "1.1.0")

        assertTrue(com.savagebuilder.app.viewmodel.AppUpdateViewModel.canShowUpdateAvailableDialog(
            com.savagebuilder.app.viewmodel.UpdateUiState.Idle
        ))
        assertTrue(com.savagebuilder.app.viewmodel.AppUpdateViewModel.canShowUpdateAvailableDialog(
            com.savagebuilder.app.viewmodel.UpdateUiState.UpdateAvailable(release, "1.0.9")
        ))
        assertTrue(com.savagebuilder.app.viewmodel.AppUpdateViewModel.canShowUpdateAvailableDialog(
            com.savagebuilder.app.viewmodel.UpdateUiState.Error(UpdateErrorKind.NO_INTERNET)
        ))

        assertFalse(com.savagebuilder.app.viewmodel.AppUpdateViewModel.canShowUpdateAvailableDialog(
            com.savagebuilder.app.viewmodel.UpdateUiState.Downloading(release, 10L, 100L)
        ))
        assertFalse(com.savagebuilder.app.viewmodel.AppUpdateViewModel.canShowUpdateAvailableDialog(
            com.savagebuilder.app.viewmodel.UpdateUiState.Verifying(release)
        ))
        assertFalse(com.savagebuilder.app.viewmodel.AppUpdateViewModel.canShowUpdateAvailableDialog(
            com.savagebuilder.app.viewmodel.UpdateUiState.PermissionRequired(release, dummyFile, verification)
        ))
        assertFalse(com.savagebuilder.app.viewmodel.AppUpdateViewModel.canShowUpdateAvailableDialog(
            com.savagebuilder.app.viewmodel.UpdateUiState.ReadyToInstall(release, dummyFile, verification)
        ))
        assertFalse(com.savagebuilder.app.viewmodel.AppUpdateViewModel.canShowUpdateAvailableDialog(
            com.savagebuilder.app.viewmodel.UpdateUiState.ManualReinstallRequired(release, dummyFile, "app.apk", false)
        ))
    }

    private class InMemoryUpdateCacheStorage : AppUpdateCacheStorage {
        private var state = UpdateCacheState()
        override fun read(): UpdateCacheState = state
        override fun write(state: UpdateCacheState) {
            this.state = state
        }
    }
}
