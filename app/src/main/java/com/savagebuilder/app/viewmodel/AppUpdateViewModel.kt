package com.savagebuilder.app.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.savagebuilder.app.data.ApkVerifierAndInstaller
import com.savagebuilder.app.data.ApkVerificationResult
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.AppUpdateRepository
import com.savagebuilder.app.data.ExternalDataFolderManager
import com.savagebuilder.app.data.InstallLaunchResult
import com.savagebuilder.app.data.ReleaseInfo
import com.savagebuilder.app.data.SavedApkLocation
import com.savagebuilder.app.data.SemVer
import com.savagebuilder.app.data.UpdateCheckResult
import com.savagebuilder.app.data.UpdateDownloadException
import com.savagebuilder.app.data.UpdateErrorKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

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

    data class ManualReinstallRequired(
        val release: ReleaseInfo,
        val internalApkFile: File?,
        val assetName: String,
        val hasExternalFolderConfigured: Boolean,
        val savedLocation: SavedApkLocation? = null,
        val isSaving: Boolean = false,
        val saveError: String? = null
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
    REPO_NOT_FOUND,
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
    val rateLimitResetEpochMs: Long = 0L,
    val channelChangedNeedsCheck: Boolean = false,
    val includePrerelease: Boolean = false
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

    private val initialIncludePrerelease: Boolean =
        AppSettingsRepository.getInstance(application).settings.value.includePrereleaseUpdates

    private val _settingsSummary = MutableStateFlow(
        UpdateSettingsSummary(
            currentVersion = ApkVerifierAndInstaller.getInstalledVersionName(application),
            lastCheckEpochMs = repository.getCacheState().lastCheckEpochMs,
            rateLimitResetEpochMs = repository.getCacheState().rateLimitResetEpochMs,
            includePrerelease = initialIncludePrerelease
        )
    )
    val settingsSummary: StateFlow<UpdateSettingsSummary> = _settingsSummary.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<UpdateFeedbackEvent>(extraBufferCapacity = 4)
    val feedbackEvents: SharedFlow<UpdateFeedbackEvent> = _feedbackEvents.asSharedFlow()

    private val startupCheckStarted = AtomicBoolean(false)
    private val downloadGeneration = AtomicLong(0L)
    private var currentIncludePrerelease: Boolean = initialIncludePrerelease
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    @Volatile
    private var activeCall: Call? = null
    private var awaitingPermissionResume = false

    init {
        val currentVersion = ApkVerifierAndInstaller.getInstalledVersionName(application)
        repository.clearDismissedVersionIfInstalled(currentVersion)
    }

    fun checkOnStartupIfEnabled(autoUpdateEnabled: Boolean, includePrerelease: Boolean = false) {
        currentIncludePrerelease = includePrerelease
        if (_settingsSummary.value.includePrerelease != includePrerelease) {
            _settingsSummary.value = _settingsSummary.value.copy(includePrerelease = includePrerelease)
        }
        if (!autoUpdateEnabled) return
        if (!startupCheckStarted.compareAndSet(false, true)) return
        performCheck(isManual = false, includePrerelease = includePrerelease)
    }

    fun onIncludePrereleaseChanged(enabled: Boolean) {
        if (currentIncludePrerelease == enabled && _settingsSummary.value.includePrerelease == enabled) {
            return
        }
        currentIncludePrerelease = enabled
        repository.cancelActiveCheck()
        checkJob?.cancel()
        checkJob = null
        repository.clearChannelCache()
        val currentDialog = _dialogState.value
        if (currentDialog is UpdateUiState.UpdateAvailable || currentDialog is UpdateUiState.Error) {
            _dialogState.value = UpdateUiState.Idle
        }
        val app = getApplication<Application>()
        _settingsSummary.value = UpdateSettingsSummary(
            currentVersion = ApkVerifierAndInstaller.getInstalledVersionName(app),
            lastCheckEpochMs = 0L,
            isChecking = false,
            status = UpdateCheckStatus.IDLE,
            latestKnownVersion = null,
            rateLimitResetEpochMs = repository.getCacheState().rateLimitResetEpochMs,
            channelChangedNeedsCheck = true,
            includePrerelease = enabled
        )
    }

    fun checkManually(includePrerelease: Boolean = currentIncludePrerelease) {
        currentIncludePrerelease = includePrerelease
        performCheck(isManual = true, includePrerelease = includePrerelease)
    }

    private fun performCheck(isManual: Boolean, includePrerelease: Boolean) {
        if (checkJob?.isActive == true) return
        val app = getApplication<Application>()
        val liveVersion = ApkVerifierAndInstaller.getInstalledVersionName(app)
        repository.clearDismissedVersionIfInstalled(liveVersion)

        _settingsSummary.value = _settingsSummary.value.copy(
            currentVersion = liveVersion,
            isChecking = true,
            status = UpdateCheckStatus.CHECKING,
            channelChangedNeedsCheck = false,
            includePrerelease = includePrerelease
        )

        checkJob = viewModelScope.launch {
            val result = repository.checkForUpdates(
                isManual = isManual,
                currentVersionName = liveVersion,
                includePrerelease = includePrerelease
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
                        rateLimitResetEpochMs = 0L,
                        channelChangedNeedsCheck = false,
                        includePrerelease = includePrerelease
                    )

                    val currentDialog = _dialogState.value
                    if (stillNewer && !isDismissed && currentDialog is UpdateUiState.Idle) {
                        _dialogState.value = UpdateUiState.UpdateAvailable(
                            release = result.release,
                            currentVersion = refreshedVersion
                        )
                    } else if (stillNewer && isManual && canShowUpdateAvailableDialog(currentDialog)) {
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
                        rateLimitResetEpochMs = 0L,
                        channelChangedNeedsCheck = false,
                        includePrerelease = includePrerelease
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
                        rateLimitResetEpochMs = updatedCache.rateLimitResetEpochMs,
                        channelChangedNeedsCheck = false,
                        includePrerelease = includePrerelease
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
                        UpdateErrorKind.REPO_NOT_FOUND -> UpdateCheckStatus.REPO_NOT_FOUND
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
                        rateLimitResetEpochMs = updatedCache.rateLimitResetEpochMs,
                        channelChangedNeedsCheck = false,
                        includePrerelease = includePrerelease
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
        if (current is UpdateUiState.ManualReinstallRequired) {
            if (current.isSaving) return
            val fileToDelete = current.internalApkFile
            if (fileToDelete != null) {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { fileToDelete.delete() }
                }
            }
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
        val prevJob = downloadJob
        prevJob?.cancel()
        activeCall?.cancel()
        downloadGeneration.incrementAndGet()
        awaitingPermissionResume = false

        _dialogState.value = UpdateUiState.Downloading(
            release = release,
            bytesDownloaded = 0L,
            totalBytes = asset.sizeBytes
        )

        downloadJob = viewModelScope.launch {
            prevJob?.join()
            withContext(Dispatchers.IO) {
                ApkVerifierAndInstaller.cleanupUpdatesDir(app)
            }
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
                if (verification.kind == UpdateErrorKind.SIGNATURE_MISMATCH &&
                    verification.canSaveForManualReinstall
                ) {
                    val hasExternalFolder = !AppSettingsRepository.getInstance(app)
                        .settings.value.dataFolderUri.isNullOrBlank()
                    if (hasExternalFolder) {
                        _dialogState.value = UpdateUiState.ManualReinstallRequired(
                            release = release,
                            internalApkFile = file,
                            assetName = asset.name,
                            hasExternalFolderConfigured = true,
                            savedLocation = null,
                            isSaving = true
                        )
                        val savedResult = ExternalDataFolderManager.getInstance(app)
                            .saveVerifiedUpdateApk(file, asset.name)
                        val latest = _dialogState.value as? UpdateUiState.ManualReinstallRequired
                        if (latest == null || latest.release.tagName != release.tagName) {
                            withContext(Dispatchers.IO) { runCatching { file.delete() } }
                            return@launch
                        }
                        savedResult.onSuccess { (label, savedName) ->
                            withContext(Dispatchers.IO) { runCatching { file.delete() } }
                            _dialogState.value = latest.copy(
                                internalApkFile = null,
                                assetName = savedName,
                                hasExternalFolderConfigured = true,
                                savedLocation = SavedApkLocation.ExternalDataFolder(label, savedName),
                                isSaving = false,
                                saveError = null
                            )
                        }.onFailure { err ->
                            _dialogState.value = latest.copy(
                                internalApkFile = file,
                                assetName = asset.name,
                                hasExternalFolderConfigured = true,
                                savedLocation = null,
                                isSaving = false,
                                saveError = err.message
                            )
                        }
                    } else {
                        _dialogState.value = UpdateUiState.ManualReinstallRequired(
                            release = release,
                            internalApkFile = file,
                            assetName = asset.name,
                            hasExternalFolderConfigured = false,
                            savedLocation = null,
                            isSaving = false
                        )
                    }
                    return@launch
                }

                withContext(Dispatchers.IO) { runCatching { file.delete() } }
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
        val prevJob = downloadJob
        val callToCancel = activeCall
        activeCall = null
        downloadJob = null
        val gen = downloadGeneration.incrementAndGet()
        callToCancel?.cancel()
        prevJob?.cancel()
        awaitingPermissionResume = false

        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            prevJob?.join()
            if (downloadGeneration.get() == gen) {
                ApkVerifierAndInstaller.cleanupUpdatesDir(app)
            }
        }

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

    fun saveManualReinstallApkToDownloads() {
        val current = _dialogState.value as? UpdateUiState.ManualReinstallRequired ?: return
        val sourceFile = current.internalApkFile ?: return
        if (current.isSaving) return
        val app = getApplication<Application>()
        _dialogState.value = current.copy(isSaving = true, saveError = null)
        viewModelScope.launch {
            val res = ApkVerifierAndInstaller.saveApkToDownloads(app, sourceFile, current.assetName)
            val latest = _dialogState.value as? UpdateUiState.ManualReinstallRequired
            if (latest == null || latest.release.tagName != current.release.tagName) {
                if (res.isSuccess) withContext(Dispatchers.IO) { runCatching { sourceFile.delete() } }
                return@launch
            }
            res.onSuccess { savedName ->
                withContext(Dispatchers.IO) { runCatching { sourceFile.delete() } }
                _dialogState.value = latest.copy(
                    internalApkFile = null,
                    assetName = savedName,
                    savedLocation = SavedApkLocation.Downloads(savedName),
                    isSaving = false,
                    saveError = null
                )
            }.onFailure { err ->
                _dialogState.value = latest.copy(
                    isSaving = false,
                    saveError = err.message
                )
            }
        }
    }

    fun saveManualReinstallApkToDocumentUri(targetUri: Uri) {
        val current = _dialogState.value as? UpdateUiState.ManualReinstallRequired ?: return
        val sourceFile = current.internalApkFile ?: return
        if (current.isSaving) return
        val app = getApplication<Application>()
        _dialogState.value = current.copy(isSaving = true, saveError = null)
        viewModelScope.launch {
            val res = ApkVerifierAndInstaller.copyApkToDocumentUri(app, sourceFile, targetUri)
            val latest = _dialogState.value as? UpdateUiState.ManualReinstallRequired
            if (latest == null || latest.release.tagName != current.release.tagName) {
                if (res.isSuccess) withContext(Dispatchers.IO) { runCatching { sourceFile.delete() } }
                return@launch
            }
            res.onSuccess {
                val resolvedName = ApkVerifierAndInstaller.resolveDisplayName(app, targetUri, current.assetName)
                withContext(Dispatchers.IO) { runCatching { sourceFile.delete() } }
                _dialogState.value = latest.copy(
                    internalApkFile = null,
                    assetName = resolvedName,
                    savedLocation = SavedApkLocation.CustomDocument(resolvedName),
                    isSaving = false,
                    saveError = null
                )
            }.onFailure { err ->
                _dialogState.value = latest.copy(
                    isSaving = false,
                    saveError = err.message
                )
            }
        }
    }

    fun uninstallCurrentApp(context: Context) {
        val current = _dialogState.value as? UpdateUiState.ManualReinstallRequired ?: return
        if (current.savedLocation == null) return
        ApkVerifierAndInstaller.launchUninstallCurrentApp(context)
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
            val appCtx = context.applicationContext ?: context
            viewModelScope.launch(Dispatchers.IO) {
                ApkVerifierAndInstaller.cleanupUpdatesDir(appCtx)
            }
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
                cleanupUpdatesAsync(context)
                _dialogState.value = UpdateUiState.Idle
                return
            }
            is UpdateUiState.ReadyToInstall -> if (!SemVer.isNewer(current.release.tagName, liveVersion)) {
                cleanupUpdatesAsync(context)
                _dialogState.value = UpdateUiState.Idle
                return
            }
            is UpdateUiState.PermissionRequired -> {
                if (!SemVer.isNewer(current.release.tagName, liveVersion)) {
                    cleanupUpdatesAsync(context)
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

    private fun cleanupUpdatesAsync(context: Context) {
        val appCtx = context.applicationContext ?: context
        viewModelScope.launch(Dispatchers.IO) {
            ApkVerifierAndInstaller.cleanupUpdatesDir(appCtx)
        }
    }

    override fun onCleared() {
        repository.cancelActiveCheck()
        activeCall?.cancel()
        activeCall = null
        super.onCleared()
    }

    companion object {
        internal fun canShowUpdateAvailableDialog(current: UpdateUiState): Boolean =
            current is UpdateUiState.Idle ||
                current is UpdateUiState.UpdateAvailable ||
                current is UpdateUiState.Error
    }
}
