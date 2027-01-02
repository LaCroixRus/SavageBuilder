package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.ArmorBodyZone
import com.savagebuilder.app.model.ArmorZoneBreakdown
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.GearHandedness
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeArmorZones
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeHandRules
import com.savagebuilder.app.ui.theme.CombatStatusColors
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@Immutable
data class CombatHubCallbacks(
    val onToggleShaken: (Boolean) -> Unit,
    val onToggleDistracted: (Boolean) -> Unit,
    val onToggleVulnerable: (Boolean) -> Unit,
    val onIncrementWounds: () -> Unit,
    val onDecrementWounds: () -> Unit,
    val onIncrementFatigue: () -> Unit,
    val onDecrementFatigue: () -> Unit,
    val onStowItem: (InventoryEntry) -> Unit
)

@Composable
fun ArmorBodyDiagramCard(
    character: SwadeCharacter,
    derived: DerivedStats,
    hubCallbacks: CombatHubCallbacks? = null,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val breakdown = remember(
        character.ancestryId,
        character.inventoryItems,
        character.gearIds,
        character.isFinalized,
        lang,
        catalogState.revision
    ) {
        SwadeArmorZones.calculate(character, lang)
    }
    var selectedZone by remember { mutableStateOf(ArmorBodyZone.TORSO) }

    val oneArm = remember(
        character.hindrances,
        character.ancestryId,
        character.advanceHistory,
        catalogState.revision
    ) {
        SwadeHandRules.hasOneArm(character)
    }
    val ambidextrous = remember(
        character.edgeIds,
        character.ancestryId,
        character.advanceHistory,
        character.halfElfHeritage,
        catalogState.revision
    ) {
        SwadeHandRules.hasAmbidextrous(character)
    }
    val bothHandsItem = SwadeHandRules.bothHandsItem(character)
    val mainHandItem = SwadeHandRules.mainHandItem(character)
    val offHandItem = SwadeHandRules.offHandItem(character)

    ArtDecoFramedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("armor_body_diagram_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (hubCallbacks != null) R.string.combat_hub_title else R.string.armor_diagram_title
                        ).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (breakdown.naturalArmor > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = CutCornerShape(5.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.armor_natural_chip, breakdown.naturalArmor),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (hubCallbacks != null) {
                CombatConditionTopRow(
                    character = character,
                    onToggleShaken = hubCallbacks.onToggleShaken,
                    onToggleDistracted = hubCallbacks.onToggleDistracted,
                    onToggleVulnerable = hubCallbacks.onToggleVulnerable
                )

                if (oneArm) {
                    OneArmRestrictionBanner()
                }
            }

            if (hubCallbacks != null) {
                val offBadgeText = when {
                    oneArm -> null
                    ambidextrous -> stringResource(R.string.combat_hand_ambidextrous_badge)
                    else -> stringResource(R.string.combat_hand_off_penalty_badge)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hands_loadout_panel")
                ) {
                    if (bothHandsItem != null) {
                        TwoHandedGripSideCard(
                            slotTitle = stringResource(R.string.combat_hand_main),
                            badgeText = GearHandedness.TWO_HANDED.shortLabel(lang),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        HandSlotMiniCard(
                            slotTitle = stringResource(R.string.combat_hand_main),
                            badgeText = null,
                            badgeIsPositive = true,
                            entry = mainHandItem,
                            isLocked = false,
                            lockedLabel = null,
                            onStow = { mainHandItem?.let(hubCallbacks.onStowItem) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hand_slot_main")
                        )
                    }

                    ArmorAndStatusSilhouetteStage(
                        breakdown = breakdown,
                        selectedZone = selectedZone,
                        onSelectZone = { selectedZone = it },
                        character = character,
                        derived = derived
                    )

                    if (bothHandsItem != null) {
                        TwoHandedGripSideCard(
                            slotTitle = stringResource(R.string.combat_hand_off),
                            badgeText = GearHandedness.TWO_HANDED.shortLabel(lang),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        HandSlotMiniCard(
                            slotTitle = stringResource(R.string.combat_hand_off),
                            badgeText = offBadgeText,
                            badgeIsPositive = ambidextrous,
                            entry = offHandItem,
                            isLocked = oneArm,
                            lockedLabel = if (oneArm) stringResource(R.string.combat_hand_locked_one_arm) else null,
                            onStow = { offHandItem?.let(hubCallbacks.onStowItem) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hand_slot_off")
                        )
                    }
                }

                if (bothHandsItem != null) {
                    BothHandsMiniBanner(
                        entry = bothHandsItem,
                        onStow = { hubCallbacks.onStowItem(bothHandsItem) }
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ArmorAndStatusSilhouetteStage(
                        breakdown = breakdown,
                        selectedZone = selectedZone,
                        onSelectZone = { selectedZone = it },
                        character = character,
                        derived = derived
                    )
                }
            }

            val activeSources = breakdown.sourcesFor(selectedZone)
            val zoneValue = breakdown.armorFor(selectedZone)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CutCornerShape(6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("armor_selected_zone_breakdown")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.armor_zone_header, selectedZone.title(lang), zoneValue),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val wornPart = if (activeSources.isNotEmpty()) {
                        stringResource(R.string.armor_worn_list, activeSources.joinToString(", "))
                    } else {
                        stringResource(R.string.armor_none_worn)
                    }
                    val natPart = if (breakdown.naturalArmor > 0) {
                        stringResource(R.string.armor_natural_suffix, breakdown.naturalArmor)
                    } else {
                        ""
                    }
                    Text(
                        text = "$wornPart$natPart",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (hubCallbacks != null) {
                CombatVitalsBottomRow(
                    character = character,
                    derived = derived,
                    onIncrementWounds = hubCallbacks.onIncrementWounds,
                    onDecrementWounds = hubCallbacks.onDecrementWounds,
                    onIncrementFatigue = hubCallbacks.onIncrementFatigue,
                    onDecrementFatigue = hubCallbacks.onDecrementFatigue
                )
            }
        }
    }
}

@Composable
private fun ArmorAndStatusSilhouetteStage(
    breakdown: ArmorZoneBreakdown,
    selectedZone: ArmorBodyZone,
    onSelectZone: (ArmorBodyZone) -> Unit,
    character: SwadeCharacter,
    derived: DerivedStats
) {
    val lang = LocalAppLanguage.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val neutralFill = MaterialTheme.colorScheme.surfaceContainerHighest
    val neutralStroke = MaterialTheme.colorScheme.outline
    val errorColor = MaterialTheme.colorScheme.error

    val headDesc = stringResource(R.string.armor_zone_header, ArmorBodyZone.HEAD.title(lang), breakdown.head)
    val torsoDesc = stringResource(R.string.armor_zone_header, ArmorBodyZone.TORSO.title(lang), breakdown.torso)
    val armsDesc = stringResource(R.string.armor_zone_header, ArmorBodyZone.ARMS.title(lang), breakdown.arms)
    val legsDesc = stringResource(R.string.armor_zone_header, ArmorBodyZone.LEGS.title(lang), breakdown.legs)

    Box(
        modifier = Modifier
            .width(126.dp)
            .height(210.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val torsoPath = Path().apply {
                        moveTo(w * 0.31f, h * 0.26f)
                        lineTo(w * 0.69f, h * 0.26f)
                        lineTo(w * 0.65f, h * 0.55f)
                        lineTo(w * 0.35f, h * 0.55f)
                        close()
                    }
                    val boltPath = Path().apply {
                        moveTo(cx - 4.dp.toPx(), h * 0.03f)
                        lineTo(cx + 2.dp.toPx(), h * 0.03f)
                        lineTo(cx - 1.dp.toPx(), h * 0.055f)
                        lineTo(cx + 4.dp.toPx(), h * 0.055f)
                        lineTo(cx - 3.dp.toPx(), h * 0.085f)
                    }
                    val vulnDashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    val distDashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    onDrawBehind {
                        drawArmorAndStatusSilhouette(
                            breakdown = breakdown,
                            selectedZone = selectedZone,
                            character = character,
                            maxWounds = derived.maxWounds,
                            primaryColor = primaryColor,
                            secondaryColor = secondaryColor,
                            tertiaryColor = tertiaryColor,
                            neutralFill = neutralFill,
                            neutralStroke = neutralStroke,
                            errorColor = errorColor,
                            torsoPath = torsoPath,
                            boltPath = boltPath,
                            vulnDashEffect = vulnDashEffect,
                            distDashEffect = distDashEffect
                        )
                    }
                }
                .testTag("armor_silhouette_canvas")
        )

        // Head hitbox + direct +N badge
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(x = 39.dp, y = 6.dp)
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .clip(CutCornerShape(10.dp))
                .clickable(role = Role.Button) { onSelectZone(ArmorBodyZone.HEAD) }
                .semantics { contentDescription = headDesc }
                .testTag("armor_zone_head")
        ) {
            SilhouetteArmorBadge(
                armorValue = breakdown.head,
                selected = selectedZone == ArmorBodyZone.HEAD
            )
        }

        // Left arm hitbox + direct +N badge
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .offset(x = 2.dp, y = 56.dp)
                .width(38.dp)
                .height(60.dp)
                .minimumInteractiveComponentSize()
                .clip(CutCornerShape(6.dp))
                .clickable(role = Role.Button) { onSelectZone(ArmorBodyZone.ARMS) }
                .semantics { contentDescription = armsDesc }
                .testTag("armor_zone_arms")
        ) {
            SilhouetteArmorBadge(
                armorValue = breakdown.arms,
                selected = selectedZone == ArmorBodyZone.ARMS,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Right arm hitbox (mirrors ARMS selection)
        Box(
            modifier = Modifier
                .offset(x = 86.dp, y = 56.dp)
                .width(38.dp)
                .height(60.dp)
                .minimumInteractiveComponentSize()
                .clip(CutCornerShape(6.dp))
                .clickable(role = Role.Button) { onSelectZone(ArmorBodyZone.ARMS) }
                .semantics { contentDescription = armsDesc }
        )

        // Torso hitbox + direct +N badge on chest
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .offset(x = 40.dp, y = 56.dp)
                .width(46.dp)
                .height(60.dp)
                .minimumInteractiveComponentSize()
                .clip(CutCornerShape(6.dp))
                .clickable(role = Role.Button) { onSelectZone(ArmorBodyZone.TORSO) }
                .semantics { contentDescription = torsoDesc }
                .testTag("armor_zone_torso")
        ) {
            SilhouetteArmorBadge(
                armorValue = breakdown.torso,
                selected = selectedZone == ArmorBodyZone.TORSO,
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }

        // Legs hitbox + direct +N badge
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .offset(x = 35.dp, y = 122.dp)
                .width(56.dp)
                .height(78.dp)
                .minimumInteractiveComponentSize()
                .clip(CutCornerShape(6.dp))
                .clickable(role = Role.Button) { onSelectZone(ArmorBodyZone.LEGS) }
                .semantics { contentDescription = legsDesc }
                .testTag("armor_zone_legs")
        ) {
            SilhouetteArmorBadge(
                armorValue = breakdown.legs,
                selected = selectedZone == ArmorBodyZone.LEGS,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
    }
}

@Composable
private fun SilhouetteArmorBadge(
    armorValue: Int,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        selected -> MaterialTheme.colorScheme.primary
        armorValue > 0 -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
    }
    val textColor = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        armorValue > 0 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        armorValue > 0 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

    Surface(
        color = bgColor,
        shape = CutCornerShape(4.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Text(
            text = "+$armorValue",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

private fun DrawScope.drawArmorAndStatusSilhouette(
    breakdown: ArmorZoneBreakdown,
    selectedZone: ArmorBodyZone,
    character: SwadeCharacter,
    maxWounds: Int,
    primaryColor: Color,
    secondaryColor: Color,
    tertiaryColor: Color,
    neutralFill: Color,
    neutralStroke: Color,
    errorColor: Color,
    torsoPath: Path,
    boltPath: Path,
    vulnDashEffect: PathEffect,
    distDashEffect: PathEffect
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f

    fun zoneFill(armor: Int): Color = when {
        armor >= 5 -> primaryColor.copy(alpha = 0.36f)
        armor >= 3 -> secondaryColor.copy(alpha = 0.32f)
        armor >= 1 -> tertiaryColor.copy(alpha = 0.28f)
        else -> neutralFill.copy(alpha = 0.7f)
    }

    fun zoneStroke(zone: ArmorBodyZone, armor: Int): Pair<Color, Float> {
        if (zone == selectedZone) return primaryColor to 2.5.dp.toPx()
        val color = when {
            armor >= 5 -> primaryColor
            armor >= 3 -> secondaryColor
            armor >= 1 -> tertiaryColor
            else -> neutralStroke.copy(alpha = 0.55f)
        }
        return color to 1.4.dp.toPx()
    }

    if (character.vulnerable) {
        val vulnColor = CombatStatusColors.Vulnerable
        drawRoundRect(
            color = vulnColor.copy(alpha = 0.75f),
            topLeft = Offset(w * 0.06f, h * 0.04f),
            size = Size(w * 0.88f, h * 0.92f),
            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = vulnDashEffect
            )
        )
    }

    val headArmor = breakdown.head
    val headCenter = Offset(cx, h * 0.145f)
    val headRadius = w * 0.14f
    val (headStrokeColor, headStrokeWidth) = zoneStroke(ArmorBodyZone.HEAD, headArmor)
    drawCircle(color = zoneFill(headArmor), radius = headRadius, center = headCenter)
    drawCircle(
        color = headStrokeColor,
        radius = headRadius,
        center = headCenter,
        style = Stroke(width = headStrokeWidth)
    )

    val armsArmor = breakdown.arms
    val (armsStrokeColor, armsStrokeWidth) = zoneStroke(ArmorBodyZone.ARMS, armsArmor)
    val armWidth = w * 0.135f
    val armHeight = h * 0.29f
    val leftArmTopLeft = Offset(w * 0.14f, h * 0.265f)
    val rightArmTopLeft = Offset(w - w * 0.14f - armWidth, h * 0.265f)
    val armCorner = CornerRadius(armWidth / 2f, armWidth / 2f)

    listOf(leftArmTopLeft, rightArmTopLeft).forEach { topLeft ->
        drawRoundRect(color = zoneFill(armsArmor), topLeft = topLeft, size = Size(armWidth, armHeight), cornerRadius = armCorner)
        drawRoundRect(
            color = armsStrokeColor,
            topLeft = topLeft,
            size = Size(armWidth, armHeight),
            cornerRadius = armCorner,
            style = Stroke(width = armsStrokeWidth)
        )
    }

    val legsArmor = breakdown.legs
    val (legsStrokeColor, legsStrokeWidth) = zoneStroke(ArmorBodyZone.LEGS, legsArmor)
    val legWidth = w * 0.165f
    val legHeight = h * 0.37f
    val leftLegTopLeft = Offset(cx - w * 0.19f, h * 0.56f)
    val rightLegTopLeft = Offset(cx + w * 0.025f, h * 0.56f)
    val legCorner = CornerRadius(legWidth / 2.2f, legWidth / 2.2f)

    listOf(leftLegTopLeft, rightLegTopLeft).forEach { topLeft ->
        drawRoundRect(color = zoneFill(legsArmor), topLeft = topLeft, size = Size(legWidth, legHeight), cornerRadius = legCorner)
        drawRoundRect(
            color = legsStrokeColor,
            topLeft = topLeft,
            size = Size(legWidth, legHeight),
            cornerRadius = legCorner,
            style = Stroke(width = legsStrokeWidth)
        )
    }

    val torsoArmor = breakdown.torso
    val (torsoStrokeColor, torsoStrokeWidth) = zoneStroke(ArmorBodyZone.TORSO, torsoArmor)
    drawPath(path = torsoPath, color = zoneFill(torsoArmor))
    drawPath(path = torsoPath, color = torsoStrokeColor, style = Stroke(width = torsoStrokeWidth))

    if (character.shaken) {
        val shakenColor = CombatStatusColors.Shaken
        drawCircle(
            color = shakenColor.copy(alpha = 0.85f),
            radius = headRadius + 5.dp.toPx(),
            center = headCenter,
            style = Stroke(width = 2.dp.toPx())
        )
        drawPath(path = boltPath, color = shakenColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }

    if (character.distracted) {
        val distColor = CombatStatusColors.Distracted
        drawArc(
            color = distColor.copy(alpha = 0.9f),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(headCenter.x - headRadius - 9.dp.toPx(), headCenter.y - headRadius - 9.dp.toPx()),
            size = Size((headRadius + 9.dp.toPx()) * 2, (headRadius + 9.dp.toPx()) * 2),
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = distDashEffect
            )
        )
    }

    val woundCount = character.wounds.toInt().coerceIn(0, maxWounds)
    if (woundCount > 0) {
        for (i in 0 until woundCount) {
            val y = h * (0.295f + i * 0.04f)
            drawLine(
                color = errorColor,
                start = Offset(w * 0.40f, y),
                end = Offset(w * 0.60f, y + 5.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }

    val fatigueCount = character.fatigue.toInt().coerceIn(0, 3)
    if (fatigueCount > 0) {
        val fatColor = CombatStatusColors.Fatigued
        for (i in 0 until fatigueCount) {
            val y = h * (0.58f + i * 0.045f)
            drawLine(
                color = fatColor,
                start = Offset(cx - 8.dp.toPx(), y),
                end = Offset(cx, y + 4.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = fatColor,
                start = Offset(cx, y + 4.dp.toPx()),
                end = Offset(cx + 8.dp.toPx(), y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
