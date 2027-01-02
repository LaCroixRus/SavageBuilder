package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomTraitModuleBuilder
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.StatEffect
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource
import java.util.Locale

@Composable
internal fun ThirdPartyBadgePreviewRow(title: String) {
    val previewBadge = remember {
        ModuleBadgeInfo(
            moduleId = "preview_3rd",
            moduleName = "3rd Party",
            badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
            badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
            ArtDecoSectionHeader(title = title)
        }
        ModuleSourceBadge(badge = previewBadge)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatEffectsEditorSection(
    effects: SnapshotStateList<StatEffect>,
    defaultDelta: Int,
    tagPrefix: String,
    labelText: String = stringResource(R.string.custom_trait_effects_label),
    showTopDivider: Boolean = true
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()

    var selectedStatKey by remember { mutableStateOf("derived:pace") }
    var selectedStatDelta by remember(defaultDelta) { mutableIntStateOf(defaultDelta) }
    var showStatPicker by remember { mutableStateOf(false) }

    val statPace = stringResource(R.string.custom_stat_pace)
    val statParry = stringResource(R.string.custom_stat_parry)
    val statToughness = stringResource(R.string.custom_stat_toughness)
    val statArmor = stringResource(R.string.custom_stat_armor)
    val statPersuasion = stringResource(R.string.custom_stat_persuasion)
    val statSkillFmt = stringResource(R.string.custom_stat_skill_item)

    val statOptions = remember(
        catalogState.revision,
        lang,
        langCode,
        locRev,
        statPace,
        statParry,
        statToughness,
        statArmor,
        statPersuasion,
        statSkillFmt
    ) {
        buildList {
            add("derived:pace" to statPace)
            add("derived:parry" to statParry)
            add("derived:toughness" to statToughness)
            add("derived:armor" to statArmor)
            add("derived:persuasion" to statPersuasion)
            catalogState.skills.forEach { sk ->
                add("skill:${sk.id}" to String.format(Locale.ROOT, statSkillFmt, sk.name(lang)))
            }
        }
    }

    if (showTopDivider) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    }

    Text(
        text = labelText,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )

    if (effects.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            effects.forEachIndexed { idx, eff ->
                val summary = CustomTraitModuleBuilder.formatStatEffects(listOf(eff), lang)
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
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${tagPrefix}_remove_effect_$idx")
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
                .testTag("${tagPrefix}_stat_picker_btn")
        ) {
            Text(
                text = activeLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    val next = selectedStatDelta - 1
                    selectedStatDelta = if (next == 0) -1 else next.coerceIn(-4, 6)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${tagPrefix}_effect_dec")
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
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${tagPrefix}_effect_inc")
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
                .testTag("${tagPrefix}_add_effect_btn")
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
