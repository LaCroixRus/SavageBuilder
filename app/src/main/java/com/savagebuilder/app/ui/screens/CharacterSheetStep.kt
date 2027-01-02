package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.ui.components.ArmorBodyDiagramCard
import com.savagebuilder.app.ui.components.ArtDecoChevronDivider
import com.savagebuilder.app.ui.components.ArtDecoFramedCard
import com.savagebuilder.app.ui.components.ArtDecoOctagonShape
import com.savagebuilder.app.ui.components.ArtDecoSectionHeader
import com.savagebuilder.app.ui.components.DerivedStatTile
import com.savagebuilder.app.ui.components.DieBadge
import com.savagebuilder.app.ui.components.DisabledModuleBadge
import com.savagebuilder.app.ui.components.EmbeddedAncestryBadge
import com.savagebuilder.app.ui.components.ModuleSourceBadge
import com.savagebuilder.app.ui.components.SheetSummaryRow
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.viewmodel.BuilderViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterSheetStep(
    character: SwadeCharacter,
    viewModel: BuilderViewModel
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val ancestry = remember(character.ancestryId, character.ancestrySnapshot?.contentHash, character.useEmbeddedAncestrySnapshot, catalogState.revision) {
        SwadeCatalog.effectiveAncestryOrNull(character)
    }
    val isAncestryEmbedded = remember(character.ancestryId, character.ancestrySnapshot?.contentHash, character.useEmbeddedAncestrySnapshot, catalogState.revision) {
        SwadeCatalog.isUsingEmbeddedAncestry(character)
    }
    val ancestryLabel = ancestry?.name(lang) ?: stringResource(
        R.string.module_ancestry_missing_title,
        character.ancestryId.substringAfter(':')
    )
    val ancestryBadge = if (isAncestryEmbedded) {
        character.ancestrySnapshot?.toModuleBadgeInfo()
    } else {
        catalogState.itemBadges[character.ancestryId]
    }
    val rank = remember(character.rank) { SwadeRank.fromId(character.rank) }
    val derived = remember(character, catalogState.revision) { SwadeCalculator.calculateDerivedStats(character) }
    val budget = remember(character, catalogState.revision) { SwadeCalculator.calculateBudget(character) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.builder_preview_banner),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Dossier Header Card
        item {
            ArtDecoFramedCard(
                showSunburst = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.img_crest_emblem),
                            contentDescription = stringResource(R.string.builder_crest_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(ArtDecoOctagonShape)
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, ArtDecoOctagonShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = character.name.ifBlank { stringResource(R.string.common_unnamed_hero) },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = buildString {
                                        append("$ancestryLabel • ${rank.title(lang)}")
                                        if (character.concept.isNotBlank()) append(" • ${character.concept}")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                if (ancestryBadge != null) {
                                    ModuleSourceBadge(
                                        badge = ancestryBadge,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                                when {
                                    isAncestryEmbedded -> EmbeddedAncestryBadge(
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                    ancestry == null -> DisabledModuleBadge(
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    ArtDecoChevronDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DerivedStatTile(
                            title = stringResource(R.string.sheet_stat_pace),
                            value = "${derived.pace}",
                            modifier = Modifier.weight(1f)
                        )
                        DerivedStatTile(
                            title = stringResource(R.string.sheet_stat_parry),
                            value = "${derived.parry}",
                            modifier = Modifier.weight(1f)
                        )
                        DerivedStatTile(
                            title = stringResource(R.string.sheet_stat_toughness),
                            value = "${derived.toughness}",
                            subtitle = stringResource(R.string.sheet_stat_armor_sub, derived.armor),
                            modifier = Modifier.weight(1f)
                        )
                        if (derived.maxPowerPoints > 0) {
                            val remainingPp = (derived.maxPowerPoints - character.powerPointsUsed.toInt()).coerceAtLeast(0)
                            DerivedStatTile(
                                title = stringResource(R.string.sheet_stat_pp_short),
                                value = "$remainingPp/${derived.maxPowerPoints}",
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (derived.isOverloaded) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.builder_preview_overload),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Attributes & Skills Tap-to-Roll
        item {
            ArtDecoFramedCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArtDecoSectionHeader(
                        title = stringResource(R.string.builder_preview_roll_hint)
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
                                    .testTag("roll_attr_${attr.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "${attr.title(lang)}$attrModLabel",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    DieBadge(dieSides = die, highlighted = true)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.sheet_learned_skills),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val learnedSkills = remember(character.ancestryId, character.edgeIds, character.skills, catalogState.revision) {
                            catalogState.skills.filter { character.skillDie(it.id) >= 4 }
                        }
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
                                    .testTag("roll_skill_${skill.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "${skill.name(lang)}$modLabel",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    catalogState.itemBadges[skill.id]?.let { badge ->
                                        ModuleSourceBadge(badge = badge)
                                    }
                                    DieBadge(dieSides = die)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Hindrances, Edges, Gear Summary
        item {
            ArtDecoFramedCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArtDecoSectionHeader(
                        title = stringResource(R.string.builder_preview_summary_title)
                    )

                    val heritageSuffix = if (ancestry?.hasHeritageChoice == true) {
                        stringResource(
                            if (character.halfElfHeritage == "elven") R.string.builder_preview_heritage_elven
                            else R.string.builder_preview_heritage_human
                        )
                    } else ""
                    SheetSummaryRow(
                        label = stringResource(R.string.builder_preview_racial_abilities) + heritageSuffix,
                        value = ancestry?.abilities?.mapIndexed { idx, ab -> ab.name(ancestry.id, idx, lang) }?.joinToString("; ").orEmpty()
                    )
                    val noneText = stringResource(R.string.common_none)
                    val snapHash = character.traitSnapshots?.contentHash
                    val useEmbeddedIds = character.traitSnapshots?.useEmbeddedIds
                    val allHindrancesText = remember(
                        character.ancestryId,
                        character.hindrances,
                        snapHash,
                        useEmbeddedIds,
                        noneText,
                        lang,
                        langCode,
                        locRev,
                        catalogState.revision
                    ) {
                        SwadeCalculator.effectiveHindranceIds(character)
                            .mapNotNull { SwadeCatalog.resolveHindrance(character, it) }
                            .joinToString(", ") { "${it.name(lang)} (${it.level.title(lang)})" }
                            .ifBlank { noneText }
                    }
                    SheetSummaryRow(
                        label = stringResource(R.string.builder_budget_hindrances),
                        value = allHindrancesText
                    )
                    val allEdgesText = remember(
                        character.ancestryId,
                        character.edgeIds,
                        snapHash,
                        useEmbeddedIds,
                        noneText,
                        lang,
                        langCode,
                        locRev,
                        catalogState.revision
                    ) {
                        SwadeCalculator.effectiveEdgeIds(character)
                            .mapNotNull { SwadeCatalog.resolveEdge(character, it)?.name(lang) }
                            .joinToString(", ")
                            .ifBlank { noneText }
                    }
                    SheetSummaryRow(
                        label = stringResource(R.string.builder_budget_edges),
                        value = allEdgesText
                    )
                    val emptyText = stringResource(R.string.common_empty)
                    val gearValueText = remember(character.gearIds, emptyText, lang, langCode, locRev, catalogState.revision) {
                        val counts = character.gearIds
                            .mapNotNull { SwadeCatalog.resolveGear(character, it) }
                            .groupingBy { it }
                            .eachCount()
                        if (counts.isEmpty()) emptyText else {
                            counts.entries.joinToString(", ") { (g, c) ->
                                val gearName = g.name(lang)
                                if (c > 1) "$gearName ×$c" else gearName
                            }
                        }
                    }
                    SheetSummaryRow(
                        label = stringResource(
                            R.string.builder_preview_gear_label,
                            budget.wealthSpent,
                            budget.startingWealth,
                            "%.1f".format(Locale.US, budget.totalWeight),
                            "%.0f".format(Locale.US, budget.loadLimit)
                        ),
                        value = gearValueText
                    )
                }
            }
        }

        // Armor Visualization placed after Gear
        item {
            ArmorBodyDiagramCard(
                character = character,
                derived = derived,
                catalogState = catalogState
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
