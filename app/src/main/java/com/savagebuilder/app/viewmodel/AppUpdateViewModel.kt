package com.savagebuilder.app.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.savagebuilder.app.data.ApkVerifierAndInstaller
import com.savagebuilder.app.data.ApkVerificationResult
import com.savagebuilder.app.data.AppUpdateRepository
import com.savagebuilder.app.data.InstallLaunchResult
import com.savagebuilder.app.data.ReleaseInfo
import com.savagebuilder.app.data.SemVer
import com.savagebuilder.app.data.UpdateCheckResult
import com.savagebuilder.app.data.UpdateDownloadException
import com.savagebuilder.app.data.UpdateErrorKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Call
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

sealed interface UpdateUiState {
    data object Idle : UpdateUiState

    data class UpdateAvailable(
        val release: ReleaseInfo,
        val currentVersion: String
    ) : UpdateUiState

    data class Downloading(
        val release: ReleaseInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : UpdateUiState

    data class Verifying(
        val release: ReleaseInfo
    ) : UpdateUiState

    data class PermissionRequired(
        val release: ReleaseInfo,
        val apkFile: File,
        val verification: ApkVerificationResult
    ) : UpdateUiState

    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkFile: File,
        val verification: ApkVerificationResult
    ) : UpdateUiState

    data class Error(
        val kind: UpdateErrorKind,
        val detail: String = "",
        val release: ReleaseInfo? = null,
        val retryAfterEpochMs: Long = 0L,
        val canRetryDownload: Boolean = false
    ) : UpdateUiState
}

enum class UpdateCheckStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    NO_STABLE_RELEASE,
    RATE_LIMITED,
    OFFLINE_OR_ERROR
}

data class UpdateSettingsSummary(
    val currentVersion: String,
    val lastCheckEpochMs: Long = 0L,
    val isChecking: Boolean = false,
    val status: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    val latestKnownVersion: String? = null,
    val rateLimitResetEpochMs: Long = 0L
)

sealed interface UpdateFeedbackEvent {
    data object UpToDate : UpdateFeedbackEvent
    data class CheckError(
        val kind: UpdateErrorKind,
        val retryAfterEpochMs: Long = 0L
    ) : UpdateFeedbackEvent
}

class AppUpdateViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository: AppUpdateRepository = AppUpdateRepository.create(
        context = application,
        appVersionName = ApkVerifierAndInstaller.getInstalledVersionName(application)
    )

    private val _dialogState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val dialogState: StateFlow<UpdateUiState> = _dialogState.asStateFlow()

    private val _settingsSummary = MutableStateFlow(
        UpdateSettingsSummary(
            currentVersion = ApkVerifierAndInstaller.getInstalledVersionName(application),
            lastCheckEpochMs = repository.getCacheState().lastCheckEpochMs,
            rateLimitResetEpochMs = repository.getCacheState().rateLimitResetEpochMs
        )
    )
    val settingsSummary: StateFlow<UpdateSettingsSummary> = _settingsSummary.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<UpdateFeedbackEvent>(extraBufferCapacity = 4)
    val feedbackEvents: SharedFlow<UpdateFeedbackEvent> = _feedbackEvents.asSharedFlow()

    private val startupCheckStarted = AtomicBoolean(false)
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    @Volatile
    private var activeCall: Call? = null
    private var awaitingPermissionResume = false

    init {
        val currentVersion = ApkVerifierAndInstaller.getInstalledVersionName(application)
        repository.clearDismissedVersionIfInstalled(currentVersion)
    }

    fun checkOnStartupIfEnabled(autoUpdateEnabled: Boolean) {
        if (!autoUpdateEnabled) return
        if (!startupCheckStarted.compareAndSet(false, true)) return
        performCheck(isManual = false)
    }

    fun checkManually() {
        performCheck(isManual = true)
    }

    private fun performCheck(isManual: Boolean) {
        if (checkJob?.isActive == true) return
        val app = getApplication<Application>()
        val liveVersion = ApkVerifierAndInstaller.getInstalledVersionName(app)
        repository.clearDismissedVersionIfInstalled(liveVersion)

        _settingsSummary.value = _settingsSummary.value.copy(
            currentVersion = liveVersion,
            isChecking = true,
            status = UpdateCheckStatus.CHECKING
        )

        checkJob = viewModelScope.launch {
            val result = repository.checkForUpdates(
                isManual = isManual,
                currentVersionName = liveVersion
            )
            val updatedCache = repository.getCacheState()
            val refreshedVersion = ApkVerifierAndInstaller.getInstalledVersionName(app)

            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    // Always re-verify against live PackageManager version before displaying dialog.
                    val stillNewer = SemVer.isNewer(result.release.tagName, refreshedVersion)
                    val isDismissed = !isManual &&
                        updatedCache.dismissedVersion != null &&
                        updatedCache.dismissedVersion.equals(result.release.tagName, ignoreCase = true)

                    _settingsSummary.value = UpdateSettingsSummary(
                        currentVersion = refreshedVersion,
                        lastCheckEpochMs = updatedCache.lastCheckEpochMs,
                        isChecking = false,
                        status = if (stillNewer) UpdateCheckStatus.UPDATE_AVAILABLE else UpdateCheckStatus.UP_TO_DATE,
                        latestKnownVersion = result.release.versionName,
                        rateLimitResetEpochMs = 0L
                    )

                    if (stillNewer && !isDismissed && _dialogState.value is UpdateUiState.Idle) {
                        _dialogState.value = UpdateUiState.UpdateAvailable(
                            release = result.release,
                            currentVersion = refreshedVersion
                        )
                    } else if (stillNewer && isManual) {
                        _dialogState.value = UpdateUiState.UpdateAvailable(
                            release = result.release,
                            currentVersion = refreshedVersion
                        )
                    } else if (!stillNewer && isManual) {
                        _feedbackEvents.tryEmit(UpdateFeedbackEvent.UpToDate)
                    }
                }

                is UpdateCheckResult.UpToDate -> {
                    _settingsSummary.value = UpdateSettingsSummary(
                        currentVersion = refreshedVersion,
                        lastCheckEpochMs = updatedCache.lastCheckEpochMs,
                        isChecking = false,
                        status = UpdateCheckStatus.UP_TO_DATE,
                        latestKnownVersion = result.release?.versionName ?: refreshedVersion,
                        rateLimitResetEpochMs = 0L
                    )
                    if (isManual) {
                        _feedbackEvents.tryEmit(UpdateFeedbackEvent.UpToDate)
                    }
                }

                is UpdateCheckResult.SkippedThrottled -> {
                    _settingsSummary.value = UpdateSettingsSummary(
                        currentVersion = refreshedVersion,
                        lastCheckEpochMs = updatedCache.lastCheckEpochMs,
                        isChecking = false,
                        status = _settingsSummary.value.status.takeUnless {
                            it == UpdateCheckStatus.CHECKING
                        } ?: UpdateCheckStatus.IDLE,
                        latestKnownVersion = result.cachedRelease?.versionName,
                        rateLimitResetEpochMs = updatedCache.rateLimitResetEpochMs
                    )
                    // Still respect cached update on startup if it's strictly newer than live version and not dismissed.
                    val cached = result.cachedRelease
                    if (!isManual && cached != null && SemVer.isNewer(cached.tagName, refreshedVersion)) {
                        val isDismissed = updatedCache.dismissedVersion
                            ?.equals(cached.tagName, ignoreCase = true) == true
                        if (!isDismissed && _dialogState.value is UpdateUiState.Idle) {
                            _dialogState.value = UpdateUiState.UpdateAvailable(cached, refreshedVersion)
                        }
                    }
                }

                is UpdateCheckResult.Failure -> {
                    val status = when (result.kind) {
                        UpdateErrorKind.NO_STABLE_RELEASE -> UpdateCheckStatus.NO_STABLE_RELEASE
                        UpdateErrorKind.RATE_LIMITED -> UpdateCheckStatus.RATE_LIMITED
                        else -> UpdateCheckStatus.OFFLINE_OR_ERROR
                    }
                    _settingsSummary.value = UpdateSettingsSummary(
                        currentVersion = refreshedVersion,
                        lastCheckEpochMs = updatedCache.lastCheckEpochMs,
                        isChecking = false,
                        status = status,
                        latestKnownVersion = _settingsSummary.value.latestKnownVersion,
                        rateLimitResetEpochMs = updatedCache.rateLimitResetEpochMs
                    )
                    if (isManual) {
                        _feedbackEvents.tryEmit(
                            UpdateFeedbackEvent.CheckError(
                                kind = result.kind,
                                retryAfterEpochMs = result.retryAfterEpochMs
                            )
                        )
                    }
                }
            }
        }
    }

    fun remindLater(release: ReleaseInfo) {
        repository.dismissVersion(release.tagName)
        awaitingPermissionResume = false
        _dialogState.value = UpdateUiState.Idle
    }

    fun dismissDialog() {
        val current = _dialogState.value
        if (current is UpdateUiState.Downloading) {
            cancelDownload()
            return
        }
        awaitingPermissionResume = false
        _dialogState.value = UpdateUiState.Idle
    }

    fun startDownload(release: ReleaseInfo) {
        val asset = release.apkAsset
        if (asset == null) {
            _dialogState.value = UpdateUiState.Error(
                kind = UpdateErrorKind.NO_APK_ASSET,
                release = release,
                canRetryDownload = false
            )
            return
        }

        val app = getApplication<Application>()
        val targetFile = ApkVerifierAndInstaller.apkFileFor(app, asset.name)
        ApkVerifierAndInstaller.cleanupUpdatesDir(app)

        downloadJob?.cancel()
        activeCall?.cancel()
        awaitingPermissionResume = false

        _dialogState.value = UpdateUiState.Downloading(
            release = release,
            bytesDownloaded = 0L,
            totalBytes = asset.sizeBytes
        )

        downloadJob = viewModelScope.launch {
            val downloadResult = repository.downloadApk(
                asset = asset,
                targetFile = targetFile,
                onProgress = { downloaded, total ->
                    val current = _dialogState.value
                    if (current is UpdateUiState.Downloading) {
                        _dialogState.value = current.copy(
                            bytesDownloaded = downloaded,
                            totalBytes = total
                        )
                    }
                },
                onCallCreated = { call ->
                    activeCall = call
                }
            )

            val file = downloadResult.getOrElse { err ->
                if (err is CancellationException) throw err
                val kind = (err as? UpdateDownloadException)?.kind ?: UpdateErrorKind.DOWNLOAD_FAILED
                _dialogState.value = UpdateUiState.Error(
                    kind = kind,
                    detail = err.message.orEmpty(),
                    release = release,
                    canRetryDownload = true
                )
                return@launch
            }

            _dialogState.value = UpdateUiState.Verifying(release)
            val verification = ApkVerifierAndInstaller.verifyApk(app, file, asset)
            if (verification is ApkVerificationResult.Failed) {
                runCatching { file.delete() }
                _dialogState.value = UpdateUiState.Error(
                    kind = verification.kind,
                    detail = verification.detail,
                    release = release,
                    canRetryDownload = verification.kind != UpdateErrorKind.SIGNATURE_MISMATCH &&
                        verification.kind != UpdateErrorKind.DOWNGRADE_BLOCKED &&
                        verification.kind != UpdateErrorKind.PACKAGE_MISMATCH
                )
                return@launch
            }

            if (ApkVerifierAndInstaller.canRequestPackageInstalls(app)) {
                _dialogState.value = UpdateUiState.ReadyToInstall(release, file, verification)
            } else {
                _dialogState.value = UpdateUiState.PermissionRequired(release, file, verification)
            }
        }
    }

    fun cancelDownload() {
        val current = _dialogState.value
        val callToCancel = activeCall
        activeCall = null
        callToCancel?.cancel()
        downloadJob?.cancel()
        downloadJob = null
        awaitingPermissionResume = false

        val app = getApplication<Application>()
        ApkVerifierAndInstaller.cleanupUpdatesDir(app)

        if (current is UpdateUiState.Downloading) {
            val liveVersion = ApkVerifierAndInstaller.getInstalledVersionName(app)
            if (SemVer.isNewer(current.release.tagName, liveVersion)) {
                _dialogState.value = UpdateUiState.UpdateAvailable(current.release, liveVersion)
            } else {
                _dialogState.value = UpdateUiState.Idle
            }
        } else {
            _dialogState.value = UpdateUiState.Idle
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        awaitingPermissionResume = true
        val opened = ApkVerifierAndInstaller.openManageUnknownSourcesSettings(context)
        if (opened.isFailure) {
            awaitingPermissionResume = false
            val current = _dialogState.value
            val release = (current as? UpdateUiState.PermissionRequired)?.release
            _dialogState.value = UpdateUiState.Error(
                kind = UpdateErrorKind.PERMISSION_DENIED,
                detail = opened.exceptionOrNull()?.message.orEmpty(),
                release = release,
                canRetryDownload = false
            )
        }
    }

    fun triggerInstall(context: Context) {
        val current = _dialogState.value
        val (release, apkFile, verification) = when (current) {
            is UpdateUiState.ReadyToInstall -> Triple(current.release, current.apkFile, current.verification)
            is UpdateUiState.PermissionRequired -> Triple(current.release, current.apkFile, current.verification)
            else -> return
        }

        if (!apkFile.exists()) {
            _dialogState.value = UpdateUiState.Error(
                kind = UpdateErrorKind.FILE_MISSING,
                release = release,
                canRetryDownload = true
            )
            return
        }

        val liveVersion = ApkVerifierAndInstaller.getInstalledVersionName(context)
        if (!SemVer.isNewer(release.tagName, liveVersion)) {
            ApkVerifierAndInstaller.cleanupUpdatesDir(context)
            _dialogState.value = UpdateUiState.Idle
            return
        }

        when (val result = ApkVerifierAndInstaller.launchInstallIntent(context, apkFile)) {
            InstallLaunchResult.Launched -> {
                awaitingPermissionResume = false
                _dialogState.value = UpdateUiState.ReadyToInstall(release, apkFile, verification)
            }
            InstallLaunchResult.PermissionRequired -> {
                _dialogState.value = UpdateUiState.PermissionRequired(release, apkFile, verification)
            }
            is InstallLaunchResult.Failure -> {
                _dialogState.value = UpdateUiState.Error(
                    kind = result.kind,
                    detail = result.detail,
                    release = release,
                    canRetryDownload = result.kind == UpdateErrorKind.FILE_MISSING ||
                        result.kind == UpdateErrorKind.INVALID_ARCHIVE
                )
            }
        }
    }

    fun onHostResumed(context: Context) {
        val current = _dialogState.value
        val liveVersion = ApkVerifierAndInstaller.getInstalledVersionName(context)
        repository.clearDismissedVersionIfInstalled(liveVersion)

        // If the app was updated while in the installer, clean up downloaded APKs and close dialog.
        when (current) {
            is UpdateUiState.UpdateAvailable -> if (!SemVer.isNewer(current.release.tagName, liveVersion)) {
                ApkVerifierAndInstaller.cleanupUpdatesDir(context)
                _dialogState.value = UpdateUiState.Idle
                return
            }
            is UpdateUiState.ReadyToInstall -> if (!SemVer.isNewer(current.release.tagName, liveVersion)) {
                ApkVerifierAndInstaller.cleanupUpdatesDir(context)
                _dialogState.value = UpdateUiState.Idle
                return
            }
            is UpdateUiState.PermissionRequired -> {
                if (!SemVer.isNewer(current.release.tagName, liveVersion)) {
                    ApkVerifierAndInstaller.cleanupUpdatesDir(context)
                    _dialogState.value = UpdateUiState.Idle
                    return
                }
                if (!current.apkFile.exists()) {
                    awaitingPermissionResume = false
                    _dialogState.value = UpdateUiState.Error(
                        kind = UpdateErrorKind.FILE_MISSING,
                        release = current.release,
                        canRetryDownload = true
                    )
                    return
                }
                if (ApkVerifierAndInstaller.canRequestPackageInstalls(context)) {
                    _dialogState.value = UpdateUiState.ReadyToInstall(
                        current.release,
                        current.apkFile,
                        current.verification
                    )
                    if (awaitingPermissionResume) {
                        awaitingPermissionResume = false
                        triggerInstall(context)
                    }
                }
            }
            else -> Unit
        }
    }

    override fun onCleared() {
        activeCall?.cancel()
        activeCall = null
        super.onCleared()
    }
}
