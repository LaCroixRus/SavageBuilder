package com.savagebuilder.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppSettings
import com.savagebuilder.app.model.DiceRollResult
import com.savagebuilder.app.model.RolledDieVisual
import com.savagebuilder.app.ui.theme.DarkBackground
import com.savagebuilder.app.ui.theme.DarkError
import com.savagebuilder.app.ui.theme.DarkOnBackground
import com.savagebuilder.app.ui.theme.DarkOnPrimary
import com.savagebuilder.app.ui.theme.DarkOnSecondaryContainer
import com.savagebuilder.app.ui.theme.DarkPrimary
import com.savagebuilder.app.ui.theme.DarkSecondary
import com.savagebuilder.app.ui.theme.DarkSecondaryContainer
import com.savagebuilder.app.ui.theme.DarkSurface
import com.savagebuilder.app.ui.theme.DarkSurfaceVariant
import com.savagebuilder.app.ui.theme.DiceOverlayColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun DiceRollPresentationHost(
    result: DiceRollResult?,
    settings: AppSettings,
    content: @Composable (popupResult: DiceRollResult?, autoDismissMs: Long?) -> Unit
) {
    val view = LocalView.current
    var activeOverlayResult by remember { mutableStateOf<DiceRollResult?>(null) }
    var lastHandledRollId by rememberSaveable { mutableLongStateOf(-1L) }

    LaunchedEffect(result?.rollId, settings.fullscreenDiceEnabled) {
        if (result == null) {
            activeOverlayResult = null
            return@LaunchedEffect
        }
        val isNewRoll = result.rollId != lastHandledRollId
        if (isNewRoll) {
            lastHandledRollId = result.rollId

            if (settings.hapticEnabled) {
                runCatching {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
            }
            if (settings.soundEnabled) {
                DiceSoundEffects.playRollSound(
                    isCriticalFailure = result.isCriticalFailure,
                    hasExplosionOrRaise = result.raises > 0
                )
            }

            if (settings.fullscreenDiceEnabled) {
                activeOverlayResult = result
                val hasExplosion = result.visualDice.any { it.explosionDepth > 0 || it.isExplodedExtra }
                val overlayDurationMs = settings.popupDuration.durationMs
                val critDelay = if (hasExplosion) 700L else 560L

                if (hasExplosion && settings.soundEnabled) {
                    launch {
                        delay(660L)
                        if (activeOverlayResult?.rollId == result.rollId) {
                            DiceSoundEffects.playRollSound(
                                isCriticalFailure = false,
                                hasExplosionOrRaise = true
                            )
                        }
                    }
                }
                if (settings.hapticEnabled && result.isCriticalFailure) {
                    launch {
                        delay(critDelay)
                        if (activeOverlayResult?.rollId == result.rollId) {
                            runCatching {
                                val critConst = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    HapticFeedbackConstants.REJECT
                                } else {
                                    HapticFeedbackConstants.LONG_PRESS
                                }
                                view.performHapticFeedback(critConst)
                            }
                        }
                    }
                }
                if (overlayDurationMs != null) {
                    delay(overlayDurationMs)
                    activeOverlayResult = null
                }
            } else {
                activeOverlayResult = null
                if (settings.hapticEnabled && result.isCriticalFailure) {
                    delay(120L)
                    runCatching {
                        val critConst = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            HapticFeedbackConstants.REJECT
                        } else {
                            HapticFeedbackConstants.LONG_PRESS
                        }
                        view.performHapticFeedback(critConst)
                    }
                }
            }
        } else if (!settings.fullscreenDiceEnabled) {
            activeOverlayResult = null
        }
    }

    val popupResult = if (activeOverlayResult == null) result else null
    val isManualMode = settings.popupDuration.durationMs == null

    Box(modifier = Modifier.fillMaxSize()) {
        content(popupResult, settings.popupDuration.durationMs)

        AnimatedVisibility(
            visible = activeOverlayResult != null,
            enter = fadeIn(animationSpec = tween(140)),
            exit = fadeOut(animationSpec = tween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            val overlayResult = activeOverlayResult
            if (overlayResult != null) {
                FullscreenArtDecoDiceOverlay(
                    result = overlayResult,
                    isManualMode = isManualMode,
                    onSkip = { activeOverlayResult = null }
                )
            }
        }

        BackHandler(enabled = activeOverlayResult != null) {
            activeOverlayResult = null
        }
    }
}

private data class DieMotionPlan(
    val die: RolledDieVisual,
    val targetNormX: Float,
    val targetNormY: Float,
    val startOffsetX: Float,
    val startOffsetY: Float,
    val initialRotationDeg: Float,
    val spinTotalDeg: Float,
    val bouncePhase: Float
)

@Composable
fun FullscreenArtDecoDiceOverlay(
    result: DiceRollResult,
    isManualMode: Boolean = false,
    onSkip: () -> Unit
) {
    val visualList = remember(result.rollId) {
        if (result.visualDice.isNotEmpty()) {
            result.visualDice
        } else {
            listOf(
                RolledDieVisual(
                    sides = result.traitDieSides.coerceIn(4, 20),
                    faceValue = result.traitRolls.firstOrNull() ?: result.finalResult
                )
            )
        }
    }

    val maxExplosionDepth = remember(visualList) {
        visualList.maxOfOrNull { it.explosionDepth } ?: 0
    }
    val baseTossMs = 560f
    val explosionStartFirstMs = 680f
    val explosionTossMs = 380f
    val explosionStepMs = remember(maxExplosionDepth) {
        when {
            maxExplosionDepth <= 1 -> 0f
            maxExplosionDepth == 2 -> 380f
            else -> (760f / (maxExplosionDepth - 1)).coerceAtLeast(180f)
        }
    }
    val totalAnimMs = remember(maxExplosionDepth, explosionStepMs) {
        if (maxExplosionDepth <= 0) {
            baseTossMs.toInt()
        } else {
            (explosionStartFirstMs + (maxExplosionDepth - 1) * explosionStepMs + explosionTossMs).toInt()
        }
    }

    val elapsedMs = remember(result.rollId) { Animatable(0f) }
    LaunchedEffect(result.rollId, totalAnimMs) {
        elapsedMs.snapTo(0f)
        elapsedMs.animateTo(
            targetValue = totalAnimMs.toFloat(),
            animationSpec = tween(durationMillis = totalAnimMs, easing = LinearEasing)
        )
    }

    val motionPlans = remember(result.rollId, visualList) {
        val rng = Random(result.rollId * 31L + 7L)
        val count = visualList.size.coerceAtLeast(1)
        val cols = when {
            count <= 2 -> count
            count <= 4 -> 2
            else -> 3
        }
        val rows = (count + cols - 1) / cols
        visualList.mapIndexed { idx, die ->
            val col = idx % cols
            val row = idx / cols
            val cellX = if (cols == 1) 0f else ((col.toFloat() / (cols - 1)) - 0.5f) * 1.15f
            val cellY = if (rows == 1) 0f else ((row.toFloat() / (rows - 1)) - 0.5f) * 0.9f
            val jitterX = (rng.nextFloat() - 0.5f) * 0.14f
            val jitterY = (rng.nextFloat() - 0.5f) * 0.12f
            val fromRight = idx % 2 == 0
            DieMotionPlan(
                die = die,
                targetNormX = (cellX + jitterX).coerceIn(-0.72f, 0.72f),
                targetNormY = (cellY + jitterY).coerceIn(-0.58f, 0.58f),
                startOffsetX = if (fromRight) 520f else -520f,
                startOffsetY = -580f - rng.nextFloat() * 240f,
                initialRotationDeg = rng.nextFloat() * 140f - 70f,
                spinTotalDeg = (if (fromRight) -1 else 1) * (540f + rng.nextFloat() * 360f),
                bouncePhase = rng.nextFloat() * 0.25f
            )
        }
    }

    val primaryGold = DarkPrimary
    val rubyAccent = DarkSecondary
    val obsidianBackdrop = DarkBackground.copy(alpha = 0.84f)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(obsidianBackdrop)
            .artDecoSunburst(
                lineColor = if (result.isCriticalFailure) rubyAccent else primaryGold,
                originXFraction = 0.5f,
                originYFraction = 0.45f,
                rayAlpha = 0.18f,
                archAlpha = 0.22f,
                rayCount = 20
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSkip
            )
            .testTag("dice_roll_fullscreen_overlay")
    ) {
        val stageWidthPx = with(density) { maxWidth.toPx() }
        val stageHeightPx = with(density) { maxHeight.toPx() }
        val spreadX = min(stageWidthPx * 0.34f, with(density) { 150.dp.toPx() })
        val spreadY = min(stageHeightPx * 0.22f, with(density) { 120.dp.toPx() })
        val dieSizeDp = when {
            visualList.size <= 2 -> 108.dp
            visualList.size <= 4 -> 92.dp
            else -> 76.dp
        }
        val dieSizePx = with(density) { dieSizeDp.toPx() }

        // Top roll title plaque
        Surface(
            color = DarkSurface.copy(alpha = 0.92f),
            shape = CutCornerShape(10.dp),
            border = BorderStroke(
                1.5.dp,
                if (result.isCriticalFailure) rubyAccent else primaryGold.copy(alpha = 0.85f)
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 24.dp, end = 24.dp)
                .widthIn(max = 420.dp)
        ) {
            Text(
                text = result.label.uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.2.sp),
                color = primaryGold,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }

        // Animated Dice Models (Wave 0: base dice; Wave 1+: delayed exploded dice)
        val nowMs = elapsedMs.value
        val allSettled = nowMs >= totalAnimMs - 60f

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            motionPlans.forEachIndexed { idx, plan ->
                val die = plan.die
                val startMs = if (die.explosionDepth <= 0) {
                    0f
                } else {
                    explosionStartFirstMs + (die.explosionDepth - 1) * explosionStepMs
                }
                val durMs = if (die.explosionDepth <= 0) baseTossMs else explosionTossMs
                val rawT = ((nowMs - startMs) / durMs).coerceIn(0f, 1f)

                if (die.explosionDepth == 0 || nowMs >= startMs) {
                    // FastOutSlowIn-style cubic ease-out
                    val inv = 1f - rawT
                    val easedT = 1f - inv * inv * inv
                    val settled = rawT >= 0.88f
                    val bounceLift = abs(sin(easedT * PI.toFloat() * 2.5f)) * (1f - easedT) * (1f - easedT) * 72f

                    val targetX = plan.targetNormX * spreadX
                    val targetY = plan.targetNormY * spreadY
                    val curX = targetX + plan.startOffsetX * (1f - easedT)
                    val curY = targetY + plan.startOffsetY * (1f - easedT) - bounceLift
                    val rotDeg = plan.initialRotationDeg + plan.spinTotalDeg * (1f - easedT)
                    val dynamicScale = 0.72f + 0.34f * easedT - 0.06f * (easedT * easedT)

                    // Golden flare ring when this die rolled max and triggers an explosion wave
                    val nextWaveStartMs = explosionStartFirstMs + die.explosionDepth * explosionStepMs
                    val explosionTriggerWindow = die.faceValue == die.sides &&
                        die.explosionDepth < maxExplosionDepth &&
                        nowMs in (startMs + durMs * 0.82f)..(nextWaveStartMs + 260f)
                    val burstPulseAlpha = if (explosionTriggerWindow) {
                        val p = ((nowMs - (startMs + durMs * 0.82f)) / 360f).coerceIn(0f, 1f)
                        sin(p * PI.toFloat()).coerceIn(0f, 1f) * 0.85f
                    } else 0f

                    val displayNum = if (settled) {
                        die.faceValue
                    } else {
                        val cycle = ((rawT * 12f).toInt() + idx * 3) % die.sides.coerceAtLeast(4)
                        cycle + 1
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
                            .graphicsLayer {
                                scaleX = dynamicScale
                                scaleY = dynamicScale
                                alpha = if (die.explosionDepth > 0) (rawT / 0.18f).coerceIn(0f, 1f) else 1f
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(dieSizeDp)
                        ) {
                            val isExploded = die.isExplodedExtra
                            val isWild = die.isWildDie
                            val isCrit = result.isCriticalFailure

                            Spacer(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawWithCache {
                                        val (fillStart, fillEnd, rimColor) = resolveArtDecoPolyDieColors(
                                            isWildDie = isWild,
                                            isExploded = isExploded,
                                            isCriticalFailure = isCrit
                                        )
                                        val geometry = buildArtDecoPolyDieGeometry(
                                            sides = die.sides,
                                            width = size.width,
                                            height = size.height,
                                            dieRadius = dieSizePx * 0.43f,
                                            fillStart = fillStart,
                                            fillEnd = fillEnd,
                                            rimColor = rimColor,
                                            facetColor = rimColor.copy(alpha = if (isExploded) 0.45f else 0.34f),
                                            outerStrokePx = 2.4.dp.toPx(),
                                            facetStrokePx = 1.dp.toPx(),
                                            drawShadow = true,
                                            shadowStrokePx = 6.dp.toPx()
                                        )
                                        val pulseRadius = dieSizePx * 0.56f
                                        val pulseStroke = Stroke(width = 3.5.dp.toPx())
                                        onDrawBehind {
                                            if (burstPulseAlpha > 0.02f) {
                                                drawCircle(
                                                    color = primaryGold.copy(alpha = burstPulseAlpha * 0.45f),
                                                    radius = pulseRadius,
                                                    style = pulseStroke
                                                )
                                            }
                                            rotate(degrees = rotDeg) {
                                                drawCachedArtDecoPolyDieShape(geometry)
                                            }
                                        }
                                    }
                            )

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$displayNum",
                                    style = if (visualList.size <= 2) {
                                        MaterialTheme.typography.headlineMedium
                                    } else {
                                        MaterialTheme.typography.titleLarge
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    color = when {
                                        isCrit -> DarkOnSecondaryContainer
                                        isExploded -> DarkOnPrimary
                                        else -> DiceOverlayColors.DieTextIvory
                                    }
                                )
                                Text(
                                    text = "d${die.sides}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        isExploded -> DarkOnPrimary.copy(alpha = 0.85f)
                                        else -> primaryGold.copy(alpha = 0.92f)
                                    }
                                )
                            }
                        }

                        val hasBadge = die.isWildDie || die.isExplodedExtra || die.isRaiseDie ||
                            die.isBonusDamageDie || !die.customTag.isNullOrBlank()
                        if (hasBadge) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                color = when {
                                    die.isWildDie -> DarkSecondaryContainer
                                    die.isBonusDamageDie -> MaterialTheme.colorScheme.tertiaryContainer
                                    else -> DarkSurfaceVariant
                                },
                                shape = CutCornerShape(4.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        die.isWildDie -> rubyAccent
                                        die.isBonusDamageDie -> MaterialTheme.colorScheme.tertiary
                                        else -> primaryGold
                                    }
                                )
                            ) {
                                val prefix = die.customTag?.takeIf { it.isNotBlank() }
                                val roleLabel = when {
                                    die.isWildDie -> stringResource(R.string.dice_overlay_wild_label)
                                    die.isExplodedExtra -> stringResource(R.string.dice_overlay_explosion_label)
                                    die.isBonusDamageDie -> null
                                    die.isRaiseDie -> stringResource(R.string.dice_overlay_raise_label)
                                    else -> null
                                }
                                val badgeText = when {
                                    prefix != null && roleLabel != null -> "$prefix • $roleLabel"
                                    prefix != null -> prefix
                                    roleLabel != null -> roleLabel
                                    die.isBonusDamageDie -> stringResource(R.string.dice_overlay_bonus_die_label)
                                    else -> ""
                                }
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        die.isWildDie -> DarkOnSecondaryContainer
                                        die.isBonusDamageDie -> MaterialTheme.colorScheme.onTertiaryContainer
                                        else -> primaryGold
                                    },
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom hint & crit fail / outcome teaser
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 52.dp, start = 24.dp, end = 24.dp)
        ) {
            if (result.isCriticalFailure && allSettled) {
                Surface(
                    color = DarkSecondaryContainer,
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, rubyAccent)
                ) {
                    Text(
                        text = stringResource(R.string.dice_overlay_crit_fail_banner),
                        style = MaterialTheme.typography.titleSmall,
                        color = DarkOnSecondaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
            Text(
                text = stringResource(
                    if (isManualMode) R.string.dice_overlay_tap_close_hint
                    else R.string.dice_overlay_tap_hint
                ),
                style = MaterialTheme.typography.labelMedium,
                color = DarkOnBackground.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )
        }
    }
}

internal fun buildArtDecoPolyDieVertices(
    sides: Int,
    cx: Float,
    cy: Float,
    dieRadius: Float
): List<Offset> {
    val r = dieRadius
    return when {
        sides <= 4 -> {
            // d4 equilateral pyramid triangle
            (0 until 3).map { i ->
                val angle = -PI / 2.0 + i * (2.0 * PI / 3.0)
                Offset(cx + (cos(angle) * r).toFloat(), cy + (sin(angle) * r).toFloat() + r * 0.1f)
            }
        }
        sides == 6 -> {
            // d6 Art-Deco beveled octagon-square
            val s = r * 0.88f
            val cut = s * 0.28f
            listOf(
                Offset(cx - s + cut, cy - s),
                Offset(cx + s - cut, cy - s),
                Offset(cx + s, cy - s + cut),
                Offset(cx + s, cy + s - cut),
                Offset(cx + s - cut, cy + s),
                Offset(cx - s + cut, cy + s),
                Offset(cx - s, cy + s - cut),
                Offset(cx - s, cy - s + cut)
            )
        }
        sides == 8 -> {
            // d8 vertical octahedron diamond
            listOf(
                Offset(cx, cy - r * 1.05f),
                Offset(cx + r * 0.85f, cy),
                Offset(cx, cy + r * 1.05f),
                Offset(cx - r * 0.85f, cy)
            )
        }
        sides == 10 -> {
            // d10 elongated kite / trapezohedron
            listOf(
                Offset(cx, cy - r * 1.08f),
                Offset(cx + r * 0.88f, cy - r * 0.14f),
                Offset(cx + r * 0.56f, cy + r * 0.62f),
                Offset(cx, cy + r * 1.06f),
                Offset(cx - r * 0.56f, cy + r * 0.62f),
                Offset(cx - r * 0.88f, cy - r * 0.14f)
            )
        }
        sides == 12 -> {
            // d12 regular pentagon dodecahedron silhouette
            (0 until 5).map { i ->
                val angle = -PI / 2.0 + i * (2.0 * PI / 5.0)
                Offset(cx + (cos(angle) * r * 1.02f).toFloat(), cy + (sin(angle) * r * 1.02f).toFloat())
            }
        }
        else -> {
            // d20 regular hexagon icosahedron silhouette
            (0 until 6).map { i ->
                val angle = -PI / 2.0 + i * (2.0 * PI / 6.0)
                Offset(cx + (cos(angle) * r * 1.02f).toFloat(), cy + (sin(angle) * r * 1.02f).toFloat())
            }
        }
    }
}

internal class CachedArtDecoPolyDieGeometry(
    val outerPath: Path,
    val innerPath: Path,
    val spokes: Array<Pair<Offset, Offset>>,
    val fillBrush: Brush,
    val shadowStroke: Stroke?,
    val outerStroke: Stroke,
    val facetStroke: Stroke,
    val facetSpokeWidth: Float,
    val rimColor: Color,
    val facetColor: Color
)

internal fun buildArtDecoPolyDieGeometry(
    sides: Int,
    width: Float,
    height: Float,
    dieRadius: Float,
    fillStart: Color,
    fillEnd: Color,
    rimColor: Color,
    facetColor: Color,
    outerStrokePx: Float,
    facetStrokePx: Float,
    drawShadow: Boolean = true,
    shadowStrokePx: Float = 0f
): CachedArtDecoPolyDieGeometry {
    val cx = width / 2f
    val cy = height / 2f
    val r = dieRadius
    val vertices = buildArtDecoPolyDieVertices(sides = sides, cx = cx, cy = cy, dieRadius = r)

    val outerPath = Path().apply {
        vertices.forEachIndexed { idx, pt ->
            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
        }
        close()
    }
    val innerRadiusScale = 0.62f
    val innerPath = Path().apply {
        vertices.forEachIndexed { idx, pt ->
            val ix = cx + (pt.x - cx) * innerRadiusScale
            val iy = cy + (pt.y - cy) * innerRadiusScale
            if (idx == 0) moveTo(ix, iy) else lineTo(ix, iy)
        }
        close()
    }
    val spokes = Array(vertices.size) { idx ->
        val pt = vertices[idx]
        pt to Offset(
            x = cx + (pt.x - cx) * innerRadiusScale,
            y = cy + (pt.y - cy) * innerRadiusScale
        )
    }

    return CachedArtDecoPolyDieGeometry(
        outerPath = outerPath,
        innerPath = innerPath,
        spokes = spokes,
        fillBrush = Brush.linearGradient(
            colors = listOf(fillStart, fillEnd),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r)
        ),
        shadowStroke = if (drawShadow) Stroke(width = shadowStrokePx, join = StrokeJoin.Miter) else null,
        outerStroke = Stroke(width = outerStrokePx, join = StrokeJoin.Miter),
        facetStroke = Stroke(width = facetStrokePx),
        facetSpokeWidth = (facetStrokePx * 0.9f).coerceAtLeast(0.6f),
        rimColor = rimColor,
        facetColor = facetColor
    )
}

internal fun DrawScope.drawCachedArtDecoPolyDieShape(geometry: CachedArtDecoPolyDieGeometry) {
    geometry.shadowStroke?.let { shadow ->
        drawPath(
            path = geometry.outerPath,
            color = Color.Black.copy(alpha = 0.42f),
            style = shadow
        )
    }
    drawPath(path = geometry.outerPath, brush = geometry.fillBrush)
    drawPath(path = geometry.innerPath, color = geometry.facetColor, style = geometry.facetStroke)
    for (spoke in geometry.spokes) {
        drawLine(
            color = geometry.facetColor,
            start = spoke.first,
            end = spoke.second,
            strokeWidth = geometry.facetSpokeWidth
        )
    }
    drawPath(path = geometry.outerPath, color = geometry.rimColor, style = geometry.outerStroke)
}

internal fun DrawScope.drawArtDecoPolyDieShape(
    sides: Int,
    dieRadius: Float,
    fillStart: Color,
    fillEnd: Color,
    rimColor: Color,
    facetColor: Color,
    outerStrokePx: Float,
    facetStrokePx: Float,
    drawShadow: Boolean = true,
    shadowStrokePx: Float = 6.dp.toPx()
) {
    drawCachedArtDecoPolyDieShape(
        buildArtDecoPolyDieGeometry(
            sides = sides,
            width = size.width,
            height = size.height,
            dieRadius = dieRadius,
            fillStart = fillStart,
            fillEnd = fillEnd,
            rimColor = rimColor,
            facetColor = facetColor,
            outerStrokePx = outerStrokePx,
            facetStrokePx = facetStrokePx,
            drawShadow = drawShadow,
            shadowStrokePx = shadowStrokePx
        )
    )
}

private fun resolveArtDecoPolyDieColors(
    isWildDie: Boolean,
    isExploded: Boolean,
    isCriticalFailure: Boolean
): Triple<Color, Color, Color> = when {
    isCriticalFailure -> Triple(
        DiceOverlayColors.CritFillStart,
        DiceOverlayColors.CritFillEnd,
        DarkError
    )
    isExploded -> Triple(
        DiceOverlayColors.ExplodedFillStart,
        DiceOverlayColors.ExplodedFillEnd,
        DiceOverlayColors.ExplodedRim
    )
    isWildDie -> Triple(
        DiceOverlayColors.WildFillStart,
        DiceOverlayColors.WildFillEnd,
        DarkPrimary
    )
    else -> Triple(
        DiceOverlayColors.DefaultFillStart,
        DiceOverlayColors.DefaultFillEnd,
        DarkPrimary
    )
}
