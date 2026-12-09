package com.example.data

import com.example.model.MarketSnapshot
import com.example.model.OhlcCandle
import com.example.model.ParsedSignalCard
import com.example.model.PendingTradePlan
import com.example.model.SignalDirection
import com.example.model.SmcStructureBias
import com.example.model.Timeframe
import com.example.model.TradePlanDirection
import com.example.model.TradePlanStatus
import com.example.model.TradingSymbol
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

sealed interface TradePlanTickEvent {
    data object None : TradePlanTickEvent
    data class Triggered(val hitPrice: Double) : TradePlanTickEvent
    data class CancelledByCandleClose(val closePrice: Double) : TradePlanTickEvent
    data object Expired : TradePlanTickEvent
}

/**
 * Institutional Pending Trade Plan ("A plan, not a live trade") Engine.
 *
 * Detects authentic 3-candle Fair Value Gaps (FVG) or OTE pullback zones from live OHLC data,
 * enforces a strict 1.0x ATR(14) stop-loss buffer beyond structural invalidation, checks the
 * 1:1.35 minimum R:R lane floor (never stretching TP1 — deferring TP1 to the confirming scan when
 * nearest liquidity is closer than 1:1.35), and monitors live 1.5s–2.0s price ticks for zone hits,
 * candle-close invalidations, and GMT+7 expiration.
 */
object TradePlanEngine {
    const val LANE_RR_FLOOR = 1.35
    const val DAILY_MAX_AUTO_RECHECKS = 3

    fun buildPendingTradePlan(
        symbol: TradingSymbol,
        timeframe: Timeframe,
        snapshot: MarketSnapshot,
        parsedCard: ParsedSignalCard? = null,
        nowMs: Long = System.currentTimeMillis(),
        autoRechecksRemainingToday: Int = DAILY_MAX_AUTO_RECHECKS
    ): PendingTradePlan? {
        val currentPrice = snapshot.currentPrice
        if (currentPrice <= 0.0) return null

        val activeInd = snapshot.indicatorsFor(timeframe) ?: return null
        val candles = snapshot.candlesFor(timeframe)
        val atr14 = activeInd.atr14.takeIf { it > 0.0 }
            ?: (currentPrice * 0.0022).coerceAtLeast(if (symbol.decimals >= 4) 0.0008 else 0.50)

        // 1. Determine directional bias from AI signal card or multi-timeframe SMC/EMA confluence
        val direction = resolveDirection(snapshot, timeframe, parsedCard)

        // 2. Locate nearest unswept FVG in the pullback direction, or derive institutional OTE zone
        val (zoneLow, zoneHigh, foundTrueFvg) = locateFvgPullbackZone(
            candles = candles,
            currentPrice = currentPrice,
            atr14 = atr14,
            ema20 = activeInd.ema20,
            direction = direction
        )

        val triggerPrice = when (direction) {
            TradePlanDirection.BUY -> zoneHigh   // Proximal top edge of bullish FVG
            TradePlanDirection.SELL -> zoneLow   // Proximal bottom edge of bearish FVG
        }

        // 3. Strict 1.0x ATR(14) beyond the distal FVG boundary
        val slPrice = when (direction) {
            TradePlanDirection.BUY -> (zoneLow - atr14).coerceAtLeast(0.00001)
            TradePlanDirection.SELL -> zoneHigh + atr14
        }

        // 4. Evaluate nearest institutional liquidity magnet against the 1:1.35 R:R lane floor
        val liquidityMap = LiquidityPoolCalculator.compute(snapshot)
        val nearestTarget = findNearestLiquidityTarget(
            direction = direction,
            triggerPrice = triggerPrice,
            currentPrice = currentPrice,
            liquidityMap = liquidityMap,
            swingHigh = activeInd.swingHigh,
            swingLow = activeInd.swingLow,
            parsedTp1 = parsedCard?.tp1Price
        )

        val riskDistance = abs(triggerPrice - slPrice).coerceAtLeast(atr14 * 0.5)
        val rewardFromTrigger = nearestTarget?.let { abs(it - triggerPrice) } ?: 0.0
        val computedRr = if (riskDistance > 0.0) rewardFromTrigger / riskDistance else 0.0
        val usesConfirmingScanTp1 = nearestTarget == null || computedRr < LANE_RR_FLOOR
        val tp1Price = if (usesConfirmingScanTp1) null else nearestTarget

        // 5. Validity window in GMT+7 (Asia/Phnom_Penh)
        val validityDurationMs = validityWindowFor(timeframe)
        val validUntilEpochMs = nowMs + validityDurationMs
        val validUntilTimeGmt7 = TradingSessionCalculator.formatTimeHmGmt7(validUntilEpochMs)
        val styleLabel = styleLabelFor(timeframe)

        // 6. Bilingual institutional rationale (English + Cambodian Khmer only)
        val isBuy = direction == TradePlanDirection.BUY
        val fvgLabelEn = if (foundTrueFvg) {
            if (isBuy) "bullish FVG" else "bearish FVG"
        } else {
            if (isBuy) "bullish FVG / OTE pullback zone" else "bearish FVG / OTE supply zone"
        }
        val fvgLabelKm = if (foundTrueFvg) {
            if (isBuy) "តំបន់ Bullish FVG" else "តំបន់ Bearish FVG"
        } else {
            if (isBuy) "តំបន់ទាញចុះ Bullish FVG / OTE" else "តំបន់លោតឡើង Bearish FVG / OTE"
        }

        val triggerRuleEn = if (isBuy) {
            "Buy on rejection at the $fvgLabelEn."
        } else {
            "Sell on rejection at the $fvgLabelEn."
        }
        val triggerRuleKm = if (isBuy) {
            "ទិញពេលតម្លៃបដិសេធឡើងវិញនៅ $fvgLabelKm។"
        } else {
            "លក់ពេលតម្លៃបដិសេធចុះវិញនៅ $fvgLabelKm។"
        }

        val whyDirectionEn = if (isBuy) {
            "The analysis leans bullish (${activeInd.trendBias}, RSI ${activeInd.rsi14.toInt()})."
        } else {
            "The analysis leans bearish (${activeInd.trendBias}, RSI ${activeInd.rsi14.toInt()})."
        }
        val whyDirectionKm = if (isBuy) {
            "ការវិភាគលំអៀងទៅទិសឡើង (${activeInd.trendBias}, RSI ${activeInd.rsi14.toInt()})។"
        } else {
            "ការវិភាគលំអៀងទៅទិសចុះ (${activeInd.trendBias}, RSI ${activeInd.rsi14.toInt()})។"
        }

        val whyPlanNotTradeEn = if (usesConfirmingScanTp1) {
            "At the current price the target was closer than the stop, so the plan is set at the $fvgLabelEn instead."
        } else {
            "Chasing live price worsens stop distance; waiting for the $fvgLabelEn preserves clean 1 ATR structural invalidation."
        }
        val whyPlanNotTradeKm = if (usesConfirmingScanTp1) {
            "នៅតម្លៃបច្ចុប្បន្ន គោលដៅជិតជាង Stop Loss ដូច្នេះផែនការត្រូវកំណត់រង់ចាំនៅ $fvgLabelKm ជំនួសការដេញតម្លៃ។"
        } else {
            "ការដេញតម្លៃផ្ទាល់ធ្វើឱ្យ SL ឆ្ងាយពេក ដូច្នេះការរង់ចាំនៅ $fvgLabelKm ជួយការពារហានិភ័យ 1 ATR បានស្អាតជាង។"
        }

        return PendingTradePlan(
            id = UUID.randomUUID().toString(),
            symbol = symbol,
            timeframe = timeframe,
            styleLabel = styleLabel,
            direction = direction,
            entryZoneLow = zoneLow,
            entryZoneHigh = zoneHigh,
            triggerPrice = triggerPrice,
            slPrice = slPrice,
            atr14Used = atr14,
            tp1Price = tp1Price,
            usesConfirmingScanTp1 = usesConfirmingScanTp1,
            rrFloor = LANE_RR_FLOOR,
            validUntilEpochMs = validUntilEpochMs,
            validUntilTimeGmt7 = validUntilTimeGmt7,
            triggerRuleEn = triggerRuleEn,
            triggerRuleKm = triggerRuleKm,
            whyDirectionEn = whyDirectionEn,
            whyDirectionKm = whyDirectionKm,
            whyPlanNotTradeEn = whyPlanNotTradeEn,
            whyPlanNotTradeKm = whyPlanNotTradeKm,
            status = TradePlanStatus.ARMED,
            alertArmed = true,
            autoRecheckEnabled = true,
            autoRechecksRemainingToday = autoRechecksRemainingToday.coerceAtLeast(0),
            createdAtEpochMs = nowMs
        )
    }

    /**
     * Evaluates every incoming live price tick & completed timeframe candle against an armed plan.
     */
    fun evaluateTick(
        plan: PendingTradePlan,
        livePrice: Double,
        candles: List<OhlcCandle>,
        nowMs: Long = System.currentTimeMillis()
    ): TradePlanTickEvent {
        if (plan.status == TradePlanStatus.CANCELLED ||
            plan.status == TradePlanStatus.EXPIRED ||
            plan.status == TradePlanStatus.TRIGGERED ||
            plan.status == TradePlanStatus.RECHECKING
        ) {
            return TradePlanTickEvent.None
        }

        // 1. GMT+7 Validity Expiration
        if (nowMs >= plan.validUntilEpochMs) {
            return TradePlanTickEvent.Expired
        }

        // 2. Strict Candle-Close Invalidation Rule:
        // "Cancelled if a [TF] candle closes below/above [SL]"
        // Check the most recently CLOSED candle (second-to-last candle in live stream)
        val lastClosedCandle = if (candles.size >= 2) candles[candles.size - 2] else null
        if (lastClosedCandle != null &&
            lastClosedCandle.openTimeMs >= plan.createdAtEpochMs - plan.timeframe.durationMs
        ) {
            val invalidated = when (plan.direction) {
                TradePlanDirection.BUY -> lastClosedCandle.close < plan.slPrice
                TradePlanDirection.SELL -> lastClosedCandle.close > plan.slPrice
            }
            if (invalidated) {
                return TradePlanTickEvent.CancelledByCandleClose(lastClosedCandle.close)
            }
        }

        // 3. Armed Price-Zone Trigger
        if (plan.isLiveAndMonitoring && livePrice > 0.0) {
            val zoneReached = when (plan.direction) {
                TradePlanDirection.BUY -> livePrice <= plan.triggerPrice && livePrice > plan.slPrice
                TradePlanDirection.SELL -> livePrice >= plan.triggerPrice && livePrice < plan.slPrice
            }
            if (zoneReached) {
                return TradePlanTickEvent.Triggered(livePrice)
            }
        }

        return TradePlanTickEvent.None
    }

    private fun resolveDirection(
        snapshot: MarketSnapshot,
        timeframe: Timeframe,
        parsedCard: ParsedSignalCard?
    ): TradePlanDirection {
        when (parsedCard?.direction) {
            SignalDirection.BUY -> return TradePlanDirection.BUY
            SignalDirection.SELL -> return TradePlanDirection.SELL
            else -> Unit
        }

        var bullishVotes = 0
        var bearishVotes = 0
        listOfNotNull(
            snapshot.indicatorsByTimeframe[Timeframe.H4],
            snapshot.indicatorsByTimeframe[Timeframe.H1],
            snapshot.indicatorsFor(timeframe)
        ).forEach { ind ->
            when (ind.smcBias) {
                SmcStructureBias.BULLISH -> bullishVotes += 2
                SmcStructureBias.BEARISH -> bearishVotes += 2
                SmcStructureBias.NEUTRAL -> Unit
            }
            if (ind.ema20 >= ind.ema50) bullishVotes += 1 else bearishVotes += 1
            if (ind.rsi14 >= 50.0) bullishVotes += 1 else bearishVotes += 1
        }
        return if (bullishVotes >= bearishVotes) TradePlanDirection.BUY else TradePlanDirection.SELL
    }

    private fun locateFvgPullbackZone(
        candles: List<OhlcCandle>,
        currentPrice: Double,
        atr14: Double,
        ema20: Double,
        direction: TradePlanDirection
    ): Triple<Double, Double, Boolean> {
        val recent = candles.takeLast(28)
        if (recent.size >= 4) {
            // Search backwards for the freshest institutional 3-candle FVG in the pullback direction
            for (i in recent.lastIndex downTo 2) {
                val c0 = recent[i - 2]
                val c2 = recent[i]
                if (direction == TradePlanDirection.BUY) {
                    // Bullish FVG: candle[i].low > candle[i-2].high, positioned below live price
                    val gapLow = c0.high
                    val gapHigh = c2.low
                    val gapWidth = gapHigh - gapLow
                    val distBelow = currentPrice - gapHigh
                    if (gapWidth >= atr14 * 0.12 &&
                        gapHigh < currentPrice &&
                        distBelow <= atr14 * 3.8
                    ) {
                        val clampedLow = min(gapLow, gapHigh - atr14 * 0.25)
                        return Triple(clampedLow, gapHigh, true)
                    }
                } else {
                    // Bearish FVG: candle[i].high < candle[i-2].low, positioned above live price
                    val gapLow = c2.high
                    val gapHigh = c0.low
                    val gapWidth = gapHigh - gapLow
                    val distAbove = gapLow - currentPrice
                    if (gapWidth >= atr14 * 0.12 &&
                        gapLow > currentPrice &&
                        distAbove <= atr14 * 3.8
                    ) {
                        val clampedHigh = max(gapHigh, gapLow + atr14 * 0.25)
                        return Triple(gapLow, clampedHigh, true)
                    }
                }
            }
        }

        // Fallback institutional FVG/OTE pullback band anchored to live price & EMA20
        return if (direction == TradePlanDirection.BUY) {
            val anchorHigh = if (ema20 in (currentPrice - atr14 * 1.8)..(currentPrice - atr14 * 0.25)) {
                ema20
            } else {
                currentPrice - atr14 * 0.55
            }
            val zoneHigh = anchorHigh.coerceAtMost(currentPrice - atr14 * 0.20)
            val zoneLow = (zoneHigh - atr14 * 0.65).coerceAtLeast(0.00001)
            Triple(zoneLow, zoneHigh, false)
        } else {
            val anchorLow = if (ema20 in (currentPrice + atr14 * 0.25)..(currentPrice + atr14 * 1.8)) {
                ema20
            } else {
                currentPrice + atr14 * 0.55
            }
            val zoneLow = anchorLow.coerceAtLeast(currentPrice + atr14 * 0.20)
            val zoneHigh = zoneLow + atr14 * 0.65
            Triple(zoneLow, zoneHigh, false)
        }
    }

    private fun findNearestLiquidityTarget(
        direction: TradePlanDirection,
        triggerPrice: Double,
        currentPrice: Double,
        liquidityMap: com.example.model.LiquidityPoolMap?,
        swingHigh: Double,
        swingLow: Double,
        parsedTp1: Double?
    ): Double? {
        val candidates = mutableListOf<Double>()
        if (direction == TradePlanDirection.BUY) {
            liquidityMap?.let {
                if (it.pdh > triggerPrice) candidates += it.pdh
                if (it.asianHigh > triggerPrice) candidates += it.asianHigh
                if (it.volumePoc > triggerPrice) candidates += it.volumePoc
            }
            if (swingHigh > triggerPrice) candidates += swingHigh
            if (currentPrice > triggerPrice) candidates += currentPrice
            if (parsedTp1 != null && parsedTp1 > triggerPrice) candidates += parsedTp1
            return candidates.minOrNull()
        } else {
            liquidityMap?.let {
                if (it.pdl < triggerPrice) candidates += it.pdl
                if (it.asianLow < triggerPrice) candidates += it.asianLow
                if (it.volumePoc < triggerPrice) candidates += it.volumePoc
            }
            if (swingLow > 0.0 && swingLow < triggerPrice) candidates += swingLow
            if (currentPrice < triggerPrice) candidates += currentPrice
            if (parsedTp1 != null && parsedTp1 < triggerPrice) candidates += parsedTp1
            return candidates.maxOrNull()
        }
    }

    private fun validityWindowFor(tf: Timeframe): Long = when (tf) {
        Timeframe.M1 -> 45L * 60_000L
        Timeframe.M5 -> 2L * 3_600_000L
        Timeframe.M15 -> 4L * 3_600_000L
        Timeframe.H1 -> 8L * 3_600_000L
        Timeframe.H4 -> 24L * 3_600_000L
        Timeframe.D1 -> 48L * 3_600_000L
    }

    private fun styleLabelFor(tf: Timeframe): String = when (tf) {
        Timeframe.M1, Timeframe.M5 -> "Scalping"
        Timeframe.M15, Timeframe.H1 -> "Intraday"
        Timeframe.H4, Timeframe.D1 -> "Swing"
    }
}
