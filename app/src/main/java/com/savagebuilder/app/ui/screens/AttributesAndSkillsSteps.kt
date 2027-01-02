package com.savagebuilder.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.model.CharacterBudgetSummary
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomTraitModuleBuilder
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.model.SwadeMagicRules
import com.savagebuilder.app.model.SwadeSkillDef
import com.savagebuilder.app.ui.components.CustomSkillEditorDialog
import com.savagebuilder.app.ui.components.DieStepper
import com.savagebuilder.app.ui.components.ModuleSourceBadge
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.viewmodel.BuilderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AttributesStep(
    character: SwadeCharacter,
    budget: CharacterBudgetSummary,
    viewModel: BuilderViewModel
) {
    val lang = LocalAppLanguage.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(R.string.builder_attributes_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.builder_attributes_hint,
                            budget.attributeSpent,
                            budget.attributeBudget
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(SwadeAttribute.entries, key = { it.id }, contentType = { "builder_attr_card" }) { attr ->
            val currentDie = character.attributeDie(attr)
            val minDie = SwadeCalculator.minAttributeDie(character, attr)
            val maxDie = SwadeCalculator.maxAttributeDie(character, attr)

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = attr.title(lang),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (minDie > 4 || maxDie > 12) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = CutCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "${SwadeDie.formatSides(minDie)}..${SwadeDie.formatSides(maxDie)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = attr.description(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    DieStepper(
                        dieSides = currentDie,
                        canDecrement = currentDie > minDie,
                        canIncrement = currentDie < maxDie,
                        onDecrement = { viewModel.stepAttribute(attr, -1) },
                        onIncrement = { viewModel.stepAttribute(attr, +1) }
                    )
                }
            }
        }
    }
}

private enum class SkillSortOption(@param:StringRes val labelRes: Int) {
    DEFAULT(R.string.sort_default),
    NAME(R.string.sort_name),
    ATTRIBUTE(R.string.sort_attribute),
    DIE_DESC(R.string.sort_die_desc)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillsStep(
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
    var query by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(SkillSortOption.DEFAULT) }
    var showCreateSkillDialog by remember { mutableStateOf(false) }
    val latestCharacter by rememberUpdatedState(character)
    var sortCharacterSnapshot by remember { mutableStateOf(character) }
    var skillEditTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(query, sortOption, character.ancestryId, character.edgeIds) {
        sortCharacterSnapshot = latestCharacter
    }

    LaunchedEffect(skillEditTick) {
        if (skillEditTick > 0) {
            delay(2500L)
            sortCharacterSnapshot = latestCharacter
        }
    }

    val unlockedSkills = remember(
        character.ancestryId,
        character.edgeIds,
        character.skills,
        sortCharacterSnapshot.skills,
        catalogState.revision
    ) {
        catalogState.skills.filter { skill ->
            val isArcane = skill.id in SwadeMagicRules.ALL_ARCANE_SKILL_IDS
            !isArcane ||
                SwadeMagicRules.isArcaneSkillUnlocked(character, skill.id) ||
                sortCharacterSnapshot.skillDie(skill.id) >= 4 ||
                character.skillDie(skill.id) >= 4
        }
    }

    val filtered = remember(query, sortOption, unlockedSkills, sortCharacterSnapshot, lang, langCode, locRev) {
        val base = if (query.isBlank()) unlockedSkills
        else unlockedSkills.filter {
            it.name(lang).contains(query, ignoreCase = true) ||
                it.linkedAttribute.title(lang).contains(query, ignoreCase = true)
        }
        val comparator = Comparator<SwadeSkillDef> { a, b ->
            val aInvested = sortCharacterSnapshot.skillDie(a.id) >
                SwadeCalculator.minSkillDie(sortCharacterSnapshot, a.id, a.isCore)
            val bInvested = sortCharacterSnapshot.skillDie(b.id) >
                SwadeCalculator.minSkillDie(sortCharacterSnapshot, b.id, b.isCore)
            if (aInvested != bInvested) {
                return@Comparator if (aInvested) -1 else 1
            }
            when (sortOption) {
                SkillSortOption.DEFAULT -> 0
                SkillSortOption.NAME -> a.name(lang).compareTo(b.name(lang), ignoreCase = true)
                SkillSortOption.ATTRIBUTE -> {
                    val attrCmp = a.linkedAttribute.title(lang).compareTo(b.linkedAttribute.title(lang), ignoreCase = true)
                    if (attrCmp != 0) attrCmp else a.name(lang).compareTo(b.name(lang), ignoreCase = true)
                }
                SkillSortOption.DIE_DESC -> {
                    val dieCmp = sortCharacterSnapshot.skillDie(b.id).compareTo(sortCharacterSnapshot.skillDie(a.id))
                    if (dieCmp != 0) dieCmp else a.name(lang).compareTo(b.name(lang), ignoreCase = true)
                }
            }
        }
        base.sortedWith(comparator)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(
                            R.string.builder_skills_header,
                            unlockedSkills.size,
                            budget.skillSpent,
                            budget.skillBudget
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (budget.smartsSkillBonusBudget > 0) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.builder_skills_elderly_bonus,
                                budget.smartsSkillBonusUsed,
                                budget.smartsSkillBonusBudget
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.builder_skills_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.builder_skills_search_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("skills_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SkillSortOption.entries, key = { it.name }, contentType = { "sort_chip" }) { opt ->
                    FilterChip(
                        selected = sortOption == opt,
                        onClick = { sortOption = opt },
                        label = { Text(stringResource(opt.labelRes)) },
                        modifier = Modifier.testTag("skills_sort_${opt.name.lowercase()}")
                    )
                }
            }
        }

        item {
            val thirdBadgePreview = remember {
                ModuleBadgeInfo(
                    moduleId = "preview_3rd_skill",
                    moduleName = "3rd",
                    badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
                    badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX
                )
            }
            OutlinedButton(
                onClick = { showCreateSkillDialog = true },
                shape = CutCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("skills_create_custom_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.AddCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.builder_create_custom_skill),
                    modifier = Modifier.weight(1f)
                )
                ModuleSourceBadge(badge = thirdBadgePreview)
            }
        }

        items(filtered, key = { it.id }, contentType = { "builder_skill_card" }) { skill ->
            val currentDie = character.skillDie(skill.id)
            val linkedAttrDie = character.attributeDie(skill.linkedAttribute)
            val minDie = SwadeCalculator.minSkillDie(character, skill.id, skill.isCore)
            val maxDie = SwadeCalculator.maxSkillDie(character.ancestryId, skill.id)
            val nextDie = SwadeCalculator.nextDieSides(currentDie, maxDie)
            val nextCost = if (nextDie == null) 0 else if (nextDie <= linkedAttrDie) 1 else 2
            val isArcaneUnlocked = skill.id in SwadeMagicRules.ALL_ARCANE_SKILL_IDS &&
                SwadeMagicRules.isArcaneSkillUnlocked(character, skill.id)

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .testTag("skill_card_${skill.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = skill.name(lang),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CutCornerShape(4.dp),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = "${skill.linkedAttribute.short(lang)} ${SwadeDie.formatSides(linkedAttrDie)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (isArcaneUnlocked) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CutCornerShape(4.dp),
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.builder_skill_arcane_badge,
                                            SwadeDie.formatSides(minDie)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            } else if (skill.isCore || minDie >= 4) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = CutCornerShape(4.dp),
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                ) {
                                    Text(
                                        text = if (minDie > 4 || (!skill.isCore && minDie >= 4)) {
                                            stringResource(R.string.builder_skill_min_badge, SwadeDie.formatSides(minDie))
                                        } else {
                                            stringResource(R.string.builder_skill_core_badge)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            val skillBadge = catalogState.itemBadges[skill.id]
                            if (skillBadge != null) {
                                ModuleSourceBadge(
                                    badge = skillBadge,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (nextDie != null) {
                                stringResource(R.string.builder_skill_step_cost, skill.description(lang), nextCost)
                            } else {
                                skill.description(lang)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    DieStepper(
                        dieSides = currentDie,
                        canDecrement = currentDie > minDie,
                        canIncrement = nextDie != null,
                        decrementModifier = Modifier.testTag("skill_dec_${skill.id}"),
                        incrementModifier = Modifier.testTag("skill_inc_${skill.id}"),
                        onDecrement = {
                            skillEditTick++
                            viewModel.stepSkill(skill.id, -1)
                        },
                        onIncrement = {
                            skillEditTick++
                            viewModel.stepSkill(skill.id, +1)
                        }
                    )
                }
            }
        }
    }

    if (showCreateSkillDialog) {
        CustomSkillEditorDialog(
            initialDraft = null,
            onConfirm = { draft ->
                showCreateSkillDialog = false
                val pkg = CustomTraitModuleBuilder.buildSkillPackage(draft)
                scope.launch {
                    moduleRepo.saveConstructedTraitModule(existingModuleId = null, parsedPackage = pkg)
                        .onSuccess { savedMeta ->
                            viewModel.notifyMessage(
                                context.getString(R.string.builder_custom_skill_saved, savedMeta.name)
                            )
                        }
                }
            },
            onDismiss = { showCreateSkillDialog = false }
        )
    }
}
