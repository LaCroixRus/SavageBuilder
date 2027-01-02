package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

val ArtDecoOctagonShape: Shape = CutCornerShape(22)

/**
 * Draws radiating Chrysler-inspired sunburst rays and stepped concentric arches
 * at low opacity behind headers and hero cards.
 */
private val SUNBURST_ARCH_FACTORS = floatArrayOf(0.28f, 0.44f, 0.62f)

fun Modifier.artDecoSunburst(
    lineColor: Color,
    originXFraction: Float = 0.5f,
    originYFraction: Float = 0.0f,
    rayAlpha: Float = 0.11f,
    archAlpha: Float = 0.14f,
    rayCount: Int = 16
): Modifier = this.drawWithCache {
    val origin = Offset(size.width * originXFraction, size.height * originYFraction)
    val maxRadius = hypot(size.width, size.height) * 1.05f
    val rayStroke = 1.dp.toPx()
    val evenColor = lineColor.copy(alpha = rayAlpha)
    val oddColor = lineColor.copy(alpha = rayAlpha * 0.55f)
    val evenStroke = rayStroke * 1.25f
    val oddStroke = rayStroke * 0.75f
    val archStroke = Stroke(width = rayStroke)

    val rayEnds = Array(rayCount + 1) { i ->
        val angle = PI * i / rayCount.toDouble()
        Offset(
            x = origin.x + cos(angle).toFloat() * maxRadius,
            y = origin.y + sin(angle).toFloat() * maxRadius
        )
    }
    val baseArchWidth = size.width.coerceAtLeast(180f)
    val archRadii = FloatArray(SUNBURST_ARCH_FACTORS.size) { idx ->
        baseArchWidth * SUNBURST_ARCH_FACTORS[idx]
    }
    val archColors = Array(SUNBURST_ARCH_FACTORS.size) { idx ->
        lineColor.copy(alpha = archAlpha * (1f - idx * 0.22f))
    }

    onDrawBehind {
        for (i in rayEnds.indices) {
            val isEven = i % 2 == 0
            drawLine(
                color = if (isEven) evenColor else oddColor,
                start = origin,
                end = rayEnds[i],
                strokeWidth = if (isEven) evenStroke else oddStroke
            )
        }
        for (idx in archRadii.indices) {
            drawCircle(
                color = archColors[idx],
                radius = archRadii[idx],
                center = origin,
                style = archStroke
            )
        }
    }
}

/**
 * Draws an Art Deco inset hairline border with stepped corner chevrons
 * inside a CutCornerShape container.
 */
fun Modifier.artDecoInnerFrame(
    lineColor: Color,
    inset: Dp = 5.dp,
    cutSize: Dp = 10.dp,
    alpha: Float = 0.48f
): Modifier = this.drawWithCache {
    val insetPx = inset.toPx()
    val cutPx = cutSize.toPx()
    val strokePx = 0.9.dp.toPx()
    val w = size.width
    val h = size.height
    if (w <= insetPx * 4f || h <= insetPx * 4f) {
        return@drawWithCache onDrawWithContent { drawContent() }
    }

    val left = insetPx
    val top = insetPx
    val right = w - insetPx
    val bottom = h - insetPx
    val c = cutPx.coerceAtMost((w - insetPx * 2f) * 0.2f).coerceAtMost((h - insetPx * 2f) * 0.2f)

    val path = Path().apply {
        moveTo(left + c, top)
        lineTo(right - c, top)
        lineTo(right, top + c)
        lineTo(right, bottom - c)
        lineTo(right - c, bottom)
        lineTo(left + c, bottom)
        lineTo(left, bottom - c)
        lineTo(left, top + c)
        close()
    }
    val frameColor = lineColor.copy(alpha = alpha)
    val frameStroke = Stroke(width = strokePx)

    // Stepped corner jewel ticks
    val tick = (c * 0.55f).coerceAtLeast(4.dp.toPx())
    val accent = lineColor.copy(alpha = (alpha * 1.35f).coerceAtMost(0.9f))
    val bracketStroke = strokePx * 1.2f
    val tlStart = Offset(left + c, top + tick * 0.6f)
    val tlEnd = Offset(left + c + tick, top + tick * 0.6f)
    val trStart = Offset(right - c, top + tick * 0.6f)
    val trEnd = Offset(right - c - tick, top + tick * 0.6f)
    val blStart = Offset(left + c, bottom - tick * 0.6f)
    val blEnd = Offset(left + c + tick, bottom - tick * 0.6f)
    val brStart = Offset(right - c, bottom - tick * 0.6f)
    val brEnd = Offset(right - c - tick, bottom - tick * 0.6f)

    onDrawWithContent {
        drawContent()
        drawPath(
            path = path,
            color = frameColor,
            style = frameStroke
        )
        drawLine(accent, tlStart, tlEnd, bracketStroke)
        drawLine(accent, trStart, trEnd, bracketStroke)
        drawLine(accent, blStart, blEnd, bracketStroke)
        drawLine(accent, brStart, brEnd, bracketStroke)
    }
}

/**
 * Symmetrical Art Deco divider featuring double brass rules and a central faceted diamond.
 */
@Composable
fun ArtDecoChevronDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .drawWithCache {
                val midY = size.height / 2f
                val midX = size.width / 2f
                val stroke = 1.dp.toPx()
                val secondaryStroke = stroke * 0.8f
                val diamondR = 5.dp.toPx()
                val sideGap = 14.dp.toPx()
                val showLines = midX > sideGap + diamondR
                val inset12 = 12.dp.toPx()
                val inset8 = 8.dp.toPx()
                val ruleOffsetY = midY - 3.dp.toPx()
                val mainRuleColor = color.copy(alpha = 0.65f)
                val subRuleColor = color.copy(alpha = 0.3f)
                val diamondColor = color.copy(alpha = 0.85f)
                val chevColor = color.copy(alpha = 0.7f)
                val diamondStroke = Stroke(width = stroke * 1.25f)
                val dotRadius = 1.8.dp.toPx()
                val chevOffset = sideGap * 0.62f
                val chevSize = 3.5.dp.toPx()

                val diamond = Path().apply {
                    moveTo(midX, midY - diamondR)
                    lineTo(midX + diamondR, midY)
                    lineTo(midX, midY + diamondR)
                    lineTo(midX - diamondR, midY)
                    close()
                }
                val center = Offset(midX, midY)

                onDrawBehind {
                    if (showLines) {
                        drawLine(mainRuleColor, Offset(0f, midY), Offset(midX - sideGap, midY), stroke)
                        drawLine(subRuleColor, Offset(inset12, ruleOffsetY), Offset(midX - sideGap - inset8, ruleOffsetY), secondaryStroke)
                        drawLine(mainRuleColor, Offset(midX + sideGap, midY), Offset(size.width, midY), stroke)
                        drawLine(subRuleColor, Offset(midX + sideGap + inset8, ruleOffsetY), Offset(size.width - inset12, ruleOffsetY), secondaryStroke)
                    }
                    drawPath(diamond, color = diamondColor, style = diamondStroke)
                    drawCircle(color = color, radius = dotRadius, center = center)
                    drawLine(chevColor, Offset(midX - chevOffset + chevSize, midY - chevSize), Offset(midX - chevOffset, midY), stroke)
                    drawLine(chevColor, Offset(midX - chevOffset, midY), Offset(midX - chevOffset + chevSize, midY + chevSize), stroke)
                    drawLine(chevColor, Offset(midX + chevOffset - chevSize, midY - chevSize), Offset(midX + chevOffset, midY), stroke)
                    drawLine(chevColor, Offset(midX + chevOffset, midY), Offset(midX + chevOffset - chevSize, midY + chevSize), stroke)
                }
            }
    )
}

/**
 * Compact diamond ornament + uppercase tracked title + horizontal brass line.
 */
@Composable
fun ArtDecoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .drawWithCache {
                    val mid = size.width / 2f
                    val path = Path().apply {
                        moveTo(mid, 0f)
                        lineTo(size.width, mid)
                        lineTo(mid, size.height)
                        lineTo(0f, mid)
                        close()
                    }
                    onDrawBehind {
                        drawPath(path, color = accentColor)
                    }
                }
        )
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.4.sp),
            fontWeight = FontWeight.Bold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(2.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .drawWithCache {
                    val y = size.height / 2f
                    val lineColor = accentColor.copy(alpha = 0.45f)
                    val strokePx = 1.dp.toPx()
                    onDrawBehind {
                        drawLine(
                            color = lineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokePx
                        )
                    }
                }
        )
    }
}

/**
 * Expressive Art Deco framed card with CutCornerShape, outer brass border,
 * inset stepped frame, and optional sunburst ray wash.
 */
@Composable
fun ArtDecoFramedCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.primary,
    borderAlpha: Float = 0.72f,
    showSunburst: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    val frameModifier = Modifier
        .fillMaxWidth()
        .artDecoInnerFrame(
            lineColor = borderColor,
            inset = 5.dp,
            cutSize = 9.dp,
            alpha = 0.34f
        )
        .let { m ->
            if (showSunburst) {
                m.artDecoSunburst(
                    lineColor = borderColor,
                    originXFraction = 0.5f,
                    originYFraction = 0.0f,
                    rayAlpha = 0.09f,
                    archAlpha = 0.11f,
                    rayCount = 14
                )
            } else m
        }

    if (onClick != null) {
        Card(
            onClick = onClick,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(1.25.dp, borderColor.copy(alpha = borderAlpha)),
            shape = shape,
            modifier = modifier
        ) {
            Box(modifier = frameModifier) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    content = content
                )
            }
        }
    } else {
        Card(
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(1.25.dp, borderColor.copy(alpha = borderAlpha)),
            shape = shape,
            modifier = modifier
        ) {
            Box(modifier = frameModifier) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    content = content
                )
            }
        }
    }
}
