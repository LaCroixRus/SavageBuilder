package com.savagebuilder.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CharacterBudgetSummary
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeAncestry
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.model.SwadeMagicRules
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.ui.components.ArtDecoChevronDivider
import com.savagebuilder.app.ui.components.ArtDecoFramedCard
import com.savagebuilder.app.ui.components.ArtDecoSectionHeader
import com.savagebuilder.app.ui.components.CharacterPortraitSlot
import com.savagebuilder.app.ui.components.DerivedStatTile
import com.savagebuilder.app.ui.components.DieBadge
import com.savagebuilder.app.ui.components.DisabledModuleBadge
import com.savagebuilder.app.ui.components.InventoryContainerCard
import com.savagebuilder.app.ui.components.ModuleSourceBadge
import com.savagebuilder.app.ui.components.PaceWithRunTile
import com.savagebuilder.app.ui.components.PurseCard
import com.savagebuilder.app.ui.components.TraitDetailInfo
import com.savagebuilder.app.ui.components.TraitsInteractiveCard
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterOverviewPage(
    character: SwadeCharacter,
    ancestry: SwadeAncestry?,
    rank: SwadeRank,
    derived: DerivedStats,
    budget: CharacterBudgetSummary,
    containers: List<InventoryContainer>,
    itemsByContainer: Map<String, List<InventoryEntry>>,
    viewModel: CharacterSheetViewModel,
    onPortraitClick: () -> Unit,
    onRenameClick: () -> Unit,
    onAncestryClick: () -> Unit = {},
    onShowPurseDialog: () -> Unit,
    onShowCatalogPicker: () -> Unit,
    onShowCustomItemDialog: () -> Unit,
    onShowAddContainerDialog: () -> Unit,
    onSelectItemActions: (InventoryEntry) -> Unit,
    onSelectTraitDetails: (TraitDetailInfo) -> Unit,
    onOpenNotesEditor: () -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val unnamedHero = stringResource(R.string.common_unnamed_hero)
    val untrainedSuffix = stringResource(R.string.sheet_untrained_suffix)
    val ancestryLabel = ancestry?.name(lang) ?: stringResource(
        R.string.module_ancestry_missing_title,
        character.ancestryId.substringAfter(':')
    )
    val ancestryBadge = catalogState.itemBadges[character.ancestryId]

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("sheet_page_overview")
    ) {
        // Dossier Header Card with Portrait and Derived Stats (Pace + Run, Parry, Toughness)
        item {
            ArtDecoFramedCard(
                showSunburst = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CharacterPortraitSlot(
                            portraitPath = character.portraitCroppedPath,
                            croppedBase64 = character.portraitCroppedBase64,
                            onClick = onPortraitClick
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = character.name.ifBlank { unnamedHero },
                                    style = MaterialTheme.typography.headlineSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onRenameClick,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("sheet_rename_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = stringResource(R.string.sheet_edit_identity_cd),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    onClick = onAncestryClick,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CutCornerShape(6.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .align(Alignment.CenterVertically)
                                        .testTag("overview_ancestry_chip")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = ancestryLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = stringResource(R.string.ancestry_details_cd),
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(rank.title(lang))
                                        if (character.concept.isNotBlank()) append(" • ${character.concept}")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                when {
                                    ancestryBadge != null -> ModuleSourceBadge(
                                        badge = ancestryBadge,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                    ancestry == null -> DisabledModuleBadge(
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    ArtDecoChevronDivider()
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PaceWithRunTile(
                            pace = derived.pace,
                            runningDieSides = derived.runningDieSides,
                            runningModifier = derived.runningModifier,
                            onRollRunning = viewModel::rollRunning,
                            modifier = Modifier.weight(1.3f)
                        )
                        DerivedStatTile(
                            title = stringResource(R.string.sheet_stat_parry),
                            value = "${derived.parry}",
                            modifier = Modifier.weight(0.9f)
                        )
                        DerivedStatTile(
                            title = stringResource(R.string.sheet_stat_toughness),
                            value = "${derived.toughness}",
                            subtitle = stringResource(R.string.sheet_stat_armor_sub, derived.armor),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (derived.isOverloaded) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                            shape = CutCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("overview_overload_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.sheet_overload_banner),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        if (character.background.isNotBlank()) {
            item(key = "overview_background_card") {
                var backgroundExpanded by remember { mutableStateOf(false) }
                ArtDecoFramedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overview_background_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(CutCornerShape(6.dp))
                                .clickable { backgroundExpanded = !backgroundExpanded }
                                .padding(vertical = 4.dp)
                                .testTag("overview_background_toggle")
                        ) {
                            Text(
                                text = stringResource(R.string.sheet_background_card_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (backgroundExpanded) {
                                    Icons.Default.ExpandLess
                                } else {
                                    Icons.Default.ExpandMore
                                },
                                contentDescription = stringResource(
                                    if (backgroundExpanded) {
                                        R.string.sheet_background_collapse_cd
                                    } else {
                                        R.string.sheet_background_expand_cd
                                    }
                                ),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        AnimatedVisibility(
                            visible = backgroundExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                ArtDecoChevronDivider()
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = character.background,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("overview_background_text")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Attributes & Skills Dice Rolls
        item {
            ArtDecoFramedCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArtDecoSectionHeader(
                        title = stringResource(R.string.sheet_attrs_skills_roll)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SwadeAttribute.entries.forEach { attr ->
                            val die = character.attributeDie(attr)
                            val attrMod = derived.attributeModifiers[attr] ?: 0
                            val attrModLabel = when {
                                attrMod > 0 -> " +$attrMod"
                                attrMod < 0 -> " $attrMod"
                                else -> ""
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = CutCornerShape(6.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .clickable { viewModel.rollDice(attr.title(lang), die, attrMod) }
                                    .testTag("overview_attr_${attr.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("${attr.title(lang)}$attrModLabel", style = MaterialTheme.typography.labelLarge)
                                    DieBadge(dieSides = die, highlighted = true)
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.sheet_learned_skills),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val learnedSkills = remember(character.skills, catalogState.revision) {
                        catalogState.skills.filter { character.skillDie(it.id) >= 4 }
                    }
                    val untrainedSkills = remember(
                        character.skills,
                        character.edgeIds,
                        character.ancestryId,
                        catalogState.revision
                    ) {
                        catalogState.skills.filter { skill ->
                            character.skillDie(skill.id) < 4 &&
                                (skill.id !in SwadeMagicRules.ALL_ARCANE_SKILL_IDS ||
                                    SwadeMagicRules.isArcaneSkillUnlocked(character, skill.id))
                        }
                    }
                    var showUntrainedSkills by remember { mutableStateOf(false) }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        learnedSkills.forEach { skill ->
                            val die = character.skillDie(skill.id)
                            val mod = derived.skillModifiers[skill.id] ?: 0
                            val modLabel = when {
                                mod > 0 -> " +$mod"
                                mod < 0 -> " $mod"
                                else -> ""
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CutCornerShape(6.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .clickable { viewModel.rollDice(skill.name(lang), die, mod) }
                                    .testTag("overview_skill_${skill.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("${skill.name(lang)}$modLabel", style = MaterialTheme.typography.bodyMedium)
                                    catalogState.itemBadges[skill.id]?.let { badge ->
                                        ModuleSourceBadge(badge = badge)
                                    }
                                    DieBadge(dieSides = die)
                                }
                            }
                        }
                    }

                    if (untrainedSkills.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = CutCornerShape(6.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(CutCornerShape(6.dp))
                                .clickable { showUntrainedSkills = !showUntrainedSkills }
                                .testTag("untrained_skills_spoiler_toggle")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.sheet_untrained_skills_spoiler, untrainedSkills.size),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = if (showUntrainedSkills) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = stringResource(
                                        if (showUntrainedSkills) R.string.sheet_hide_untrained_cd
                                        else R.string.sheet_show_untrained_cd
                                    ),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = showUntrainedSkills,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                untrainedSkills.forEach { skill ->
                                    val mod = derived.skillModifiers[skill.id] ?: 0
                                    val totalUntrainedMod = -2 + mod
                                    val modBadge = "${SwadeDie.formatSides(4)}$totalUntrainedMod"
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = CutCornerShape(6.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                        modifier = Modifier
                                            .clickable {
                                                viewModel.rollDice("${skill.name(lang)}$untrainedSuffix", 4, totalUntrainedMod)
                                            }
                                            .testTag("untrained_skill_chip_${skill.id}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = skill.name(lang),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = CutCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = modBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Purse & Inventory Header
        item {
            PurseCard(
                purseMoney = character.purseMoney ?: 0L,
                totalWeightKg = budget.totalWeight,
                loadLimitKg = budget.loadLimit,
                isOverloaded = budget.isOverloaded,
                onLongPressPurse = onShowPurseDialog,
                onAddFromCatalog = onShowCatalogPicker,
                onAddCustomItem = onShowCustomItemDialog,
                onAddContainer = onShowAddContainerDialog
            )
        }

        // Inventory Containers
        items(containers, key = { it.id }) { container ->
            InventoryContainerCard(
                container = container,
                items = itemsByContainer[container.id].orEmpty(),
                onDecrementItem = { entry -> viewModel.adjustItemQuantity(entry.uid, -1) },
                onIncrementItem = { entry ->
                    val step = if (entry.isAmmoNormalized && entry.resolvedCategory() == GearCategory.AMMO) {
                        SwadeAmmoRules.ammoPackSize(entry.catalogGearId)
                    } else {
                        1
                    }
                    viewModel.adjustItemQuantity(entry.uid, +step)
                },
                onLongPressItem = onSelectItemActions,
                onDeleteContainer = if (!container.isSystem) {
                    { viewModel.deleteCustomContainer(container.id) }
                } else null
            )
        }

        // Interactive Traits & Notes
        item {
            TraitsInteractiveCard(
                character = character,
                ancestry = ancestry,
                onSelectTrait = onSelectTraitDetails,
                onNotesChange = viewModel::updateNotes,
                onOpenNotesEditor = onOpenNotesEditor
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
