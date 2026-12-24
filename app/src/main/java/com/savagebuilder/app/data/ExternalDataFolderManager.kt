package com.savagebuilder.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.savagebuilder.app.model.runCancellableCatching
import java.io.File

enum class DataFolderSyncStatus {
    UNCONFIGURED,
    IDLE,
    SYNCING,
    SYNCED,
    ACCESS_LOST,
    ERROR
}

data class DataFolderUiState(
    val isConfigured: Boolean = false,
    val folderLabel: String? = null,
    val status: DataFolderSyncStatus = DataFolderSyncStatus.UNCONFIGURED,
    val lastSyncEpochMs: Long = 0L,
    val lastError: String? = null
)

sealed interface ConnectFolderResult {
    data class ConnectedAndSynced(
        val label: String,
        val report: DataFolderSyncReport
    ) : ConnectFolderResult

    data class ConflictDetected(
        val resolvedDocumentUri: String,
        val label: String,
        val inspection: DataFolderInspection
    ) : ConnectFolderResult
}

class ExternalDataFolderManager private constructor(
    private val appContext: Context,
    private val settingsRepository: AppSettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val localRoot: File get() = appContext.filesDir

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<DataFolderUiState> = _state.asStateFlow()

    private fun buildInitialState(): DataFolderUiState {
        val settings = settingsRepository.settings.value
        val hasUri = !settings.dataFolderUri.isNullOrBlank()
        return if (!hasUri) {
            DataFolderUiState(
                isConfigured = false,
                folderLabel = null,
                status = DataFolderSyncStatus.UNCONFIGURED,
                lastSyncEpochMs = 0L
            )
        } else {
            DataFolderUiState(
                isConfigured = true,
                folderLabel = settings.dataFolderLabel ?: SafDataFolderHelper.DEFAULT_FOLDER_NAME,
                status = DataFolderSyncStatus.IDLE,
                lastSyncEpochMs = settings.dataFolderLastSyncEpochMs
            )
        }
    }

    suspend fun connectSelectedTree(
        selectedTreeUri: Uri,
        createDefaultSubdir: Boolean
    ): Result<ConnectFolderResult> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCancellableCatching {
                val (resolvedDocUri, label) = SafDataFolderHelper.resolveTargetForSelection(
                    context = appContext,
                    selectedTreeUri = selectedTreeUri,
                    createDefaultSubdir = createDefaultSubdir
                ) ?: error("Could not access selected folder")

                val adapter = SafDataFolderHelper.resolveAdapter(appContext, resolvedDocUri.toString())
                    ?: error("Read/write permission for selected folder was not granted")

                val inspection = ExternalDataFolderSyncEngine.inspect(localRoot, adapter)
                if (inspection.hasConflict) {
                    return@runCancellableCatching ConnectFolderResult.ConflictDetected(
                        resolvedDocumentUri = resolvedDocUri.toString(),
                        label = label,
                        inspection = inspection
                    )
                }

                settingsRepository.setDataFolder(resolvedDocUri.toString(), label, markSetupCompleted = true)
                _state.value = DataFolderUiState(
                    isConfigured = true,
                    folderLabel = label,
                    status = DataFolderSyncStatus.SYNCING,
                    lastSyncEpochMs = settingsRepository.settings.value.dataFolderLastSyncEpochMs
                )

                val mode = if (inspection.hasExternalData && !inspection.hasLocalData) {
                    DataFolderConflictMode.LOAD_FROM_EXTERNAL
                } else {
                    DataFolderConflictMode.MERGE_NEWEST
                }
                val report = ExternalDataFolderSyncEngine.syncInitial(localRoot, adapter, mode)
                applyReloadIfNeeded(report)
                finishSyncState(label, report)
                ConnectFolderResult.ConnectedAndSynced(label, report)
            }.onFailure { err ->
                val settings = settingsRepository.settings.value
                _state.value = _state.value.copy(
                    status = if (settings.dataFolderUri.isNullOrBlank()) {
                        DataFolderSyncStatus.UNCONFIGURED
                    } else {
                        DataFolderSyncStatus.ERROR
                    },
                    lastError = err.message
                )
            }
        }
    }

    suspend fun resolveConnectConflict(
        resolvedDocumentUri: String,
        label: String,
        mode: DataFolderConflictMode
    ): Result<DataFolderSyncReport> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCancellableCatching {
                val adapter = SafDataFolderHelper.resolveAdapter(appContext, resolvedDocumentUri)
                    ?: error("Selected folder is no longer accessible")

                settingsRepository.setDataFolder(resolvedDocumentUri, label, markSetupCompleted = true)
                _state.value = DataFolderUiState(
                    isConfigured = true,
                    folderLabel = label,
                    status = DataFolderSyncStatus.SYNCING,
                    lastSyncEpochMs = settingsRepository.settings.value.dataFolderLastSyncEpochMs
                )

                val report = ExternalDataFolderSyncEngine.syncInitial(localRoot, adapter, mode)
                applyReloadIfNeeded(report)
                finishSyncState(label, report)
                report
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    status = DataFolderSyncStatus.ERROR,
                    lastError = err.message
                )
            }
        }
    }

    fun disconnectFolder() {
        settingsRepository.setDataFolder(uri = null, label = null, markSetupCompleted = true)
        _state.value = DataFolderUiState(
            isConfigured = false,
            folderLabel = null,
            status = DataFolderSyncStatus.UNCONFIGURED,
            lastSyncEpochMs = 0L
        )
    }

    fun skipInitialSetup() {
        settingsRepository.markDataFolderSetupCompleted()
    }

    suspend fun syncNow(): Result<DataFolderSyncReport> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCancellableCatching {
                val settings = settingsRepository.settings.value
                val uriStr = settings.dataFolderUri ?: error("No external data folder configured")
                val label = settings.dataFolderLabel ?: SafDataFolderHelper.DEFAULT_FOLDER_NAME
                val adapter = SafDataFolderHelper.resolveAdapter(appContext, uriStr) ?: run {
                    _state.value = DataFolderUiState(
                        isConfigured = true,
                        folderLabel = label,
                        status = DataFolderSyncStatus.ACCESS_LOST,
                        lastSyncEpochMs = settings.dataFolderLastSyncEpochMs
                    )
                    error("External folder access lost")
                }

                _state.value = _state.value.copy(
                    isConfigured = true,
                    folderLabel = label,
                    status = DataFolderSyncStatus.SYNCING,
                    lastError = null
                )

                val report = ExternalDataFolderSyncEngine.mergeNewest(localRoot, adapter)
                applyReloadIfNeeded(report)
                finishSyncState(label, report)
                report
            }
        }
    }

    fun triggerBackgroundPull() {
        val uriStr = settingsRepository.settings.value.dataFolderUri
        if (uriStr.isNullOrBlank()) return
        scope.launch {
            syncNow()
        }
    }

    fun notifyLocalFileChanged(relativePath: String) {
        val uriStr = settingsRepository.settings.value.dataFolderUri
        if (uriStr.isNullOrBlank()) return
        scope.launch {
            syncMutex.withLock {
                val settings = settingsRepository.settings.value
                val activeUri = settings.dataFolderUri ?: return@withLock
                val label = settings.dataFolderLabel ?: SafDataFolderHelper.DEFAULT_FOLDER_NAME
                val adapter = SafDataFolderHelper.resolveAdapter(appContext, activeUri) ?: run {
                    _state.value = _state.value.copy(
                        isConfigured = true,
                        folderLabel = label,
                        status = DataFolderSyncStatus.ACCESS_LOST
                    )
                    return@withLock
                }
                val ok = ExternalDataFolderSyncEngine.pushRelativeFile(localRoot, adapter, relativePath)
                if (ok) {
                    val now = System.currentTimeMillis()
                    settingsRepository.setDataFolderLastSync(now)
                    _state.value = DataFolderUiState(
                        isConfigured = true,
                        folderLabel = label,
                        status = DataFolderSyncStatus.SYNCED,
                        lastSyncEpochMs = now
                    )
                } else {
                    _state.value = _state.value.copy(
                        status = DataFolderSyncStatus.ERROR,
                        lastError = "Failed to write $relativePath"
                    )
                }
            }
        }
    }

    fun notifyLocalFileDeleted(relativePath: String) {
        val uriStr = settingsRepository.settings.value.dataFolderUri
        if (uriStr.isNullOrBlank()) return
        scope.launch {
            syncMutex.withLock {
                val settings = settingsRepository.settings.value
                val activeUri = settings.dataFolderUri ?: return@withLock
                val label = settings.dataFolderLabel ?: SafDataFolderHelper.DEFAULT_FOLDER_NAME
                val adapter = SafDataFolderHelper.resolveAdapter(appContext, activeUri) ?: run {
                    _state.value = _state.value.copy(
                        isConfigured = true,
                        folderLabel = label,
                        status = DataFolderSyncStatus.ACCESS_LOST
                    )
                    return@withLock
                }
                val ok = ExternalDataFolderSyncEngine.deleteRelativeFile(adapter, relativePath)
                if (ok) {
                    val now = System.currentTimeMillis()
                    settingsRepository.setDataFolderLastSync(now)
                    _state.value = DataFolderUiState(
                        isConfigured = true,
                        folderLabel = label,
                        status = DataFolderSyncStatus.SYNCED,
                        lastSyncEpochMs = now
                    )
                }
            }
        }
    }

    suspend fun saveVerifiedUpdateApk(
        sourceApk: File,
        assetName: String
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCancellableCatching {
                require(sourceApk.isFile) { "Source APK file not found" }
                val settings = settingsRepository.settings.value
                val uriStr = settings.dataFolderUri ?: error("No external data folder configured")
                val label = settings.dataFolderLabel ?: SafDataFolderHelper.DEFAULT_FOLDER_NAME
                val adapter = SafDataFolderHelper.resolveAdapter(appContext, uriStr) ?: run {
                    _state.value = _state.value.copy(
                        isConfigured = true,
                        folderLabel = label,
                        status = DataFolderSyncStatus.ACCESS_LOST
                    )
                    error("External folder access lost")
                }
                val savedName = saveVerifiedUpdateApkToAdapter(sourceApk, assetName, adapter)
                    .getOrThrow()
                label to savedName
            }
        }
    }

    private suspend fun applyReloadIfNeeded(report: DataFolderSyncReport) {
        if (report.modulesChanged) {
            CustomModuleRepository.getInstance(appContext).reloadFromDisk()
        }
        if (report.charactersChanged) {
            CharacterRepository.getInstance(appContext).reloadFromDisk()
        }
    }

    private fun finishSyncState(label: String, report: DataFolderSyncReport) {
        if (report.errors == 0) {
            settingsRepository.setDataFolderLastSync(report.timestampMs)
            _state.value = DataFolderUiState(
                isConfigured = true,
                folderLabel = label,
                status = DataFolderSyncStatus.SYNCED,
                lastSyncEpochMs = report.timestampMs,
                lastError = null
            )
        } else {
            _state.value = DataFolderUiState(
                isConfigured = true,
                folderLabel = label,
                status = DataFolderSyncStatus.ERROR,
                lastSyncEpochMs = settingsRepository.settings.value.dataFolderLastSyncEpochMs,
                lastError = "Sync completed with ${report.errors} error(s)"
            )
        }
    }

    companion object {
        const val UPDATES_SUBDIR = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

        internal fun saveVerifiedUpdateApkToAdapter(
            sourceApk: File,
            assetName: String,
            rootAdapter: DataFolderTreeAdapter
        ): Result<String> = runCatching {
            require(sourceApk.isFile) { "Source APK file not found" }
            val safeName = ApkVerifierAndInstaller.sanitizeApkFileName(assetName)
            val updatesDir = rootAdapter.ensureSubdir(UPDATES_SUBDIR)
                ?: error("Could not create updates folder")
            val oldApks = updatesDir.listEntries()
                .filter { !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true) && it.name != safeName }
                .map { it.name }

            val written = updatesDir.writeFromFile(safeName, APK_MIME_TYPE, sourceApk)
            check(written) { "Failed to write APK into updates folder" }

            // Remove old APKs only AFTER the new APK has been written completely.
            for (oldName in oldApks) {
                updatesDir.deleteEntry(oldName)
            }
            safeName
        }

        @Volatile
        private var instance: ExternalDataFolderManager? = null

        fun getInstance(context: Context): ExternalDataFolderManager {
            val appCtx = context.applicationContext ?: context
            return instance ?: synchronized(this) {
                instance ?: ExternalDataFolderManager(
                    appContext = appCtx,
                    settingsRepository = AppSettingsRepository.getInstance(appCtx)
                ).also { instance = it }
            }
        }

        fun maybeNotifyFileWritten(context: Context?, targetFile: File) {
            val ctx = context ?: return
            val relative = resolveRelativePathUnderFilesDir(ctx, targetFile) ?: return
            val settings = AppSettingsRepository.getInstance(ctx).settings.value
            if (settings.dataFolderUri.isNullOrBlank()) return
            getInstance(ctx).notifyLocalFileChanged(relative)
        }

        fun maybeNotifyFileDeleted(context: Context?, targetFile: File) {
            val ctx = context ?: return
            val relative = resolveRelativePathUnderFilesDir(ctx, targetFile) ?: return
            val settings = AppSettingsRepository.getInstance(ctx).settings.value
            if (settings.dataFolderUri.isNullOrBlank()) return
            getInstance(ctx).notifyLocalFileDeleted(relative)
        }

        fun maybeNotifyPortraitPathWritten(context: Context?, path: String?) {
            if (path.isNullOrBlank()) return
            maybeNotifyFileWritten(context, File(path))
        }

        private fun resolveRelativePathUnderFilesDir(context: Context, file: File): String? {
            val rootPath = runCatching { context.filesDir.canonicalPath }.getOrNull() ?: return null
            val targetPath = runCatching { file.canonicalPath }.getOrNull() ?: return null
            val prefix = if (rootPath.endsWith(File.separator)) rootPath else "$rootPath${File.separator}"
            return if (targetPath.startsWith(prefix)) {
                targetPath.removePrefix(prefix).replace(File.separatorChar, '/')
            } else {
                null
            }
        }
    }
}
