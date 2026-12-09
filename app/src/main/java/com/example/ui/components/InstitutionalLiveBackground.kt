package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.MarketRegime
import com.example.ui.theme.LocalTerminalColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val ObsidianDeepTop = Color(0xFF05070D)
private val ObsidianDeepMid = Color(0xFF070B15)
private val ObsidianDeepBottom = Color(0xFF0A0F1C)
private val InstitutionalGoldGlow = Color(0xFFF5B041)
private val InstitutionalEmeraldGlow = Color(0xFF10B981)
private val InstitutionalCrimsonGlow = Color(0xFFEF4444)
private val InstitutionalSlateGlow = Color(0xFF64748B)
private val FintechGridColor = Color(0xFF1E293B)

private data class DataNodeParticle(
    val xFraction: Float,
    val ySeed: Float,
    val speedY: Float,
    val driftAmpX: Float,
    val driftFreq: Float,
    val phase: Float,
    val radiusDp: Float,
    val isGold: Boolean,
    val baseAlpha: Float
)

private data class GhostCandleSpec(
    val index: Int,
    val baseYFraction: Float,
    val bodyHeightFraction: Float,
    val wickUpFraction: Float,
    val wickDownFraction: Float,
    val bullish: Boolean,
    val phase: Float
)

/**
 * Multi-layered hardware-accelerated institutional dark-mode live animated background.
 *
 * Layers (Dark Mode):
 * 1. Obsidian-navy vertical/diagonal gradient (#05070D -> #0A0F1C)
 * 2. Market-reactive breathing corner radial ambient glows (#F5B041 6%–10% + regime tint)
 * 3. Ultra-fine 40dp fintech coordinate grid (#1E293B at 18% opacity) with gold intersection ticks
 * 4. Slow-moving perspective candlestick silhouettes & dual liquidity pulse waves
 * 5. Drifting gold & emerald data-node particles (60fps via withFrameNanos)
 *
 * Automatically halts its frame loop (0% animation CPU/GPU cost) when the app is backgrounded,
 * when Static Dark mode is selected (!isLiveFxEnabled), or when Light Mode is active.
 */
@Composable
fun InstitutionalLiveBackground(
    isDarkTheme: Boolean,
    isLiveFxEnabled: Boolean,
    isAppInForeground: Boolean,
    marketRegime: MarketRegime,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current

    if (!isDarkTheme) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background)
        )
        return
    }

    // Market-reactive accent glow colors with silky 1.2s transitions
    val targetUpperGlow = when (marketRegime) {
        MarketRegime.STRONG_BULLISH -> InstitutionalGoldGlow
        MarketRegime.STRONG_BEARISH -> Color(0xFFE07A38) // Crimson-amber warmth
        MarketRegime.CONSOLIDATION_STANDBY -> InstitutionalGoldGlow
    }
    val targetLowerGlow = when (marketRegime) {
        MarketRegime.STRONG_BULLISH -> InstitutionalEmeraldGlow
        MarketRegime.STRONG_BEARISH -> InstitutionalCrimsonGlow
        MarketRegime.CONSOLIDATION_STANDBY -> InstitutionalSlateGlow
    }
    val targetWaveSecondary = when (marketRegime) {
        MarketRegime.STRONG_BULLISH -> InstitutionalEmeraldGlow
        MarketRegime.STRONG_BEARISH -> InstitutionalCrimsonGlow
        MarketRegime.CONSOLIDATION_STANDBY -> InstitutionalSlateGlow
    }

    val upperGlowColor by animateColorAsState(
        targetValue = targetUpperGlow,
        animationSpec = tween(durationMillis = 1200),
        label = "bg_upper_glow"
    )
    val lowerGlowColor by animateColorAsState(
        targetValue = targetLowerGlow,
        animationSpec = tween(durationMillis = 1200),
        label = "bg_lower_glow"
    )
    val waveSecondaryColor by animateColorAsState(
        targetValue = targetWaveSecondary,
        animationSpec = tween(durationMillis = 1200),
        label = "bg_wave_secondary"
    )

    // Deterministic particles & ghost candles (zero per-frame allocations)
    val particles = remember {
        List(28) { i ->
            val seed = (i * 37 + 13) % 100
            val seed2 = (i * 53 + 29) % 100
            val seed3 = (i * 71 + 7) % 100
            DataNodeParticle(
                xFraction = (seed + 2f) / 104f,
                ySeed = seed2 / 100f,
                speedY = 0.011f + (seed3 % 18) * 0.0012f,
                driftAmpX = 0.012f + (seed % 10) * 0.002f,
                driftFreq = 0.35f + (seed2 % 7) * 0.08f,
                phase = i * 0.63f,
                radiusDp = 1.2f + (seed3 % 5) * 0.35f,
                isGold = i % 3 != 0,
                baseAlpha = 0.16f + (seed % 16) * 0.014f
            )
        }
    }

    val ghostCandles = remember {
        List(18) { idx ->
            val s = ((idx * 29 + 11) % 100) / 100f
            val h = 0.032f + ((idx * 17 + 5) % 9) * 0.007f
            GhostCandleSpec(
                index = idx,
                baseYFraction = 0.54f + sin(idx * 0.55f) * 0.07f + (s - 0.5f) * 0.04f,
                bodyHeightFraction = h,
                wickUpFraction = 0.015f + ((idx * 13) % 5) * 0.006f,
                wickDownFraction = 0.015f + ((idx * 19) % 5) * 0.006f,
                bullish = (idx % 5 != 1) && (idx % 7 != 3),
                phase = idx * 0.48f
            )
        }
    }

    val primaryWavePath = remember { Path() }
    val primaryFillPath = remember { Path() }
    val secondaryWavePath = remember { Path() }

    // Frame clock runs ONLY when Dark + Live FX + App in Foreground
    var animTimeSec by remember { mutableFloatStateOf(0f) }
    val shouldAnimate = isLiveFxEnabled && isAppInForeground

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    animTimeSec = (animTimeSec + deltaSec) % 3600f
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val t = if (isLiveFxEnabled) animTimeSec else 0f

        // 1. Base Layer: Deep Obsidian-Navy Gradient (#05070D -> #0A0F1C)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(ObsidianDeepTop, ObsidianDeepMid, ObsidianDeepBottom),
                start = Offset(0f, 0f),
                end = Offset(w * 0.35f, h)
            ),
            size = size
        )

        // 2. Breathing Radial Corner Ambient Glows (6%–10% opacity, market-reactive)
        val breathUpper = if (isLiveFxEnabled) {
            0.080f + 0.020f * sin(t * 0.42f)
        } else {
            0.070f
        }
        val breathLower = if (isLiveFxEnabled) {
            0.075f + 0.022f * cos(t * 0.36f + 1.1f)
        } else {
            0.062f
        }

        val upperRadius = max(w, h) * 0.64f
        val upperCenter = Offset(
            x = w * (0.88f + if (isLiveFxEnabled) 0.03f * sin(t * 0.25f) else 0f),
            y = h * (0.12f + if (isLiveFxEnabled) 0.02f * cos(t * 0.22f) else 0f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    upperGlowColor.copy(alpha = breathUpper),
                    upperGlowColor.copy(alpha = breathUpper * 0.35f),
                    Color.Transparent
                ),
                center = upperCenter,
                radius = upperRadius
            ),
            radius = upperRadius,
            center = upperCenter
        )

        val lowerRadius = max(w, h) * 0.68f
        val lowerCenter = Offset(
            x = w * (0.12f + if (isLiveFxEnabled) 0.03f * cos(t * 0.21f) else 0f),
            y = h * (0.86f + if (isLiveFxEnabled) 0.02f * sin(t * 0.27f) else 0f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    lowerGlowColor.copy(alpha = breathLower),
                    InstitutionalGoldGlow.copy(alpha = breathLower * 0.30f),
                    Color.Transparent
                ),
                center = lowerCenter,
                radius = lowerRadius
            ),
            radius = lowerRadius,
            center = lowerCenter
        )

        // 3. Ultra-Fine 40dp Institutional Fintech Coordinate Grid (#1E293B at 18% opacity)
        val gridSpacing = 40.dp.toPx().coerceAtLeast(24f)
        val gridLineColor = FintechGridColor.copy(alpha = 0.18f)
        val gridTickColor = InstitutionalGoldGlow.copy(alpha = 0.08f)
        val gridStroke = 1f

        var x = 0f
        var colIdx = 0
        while (x <= w) {
            drawLine(
                color = gridLineColor,
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = gridStroke
            )
            x += gridSpacing
            colIdx++
        }

        var y = 0f
        var rowIdx = 0
        while (y <= h) {
            drawLine(
                color = gridLineColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = gridStroke
            )
            // Subtle institutional coordinate crosshairs every 3rd grid node
            if (rowIdx % 3 == 1) {
                var cx = gridSpacing
                var c = 1
                while (cx < w) {
                    if (c % 3 == 1) {
                        val tick = 3.dp.toPx()
                        drawLine(gridTickColor, Offset(cx - tick, y), Offset(cx + tick, y), strokeWidth = 1f)
                        drawLine(gridTickColor, Offset(cx, y - tick), Offset(cx, y + tick), strokeWidth = 1f)
                    }
                    cx += gridSpacing
                    c++
                }
            }
            y += gridSpacing
            rowIdx++
        }

        // 4. Perspective Ghost Candlesticks & Dual Liquidity Pulse Waves
        val candleSlotWidth = w / 14f
        val candleBodyWidth = (candleSlotWidth * 0.34f).coerceIn(5.dp.toPx(), 12.dp.toPx())
        val scrollOffsetPx = if (isLiveFxEnabled) (t * 8.dp.toPx()) % (candleSlotWidth * ghostCandles.size) else 0f

        ghostCandles.forEach { candle ->
            val rawX = candle.index * candleSlotWidth - scrollOffsetPx
            val totalSpan = candleSlotWidth * ghostCandles.size
            val cx = ((rawX % totalSpan) + totalSpan) % totalSpan - candleSlotWidth
            if (cx < -candleSlotWidth || cx > w + candleSlotWidth) return@forEach

            val pulse = if (isLiveFxEnabled) 1f + 0.12f * sin(t * 0.65f + candle.phase) else 1f
            val centerY = h * candle.baseYFraction
            val bodyH = h * candle.bodyHeightFraction * pulse
            val topY = centerY - bodyH * 0.5f
            val bottomY = centerY + bodyH * 0.5f
            val wickTopY = topY - h * candle.wickUpFraction
            val wickBottomY = bottomY + h * candle.wickDownFraction

            // Edge alpha taper so candles never pop abruptly at screen borders
            val edgeFade = (minOf(cx / (w * 0.14f), (w - cx) / (w * 0.14f))).coerceIn(0f, 1f)
            val candleTint = if (candle.bullish) {
                if (marketRegime == MarketRegime.STRONG_BEARISH) InstitutionalGoldGlow else InstitutionalEmeraldGlow
            } else {
                if (marketRegime == MarketRegime.STRONG_BEARISH) InstitutionalCrimsonGlow else InstitutionalGoldGlow
            }
            val bodyAlpha = 0.045f * edgeFade
            val wickAlpha = 0.070f * edgeFade

            drawLine(
                color = candleTint.copy(alpha = wickAlpha),
                start = Offset(cx, wickTopY),
                end = Offset(cx, wickBottomY),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawRect(
                color = candleTint.copy(alpha = bodyAlpha),
                topLeft = Offset(cx - candleBodyWidth * 0.5f, topY),
                size = Size(candleBodyWidth, bodyH)
            )
        }

        // Liquidity Pulse Wave 1 (Gold-Amber Horizon)
        primaryWavePath.reset()
        primaryFillPath.reset()
        secondaryWavePath.reset()

        val waveSegments = 40
        val baseY1 = h * 0.60f
        val baseY2 = h * 0.67f
        val amp1 = h * 0.036f
        val amp2 = h * 0.026f

        for (i in 0..waveSegments) {
            val frac = i / waveSegments.toFloat()
            val px = frac * w
            val angle1 = frac * (2f * PI.toFloat()) * 1.4f - t * 0.32f
            val angle2 = frac * (2f * PI.toFloat()) * 2.1f + t * 0.24f
            val py1 = baseY1 + sin(angle1) * amp1 + cos(angle1 * 0.5f + 0.8f) * (amp1 * 0.45f)
            val py2 = baseY2 + cos(angle2) * amp2 + sin(angle2 * 0.6f) * (amp2 * 0.40f)

            if (i == 0) {
                primaryWavePath.moveTo(px, py1)
                primaryFillPath.moveTo(px, py1)
                secondaryWavePath.moveTo(px, py2)
            } else {
                primaryWavePath.lineTo(px, py1)
                primaryFillPath.lineTo(px, py1)
                secondaryWavePath.lineTo(px, py2)
            }
        }
        primaryFillPath.lineTo(w, h)
        primaryFillPath.lineTo(0f, h)
        primaryFillPath.close()

        drawPath(
            path = primaryFillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    upperGlowColor.copy(alpha = 0.035f),
                    Color.Transparent
                ),
                startY = baseY1 - amp1,
                endY = h
            )
        )
        drawPath(
            path = primaryWavePath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    InstitutionalGoldGlow.copy(alpha = 0.14f),
                    upperGlowColor.copy(alpha = 0.16f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = secondaryWavePath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    waveSecondaryColor.copy(alpha = 0.11f),
                    waveSecondaryColor.copy(alpha = 0.14f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        )

        // 5. Drifting Gold & Emerald Data-Node Particles (Live FX Mode)
        if (isLiveFxEnabled) {
            particles.forEach { p ->
                val yNorm = ((p.ySeed - t * p.speedY) % 1f + 1f) % 1f
                val xNorm = (p.xFraction + sin(t * p.driftFreq + p.phase) * p.driftAmpX).coerceIn(0.02f, 0.98f)
                val edgeFade = (minOf(yNorm / 0.10f, (1f - yNorm) / 0.10f)).coerceIn(0f, 1f)
                val twinkle = 0.72f + 0.28f * sin(t * 1.4f + p.phase)
                val alpha = (p.baseAlpha * edgeFade * twinkle).coerceIn(0f, 0.45f)

                val particleColor = if (p.isGold) {
                    InstitutionalGoldGlow
                } else {
                    if (marketRegime == MarketRegime.STRONG_BEARISH) InstitutionalCrimsonGlow else InstitutionalEmeraldGlow
                }
                val center = Offset(xNorm * w, yNorm * h)
                val coreRadius = p.radiusDp.dp.toPx()

                // Soft outer aura
                drawCircle(
                    color = particleColor.copy(alpha = alpha * 0.28f),
                    radius = coreRadius * 2.6f,
                    center = center
                )
                // Crisp inner data node
                drawCircle(
                    color = particleColor.copy(alpha = alpha),
                    radius = coreRadius,
                    center = center
                )
            }
        }
    }
}

/**
 * Subtle metallic gold animated shimmer border for active Timeframe pills and primary gold CTAs.
 * Automatically pauses its animation (zero overhead) when [enabled] is false (Static Dark / Light / Background).
 */
fun Modifier.shimmerGoldBorder(
    shape: Shape,
    enabled: Boolean,
    borderWidth: Dp = 1.5.dp,
    baseColor: Color = Color(0x66F5B041),
    highlightColor: Color = Color(0xFFFFF3C4)
): Modifier = composed {
    if (!enabled) {
        return@composed this.drawWithContent {
            drawContent()
            val strokePx = borderWidth.toPx()
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(
                outline = outline,
                color = baseColor,
                style = Stroke(width = strokePx)
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "gold_shimmer_border")
    val progress by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gold_shimmer_offset"
    )

    this.drawWithContent {
        drawContent()
        val strokePx = borderWidth.toPx()
        val outline = shape.createOutline(size, layoutDirection, this)
        val span = max(size.width, size.height).coerceAtLeast(1f)
        val bandStart = (progress - 0.35f) * span
        val bandEnd = (progress + 0.35f) * span

        val brush = Brush.linearGradient(
            colors = listOf(
                baseColor,
                Color(0xDDF5C451),
                highlightColor,
                Color(0xDDF5C451),
                baseColor
            ),
            start = Offset(bandStart, 0f),
            end = Offset(bandEnd, size.height)
        )
        drawOutline(
            outline = outline,
            brush = brush,
            style = Stroke(width = strokePx)
        )
    }
}
