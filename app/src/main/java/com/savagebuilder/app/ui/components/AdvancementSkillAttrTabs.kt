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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeAdvancementEngine
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.model.SwadeSkillDef
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource

internal data class SkillEligibilityItem(
    val skill: SwadeSkillDef,
    val curDie: Int,
    val nextDie: Int?,
    val eligible: Boolean,
    val reason: String?
)

@Composable
internal fun HighSkillRewardTab(
    evalChar: SwadeCharacter,
    selectedSkillId: String?,
    onSelectSkill: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val items = remember(evalChar, query, lang, langCode, locRev, catalogState.revision) {
        catalogState.skills
            .asSequence()
            .filter { skill ->
                query.isBlank() ||
                    skill.name(lang).contains(query, ignoreCase = true) ||
                    skill.linkedAttribute.title(lang).contains(query, ignoreCase = true)
            }
            .map { skill ->
                val cur = evalChar.skillDie(skill.id)
                val maxDie = SwadeCalculator.maxSkillDie(evalChar.ancestryId, skill.id)
                val next = SwadeCalculator.nextDieSides(cur, maxDie)
                val (ok, reason) = SwadeAdvancementEngine.highSkillEligibility(evalChar, skill, lang)
                SkillEligibilityItem(skill, cur, next, ok, reason)
            }
            .sortedWith(
                compareByDescending<SkillEligibilityItem> { it.eligible }
                    .thenBy { it.skill.name(lang) }
            )
            .toList()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("adv_high_skill_list")
    ) {
        item {
            Text(
                text = stringResource(R.string.adv_high_skill_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.adv_skill_search_placeholder),
                testTag = "adv_high_skill_search_input"
            )
        }
        items(items, key = { it.skill.id }, contentType = { "adv_skill_row" }) { entry ->
            SkillAdvanceCard(
                evalChar = evalChar,
                entry = entry,
                sourceBadge = catalogState.itemBadges[entry.skill.id],
                selected = selectedSkillId == entry.skill.id,
                onClick = { onSelectSkill(entry.skill.id) },
                testTag = "adv_high_skill_item_${entry.skill.id}"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TwoLowSkillsRewardTab(
    evalChar: SwadeCharacter,
    selectedSkillIds: List<String>,
    onToggleSkill: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val items = remember(evalChar, query, lang, langCode, locRev, catalogState.revision) {
        catalogState.skills
            .asSequence()
            .filter { skill ->
                query.isBlank() ||
                    skill.name(lang).contains(query, ignoreCase = true) ||
                    skill.linkedAttribute.title(lang).contains(query, ignoreCase = true)
            }
            .map { skill ->
                val cur = evalChar.skillDie(skill.id)
                val maxDie = SwadeCalculator.maxSkillDie(evalChar.ancestryId, skill.id)
                val next = SwadeCalculator.nextDieSides(cur, maxDie)
                val (ok, reason) = SwadeAdvancementEngine.lowSkillEligibility(evalChar, skill, lang)
                SkillEligibilityItem(skill, cur, next, ok, reason)
            }
            .sortedWith(
                compareByDescending<SkillEligibilityItem> { it.eligible }
                    .thenByDescending { it.curDie >= 4 }
                    .thenBy { it.skill.name(lang) }
            )
            .toList()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("adv_low_skill_list")
    ) {
        item {
            Text(
                text = stringResource(R.string.adv_low_skills_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.adv_low_skills_selected_count,
                            selectedSkillIds.size
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("adv_low_skills_counter")
                    )
                    if (selectedSkillIds.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            selectedSkillIds.forEach { sid ->
                                val sName = SwadeCatalog.skillById(sid)?.name(lang) ?: sid
                                FilterChip(
                                    selected = true,
                                    onClick = { onToggleSkill(sid) },
                                    label = { Text(sName) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.adv_skill_search_placeholder),
                testTag = "adv_low_skill_search_input"
            )
        }
        items(items, key = { it.skill.id }, contentType = { "adv_skill_row" }) { entry ->
            SkillAdvanceCard(
                evalChar = evalChar,
                entry = entry,
                sourceBadge = catalogState.itemBadges[entry.skill.id],
                selected = entry.skill.id in selectedSkillIds,
                onClick = { onToggleSkill(entry.skill.id) },
                testTag = "adv_low_skill_item_${entry.skill.id}"
            )
        }
    }
}

@Composable
internal fun SkillAdvanceCard(
    evalChar: SwadeCharacter,
    entry: SkillEligibilityItem,
    sourceBadge: ModuleBadgeInfo? = null,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val lang = LocalAppLanguage.current
    val attrDie = evalChar.attributeDie(entry.skill.linkedAttribute)
    val previewLabel = when {
        entry.curDie < 4 && entry.eligible -> stringResource(R.string.adv_skill_untrained)
        entry.eligible && entry.nextDie != null -> stringResource(
            R.string.adv_skill_step_preview,
            SwadeDie.formatSides(entry.curDie),
            SwadeDie.formatSides(entry.nextDie)
        )
        entry.curDie < 4 -> "—"
        else -> SwadeDie.formatSides(entry.curDie)
    }

    SelectableOptionCard(
        selected = selected,
        enabled = entry.eligible,
        onClick = onClick,
        testTag = testTag
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.skill.name(lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.eligible) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        },
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (sourceBadge != null) {
                        ModuleSourceBadge(badge = sourceBadge)
                    }
                }
                Text(
                    text = stringResource(
                        R.string.adv_skill_linked_attr,
                        entry.skill.linkedAttribute.title(lang),
                        SwadeDie.formatSides(attrDie)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = previewLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (entry.eligible) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                }
            )
        }
        if (!entry.eligible && entry.reason != null) {
            LockReasonRow(reason = entry.reason)
        }
    }
}

@Composable
internal fun AttributeRewardTab(
    evalChar: SwadeCharacter,
    targetStepIndex: Int,
    selectedAttr: SwadeAttribute?,
    onSelectAttr: (SwadeAttribute) -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val (slotAllowed, slotReason) = remember(evalChar, targetStepIndex, lang, langCode, locRev) {
        SwadeAdvancementEngine.canRaiseAttributeOnStep(evalChar, targetStepIndex, lang)
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("adv_attr_list")
    ) {
        item {
            Text(
                text = stringResource(R.string.adv_attr_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!slotAllowed && slotReason != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = slotReason,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        items(SwadeAttribute.entries, key = { it.name }, contentType = { "adv_attr_row" }) { attr ->
            val cur = evalChar.attributeDie(attr)
            val maxDie = SwadeCalculator.maxAttributeDie(evalChar, attr)
            val next = SwadeCalculator.nextDieSides(cur, maxDie)
            val (eligible, reason) = SwadeAdvancementEngine.attributeEligibility(
                evalChar,
                targetStepIndex,
                attr,
                lang
            )
            SelectableOptionCard(
                selected = selectedAttr == attr,
                enabled = eligible,
                onClick = { onSelectAttr(attr) },
                testTag = "adv_attr_item_${attr.name.lowercase()}"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = attr.title(lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (eligible) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        }
                    )
                    Text(
                        text = if (eligible && next != null) {
                            stringResource(
                                R.string.adv_attr_step_preview,
                                SwadeDie.formatSides(cur),
                                SwadeDie.formatSides(next)
                            )
                        } else {
                            SwadeDie.formatSides(cur)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (eligible) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        }
                    )
                }
                if (!eligible && reason != null) {
                    LockReasonRow(reason = reason)
                }
            }
        }
    }
}
