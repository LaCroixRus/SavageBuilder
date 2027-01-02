package com.savagebuilder.app.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel

private val ALLY_DIE_SEQUENCE = listOf(4, 6, 8, 10, 12, 13, 14)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AllyOverviewTab(
    ally: SwadeAlly,
    derived: DerivedStats,
    derivedKey: Any,
    viewModel: CharacterSheetViewModel,
    onOpenSkillEditor: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val lang = LocalAppLanguage.current
    val char = ally.character
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val sortedSkills = remember(catalogState.revision, char.skills, derivedKey, lang) {
        char.skills.entries
            .mapNotNull { (id, die) ->
                val def = SwadeCatalog.resolveSkill(char, id) ?: return@mapNotNull null
                Triple(def, die.toInt(), derived.skillModifiers[id] ?: 0)
            }
            .sortedBy { it.first.name(lang) }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("ally_sheet_overview_tab")
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CutCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    AllyMiniStatPill(stringResource(R.string.ally_stat_pace), "${derived.pace}")
                    AllyMiniStatPill(stringResource(R.string.ally_stat_parry), "${derived.parry}")
                    val tText = if (derived.armor > 0) "${derived.toughness} (${derived.armor})" else "${derived.toughness}"
                    AllyMiniStatPill(stringResource(R.string.ally_stat_toughness), tText)
                    OutlinedButton(
                        onClick = { viewModel.rollAllyRunning(ally.id) },
                        shape = CutCornerShape(6.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_run_roll_btn")
                    ) {
                        Text(stringResource(R.string.ally_run_btn))
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = CutCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ally_section_status),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.ally_wounds_full, char.wounds.toInt(), derived.maxWounds),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (char.wounds > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { viewModel.updateAllyTracker(ally.id, wounds = (char.wounds - 1).coerceAtLeast(0L)) },
                                    enabled = char.wounds > 0L,
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_wounds_dec_btn")
                                ) { Icon(Icons.Default.Remove, contentDescription = null) }
                                IconButton(
                                    onClick = { viewModel.updateAllyTracker(ally.id, wounds = (char.wounds + 1).coerceAtMost(derived.maxWounds.toLong())) },
                                    enabled = char.wounds < derived.maxWounds.toLong(),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_wounds_inc_btn")
                                ) { Icon(Icons.Default.Add, contentDescription = null) }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.ally_fatigue_full, char.fatigue.toInt()),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (char.fatigue > 0L) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { viewModel.updateAllyTracker(ally.id, fatigue = (char.fatigue - 1).coerceAtLeast(0L)) },
                                    enabled = char.fatigue > 0L,
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_fatigue_dec_btn")
                                ) { Icon(Icons.Default.Remove, contentDescription = null) }
                                IconButton(
                                    onClick = { viewModel.updateAllyTracker(ally.id, fatigue = (char.fatigue + 1).coerceAtMost(3L)) },
                                    enabled = char.fatigue < 3L,
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_fatigue_inc_btn")
                                ) { Icon(Icons.Default.Add, contentDescription = null) }
                            }
                        }
                    }
                    if (ally.isOutOfAction) {
                        Text(
                            text = stringResource(R.string.ally_out_of_action),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = char.shaken,
                            onClick = { viewModel.updateAllyTracker(ally.id, shaken = !char.shaken) },
                            label = { Text(stringResource(R.string.combat_status_shaken)) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        FilterChip(
                            selected = char.distracted,
                            onClick = { viewModel.updateAllyTracker(ally.id, distracted = !char.distracted) },
                            label = { Text(stringResource(R.string.combat_status_distracted)) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        FilterChip(
                            selected = char.vulnerable,
                            onClick = { viewModel.updateAllyTracker(ally.id, vulnerable = !char.vulnerable) },
                            label = { Text(stringResource(R.string.combat_status_vulnerable)) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.ally_section_attributes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        items(SwadeAttribute.entries, key = { "attr_${it.name}" }, contentType = { "ally_attr_card" }) { attr ->
            val die = char.attributeDie(attr)
            val attrMod = derived.attributeModifiers[attr] ?: 0
            AllyTraitRow(
                label = attr.title(lang),
                dieSides = die,
                modifierValue = attrMod,
                onDec = {
                    val idx = ALLY_DIE_SEQUENCE.indexOf(die)
                    if (idx > 0) viewModel.setAllyAttributeDie(ally.id, attr, ALLY_DIE_SEQUENCE[idx - 1])
                },
                onInc = {
                    val idx = ALLY_DIE_SEQUENCE.indexOf(die)
                    if (idx in 0 until ALLY_DIE_SEQUENCE.lastIndex) {
                        viewModel.setAllyAttributeDie(ally.id, attr, ALLY_DIE_SEQUENCE[idx + 1])
                    }
                },
                onRoll = { viewModel.rollAllyTrait(ally.id, attr.title(lang), die, attrMod) },
                onDelete = null
            )
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.ally_section_skills),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = onOpenSkillEditor,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ally_add_skill_btn")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.ally_add_skill))
                }
            }
        }
        items(sortedSkills, key = { "sk_${it.first.id}" }, contentType = { "ally_skill_row" }) { (skill, die, mod) ->
            AllyTraitRow(
                label = skill.name(lang),
                dieSides = die,
                modifierValue = mod,
                onDec = {
                    val idx = ALLY_DIE_SEQUENCE.indexOf(die)
                    if (idx > 0) viewModel.setAllySkillDie(ally.id, skill.id, ALLY_DIE_SEQUENCE[idx - 1])
                },
                onInc = {
                    val idx = ALLY_DIE_SEQUENCE.indexOf(die)
                    if (idx in 0 until ALLY_DIE_SEQUENCE.lastIndex) {
                        viewModel.setAllySkillDie(ally.id, skill.id, ALLY_DIE_SEQUENCE[idx + 1])
                    }
                },
                onRoll = { viewModel.rollAllyTrait(ally.id, skill.name(lang), die, mod) },
                onDelete = { viewModel.removeAllySkill(ally.id, skill.id) }
            )
        }
    }
}

@Composable
private fun AllyTraitRow(
    label: String,
    dieSides: Int,
    modifierValue: Int,
    onDec: () -> Unit,
    onInc: () -> Unit,
    onRoll: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val modSuffix = when {
        modifierValue > 0 -> " (+$modifierValue)"
        modifierValue < 0 -> " ($modifierValue)"
        else -> ""
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = CutCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
        ) {
            Text(
                text = "$label$modSuffix",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onDec, enabled = dieSides > 4, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.Remove, contentDescription = null)
            }
            Text(
                text = SwadeDie.formatSides(dieSides),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onInc, enabled = dieSides < 14, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.Add, contentDescription = null)
            }
            IconButton(onClick = onRoll, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.Casino, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.ally_remove_skill_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
