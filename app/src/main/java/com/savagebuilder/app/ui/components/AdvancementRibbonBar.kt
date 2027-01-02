package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AdvanceRecord
import com.savagebuilder.app.model.AdvanceSlotStatus
import com.savagebuilder.app.model.SwadeAdvancementEngine
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.ui.theme.LocalAppLanguage

private enum class RibbonCircleVisualState {
    EMPTY_NEXT,
    EMPTY_LOCKED,
    DEFERRED,
    COMPLETED
}

@Composable
fun AdvancementRibbonBar(
    character: SwadeCharacter,
    onTapNextEmpty: (stepIndex: Int) -> Unit,
    onTapDeferred: (stepIndex: Int) -> Unit,
    onTapCompleted: (record: AdvanceRecord, isRightmost: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val rank = SwadeRank.fromId(character.rank)
    val historyCount = character.advanceHistory.size
    val nextStepIndex = historyCount + 1
    val totalVisibleSlots = maxOf(16, historyCount + 1)
    val slots = remember(totalVisibleSlots) { (1..totalVisibleSlots).toList() }
    val recordsByStep = remember(character.advanceHistory) {
        character.advanceHistory.associateBy { it.stepIndex }
    }
    val deferredCount = remember(character.advanceHistory) {
        character.advanceHistory.count { it.status == AdvanceSlotStatus.DEFERRED }
    }
    val rightmostStep = character.advanceHistory.lastOrNull()?.stepIndex

    val listState = rememberLazyListState()
    LaunchedEffect(historyCount) {
        val targetIdx = (historyCount - 2).coerceIn(0, (slots.size - 1).coerceAtLeast(0))
        if (historyCount > 3) {
            listState.animateScrollToItem(targetIdx)
        }
    }

    Surface(
        tonalElevation = 4.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 6.dp, bottom = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.adv_ribbon_summary_full,
                            rank.title(lang),
                            character.advances
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("advancement_ribbon_summary")
                    )
                }

                if (deferredCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CutCornerShape(4.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.testTag("advancement_deferred_badge")
                    ) {
                        Text(
                            text = stringResource(R.string.adv_ribbon_deferred_badge, deferredCount),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("advancement_ribbon_bar")
            ) {
                items(slots, key = { it }, contentType = { "adv_ribbon_slot" }) { stepIndex ->
                    val record = recordsByStep[stepIndex]
                    val slotRank = SwadeAdvancementEngine.rankForStep(stepIndex)
                    val isMilestone = SwadeAdvancementEngine.isMilestoneStep(stepIndex)
                    val letter = SwadeAdvancementEngine.rankLetter(slotRank, lang)

                    val visualState = when {
                        record?.status == AdvanceSlotStatus.COMPLETED -> RibbonCircleVisualState.COMPLETED
                        record?.status == AdvanceSlotStatus.DEFERRED -> RibbonCircleVisualState.DEFERRED
                        stepIndex == nextStepIndex -> RibbonCircleVisualState.EMPTY_NEXT
                        else -> RibbonCircleVisualState.EMPTY_LOCKED
                    }

                    val rankTitle = slotRank.title(lang)
                    val cd = when (visualState) {
                        RibbonCircleVisualState.EMPTY_NEXT -> stringResource(R.string.adv_slot_empty_next_cd, stepIndex, rankTitle)
                        RibbonCircleVisualState.EMPTY_LOCKED -> stringResource(R.string.adv_slot_empty_locked_cd, stepIndex, rankTitle)
                        RibbonCircleVisualState.DEFERRED -> stringResource(R.string.adv_slot_deferred_cd, stepIndex, rankTitle)
                        RibbonCircleVisualState.COMPLETED -> stringResource(R.string.adv_slot_completed_cd, stepIndex, rankTitle)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isMilestone) {
                            RankMilestoneDivider(
                                color = if (stepIndex <= nextStepIndex) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                }
                            )
                        }
                        AdvancementSlotCircle(
                            stepIndex = stepIndex,
                            letter = letter,
                            isMilestone = isMilestone,
                            visualState = visualState,
                            contentDescription = cd,
                            onClick = {
                                when (visualState) {
                                    RibbonCircleVisualState.EMPTY_NEXT -> onTapNextEmpty(stepIndex)
                                    RibbonCircleVisualState.DEFERRED -> onTapDeferred(stepIndex)
                                    RibbonCircleVisualState.COMPLETED -> if (record != null) {
                                        onTapCompleted(record, stepIndex == rightmostStep)
                                    }
                                    RibbonCircleVisualState.EMPTY_LOCKED -> Unit
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankMilestoneDivider(color: Color) {
    Spacer(
        modifier = Modifier
            .width(12.dp)
            .height(36.dp)
            .drawWithCache {
                val cx = size.width * 0.5f
                val cy = size.height * 0.42f
                val stroke = 1.1.dp.toPx()
                val lineColor = color.copy(alpha = 0.45f)
                val r = 3.6.dp.toPx()
                val gap = 5.dp.toPx()
                val topPad = 2.dp.toPx()
                val diamond = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx - r, cy)
                    close()
                }
                val topStart = Offset(cx, topPad)
                val topEnd = Offset(cx, cy - gap)
                val botStart = Offset(cx, cy + gap)
                val botEnd = Offset(cx, size.height - topPad)
                onDrawBehind {
                    drawLine(lineColor, topStart, topEnd, stroke)
                    drawPath(path = diamond, color = color)
                    drawLine(lineColor, botStart, botEnd, stroke)
                }
            }
    )
}

@Composable
private fun AdvancementSlotCircle(
    stepIndex: Int,
    letter: String,
    isMilestone: Boolean,
    visualState: RibbonCircleVisualState,
    contentDescription: String,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    val isEnabled = visualState != RibbonCircleVisualState.EMPTY_LOCKED
    val circleSize = if (isMilestone) 36.dp else 32.dp
    val outerHaloSize = 40.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CutCornerShape(6.dp))
            .clickable(
                enabled = isEnabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription }
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("advance_circle_$stepIndex")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(outerHaloSize)
        ) {
            if (isMilestone) {
                val haloColor = when (visualState) {
                    RibbonCircleVisualState.COMPLETED,
                    RibbonCircleVisualState.DEFERRED,
                    RibbonCircleVisualState.EMPTY_NEXT -> primary.copy(alpha = 0.7f)
                    RibbonCircleVisualState.EMPTY_LOCKED -> outline.copy(alpha = 0.35f)
                }
                Box(
                    modifier = Modifier
                        .size(outerHaloSize)
                        .border(width = 1.dp, color = haloColor, shape = CircleShape)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(circleSize)
                    .clip(CircleShape)
            ) {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val strokePx = if (isMilestone || visualState == RibbonCircleVisualState.EMPTY_NEXT) {
                                1.8.dp.toPx()
                            } else {
                                1.3.dp.toPx()
                            }
                            val radius = (size.minDimension - strokePx) / 2f
                            val ringStroke = Stroke(width = strokePx)
                            val deferredFill = primary.copy(alpha = 0.14f)
                            val nextFill = primary.copy(alpha = 0.12f)
                            val stripeColor = primary.copy(alpha = 0.68f)
                            val lockedStrokeColor = outline.copy(alpha = if (isMilestone) 0.5f else 0.34f)
                            val stripeWidth = 1.6.dp.toPx()
                            val stripeSegments = if (visualState == RibbonCircleVisualState.DEFERRED) {
                                val step = 5.5.dp.toPx()
                                val boxW = size.width
                                val boxH = size.height
                                buildList {
                                    var startX = -boxH
                                    while (startX < boxW + boxH) {
                                        add(Offset(startX, boxH) to Offset(startX + boxH, 0f))
                                        startX += step
                                    }
                                }
                            } else {
                                emptyList()
                            }

                            onDrawBehind {
                                when (visualState) {
                                    RibbonCircleVisualState.COMPLETED -> {
                                        drawCircle(color = primary)
                                    }
                                    RibbonCircleVisualState.DEFERRED -> {
                                        drawCircle(color = deferredFill)
                                        for (segment in stripeSegments) {
                                            drawLine(
                                                color = stripeColor,
                                                start = segment.first,
                                                end = segment.second,
                                                strokeWidth = stripeWidth
                                            )
                                        }
                                        drawCircle(color = primary, radius = radius, style = ringStroke)
                                    }
                                    RibbonCircleVisualState.EMPTY_NEXT -> {
                                        drawCircle(color = nextFill)
                                        drawCircle(color = primary, radius = radius, style = ringStroke)
                                    }
                                    RibbonCircleVisualState.EMPTY_LOCKED -> {
                                        drawCircle(color = surface)
                                        drawCircle(color = lockedStrokeColor, radius = radius, style = ringStroke)
                                    }
                                }
                            }
                        }
                )

                if (visualState == RibbonCircleVisualState.DEFERRED) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(surface.copy(alpha = 0.85f))
                    ) {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = primary
                        )
                    }
                } else {
                    Text(
                        text = letter,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isMilestone || visualState != RibbonCircleVisualState.EMPTY_LOCKED) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Medium
                        },
                        color = when (visualState) {
                            RibbonCircleVisualState.COMPLETED -> onPrimary
                            RibbonCircleVisualState.EMPTY_NEXT -> primary
                            RibbonCircleVisualState.EMPTY_LOCKED -> onSurfaceVariant.copy(alpha = 0.45f)
                            RibbonCircleVisualState.DEFERRED -> onSurface
                        }
                    )
                }
            }
        }

        Text(
            text = "$stepIndex",
            fontSize = 10.sp,
            lineHeight = 11.sp,
            fontWeight = if (isMilestone || visualState != RibbonCircleVisualState.EMPTY_LOCKED) {
                FontWeight.SemiBold
            } else {
                FontWeight.Normal
            },
            color = when (visualState) {
                RibbonCircleVisualState.COMPLETED,
                RibbonCircleVisualState.DEFERRED,
                RibbonCircleVisualState.EMPTY_NEXT -> primary
                RibbonCircleVisualState.EMPTY_LOCKED -> onSurfaceVariant.copy(alpha = 0.5f)
            }
        )
    }
}
