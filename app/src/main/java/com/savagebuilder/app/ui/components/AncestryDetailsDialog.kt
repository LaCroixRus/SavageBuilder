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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AncestrySnapshot
import com.savagebuilder.app.model.SwadeAncestry
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AncestryDetailsDialog(
    ancestry: SwadeAncestry?,
    ancestryId: String,
    halfElfHeritage: String = "human",
    isEmbedded: Boolean = false,
    snapshot: AncestrySnapshot? = null,
    onSaveAsModule: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val title = ancestry?.name(lang) ?: stringResource(
        R.string.module_ancestry_missing_title,
        ancestryId.substringAfter(':')
    )
    val sourceBadge = if (isEmbedded) {
        snapshot?.toModuleBadgeInfo()
    } else {
        catalogState.itemBadges[ancestryId]
    }

    val modifierLabels = if (ancestry != null) {
        buildList {
            if (ancestry.paceModifier != 0) add(stringResource(R.string.ancestry_mod_pace, ancestry.paceModifier))
            if (ancestry.parryModifier != 0) add(stringResource(R.string.ancestry_mod_parry, ancestry.parryModifier))
            if (ancestry.toughnessModifier != 0) add(stringResource(R.string.ancestry_mod_toughness, ancestry.toughnessModifier))
            if (ancestry.naturalArmor > 0) add(stringResource(R.string.ancestry_mod_armor, ancestry.naturalArmor))
            if (ancestry.sizeModifier != 0) add(stringResource(R.string.ancestry_mod_size, ancestry.sizeModifier))
            if (ancestry.persuasionModifier != 0) add(stringResource(R.string.ancestry_mod_persuasion, ancestry.persuasionModifier))
            if (ancestry.bonusEdges > 0) add(stringResource(R.string.ancestry_mod_bonus_edges, ancestry.bonusEdges))
            if (ancestry.runningDieModifier != 0) add(stringResource(R.string.ancestry_mod_running_die, ancestry.runningDieModifier))
            ancestry.attributeStarts.forEach { (attr, die) ->
                add(stringResource(R.string.ancestry_mod_attr_start, attr.title(lang), die))
            }
            ancestry.attributeMaxOverrides.forEach { (attr, die) ->
                add(stringResource(R.string.ancestry_mod_attr_max, attr.title(lang), die))
            }
            ancestry.attributePenalties.forEach { (attr, penalty) ->
                val signed = if (penalty > 0) -penalty else penalty
                add(stringResource(R.string.ancestry_mod_attr_penalty, attr.title(lang), signed))
            }
            ancestry.skillStarts.forEach { (skillId, die) ->
                val skillName = SwadeCatalog.skillById(skillId)?.name(lang) ?: skillId.substringAfter(':')
                add(stringResource(R.string.ancestry_mod_skill_start, skillName, die))
            }
            ancestry.skillModifiers.forEach { (skillId, mod) ->
                val skillName = SwadeCatalog.skillById(skillId)?.name(lang) ?: skillId.substringAfter(':')
                add(stringResource(R.string.ancestry_mod_skill_mod, skillName, mod))
            }
            ancestry.racialEdgeIds.forEach { edgeId ->
                val edgeName = SwadeCatalog.edgeById(edgeId)?.name(lang) ?: edgeId.substringAfter(':')
                add(stringResource(R.string.ancestry_mod_racial_edge, edgeName))
            }
            ancestry.racialHindranceIds.forEach { hindranceId ->
                val hindranceName = SwadeCatalog.hindranceById(hindranceId)?.name(lang) ?: hindranceId.substringAfter(':')
                add(stringResource(R.string.ancestry_mod_racial_hindrance, hindranceName))
            }
            ancestry.racialPowerIds.forEach { powerId ->
                val powerName = SwadeCatalog.powerById(powerId)?.name(lang) ?: powerId.substringAfter(':')
                add(stringResource(R.string.ancestry_mod_racial_power, powerName))
            }
        }
    } else {
        emptyList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("ancestry_details_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (sourceBadge != null || ancestry == null || isEmbedded) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isEmbedded) {
                            EmbeddedAncestryBadge()
                        }
                        if (sourceBadge != null) {
                            ModuleSourceBadge(badge = sourceBadge)
                        } else if (ancestry == null) {
                            DisabledModuleBadge()
                        }
                    }
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (ancestry == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.ancestry_details_missing_warning, ancestryId),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else {
                    if (isEmbedded) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.ancestry_embedded_readonly_banner),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (onSaveAsModule != null) {
                                    Button(
                                        onClick = onSaveAsModule,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("ancestry_save_as_module_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Extension,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.ancestry_save_as_module_button))
                                    }
                                }
                            }
                        }
                    }
                    if (ancestry.hasHeritageChoice) {
                        val heritageLabel = if (halfElfHeritage == "elven") {
                            stringResource(R.string.traits_racial_elven)
                        } else {
                            stringResource(R.string.traits_racial_human)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            shape = CutCornerShape(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ancestry_details_heritage_label, heritageLabel),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val summaryText = ancestry.summary(lang)
                    if (summaryText.isNotBlank()) {
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (modifierLabels.isNotEmpty()) {
                        ArtDecoChevronDivider()
                        Text(
                            text = stringResource(R.string.ancestry_details_modifiers_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("ancestry_details_modifiers_row")
                        ) {
                            modifierLabels.forEach { label ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CutCornerShape(6.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    ArtDecoChevronDivider()
                    Text(
                        text = stringResource(R.string.ancestry_details_abilities_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (ancestry.abilities.isEmpty()) {
                        Text(
                            text = stringResource(R.string.ancestry_details_no_abilities),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ancestry.abilities.forEachIndexed { idx, ability ->
                                val abilityTitle = if (
                                    ability.abilityId == "swade_core:ability_grant_hindrance" &&
                                    ability.targetId != null
                                ) {
                                    SwadeCatalog.hindranceById(ability.targetId)?.name(lang)
                                        ?: ability.name(ancestry.id, idx, lang)
                                } else {
                                    ability.name(ancestry.id, idx, lang)
                                }
                                val abilityDesc = ability.description(ancestry.id, idx, lang)
                                val accentColor = when (ability.polarity.lowercase()) {
                                    "negative", "minus" -> MaterialTheme.colorScheme.error
                                    "positive", "plus" -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                                    shape = CutCornerShape(8.dp),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ancestry_ability_card_$idx")
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Text(
                                            text = abilityTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accentColor
                                        )
                                        if (abilityDesc.isNotBlank()) {
                                            Text(
                                                text = abilityDesc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        val damageText = ability.naturalWeaponDamage(ancestry.id, idx, lang)
                                        if (!damageText.isNullOrBlank()) {
                                            Text(
                                                text = damageText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        if (ability.customEffects.isNotEmpty()) {
                                            Text(
                                                text = ability.customEffects.joinToString(" • ") {
                                                    val sign = if (it.operator == "add" && it.value >= 0) "+" else ""
                                                    "${it.key}: $sign${it.value.let { v -> if (v % 1.0 == 0.0) v.toInt().toString() else v.toString() }}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("ancestry_details_close_button")
            ) {
                Text(stringResource(R.string.common_close))
            }
        }
    )
}
