package com.savagebuilder.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeRaceConstructorCatalog
import com.savagebuilder.app.model.SwadeRaceConstructorEngine
import com.savagebuilder.app.ui.components.ArtDecoChevronDivider
import com.savagebuilder.app.ui.components.ArtDecoSectionHeader
import com.savagebuilder.app.ui.components.CustomAbilityModuleEditorDialog
import com.savagebuilder.app.ui.components.CustomRacialAbilityDialog
import com.savagebuilder.app.ui.components.ModuleSourceBadge
import com.savagebuilder.app.ui.components.RaceBalanceWarningDialog
import com.savagebuilder.app.ui.components.RaceTemplateConfigDialog
import com.savagebuilder.app.ui.components.artDecoSunburst
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.ProvideAppLocale
import com.savagebuilder.app.viewmodel.RaceAbilityFilter
import com.savagebuilder.app.viewmodel.RaceConstructorDialog
import com.savagebuilder.app.viewmodel.RaceConstructorViewModel
import com.savagebuilder.app.viewmodel.UiEvent
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaceConstructorScreen(
    viewModel: RaceConstructorViewModel,
    onNavigateBack: () -> Unit,
    onRaceSaved: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val baseContext = LocalContext.current
    val settingsRepository = remember(baseContext) { AppSettingsRepository.getInstance(baseContext) }
    val appSettings by settingsRepository.settings.collectAsStateWithLifecycle()
    val locState by LocalizationCatalog.state.collectAsStateWithLifecycle()

    ProvideAppLocale(
        languageCode = appSettings.languageCode,
        revision = locState.revision
    ) {
        val lang = LocalAppLanguage.current
        val langCode = LocalAppLanguageCode.current
        val locRev = LocalLocalizationRevision.current
        val coroutineScope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }

        BackHandler(enabled = state.showBalanceWarningDialog || state.activeDialog != null) {
            when {
                state.showBalanceWarningDialog -> viewModel.dismissBalanceWarning()
                state.activeDialog != null -> viewModel.dismissDialog()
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

        val budget = remember(state.selections, catalogState.revision) {
            SwadeRaceConstructorEngine.calculateBudget(state.selections)
        }

        val allTemplates = remember(catalogState.revision) {
            catalogState.constructorCustomAbilities.map {
                SwadeRaceConstructorEngine.templateFromAbilityDef(it)
            } + SwadeRaceConstructorCatalog.TEMPLATES
        }

        val filteredTemplates = remember(
            allTemplates,
            state.searchQuery,
            state.filter,
            state.selections,
            lang,
            langCode,
            locRev
        ) {
            val q = state.searchQuery.trim().lowercase(Locale.ROOT)
            allTemplates.filter { tpl ->
                val count = SwadeRaceConstructorEngine.countForTemplate(state.selections, tpl.id)
                val matchesFilter = when (state.filter) {
                    RaceAbilityFilter.ALL -> true
                    RaceAbilityFilter.POSITIVE -> tpl.isPositive
                    RaceAbilityFilter.NEGATIVE -> !tpl.isPositive
                    RaceAbilityFilter.SELECTED -> count > 0
                }
                val matchesQuery = q.isEmpty() ||
                    tpl.name(lang).lowercase(Locale.ROOT).contains(q) ||
                    tpl.description(lang).lowercase(Locale.ROOT).contains(q)
                matchesFilter && matchesQuery
            }
        }

        val templateStatuses = remember(filteredTemplates, state.selections, lang, langCode, locRev) {
            filteredTemplates.associate { tpl ->
                val count = SwadeRaceConstructorEngine.countForTemplate(state.selections, tpl.id)
                val eligibility = SwadeRaceConstructorEngine.canAddSelection(
                    selections = state.selections,
                    template = tpl,
                    lang = lang
                )
                tpl.id to (count to eligibility)
            }
        }

        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            },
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
                            Text(
                                text = state.raceName.trim().ifBlank {
                                    stringResource(R.string.race_ctor_screen_title)
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("race_ctor_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.common_back)
                                )
                            }
                        },
                        actions = {
                            TextButton(
                                onClick = { viewModel.requestSave(onRaceSaved) },
                                enabled = !state.isSaving && !state.isLoading,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("race_ctor_save_button")
                            ) {
                                if (state.isSaving) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.common_save))
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                    )
                    ArtDecoChevronDivider(
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    RaceBudgetBanner(
                        budget = budget,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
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
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .navigationBarsPadding()
                            .testTag("race_ctor_list")
                    ) {
                        item(key = "identity_card") {
                            RaceIdentityCard(
                                raceName = state.raceName,
                                raceSummary = state.raceSummary,
                                onNameChange = viewModel::updateRaceName,
                                onSummaryChange = viewModel::updateRaceSummary
                            )
                        }

                        if (state.selections.isNotEmpty()) {
                            item(key = "selected_header") {
                                ArtDecoSectionHeader(
                                    title = stringResource(
                                        R.string.race_ctor_selected_header,
                                        state.selections.size
                                    )
                                )
                            }

                            items(
                                items = state.selections,
                                key = { "sel_${it.uid}" },
                                    contentType = { "race_ctor_selection" }
                            ) { sel ->
                                SelectedRaceAbilityCard(
                                    selection = sel,
                                    allSelections = state.selections,
                                    badge = catalogState.itemBadges[sel.templateId],
                                    lang = lang,
                                    onEdit = { viewModel.openEditSelection(sel) },
                                    onRemove = { viewModel.removeSelection(sel.uid) }
                                )
                            }
                        }

                        item(key = "catalog_controls") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ArtDecoSectionHeader(
                                    title = stringResource(
                                        R.string.race_ctor_catalog_header,
                                        allTemplates.size
                                    )
                                )

                                OutlinedTextField(
                                    value = state.searchQuery,
                                    onValueChange = viewModel::updateSearchQuery,
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = if (state.searchQuery.isNotBlank()) {
                                        {
                                            IconButton(
                                                onClick = { viewModel.updateSearchQuery("") },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = stringResource(R.string.common_clear_search)
                                                )
                                            }
                                        }
                                    } else null,
                                    placeholder = { Text(stringResource(R.string.builder_abilities_search_placeholder)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("race_ctor_search_input")
                                )

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    item {
                                        FilterChip(
                                            selected = state.filter == RaceAbilityFilter.ALL,
                                            onClick = { viewModel.setFilter(RaceAbilityFilter.ALL) },
                                            shape = CutCornerShape(6.dp),
                                            label = { Text(stringResource(R.string.common_all)) },
                                            modifier = Modifier.testTag("race_ctor_filter_all")
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = state.filter == RaceAbilityFilter.POSITIVE,
                                            onClick = { viewModel.setFilter(RaceAbilityFilter.POSITIVE) },
                                            shape = CutCornerShape(6.dp),
                                            label = { Text(stringResource(R.string.builder_abilities_filter_plus)) },
                                            modifier = Modifier.testTag("race_ctor_filter_positive")
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = state.filter == RaceAbilityFilter.NEGATIVE,
                                            onClick = { viewModel.setFilter(RaceAbilityFilter.NEGATIVE) },
                                            shape = CutCornerShape(6.dp),
                                            label = { Text(stringResource(R.string.builder_abilities_filter_minus)) },
                                            modifier = Modifier.testTag("race_ctor_filter_negative")
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = state.filter == RaceAbilityFilter.SELECTED,
                                            onClick = { viewModel.setFilter(RaceAbilityFilter.SELECTED) },
                                            shape = CutCornerShape(6.dp),
                                            label = {
                                                Text(
                                                    stringResource(
                                                        R.string.race_ctor_filter_selected,
                                                        state.selections.size
                                                    )
                                                )
                                            },
                                            modifier = Modifier.testTag("race_ctor_filter_selected")
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "create_custom_ability_btn_slot") {
                            val thirdBadgePreview = remember {
                                ModuleBadgeInfo(
                                    moduleId = "preview_3rd_ability_btn",
                                    moduleName = "3rd",
                                    badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
                                    badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX
                                )
                            }
                            OutlinedButton(
                                onClick = viewModel::openCustomAbilityCreator,
                                shape = CutCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("race_ctor_create_custom_ability_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.builder_create_custom_ability),
                                    modifier = Modifier.weight(1f)
                                )
                                ModuleSourceBadge(badge = thirdBadgePreview)
                            }
                        }

                        if (filteredTemplates.isEmpty()) {
                            item(key = "catalog_empty") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CutCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.race_ctor_catalog_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredTemplates,
                                key = { "tpl_${it.id}" },
                                    contentType = { "race_ctor_template" }
                            ) { tpl ->
                                val (count, eligibility) = templateStatuses[tpl.id]
                                    ?: (0 to (true to null))
                                val (canAdd, blockReason) = eligibility
                                RaceTemplateAbilityCard(
                                    template = tpl,
                                    badge = catalogState.itemBadges[tpl.id],
                                    selectedCount = count,
                                    canAdd = canAdd,
                                    blockReason = blockReason,
                                    lang = lang,
                                    onAddOrConfigure = { viewModel.onTemplateAction(tpl) },
                                    onRemoveLast = { viewModel.removeLastOfTemplate(tpl.id) }
                                )
                            }
                        }

                        item(key = "custom_ability_empty_slot") {
                            CustomAbilitySlotCard(
                                onClick = viewModel::openCustomAbilityCreator
                            )
                        }
                    }
                }
            }
        }

        val activeDialog = state.activeDialog
        if (activeDialog != null) {
            when (activeDialog) {
                is RaceConstructorDialog.ConfigureTemplate -> {
                    RaceTemplateConfigDialog(
                        template = activeDialog.template,
                        editingSelection = activeDialog.editingSelection,
                        currentSelections = state.selections,
                        onConfirm = { targetId, tierKey, focusText ->
                            viewModel.confirmTemplateSelection(
                                template = activeDialog.template,
                                editingUid = activeDialog.editingSelection?.uid,
                                targetId = targetId,
                                tierKey = tierKey,
                                focusText = focusText
                            )
                        },
                        onDismiss = viewModel::dismissDialog
                    )
                }

                is RaceConstructorDialog.CustomAbilityEditor -> {
                    val existingInline = activeDialog.editingSelection
                    if (existingInline != null) {
                        CustomRacialAbilityDialog(
                            editingSelection = existingInline,
                            onConfirm = { spec ->
                                viewModel.confirmCustomAbility(
                                    editingUid = existingInline.uid,
                                    spec = spec
                                )
                            },
                            onDismiss = viewModel::dismissDialog
                        )
                    } else {
                        CustomAbilityModuleEditorDialog(
                            initialDraft = null,
                            onConfirm = viewModel::saveCustomAbilityModule,
                            onDismiss = viewModel::dismissDialog
                        )
                    }
                }
            }
        }

        if (state.showBalanceWarningDialog) {
            RaceBalanceWarningDialog(
                budget = budget,
                onConfirmSaveAnyway = { viewModel.confirmSaveWithImbalance(onRaceSaved) },
                onDismiss = viewModel::dismissBalanceWarning
            )
        }
    }
}
