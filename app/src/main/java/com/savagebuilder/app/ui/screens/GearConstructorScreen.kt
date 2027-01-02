package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeGearConstructorEngine
import com.savagebuilder.app.ui.components.ArtDecoChevronDivider
import com.savagebuilder.app.ui.components.ArtDecoFramedCard
import com.savagebuilder.app.ui.components.ArtDecoSectionHeader
import com.savagebuilder.app.ui.components.artDecoSunburst
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.ProvideAppLocale
import com.savagebuilder.app.viewmodel.GearConstructorViewModel
import com.savagebuilder.app.viewmodel.UiEvent
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GearConstructorScreen(
    viewModel: GearConstructorViewModel,
    onNavigateBack: () -> Unit,
    onGearSaved: () -> Unit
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
        val coroutineScope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()

        val ammoCatalogItems = remember(catalogState.revision) {
            SwadeCatalog.gear.filter { it.category == GearCategory.AMMO }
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
                                text = state.draft.name.trim().ifBlank {
                                    stringResource(R.string.gear_ctor_screen_title)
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
                                    .testTag("gear_ctor_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.common_back)
                                )
                            }
                        },
                        actions = {
                            TextButton(
                                onClick = { viewModel.saveGear(onGearSaved) },
                                enabled = !state.isSaving && !state.isLoading,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("gear_ctor_save_button")
                            ) {
                                if (state.isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Save,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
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
                val draft = state.draft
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
                            bottom = 32.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .navigationBarsPadding()
                            .testTag("gear_ctor_list")
                    ) {
                        item(key = "preview") {
                            GearPreviewCard(
                                draft = draft,
                                lang = lang
                            )
                        }

                        item(key = "category") {
                            ArtDecoFramedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ArtDecoSectionHeader(
                                        title = stringResource(R.string.gear_ctor_category_label)
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        SwadeGearConstructorEngine.SUPPORTED_CATEGORIES.forEach { cat ->
                                            val selected = draft.category == cat
                                            FilterChip(
                                                selected = selected,
                                                onClick = { viewModel.selectCategory(cat) },
                                                label = { Text(cat.title(lang)) },
                                                leadingIcon = if (selected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                } else null,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("gear_ctor_cat_${cat.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "identity") {
                            GearIdentitySection(
                                state = state,
                                lang = lang,
                                viewModel = viewModel
                            )
                        }

                        when (draft.category) {
                            GearCategory.MELEE,
                            GearCategory.RANGED -> {
                                item(key = "weapon_stats") {
                                    WeaponStatsSection(
                                        state = state,
                                        lang = lang,
                                        ammoCatalogItems = ammoCatalogItems,
                                        viewModel = viewModel
                                    )
                                }
                            }
                            GearCategory.ARMOR -> {
                                item(key = "armor_stats") {
                                    ArmorStatsSection(
                                        state = state,
                                        lang = lang,
                                        viewModel = viewModel
                                    )
                                }
                            }
                            GearCategory.SHIELD -> {
                                item(key = "shield_stats") {
                                    ShieldStatsSection(
                                        state = state,
                                        viewModel = viewModel
                                    )
                                }
                            }
                            GearCategory.AMMO -> {
                                item(key = "ammo_stats") {
                                    AmmoStatsSection(
                                        state = state,
                                        lang = lang,
                                        viewModel = viewModel
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}
