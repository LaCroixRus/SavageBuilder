package com.savagebuilder.app.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomAbilityDraft
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.StatEffect
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeRaceConstructorEngine
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomAbilityModuleEditorDialog(
    initialDraft: CustomAbilityDraft? = null,
    forceEditTitle: Boolean = false,
    onConfirm: (CustomAbilityDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val isEditing = forceEditTitle || initialDraft?.moduleId != null

    var name by remember(initialDraft?.moduleId, initialDraft?.name) {
        mutableStateOf(initialDraft?.name.orEmpty())
    }
    var description by remember(initialDraft?.moduleId, initialDraft?.description) {
        mutableStateOf(initialDraft?.description.orEmpty())
    }
    var polarity by remember(initialDraft?.moduleId, initialDraft?.polarity) {
        mutableStateOf(initialDraft?.polarity ?: "positive")
    }
    var costMagnitude by remember(initialDraft?.moduleId, initialDraft?.costMagnitude) {
        mutableIntStateOf(initialDraft?.costMagnitude ?: 1)
    }
    var maxRepeats by remember(initialDraft?.moduleId, initialDraft?.maxRepeats) {
        mutableStateOf<Int?>(if (initialDraft != null) initialDraft.maxRepeats else 1)
    }
    val effects = remember(initialDraft?.moduleId, initialDraft?.effects) {
        mutableStateListOf<StatEffect>().apply {
            initialDraft?.effects?.let { addAll(it) }
        }
    }

    var selectedStatKey by remember { mutableStateOf("derived:pace") }
    var selectedStatDelta by remember { mutableIntStateOf(1) }

    val statPace = stringResource(R.string.custom_stat_pace)
    val statToughness = stringResource(R.string.custom_stat_toughness)
    val statNaturalArmor = stringResource(R.string.custom_stat_natural_armor)
    val statParry = stringResource(R.string.custom_stat_parry)
    val statPersuasion = stringResource(R.string.custom_stat_persuasion)
    val statSkillFmt = stringResource(R.string.custom_stat_skill_item)

    val statOptions = remember(
        catalogState.revision,
        lang,
        langCode,
        locRev,
        statPace,
        statToughness,
        statNaturalArmor,
        statParry,
        statPersuasion,
        statSkillFmt
    ) {
        buildList {
            add("derived:pace" to statPace)
            add("derived:toughness" to statToughness)
            add("derived:armor" to statNaturalArmor)
            add("derived:parry" to statParry)
            add("derived:persuasion" to statPersuasion)
            catalogState.skills.forEach { sk ->
                add("skill:${sk.id}" to String.format(Locale.ROOT, statSkillFmt, sk.name(lang)))
            }
        }
    }
    var showStatPicker by remember { mutableStateOf(false) }

    val previewBadge = remember {
        ModuleBadgeInfo(
            moduleId = "preview_3rd_ability",
            moduleName = "3rd Party",
            badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
            badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX
        )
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
                .heightIn(max = 700.dp)
                .testTag("custom_racial_ability_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        ArtDecoSectionHeader(
                            title = stringResource(
                                if (isEditing) R.string.race_ctor_custom_dialog_edit_title
                                else R.string.race_ctor_custom_dialog_title
                            )
                        )
                    }
                    ModuleSourceBadge(badge = previewBadge)
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.race_ctor_custom_polarity_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = polarity == "positive",
                            onClick = {
                                polarity = "positive"
                                if (selectedStatDelta < 0) selectedStatDelta = -selectedStatDelta
                            },
                            label = { Text(stringResource(R.string.race_ctor_custom_positive)) },
                            modifier = Modifier.testTag("custom_ab_positive_chip")
                        )
                        FilterChip(
                            selected = polarity == "negative",
                            onClick = {
                                polarity = "negative"
                                if (selectedStatDelta > 0) selectedStatDelta = -selectedStatDelta
                            },
                            label = { Text(stringResource(R.string.race_ctor_custom_negative)) },
                            modifier = Modifier.testTag("custom_ab_negative_chip")
                        )
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text(stringResource(R.string.race_ctor_custom_name_label)) },
                        placeholder = { Text(stringResource(R.string.race_ctor_custom_name_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_ab_name_input")
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(300) },
                        label = { Text(stringResource(R.string.race_ctor_custom_desc_label)) },
                        placeholder = { Text(stringResource(R.string.race_ctor_custom_desc_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_ab_desc_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val signed = if (polarity == "negative") "−$costMagnitude" else "+$costMagnitude"
                        Text(
                            text = stringResource(R.string.race_ctor_custom_cost_label, signed),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (costMagnitude > 1) costMagnitude-- },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("custom_ab_cost_dec")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = stringResource(R.string.common_decrease)
                                )
                            }
                            Text(
                                text = signed,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { if (costMagnitude < 10) costMagnitude++ },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("custom_ab_cost_inc")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.common_increase)
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.race_ctor_custom_limit_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "1", 2 to "2", 3 to "3", null to stringResource(R.string.race_ctor_limit_unlimited)).forEach { (lim, lbl) ->
                            FilterChip(
                                selected = maxRepeats == lim,
                                onClick = { maxRepeats = lim },
                                label = { Text(lbl) },
                                modifier = Modifier.testTag("custom_ab_limit_${lim ?: "u"}")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    Text(
                        text = stringResource(R.string.race_ctor_custom_bonuses_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (effects.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            effects.forEachIndexed { idx, eff ->
                                val summary = SwadeRaceConstructorEngine.formatEffectsSummary(listOf(eff), lang)
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = CutCornerShape(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                                    ) {
                                        Text(
                                            text = summary.ifBlank { eff.key },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        IconButton(
                                            onClick = { effects.removeAt(idx) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = stringResource(R.string.common_delete),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val activeLabel = statOptions.firstOrNull { it.first == selectedStatKey }?.second ?: selectedStatKey
                        OutlinedButton(
                            onClick = { showStatPicker = !showStatPicker },
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(activeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val next = selectedStatDelta - 1
                                    selectedStatDelta = if (next == 0) -1 else next.coerceIn(-4, 6)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = stringResource(R.string.common_decrease)
                                )
                            }
                            Text(
                                text = if (selectedStatDelta > 0) "+$selectedStatDelta" else "$selectedStatDelta",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = {
                                    val next = selectedStatDelta + 1
                                    selectedStatDelta = if (next == 0) 1 else next.coerceIn(-4, 6)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.common_increase)
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (selectedStatDelta != 0) {
                                    effects.add(
                                        StatEffect(
                                            key = selectedStatKey,
                                            operator = "add",
                                            value = selectedStatDelta.toDouble()
                                        )
                                    )
                                }
                            },
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("custom_ab_add_effect_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.common_add),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (showStatPicker) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                            ) {
                                items(statOptions, key = { it.first }, contentType = { "stat_option_chip" }) { (key, label) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedStatKey = key
                                                showStatPicker = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 12.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (key == selectedStatKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(
                                CustomAbilityDraft(
                                    moduleId = initialDraft?.moduleId,
                                    name = name.trim(),
                                    description = description.trim(),
                                    polarity = polarity,
                                    costMagnitude = costMagnitude,
                                    maxRepeats = maxRepeats,
                                    effects = effects.toList()
                                )
                            )
                        },
                        enabled = name.trim().isNotBlank(),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("custom_ab_confirm_btn")
                    ) {
                        Text(stringResource(R.string.common_save))
                    }
                }
            }
        }
    }
}
