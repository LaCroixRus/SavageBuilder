package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.RaceAbilityParamType
import com.savagebuilder.app.model.RaceAbilitySelection
import com.savagebuilder.app.model.RaceAbilityTemplate
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RaceTemplateConfigDialog(
    template: RaceAbilityTemplate,
    editingSelection: RaceAbilitySelection?,
    currentSelections: List<RaceAbilitySelection>,
    onConfirm: (targetId: String?, tierKey: String?, focusText: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()

    val otherSelections = remember(currentSelections, editingSelection) {
        if (editingSelection == null) currentSelections
        else currentSelections.filterNot { it.uid == editingSelection.uid }
    }

    var searchQuery by remember(template.id) { mutableStateOf("") }
    var selectedTargetId by remember(template.id, editingSelection?.uid) {
        mutableStateOf(editingSelection?.targetId)
    }
    var selectedTierKey by remember(template.id, editingSelection?.uid) {
        mutableStateOf(
            editingSelection?.tierKey ?: when (template.paramType) {
                RaceAbilityParamType.TIERED -> template.tiers.firstOrNull()?.key
                RaceAbilityParamType.ATTRIBUTE_PENALTY -> "attr_pen_1"
                RaceAbilityParamType.SKILL_GAIN -> "skill_d4"
                RaceAbilityParamType.SKILL_BONUS -> "skill_mod_1"
                RaceAbilityParamType.SKILL_PENALTY -> "skill_pen_1"
                RaceAbilityParamType.SUPER_POWERS -> "super_2"
                else -> null
            }
        )
    }
    var focusText by remember(template.id, editingSelection?.uid) {
        mutableStateOf(editingSelection?.focusText.orEmpty())
    }
    var superPowerCostX by remember(template.id, editingSelection?.uid) {
        mutableIntStateOf(
            editingSelection?.tierKey?.removePrefix("super_")?.toIntOrNull()?.coerceIn(1, 15) ?: 2
        )
    }

    val canSubmit = when (template.paramType) {
        RaceAbilityParamType.NONE -> true
        RaceAbilityParamType.TIERED -> !selectedTierKey.isNullOrBlank()
        RaceAbilityParamType.ATTRIBUTE_INCREASE,
        RaceAbilityParamType.ATTRIBUTE_PENALTY,
        RaceAbilityParamType.SKILL_GAIN,
        RaceAbilityParamType.SKILL_BONUS,
        RaceAbilityParamType.SKILL_PENALTY,
        RaceAbilityParamType.REDUCED_CORE_SKILL,
        RaceAbilityParamType.EDGE,
        RaceAbilityParamType.HINDRANCE,
        RaceAbilityParamType.POWER,
        RaceAbilityParamType.IMMUNITY -> !selectedTargetId.isNullOrBlank()
        RaceAbilityParamType.FOCUS_TEXT -> focusText.trim().isNotBlank()
        RaceAbilityParamType.SUPER_POWERS -> focusText.trim().isNotBlank()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = CutCornerShape(14.dp),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 580.dp)
                .heightIn(max = 680.dp)
                .testTag("race_template_config_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                ArtDecoSectionHeader(title = template.name(lang))
                Text(
                    text = template.description(lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (template.paramType) {
                    RaceAbilityParamType.ATTRIBUTE_INCREASE,
                    RaceAbilityParamType.ATTRIBUTE_PENALTY -> {
                        if (template.paramType == RaceAbilityParamType.ATTRIBUTE_PENALTY) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedTierKey != "attr_pen_2",
                                    onClick = { selectedTierKey = "attr_pen_1" },
                                    label = { Text(stringResource(R.string.race_ctor_attr_pen_1)) },
                                    modifier = Modifier.testTag("tier_attr_pen_1")
                                )
                                FilterChip(
                                    selected = selectedTierKey == "attr_pen_2",
                                    onClick = { selectedTierKey = "attr_pen_2" },
                                    label = { Text(stringResource(R.string.race_ctor_attr_pen_2)) },
                                    modifier = Modifier.testTag("tier_attr_pen_2")
                                )
                            }
                        }

                        val usedTargets = remember(otherSelections, template.id) {
                            if (template.perTargetLimit != null) {
                                otherSelections.filter { it.templateId == template.id }.mapNotNull { it.targetId }.toSet()
                            } else emptySet()
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SwadeAttribute.entries.forEach { attr ->
                                val alreadyTaken = attr.id in usedTargets
                                val isSelected = selectedTargetId == attr.id
                                PickerOptionCard(
                                    title = attr.title(lang),
                                    subtitle = attr.description(lang),
                                    badgeText = if (template.paramType == RaceAbilityParamType.ATTRIBUTE_INCREASE) "+2" else if (selectedTierKey == "attr_pen_2") "−3" else "−2",
                                    selected = isSelected,
                                    enabled = !alreadyTaken,
                                    disabledNote = if (alreadyTaken) stringResource(R.string.race_ctor_already_picked) else null,
                                    onClick = { selectedTargetId = attr.id },
                                    testTag = "race_attr_option_${attr.id}"
                                )
                            }
                        }
                    }

                    RaceAbilityParamType.SKILL_GAIN,
                    RaceAbilityParamType.SKILL_BONUS,
                    RaceAbilityParamType.SKILL_PENALTY,
                    RaceAbilityParamType.REDUCED_CORE_SKILL -> {
                        RaceTemplateSkillPicker(
                            template = template,
                            otherSelections = otherSelections,
                            catalogState = catalogState,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            selectedTargetId = selectedTargetId,
                            selectedTierKey = selectedTierKey,
                            onSelectSkill = { skillId, forcedTier ->
                                selectedTargetId = skillId
                                if (forcedTier != null) selectedTierKey = forcedTier
                            },
                            onSelectTierKey = { selectedTierKey = it }
                        )
                    }

                    RaceAbilityParamType.EDGE -> {
                        RaceTemplateEdgePicker(
                            template = template,
                            otherSelections = otherSelections,
                            catalogState = catalogState,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            selectedTargetId = selectedTargetId,
                            onSelectTargetId = { selectedTargetId = it }
                        )
                    }

                    RaceAbilityParamType.HINDRANCE -> {
                        RaceTemplateHindrancePicker(
                            template = template,
                            otherSelections = otherSelections,
                            catalogState = catalogState,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            selectedTargetId = selectedTargetId,
                            onSelectTargetId = { selectedTargetId = it }
                        )
                    }

                    RaceAbilityParamType.POWER -> {
                        RaceTemplatePowerPicker(
                            template = template,
                            editingSelection = editingSelection,
                            currentSelections = currentSelections,
                            otherSelections = otherSelections,
                            catalogState = catalogState,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            selectedTargetId = selectedTargetId,
                            onSelectTargetId = { selectedTargetId = it }
                        )
                    }

                    RaceAbilityParamType.TIERED -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            template.tiers.forEach { tier ->
                                val costSign = if (tier.costPoints > 0) "+${tier.costPoints}" else "${tier.costPoints}"
                                PickerOptionCard(
                                    title = tier.label(lang),
                                    subtitle = tier.detail(lang),
                                    badgeText = costSign,
                                    selected = selectedTierKey == tier.key,
                                    enabled = true,
                                    onClick = { selectedTierKey = tier.key },
                                    testTag = "race_tier_option_${tier.key}"
                                )
                            }
                        }
                    }

                    RaceAbilityParamType.IMMUNITY -> {
                        val poisonTaken = otherSelections.any { it.templateId == template.id && it.targetId == "poison" }
                        val diseaseTaken = otherSelections.any { it.templateId == template.id && it.targetId == "disease" }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PickerOptionCard(
                                title = stringResource(R.string.race_ctor_immunity_poison),
                                subtitle = stringResource(R.string.race_ctor_immunity_poison_desc),
                                badgeText = "+1",
                                selected = selectedTargetId == "poison",
                                enabled = !poisonTaken,
                                disabledNote = if (poisonTaken) stringResource(R.string.race_ctor_already_picked) else null,
                                onClick = { selectedTargetId = "poison" },
                                testTag = "race_immunity_poison"
                            )
                            PickerOptionCard(
                                title = stringResource(R.string.race_ctor_immunity_disease),
                                subtitle = stringResource(R.string.race_ctor_immunity_disease_desc),
                                badgeText = "+1",
                                selected = selectedTargetId == "disease",
                                enabled = !diseaseTaken,
                                disabledNote = if (diseaseTaken) stringResource(R.string.race_ctor_already_picked) else null,
                                onClick = { selectedTargetId = "disease" },
                                testTag = "race_immunity_disease"
                            )
                        }
                    }

                    RaceAbilityParamType.SUPER_POWERS -> {
                        OutlinedTextField(
                            value = focusText,
                            onValueChange = { focusText = it.take(120) },
                            label = { Text(stringResource(R.string.race_ctor_superpower_name_label)) },
                            placeholder = { Text(stringResource(R.string.race_ctor_superpower_name_hint)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("race_focus_input")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.race_ctor_superpower_x_label, 2 + superPowerCostX),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (superPowerCostX > 1) superPowerCostX-- },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = null)
                                }
                                Text(
                                    text = "X = $superPowerCostX",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = { if (superPowerCostX < 15) superPowerCostX++ },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                }
                            }
                        }
                    }

                    RaceAbilityParamType.FOCUS_TEXT -> {
                        val suggestions = when (template.id) {
                            "swade_core:ability_resistance", "swade_core:ability_vulnerability" -> listOf(
                                stringResource(R.string.race_ctor_suggest_fire),
                                stringResource(R.string.race_ctor_suggest_cold),
                                stringResource(R.string.race_ctor_suggest_electricity),
                                stringResource(R.string.race_ctor_suggest_radiation)
                            )
                            "swade_core:ability_dependency" -> listOf(
                                stringResource(R.string.race_ctor_suggest_water),
                                stringResource(R.string.race_ctor_suggest_sunlight),
                                stringResource(R.string.race_ctor_suggest_recharge)
                            )
                            else -> listOf(
                                stringResource(R.string.race_ctor_suggest_humans),
                                stringResource(R.string.race_ctor_suggest_elves),
                                stringResource(R.string.race_ctor_suggest_dwarves),
                                stringResource(R.string.race_ctor_suggest_orcs)
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            suggestions.forEach { preset ->
                                FilterChip(
                                    selected = focusText.equals(preset, ignoreCase = true),
                                    onClick = { focusText = preset },
                                    label = { Text(preset) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = focusText,
                            onValueChange = { focusText = it.take(100) },
                            label = { Text(stringResource(R.string.race_ctor_focus_label)) },
                            placeholder = { Text(stringResource(R.string.race_ctor_focus_hint)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("race_focus_input")
                        )
                    }

                    RaceAbilityParamType.NONE -> Unit
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("race_config_cancel_btn")
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val finalTier = if (template.paramType == RaceAbilityParamType.SUPER_POWERS) {
                                "super_$superPowerCostX"
                            } else {
                                selectedTierKey
                            }
                            val finalFocus = focusText.trim().takeIf { it.isNotBlank() }
                            onConfirm(selectedTargetId, finalTier, finalFocus)
                        },
                        enabled = canSubmit,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("race_config_confirm_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.common_save))
                    }
                }
            }
        }
    }
}
