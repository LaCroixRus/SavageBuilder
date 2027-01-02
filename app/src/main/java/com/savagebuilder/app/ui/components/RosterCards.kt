package com.savagebuilder.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.ui.theme.DarkBackground
import com.savagebuilder.app.ui.theme.LocalAppLanguage

private fun buildFanProductContourPath(width: Float, height: Float, insetFraction: Float = 0f): Path {
    fun px(nx: Float): Float = ((nx - 0.5f) * (1f - insetFraction) + 0.5f) * width
    fun py(ny: Float): Float = ((ny - 0.5f) * (1f - insetFraction) + 0.5f) * height

    return Path().apply {
        // Top pointed crown
        moveTo(px(0.500f), py(0.004f))
        lineTo(px(0.548f), py(0.025f))
        lineTo(px(0.647f), py(0.025f))
        // Upper right arch down to shoulder
        quadraticTo(px(0.800f), py(0.068f), px(0.881f), py(0.172f))
        // Right side rays (3 tips)
        lineTo(px(0.944f), py(0.265f))
        lineTo(px(0.916f), py(0.342f))
        lineTo(px(0.973f), py(0.442f))
        lineTo(px(0.918f), py(0.515f))
        lineTo(px(0.941f), py(0.590f))
        lineTo(px(0.880f), py(0.639f))
        // Right lower oval into bottom crescent ribbon
        quadraticTo(px(0.910f), py(0.750f), px(0.893f), py(0.836f))
        quadraticTo(px(0.715f), py(0.978f), px(0.500f), py(0.998f))
        quadraticTo(px(0.285f), py(0.978f), px(0.107f), py(0.836f))
        // Left lower oval up from bottom crescent ribbon
        quadraticTo(px(0.090f), py(0.750f), px(0.120f), py(0.639f))
        // Left side rays (3 tips)
        lineTo(px(0.058f), py(0.590f))
        lineTo(px(0.082f), py(0.515f))
        lineTo(px(0.026f), py(0.442f))
        lineTo(px(0.084f), py(0.342f))
        lineTo(px(0.054f), py(0.265f))
        lineTo(px(0.112f), py(0.172f))
        // Upper left arch back to top crown
        quadraticTo(px(0.200f), py(0.068f), px(0.347f), py(0.025f))
        lineTo(px(0.452f), py(0.025f))
        close()
    }
}

private val FanProductContourShape = GenericShape { size, _ ->
    addPath(buildFanProductContourPath(size.width, size.height))
}

@Composable
fun FanProductBadgeCard(
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val goldColor = MaterialTheme.colorScheme.primary
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .widthIn(max = 276.dp)
                .aspectRatio(1.7013f)
                .minimumInteractiveComponentSize()
                .clip(FanProductContourShape)
                .clickable(onClick = onClick)
                .testTag("roster_fan_product_badge")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val outerPath = buildFanProductContourPath(size.width, size.height, insetFraction = 0.014f)
                        val innerPath = buildFanProductContourPath(size.width, size.height, insetFraction = 0.048f)
                        val glowBrush = Brush.radialGradient(
                            colors = listOf(
                                goldColor.copy(alpha = 0.24f),
                                goldColor.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.width * 0.56f
                        )
                        val outerBg = DarkBackground.copy(alpha = 0.90f)
                        val outerStrokeColor = goldColor.copy(alpha = 0.88f)
                        val innerStrokeColor = goldColor.copy(alpha = 0.42f)
                        val outerStroke = Stroke(
                            width = 1.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        val innerStroke = Stroke(
                            width = 0.9.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        onDrawBehind {
                            drawRect(brush = glowBrush)
                            drawPath(path = outerPath, color = outerBg)
                            drawPath(path = outerPath, color = outerStrokeColor, style = outerStroke)
                            drawPath(path = innerPath, color = innerStrokeColor, style = innerStroke)
                        }
                    }
            )
            Image(
                painter = painterResource(id = R.drawable.img_sw_fan_product),
                contentDescription = stringResource(R.string.roster_fan_product_cd),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun EmptyRosterCard(
    onCreateBlank: () -> Unit,
    onImportJson: () -> Unit,
    titleOverride: String? = null,
    subtitleOverride: String? = null,
    createCtaOverride: String? = null
) {
    ArtDecoFramedCard(
        showSunburst = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_art_deco),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.medium
                    )
            )
            Spacer(modifier = Modifier.height(8.dp))
            ArtDecoChevronDivider()
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = titleOverride ?: stringResource(R.string.roster_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitleOverride ?: stringResource(R.string.roster_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onCreateBlank,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_create_character_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(createCtaOverride ?: stringResource(R.string.roster_empty_create_cta))
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onImportJson,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_import_json_button")
            ) {
                Icon(Icons.Default.FileOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.roster_empty_import_cta))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterRosterCard(
    character: SwadeCharacter,
    onOpenSheet: () -> Unit,
    onShareJson: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    folder: CharacterFolder? = null,
    onMoveToFolder: (() -> Unit)? = null,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val ancestry = remember(character.ancestryId, character.ancestrySnapshot?.contentHash, character.useEmbeddedAncestrySnapshot, catalogState.revision) {
        SwadeCatalog.effectiveAncestryOrNull(character)
    }
    val isAncestryEmbedded = remember(character.ancestryId, character.ancestrySnapshot?.contentHash, character.useEmbeddedAncestrySnapshot, catalogState.revision) {
        SwadeCatalog.isUsingEmbeddedAncestry(character)
    }
    val ancestryBadge = if (isAncestryEmbedded) {
        character.ancestrySnapshot?.toModuleBadgeInfo()
    } else {
        catalogState.itemBadges[character.ancestryId]
    }
    val ancestryLabel = ancestry?.name(lang) ?: stringResource(
        R.string.module_ancestry_missing_title,
        character.ancestryId.substringAfter(':')
    )
    val rank = remember(character.rank) { SwadeRank.fromId(character.rank) }
    val derivedKey = SwadeCalculator.derivedStatsCacheKey(character)
    val derived = remember(derivedKey, catalogState.revision) {
        SwadeCalculator.calculateDerivedStats(character)
    }

    var menuExpanded by remember { mutableStateOf(false) }

    ArtDecoFramedCard(
        showSunburst = true,
        onClick = onOpenSheet,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("character_card_${character.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val hasPortrait = !character.portraitCroppedPath.isNullOrBlank() ||
                    !character.portraitCroppedBase64.isNullOrBlank()
                if (hasPortrait) {
                    CharacterPortraitThumbnail(
                        portraitPath = character.portraitCroppedPath,
                        croppedBase64 = character.portraitCroppedBase64,
                        characterId = character.id
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = character.name.ifBlank { stringResource(R.string.common_unnamed_hero) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (character.concept.isNotBlank()) {
                        Text(
                            text = character.concept,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSheet,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_sheet_${character.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = stringResource(R.string.roster_open_sheet),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("character_menu_${character.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.roster_more_actions_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.testTag("character_menu_dropdown_${character.id}")
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.roster_share_json)) },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onShareJson()
                            },
                            modifier = Modifier.testTag("share_json_${character.id}")
                        )
                        val disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.roster_export_pdf),
                                    color = disabledContentColor
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = disabledContentColor
                                )
                            },
                            trailingIcon = {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CutCornerShape(4.dp),
                                    modifier = Modifier.border(
                                        width = 0.8.dp,
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                        shape = CutCornerShape(4.dp)
                                    )
                                ) {
                                    Text(
                                        text = stringResource(R.string.roster_coming_soon),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = disabledContentColor,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            },
                            enabled = false,
                            onClick = {},
                            modifier = Modifier.testTag("export_pdf_${character.id}")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.roster_duplicate_cd)) },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            },
                            modifier = Modifier.testTag("duplicate_char_${character.id}")
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.roster_delete_cd),
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                            modifier = Modifier.testTag("delete_char_${character.id}")
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CutCornerShape(5.dp),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        shape = CutCornerShape(5.dp)
                    )
                ) {
                    Text(
                        text = "$ancestryLabel • ${rank.title(lang)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (ancestryBadge != null) {
                    ModuleSourceBadge(badge = ancestryBadge)
                }
                when {
                    isAncestryEmbedded -> EmbeddedAncestryBadge()
                    ancestry == null -> DisabledModuleBadge()
                }
                if (onMoveToFolder != null) {
                    CharacterFolderBadgePill(
                        folder = folder,
                        onClick = onMoveToFolder,
                        modifier = Modifier.testTag("move_folder_${character.id}")
                    )
                }
            }

            HorizontalDivider(
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("character_attrs_row_${character.id}")
            ) {
                AttrMiniBadge(
                    short = stringResource(R.string.roster_attr_short_agility),
                    die = character.agilityDie.toInt(),
                    modifier = Modifier.weight(1f)
                )
                AttrMiniBadge(
                    short = stringResource(R.string.roster_attr_short_smarts),
                    die = character.smartsDie.toInt(),
                    modifier = Modifier.weight(1f)
                )
                AttrMiniBadge(
                    short = stringResource(R.string.roster_attr_short_spirit),
                    die = character.spiritDie.toInt(),
                    modifier = Modifier.weight(1f)
                )
                AttrMiniBadge(
                    short = stringResource(R.string.roster_attr_short_strength),
                    die = character.strengthDie.toInt(),
                    modifier = Modifier.weight(1f)
                )
                AttrMiniBadge(
                    short = stringResource(R.string.roster_attr_short_vigor),
                    die = character.vigorDie.toInt(),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.roster_stat_pace, derived.pace),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = stringResource(R.string.roster_stat_parry, derived.parry),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = stringResource(R.string.roster_stat_toughness, derived.toughness, derived.armor),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AttrMiniBadge(
    short: String,
    die: Int,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        die >= 10 -> MaterialTheme.colorScheme.secondaryContainer
        die >= 8 -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = MaterialTheme.colorScheme.primary.copy(alpha = if (die >= 8) 0.55f else 0.35f)
    val badgeShape = CutCornerShape(5.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(badgeShape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = badgeShape)
            .padding(horizontal = 3.dp, vertical = 4.dp)
    ) {
        Text(
            text = "$short ${SwadeDie.formatSides(die)}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
