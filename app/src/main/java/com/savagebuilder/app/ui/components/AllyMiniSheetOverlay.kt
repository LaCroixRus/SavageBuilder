package com.savagebuilder.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllyMiniSheetOverlay(
    ally: SwadeAlly,
    viewModel: CharacterSheetViewModel,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val char = ally.character
    val derivedKey = remember(char, ally.isWildCard) {
        SwadeCalculator.derivedStatsCacheKey(char, ally.isWildCard)
    }
    val derived = remember(derivedKey) {
        SwadeCalculator.calculateDerivedStats(char, ally.isWildCard)
    }
    val rank = SwadeRank.fromId(char.rank)
    val containers = remember(char.inventoryContainers, char.inventoryItems) {
        InventoryContainers.effectiveContainers(char)
    }

    val realPageCount = 3
    val virtualPageCount = realPageCount * VIRTUAL_PAGER_CYCLES
    val initialVirtualPage = remember(realPageCount) { initialCircularVirtualPage(realPageCount) }
    val pagerState = key(ally.id) {
        rememberPagerState(
            initialPage = initialVirtualPage,
            pageCount = { virtualPageCount }
        )
    }
    val selectedTab = realCircularPageIndex(pagerState.currentPage, realPageCount)
    val overviewListState = key(ally.id) { rememberLazyListState() }
    val combatListState = key(ally.id) { rememberLazyListState() }
    val detailsListState = key(ally.id) { rememberLazyListState() }
    val coroutineScope = rememberCoroutineScope()

    var notesDraft by rememberSaveable(ally.id) { mutableStateOf(char.notes) }
    var notesDirty by rememberSaveable(ally.id) { mutableStateOf(false) }

    val modals = rememberAllyMiniSheetModalState(ally.id)

    LaunchedEffect(ally.id, char.notes) {
        if (!notesDirty || char.notes == notesDraft) {
            notesDraft = char.notes
            notesDirty = false
        }
    }

    DisposableEffect(ally.id) {
        onDispose {
            viewModel.flushPendingSaves()
        }
    }

    fun flushNotesAndDismiss() {
        if (notesDirty && notesDraft != char.notes) {
            viewModel.updateAllyNotes(ally.id, notesDraft)
            notesDirty = false
        }
        viewModel.flushPendingSaves()
        onDismiss()
    }

    BackHandler(enabled = !modals.hasAnySubModal) {
        flushNotesAndDismiss()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .testTag("ally_mini_sheet_overlay")
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
            ),
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .artDecoSunburst(
                            lineColor = MaterialTheme.colorScheme.primary,
                            originXFraction = 0.5f,
                            originYFraction = 0.0f,
                            rayAlpha = 0.1f,
                            archAlpha = 0.12f,
                            rayCount = 12
                        )
                ) {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = ::flushNotesAndDismiss,
                                modifier = Modifier.testTag("ally_sheet_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.common_close)
                                )
                            }
                        },
                        title = {
                            Column(
                                modifier = Modifier
                                    .clickable { modals.showIdentityDialog = true }
                                    .testTag("ally_sheet_title_area")
                            ) {
                                Text(
                                    text = char.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val roleText = stringResource(
                                    if (ally.isWildCard) R.string.ally_role_wild_card
                                    else R.string.ally_role_extra
                                )
                                Text(
                                    text = "$roleText • ${rank.title(lang)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            if (ally.isWildCard) {
                                val benniesCount = char.bennies.toInt().coerceIn(0, 10)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CutCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                    modifier = Modifier.testTag("ally_bennies_control")
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { viewModel.updateAllyTracker(ally.id, bennies = (benniesCount - 1).coerceAtLeast(0).toLong()) },
                                            enabled = benniesCount > 0,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.sheet_bennies_dec_cd))
                                        }
                                        Text(
                                            text = "$benniesCount",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        IconButton(
                                            onClick = { viewModel.updateAllyTracker(ally.id, bennies = (benniesCount + 1).coerceAtMost(10).toLong()) },
                                            enabled = benniesCount < 10,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.sheet_bennies_inc_cd))
                                        }
                                    }
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { modals.menuExpanded = true },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_sheet_menu_btn")
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.ally_menu_cd))
                                }
                                DropdownMenu(
                                    expanded = modals.menuExpanded,
                                    onDismissRequest = { modals.menuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.ally_edit_identity_title)) },
                                        onClick = {
                                            modals.menuExpanded = false
                                            modals.showIdentityDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.ally_card_duplicate)) },
                                        onClick = {
                                            modals.menuExpanded = false
                                            viewModel.duplicateAlly(ally.id)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.ally_card_delete), color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            modals.menuExpanded = false
                                            modals.showDeleteConfirm = true
                                        }
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                    )

                    PrimaryTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color.Transparent
                    ) {
                        val tabs = listOf(
                            stringResource(R.string.ally_sheet_tab_overview),
                            stringResource(R.string.ally_sheet_tab_combat),
                            stringResource(R.string.ally_sheet_tab_details)
                        )
                        tabs.forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = {
                                    val delta = shortestCircularPageDelta(
                                        from = selectedTab,
                                        to = idx,
                                        pageCount = realPageCount
                                    )
                                    if (delta != 0) {
                                        val targetVirtualPage = (pagerState.currentPage + delta)
                                            .coerceIn(0, virtualPageCount - 1)
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(targetVirtualPage)
                                        }
                                    }
                                },
                                text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("ally_sheet_tab_$idx")
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    )
                }
            },
            bottomBar = {
                AdvancementRibbonBar(
                    character = char,
                    onTapNextEmpty = { stepIndex -> modals.pendingConfirmStepIndex = stepIndex },
                    onTapDeferred = { stepIndex -> modals.activeRewardStepIndex = stepIndex },
                    onTapCompleted = { record, isRightmost ->
                        if (isRightmost) modals.pendingRevertRecord = record else modals.selectedInfoRecord = record
                    }
                )
            }
        ) { innerPadding ->
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .testTag("ally_sheet_horizontal_pager")
            ) { page ->
                when (realCircularPageIndex(page, realPageCount)) {
                    0 -> AllyOverviewTab(
                        ally = ally,
                        derived = derived,
                        derivedKey = derivedKey,
                        viewModel = viewModel,
                        onOpenSkillEditor = { modals.showSkillEditor = true },
                        listState = overviewListState
                    )
                    1 -> AllyMiniSheetCombatTab(
                        ally = ally,
                        derived = derived,
                        onOpenShop = { modals.showShopOverlay = true },
                        onOpenManualGear = { modals.showManualGear = true },
                        onOpenAddNatural = { modals.showAddNatural = true },
                        onRemoveNatural = { id -> viewModel.removeAllyCustomNaturalWeapon(ally.id, id) },
                        onRollRacialNaturalAttack = { nw -> viewModel.rollAllyRacialNaturalAttack(ally.id, nw) },
                        onRollRacialNaturalDamage = { nw, raise -> viewModel.rollAllyRacialNaturalDamage(ally.id, nw, raise) },
                        onRollCustomNaturalAttack = { nw -> viewModel.rollAllyNaturalWeaponAttack(ally.id, nw.name, nw.attackType) },
                        onRollCustomNaturalDamage = { nw, raise -> viewModel.rollAllyNaturalWeaponDamage(ally.id, nw.name, nw.damage, raise) },
                        onEquipToHand = { uid, hand -> viewModel.equipAllyItemToHand(ally.id, uid, hand) },
                        onStowToBelt = { uid -> viewModel.stowAllyItemToBelt(ally.id, uid) },
                        onRollWeaponAttack = { entry, band, doubleBarrel ->
                            viewModel.rollAllyWeaponAttack(ally.id, entry, band, doubleBarrel)
                        },
                        onRollWeaponDamage = { entry, raise, rangeOverride, doubleBarrel ->
                            viewModel.rollAllyWeaponDamage(ally.id, entry, raise, rangeOverride, doubleBarrel)
                        },
                        onReloadWeapon = { entry -> viewModel.reloadAllyWeapon(ally.id, entry) },
                        onSwitchShotgunAmmo = { entry -> viewModel.switchAllyShotgunAmmo(ally.id, entry) },
                        onSelectAmmoVariant = { entry, opt -> viewModel.switchAllyWeaponAmmoVariant(ally.id, entry, opt) },
                        onRemoveItem = { uid -> viewModel.removeAllyItem(ally.id, uid) },
                        listState = combatListState
                    )
                    else -> AllyDetailsTab(
                        ally = ally,
                        notesDraft = notesDraft,
                        onNotesChange = { next ->
                            val clamped = next.take(1000)
                            notesDraft = clamped
                            notesDirty = clamped != char.notes
                            viewModel.updateAllyNotes(ally.id, clamped)
                        },
                        onEditIdentity = { modals.showIdentityDialog = true },
                        onPickAncestry = { modals.showAncestryPicker = true },
                        onSelectHeritage = { heritage -> viewModel.updateAllyHalfElfHeritage(ally.id, heritage) },
                        onOpenEdges = { modals.showEdgesEditor = true },
                        onOpenHindrances = { modals.showHindrancesEditor = true },
                        listState = detailsListState
                    )
                }
            }
        }

        if (modals.showShopOverlay) {
            FullscreenGearShopDialog(
                character = char,
                containers = containers,
                lootOnly = true,
                onApplyTransaction = { changes, _ ->
                    viewModel.applyAllyGearShopTransaction(ally.id, changes)
                    modals.showShopOverlay = false
                },
                onDismiss = { modals.showShopOverlay = false }
            )
        }
    }

    AllyMiniSheetDialogs(
        ally = ally,
        viewModel = viewModel,
        modals = modals,
        onDeleted = onDismiss
    )
}
