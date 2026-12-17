package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.data.AppSettingsRepository
import com.example.data.CharacterFileActions
import com.example.data.CharacterJsonSerializer
import com.example.data.CustomModuleRepository
import com.example.data.LocalizationCatalog
import com.example.model.CharacterFolder
import com.example.model.SwadeCharacter
import com.example.ui.components.EmptyRosterCard
import com.example.ui.components.FanProductBadgeCard
import com.example.ui.components.RosterFolderBar
import com.example.ui.components.SearchMatchingFolderCard
import com.example.ui.theme.ProvideAppLocale
import com.example.ui.theme.stringResource
import com.example.viewmodel.RosterFolderFilter
import com.example.viewmodel.RosterViewModel
import com.example.viewmodel.UiEvent
import com.example.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RosterScreen(
    viewModel: RosterViewModel,
    onCreateCharacter: (preset: String?) -> Unit,
    onOpenSheet: (characterId: String) -> Unit,
    onCreateCharacterInFolder: ((preset: String?, folderId: String?) -> Unit)? = null,
    onOpenRaceConstructor: (moduleId: String?) -> Unit = {},
    onOpenGearConstructor: (moduleId: String?) -> Unit = {}
) {
    val state by viewModel.rosterState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val baseContext = LocalContext.current
    val settingsRepository = remember(baseContext) { AppSettingsRepository.getInstance(baseContext) }
    remember(baseContext) { CustomModuleRepository.getInstance(baseContext) }
    val appSettings by settingsRepository.settings.collectAsStateWithLifecycle()
    val locState by LocalizationCatalog.state.collectAsStateWithLifecycle()

    ProvideAppLocale(
        languageCode = appSettings.languageCode,
        revision = locState.revision
    ) {
        val context = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }

        var characterToDelete by remember { mutableStateOf<SwadeCharacter?>(null) }
        var characterToMove by remember { mutableStateOf<SwadeCharacter?>(null) }
        var pendingExportCharacter by remember { mutableStateOf<SwadeCharacter?>(null) }
        var pendingImport by remember { mutableStateOf<PendingImportPayload?>(null) }
        var folderDialogRequest by remember { mutableStateOf<FolderDialogRequest?>(null) }
        var folderToDelete by remember { mutableStateOf<CharacterFolder?>(null) }

        var fabMenuExpanded by remember { mutableStateOf(false) }
        var langMenuExpanded by remember { mutableStateOf(false) }
        var showConstructorChoiceDialog by remember { mutableStateOf(false) }
        var showModulesDialog by remember { mutableStateOf(false) }
        var showSettingsDialog by remember { mutableStateOf(false) }
        var showAboutDialog by remember { mutableStateOf(false) }
        var showLicenseDialog by remember { mutableStateOf(false) }

        val currentSuccessContent = (state as? UiState.Success)?.data
        BackHandler(
            enabled = fabMenuExpanded ||
                langMenuExpanded ||
                (currentSuccessContent != null &&
                    (currentSuccessContent.isSearchActive || currentSuccessContent.filter != RosterFolderFilter.All))
        ) {
            when {
                fabMenuExpanded -> fabMenuExpanded = false
                langMenuExpanded -> langMenuExpanded = false
                else -> viewModel.navigateUp()
            }
        }

        val launchCreateCharacter: (String?) -> Unit = { preset ->
            val targetFolderId = viewModel.activeCreateFolderId()
            if (onCreateCharacterInFolder != null) {
                onCreateCharacterInFolder(preset, targetFolderId)
            } else {
                onCreateCharacter(preset)
            }
        }

        val importLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    CharacterFileActions.readJsonFromUri(context, uri)
                        .onSuccess { rawJson ->
                            viewModel.parseImportPreview(rawJson)
                                .onSuccess { parsed ->
                                    pendingImport = PendingImportPayload(
                                        rawJson = rawJson,
                                        heroName = parsed.name,
                                        targetFolderId = viewModel.activeCreateFolderId()
                                    )
                                }
                                .onFailure { err ->
                                    snackbarHostState.showSnackbar(
                                        err.localizedMessage ?: context.getString(R.string.roster_error_read_file)
                                    )
                                }
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(
                                err.localizedMessage ?: context.getString(R.string.roster_error_read_file)
                            )
                        }
                }
            }
        }

        val exportLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            val target = pendingExportCharacter
            pendingExportCharacter = null
            if (uri != null && target != null) {
                coroutineScope.launch {
                    val jsonText = withContext(Dispatchers.IO) {
                        viewModel.exportCharacterJson(target)
                    }
                    CharacterFileActions.writeJsonToUri(context, uri, jsonText)
                        .onSuccess {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.roster_file_saved, target.name)
                            )
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(
                                err.localizedMessage ?: context.getString(R.string.roster_error_save_json)
                            )
                        }
                }
            }
        }

        val launchImportPicker = {
            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }

        LaunchedEffect(viewModel, lifecycleOwner) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiEvents.collect { event ->
                    when (event) {
                        is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                    }
                }
            }
        }

        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 84.dp)
                )
            },
            topBar = {
                RosterTopAppBar(
                    availableLanguages = locState.availableLanguages,
                    activeCode = locState.activeLanguageCode,
                    langMenuExpanded = langMenuExpanded,
                    onLangMenuExpandedChange = { langMenuExpanded = it },
                    onSelectLanguageCode = settingsRepository::setLanguageCode
                )
            }
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val columns = if (maxWidth >= 680.dp) 2 else 1

                when (val current = state) {
                    is UiState.Loading -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        ) {
                            Text(
                                text = current.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    is UiState.Success -> {
                        val content = current.data
                        val characters = content.visibleCharacters
                        val isSearchQueryActive =
                            content.isSearchActive && content.searchQuery.trim().isNotEmpty()

                        val shareCharacter: (SwadeCharacter) -> Unit = { character ->
                            coroutineScope.launch {
                                viewModel.prepareShareJsonFile(character)
                                    .onSuccess { file ->
                                        CharacterFileActions.launchShareJsonIntent(
                                            context = context,
                                            file = file,
                                            characterName = character.name
                                        ).onFailure { err ->
                                            snackbarHostState.showSnackbar(
                                                err.localizedMessage ?: context.getString(R.string.roster_error_share_menu)
                                            )
                                        }
                                    }
                                    .onFailure { err ->
                                        snackbarHostState.showSnackbar(
                                            err.localizedMessage ?: context.getString(R.string.roster_error_prepare_json)
                                        )
                                    }
                            }
                        }

                        Column(modifier = Modifier.fillMaxSize()) {
                            RosterFolderBar(
                                content = content,
                                onSelectAll = viewModel::selectAll,
                                onSelectFolder = viewModel::selectFolder,
                                onNavigateUp = { viewModel.navigateUp() },
                                onCreateFolder = { parentId ->
                                    folderDialogRequest = FolderDialogRequest.Create(
                                        initialParentId = parentId,
                                        purpose = FolderCreatePurpose.BROWSE
                                    )
                                },
                                onEditFolder = { folder ->
                                    folderDialogRequest = FolderDialogRequest.Edit(folder)
                                },
                                onDeleteFolder = { folder ->
                                    folderToDelete = folder
                                },
                                onOpenSearch = viewModel::openSearch,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onCloseSearch = viewModel::closeSearch
                            )

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = 96.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                item(span = { GridItemSpan(columns) }) {
                                    FanProductBadgeCard(
                                        onClick = { showLicenseDialog = true }
                                    )
                                }

                                if (isSearchQueryActive) {
                                    if (content.matchingSearchFolders.isEmpty() && characters.isEmpty()) {
                                        item(span = { GridItemSpan(columns) }, key = "search_empty") {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                                ),
                                                shape = CutCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("folder_search_empty_card")
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(20.dp)
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.folder_search_empty_title),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = stringResource(
                                                            R.string.folder_search_empty_subtitle,
                                                            content.searchQuery.trim()
                                                        ),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    TextButton(
                                                        onClick = viewModel::closeSearch,
                                                        modifier = Modifier.testTag("folder_search_clear_empty_button")
                                                    ) {
                                                        Text(stringResource(R.string.folder_search_close_cd))
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        if (content.matchingSearchFolders.isNotEmpty()) {
                                            item(span = { GridItemSpan(columns) }, key = "search_folders_header") {
                                                Text(
                                                    text = stringResource(R.string.folder_search_folders_header),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .padding(top = 4.dp)
                                                        .testTag("folder_search_folders_header")
                                                )
                                            }
                                            items(
                                                items = content.matchingSearchFolders,
                                                key = { "search_folder_${it.folder.id}" }
                                            ) { hit ->
                                                SearchMatchingFolderCard(
                                                    hit = hit,
                                                    onClick = { viewModel.selectFolderFromSearch(hit.folder.id) }
                                                )
                                            }
                                        }

                                        if (characters.isNotEmpty()) {
                                            item(span = { GridItemSpan(columns) }, key = "search_heroes_header") {
                                                Text(
                                                    text = stringResource(R.string.folder_search_heroes_header),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .padding(top = 6.dp)
                                                        .testTag("folder_search_heroes_header")
                                                )
                                            }
                                            items(characters, key = { it.id }) { character ->
                                                RosterHeroGridCard(
                                                    character = character,
                                                    folder = character.folderId?.let { content.foldersById[it] },
                                                    onOpenSheet = { onOpenSheet(character.id) },
                                                    onShareJson = { shareCharacter(character) },
                                                    onExportJson = {
                                                        pendingExportCharacter = character
                                                        exportLauncher.launch(CharacterJsonSerializer.suggestedFileName(character))
                                                    },
                                                    onDuplicate = { viewModel.duplicateCharacter(character) },
                                                    onDelete = { characterToDelete = character },
                                                    onMoveToFolder = { characterToMove = character }
                                                )
                                            }
                                        }
                                    }
                                } else if (characters.isEmpty()) {
                                    item(span = { GridItemSpan(columns) }) {
                                        val activeFolder = content.currentFolder
                                        EmptyRosterCard(
                                            onCreateBlank = { launchCreateCharacter(null) },
                                            onImportJson = launchImportPicker,
                                            titleOverride = if (activeFolder != null) {
                                                stringResource(R.string.folder_empty_title)
                                            } else {
                                                null
                                            },
                                            subtitleOverride = if (activeFolder != null) {
                                                stringResource(R.string.folder_empty_subtitle, activeFolder.name)
                                            } else {
                                                null
                                            },
                                            createCtaOverride = if (activeFolder != null) {
                                                stringResource(R.string.folder_empty_create_cta)
                                            } else {
                                                null
                                            }
                                        )
                                    }
                                } else {
                                    items(characters, key = { it.id }) { character ->
                                        RosterHeroGridCard(
                                            character = character,
                                            folder = character.folderId?.let { content.foldersById[it] },
                                            onOpenSheet = { onOpenSheet(character.id) },
                                            onShareJson = { shareCharacter(character) },
                                            onExportJson = {
                                                pendingExportCharacter = character
                                                exportLauncher.launch(CharacterJsonSerializer.suggestedFileName(character))
                                            },
                                            onDuplicate = { viewModel.duplicateCharacter(character) },
                                            onDelete = { characterToDelete = character },
                                            onMoveToFolder = { characterToMove = character }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                RosterBottomActionBar(
                    fabMenuExpanded = fabMenuExpanded,
                    onFabMenuExpandedChange = { fabMenuExpanded = it },
                    onOpenSettings = { showSettingsDialog = true },
                    onNewHero = { launchCreateCharacter(null) },
                    onNewFolder = {
                        val parentForNew = currentSuccessContent?.let {
                            if (it.canCreateSubfolder) it.currentFolder?.id else null
                        }
                        folderDialogRequest = FolderDialogRequest.Create(
                            initialParentId = parentForNew,
                            purpose = FolderCreatePurpose.BROWSE
                        )
                    },
                    onImportJson = { launchImportPicker() },
                    onOpenModules = { showModulesDialog = true },
                    onOpenConstructor = { showConstructorChoiceDialog = true },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        RosterOverlayDialogs(
            viewModel = viewModel,
            settingsRepository = settingsRepository,
            appSettings = appSettings,
            availableLanguages = locState.availableLanguages,
            activeLanguageCode = locState.activeLanguageCode,
            coroutineScope = coroutineScope,
            snackbarHostState = snackbarHostState,
            successData = currentSuccessContent,
            folderDialogRequest = folderDialogRequest,
            onFolderDialogRequestChange = { folderDialogRequest = it },
            folderToDelete = folderToDelete,
            onFolderToDeleteChange = { folderToDelete = it },
            characterToMove = characterToMove,
            onCharacterToMoveChange = { characterToMove = it },
            pendingImport = pendingImport,
            onPendingImportChange = { pendingImport = it },
            showSettingsDialog = showSettingsDialog,
            onShowSettingsChange = { showSettingsDialog = it },
            showModulesDialog = showModulesDialog,
            onShowModulesChange = { showModulesDialog = it },
            showAboutDialog = showAboutDialog,
            onShowAboutChange = { showAboutDialog = it },
            showLicenseDialog = showLicenseDialog,
            onShowLicenseChange = { showLicenseDialog = it },
            showConstructorChoiceDialog = showConstructorChoiceDialog,
            onShowConstructorChoiceChange = { showConstructorChoiceDialog = it },
            characterToDelete = characterToDelete,
            onCharacterToDeleteChange = { characterToDelete = it },
            onOpenRaceConstructor = onOpenRaceConstructor,
            onOpenGearConstructor = onOpenGearConstructor
        )
    }
}
