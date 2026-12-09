package com.example.data

import com.example.model.ConfidenceBreakdown
import com.example.model.ConfidenceSizingTier
import com.example.model.FourPhaseChecklist
import com.example.model.GoldMacroSnapshot
import com.example.model.LiquidityLevel
import com.example.model.MarketSnapshot
import com.example.model.ParsedSignalCard
import com.example.model.SignalDirection
import com.example.model.SmcStructureBias
import com.example.model.StrategyFocus
import com.example.model.Timeframe
import com.example.model.TradingSessionInfo
import com.example.model.TradingSymbol
import com.example.model.VolatilityRegime
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Institutional quantitative scoring & protection engine for Xaut Signal:
 * 1. Computes Setup Confidence Score (0%–100%) & Risk Sizing Advice from HTF alignment,
 *    RSI/EMA confluence, ATR volatility regime, GMT+7 Killzone timing, and 4-Phase verification.
 * 2. Computes ATR-Protected Stop Loss (adding 0.5x ATR(14) buffer beyond structural swing high/low).
 * 3. Cross-checks the 4-Phase Institutional Reversal Checklist with live OHLC telemetry and
 *    embeds Confidence Score, Risk Sizing, ATR-Protected SL, and 4-Phase status into copyable signal text.
 */
object InstitutionalSetupAnalyzer {

    fun enrichParsedCard(
        card: ParsedSignalCard,
        symbol: TradingSymbol,
        timeframe: Timeframe,
        marketSnapshot: MarketSnapshot?,
        sessionInfo: TradingSessionInfo,
        goldMacroSnapshot: GoldMacroSnapshot? = null,
        strategyFocus: StrategyFocus = StrategyFocus.AUTO_ALL_5
    ): ParsedSignalCard {
        val execInd = marketSnapshot?.indicatorsFor(timeframe)
        val h4Ind = marketSnapshot?.indicatorsByTimeframe?.get(Timeframe.H4)
        val h1Ind = marketSnapshot?.indicatorsByTimeframe?.get(Timeframe.H1)
        val baseRegime = execInd?.volatilityRegime ?: VolatilityRegime.RANGE_CONSOLIDATION
        val volatilityRegime = if (goldMacroSnapshot?.activeVolatilityAlert != null) {
            VolatilityRegime.HIGH_VOLATILITY_SPIKE
        } else {
            baseRegime
        }

        // 1. Merge AI-parsed 4-Phase Checklist with live OHLC telemetry
        val aiChecklist = card.fourPhaseChecklist
        val checklist = if (aiChecklist != null) {
            FourPhaseChecklist(
                liquiditySweep = aiChecklist.liquiditySweep || (execInd?.hasLiquiditySweep == true),
                momentumRsiDivergence = aiChecklist.momentumRsiDivergence || (execInd?.hasRsiDivergence == true),
                fullBodyDisplacement = aiChecklist.fullBodyDisplacement ||
                    (execInd?.hasFullBodyDisplacement == true && card.direction != SignalDirection.STANDBY),
                fvgEntryZone = aiChecklist.fvgEntryZone || (execInd?.hasDisplacementFvg == true)
            )
        } else {
            val isActionable = card.direction != SignalDirection.STANDBY
            FourPhaseChecklist(
                liquiditySweep = execInd?.hasLiquiditySweep == true || (isActionable && (card.confidencePercent ?: 0) >= 72),
                momentumRsiDivergence = execInd?.hasRsiDivergence == true ||
                    (execInd != null && ((card.direction == SignalDirection.BUY && execInd.rsi14 > 53.0) ||
                        (card.direction == SignalDirection.SELL && execInd.rsi14 < 47.0))),
                fullBodyDisplacement = execInd?.hasFullBodyDisplacement == true ||
                    (isActionable && execInd?.isWickLiquidityGrabOnly != true),
                fvgEntryZone = execInd?.hasDisplacementFvg == true ||
                    (isActionable && (card.confidencePercent ?: 0) >= 80)
            )
        }

        // 2. Compute ATR-Protected SL (+0.5x ATR buffer beyond structural swing high/low)
        val atr14 = execInd?.atr14 ?: 0.0
        val halfAtr = if (atr14 > 0.0) atr14 * 0.5 else null
        val entryRef = card.entryPrice ?: marketSnapshot?.currentPrice
        val rawSl = card.stopLossPrice

        val atrProtectedSl: Double? = if (halfAtr != null && halfAtr > 0.0 && card.direction != SignalDirection.STANDBY) {
            when (card.direction) {
                SignalDirection.BUY -> {
                    val swingLow = execInd?.swingLow ?: 0.0
                    val structuralAnchor = when {
                        rawSl != null && swingLow > 0.0 && entryRef != null && swingLow < entryRef ->
                            min(rawSl, swingLow)
                        rawSl != null -> rawSl
                        swingLow > 0.0 -> swingLow
                        entryRef != null -> entryRef - atr14
                        else -> null
                    }
                    structuralAnchor?.let { anchor ->
                        val buffered = anchor - halfAtr
                        if (entryRef != null && buffered >= entryRef) entryRef - (atr14 * 1.2) else buffered
                    }?.coerceAtLeast(0.0)
                }
                SignalDirection.SELL -> {
                    val swingHigh = execInd?.swingHigh ?: 0.0
                    val structuralAnchor = when {
                        rawSl != null && swingHigh > 0.0 && entryRef != null && swingHigh > entryRef ->
                            max(rawSl, swingHigh)
                        rawSl != null -> rawSl
                        swingHigh > 0.0 -> swingHigh
                        entryRef != null -> entryRef + atr14
                        else -> null
                    }
                    structuralAnchor?.let { anchor ->
                        val buffered = anchor + halfAtr
                        if (entryRef != null && buffered <= entryRef) entryRef + (atr14 * 1.2) else buffered
                    }
                }
                SignalDirection.STANDBY -> null
            }
        } else null

        // 3. Compute composite Setup Confidence Score (0%–100%)
        val htfAligned = when (card.direction) {
            SignalDirection.BUY -> (h4Ind?.smcBias == SmcStructureBias.BULLISH) || (h1Ind?.smcBias == SmcStructureBias.BULLISH) ||
                (h1Ind != null && h1Ind.ema20 > h1Ind.ema50)
            SignalDirection.SELL -> (h4Ind?.smcBias == SmcStructureBias.BEARISH) || (h1Ind?.smcBias == SmcStructureBias.BEARISH) ||
                (h1Ind != null && h1Ind.ema20 < h1Ind.ema50)
            SignalDirection.STANDBY -> false
        }
        val bothHtfAligned = when (card.direction) {
            SignalDirection.BUY -> (h4Ind?.ema20 ?: 0.0) > (h4Ind?.ema50 ?: 0.0) && (h1Ind?.ema20 ?: 0.0) > (h1Ind?.ema50 ?: 0.0)
            SignalDirection.SELL -> (h4Ind?.ema20 ?: 0.0) < (h4Ind?.ema50 ?: 0.0) && (h1Ind?.ema20 ?: 0.0) < (h1Ind?.ema50 ?: 0.0)
            SignalDirection.STANDBY -> false
        }

        val rsiEmaAligned = if (execInd != null) {
            when (card.direction) {
                SignalDirection.BUY -> execInd.ema20 > execInd.ema50 && execInd.rsi14 in 52.0..74.0
                SignalDirection.SELL -> execInd.ema20 < execInd.ema50 && execInd.rsi14 in 26.0..48.0
                SignalDirection.STANDBY -> false
            }
        } else false

        val atrHealthy = volatilityRegime == VolatilityRegime.TRENDING_EXPANSION
        val inKillzone = sessionInfo.liquidityLevel == LiquidityLevel.PEAK ||
            sessionInfo.liquidityLevel == LiquidityLevel.HIGH ||
            sessionInfo.isOverlap

        var telemetryScore = 24
        if (bothHtfAligned) telemetryScore += 24 else if (htfAligned) telemetryScore += 16
        if (rsiEmaAligned) telemetryScore += 18 else if (execInd != null && card.direction != SignalDirection.STANDBY) telemetryScore += 8
        telemetryScore += when (volatilityRegime) {
            VolatilityRegime.TRENDING_EXPANSION -> 12
            VolatilityRegime.RANGE_CONSOLIDATION -> 4
            VolatilityRegime.HIGH_VOLATILITY_SPIKE -> -8
        }
        telemetryScore += when {
            sessionInfo.isOverlap || sessionInfo.liquidityLevel == LiquidityLevel.PEAK -> 10
            sessionInfo.liquidityLevel == LiquidityLevel.HIGH -> 7
            sessionInfo.liquidityLevel == LiquidityLevel.MODERATE -> 3
            else -> -4
        }
        telemetryScore += checklist.passedCount * 4
        if (execInd?.isWickLiquidityGrabOnly == true) {
            telemetryScore = min(telemetryScore, 52)
        }

        val aiReported = card.confidencePercent
        val blendedScore = if (aiReported != null) {
            (telemetryScore * 0.55 + aiReported * 0.45).roundToInt()
        } else {
            telemetryScore
        }

        val finalScore = when (card.direction) {
            SignalDirection.STANDBY -> blendedScore.coerceIn(20, 56)
            SignalDirection.BUY, SignalDirection.SELL -> blendedScore.coerceIn(35, 98)
        }
        val tier = ConfidenceSizingTier.fromScore(finalScore)

        val breakdown = ConfidenceBreakdown(
            scorePercent = finalScore,
            tier = tier,
            htfAligned = htfAligned,
            rsiEmaAligned = rsiEmaAligned,
            atrHealthy = atrHealthy,
            inKillzone = inKillzone
        )

        // 4. Build Active 5-Pillar Strategy Confluence Tags & Pillar 5 Regime Primary Risk Warning
        val strategyTags = buildList {
            addAll(card.strategyConfluenceTags)
            when (strategyFocus) {
                StrategyFocus.SMC_ICT -> add("SMC / ICT")
                StrategyFocus.EMA_BB_RSI -> add("EMA 20/50 + BB + RSI")
                StrategyFocus.BREAKOUT_LIQUIDITY -> add("Breakout / Liq Sweep")
                StrategyFocus.SCALPING_M5 -> add("M5 Scalping")
                StrategyFocus.AUTO_ALL_5 -> Unit
            }
            if (checklist.fullBodyDisplacement) add("SMC BOS/CHoCH")
            if (checklist.liquiditySweep) add("Liquidity Sweep")
            if (checklist.fvgEntryZone) add("FVG Entry")
            if (rsiEmaAligned) add("EMA 20/50 + RSI(14)")
            when (volatilityRegime) {
                VolatilityRegime.TRENDING_EXPANSION -> add("Trend Continuation")
                VolatilityRegime.RANGE_CONSOLIDATION -> add("BB(20,2) Mean Reversion")
                VolatilityRegime.HIGH_VOLATILITY_SPIKE -> add("News Volatility Shield")
            }
        }.distinct().take(4)

        val activeAlert = goldMacroSnapshot?.activeVolatilityAlert
        val resolvedRiskEn = if (activeAlert != null) {
            "${activeAlert.event.title} (${activeAlert.event.timeGmt7} GMT+7): ${volatilityRegime.primaryRiskWarningEn}"
        } else {
            card.primaryRiskWarningEn ?: volatilityRegime.primaryRiskWarningEn
        }
        val resolvedRiskKm = if (activeAlert != null) {
            "ព័ត៌មាន ${activeAlert.event.title} (${activeAlert.event.timeGmt7} GMT+7)៖ ${volatilityRegime.primaryRiskWarningKm}"
        } else {
            volatilityRegime.primaryRiskWarningKm
        }

        // 5. Rebuild formatted copyable signal text with Confidence Score, Regime, Strategies, Risk Warning, ATR-SL & 4-Phase Checklist
        val macroImpactLine = goldMacroSnapshot?.formatMacroSummaryLine()
        val enrichedCopyText = buildString {
            append(card.copyableSignalText.trimEnd())
            appendLine()
            appendLine("🎚️ Setup Score: $finalScore% — ${tier.labelEn}")
            appendLine("📡 Regime: ${volatilityRegime.labelEn}")
            if (strategyTags.isNotEmpty()) {
                appendLine("🏷️ Strategies: ${strategyTags.joinToString(" + ")}")
            }
            appendLine("⚠️ Risk Warning: $resolvedRiskEn")
            if (macroImpactLine != null) {
                appendLine(macroImpactLine)
            }
            if (atrProtectedSl != null && halfAtr != null) {
                appendLine(
                    "🛡️ ATR-Protected SL (+0.5× ATR ${symbol.formatRawNumber(halfAtr)}): ${symbol.formatPrice(atrProtectedSl)}"
                )
            }
            append(checklist.formatChecklistBlock())
        }.trimEnd()

        return card.copy(
            confidencePercent = finalScore,
            setupConfidenceScore = finalScore,
            confidenceBreakdown = breakdown,
            atrProtectedSlPrice = atrProtectedSl,
            atrBufferAmount = halfAtr,
            fourPhaseChecklist = checklist,
            volatilityRegime = volatilityRegime,
            macroNewsImpactLine = macroImpactLine,
            strategyConfluenceTags = strategyTags,
            primaryRiskWarningEn = resolvedRiskEn,
            primaryRiskWarningKm = resolvedRiskKm,
            strategyFocusUsed = strategyFocus,
            copyableSignalText = enrichedCopyText
        )
    }
}
