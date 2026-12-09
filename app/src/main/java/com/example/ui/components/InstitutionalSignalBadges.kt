package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ConfidenceBreakdown
import com.example.model.ConfidenceSizingTier
import com.example.model.FourPhaseChecklist
import com.example.model.TradingSymbol
import com.example.model.VolatilityRegime
import com.example.ui.TerminalCopy
import com.example.ui.theme.BullionGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily

/**
 * Glowing AI Setup Confidence Score Gauge (0%–100%) + Risk Sizing Advice + R:R Badge.
 * - 80%–100% (Emerald / Gold): "HIGH CONVICTION • 1.5%–2% RISK"
 * - 60%–79% (Amber): "MODERATE SETUP • 0.5%–1% RISK"
 * - Below 60% (Red): "LOW PROBABILITY • STANDBY / NO TRADE"
 */
@Composable
fun ConfidenceScoreGaugeCard(
    copy: TerminalCopy,
    scorePercent: Int,
    breakdown: ConfidenceBreakdown?,
    riskRewardRatio: String?,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val isKhmer = copy.analystCredit.contains("អ្នកវិភាគ")
    val clampedScore = scorePercent.coerceIn(0, 100)
    val tier = breakdown?.tier ?: ConfidenceSizingTier.fromScore(clampedScore)

    val animatedFraction by animateFloatAsState(
        targetValue = clampedScore / 100f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "confidence_gauge_sweep"
    )

    val primaryGlow: Color
    val secondaryGlow: Color
    val tierTextColor: Color
    val tierBg: Color
    val tierBorder: Color

    when (tier) {
        ConfidenceSizingTier.HIGH_CONVICTION -> {
            primaryGlow = colors.buy
            secondaryGlow = BullionGold
            tierTextColor = colors.buyText
            tierBg = colors.buyContainer
            tierBorder = colors.buyBorder
        }
        ConfidenceSizingTier.MODERATE_SETUP -> {
            primaryGlow = colors.standby
            secondaryGlow = BullionGold
            tierTextColor = colors.standbyText
            tierBg = colors.standbyContainer
            tierBorder = colors.standbyBorder
        }
        ConfidenceSizingTier.LOW_PROBABILITY -> {
            primaryGlow = colors.sell
            secondaryGlow = colors.sell.copy(alpha = 0.7f)
            tierTextColor = colors.sellText
            tierBg = colors.sellContainer
            tierBorder = colors.sellBorder
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("confidence_score_gauge_card"),
        color = colors.surface.copy(alpha = 0.90f),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.1.dp, tierBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Glowing Circular Arc Gauge
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .testTag("confidence_circular_gauge"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(72.dp)) {
                    val strokePx = 6.5.dp.toPx()
                    val inset = strokePx / 2f + 3.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    // Soft radial ambient glow behind the ring
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = if (colors.isDark) 0.28f else 0.16f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.56f
                        ),
                        radius = size.minDimension * 0.56f
                    )

                    // Background track arc (270-degree cockpit dial)
                    drawArc(
                        color = colors.border.copy(alpha = 0.75f),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Outer soft bloom stroke
                    val sweep = (270f * animatedFraction).coerceAtLeast(8f)
                    drawArc(
                        color = primaryGlow.copy(alpha = 0.30f),
                        startAngle = 135f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx + 5.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Crisp glowing gradient arc
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(primaryGlow, secondaryGlow, primaryGlow)
                        ),
                        startAngle = 135f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$clampedScore%",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = tierTextColor
                    )
                    Text(
                        text = "SCORE",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 7.5.sp,
                        color = colors.textMuted
                    )
                }
            }

            // Risk Sizing Advice + Factor Pills + R:R
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = copy.setupConfidenceTitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = colors.goldContainer,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "R:R ${riskRewardRatio ?: "—"}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = colors.goldText,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Risk Sizing Advice Pill
                Surface(
                    color = tierBg,
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, tierBorder),
                    modifier = Modifier.testTag("confidence_risk_sizing_badge")
                ) {
                    Text(
                        text = if (isKhmer) tier.labelKm else tier.labelEn,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = tierTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.5.dp)
                    )
                }

                // 4-Factor Telemetry Alignment Micro-Strip
                if (breakdown != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FactorMiniChip("HTF", breakdown.htfAligned, Modifier.weight(1f))
                        FactorMiniChip("RSI/EMA", breakdown.rsiEmaAligned, Modifier.weight(1.25f))
                        FactorMiniChip("ATR", breakdown.atrHealthy, Modifier.weight(0.95f))
                        FactorMiniChip("KZ", breakdown.inKillzone, Modifier.weight(0.9f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FactorMiniChip(
    label: String,
    aligned: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val textColor = if (aligned) colors.buyText else colors.textMuted
    val bgColor = if (aligned) colors.buyContainer.copy(alpha = 0.65f) else colors.inputBg
    val borderColor = if (aligned) colors.buyBorder else colors.border
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(5.dp))
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (aligned) "$label ✓" else label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.2.sp,
            color = textColor,
            maxLines = 1
        )
    }
}

/**
 * Compact 4-Phase Institutional Reversal Verification Row inside every Signal Card:
 * [1] Liquidity Sweep | [2] Momentum / RSI Divergence | [3] Full-Body Displacement | [4] FVG Entry Zone
 */
@Composable
fun FourPhaseChecklistCard(
    copy: TerminalCopy,
    checklist: FourPhaseChecklist,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val passed = checklist.passedCount
    val countColor = when {
        passed >= 4 -> colors.buyText
        passed >= 2 -> colors.standbyText
        else -> colors.sellText
    }
    val countBg = when {
        passed >= 4 -> colors.buyContainer
        passed >= 2 -> colors.standbyContainer
        else -> colors.sellContainer
    }
    val countBorder = when {
        passed >= 4 -> colors.buyBorder
        passed >= 2 -> colors.standbyBorder
        else -> colors.sellBorder
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("four_phase_checklist_card"),
        color = colors.surface.copy(alpha = 0.90f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = copy.fourPhaseTitle,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = countBg,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, countBorder)
                ) {
                    Text(
                        text = "$passed/4 CHECKED",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = countColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PhaseCheckCell(
                    label = copy.phase1Label,
                    passed = checklist.liquiditySweep,
                    testTag = "phase_1_cell",
                    modifier = Modifier.weight(1f)
                )
                PhaseCheckCell(
                    label = copy.phase2Label,
                    passed = checklist.momentumRsiDivergence,
                    testTag = "phase_2_cell",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PhaseCheckCell(
                    label = copy.phase3Label,
                    passed = checklist.fullBodyDisplacement,
                    testTag = "phase_3_cell",
                    modifier = Modifier.weight(1f)
                )
                PhaseCheckCell(
                    label = copy.phase4Label,
                    passed = checklist.fvgEntryZone,
                    testTag = "phase_4_cell",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PhaseCheckCell(
    label: String,
    passed: Boolean,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val accent = if (passed) colors.buyText else colors.sellText.copy(alpha = 0.85f)
    val bg = if (passed) colors.buyContainer.copy(alpha = 0.55f) else colors.inputBg
    val border = if (passed) colors.buyBorder else colors.border

    Surface(
        modifier = modifier.testTag(testTag),
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.9.dp, border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 5.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (passed) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                contentDescription = if (passed) "Passed" else "Not confirmed",
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = if (passed) FontWeight.Bold else FontWeight.Medium,
                fontSize = 9.5.sp,
                color = if (passed) colors.textPrimary else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Automatic Live Market Regime Pill driven by EMA alignment & ATR(14):
 * "TRENDING EXPANSION" | "RANGE / CONSOLIDATION" | "HIGH-VOLATILITY SPIKE"
 */
@Composable
fun VolatilityRegimePill(
    regime: VolatilityRegime,
    isKhmer: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val (accent, bg, border, icon) = when (regime) {
        VolatilityRegime.TRENDING_EXPANSION -> RegimePillVisuals(
            accent = colors.buyText,
            bg = colors.buyContainer,
            border = colors.buyBorder,
            icon = Icons.Rounded.TrendingUp
        )
        VolatilityRegime.RANGE_CONSOLIDATION -> RegimePillVisuals(
            accent = colors.standbyText,
            bg = colors.standbyContainer,
            border = colors.standbyBorder,
            icon = Icons.Rounded.ShowChart
        )
        VolatilityRegime.HIGH_VOLATILITY_SPIKE -> RegimePillVisuals(
            accent = colors.sellText,
            bg = colors.sellContainer,
            border = colors.sellBorder,
            icon = Icons.Rounded.Bolt
        )
    }

    Surface(
        modifier = modifier.testTag("volatility_regime_pill"),
        color = bg,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = regime.labelEn,
                tint = accent,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = if (isKhmer) regime.labelKm else regime.labelEn,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.2.sp,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class RegimePillVisuals(
    val accent: Color,
    val bg: Color,
    val border: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

/**
 * ATR-Protected Stop Loss Shield Pill inside BUY/SELL Signal Cards (+0.5x ATR buffer beyond swing H/L).
 */
@Composable
fun AtrProtectedSlBanner(
    copy: TerminalCopy,
    symbol: TradingSymbol,
    protectedSlPrice: Double,
    atrBufferHalf: Double?,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("atr_protected_sl_banner"),
        color = colors.goldContainer.copy(alpha = 0.85f),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = copy.atrProtectedSlLabel,
                    tint = colors.goldText,
                    modifier = Modifier.size(14.dp)
                )
                Column {
                    Text(
                        text = copy.atrProtectedSlLabel,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = colors.goldText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (atrBufferHalf != null && atrBufferHalf > 0.0) {
                        Text(
                            text = "${copy.atrBufferNote}: ±${symbol.formatRawNumber(atrBufferHalf)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = symbol.formatPrice(protectedSlPrice),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = colors.sellText
            )
        }
    }
}
