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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearRequirementWarning
import com.savagebuilder.app.model.GearSortOption
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeGearDef
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import java.util.Locale

fun filterAndSortCatalogGear(
    searchQuery: String,
    selectedCategory: GearCategory?,
    selectedGroup: String?,
    showOwnedOnly: Boolean,
    sortOption: GearSortOption,
    ownedSnapshot: Map<String, Int>,
    lang: AppLanguage
): List<SwadeGearDef> {
    val q = searchQuery.trim().lowercase(Locale.ROOT)
    val filtered = SwadeCatalog.gear.filter { item ->
        val matchesCat = selectedCategory == null || item.category == selectedCategory
        val matchesGroup = selectedGroup == null || item.groupRu == selectedGroup
        val matchesOwned = !showOwnedOnly || (ownedSnapshot[item.id] ?: 0) > 0
        val matchesSearch = q.isEmpty() ||
            item.name(lang).lowercase(Locale.ROOT).contains(q) ||
            item.nameRu.lowercase(Locale.ROOT).contains(q) ||
            item.nameEn.lowercase(Locale.ROOT).contains(q) ||
            item.group(lang).lowercase(Locale.ROOT).contains(q) ||
            item.description(lang).lowercase(Locale.ROOT).contains(q)
        matchesCat && matchesGroup && matchesOwned && matchesSearch
    }
    return filtered.sortedWith { a, b ->
        val aOwned = (ownedSnapshot[a.id] ?: 0) > 0
        val bOwned = (ownedSnapshot[b.id] ?: 0) > 0
        if (aOwned != bOwned) {
            return@sortedWith if (aOwned) -1 else 1
        }
        when (sortOption) {
            GearSortOption.DEFAULT -> 0
            GearSortOption.NAME -> a.name(lang).compareTo(b.name(lang), ignoreCase = true)
            GearSortOption.PRICE_ASC -> {
                val cmp = a.cost.compareTo(b.cost)
                if (cmp != 0) cmp else a.name(lang).compareTo(b.name(lang), ignoreCase = true)
            }
            GearSortOption.PRICE_DESC -> {
                val cmp = b.cost.compareTo(a.cost)
                if (cmp != 0) cmp else a.name(lang).compareTo(b.name(lang), ignoreCase = true)
            }
            GearSortOption.WEIGHT_ASC -> {
                val cmp = a.weightKg.compareTo(b.weightKg)
                if (cmp != 0) cmp else a.name(lang).compareTo(b.name(lang), ignoreCase = true)
            }
            GearSortOption.WEIGHT_DESC -> {
                val cmp = b.weightKg.compareTo(a.weightKg)
                if (cmp != 0) cmp else a.name(lang).compareTo(b.name(lang), ignoreCase = true)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GearCatalogCard(
    item: SwadeGearDef,
    count: Int,
    warning: GearRequirementWarning,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    showPrice: Boolean = true,
    alwaysShowRemoveButton: Boolean = false,
    canRemove: Boolean = count > 0,
    ownedRoundsHint: String? = null,
    addContentDescription: String = stringResource(R.string.builder_gear_add_cd),
    removeContentDescription: String = stringResource(R.string.builder_gear_remove_cd),
    cardTestTag: String? = null,
    addTestTag: String = "gear_add_${item.id}",
    removeTestTag: String = "gear_remove_${item.id}",
    sourceBadge: ModuleBadgeInfo? = null,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val resolvedBadge = sourceBadge ?: catalogState.itemBadges[item.id]
    val statBadges = rememberGearStatBadges(item)
    val hasWarning = warning.hasAnyWarning

    val borderColor = when {
        count > 0 -> MaterialTheme.colorScheme.primary
        hasWarning -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (count > 0) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(1.dp, borderColor),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .then(if (cardTestTag != null) Modifier.testTag(cardTestTag) else Modifier)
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
                        text = item.name(lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (resolvedBadge != null) {
                        ModuleSourceBadge(badge = resolvedBadge)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val ammoPackSuffix = if (item.category == GearCategory.AMMO) {
                        stringResource(R.string.inv_shop_ammo_pack_fmt, SwadeAmmoRules.ammoPackSize(item.id))
                    } else {
                        ""
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CutCornerShape(4.dp)
                    ) {
                        val costWeightText = if (showPrice) {
                            stringResource(
                                R.string.gear_cost_weight_format,
                                item.cost,
                                formatInventoryWeight(item.weightKg)
                            ) + ammoPackSuffix
                        } else {
                            stringResource(
                                R.string.gear_weight_only_format,
                                formatInventoryWeight(item.weightKg)
                            ) + ammoPackSuffix
                        }
                        Text(
                            text = costWeightText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (!ownedRoundsHint.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CutCornerShape(4.dp)
                        ) {
                            Text(
                                text = ownedRoundsHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val groupLabel = item.group(lang)
                    if (groupLabel.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            shape = CutCornerShape(4.dp)
                        ) {
                            Text(
                                text = groupLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    statBadges.forEach { (badge, isMinStrBadge) ->
                        val isErrorBadge = isMinStrBadge && warning.minStrMissing
                        Surface(
                            color = if (isErrorBadge) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = CutCornerShape(4.dp)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isErrorBadge) FontWeight.Bold else FontWeight.Normal,
                                color = if (isErrorBadge) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (hasWarning) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        shape = CutCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gear_warning_${item.id}")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            if (warning.minStrMissing && warning.requiredMinStr != null) {
                                GearWarningLine(
                                    text = stringResource(
                                        R.string.gear_warn_min_str,
                                        warning.requiredMinStr,
                                        warning.currentStrLabel
                                    )
                                )
                            }
                            if (warning.untrainedSkillName != null) {
                                GearWarningLine(
                                    text = stringResource(
                                        R.string.gear_warn_untrained_skill,
                                        warning.untrainedSkillName
                                    )
                                )
                            }
                        }
                    }
                }

                val desc = item.description(lang)
                if (desc.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (alwaysShowRemoveButton || count > 0) {
                    IconButton(
                        onClick = onRemove,
                        enabled = canRemove,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag(removeTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = removeContentDescription
                        )
                    }
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (count > 0) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(
                    onClick = onAdd,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(addTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = addContentDescription
                    )
                }
            }
        }
    }
}

@Composable
private fun GearWarningLine(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun rememberGearStatBadges(item: SwadeGearDef): List<Pair<String, Boolean>> {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val context = LocalContext.current
    return remember(item, lang, langCode, locRev, context) {
        buildList {
            item.damage(lang)?.let {
                add(com.savagebuilder.app.data.LocalizationCatalog.getString(context, langCode, R.string.gear_badge_damage, it) to false)
            }
            item.range(lang)?.let {
                add(com.savagebuilder.app.data.LocalizationCatalog.getString(context, langCode, R.string.gear_badge_range, it) to false)
            }
            item.ap?.let {
                add(com.savagebuilder.app.data.LocalizationCatalog.getString(context, langCode, R.string.gear_badge_ap, it) to false)
            }
            item.rof?.let {
                add(com.savagebuilder.app.data.LocalizationCatalog.getString(context, langCode, R.string.gear_badge_rof, it) to false)
            }
            item.shots?.let {
                add(com.savagebuilder.app.data.LocalizationCatalog.getString(context, langCode, R.string.gear_badge_shots, it) to false)
            }
            if (item.armorBonus > 0) {
                add(com.savagebuilder.app.data.LocalizationCatalog.getString(context, langCode, R.string.gear_badge_armor, item.armorBonus) to false)
            }
            if (item.parryBonus > 0) {
                add(com.savagebuilder.app.data.LocalizationCatalog.getString(context, langCode, R.string.gear_badge_parry, item.parryBonus) to false)
            }
            item.coverage(lang)?.let {
                add(com.savagebuilder.app.data.LocalizationCatalog.getString(context, langCode, R.string.gear_badge_coverage, it) to false)
            }
            item.handedness?.let { add(it.shortLabel(lang) to false) }
            item.minStr?.let {
                add(com.savagebuilder.app.data.LocalizationCatalog.getString(context, langCode, R.string.gear_badge_min_str, it) to true)
            }
        }
    }
}
