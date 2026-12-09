package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.SignalParser
import com.example.model.AnalysisUiState
import com.example.model.ParsedSignalCard
import com.example.model.SignalDirection
import com.example.model.SignalHistoryEntry
import com.example.model.SignalOutcome
import com.example.model.TradingSymbol
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun SignalOutputPanel(
    copy: TerminalCopy,
    isAdmin: Boolean,
    analysisState: AnalysisUiState,
    signalHistory: List<SignalHistoryEntry>,
    onCopySignal: (String) -> Unit,
    onShareSignal: (String) -> Unit,
    onRetry: () -> Unit,
    onUpdateHistoryOutcome: (String, SignalOutcome) -> Unit,
    onClearHistory: () -> Unit,
    activeSymbol: TradingSymbol = TradingSymbol.XAUUSD,
    activeTimeframeCode: String? = null,
    isLiveFxActive: Boolean = false,
    onSendToLotCalc: (TradingSymbol, ParsedSignalCard, String?) -> Unit = { _, _, _ -> },
    showHistorySection: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("signal_output_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (analysisState) {
            is AnalysisUiState.Idle -> IdleEmptyStateCard(copy)

            is AnalysisUiState.Loading -> LoadingShimmerCard(copy)

            is AnalysisUiState.Streaming -> {
                AnimatedVisibility(
                    visible = analysisState.parsedCard != null,
                    enter = fadeIn() + slideInVertically { -it / 4 }
                ) {
                    analysisState.parsedCard?.let { card ->
                        LuxurySignalCard(
                            copy = copy,
                            symbol = activeSymbol,
                            card = card,
                            subtitle = "Streaming Live Signal…",
                            isLiveFxActive = isLiveFxActive,
                            onSendToLotCalc = {
                                onSendToLotCalc(activeSymbol, card, activeTimeframeCode)
                            },
                            onCopySignal = onCopySignal,
                            onShareSignal = { onShareSignal(analysisState.rawText) }
                        )
                    }
                }
                AnalysisBreakdownCard(
                    copy = copy,
                    isAdmin = isAdmin,
                    analysisBody = analysisState.analysisBody.ifBlank { analysisState.rawText },
                    isStreaming = true,
                    metaSubtitle = "Streaming institutional SMC analysis…",
                    isPreOpenMarketClosed = analysisState.parsedCard == null && analysisState.isPreOpenMarketClosed,
                    reopenLabel = analysisState.marketClosedReopenLabel
                )
            }

            is AnalysisUiState.Success -> {
                analysisState.parsedCard?.let { card ->
                    LuxurySignalCard(
                        copy = copy,
                        symbol = analysisState.symbol,
                        card = card,
                        subtitle = "${analysisState.symbol.displayName} · ${analysisState.timeframe.code} · ${analysisState.generatedAtGmt7} GMT+7",
                        isLiveFxActive = isLiveFxActive,
                        onSendToLotCalc = {
                            onSendToLotCalc(analysisState.symbol, card, analysisState.timeframe.code)
                        },
                        onCopySignal = onCopySignal,
                        onShareSignal = {
                            val sharePayload = if (card.isPreOpenMarketClosed) {
                                "⚠️ MARKET CLOSED — PRE-OPEN SETUP ONLY\n\n${analysisState.rawText}"
                            } else {
                                analysisState.rawText
                            }
                            onShareSignal(sharePayload)
                        }
                    )
                }

                AnalysisBreakdownCard(
                    copy = copy,
                    isAdmin = isAdmin,
                    analysisBody = analysisState.analysisBody.ifBlank { analysisState.rawText },
                    isStreaming = false,
                    metaSubtitle = buildString {
                        append("${analysisState.symbol.displayName} (${analysisState.timeframe.code})")
                        append(" · ${analysisState.generatedAtGmt7} GMT+7")
                        if (analysisState.usedChartImage) append(" · Chart Vision ✓")
                    },
                    isPreOpenMarketClosed = analysisState.parsedCard == null && analysisState.isPreOpenMarketClosed,
                    reopenLabel = analysisState.marketClosedReopenLabel,
                    onCopyFallback = if (analysisState.parsedCard == null) {
                        {
                            val fallbackText = if (analysisState.isPreOpenMarketClosed) {
                                "⚠️ MARKET CLOSED — PRE-OPEN SETUP ONLY\n\n${analysisState.rawText}"
                            } else {
                                analysisState.rawText
                            }
                            onCopySignal(fallbackText)
                        }
                    } else null
                )
            }

            is AnalysisUiState.Error -> ErrorOutputCard(
                copy = copy,
                message = analysisState.message,
                onRetry = onRetry
            )
        }

        if (showHistorySection) {
            SignalHistoryCard(
                copy = copy,
                isAdmin = isAdmin,
                history = signalHistory,
                onCopy = onCopySignal,
                onUpdateOutcome = onUpdateHistoryOutcome,
                onClearHistory = onClearHistory
            )
        }
    }
}

@Composable
private fun LuxurySignalCard(
    copy: TerminalCopy,
    symbol: TradingSymbol,
    card: ParsedSignalCard,
    subtitle: String,
    isLiveFxActive: Boolean,
    onSendToLotCalc: () -> Unit,
    onCopySignal: (String) -> Unit,
    onShareSignal: () -> Unit
) {
    val colors = LocalTerminalColors.current
    var justCopied by remember(card.copyableSignalText) { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(2200L)
            justCopied = false
        }
    }

    val (accent, accentText, containerBg, borderColor) = when (card.direction) {
        SignalDirection.BUY -> Quadruple(colors.buy, colors.buyText, colors.buyContainer, colors.buyBorder)
        SignalDirection.SELL -> Quadruple(colors.sell, colors.sellText, colors.sellContainer, colors.sellBorder)
        SignalDirection.STANDBY -> Quadruple(colors.standby, colors.standbyText, colors.standbyContainer, colors.standbyBorder)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(accent, borderColor, accent.copy(alpha = 0.7f))
                )
            )
            .padding(1.5.dp)
            .testTag("structured_signal_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.5.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = if (colors.isDark) 0.16f else 0.08f),
                            containerBg
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mandatory Closed-Market Pre-Open Warning Badge at very top of generated signal card
            if (card.isPreOpenMarketClosed) {
                PreOpenMarketClosedBadge(
                    reopenLabel = card.marketClosedReopenLabel,
                    isKhmer = copy.analystCredit.contains("អ្នកវិភាគ")
                )
            }

            // Top Badges: Direction + Volatility Regime Pill + Timestamp
            val isKhmer = copy.analystCredit.contains("អ្នកវិភាគ")
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accentText.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = copy.directionBadge(card.direction),
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = accentText,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    card.volatilityRegime?.let { volRegime ->
                        VolatilityRegimePill(
                            regime = volRegime,
                            isKhmer = isKhmer
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }

            // Glowing AI Setup Confidence Gauge (0%–100%) & Risk Sizing Advice + R:R
            val resolvedScore = card.setupConfidenceScore
                ?: card.confidencePercent
                ?: if (card.direction == SignalDirection.STANDBY) 45 else 72
            ConfidenceScoreGaugeCard(
                copy = copy,
                scorePercent = resolvedScore,
                breakdown = card.confidenceBreakdown,
                riskRewardRatio = card.riskRewardRatio
            )

            // Official Formatted Xaut Signal Card Box (Text Selection unlocked ONLY for Admin)
            val renderSignalContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface.copy(alpha = 0.92f))
                        .border(1.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = card.headerLine,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    if (card.actionLine.isNotBlank()) {
                        Text(
                            text = card.actionLine,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = accentText
                        )
                    }
                    if (card.stopLossLine.isNotBlank()) {
                        Text(
                            text = card.stopLossLine,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = colors.sellText
                        )
                    }
                    card.atrProtectedSlPrice?.let { protectedSl ->
                        AtrProtectedSlBanner(
                            copy = copy,
                            symbol = symbol,
                            protectedSlPrice = protectedSl,
                            atrBufferHalf = card.atrBufferAmount
                        )
                    }
                    if (card.tp1Line.isNotBlank()) {
                        Text(
                            text = card.tp1Line,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = colors.buyText
                        )
                    }
                    if (card.tp2Line.isNotBlank()) {
                        Text(
                            text = card.tp2Line,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = colors.goldText
                        )
                    }
                    card.extraLines.forEach { line ->
                        Text(
                            text = line,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 12.5.sp,
                            color = colors.textPrimary
                        )
                    }
                    card.macroNewsImpactLine?.let { macroLine ->
                        Spacer(modifier = Modifier.height(2.dp))
                        Surface(
                            color = colors.goldContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = macroLine,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                lineHeight = 15.5.sp,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = copy.analystCredit,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = colors.goldText
                    )
                }
            }

            SelectionContainer { renderSignalContent() }

            // Active 5-Pillar Strategy Confluence Tags Row
            if (card.strategyConfluenceTags.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signal_strategy_tags_row"),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = copy.activeStrategiesTitle,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = colors.textMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        card.strategyConfluenceTags.forEach { tag ->
                            Surface(
                                color = colors.goldContainer.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = tag,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = colors.goldText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Pillar 5 Market Condition Matrix: Primary Risk Warning Callout Box (EN / ខ្មែរ)
            val riskWarningText = if (isKhmer) {
                card.primaryRiskWarningKm ?: card.volatilityRegime?.primaryRiskWarningKm
            } else {
                card.primaryRiskWarningEn ?: card.volatilityRegime?.primaryRiskWarningEn
            }
            if (!riskWarningText.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signal_primary_risk_warning_box"),
                    color = colors.sellContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, colors.sellBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = copy.primaryRiskWarningTitle,
                            tint = colors.sellText,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(17.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = copy.primaryRiskWarningTitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                color = colors.sellText
                            )
                            Text(
                                text = riskWarningText,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp,
                                lineHeight = 16.5.sp,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            // 4-Phase Institutional Reversal Verification Row ([1]..[4])
            card.fourPhaseChecklist?.let { checklist ->
                FourPhaseChecklistCard(
                    copy = copy,
                    checklist = checklist
                )
            }

            // One-Tap "Send to Lot Calc" Action (Available for all traders to size 1%–2% Exness risk)
            OutlinedButton(
                onClick = onSendToLotCalc,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .shimmerGoldBorder(
                        shape = RoundedCornerShape(12.dp),
                        enabled = isLiveFxActive,
                        borderWidth = 1.4.dp
                    )
                    .testTag("send_to_lot_calc_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.goldContainer,
                    contentColor = colors.goldText
                ),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Calculate,
                    contentDescription = copy.sendToLotCalcBtn,
                    tint = colors.goldText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = copy.sendToLotCalcBtn,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = colors.goldText
                )
            }

            // One-Click Copy & Share Controls (100% Standalone — No Telegram)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onCopySignal(card.copyableSignalText)
                        justCopied = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("copy_signal_button"),
                    shape = RoundedCornerShape(11.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (justCopied) colors.buy else accent,
                        contentColor = OnBullionGold
                    )
                ) {
                    Icon(
                        imageVector = if (justCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = copy.copySignalBtn,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (justCopied) copy.copiedSignalBtn else copy.copySignalBtn,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                OutlinedButton(
                    onClick = onShareSignal,
                    modifier = Modifier
                        .height(46.dp)
                        .testTag("share_signal_button"),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, borderColor),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.surface.copy(alpha = 0.85f),
                        contentColor = colors.textPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = copy.shareBtn,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = copy.shareBtn,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PreOpenMarketClosedBadge(
    reopenLabel: String?,
    isKhmer: Boolean
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pre_open_market_closed_badge"),
        color = colors.sellContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, colors.sellBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "⚠️ MARKET CLOSED — PRE-OPEN SETUP ONLY",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = colors.sellText
            )
            val subtitleText = if (isKhmer) {
                val opensPart = reopenLabel?.let { " · បើកវិញ $it" }.orEmpty()
                "ផ្សារបិទ — សម្រាប់រៀបចំផែនការមុនបើកផ្សារប៉ុណ្ណោះ (មិនមែនសម្រាប់ចូលអ័រឌ័រភ្លាមៗទេ)$opensPart"
            } else {
                val opensPart = reopenLabel?.let { " · Opens $it" }.orEmpty()
                "For Monday / reopen planning & chart review only — wait for live reopen$opensPart"
            }
            Text(
                text = subtitleText,
                fontFamily = NotoSansKhmerFamily,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                color = colors.textPrimary
            )
        }
    }
}

@Composable
private fun AnalysisBreakdownCard(
    copy: TerminalCopy,
    isAdmin: Boolean,
    analysisBody: String,
    isStreaming: Boolean,
    metaSubtitle: String,
    isPreOpenMarketClosed: Boolean = false,
    reopenLabel: String? = null,
    onCopyFallback: (() -> Unit)? = null
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("khmer_analysis_card"),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isPreOpenMarketClosed) {
                PreOpenMarketClosedBadge(
                    reopenLabel = reopenLabel,
                    isKhmer = copy.analystCredit.contains("អ្នកវិភាគ")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = copy.breakdownTitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = colors.goldText
                    )
                    Text(
                        text = metaSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
                if (isStreaming) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.gold
                    )
                } else if (onCopyFallback != null) {
                    OutlinedButton(
                        onClick = onCopyFallback,
                        modifier = Modifier.height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = copy.copySignalBtn,
                            tint = colors.goldText,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Copy", style = MaterialTheme.typography.labelMedium, color = colors.goldText)
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            if (isAdmin) {
                SelectionContainer {
                    FormattedMultilingualMarkdown(text = analysisBody)
                }
            } else {
                FormattedMultilingualMarkdown(text = analysisBody)
            }
        }
    }
}

@Composable
private fun FormattedMultilingualMarkdown(text: String) {
    val colors = LocalTerminalColors.current
    val lines = remember(text) { text.lines() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
            } else if (trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ")) {
                val heading = trimmed.trimStart('#', ' ').replace("**", "")
                Text(
                    text = heading,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    lineHeight = 22.sp,
                    color = colors.goldText,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else if (trimmed == "---" || trimmed == "***") {
                HorizontalDivider(
                    color = colors.borderSubtle,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                val annotated = remember(trimmed, colors.textPrimary) {
                    buildInlineBoldText(trimmed, colors.textPrimary)
                }
                Text(
                    text = annotated,
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 13.5.sp,
                    lineHeight = 23.sp,
                    color = colors.textPrimary
                )
            }
        }
    }
}

private fun buildInlineBoldText(line: String, primaryColor: Color) = buildAnnotatedString {
    val normalized = if (line.startsWith("* ") || line.startsWith("- ")) {
        "• " + line.substring(2)
    } else {
        line
    }
    var idx = 0
    while (idx < normalized.length) {
        val boldStart = normalized.indexOf("**", idx)
        if (boldStart == -1) {
            append(normalized.substring(idx))
            break
        }
        val boldEnd = normalized.indexOf("**", boldStart + 2)
        if (boldEnd == -1) {
            append(normalized.substring(idx))
            break
        }
        if (boldStart > idx) {
            append(normalized.substring(idx, boldStart))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryColor)) {
            append(normalized.substring(boldStart + 2, boldEnd))
        }
        idx = boldEnd + 2
    }
}

@Composable
fun SignalHistoryTabPanel(
    copy: TerminalCopy,
    isAdmin: Boolean,
    history: List<SignalHistoryEntry>,
    onCopy: (String) -> Unit,
    onUpdateOutcome: (String, SignalOutcome) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    var selectedSymbolFilter by remember { mutableStateOf("ALL") }

    val availableSymbols = remember(history) {
        val base = listOf("XAUUSD", "BTCUSD", "XAUT", "ETHUSD", "EURUSD")
        val fromHistory = history.map { it.symbol }.distinct()
        (base + fromHistory).distinct()
    }

    val filteredHistory = remember(history, selectedSymbolFilter) {
        if (selectedSymbolFilter == "ALL") history
        else history.filter { it.symbol.equals(selectedSymbolFilter, ignoreCase = true) }
    }

    val wins = remember(filteredHistory) { filteredHistory.count { it.outcome.isWin } }
    val losses = remember(filteredHistory) { filteredHistory.count { it.outcome.isLoss } }
    val breakevens = remember(filteredHistory) { filteredHistory.count { it.outcome == SignalOutcome.BREAKEVEN } }
    val pendingCount = remember(filteredHistory) { filteredHistory.count { it.outcome == SignalOutcome.PENDING } }
    val winLossDecided = wins + losses
    val winRateText = if (winLossDecided > 0) "${(wins * 100) / winLossDecided}%" else "—"
    val netR = remember(filteredHistory) {
        filteredHistory.sumOf { SignalParser.computeRealizedR(it) }
    }
    val hasResolvedTrades = remember(filteredHistory) {
        filteredHistory.any { it.outcome.isResolved }
    }
    val netRrText = if (hasResolvedTrades) {
        val prefix = if (netR > 0.005) "+" else ""
        String.format(Locale.US, "%s%.1fR", prefix, netR)
    } else "—"
    val netRrAccent = when {
        !hasResolvedTrades -> colors.textSecondary
        netR > 0.005 -> colors.buyText
        netR < -0.005 -> colors.sellText
        else -> colors.goldText
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_tab_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Institutional Top Summary Strip: Total Signals · Win Rate % · Net R:R
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_stats_summary_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HistoryKpiBox(
                label = copy.historyTotalSignals,
                value = "${filteredHistory.size}",
                subCaption = "${filteredHistory.size - pendingCount} closed · ${pendingCount}P",
                accent = colors.goldText,
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_kpi_total")
            )
            HistoryKpiBox(
                label = copy.historyWinRate,
                value = winRateText,
                subCaption = "${wins}W · ${losses}L · ${breakevens}BE",
                accent = if (winLossDecided > 0 && wins >= losses) colors.buyText else colors.info,
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_kpi_win_rate")
            )
            HistoryKpiBox(
                label = copy.historyNetRr,
                value = netRrText,
                subCaption = if (hasResolvedTrades) "Realized R" else "Tag outcomes",
                accent = netRrAccent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_kpi_net_rr")
            )
        }

        // Asset Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val allSelected = selectedSymbolFilter == "ALL"
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (allSelected) colors.gold else colors.card)
                    .border(
                        1.dp,
                        if (allSelected) colors.gold else colors.border,
                        RoundedCornerShape(9.dp)
                    )
                    .clickable { selectedSymbolFilter = "ALL" }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("history_filter_all")
            ) {
                Text(
                    text = "${copy.historyFilterAll} (${history.size})",
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = if (allSelected) OnBullionGold else colors.textSecondary
                )
            }

            availableSymbols.forEach { sym ->
                val count = history.count { it.symbol.equals(sym, ignoreCase = true) }
                val active = selectedSymbolFilter == sym
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) colors.gold else colors.card)
                        .border(
                            1.dp,
                            if (active) colors.gold else colors.border,
                            RoundedCornerShape(9.dp)
                        )
                        .clickable { selectedSymbolFilter = sym }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                        .testTag("history_filter_$sym")
                ) {
                    Text(
                        text = if (count > 0) "$sym ($count)" else sym,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (active) OnBullionGold else colors.textSecondary
                    )
                }
            }
        }

        SignalHistoryCard(
            copy = copy,
            isAdmin = isAdmin,
            history = filteredHistory,
            onCopy = onCopy,
            onUpdateOutcome = onUpdateOutcome,
            onClearHistory = onClearHistory
        )
    }
}

@Composable
private fun HistoryKpiBox(
    label: String,
    value: String,
    accent: Color,
    subCaption: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = modifier,
        color = colors.card,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = colors.textMuted
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                color = accent
            )
            if (!subCaption.isNullOrBlank()) {
                Text(
                    text = subCaption,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun SignalHistoryCard(
    copy: TerminalCopy,
    isAdmin: Boolean,
    history: List<SignalHistoryEntry>,
    onCopy: (String) -> Unit,
    onUpdateOutcome: (String, SignalOutcome) -> Unit,
    onClearHistory: () -> Unit
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("signal_history_panel"),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = colors.goldText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = copy.historyTitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = colors.textPrimary
                    )
                }

                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = copy.clearHistory,
                            tint = colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = copy.clearHistory,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 12.sp,
                            color = colors.textMuted
                        )
                    }
                }
            }

            if (history.isEmpty()) {
                Text(
                    text = copy.historyEmpty,
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 12.sp,
                    color = colors.textMuted
                )
            } else {
                history.forEach { entry ->
                    val dirColor = when (entry.direction) {
                        SignalDirection.BUY -> colors.buyText
                        SignalDirection.SELL -> colors.sellText
                        SignalDirection.STANDBY -> colors.standbyText
                    }
                    Surface(
                        color = colors.inputBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${entry.symbol} · ${entry.timeframe}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = dirColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (entry.isPreOpenSetup) {
                                        Surface(
                                            color = colors.sellContainer,
                                            shape = RoundedCornerShape(5.dp),
                                            border = BorderStroke(1.dp, colors.sellBorder)
                                        ) {
                                            Text(
                                                text = "PRE-OPEN",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 8.5.sp,
                                                color = colors.sellText,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                            )
                                        }
                                    }
                                    entry.confidencePercent?.let {
                                        Text(
                                            text = "$it%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    entry.riskRewardRatio?.let {
                                        Text(
                                            text = "R:R $it",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.goldText
                                        )
                                    }
                                }
                                Text(
                                    text = "${entry.timestampGmt7} GMT+7",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }

                            if (entry.actionLine.isNotBlank()) {
                                Text(
                                    text = entry.actionLine,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    color = colors.textPrimary
                                )
                            }

                            // 5 Institutional Status Tags: Pending, TP1 Hit, TP2 Hit, SL Hit, Breakeven + Realized R
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SignalOutcome.entries.forEach { outcome ->
                                        val active = entry.outcome == outcome
                                        val chipColor = when (outcome) {
                                            SignalOutcome.PENDING -> colors.standbyText
                                            SignalOutcome.TP1_HIT -> colors.buyText
                                            SignalOutcome.TP2_HIT -> colors.goldText
                                            SignalOutcome.SL_HIT -> colors.sellText
                                            SignalOutcome.BREAKEVEN -> colors.info
                                        }
                                        val chipBg = when (outcome) {
                                            SignalOutcome.PENDING -> colors.standbyContainer
                                            SignalOutcome.TP1_HIT -> colors.buyContainer
                                            SignalOutcome.TP2_HIT -> colors.goldContainer
                                            SignalOutcome.SL_HIT -> colors.sellContainer
                                            SignalOutcome.BREAKEVEN -> colors.info.copy(alpha = 0.16f)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(if (active) chipBg else Color.Transparent)
                                                .border(
                                                    1.dp,
                                                    if (active) chipColor else colors.border,
                                                    RoundedCornerShape(7.dp)
                                                )
                                                .clickable { onUpdateOutcome(entry.id, outcome) }
                                                .padding(horizontal = 8.dp, vertical = 4.5.dp)
                                                .testTag("history_outcome_${entry.id}_${outcome.code.lowercase()}")
                                        ) {
                                            Text(
                                                text = copy.outcomeLabel(outcome),
                                                fontFamily = NotoSansKhmerFamily,
                                                fontSize = 10.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                color = if (active) chipColor else colors.textMuted
                                            )
                                        }
                                    }
                                }

                                if (entry.outcome.isResolved) {
                                    val rVal = SignalParser.computeRealizedR(entry)
                                    val rColor = when {
                                        rVal > 0.005 -> colors.buyText
                                        rVal < -0.005 -> colors.sellText
                                        else -> colors.info
                                    }
                                    val rPrefix = if (rVal > 0.005) "+" else ""
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = String.format(Locale.US, "%s%.1fR", rPrefix, rVal),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        color = rColor
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = copy.copySignalBtn,
                                    tint = colors.goldText,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { onCopy(entry.copyableSignalText) }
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
private fun IdleEmptyStateCard(copy: TerminalCopy) {
    val colors = LocalTerminalColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
    ) {
        if (colors.isDark) {
            Image(
                painter = painterResource(id = R.drawable.img_terminal_hero_1796245581949),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.16f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.goldContainer)
                    .border(1.dp, colors.gold.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoGraph,
                    contentDescription = null,
                    tint = colors.goldText,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = copy.emptyTitle,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = colors.textPrimary
            )
            Text(
                text = copy.emptySubtitle,
                fontFamily = NotoSansKhmerFamily,
                fontSize = 12.5.sp,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun LoadingShimmerCard(copy: TerminalCopy) {
    val colors = LocalTerminalColors.current
    val pulse = rememberInfiniteTransition(label = "skeleton_pulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "skeleton_alpha"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(
                    color = colors.gold,
                    strokeWidth = 2.8.dp,
                    modifier = Modifier.size(26.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = copy.loadingTitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = colors.goldText
                    )
                    Text(
                        text = copy.loadingSubtitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 11.5.sp,
                        color = colors.textSecondary
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.border.copy(alpha = alpha))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.border.copy(alpha = alpha * 0.8f))
            )
        }
    }
}

@Composable
private fun ErrorOutputCard(
    copy: TerminalCopy,
    message: String,
    onRetry: () -> Unit
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analysis_error_card"),
        color = colors.sellContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.sellBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = colors.sellText
                )
                Text(
                    text = "AI Desk Notice",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.sellText,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = message,
                fontFamily = NotoSansKhmerFamily,
                fontSize = 12.5.sp,
                color = colors.textPrimary
            )
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.height(44.dp),
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(1.dp, colors.sellText.copy(alpha = 0.6f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = colors.sellText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(copy.retryBtn, fontFamily = NotoSansKhmerFamily, color = colors.sellText)
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
