package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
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
fun Modifier.artDecoSunburst(
    lineColor: Color,
    originXFraction: Float = 0.5f,
    originYFraction: Float = 0.0f,
    rayAlpha: Float = 0.11f,
    archAlpha: Float = 0.14f,
    rayCount: Int = 16
): Modifier = this.drawBehind {
    val origin = Offset(size.width * originXFraction, size.height * originYFraction)
    val maxRadius = hypot(size.width, size.height) * 1.05f
    val rayStroke = 1.dp.toPx()

    for (i in 0..rayCount) {
        val angle = (PI * i / rayCount.toDouble())
        val endX = origin.x + cos(angle).toFloat() * maxRadius
        val endY = origin.y + sin(angle).toFloat() * maxRadius
        drawLine(
            color = lineColor.copy(alpha = if (i % 2 == 0) rayAlpha else rayAlpha * 0.55f),
            start = origin,
            end = Offset(endX, endY),
            strokeWidth = if (i % 2 == 0) rayStroke * 1.25f else rayStroke * 0.75f
        )
    }

    val archRadii = listOf(0.28f, 0.44f, 0.62f)
    archRadii.forEachIndexed { idx, factor ->
        val r = size.width.coerceAtLeast(180f) * factor
        drawCircle(
            color = lineColor.copy(alpha = archAlpha * (1f - idx * 0.22f)),
            radius = r,
            center = origin,
            style = Stroke(width = rayStroke)
        )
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
): Modifier = this.drawWithContent {
    drawContent()
    val insetPx = inset.toPx()
    val cutPx = cutSize.toPx()
    val strokePx = 0.9.dp.toPx()
    val w = size.width
    val h = size.height
    if (w <= insetPx * 4f || h <= insetPx * 4f) return@drawWithContent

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
    drawPath(
        path = path,
        color = lineColor.copy(alpha = alpha),
        style = Stroke(width = strokePx)
    )

    // Stepped corner jewel ticks
    val tick = (c * 0.55f).coerceAtLeast(4.dp.toPx())
    val accent = lineColor.copy(alpha = (alpha * 1.35f).coerceAtMost(0.9f))
    // Top-left & Top-right small stepped brackets
    drawLine(accent, Offset(left + c, top + tick * 0.6f), Offset(left + c + tick, top + tick * 0.6f), strokePx * 1.2f)
    drawLine(accent, Offset(right - c, top + tick * 0.6f), Offset(right - c - tick, top + tick * 0.6f), strokePx * 1.2f)
    drawLine(accent, Offset(left + c, bottom - tick * 0.6f), Offset(left + c + tick, bottom - tick * 0.6f), strokePx * 1.2f)
    drawLine(accent, Offset(right - c, bottom - tick * 0.6f), Offset(right - c - tick, bottom - tick * 0.6f), strokePx * 1.2f)
}

/**
 * Symmetrical Art Deco divider featuring double brass rules and a central faceted diamond.
 */
@Composable
fun ArtDecoChevronDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val midY = size.height / 2f
        val midX = size.width / 2f
        val stroke = 1.dp.toPx()
        val diamondR = 5.dp.toPx()
        val sideGap = 14.dp.toPx()

        if (midX > sideGap + diamondR) {
            // Left stepped double lines
            drawLine(
                color = color.copy(alpha = 0.65f),
                start = Offset(0f, midY),
                end = Offset(midX - sideGap, midY),
                strokeWidth = stroke
            )
            drawLine(
                color = color.copy(alpha = 0.3f),
                start = Offset(12.dp.toPx(), midY - 3.dp.toPx()),
                end = Offset(midX - sideGap - 8.dp.toPx(), midY - 3.dp.toPx()),
                strokeWidth = stroke * 0.8f
            )
            // Right stepped double lines
            drawLine(
                color = color.copy(alpha = 0.65f),
                start = Offset(midX + sideGap, midY),
                end = Offset(size.width, midY),
                strokeWidth = stroke
            )
            drawLine(
                color = color.copy(alpha = 0.3f),
                start = Offset(midX + sideGap + 8.dp.toPx(), midY - 3.dp.toPx()),
                end = Offset(size.width - 12.dp.toPx(), midY - 3.dp.toPx()),
                strokeWidth = stroke * 0.8f
            )
        }

        // Central diamond
        val diamond = Path().apply {
            moveTo(midX, midY - diamondR)
            lineTo(midX + diamondR, midY)
            lineTo(midX, midY + diamondR)
            lineTo(midX - diamondR, midY)
            close()
        }
        drawPath(diamond, color = color.copy(alpha = 0.85f), style = Stroke(width = stroke * 1.25f))
        drawCircle(color = color, radius = 1.8.dp.toPx(), center = Offset(midX, midY))

        // Flanking chevrons
        val chevOffset = sideGap * 0.62f
        val chevSize = 3.5.dp.toPx()
        drawLine(color.copy(alpha = 0.7f), Offset(midX - chevOffset + chevSize, midY - chevSize), Offset(midX - chevOffset, midY), stroke)
        drawLine(color.copy(alpha = 0.7f), Offset(midX - chevOffset, midY), Offset(midX - chevOffset + chevSize, midY + chevSize), stroke)
        drawLine(color.copy(alpha = 0.7f), Offset(midX + chevOffset - chevSize, midY - chevSize), Offset(midX + chevOffset, midY), stroke)
        drawLine(color.copy(alpha = 0.7f), Offset(midX + chevOffset, midY), Offset(midX + chevOffset - chevSize, midY + chevSize), stroke)
    }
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
        Canvas(modifier = Modifier.size(10.dp)) {
            val mid = size.width / 2f
            val path = Path().apply {
                moveTo(mid, 0f)
                lineTo(size.width, mid)
                lineTo(mid, size.height)
                lineTo(0f, mid)
                close()
            }
            drawPath(path, color = accentColor)
        }
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.4.sp),
            fontWeight = FontWeight.Bold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(2.dp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
        ) {
            val y = size.height / 2f
            drawLine(
                color = accentColor.copy(alpha = 0.45f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }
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
