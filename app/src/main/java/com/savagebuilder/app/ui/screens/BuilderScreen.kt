package com.savagebuilder.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.graphics.Color
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.components.BuilderStepChip
import com.savagebuilder.app.ui.components.DiceRollFloatingPopup
import com.savagebuilder.app.ui.components.DiceRollPresentationHost
import com.savagebuilder.app.ui.components.artDecoSunburst
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.ProvideAppLocale
import com.savagebuilder.app.viewmodel.BuilderStep
import com.savagebuilder.app.viewmodel.BuilderViewModel
import com.savagebuilder.app.viewmodel.UiEvent
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderScreen(
    viewModel: BuilderViewModel,
    onNavigateBack: () -> Unit,
    onCharacterCreated: (String) -> Unit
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
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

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
    val budgetKey = SwadeCalculator.budgetCacheKey(state.character)
    val budget = remember(budgetKey, catalogState.revision) {
        SwadeCalculator.calculateBudget(state.character)
    }

    val prevStep = BuilderStep.entries.getOrNull(state.currentStep.ordinal - 1)
    val onBackPressedDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    BackHandler(enabled = prevStep != null) {
        if (prevStep != null) {
            viewModel.setStep(prevStep)
        }
    }

    DiceRollPresentationHost(
        result = state.lastDiceRoll,
        settings = appSettings
    ) { popupResult, autoDismissMs ->
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                            text = state.character.name.ifBlank { stringResource(R.string.builder_new_character) },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("back_to_roster_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back_to_list)
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { viewModel.saveCharacter(onSaved = onCharacterCreated) },
                            enabled = !state.isSaving,
                            modifier = Modifier.testTag("save_character_button")
                        ) {
                            if (state.isSaving) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.common_create))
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
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    val nextStep = BuilderStep.entries.getOrNull(state.currentStep.ordinal + 1)

                    OutlinedButton(
                        onClick = { onBackPressedDispatcher?.onBackPressed() ?: prevStep?.let(viewModel::setStep) },
                        enabled = prevStep != null,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("prev_step_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.common_back))
                    }

                    if (nextStep != null) {
                        Button(
                            onClick = { viewModel.setStep(nextStep) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("next_step_button")
                        ) {
                            Text(nextStep.title(lang))
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        Button(
                            onClick = { viewModel.saveCharacter(onSaved = onCharacterCreated) },
                            enabled = !state.isSaving,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("finalize_character_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.builder_create_character))
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Unified Clickable Step + Progress Row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("builder_step_row")
            ) {
                items(BuilderStep.entries, key = { it.name }, contentType = { "builder_step_chip" }) { step ->
                    val valueText: String?
                    val isWarning: Boolean
                    val isComplete: Boolean
                    when (step) {
                        BuilderStep.CONCEPT_ANCESTRY -> {
                            valueText = null
                            isWarning = false
                            isComplete = state.character.name.isNotBlank()
                        }
                        BuilderStep.ATTRIBUTES -> {
                            valueText = "${budget.attributeSpent}/${budget.attributeBudget}"
                            isWarning = budget.attributeSpent > budget.attributeBudget
                            isComplete = budget.attributeSpent == budget.attributeBudget
                        }
                        BuilderStep.HINDRANCES -> {
                            valueText = if (budget.hindranceRawEarned > 4) {
                                "${budget.hindranceEarned}/4 (+${budget.hindranceRawEarned - 4})"
                            } else {
                                "${budget.hindranceEarned}/4"
                            }
                            isWarning = false
                            isComplete = budget.hindranceEarned == 4
                        }
                        BuilderStep.SKILLS -> {
                            valueText = "${budget.skillSpent}/${budget.skillBudget}"
                            isWarning = budget.skillSpent > budget.skillBudget
                            isComplete = budget.skillSpent == budget.skillBudget
                        }
                        BuilderStep.EDGES -> {
                            valueText = "${budget.edgeSpent}/${budget.edgeBudget}"
                            isWarning = budget.edgeSpent > budget.edgeBudget
                            isComplete = budget.edgeBudget > 0 && budget.edgeSpent == budget.edgeBudget
                        }
                        BuilderStep.GEAR -> {
                            val left = budget.startingWealth - budget.wealthSpent
                            valueText = "$$left"
                            isWarning = left < 0
                            isComplete = false
                        }
                        BuilderStep.SHEET -> {
                            valueText = null
                            isWarning = false
                            isComplete = false
                        }
                    }
                    BuilderStepChip(
                        label = step.title(lang),
                        valueText = valueText,
                        selected = state.currentStep == step,
                        isWarning = isWarning,
                        isComplete = isComplete,
                        onClick = { viewModel.setStep(step) },
                        modifier = Modifier.testTag("step_tab_${step.name.lowercase()}")
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                    when (state.currentStep) {
                        BuilderStep.CONCEPT_ANCESTRY -> ConceptAndAncestryStep(
                            character = state.character,
                            viewModel = viewModel
                        )
                        BuilderStep.ATTRIBUTES -> AttributesStep(
                            character = state.character,
                            budget = budget,
                            viewModel = viewModel
                        )
                        BuilderStep.HINDRANCES -> HindrancesStep(
                            character = state.character,
                            budget = budget,
                            viewModel = viewModel
                        )
                        BuilderStep.SKILLS -> SkillsStep(
                            character = state.character,
                            budget = budget,
                            viewModel = viewModel
                        )
                        BuilderStep.EDGES -> EdgesStep(
                            character = state.character,
                            budget = budget,
                            viewModel = viewModel
                        )
                        BuilderStep.GEAR -> GearStep(
                            character = state.character,
                            budget = budget,
                            viewModel = viewModel
                        )
                        BuilderStep.SHEET -> CharacterSheetStep(
                            character = state.character,
                            viewModel = viewModel
                        )
                    }

                    DiceRollFloatingPopup(
                        result = popupResult,
                        onDismiss = viewModel::clearDiceRoll,
                        autoDismissMs = autoDismissMs,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }
            }
        }
        }
    }
}
