package com.savagebuilder.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.AppThemeMode
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.ConnectFolderResult
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.data.DataFolderUiState
import com.savagebuilder.app.data.ExternalDataFolderManager
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.PortraitBitmapCache
import com.savagebuilder.app.data.UpdateErrorKind
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.components.AppUpdateDialog
import com.savagebuilder.app.ui.components.DataFolderConflictDialog
import com.savagebuilder.app.ui.components.FirstLaunchDataFolderDialog
import com.savagebuilder.app.ui.screens.BuilderScreen
import com.savagebuilder.app.ui.screens.CharacterSheetScreen
import com.savagebuilder.app.ui.screens.GearConstructorScreen
import com.savagebuilder.app.ui.screens.RaceConstructorScreen
import com.savagebuilder.app.ui.screens.RosterScreen
import kotlinx.coroutines.launch
import com.savagebuilder.app.ui.theme.ProvideAppLocale
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import com.savagebuilder.app.viewmodel.AppUpdateViewModel
import com.savagebuilder.app.viewmodel.BuilderStep
import com.savagebuilder.app.viewmodel.BuilderViewModel
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import com.savagebuilder.app.viewmodel.GearConstructorViewModel
import com.savagebuilder.app.viewmodel.RaceConstructorViewModel
import com.savagebuilder.app.viewmodel.RosterViewModel
import com.savagebuilder.app.viewmodel.UpdateFeedbackEvent
import com.savagebuilder.app.viewmodel.UpdateSettingsSummary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocalizationCatalog.attachContext(applicationContext)
        PortraitBitmapCache.configure(applicationContext)
        SwadeCatalog.prepareAsyncInitialization(applicationContext)
        enableEdgeToEdge()
        setContent {
            LaunchedEffect(applicationContext) {
                CustomModuleRepository.getInstance(applicationContext)
                SwadeCatalog.initAsync(applicationContext)
                CharacterRepository.getInstance(applicationContext).ensureLoaded()
            }
            val settingsRepository = remember(applicationContext) {
                AppSettingsRepository.getInstance(applicationContext)
            }
            val appSettings by settingsRepository.settings.collectAsStateWithLifecycle()
            val locState by LocalizationCatalog.state.collectAsStateWithLifecycle()
            val darkTheme = when (appSettings.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            LaunchedEffect(darkTheme) {
                val style = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            SavageBuilderTheme(darkTheme = darkTheme) {
                ProvideAppLocale(
                    languageCode = locState.activeLanguageCode,
                    revision = locState.revision
                ) {
                    val updateViewModel: AppUpdateViewModel = viewModel()
                    val updateDialogState by updateViewModel.dialogState.collectAsStateWithLifecycle()
                    val updateSummary by updateViewModel.settingsSummary.collectAsStateWithLifecycle()
                    val dataFolderManager = remember(applicationContext) {
                        ExternalDataFolderManager.getInstance(applicationContext)
                    }
                    val dataFolderState by dataFolderManager.state.collectAsStateWithLifecycle()
                    val appScope = rememberCoroutineScope()
                    val localizedContext = LocalContext.current
                    val lifecycleOwner = LocalLifecycleOwner.current

                    var pendingCreateDefaultSubdir by remember { mutableStateOf(false) }
                    var pendingFolderConflict by remember {
                        mutableStateOf<ConnectFolderResult.ConflictDetected?>(null)
                    }

                    val openDocumentTreeLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocumentTree()
                    ) { treeUri ->
                        if (treeUri == null) return@rememberLauncherForActivityResult
                        val createSubdir = pendingCreateDefaultSubdir
                        appScope.launch {
                            dataFolderManager.connectSelectedTree(
                                selectedTreeUri = treeUri,
                                createDefaultSubdir = createSubdir
                            ).onSuccess { result ->
                                when (result) {
                                    is ConnectFolderResult.ConnectedAndSynced -> {
                                        Toast.makeText(
                                            localizedContext,
                                            localizedContext.getString(R.string.data_folder_connected_toast, result.label),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    is ConnectFolderResult.ConflictDetected -> {
                                        pendingFolderConflict = result
                                    }
                                }
                            }.onFailure {
                                Toast.makeText(
                                    localizedContext,
                                    localizedContext.getString(R.string.data_folder_connect_error_toast),
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }

                    LaunchedEffect(updateViewModel, appSettings.autoUpdateCheckEnabled) {
                        updateViewModel.checkOnStartupIfEnabled(
                            autoUpdateEnabled = appSettings.autoUpdateCheckEnabled,
                            includePrerelease = appSettings.includePrereleaseUpdates
                        )
                    }

                    DisposableEffect(lifecycleOwner, updateViewModel, dataFolderManager, this@MainActivity) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                updateViewModel.onHostResumed(this@MainActivity)
                                dataFolderManager.triggerBackgroundPull()
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    val latestIncludePrerelease by rememberUpdatedState(appSettings.includePrereleaseUpdates)

                    LaunchedEffect(updateViewModel, localizedContext) {
                        updateViewModel.feedbackEvents.collect { event ->
                            val message = when (event) {
                                UpdateFeedbackEvent.UpToDate ->
                                    localizedContext.getString(R.string.update_feedback_up_to_date)
                                is UpdateFeedbackEvent.CheckError -> when (event.kind) {
                                    UpdateErrorKind.NO_INTERNET ->
                                        localizedContext.getString(R.string.update_error_no_internet)
                                    UpdateErrorKind.RATE_LIMITED ->
                                        localizedContext.getString(R.string.update_error_rate_limited)
                                    UpdateErrorKind.FORBIDDEN ->
                                        localizedContext.getString(R.string.update_error_forbidden)
                                    UpdateErrorKind.REPO_NOT_FOUND ->
                                        localizedContext.getString(R.string.update_error_repo_not_found)
                                    UpdateErrorKind.NO_STABLE_RELEASE ->
                                        if (latestIncludePrerelease) {
                                            localizedContext.getString(R.string.update_status_no_releases)
                                        } else {
                                            localizedContext.getString(R.string.update_error_no_stable)
                                        }
                                    UpdateErrorKind.SERVER_ERROR ->
                                        localizedContext.getString(R.string.update_error_server)
                                    UpdateErrorKind.INVALID_RESPONSE ->
                                        localizedContext.getString(R.string.update_error_invalid_response)
                                    else ->
                                        localizedContext.getString(R.string.update_status_error)
                                }
                            }
                            Toast.makeText(localizedContext, message, Toast.LENGTH_LONG).show()
                        }
                    }

                    AppNavigation(
                        updateSummary = updateSummary,
                        onToggleIncludePrerelease = updateViewModel::onIncludePrereleaseChanged,
                        onCheckForUpdates = {
                            updateViewModel.checkManually(latestIncludePrerelease)
                        },
                        dataFolderState = dataFolderState,
                        onChooseDataFolder = {
                            pendingCreateDefaultSubdir = false
                            openDocumentTreeLauncher.launch(null)
                        },
                        onSyncDataFolderNow = {
                            appScope.launch {
                                dataFolderManager.syncNow().onSuccess {
                                    Toast.makeText(
                                        localizedContext,
                                        localizedContext.getString(R.string.data_folder_sync_done_toast),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure {
                                    Toast.makeText(
                                        localizedContext,
                                        localizedContext.getString(R.string.data_folder_sync_error_toast),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onDisconnectDataFolder = dataFolderManager::disconnectFolder
                    )

                    val activeConflict = pendingFolderConflict
                    if (activeConflict != null) {
                        DataFolderConflictDialog(
                            folderLabel = activeConflict.label,
                            inspection = activeConflict.inspection,
                            onChooseMode = { mode ->
                                pendingFolderConflict = null
                                appScope.launch {
                                    dataFolderManager.resolveConnectConflict(
                                        resolvedDocumentUri = activeConflict.resolvedDocumentUri,
                                        label = activeConflict.label,
                                        mode = mode
                                    ).onSuccess {
                                        Toast.makeText(
                                            localizedContext,
                                            localizedContext.getString(R.string.data_folder_connected_toast, activeConflict.label),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }.onFailure {
                                        Toast.makeText(
                                            localizedContext,
                                            localizedContext.getString(R.string.data_folder_connect_error_toast),
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                            onCancel = { pendingFolderConflict = null }
                        )
                    } else if (!appSettings.dataFolderSetupCompleted) {
                        FirstLaunchDataFolderDialog(
                            onCreateDefaultFolder = {
                                pendingCreateDefaultSubdir = true
                                openDocumentTreeLauncher.launch(null)
                            },
                            onChooseCustomFolder = {
                                pendingCreateDefaultSubdir = false
                                openDocumentTreeLauncher.launch(null)
                            },
                            onSkipForNow = dataFolderManager::skipInitialSetup
                        )
                    }

                    val saveApkDocumentLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
                    ) { targetUri ->
                        if (targetUri != null) {
                            updateViewModel.saveManualReinstallApkToDocumentUri(targetUri)
                        }
                    }

                    AppUpdateDialog(
                        state = updateDialogState,
                        onStartDownload = updateViewModel::startDownload,
                        onRemindLater = updateViewModel::remindLater,
                        onCancelDownload = updateViewModel::cancelDownload,
                        onOpenPermissionSettings = {
                            updateViewModel.openInstallPermissionSettings(this@MainActivity)
                        },
                        onInstallNow = {
                            updateViewModel.triggerInstall(this@MainActivity)
                        },
                        onSaveApkToDownloads = { assetName ->
                            if (com.savagebuilder.app.data.ApkVerifierAndInstaller.isDirectDownloadsSaveSupported()) {
                                updateViewModel.saveManualReinstallApkToDownloads()
                            } else {
                                saveApkDocumentLauncher.launch(
                                    com.savagebuilder.app.data.ApkVerifierAndInstaller.sanitizeApkFileName(assetName)
                                )
                            }
                        },
                        onUninstallCurrentApp = {
                            updateViewModel.uninstallCurrentApp(this@MainActivity)
                        },
                        onDismiss = updateViewModel::dismissDialog
                    )
                }
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        PortraitBitmapCache.onTrimMemory(level)
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        PortraitBitmapCache.onLowMemory()
    }
}

@Composable
fun AppNavigation(
    updateSummary: UpdateSettingsSummary? = null,
    onToggleIncludePrerelease: (Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    dataFolderState: DataFolderUiState? = null,
    onChooseDataFolder: () -> Unit = {},
    onSyncDataFolderNow: () -> Unit = {},
    onDisconnectDataFolder: () -> Unit = {}
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "roster",
        enterTransition = { fadeIn(animationSpec = tween(220)) },
        exitTransition = { fadeOut(animationSpec = tween(180)) },
        popEnterTransition = {
            fadeIn(animationSpec = tween(220)) + scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(220)
            )
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(180)) + scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(180)
            )
        }
    ) {
        composable("roster") {
            val rosterViewModel: RosterViewModel = viewModel(
                key = "roster_local",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        RosterViewModel(CharacterRepository.getInstance(app))
                    }
                }
            )

            RosterScreen(
                viewModel = rosterViewModel,
                onCreateCharacter = { preset ->
                    val presetParam = preset ?: "blank"
                    navController.navigate("builder?preset=$presetParam")
                },
                onOpenSheet = { charId ->
                    navController.navigate("sheet/$charId")
                },
                onCreateCharacterInFolder = { preset, folderId ->
                    val presetParam = preset ?: "blank"
                    val folderParam = android.net.Uri.encode(folderId.orEmpty())
                    navController.navigate("builder?preset=$presetParam&folderId=$folderParam")
                },
                onOpenRaceConstructor = { moduleId ->
                    val param = android.net.Uri.encode(moduleId.orEmpty())
                    navController.navigate("race_constructor?moduleId=$param")
                },
                onOpenGearConstructor = { moduleId ->
                    val param = android.net.Uri.encode(moduleId.orEmpty())
                    navController.navigate("gear_constructor?moduleId=$param")
                },
                updateSummary = updateSummary,
                onToggleIncludePrerelease = onToggleIncludePrerelease,
                onCheckForUpdates = onCheckForUpdates,
                dataFolderState = dataFolderState,
                onChooseDataFolder = onChooseDataFolder,
                onSyncDataFolderNow = onSyncDataFolderNow,
                onDisconnectDataFolder = onDisconnectDataFolder
            )
        }

        composable(
            route = "builder?preset={preset}&folderId={folderId}",
            arguments = listOf(
                navArgument("preset") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("folderId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val rawPreset = backStackEntry.arguments?.getString("preset").orEmpty()
            val preset = rawPreset.takeIf { it.isNotBlank() && it != "blank" }
            val rawFolderId = backStackEntry.arguments?.getString("folderId").orEmpty()
            val initialFolderId = rawFolderId.takeIf { it.isNotBlank() }

            val builderViewModel: BuilderViewModel = viewModel(
                key = "builder_create_${preset ?: "blank"}_${initialFolderId ?: "default"}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        BuilderViewModel(
                            repository = CharacterRepository.getInstance(app),
                            initialStep = BuilderStep.CONCEPT_ANCESTRY,
                            presetArchetype = preset,
                            initialFolderId = initialFolderId
                        )
                    }
                }
            )

            BuilderScreen(
                viewModel = builderViewModel,
                onNavigateBack = { navController.popBackStack() },
                onCharacterCreated = { newId ->
                    navController.navigate("sheet/$newId") {
                        popUpTo("roster") { inclusive = false }
                    }
                }
            )
        }

        composable(
            route = "sheet/{characterId}",
            arguments = listOf(
                navArgument("characterId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val characterId = backStackEntry.arguments?.getString("characterId").orEmpty()
            val sheetViewModel: CharacterSheetViewModel = viewModel(
                key = "sheet_$characterId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        CharacterSheetViewModel(
                            repository = CharacterRepository.getInstance(app),
                            characterId = characterId
                        )
                    }
                }
            )

            CharacterSheetScreen(
                viewModel = sheetViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "race_constructor?moduleId={moduleId}",
            arguments = listOf(
                navArgument("moduleId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val rawModuleId = backStackEntry.arguments?.getString("moduleId").orEmpty()
            val editingModuleId = rawModuleId.takeIf { it.isNotBlank() }

            val raceConstructorViewModel: RaceConstructorViewModel = viewModel(
                key = "race_constructor_${editingModuleId ?: "new"}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        RaceConstructorViewModel(
                            moduleRepository = CustomModuleRepository.getInstance(app),
                            editingModuleId = editingModuleId
                        )
                    }
                }
            )

            RaceConstructorScreen(
                viewModel = raceConstructorViewModel,
                onNavigateBack = { navController.popBackStack() },
                onRaceSaved = { navController.popBackStack() }
            )
        }

        composable(
            route = "gear_constructor?moduleId={moduleId}",
            arguments = listOf(
                navArgument("moduleId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val rawModuleId = backStackEntry.arguments?.getString("moduleId").orEmpty()
            val editingModuleId = rawModuleId.takeIf { it.isNotBlank() }

            val gearConstructorViewModel: GearConstructorViewModel = viewModel(
                key = "gear_constructor_${editingModuleId ?: "new"}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        GearConstructorViewModel(
                            moduleRepository = CustomModuleRepository.getInstance(app),
                            editingModuleId = editingModuleId
                        )
                    }
                }
            )

            GearConstructorScreen(
                viewModel = gearConstructorViewModel,
                onNavigateBack = { navController.popBackStack() },
                onGearSaved = { navController.popBackStack() }
            )
        }
    }
}
