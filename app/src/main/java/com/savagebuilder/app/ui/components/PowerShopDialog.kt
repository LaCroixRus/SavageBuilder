package com.savagebuilder.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.data.LocalizationCatalogState
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeMagicRules
import com.savagebuilder.app.model.SwadePowerDef
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import kotlinx.coroutines.delay
import java.util.Locale

private enum class PowerShopSort(val tag: String, @param:StringRes val labelRes: Int) {
    DEFAULT("default", R.string.power_shop_sort_default),
    NAME("name", R.string.power_shop_sort_name),
    RANK("rank", R.string.power_shop_sort_rank),
    PP_ASC("pp_asc", R.string.power_shop_sort_pp_asc),
    PP_DESC("pp_desc", R.string.power_shop_sort_pp_desc)
}

@Composable
fun PowerShopDialog(
    character: SwadeCharacter,
    onTogglePower: (SwadePowerDef) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var rankFilter by remember { mutableStateOf<SwadeRank?>(null) }
    var sortOption by remember { mutableStateOf(PowerShopSort.DEFAULT) }

    val charRank = remember(character.rank) { SwadeRank.fromId(character.rank) }
    val innatePowerIds = remember(character.ancestryId, catalogState.revision) {
        SwadeMagicRules.autoGrantedPowerIds(character)
    }
    val learnedIds = remember(character.powerIds, innatePowerIds) {
        (character.powerIds + innatePowerIds).toSet()
    }
    val powerLimit = remember(character, catalogState.revision) { SwadeMagicRules.powerLimit(character) }

    val latestLearnedIds by rememberUpdatedState(learnedIds)
    var sortLearnedIdsSnapshot by remember { mutableStateOf(learnedIds) }
    var powerEditTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(searchQuery, rankFilter, sortOption) {
        sortLearnedIdsSnapshot = latestLearnedIds
    }

    LaunchedEffect(powerEditTick) {
        if (powerEditTick > 0) {
            delay(2500L)
            sortLearnedIdsSnapshot = latestLearnedIds
        }
    }

    val filteredPowers = remember(
        searchQuery,
        rankFilter,
        sortOption,
        sortLearnedIdsSnapshot,
        lang,
        langCode,
        locRev,
        catalogState.revision
    ) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        val base = catalogState.powers.filter { power ->
            val matchesQuery = q.isEmpty() ||
                power.name(lang).lowercase(Locale.ROOT).contains(q) ||
                power.nameRu.lowercase(Locale.ROOT).contains(q) ||
                power.nameEn.lowercase(Locale.ROOT).contains(q) ||
                power.requirements(lang).lowercase(Locale.ROOT).contains(q) ||
                power.summary(lang).lowercase(Locale.ROOT).contains(q) ||
                power.description(lang).lowercase(Locale.ROOT).contains(q)

            val matchesRank = rankFilter == null || power.rank == rankFilter
            matchesQuery && matchesRank
        }

        val learnedFirst = compareBy<SwadePowerDef> { if (it.id in sortLearnedIdsSnapshot) 0 else 1 }
        val comparator = when (sortOption) {
            PowerShopSort.DEFAULT -> learnedFirst
            PowerShopSort.NAME -> learnedFirst.thenBy { it.name(lang).lowercase(Locale.ROOT) }
            PowerShopSort.RANK -> learnedFirst
                .thenBy { it.rank.ordinal }
                .thenBy { it.name(lang).lowercase(Locale.ROOT) }
            PowerShopSort.PP_ASC -> learnedFirst
                .thenBy { it.ppCost }
                .thenBy { it.name(lang).lowercase(Locale.ROOT) }
            PowerShopSort.PP_DESC -> learnedFirst
                .thenByDescending { it.ppCost }
                .thenBy { it.name(lang).lowercase(Locale.ROOT) }
        }
        base.sortedWith(comparator)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("power_shop_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.power_shop_title, catalogState.powers.size))
                Text(
                    text = stringResource(
                        R.string.power_shop_subtitle,
                        charRank.title(lang),
                        learnedIds.size,
                        powerLimit
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (learnedIds.size > powerLimit) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(
                                R.string.power_shop_limit_warn,
                                learnedIds.size,
                                powerLimit
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.common_clear_search)
                                )
                            }
                        }
                    },
                    placeholder = { Text(stringResource(R.string.power_shop_search_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("power_shop_search_input")
                )

                // Rank filter row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = rankFilter == null,
                            onClick = { rankFilter = null },
                            label = { Text(stringResource(R.string.common_all)) }
                        )
                    }
                    items(SwadeRank.entries.filter { it != SwadeRank.LEGENDARY }, key = { it.id }, contentType = { "rank_chip" }) { r ->
                        FilterChip(
                            selected = rankFilter == r,
                            onClick = { rankFilter = if (rankFilter == r) null else r },
                            label = { Text(r.title(lang)) },
                            modifier = Modifier.testTag("power_shop_rank_${r.id}")
                        )
                    }
                }

                // Sort row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PowerShopSort.entries, key = { it.name }, contentType = { "sort_chip" }) { opt ->
                        FilterChip(
                            selected = sortOption == opt,
                            onClick = { sortOption = opt },
                            label = { Text(stringResource(opt.labelRes)) },
                            modifier = Modifier.testTag("power_shop_sort_${opt.tag}")
                        )
                    }
                }

                if (filteredPowers.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.power_shop_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .testTag("power_shop_list")
                    ) {
                        items(filteredPowers, key = { it.id }, contentType = { "power_card" }) { power ->
                            val isLearned = power.id in learnedIds
                            val isRankAllowed = charRank.ordinal >= power.rank.ordinal
                            PowerShopItemCard(
                                power = power,
                                sourceBadge = catalogState.itemBadges[power.id],
                                isLearned = isLearned,
                                isRankAllowed = isRankAllowed,
                                onToggle = {
                                    onTogglePower(power)
                                    powerEditTick++
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_done))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PowerShopItemCard(
    power: SwadePowerDef,
    sourceBadge: ModuleBadgeInfo?,
    isLearned: Boolean,
    isRankAllowed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    var spoilerExpanded by remember(power.id) { mutableStateOf(false) }

    Surface(
        color = when {
            isLearned -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            !isRankAllowed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (isLearned) 1.5.dp else 1.dp,
            color = when {
                isLearned -> MaterialTheme.colorScheme.primary
                !isRankAllowed -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("power_shop_item_${power.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(10.dp)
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
                            text = power.name(lang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isRankAllowed || isLearned) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (sourceBadge != null) {
                            ModuleSourceBadge(badge = sourceBadge)
                        }
                    }
                    if (langCode != LocalizationCatalogState.DEFAULT_LANGUAGE_CODE && power.nameEn.isNotBlank()) {
                        Text(
                            text = power.nameEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (isLearned) {
                    Button(
                        onClick = onToggle,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("power_shop_toggle_${power.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.power_shop_btn_learned))
                    }
                } else if (isRankAllowed) {
                    OutlinedButton(
                        onClick = onToggle,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("power_shop_toggle_${power.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.power_shop_btn_learn))
                    }
                } else {
                    OutlinedButton(
                        onClick = onToggle,
                        enabled = false,
                        colors = ButtonDefaults.outlinedButtonColors(
                            disabledContentColor = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("power_shop_toggle_${power.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.power_shop_btn_locked, power.rank.title(lang)),
                            maxLines = 1
                        )
                    }
                }
            }

            // Badges: Rank, PP, Range, Duration, Damage
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ShopMetaBadge(
                    text = power.rank.title(lang),
                    isError = !isRankAllowed && !isLearned
                )
                ShopMetaBadge(text = stringResource(R.string.magic_param_pp, power.ppCostText(lang)))
                ShopMetaBadge(text = stringResource(R.string.magic_param_range, power.range(lang)))
                ShopMetaBadge(text = stringResource(R.string.magic_param_duration, power.duration(lang)))
                val powerDmg = power.damage(lang)
                if (!powerDmg.isNullOrBlank()) {
                    ShopMetaBadge(
                        text = stringResource(R.string.magic_param_damage, powerDmg),
                        isHighlight = true
                    )
                }
            }

            // Requirements ALWAYS visible even when spoiler is collapsed
            Text(
                text = stringResource(R.string.magic_reqs_prefix, power.requirements(lang)),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = if (!isRankAllowed && !isLearned) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )

            // Spoiler toggle for full description + modifiers
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(6.dp))
                    .clickable { spoilerExpanded = !spoilerExpanded }
                    .padding(vertical = 4.dp)
                    .testTag("power_shop_spoiler_${power.id}")
            ) {
                Icon(
                    imageVector = if (spoilerExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (spoilerExpanded) R.string.magic_spoiler_hide else R.string.magic_spoiler_show
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = spoilerExpanded) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = CutCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            text = power.description(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val mods = power.modifiers(lang)
                        if (mods.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            Text(
                                text = stringResource(R.string.magic_modifiers_header),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            mods.forEach { modLine ->
                                Text(
                                    text = "• $modLine",
                                    style = MaterialTheme.typography.bodySmall,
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

@Composable
private fun ShopMetaBadge(
    text: String,
    isHighlight: Boolean = false,
    isError: Boolean = false
) {
    val bg = when {
        isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f)
        isHighlight -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        isError -> MaterialTheme.colorScheme.onErrorContainer
        isHighlight -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(color = bg, shape = CutCornerShape(4.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}
