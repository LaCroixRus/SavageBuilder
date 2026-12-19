package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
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
import com.savagebuilder.app.model.ArmorBodyZone
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomGearDraft
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearHandedness
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeGearConstructorEngine
import com.savagebuilder.app.ui.components.ArtDecoChevronDivider
import com.savagebuilder.app.ui.components.ArtDecoFramedCard
import com.savagebuilder.app.ui.components.ArtDecoSectionHeader
import com.savagebuilder.app.ui.components.ModuleSourceBadge
import com.savagebuilder.app.ui.components.artDecoSunburst
import com.savagebuilder.app.ui.components.formatInventoryWeight
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.ProvideAppLocale
import com.savagebuilder.app.viewmodel.GearConstructorUiState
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
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GearPreviewCard(
    draft: CustomGearDraft,
    lang: AppLanguage
) {
    val previewBadge = remember(draft.name) {
        ModuleBadgeInfo(
            moduleId = "gear_preview",
            moduleName = draft.name.ifBlank { "3rd" },
            badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
            badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX
        )
    }

    ArtDecoFramedCard(
        borderColor = MaterialTheme.colorScheme.primary,
        borderAlpha = 0.7f,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gear_ctor_preview_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.gear_ctor_preview_title).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = draft.name.trim().ifBlank { stringResource(R.string.gear_ctor_name_hint) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false)
                )
                ModuleSourceBadge(badge = previewBadge)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PreviewChip(
                    text = stringResource(
                        R.string.gear_cost_weight_format,
                        draft.cost,
                        formatInventoryWeight(draft.weightKg)
                    ),
                    highlight = true
                )
                PreviewChip(text = draft.category.title(lang))
                if (draft.group.isNotBlank()) {
                    PreviewChip(text = draft.group.trim())
                }
                if (draft.category == GearCategory.MELEE || draft.category == GearCategory.RANGED) {
                    if (draft.damage.isNotBlank()) {
                        PreviewChip(text = stringResource(R.string.gear_badge_damage, draft.damage.trim()))
                    }
                    if (draft.category == GearCategory.RANGED && draft.range.isNotBlank()) {
                        PreviewChip(text = stringResource(R.string.gear_badge_range, draft.range.trim()))
                    }
                    draft.ap?.takeIf { it > 0 }?.let { ap ->
                        PreviewChip(text = stringResource(R.string.gear_badge_ap, ap))
                    }
                    if (draft.category == GearCategory.RANGED) {
                        draft.rof?.takeIf { it > 0 }?.let { rof ->
                            PreviewChip(text = stringResource(R.string.gear_badge_rof, rof))
                        }
                        draft.shots?.takeIf { it > 0 }?.let { shots ->
                            PreviewChip(text = stringResource(R.string.gear_badge_shots, shots))
                        }
                    }
                }
                if (draft.armorBonus > 0) {
                    PreviewChip(text = stringResource(R.string.gear_badge_armor, draft.armorBonus))
                }
                if (draft.parryBonus != 0) {
                    PreviewChip(text = stringResource(R.string.gear_badge_parry, draft.parryBonus))
                }
                if (draft.category == GearCategory.ARMOR && draft.coverageZones.isNotEmpty()) {
                    val covLabel = SwadeGearConstructorEngine.formatCoverage(draft.coverageZones, lang)
                    if (covLabel.isNotBlank()) {
                        PreviewChip(text = stringResource(R.string.gear_badge_coverage, covLabel))
                    }
                }
                if (draft.category != GearCategory.ARMOR) {
                    draft.handedness?.let { h ->
                        PreviewChip(text = h.shortLabel(lang))
                    }
                }
                draft.minStr?.takeIf { it.isNotBlank() }?.let { ms ->
                    PreviewChip(text = stringResource(R.string.gear_badge_min_str, ms))
                }
            }
            if (draft.description.isNotBlank()) {
                Text(
                    text = draft.description.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PreviewChip(
    text: String,
    highlight: Boolean = false
) {
    Surface(
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = CutCornerShape(4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GearIdentitySection(
    state: GearConstructorUiState,
    lang: AppLanguage,
    viewModel: GearConstructorViewModel
) {
    val draft = state.draft
    ArtDecoFramedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ArtDecoSectionHeader(title = stringResource(R.string.gear_ctor_identity_title))

            OutlinedTextField(
                value = draft.name,
                onValueChange = viewModel::updateName,
                label = { Text(stringResource(R.string.gear_ctor_name_label)) },
                placeholder = { Text(stringResource(R.string.gear_ctor_name_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gear_ctor_name_input")
            )

            OutlinedTextField(
                value = draft.group,
                onValueChange = viewModel::updateGroup,
                label = { Text(stringResource(R.string.gear_ctor_group_label)) },
                placeholder = { Text(stringResource(R.string.gear_ctor_group_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gear_ctor_group_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = state.costText,
                    onValueChange = viewModel::updateCostText,
                    label = { Text(stringResource(R.string.gear_ctor_cost_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gear_ctor_cost_input")
                )
                OutlinedTextField(
                    value = state.weightText,
                    onValueChange = viewModel::updateWeightText,
                    label = { Text(stringResource(R.string.gear_ctor_weight_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gear_ctor_weight_input")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.gear_ctor_min_str_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SwadeGearConstructorEngine.MIN_STR_OPTIONS.forEach { opt ->
                        val selected = draft.minStr == opt
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectMinStr(opt) },
                            label = {
                                Text(opt ?: stringResource(R.string.gear_ctor_min_str_none))
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gear_ctor_min_str_${opt ?: "none"}")
                        )
                    }
                }
            }

            if (draft.category != GearCategory.ARMOR) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.gear_ctor_handedness_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GearHandedness.entries.forEach { hand ->
                            FilterChip(
                                selected = draft.handedness == hand,
                                onClick = { viewModel.selectHandedness(hand) },
                                label = { Text("${hand.shortLabel(lang)} • ${hand.title(lang)}") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("gear_ctor_hand_${hand.id}")
                            )
                        }
                        FilterChip(
                            selected = draft.handedness == null,
                            onClick = { viewModel.selectHandedness(null) },
                            label = { Text(stringResource(R.string.gear_ctor_handedness_none)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gear_ctor_hand_none")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = draft.description,
                onValueChange = viewModel::updateDescription,
                label = { Text(stringResource(R.string.gear_ctor_desc_label)) },
                placeholder = { Text(stringResource(R.string.gear_ctor_desc_hint)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gear_ctor_desc_input")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeaponStatsSection(
    state: GearConstructorUiState,
    lang: AppLanguage,
    ammoCatalogItems: List<com.savagebuilder.app.model.SwadeGearDef>,
    viewModel: GearConstructorViewModel
) {
    val draft = state.draft
    val isRanged = draft.category == GearCategory.RANGED
    val strPrefix = stringResource(R.string.gear_ctor_damage_str_prefix)
    val damagePresets = remember(isRanged, strPrefix) {
        if (isRanged) {
            listOf("2d4", "2d6", "2d8", "2d10", "3d6", "${strPrefix}d4", "${strPrefix}d6")
        } else {
            listOf("${strPrefix}d4", "${strPrefix}d6", "${strPrefix}d8", "${strPrefix}d10", "${strPrefix}d6+1")
        }
    }

    ArtDecoFramedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ArtDecoSectionHeader(title = stringResource(R.string.gear_ctor_combat_title))

            OutlinedTextField(
                value = draft.damage,
                onValueChange = viewModel::updateDamage,
                label = { Text(stringResource(R.string.gear_ctor_damage_label)) },
                placeholder = { Text(stringResource(R.string.gear_ctor_damage_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gear_ctor_damage_input")
            )

            Text(
                text = stringResource(R.string.gear_ctor_damage_builder_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                damagePresets.forEach { preset ->
                    FilterChip(
                        selected = draft.damage.equals(preset, ignoreCase = true),
                        onClick = { viewModel.updateDamage(preset) },
                        label = { Text(preset) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = state.apText,
                    onValueChange = viewModel::updateApText,
                    label = { Text(stringResource(R.string.gear_ctor_ap_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gear_ctor_ap_input")
                )
                if (!isRanged) {
                    OutlinedTextField(
                        value = state.parryBonusText,
                        onValueChange = viewModel::updateParryBonusText,
                        label = { Text(stringResource(R.string.gear_ctor_parry_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gear_ctor_parry_input")
                    )
                }
            }

            if (isRanged) {
                OutlinedTextField(
                    value = draft.range,
                    onValueChange = viewModel::updateRange,
                    label = { Text(stringResource(R.string.gear_ctor_range_label)) },
                    placeholder = { Text(stringResource(R.string.gear_ctor_range_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gear_ctor_range_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SwadeGearConstructorEngine.RANGE_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = draft.range == preset,
                            onClick = { viewModel.updateRange(preset) },
                            label = { Text(preset) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = state.rofText,
                        onValueChange = viewModel::updateRofText,
                        label = { Text(stringResource(R.string.gear_ctor_rof_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gear_ctor_rof_input")
                    )
                    OutlinedTextField(
                        value = state.shotsText,
                        onValueChange = viewModel::updateShotsText,
                        label = { Text(stringResource(R.string.gear_ctor_shots_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gear_ctor_shots_input")
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.gear_ctor_thrown_toggle),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = draft.isThrownWeapon,
                            onCheckedChange = viewModel::setThrownWeapon,
                            modifier = Modifier.testTag("gear_ctor_thrown_switch")
                        )
                    }
                }

                if (!draft.isThrownWeapon && ammoCatalogItems.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.gear_ctor_ammo_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ammoCatalogItems.forEach { ammo ->
                                val selected = ammo.id in draft.ammoGearIds
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.toggleAmmoGearId(ammo.id) },
                                    label = { Text(SwadeAmmoRules.ammoCleanName(ammo, lang)) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("gear_ctor_ammo_${ammo.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArmorStatsSection(
    state: GearConstructorUiState,
    lang: AppLanguage,
    viewModel: GearConstructorViewModel
) {
    val draft = state.draft
    ArtDecoFramedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ArtDecoSectionHeader(title = stringResource(R.string.gear_ctor_armor_title))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = state.armorBonusText,
                    onValueChange = viewModel::updateArmorBonusText,
                    label = { Text(stringResource(R.string.gear_ctor_armor_bonus_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gear_ctor_armor_bonus_input")
                )
                OutlinedTextField(
                    value = state.parryBonusText,
                    onValueChange = viewModel::updateParryBonusText,
                    label = { Text(stringResource(R.string.gear_ctor_parry_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gear_ctor_parry_input")
                )
            }

            Text(
                text = stringResource(R.string.gear_ctor_coverage_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ArmorBodyZone.entries.forEach { zone ->
                    val selected = zone in draft.coverageZones
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.toggleCoverageZone(zone) },
                        label = { Text(zone.title(lang)) },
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
                            .testTag("gear_ctor_zone_${zone.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun ShieldStatsSection(
    state: GearConstructorUiState,
    viewModel: GearConstructorViewModel
) {
    ArtDecoFramedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ArtDecoSectionHeader(title = stringResource(R.string.gear_ctor_armor_title))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = state.parryBonusText,
                    onValueChange = viewModel::updateParryBonusText,
                    label = { Text(stringResource(R.string.gear_ctor_parry_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gear_ctor_parry_input")
                )
                OutlinedTextField(
                    value = state.armorBonusText,
                    onValueChange = viewModel::updateArmorBonusText,
                    label = { Text(stringResource(R.string.gear_ctor_armor_bonus_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gear_ctor_armor_bonus_input")
                )
            }

            Text(
                text = stringResource(R.string.gear_ctor_shield_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
