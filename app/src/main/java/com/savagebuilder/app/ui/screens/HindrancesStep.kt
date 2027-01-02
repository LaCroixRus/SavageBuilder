package com.savagebuilder.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.model.CharacterBudgetSummary
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomTraitModuleBuilder
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeConflictRules
import com.savagebuilder.app.ui.components.CustomHindranceEditorDialog
import com.savagebuilder.app.ui.components.ModuleSourceBadge
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.viewmodel.BuilderViewModel
import com.savagebuilder.app.viewmodel.HindranceAllocationTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class HindranceSortOption(@param:StringRes val labelRes: Int) {
    DEFAULT(R.string.sort_default),
    NAME(R.string.sort_name),
    POINTS_DESC(R.string.sort_points_desc),
    POINTS_ASC(R.string.sort_points_asc)
}

@Composable
fun HindrancesStep(
    character: SwadeCharacter,
    budget: CharacterBudgetSummary,
    viewModel: BuilderViewModel
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val moduleRepo = remember(context) { CustomModuleRepository.getInstance(context) }
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    var hindranceQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(HindranceSortOption.DEFAULT) }
    var showCreateHindranceDialog by remember { mutableStateOf(false) }
    val ancestry = remember(character.ancestryId, character.ancestrySnapshot?.contentHash, character.useEmbeddedAncestrySnapshot, catalogState.revision) {
        SwadeCatalog.resolveAncestry(character)
    }
    val racialHindranceIds = remember(ancestry) { ancestry.racialHindranceIds.toSet() }
    val racialGroupIds = remember(ancestry, catalogState.revision) {
        ancestry.racialHindranceIds.mapNotNull { SwadeCatalog.hindranceById(it)?.groupId }.toSet()
    }

    val latestHindrances by rememberUpdatedState(character.hindrances)
    var sortHindrancesSnapshot by remember { mutableStateOf(character.hindrances) }
    var hindranceEditTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(hindranceQuery, sortOption, character.ancestryId) {
        sortHindrancesSnapshot = latestHindrances
    }

    LaunchedEffect(hindranceEditTick) {
        if (hindranceEditTick > 0) {
            delay(2500L)
            sortHindrancesSnapshot = latestHindrances
        }
    }

    val filteredGroups = remember(hindranceQuery, sortOption, sortHindrancesSnapshot, racialGroupIds, lang, langCode, locRev, catalogState.revision) {
        val base = if (hindranceQuery.isBlank()) catalogState.hindranceGroups
        else catalogState.hindranceGroups.filter { grp ->
            grp.name(lang).contains(hindranceQuery, ignoreCase = true) ||
                grp.minor?.description(lang)?.contains(hindranceQuery, ignoreCase = true) == true ||
                grp.major?.description(lang)?.contains(hindranceQuery, ignoreCase = true) == true
        }
        base.sortedWith { a, b ->
            val aSelected = (a.minor?.id in sortHindrancesSnapshot) ||
                (a.major?.id in sortHindrancesSnapshot) ||
                (a.groupId in racialGroupIds)
            val bSelected = (b.minor?.id in sortHindrancesSnapshot) ||
                (b.major?.id in sortHindrancesSnapshot) ||
                (b.groupId in racialGroupIds)
            if (aSelected != bSelected) {
                return@sortedWith if (aSelected) -1 else 1
            }
            when (sortOption) {
                HindranceSortOption.DEFAULT -> 0
                HindranceSortOption.NAME -> a.name(lang).compareTo(b.name(lang), ignoreCase = true)
                HindranceSortOption.POINTS_DESC -> {
                    val aMax = if (a.major != null) 2 else 1
                    val bMax = if (b.major != null) 2 else 1
                    val cmp = bMax.compareTo(aMax)
                    if (cmp != 0) cmp else a.name(lang).compareTo(b.name(lang), ignoreCase = true)
                }
                HindranceSortOption.POINTS_ASC -> {
                    val aMin = if (a.minor != null) 1 else 2
                    val bMin = if (b.minor != null) 1 else 2
                    val cmp = aMin.compareTo(bMin)
                    if (cmp != 0) cmp else a.name(lang).compareTo(b.name(lang), ignoreCase = true)
                }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            HindranceAllocatorCard(
                character = character,
                budget = budget,
                viewModel = viewModel
            )
        }

        if (ancestry.racialHindranceIds.isNotEmpty()) {
            item {
                val racialNames = ancestry.racialHindranceIds
                    .mapNotNull { SwadeCatalog.hindranceById(it) }
                    .joinToString(", ") { "${it.name(lang)} (${it.level.title(lang)})" }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            R.string.builder_racial_hindrances_banner,
                            ancestry.name(lang),
                            racialNames
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = hindranceQuery,
                onValueChange = { hindranceQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = {
                    Text(stringResource(R.string.builder_hindrances_search_placeholder, catalogState.hindranceGroups.size))
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hindrances_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HindranceSortOption.entries, key = { it.name }, contentType = { "sort_chip" }) { opt ->
                    FilterChip(
                        selected = sortOption == opt,
                        onClick = { sortOption = opt },
                        label = { Text(stringResource(opt.labelRes)) },
                        modifier = Modifier.testTag("hindrances_sort_${opt.name.lowercase()}")
                    )
                }
            }
        }

        item {
            val thirdBadgePreview = remember {
                ModuleBadgeInfo(
                    moduleId = "preview_3rd_hindrance",
                    moduleName = "3rd",
                    badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
                    badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX
                )
            }
            OutlinedButton(
                onClick = { showCreateHindranceDialog = true },
                shape = CutCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hindrances_create_custom_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.AddCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.builder_create_custom_hindrance),
                    modifier = Modifier.weight(1f)
                )
                ModuleSourceBadge(badge = thirdBadgePreview)
            }
        }

        items(filteredGroups, key = { it.groupId }, contentType = { "hindrance_card" }) { group ->
            val isRacialMinor = group.minor?.id in racialHindranceIds
            val isRacialMajor = group.major?.id in racialHindranceIds
            val isRacialGroup = group.groupId in racialGroupIds
            val hasMinor = (group.minor?.id in character.hindrances) || isRacialMinor
            val hasMajor = (group.major?.id in character.hindrances) || isRacialMajor
            val isSelected = hasMinor || hasMajor
            val isBlindGroup = group.major?.id == SwadeConflictRules.BLIND_ID ||
                group.minor?.id == SwadeConflictRules.BLIND_ID

            val minorConflict = group.minor
                ?.takeIf { !hasMinor }
                ?.let { SwadeConflictRules.hindranceConflictReason(it.id, character, lang) }
            val majorConflict = group.major
                ?.takeIf { !hasMajor }
                ?.let { SwadeConflictRules.hindranceConflictReason(it.id, character, lang) }
            val conflictReason = minorConflict ?: majorConflict

            val displayDesc = when {
                hasMajor && group.major != null -> group.major.description(lang)
                hasMinor && group.minor != null -> group.minor.description(lang)
                group.minor != null && group.major != null &&
                    group.minor.description(lang) != group.major.description(lang) ->
                    stringResource(R.string.builder_hindrance_minor_label, group.minor.description(lang)) +
                        "\n" +
                        stringResource(R.string.builder_hindrance_major_label, group.major.description(lang))
                else -> group.minor?.description(lang) ?: group.major?.description(lang) ?: ""
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        isSelected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
                        conflictReason != null -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.14f)
                        else -> MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    when {
                        isSelected -> MaterialTheme.colorScheme.secondary
                        conflictReason != null -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    }
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .testTag("hindrance_card_${group.groupId}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val groupBadge = group.minor?.id?.let { catalogState.itemBadges[it] }
                        ?: group.major?.id?.let { catalogState.itemBadges[it] }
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
                                text = group.name(lang),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (groupBadge != null) {
                                ModuleSourceBadge(badge = groupBadge)
                            }
                        }
                        if (isBlindGroup) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = CutCornerShape(5.dp),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier.testTag("hindrance_blind_edge_bonus")
                            ) {
                                Text(
                                    text = stringResource(R.string.builder_hindrance_blind_edge_bonus),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = displayDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.minor?.let { minorDef ->
                            FilterChip(
                                selected = hasMinor,
                                enabled = !isRacialGroup,
                                onClick = {
                                    viewModel.toggleHindrance(minorDef)
                                    hindranceEditTick++
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            if (isRacialMinor) R.string.builder_hindrance_minor_racial
                                            else R.string.builder_hindrance_minor_pts
                                        )
                                    )
                                },
                                leadingIcon = when {
                                    hasMinor -> {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    }
                                    minorConflict != null -> {
                                        {
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    else -> null
                                },
                                modifier = Modifier.testTag("hindrance_toggle_${minorDef.id}")
                            )
                        }
                        group.major?.let { majorDef ->
                            FilterChip(
                                selected = hasMajor,
                                enabled = !isRacialGroup,
                                onClick = {
                                    viewModel.toggleHindrance(majorDef)
                                    hindranceEditTick++
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            if (isRacialMajor) R.string.builder_hindrance_major_racial
                                            else R.string.builder_hindrance_major_pts
                                        )
                                    )
                                },
                                leadingIcon = when {
                                    hasMajor -> {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    }
                                    majorConflict != null -> {
                                        {
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    else -> null
                                },
                                modifier = Modifier.testTag("hindrance_toggle_${majorDef.id}")
                            )
                        }
                    }
                    if (!isSelected && conflictReason != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = conflictReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showCreateHindranceDialog) {
        CustomHindranceEditorDialog(
            initialDraft = null,
            onConfirm = { draft ->
                showCreateHindranceDialog = false
                val pkg = CustomTraitModuleBuilder.buildHindrancePackage(draft)
                scope.launch {
                    moduleRepo.saveConstructedTraitModule(existingModuleId = null, parsedPackage = pkg)
                        .onSuccess { savedMeta ->
                            viewModel.notifyMessage(
                                context.getString(R.string.builder_custom_hindrance_saved, savedMeta.name)
                            )
                        }
                }
            },
            onDismiss = { showCreateHindranceDialog = false }
        )
    }
}

@Composable
private fun HindranceAllocatorCard(
    character: SwadeCharacter,
    budget: CharacterBudgetSummary,
    viewModel: BuilderViewModel
) {
    val freePoints = (budget.hindranceEarned - budget.hindranceAllocated).coerceAtLeast(0)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hindrance_allocator_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.builder_hindrance_allocator_title,
                    budget.hindranceEarned,
                    freePoints
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.builder_hindrance_allocator_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AllocatorRow(
                label = stringResource(R.string.builder_alloc_attr),
                valueText = "+${character.hindrancePtsAttr / 2}",
                canDec = character.hindrancePtsAttr >= 2,
                canInc = freePoints >= 2 && character.hindrancePtsAttr < 4,
                onDec = { viewModel.adjustHindranceAllocation(HindranceAllocationTarget.ATTRIBUTE, false) },
                onInc = { viewModel.adjustHindranceAllocation(HindranceAllocationTarget.ATTRIBUTE, true) }
            )
            AllocatorRow(
                label = stringResource(R.string.builder_alloc_skill),
                valueText = "+${character.hindrancePtsSkill}",
                canDec = character.hindrancePtsSkill >= 1,
                canInc = freePoints >= 1 && character.hindrancePtsSkill < 4,
                onDec = { viewModel.adjustHindranceAllocation(HindranceAllocationTarget.SKILL, false) },
                onInc = { viewModel.adjustHindranceAllocation(HindranceAllocationTarget.SKILL, true) }
            )
            AllocatorRow(
                label = stringResource(R.string.builder_alloc_wealth),
                valueText = "+$${character.hindrancePtsWealth * 500}",
                canDec = character.hindrancePtsWealth >= 1,
                canInc = freePoints >= 1 && character.hindrancePtsWealth < 4,
                onDec = { viewModel.adjustHindranceAllocation(HindranceAllocationTarget.WEALTH, false) },
                onInc = { viewModel.adjustHindranceAllocation(HindranceAllocationTarget.WEALTH, true) }
            )
        }
    }
}

@Composable
internal fun AllocatorRow(
    label: String,
    valueText: String,
    canDec: Boolean,
    canInc: Boolean,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onDec,
            enabled = canDec,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.common_decrease))
        }
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        IconButton(
            onClick = onInc,
            enabled = canInc,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.common_increase))
        }
    }
}
