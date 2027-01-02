package com.savagebuilder.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.ui.components.AdvancementRibbonBar
import com.savagebuilder.app.ui.components.AllyConstructorOverlay
import com.savagebuilder.app.ui.components.AllyMiniSheetOverlay
import com.savagebuilder.app.ui.components.VIRTUAL_PAGER_CYCLES
import com.savagebuilder.app.ui.components.initialCircularVirtualPage
import com.savagebuilder.app.ui.components.realCircularPageIndex
import com.savagebuilder.app.ui.components.shortestCircularPageDelta as sharedShortestCircularPageDelta
import com.savagebuilder.app.ui.components.CharacterSheetExpandingTabBar
import com.savagebuilder.app.ui.components.DiceRollFloatingPopup
import com.savagebuilder.app.ui.components.DiceRollPresentationHost
import com.savagebuilder.app.ui.components.PortraitDecodeError
import com.savagebuilder.app.ui.components.PortraitDecodeResult
import com.savagebuilder.app.ui.components.PortraitImageProcessor
import com.savagebuilder.app.ui.components.RollHistoryTopBarButton
import com.savagebuilder.app.ui.components.SheetTabItem
import com.savagebuilder.app.ui.components.artDecoSunburst
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.ProvideAppLocale
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import com.savagebuilder.app.viewmodel.UiEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterSheetScreen(
    viewModel: CharacterSheetViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val character = state.character
    val baseContext = LocalContext.current
    val settingsRepository = remember(baseContext) { AppSettingsRepository.getInstance(baseContext) }
    val appSettings by settingsRepository.settings.collectAsStateWithLifecycle()
    val locState by com.savagebuilder.app.data.LocalizationCatalog.state.collectAsStateWithLifecycle()

    ProvideAppLocale(
        languageCode = appSettings.languageCode,
        revision = locState.revision
    ) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val tabs = listOf(
        SheetTabItem(title = stringResource(R.string.sheet_tab_overview), icon = Icons.Default.Person),
        SheetTabItem(
            title = stringResource(R.string.sheet_tab_inventory),
            icon = ImageVector.vectorResource(R.drawable.ic_tab_inventory)
        ),
        SheetTabItem(
            title = stringResource(R.string.sheet_tab_combat),
            icon = ImageVector.vectorResource(R.drawable.ic_tab_combat)
        ),
        SheetTabItem(
            title = stringResource(R.string.sheet_tab_magic),
            icon = ImageVector.vectorResource(R.drawable.ic_tab_powers)
        ),
        SheetTabItem(title = stringResource(R.string.sheet_tab_notes), icon = Icons.Default.EditNote),
        SheetTabItem(title = stringResource(R.string.sheet_tab_allies), icon = Icons.Default.Groups)
    )
    val realPageCount = tabs.size
    val virtualPageCount = realPageCount * VIRTUAL_PAGER_CYCLES
    val initialVirtualPage = remember(realPageCount) {
        initialCircularVirtualPage(realPageCount)
    }
    val pagerState = rememberPagerState(
        initialPage = initialVirtualPage,
        pageCount = { virtualPageCount }
    )
    val currentRealPage = realSheetPageIndex(pagerState.currentPage, realPageCount)
    val overviewListState = rememberLazyListState()
    val inventoryListState = rememberLazyListState()
    val combatListState = rememberLazyListState()
    val magicListState = rememberLazyListState()
    val notesListState = rememberLazyListState()
    val alliesListState = rememberLazyListState()

    var showAllyConstructor by remember { mutableStateOf(false) }
    var activeAllyId by remember { mutableStateOf<String?>(null) }
    val activeAlly = remember(character.allies, activeAllyId) {
        activeAllyId?.let { id -> character.allies.firstOrNull { it.id == id } }
    }

    val modals = rememberCharacterSheetModalState()

    BackHandler(enabled = modals.hasOpenModal) {
        modals.dismissTopModal()
    }

    var handlePickedPortraitUri by remember { mutableStateOf<(android.net.Uri) -> Unit>({}) }

    val openDocumentPortraitLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            handlePickedPortraitUri(uri)
        }
    }

    handlePickedPortraitUri = { uri ->
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                PortraitImageProcessor.decodeBitmapResultFromUri(baseContext, uri)
            }
            when (result) {
                is PortraitDecodeResult.Success -> {
                    modals.pendingCropBitmap = result.bitmap
                }
                is PortraitDecodeResult.Failure -> {
                    val reason = when (result.error) {
                        PortraitDecodeError.EMPTY_OR_UNREADABLE ->
                            context.getString(R.string.portrait_error_empty)
                        PortraitDecodeError.PERMISSION_DENIED ->
                            context.getString(R.string.portrait_error_permission)
                        PortraitDecodeError.UNSUPPORTED_FORMAT ->
                            context.getString(R.string.portrait_error_format)
                        PortraitDecodeError.OUT_OF_MEMORY ->
                            context.getString(R.string.portrait_error_oom)
                        PortraitDecodeError.IO_ERROR ->
                            context.getString(R.string.portrait_error_io)
                    }
                    val message = if (result.detail.isNotBlank()) {
                        context.getString(R.string.sheet_error_load_image_detail, "$reason (${result.detail.take(80)})")
                    } else {
                        context.getString(R.string.sheet_error_load_image_detail, reason)
                    }
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val snackResult = snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = context.getString(R.string.portrait_choose_file),
                        duration = SnackbarDuration.Long
                    )
                    if (snackResult == SnackbarResult.ActionPerformed) {
                        openDocumentPortraitLauncher.launch(arrayOf("image/*"))
                    }
                }
            }
        }
    }

    val portraitPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handlePickedPortraitUri(uri)
        }
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.uiEvents.collect { event ->
                when (event) {
                    is UiEvent.ShowMessage -> {
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(event.message)
                        }
                    }
                }
            }
        }
    }

    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val ancestry = remember(character.ancestryId, character.ancestrySnapshot?.contentHash, character.useEmbeddedAncestrySnapshot, catalogState.revision) {
        SwadeCatalog.effectiveAncestryOrNull(character)
    }
    val isAncestryEmbedded = remember(character.ancestryId, character.ancestrySnapshot?.contentHash, character.useEmbeddedAncestrySnapshot, catalogState.revision) {
        SwadeCatalog.isUsingEmbeddedAncestry(character)
    }
    val ancestrySubtitle = ancestry?.name(lang) ?: stringResource(
        R.string.module_ancestry_missing_title,
        character.ancestryId.substringAfter(':')
    )
    val rank = SwadeRank.fromId(character.rank)
    val derivedKey = SwadeCalculator.derivedStatsCacheKey(character)
    val budgetKey = SwadeCalculator.budgetCacheKey(character)
    val derived = remember(derivedKey, catalogState.revision) { SwadeCalculator.calculateDerivedStats(character) }
    val budget = remember(budgetKey, catalogState.revision) { SwadeCalculator.calculateBudget(character) }
    val containers = remember(character.inventoryContainers, character.inventoryItems) {
        InventoryContainers.effectiveContainers(character)
    }
    val itemsByContainer = remember(character.inventoryItems) {
        character.inventoryItems.filter { it.quantity > 0 }.groupBy { it.containerId }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    DiceRollPresentationHost(
        result = state.lastDiceRoll,
        settings = appSettings
    ) { popupResult, autoDismissMs ->
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .artDecoSunburst(
                        lineColor = MaterialTheme.colorScheme.primary,
                        originXFraction = 0.5f,
                        originYFraction = 0.0f,
                        rayAlpha = 0.11f,
                        archAlpha = 0.13f,
                        rayCount = 14
                    )
            ) {
                TopAppBar(
                    title = {
                        Column(
                            modifier = Modifier
                                .clickable { modals.showRenameDialog = true }
                                .testTag("sheet_topbar_title_area")
                        ) {
                            Text(
                                text = character.name.ifBlank { stringResource(R.string.sheet_default_title) },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$ancestrySubtitle • ${rank.title(lang)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("sheet_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back_to_list)
                            )
                        }
                    },
                    actions = {
                        RollHistoryTopBarButton(history = character.rollHistory)
                        val benniesCount = character.bennies.toInt().coerceIn(0, 10)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .testTag("topbar_bennies_control")
                        ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.updateTracker(bennies = (benniesCount - 1).coerceAtLeast(0).toLong()) },
                                enabled = benniesCount > 0,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("topbar_bennies_dec_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = stringResource(R.string.sheet_bennies_dec_cd)
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.sheet_bennies),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "$benniesCount",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("topbar_bennies_value")
                                )
                            }
                            IconButton(
                                onClick = { viewModel.updateTracker(bennies = (benniesCount + 1).coerceAtMost(10).toLong()) },
                                enabled = benniesCount < 10,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("topbar_bennies_inc_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.sheet_bennies_inc_cd)
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
            androidx.compose.material3.HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            )
        }
        },
        bottomBar = {
            AdvancementRibbonBar(
                character = character,
                onTapNextEmpty = { stepIndex -> modals.pendingConfirmStepIndex = stepIndex },
                onTapDeferred = { stepIndex -> modals.activeRewardStepIndex = stepIndex },
                onTapCompleted = { record, isRightmost ->
                    if (isRightmost) {
                        modals.pendingRevertRecord = record
                    } else {
                        modals.selectedInfoRecord = record
                    }
                }
            )
        }
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                CharacterSheetExpandingTabBar(
                    tabs = tabs,
                    selectedIndex = currentRealPage,
                    onSelectTab = { index ->
                        val delta = shortestCircularPageDelta(
                            from = currentRealPage,
                            to = index,
                            pageCount = realPageCount
                        )
                        if (delta != 0) {
                            val targetVirtualPage = (pagerState.currentPage + delta)
                                .coerceIn(0, virtualPageCount - 1)
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(targetVirtualPage)
                            }
                        }
                    }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("sheet_horizontal_pager")
                    ) { page ->
                        when (realSheetPageIndex(page, realPageCount)) {
                            0 -> CharacterOverviewPage(
                                character = character,
                                ancestry = ancestry,
                                rank = rank,
                                derived = derived,
                                viewModel = viewModel,
                                onPortraitClick = {
                                    if (character.portraitCroppedPath.isNullOrBlank() &&
                                        character.portraitCroppedBase64.isNullOrBlank()
                                    ) {
                                        portraitPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    } else {
                                        modals.showPortraitPreview = true
                                    }
                                },
                                onRenameClick = { modals.showRenameDialog = true },
                                onAncestryClick = { modals.showAncestryDialog = true },
                                onSelectTraitDetails = { trait -> modals.selectedTraitForDetails = trait },
                                onSaveBundleClick = { bundle -> modals.activeSaveBundle = bundle },
                                listState = overviewListState
                            )
                            1 -> CharacterInventoryPage(
                                character = character,
                                budget = budget,
                                containers = containers,
                                itemsByContainer = itemsByContainer,
                                viewModel = viewModel,
                                onShowPurseDialog = { modals.showPurseDialog = true },
                                onShowCatalogPicker = { modals.showCatalogPicker = true },
                                onShowCustomItemDialog = { modals.showCustomItemDialog = true },
                                onShowAddContainerDialog = { modals.showAddContainerDialog = true },
                                onSelectItemActions = { entry -> modals.selectedItemForActions = entry },
                                listState = inventoryListState
                            )
                            2 -> CharacterCombatPage(
                                character = character,
                                derived = derived,
                                containers = containers,
                                viewModel = viewModel,
                                onModifyWeapon = { entry -> modals.modifyingItemEntry = entry },
                                listState = combatListState
                            )
                            3 -> CharacterMagicPage(
                                character = character,
                                derived = derived,
                                viewModel = viewModel,
                                onOpenPowerShop = { modals.showPowerShopDialog = true },
                                onOpenPpDialog = { modals.showPowerPointsDialog = true },
                                listState = magicListState
                            )
                            4 -> CharacterNotesPage(
                                notes = character.notes,
                                onNotesChange = viewModel::updateNotes,
                                onOpenEditor = { modals.showNotesEditor = true },
                                listState = notesListState
                            )
                            else -> CharacterAlliesPage(
                                allies = character.allies,
                                onAddAlly = { showAllyConstructor = true },
                                onOpenAlly = { id -> activeAllyId = id },
                                onDuplicateAlly = viewModel::duplicateAlly,
                                onDeleteAlly = { id ->
                                    if (activeAllyId == id) activeAllyId = null
                                    viewModel.deleteAlly(id)
                                },
                                onUpdateAllyWounds = { id, w -> viewModel.updateAllyTracker(id, wounds = w, notifyStatusChange = true) },
                                onToggleAllyShaken = { id, sh -> viewModel.updateAllyTracker(id, shaken = sh, notifyStatusChange = true) },
                                onToggleAllyDistracted = { id, d -> viewModel.updateAllyTracker(id, distracted = d, notifyStatusChange = true) },
                                onToggleAllyVulnerable = { id, v -> viewModel.updateAllyTracker(id, vulnerable = v, notifyStatusChange = true) },
                                onRollWeaponAttack = { id, entry, band, doubleBarrel ->
                                    viewModel.rollAllyWeaponAttack(id, entry, band, doubleBarrel)
                                },
                                onRollWeaponDamage = { id, entry, raise, rangeOverride, doubleBarrel ->
                                    viewModel.rollAllyWeaponDamage(id, entry, raise, rangeOverride, doubleBarrel)
                                },
                                onReloadWeapon = { id, entry -> viewModel.reloadAllyWeapon(id, entry) },
                                onSwitchShotgunAmmo = { id, entry -> viewModel.switchAllyShotgunAmmo(id, entry) },
                                onSelectAmmoVariant = { id, entry, opt -> viewModel.switchAllyWeaponAmmoVariant(id, entry, opt) },
                                onRollRacialNaturalAttack = { id, nw -> viewModel.rollAllyRacialNaturalAttack(id, nw) },
                                onRollRacialNaturalDamage = { id, nw, raise -> viewModel.rollAllyRacialNaturalDamage(id, nw, raise) },
                                onRollCustomNaturalAttack = { id, nw -> viewModel.rollAllyNaturalWeaponAttack(id, nw.name, nw.attackType) },
                                onRollCustomNaturalDamage = { id, nw, raise -> viewModel.rollAllyNaturalWeaponDamage(id, nw.name, nw.damage, raise) },
                                listState = alliesListState
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAllyConstructor) {
        AllyConstructorOverlay(
            onCreate = { template, isWildCard, name, concept, edges ->
                val newId = viewModel.addAlly(template, isWildCard, name, concept, edges)
                showAllyConstructor = false
                if (newId != null) {
                    activeAllyId = newId
                }
            },
            onDismiss = { showAllyConstructor = false }
        )
    }

    if (activeAlly != null) {
        AllyMiniSheetOverlay(
            ally = activeAlly,
            viewModel = viewModel,
            onDismiss = { activeAllyId = null }
        )
    }

    DiceRollFloatingPopup(
        result = popupResult,
        onDismiss = viewModel::clearDiceRoll,
        autoDismissMs = autoDismissMs,
        onCheckExtraCritFail = viewModel::rollAllyExtraCritFailCheck,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 64.dp)
    )

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(bottom = 64.dp)
    )
    }
    }

    CharacterSheetModalsHost(
        modals = modals,
        character = character,
        ancestry = ancestry,
        isAncestryEmbedded = isAncestryEmbedded,
        derived = derived,
        containers = containers,
        lang = lang,
        context = context,
        coroutineScope = coroutineScope,
        viewModel = viewModel,
        onLaunchPhotoPicker = {
            portraitPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onLaunchDocumentPicker = {
            openDocumentPortraitLauncher.launch(arrayOf("image/*"))
        }
    )
    }
}
}

internal fun realSheetPageIndex(virtualPage: Int, pageCount: Int): Int =
    realCircularPageIndex(virtualPage, pageCount)

internal fun shortestCircularPageDelta(from: Int, to: Int, pageCount: Int): Int =
    sharedShortestCircularPageDelta(from, to, pageCount)
