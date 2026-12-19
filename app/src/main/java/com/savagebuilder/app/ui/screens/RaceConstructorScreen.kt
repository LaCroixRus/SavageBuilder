package com.savagebuilder.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.RaceAbilityParamType
import com.savagebuilder.app.model.RaceAbilitySelection
import com.savagebuilder.app.model.RaceAbilityTemplate
import com.savagebuilder.app.model.RaceBudgetSummary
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
                                key = { "sel_${it.uid}" }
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
                                key = { "tpl_${it.id}" }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RaceBudgetBanner(
    budget: RaceBudgetSummary,
    modifier: Modifier = Modifier
) {
    val balanced = budget.isBalanced
    val statusColor = when {
        balanced -> MaterialTheme.colorScheme.primary
        budget.remaining > 0 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CutCornerShape(8.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f)),
        modifier = modifier.testTag("race_ctor_budget_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(R.string.race_ctor_budget_start, budget.startingBudget),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.race_ctor_budget_plus, budget.positivePointsSpent),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.race_ctor_budget_minus, budget.negativePointsGained),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Surface(
                color = statusColor.copy(alpha = 0.16f),
                shape = CutCornerShape(6.dp),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.7f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (balanced) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = when {
                            balanced -> stringResource(R.string.race_ctor_budget_balanced, budget.netCost)
                            budget.remaining > 0 -> stringResource(
                                R.string.race_ctor_budget_left,
                                budget.netCost,
                                budget.remaining
                            )
                            else -> stringResource(
                                R.string.race_ctor_budget_over,
                                budget.netCost,
                                -budget.remaining
                            )
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }
        }
    }
}

@Composable
private fun RaceIdentityCard(
    raceName: String,
    raceSummary: String,
    onNameChange: (String) -> Unit,
    onSummaryChange: (String) -> Unit
) {
    val previewBadge = remember(raceName) {
        ModuleBadgeInfo(
            moduleId = "race_ctor_preview",
            moduleName = raceName.trim().ifBlank { "3rd" },
            badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
            badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = CutCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.race_ctor_identity_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.race_ctor_badge_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ModuleSourceBadge(badge = previewBadge)
                }
            }

            OutlinedTextField(
                value = raceName,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.race_ctor_name_label)) },
                placeholder = { Text(stringResource(R.string.race_ctor_name_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("race_ctor_name_input")
            )

            OutlinedTextField(
                value = raceSummary,
                onValueChange = onSummaryChange,
                label = { Text(stringResource(R.string.race_ctor_summary_label)) },
                placeholder = { Text(stringResource(R.string.race_ctor_summary_hint)) },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("race_ctor_summary_input")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedRaceAbilityCard(
    selection: RaceAbilitySelection,
    allSelections: List<RaceAbilitySelection>,
    badge: ModuleBadgeInfo?,
    lang: AppLanguage,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val cost = remember(selection, allSelections) {
        SwadeRaceConstructorEngine.computeSelectionCost(selection, allSelections)
    }
    val title = remember(selection, lang, langCode, locRev) {
        SwadeRaceConstructorEngine.formatSelectionTitle(selection, lang)
    }
    val desc = remember(selection, allSelections, lang, langCode, locRev) {
        SwadeRaceConstructorEngine.formatSelectionDescription(selection, allSelections, lang)
    }
    val isNegative = cost < 0
    val accent = if (isNegative) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val canEdit = selection.isCustom ||
        (SwadeRaceConstructorCatalog.templateById(selection.templateId)?.paramType != RaceAbilityParamType.NONE)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CutCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("race_ctor_selected_${selection.uid}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (badge != null) {
                        ModuleSourceBadge(badge = badge)
                    } else if (selection.isCustom) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CutCornerShape(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.race_ctor_custom_tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = CutCornerShape(4.dp)
                    ) {
                        Text(
                            text = SwadeRaceConstructorEngine.formatCostBadge(cost, lang),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canEdit) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("race_ctor_edit_sel_${selection.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.race_ctor_edit_ability_cd, title),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("race_ctor_remove_sel_${selection.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.race_ctor_remove_ability_cd, title),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RaceTemplateAbilityCard(
    template: RaceAbilityTemplate,
    badge: ModuleBadgeInfo?,
    selectedCount: Int,
    canAdd: Boolean,
    blockReason: String?,
    lang: AppLanguage,
    onAddOrConfigure: () -> Unit,
    onRemoveLast: () -> Unit
) {
    val accent = if (template.isPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val isActive = selectedCount > 0

    Surface(
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = CutCornerShape(10.dp),
        border = BorderStroke(
            width = if (isActive) 1.4.dp else 1.dp,
            color = if (isActive) accent.copy(alpha = 0.75f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("race_ctor_template_${template.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = template.name(lang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (badge != null) {
                        ModuleSourceBadge(badge = badge)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (selectedCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CutCornerShape(5.dp)
                        ) {
                            Text(
                                text = "×$selectedCount",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CutCornerShape(5.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        val limText = template.maxRepeats?.let {
                            stringResource(R.string.race_ctor_limit_value, it)
                        } ?: stringResource(R.string.race_ctor_limit_inf)
                        Text(
                            text = limText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = CutCornerShape(5.dp)
                    ) {
                        Text(
                            text = template.costLabel(lang),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = template.description(lang),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!canAdd && !blockReason.isNullOrBlank()) {
                Text(
                    text = blockReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (template.paramType == RaceAbilityParamType.NONE && selectedCount > 0) {
                    OutlinedButton(
                        onClick = onRemoveLast,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("race_ctor_dec_${template.id}")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.race_ctor_remove_btn))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                val buttonLabel = when {
                    !canAdd -> stringResource(R.string.race_ctor_limit_reached_btn)
                    template.paramType != RaceAbilityParamType.NONE -> stringResource(R.string.race_ctor_pick_btn)
                    else -> stringResource(R.string.common_add)
                }
                Button(
                    onClick = onAddOrConfigure,
                    enabled = canAdd,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("race_ctor_add_${template.id}")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(buttonLabel)
                }
            }
        }
    }
}

@Composable
private fun CustomAbilitySlotCard(
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CutCornerShape(12.dp),
        border = BorderStroke(1.4.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("race_ctor_add_custom_card")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = stringResource(R.string.race_ctor_custom_slot_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.race_ctor_custom_slot_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onClick,
                shape = CutCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("race_ctor_add_custom_button")
            ) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.race_ctor_custom_slot_cta))
            }
        }
    }
}
