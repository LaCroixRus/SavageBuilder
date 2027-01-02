package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.RaceAbilityParamType
import com.savagebuilder.app.model.RaceAbilitySelection
import com.savagebuilder.app.model.RaceAbilityTemplate
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeRaceConstructorEngine
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource
import java.util.Locale

@Composable
internal fun PickerOptionCard(
    title: String,
    subtitle: String,
    badgeText: String,
    selected: Boolean,
    enabled: Boolean,
    disabledNote: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = when {
            selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            !enabled -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = CutCornerShape(8.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = when {
                selected -> MaterialTheme.colorScheme.primary
                !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!disabledNote.isNullOrBlank()) {
                    Text(
                        text = disabledNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Surface(
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                shape = CutCornerShape(5.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun ColumnScope.RaceTemplateSkillPicker(
    template: RaceAbilityTemplate,
    otherSelections: List<RaceAbilitySelection>,
    catalogState: SwadeCatalogState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedTargetId: String?,
    selectedTierKey: String?,
    onSelectSkill: (skillId: String, forceTierKey: String?) -> Unit,
    onSelectTierKey: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current

    when (template.paramType) {
        RaceAbilityParamType.SKILL_GAIN -> {
            val chosenSkill = selectedTargetId?.let { SwadeCatalog.skillById(it) }
            if (chosenSkill?.isCore == true) {
                Text(
                    text = stringResource(R.string.race_ctor_skill_core_note),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTierKey != "skill_d6_max",
                        onClick = { onSelectTierKey("skill_d4") },
                        label = { Text(stringResource(R.string.race_ctor_skill_tier_d4)) },
                        modifier = Modifier.testTag("tier_skill_d4")
                    )
                    FilterChip(
                        selected = selectedTierKey == "skill_d6_max",
                        onClick = { onSelectTierKey("skill_d6_max") },
                        label = { Text(stringResource(R.string.race_ctor_skill_tier_d6)) },
                        modifier = Modifier.testTag("tier_skill_d6")
                    )
                }
            }
        }
        RaceAbilityParamType.SKILL_BONUS -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTierKey != "skill_mod_2",
                    onClick = { onSelectTierKey("skill_mod_1") },
                    label = { Text(stringResource(R.string.race_ctor_skill_bonus_1)) },
                    modifier = Modifier.testTag("tier_skill_bonus_1")
                )
                FilterChip(
                    selected = selectedTierKey == "skill_mod_2",
                    onClick = { onSelectTierKey("skill_mod_2") },
                    label = { Text(stringResource(R.string.race_ctor_skill_bonus_2)) },
                    modifier = Modifier.testTag("tier_skill_bonus_2")
                )
            }
        }
        RaceAbilityParamType.SKILL_PENALTY -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTierKey != "skill_pen_2",
                    onClick = { onSelectTierKey("skill_pen_1") },
                    label = { Text(stringResource(R.string.race_ctor_skill_pen_1)) },
                    modifier = Modifier.testTag("tier_skill_pen_1")
                )
                FilterChip(
                    selected = selectedTierKey == "skill_pen_2",
                    onClick = { onSelectTierKey("skill_pen_2") },
                    label = { Text(stringResource(R.string.race_ctor_skill_pen_2)) },
                    modifier = Modifier.testTag("tier_skill_pen_2")
                )
            }
        }
        else -> Unit
    }

    if (template.paramType != RaceAbilityParamType.REDUCED_CORE_SKILL) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.adv_skill_search_placeholder)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("race_picker_search")
        )
    }

    val takenSkillIds = remember(otherSelections, template.id) {
        otherSelections.filter { it.templateId == template.id }
            .mapNotNull { it.targetId }
            .toSet()
    }
    val conflictingCoreIds = remember(otherSelections, template.id) {
        when (template.id) {
            "swade_core:ability_fewer_core_skills" -> otherSelections
                .filter { it.templateId == "swade_core:ability_skill_bonus" }
                .mapNotNull { it.targetId }.toSet()
            "swade_core:ability_skill_bonus" -> otherSelections
                .filter { it.templateId == "swade_core:ability_fewer_core_skills" }
                .mapNotNull { it.targetId }.toSet()
            else -> emptySet()
        }
    }

    val q = searchQuery.trim().lowercase(Locale.ROOT)
    val skills = remember(catalogState.revision, q, template.paramType, lang, langCode, locRev) {
        catalogState.skills.filter { sk ->
            val okCore = template.paramType != RaceAbilityParamType.REDUCED_CORE_SKILL || sk.isCore
            val okQuery = q.isEmpty() ||
                sk.name(lang).lowercase(Locale.ROOT).contains(q) ||
                sk.description(lang).lowercase(Locale.ROOT).contains(q)
            okCore && okQuery
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(max = 320.dp)
    ) {
        items(skills, key = { it.id }, contentType = { "picker_skill_row" }) { sk ->
            val disabled = sk.id in takenSkillIds || sk.id in conflictingCoreIds
            val isSelected = selectedTargetId == sk.id
            val coreTag = if (sk.isCore) {
                stringResource(R.string.race_ctor_skill_core_badge, sk.linkedAttribute.short(lang))
            } else {
                sk.linkedAttribute.title(lang)
            }
            val costStr = when (template.paramType) {
                RaceAbilityParamType.SKILL_GAIN ->
                    if (sk.isCore) "+1 (d6)" else if (selectedTierKey == "skill_d6_max") "+2 (d6)" else "+1 (d4)"
                RaceAbilityParamType.SKILL_BONUS ->
                    if (selectedTierKey == "skill_mod_2") "+2" else "+1"
                RaceAbilityParamType.SKILL_PENALTY ->
                    if (selectedTierKey == "skill_pen_2") "−2" else "−1"
                else -> "−1"
            }
            PickerOptionCard(
                title = sk.name(lang),
                subtitle = "$coreTag — ${sk.description(lang)}",
                badgeText = costStr,
                selected = isSelected,
                enabled = !disabled,
                disabledNote = if (disabled) stringResource(R.string.race_ctor_already_picked) else null,
                onClick = {
                    val forcedTier = if (template.paramType == RaceAbilityParamType.SKILL_GAIN && sk.isCore) {
                        "skill_d6_max"
                    } else null
                    onSelectSkill(sk.id, forcedTier)
                },
                testTag = "race_skill_option_${sk.id}"
            )
        }
    }
}

@Composable
internal fun ColumnScope.RaceTemplateEdgePicker(
    template: RaceAbilityTemplate,
    otherSelections: List<RaceAbilitySelection>,
    catalogState: SwadeCatalogState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedTargetId: String?,
    onSelectTargetId: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current

    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        placeholder = { Text(stringResource(R.string.adv_edge_search_placeholder)) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("race_picker_search")
    )
    val q = searchQuery.trim().lowercase(Locale.ROOT)
    val edges = remember(catalogState.revision, q, lang, langCode, locRev) {
        catalogState.edges.filter { edge ->
            SwadeRaceConstructorEngine.isEdgeEligibleForRacialGrant(edge) && (
                q.isEmpty() ||
                    edge.name(lang).lowercase(Locale.ROOT).contains(q) ||
                    edge.description(lang).lowercase(Locale.ROOT).contains(q) ||
                    edge.category.title(lang).lowercase(Locale.ROOT).contains(q)
                )
        }
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(max = 350.dp)
    ) {
        items(edges, key = { it.id }, contentType = { "picker_edge_row" }) { edge ->
            val cost = SwadeRaceConstructorEngine.edgePointCost(edge)
            val alreadyPicked = otherSelections.any {
                it.templateId == template.id && it.targetId == edge.id
            }
            PickerOptionCard(
                title = edge.name(lang),
                subtitle = "${edge.category.title(lang)} • ${edge.reqSummary(lang)}\n${edge.description(lang)}",
                badgeText = "+$cost",
                selected = selectedTargetId == edge.id,
                enabled = !alreadyPicked,
                disabledNote = if (alreadyPicked) stringResource(R.string.race_ctor_already_picked) else null,
                onClick = { onSelectTargetId(edge.id) },
                testTag = "race_edge_option_${edge.id}"
            )
        }
    }
}

@Composable
internal fun ColumnScope.RaceTemplateHindrancePicker(
    template: RaceAbilityTemplate,
    otherSelections: List<RaceAbilitySelection>,
    catalogState: SwadeCatalogState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedTargetId: String?,
    onSelectTargetId: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current

    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        placeholder = { Text(stringResource(R.string.race_ctor_search_hindrance)) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("race_picker_search")
    )
    val q = searchQuery.trim().lowercase(Locale.ROOT)
    val hindrances = remember(catalogState.revision, q, lang, langCode, locRev) {
        catalogState.hindrances.filter { h ->
            q.isEmpty() ||
                h.name(lang).lowercase(Locale.ROOT).contains(q) ||
                h.description(lang).lowercase(Locale.ROOT).contains(q)
        }
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(max = 350.dp)
    ) {
        items(hindrances, key = { it.id }, contentType = { "picker_hindrance_row" }) { h ->
            val cost = if (h.level.points >= 2) -2 else -1
            val alreadyPicked = otherSelections.any {
                it.templateId == template.id && it.targetId == h.id
            }
            PickerOptionCard(
                title = "${h.name(lang)} (${h.level.title(lang)})",
                subtitle = h.description(lang),
                badgeText = "$cost",
                selected = selectedTargetId == h.id,
                enabled = !alreadyPicked,
                disabledNote = if (alreadyPicked) stringResource(R.string.race_ctor_already_picked) else null,
                onClick = { onSelectTargetId(h.id) },
                testTag = "race_hindrance_option_${h.id}"
            )
        }
    }
}

@Composable
internal fun ColumnScope.RaceTemplatePowerPicker(
    template: RaceAbilityTemplate,
    editingSelection: RaceAbilitySelection?,
    currentSelections: List<RaceAbilitySelection>,
    otherSelections: List<RaceAbilitySelection>,
    catalogState: SwadeCatalogState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedTargetId: String?,
    onSelectTargetId: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current

    val isFirstPower = otherSelections.none {
        it.templateId == "swade_core:ability_supernatural_power"
    }
    val cost = if (editingSelection != null) {
        SwadeRaceConstructorEngine.computeSelectionCost(editingSelection, currentSelections)
    } else if (isFirstPower) 2 else 1

    Text(
        text = if (cost >= 2) stringResource(R.string.race_ctor_power_first_note)
        else stringResource(R.string.race_ctor_power_next_note),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )

    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        placeholder = { Text(stringResource(R.string.power_shop_search_placeholder)) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("race_picker_search")
    )
    val q = searchQuery.trim().lowercase(Locale.ROOT)
    val powers = remember(catalogState.revision, q, lang, langCode, locRev) {
        catalogState.powers.filter { p ->
            q.isEmpty() ||
                p.name(lang).lowercase(Locale.ROOT).contains(q) ||
                p.summary(lang).lowercase(Locale.ROOT).contains(q)
        }
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(max = 320.dp)
    ) {
        items(powers, key = { it.id }, contentType = { "picker_power_row" }) { p ->
            val alreadyPicked = otherSelections.any {
                it.templateId == template.id && it.targetId == p.id
            }
            PickerOptionCard(
                title = p.name(lang),
                subtitle = "${p.rank.title(lang)} • ${p.ppCostText(lang)} PP • ${p.summary(lang)}",
                badgeText = "+$cost",
                selected = selectedTargetId == p.id,
                enabled = !alreadyPicked,
                disabledNote = if (alreadyPicked) stringResource(R.string.race_ctor_already_picked) else null,
                onClick = { onSelectTargetId(p.id) },
                testTag = "race_power_option_${p.id}"
            )
        }
    }
}
