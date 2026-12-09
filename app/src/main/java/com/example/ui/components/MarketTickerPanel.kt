package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LiquidityPoolCalculator
import com.example.model.MarketRegime
import com.example.model.MarketSnapshot
import com.example.model.TechnicalIndicators
import com.example.model.Timeframe
import com.example.model.TradingSymbol
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold
import java.util.Locale

@Composable
fun MarketTickerPanel(
    copy: TerminalCopy,
    symbol: TradingSymbol,
    snapshot: MarketSnapshot?,
    indicatorTab: Timeframe,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectQuickSymbol: (TradingSymbol) -> Unit,
    onSelectIndicatorTab: (Timeframe) -> Unit,
    onRefresh: () -> Unit,
    onOpenManualPrice: () -> Unit,
    isLiveFxActive: Boolean = false,
    exnessOverrideInput: String = "",
    onExnessOverrideChange: (String) -> Unit = {},
    onApplyQuickMt5Price: (String) -> Unit = {},
    onClearMt5Override: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val spinDegrees = if (isLoading) {
        val spinTransition = rememberInfiniteTransition(label = "refresh_spin")
        spinTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spin_angle"
        ).value
    } else 0f

    val isLiveActive = snapshot != null && !snapshot.isManualOverride && snapshot.isLiveFeed
    val livePulseAlpha = if (isLiveActive) {
        val pulseTransition = rememberInfiniteTransition(label = "live_feed_pulse")
        pulseTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "live_dot_alpha"
        ).value
    } else 1f

    val shimmerAlpha = if (isLoading && snapshot == null) {
        val shimmerTransition = rememberInfiniteTransition(label = "shimmer")
        shimmerTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.65f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750),
                repeatMode = RepeatMode.Reverse
            ),
            label = "shimmer_alpha"
        ).value
    } else 0.4f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("market_ticker_panel"),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Instant Switcher Pills (XAUUSD, BTCUSD, XAUT, ETHUSD) + 15s Auto-sync tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TradingSymbol.telemetryQuickPills.forEach { quickSym ->
                        val selected = quickSym == symbol
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) colors.gold else colors.inputBg)
                                .border(
                                    1.dp,
                                    if (selected) colors.gold else colors.border,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable { onSelectQuickSymbol(quickSym) }
                                .padding(horizontal = 10.dp)
                                .testTag("telemetry_pill_${quickSym.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = quickSym.shortPill,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) OnBullionGold else colors.textPrimary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = copy.autoRefreshNote,
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 10.sp,
                    color = colors.textMuted
                )
            }

            // Active Symbol + Live Source + Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = symbol.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.goldText
                        )
                        val isManual = snapshot?.isManualOverride == true
                        val badgeColor = when {
                            snapshot == null -> colors.standbyText
                            isManual -> colors.goldText
                            else -> colors.buyText
                        }
                        val badgeText = when {
                            snapshot == null -> if (isLoading) copy.syncingBadge else copy.offlineBadge
                            isManual -> copy.manualBadge
                            else -> copy.liveBadge
                        }
                        Surface(
                            color = badgeColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = if (isLiveActive) livePulseAlpha else 1f))
                                )
                                Text(
                                    text = badgeText,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontSize = 10.sp,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (snapshot != null) {
                            VolatilityRegimePill(
                                regime = snapshot.volatilityRegimeFor(indicatorTab),
                                isKhmer = copy.analystCredit.contains("អ្នកវិភាគ")
                            )
                        }
                    }

                    if (snapshot != null) {
                        Text(
                            text = "${snapshot.sourceLabel} · ${snapshot.lastUpdatedGmt7} GMT+7",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenManualPrice,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("manual_price_button"),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.inputBg,
                            contentColor = colors.textPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = copy.manualPriceBtn,
                            modifier = Modifier.size(15.dp),
                            tint = colors.goldText
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = copy.manualPriceBtn,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    }

                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("refresh_market_button"),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, colors.buyBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.buyContainer,
                            contentColor = colors.buyText
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = copy.refreshBtn,
                            modifier = Modifier
                                .size(17.dp)
                                .rotate(if (isLoading) spinDegrees else 0f)
                        )
                    }
                }
            }

            // Sleek Compact "Sync Exness MT5 Price" Inline Override Bar
            Mt5QuickSyncBar(
                copy = copy,
                symbol = symbol,
                snapshot = snapshot,
                overrideInput = exnessOverrideInput,
                onOverrideInputChange = onExnessOverrideChange,
                onApplyMt5Price = onApplyQuickMt5Price,
                onClearOverride = onClearMt5Override,
                showCompactPriceHeader = false
            )

            // Price Display or Skeleton Shimmer
            if (isLoading && snapshot == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.border.copy(alpha = shimmerAlpha))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.border.copy(alpha = shimmerAlpha * 0.7f))
                    )
                }
            } else if (snapshot != null) {
                val isPositive = snapshot.change24hPercent >= 0.0
                val changeColor = if (isPositive) colors.buyText else colors.sellText
                val changeBg = if (isPositive) colors.buyContainer else colors.sellContainer

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = symbol.formatPrice(snapshot.currentPrice),
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.textPrimary,
                            modifier = Modifier.testTag("current_price_text")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = changeBg,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPositive) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                                        contentDescription = null,
                                        tint = changeColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%+.2f%%", snapshot.change24hPercent),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = changeColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "24H",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(copy.dailyHigh, fontFamily = NotoSansKhmerFamily, fontSize = 10.sp, color = colors.buyText)
                            Text(
                                text = symbol.formatPrice(snapshot.dailyHigh),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(copy.dailyLow, fontFamily = NotoSansKhmerFamily, fontSize = 10.sp, color = colors.sellText)
                            Text(
                                text = symbol.formatPrice(snapshot.dailyLow),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Live 0.5x ATR-Protected Stop Loss Buffer Strip (Anti-Spread Stop-Hunt Shield)
                val activeInd = snapshot.indicatorsFor(indicatorTab)
                if (activeInd != null && activeInd.atr14 > 0.0) {
                    Surface(
                        color = colors.inputBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_atr_buffer_strip")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = colors.goldText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${copy.atrProtectedSlLabel} (${indicatorTab.code})",
                                        fontFamily = NotoSansKhmerFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = colors.goldText
                                    )
                                }
                                Text(
                                    text = "±${symbol.formatRawNumber(activeInd.atrBufferHalf)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    color = colors.textPrimary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "BUY SL: ${symbol.formatPrice(activeInd.atrProtectedBuySl)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp,
                                    color = colors.buyText
                                )
                                Text(
                                    text = "SELL SL: ${symbol.formatPrice(activeInd.atrProtectedSellSl)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp,
                                    color = colors.sellText
                                )
                            }
                        }
                    }
                }

                // Live AI Market Regime Banner
                val regime = snapshot.overallRegime
                val (regimeColor, regimeBg, regimeBorder) = when (regime) {
                    MarketRegime.STRONG_BULLISH -> Triple(colors.buyText, colors.buyContainer, colors.buyBorder)
                    MarketRegime.STRONG_BEARISH -> Triple(colors.sellText, colors.sellContainer, colors.sellBorder)
                    MarketRegime.CONSOLIDATION_STANDBY -> Triple(colors.standbyText, colors.standbyContainer, colors.standbyBorder)
                }

                Surface(
                    color = regimeBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, regimeBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("market_regime_badge")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = copy.regimeLabel,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary
                        )
                        Text(
                            text = copy.regimeText(regime),
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = regimeColor
                        )
                    }
                }
            } else if (errorMessage != null) {
                Surface(
                    color = colors.standbyContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.standbyBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = colors.standbyText
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            // Multi-Timeframe Matrix Bar (M1, M5, M15, H1, H4, D1)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = copy.multiTfMatrixTitle,
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.inputBg)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Timeframe.entries.forEach { tf ->
                        val selected = indicatorTab == tf
                        val tfInd = snapshot?.indicatorsByTimeframe?.get(tf)
                        val dotColor = when (tfInd?.regime) {
                            MarketRegime.STRONG_BULLISH -> colors.buy
                            MarketRegime.STRONG_BEARISH -> colors.sell
                            MarketRegime.CONSOLIDATION_STANDBY -> colors.standby
                            null -> colors.textMuted.copy(alpha = 0.4f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) colors.gold else Color.Transparent)
                                .then(
                                    if (selected) {
                                        Modifier.shimmerGoldBorder(
                                            shape = RoundedCornerShape(8.dp),
                                            enabled = isLiveFxActive,
                                            borderWidth = 1.4.dp
                                        )
                                    } else Modifier
                                )
                                .clickable { onSelectIndicatorTab(tf) }
                                .testTag("indicator_tab_${tf.code.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = tf.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) OnBullionGold else colors.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) OnBullionGold else dotColor)
                                )
                            }
                        }
                    }
                }
            }

            // Indicator Matrix Details for Selected Timeframe
            val activeIndicators = snapshot?.indicatorsFor(indicatorTab)
            if (activeIndicators != null) {
                IndicatorsMatrix(symbol = symbol, indicators = activeIndicators)
            } else {
                Text(
                    text = if (isLoading) {
                        "Scanning M1, M5, M15, H1, H4, D1 RSI(14), EMA 20/50/200, Bollinger Bands & ATR(14)…"
                    } else {
                        "Tap Refresh to load live M1–D1 multi-timeframe indicators or attach a chart screenshot."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }

            // Institutional GMT+7 Liquidity Pools & Order Flow Magnets (directly below Bollinger 20,2)
            val liquidityMap = remember(snapshot?.currentPrice, snapshot?.candlesByTimeframe) {
                LiquidityPoolCalculator.compute(snapshot)
            }
            if (liquidityMap != null) {
                LiquidityPoolsPanel(
                    copy = copy,
                    symbol = symbol,
                    poolMap = liquidityMap
                )
            }
        }
    }
}

@Composable
private fun IndicatorsMatrix(
    symbol: TradingSymbol,
    indicators: TechnicalIndicators
) {
    val colors = LocalTerminalColors.current
    val rsiColor = when {
        indicators.rsi14 >= 70.0 -> colors.sellText
        indicators.rsi14 <= 30.0 -> colors.buyText
        indicators.rsi14 > 52.0 -> colors.buyText
        indicators.rsi14 < 48.0 -> colors.sellText
        else -> colors.standbyText
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                title = "RSI (14) · ${indicators.timeframe.code}",
                value = String.format(Locale.US, "%.1f", indicators.rsi14),
                subtitle = indicators.rsiZone,
                accent = rsiColor,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                title = "ATR (14) VOLATILITY",
                value = symbol.formatRawNumber(indicators.atr14),
                subtitle = indicators.recentCandlePattern,
                accent = colors.goldText,
                modifier = Modifier.weight(1f)
            )
        }

        // EMA 20 / 50 / 200 Alignment Card
        Surface(
            color = colors.inputBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EMA 20 / 50 / 200",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Text(
                        text = indicators.trendBias,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            indicators.trendBias.startsWith("Bullish") -> colors.buyText
                            indicators.trendBias.startsWith("Bearish") -> colors.sellText
                            else -> colors.standbyText
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    EmaChip("20", symbol.formatPrice(indicators.ema20), colors.goldText)
                    EmaChip("50", symbol.formatPrice(indicators.ema50), colors.buyText)
                    EmaChip("200", symbol.formatPrice(indicators.ema200), colors.textSecondary)
                }
            }
        }

        // Bollinger Bands (20,2)
        Surface(
            color = colors.inputBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BOLLINGER (20,2)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("U:", style = MaterialTheme.typography.labelSmall, color = colors.sellText)
                        Text(
                            text = symbol.formatPrice(indicators.bollingerUpper),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("L:", style = MaterialTheme.typography.labelSmall, color = colors.buyText)
                        Text(
                            text = symbol.formatPrice(indicators.bollingerLower),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = modifier,
        color = colors.inputBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EmaChip(period: String, formattedValue: String, accent: Color) {
    val colors = LocalTerminalColors.current
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = "EMA $period",
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
        Text(
            text = formattedValue,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun ManualPriceDialog(
    copy: TerminalCopy,
    symbol: TradingSymbol,
    currentSnapshot: MarketSnapshot?,
    onDismiss: () -> Unit,
    onConfirm: (price: String, high: String, low: String) -> Unit
) {
    val colors = LocalTerminalColors.current
    var priceText by remember(currentSnapshot) {
        mutableStateOf(currentSnapshot?.let { symbol.formatRawNumber(it.currentPrice) } ?: "")
    }
    var highText by remember(currentSnapshot) {
        mutableStateOf(currentSnapshot?.let { symbol.formatRawNumber(it.dailyHigh) } ?: "")
    }
    var lowText by remember(currentSnapshot) {
        mutableStateOf(currentSnapshot?.let { symbol.formatRawNumber(it.dailyLow) } ?: "")
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.gold,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.gold,
        focusedLabelColor = colors.goldText,
        unfocusedLabelColor = colors.textSecondary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        shape = RoundedCornerShape(18.dp),
        title = {
            Column {
                Text(
                    text = "${copy.manualDialogTitle} · ${symbol.displayName}",
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = colors.goldText
                )
                Text(
                    text = copy.manualDialogSubtitle,
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("${symbol.displayName} Price") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_price_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = highText,
                        onValueChange = { highText = it },
                        label = { Text(copy.dailyHigh) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lowText,
                        onValueChange = { lowText = it },
                        label = { Text(copy.dailyLow) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(priceText, highText, lowText) },
                enabled = priceText.replace(",", "").trim().toDoubleOrNull()?.let { it > 0.0 } == true,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.gold,
                    contentColor = OnBullionGold
                ),
                modifier = Modifier.testTag("confirm_manual_price_button")
            ) {
                Text(copy.applyQuote, fontFamily = NotoSansKhmerFamily, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(copy.cancel, fontFamily = NotoSansKhmerFamily, color = colors.textSecondary)
            }
        }
    )
}

/**
 * Compact, sleek "Sync Exness MT5 Price" bar shown at the top of both Chart & AI Signal tabs
 * so traders can lock Entry/SL/TP1-TP3 to their exact Exness XAUUSDm broker quote in one tap.
 */
@Composable
fun Mt5QuickSyncBar(
    copy: TerminalCopy,
    symbol: TradingSymbol,
    snapshot: MarketSnapshot?,
    overrideInput: String,
    onOverrideInputChange: (String) -> Unit,
    onApplyMt5Price: (String) -> Unit,
    onClearOverride: () -> Unit,
    showCompactPriceHeader: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val isManual = snapshot?.isManualOverride == true
    val isLiveActive = snapshot != null && !isManual && snapshot.isLiveFeed
    val livePulseAlpha = if (isLiveActive) {
        val pulse = rememberInfiniteTransition(label = "quick_live_pulse")
        pulse.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "quick_live_alpha"
        ).value
    } else 1f

    val parsedValid = overrideInput.replace(",", "").trim().toDoubleOrNull()?.let { it > 0.0 } == true

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mt5_quick_sync_bar"),
        color = colors.inputBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isManual) colors.gold.copy(alpha = 0.7f) else colors.border
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (showCompactPriceHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text = symbol.displayName,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = colors.goldText
                        )
                        Text(
                            text = snapshot?.let { symbol.formatPrice(it.currentPrice) } ?: "—",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.testTag("ai_top_live_price_text")
                        )
                    }
                    val badgeColor = when {
                        snapshot == null -> colors.standbyText
                        isManual -> colors.goldText
                        else -> colors.buyText
                    }
                    val badgeText = when {
                        snapshot == null -> copy.syncingBadge
                        isManual -> copy.manualBadge
                        else -> copy.liveBadge
                    }
                    Surface(
                        color = badgeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor.copy(alpha = if (isLiveActive) livePulseAlpha else 1f))
                            )
                            Text(
                                text = badgeText,
                                fontFamily = NotoSansKhmerFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = overrideInput,
                    onValueChange = onOverrideInputChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = copy.mt5SyncPlaceholder,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.5.sp,
                            color = colors.textMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = copy.mt5SyncLabel,
                            tint = colors.goldText,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        focusedBorderColor = colors.gold,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.gold
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mt5_quick_sync_input")
                )

                Button(
                    onClick = { onApplyMt5Price(overrideInput) },
                    enabled = parsedValid,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mt5_quick_sync_apply_button"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.gold,
                        contentColor = OnBullionGold,
                        disabledContainerColor = colors.cardElevated,
                        disabledContentColor = colors.textMuted
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = copy.mt5SyncApplyBtn,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = copy.mt5SyncApplyBtn,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                }

                if (isManual) {
                    OutlinedButton(
                        onClick = onClearOverride,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("mt5_quick_sync_reset_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.border),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.surface,
                            contentColor = colors.textSecondary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Reset to live feed",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

