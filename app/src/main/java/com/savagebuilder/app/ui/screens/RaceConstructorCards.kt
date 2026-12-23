package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.RaceAbilityParamType
import com.savagebuilder.app.model.RaceAbilitySelection
import com.savagebuilder.app.model.RaceAbilityTemplate
import com.savagebuilder.app.model.RaceBudgetSummary
import com.savagebuilder.app.model.SwadeRaceConstructorCatalog
import com.savagebuilder.app.model.SwadeRaceConstructorEngine
import com.savagebuilder.app.ui.components.ModuleSourceBadge
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RaceBudgetBanner(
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
internal fun RaceIdentityCard(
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
internal fun SelectedRaceAbilityCard(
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
internal fun RaceTemplateAbilityCard(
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
internal fun CustomAbilitySlotCard(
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
