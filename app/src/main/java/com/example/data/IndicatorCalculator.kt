package com.example.data

import com.example.model.OhlcCandle
import com.example.model.SmcStructureBias
import com.example.model.TechnicalIndicators
import com.example.model.Timeframe
import com.example.model.VolatilityRegime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object IndicatorCalculator {

    private data class SmcDetectionResult(
        val tag: String,
        val bias: SmcStructureBias,
        val hasDisplacementFvg: Boolean,
        val isWickLiquidityGrabOnly: Boolean,
        val swingHigh: Double,
        val swingLow: Double,
        val hasLiquiditySweep: Boolean,
        val hasFullBodyDisplacement: Boolean
    )

    fun calculate(timeframe: Timeframe, candles: List<OhlcCandle>): TechnicalIndicators? {
        if (candles.size < 16) return null
        val closes = candles.map { it.close }
        val rsi14 = calculateRsi(closes, period = 14)
        val ema20 = calculateEma(closes, period = 20)
        val ema50 = calculateEma(closes, period = 50)
        val ema200 = calculateEma(closes, period = 200)
        val (bbUpper, bbMid, bbLower) = calculateBollingerBands(closes, period = 20, stdMultiplier = 2.0)
        val atr14 = calculateAtr(candles, period = 14)
        val pattern = detectCandlestickPattern(candles, atr14)
        val smc = detectSmcStructure(candles, atr14, ema20, ema50, rsi14)
        val volatilityRegime = detectVolatilityRegime(
            candles = candles,
            atr14 = atr14,
            ema20 = ema20,
            ema50 = ema50,
            ema200 = ema200,
            rsi14 = rsi14
        )
        val hasRsiDiv = detectRsiMomentumDivergence(candles, closes, rsi14)
        val atrBufferHalf = (atr14 * 0.5).coerceAtLeast(0.0)
        val protectedBuySl = if (smc.swingLow > 0.0) (smc.swingLow - atrBufferHalf).coerceAtLeast(0.0) else 0.0
        val protectedSellSl = if (smc.swingHigh > 0.0) smc.swingHigh + atrBufferHalf else 0.0

        return TechnicalIndicators(
            timeframe = timeframe,
            rsi14 = rsi14,
            ema20 = ema20,
            ema50 = ema50,
            ema200 = ema200,
            bollingerUpper = bbUpper,
            bollingerMiddle = bbMid,
            bollingerLower = bbLower,
            atr14 = atr14,
            candleCount = candles.size,
            lastClose = closes.last(),
            recentCandlePattern = pattern,
            smcStructureTag = smc.tag,
            smcBias = smc.bias,
            hasDisplacementFvg = smc.hasDisplacementFvg,
            isWickLiquidityGrabOnly = smc.isWickLiquidityGrabOnly,
            volatilityRegime = volatilityRegime,
            swingHigh = smc.swingHigh,
            swingLow = smc.swingLow,
            atrBufferHalf = atrBufferHalf,
            atrProtectedBuySl = protectedBuySl,
            atrProtectedSellSl = protectedSellSl,
            hasLiquiditySweep = smc.hasLiquiditySweep,
            hasRsiDivergence = hasRsiDiv,
            hasFullBodyDisplacement = smc.hasFullBodyDisplacement
        )
    }

    /**
     * Detects institutional Smart Money Concepts (SMC) structure from OHLC candles:
     * - Wick-Only Liquidity Sweep (high/low pierced without full-body close)
     * - 1-Bar Displacement Fair Value Gap (FVG Open)
     * - True Full-Body Break of Structure (BOS) & Change of Character (CHoCH)
     */
    private fun detectSmcStructure(
        candles: List<OhlcCandle>,
        atr: Double,
        ema20: Double,
        ema50: Double,
        rsi14: Double
    ): SmcDetectionResult {
        if (candles.size < 12) {
            val hi = candles.maxOfOrNull { it.high } ?: 0.0
            val lo = candles.minOfOrNull { it.low } ?: 0.0
            return SmcDetectionResult("Range", SmcStructureBias.NEUTRAL, false, false, hi, lo, false, false)
        }
        val curr = candles[candles.lastIndex]
        val prev = candles[candles.lastIndex - 1]
        val lookbackStart = (candles.size - 16).coerceAtLeast(0)
        val lookbackEnd = (candles.size - 2).coerceAtLeast(lookbackStart + 1)
        val swingWindow = candles.subList(lookbackStart, lookbackEnd)
        val priorSwingHigh = swingWindow.maxOf { it.high }
        val priorSwingLow = swingWindow.minOf { it.low }
        val recentSwingHigh = candles.takeLast(16).maxOf { it.high }
        val recentSwingLow = candles.takeLast(16).minOf { it.low }

        // 1. Check for unmitigated 3-candle Fair Value Gap (FVG) with 1-bar displacement in last 6 bars
        var openBullFvg = false
        var openBearFvg = false
        val fvgStart = (candles.size - 6).coerceAtLeast(2)
        for (i in candles.lastIndex downTo fvgStart) {
            val c0 = candles[i - 2]
            val c1 = candles[i - 1]
            val c2 = candles[i]
            val dispBody = abs(c1.close - c1.open)
            val isDisplaced = atr <= 0.0 || dispBody >= atr * 0.70
            if (isDisplaced && c1.close > c1.open && c2.low > c0.high && curr.close >= c0.high) {
                openBullFvg = true
                break
            }
            if (isDisplaced && c1.close < c1.open && c2.high < c0.low && curr.close <= c0.low) {
                openBearFvg = true
                break
            }
        }
        val hasDispFvg = openBullFvg || openBearFvg

        // 2. Check for Liquidity Grab (wick sweep above swing high or below swing low WITHOUT body close)
        val buySideWickGrab = (curr.high > priorSwingHigh && curr.close <= priorSwingHigh) ||
            (prev.high > priorSwingHigh && prev.close <= priorSwingHigh && curr.close <= priorSwingHigh)
        val sellSideWickGrab = (curr.low < priorSwingLow && curr.close >= priorSwingLow) ||
            (prev.low < priorSwingLow && prev.close >= priorSwingLow && curr.close >= priorSwingLow)
        val recentSweepHigh = candles.takeLast(4).any { it.high >= priorSwingHigh }
        val recentSweepLow = candles.takeLast(4).any { it.low <= priorSwingLow }
        val anyLiquiditySweep = buySideWickGrab || sellSideWickGrab || recentSweepHigh || recentSweepLow

        // 3. Check for True Full-Body Break beyond swing high/low
        val bullBodyBreak = curr.close > priorSwingHigh || prev.close > priorSwingHigh
        val bearBodyBreak = curr.close < priorSwingLow || prev.close < priorSwingLow
        val displacementCandle = atr > 0.0 && candles.takeLast(3).any { abs(it.close - it.open) >= atr * 0.85 }
        val hasFullBodyDisp = bullBodyBreak || bearBodyBreak || (hasDispFvg && displacementCandle)

        val bullTrend = ema20 > ema50
        val bearTrend = ema20 < ema50

        if ((buySideWickGrab || sellSideWickGrab) && !bullBodyBreak && !bearBodyBreak && !hasDispFvg) {
            return SmcDetectionResult(
                tag = "Liquidity Sweep",
                bias = SmcStructureBias.NEUTRAL,
                hasDisplacementFvg = false,
                isWickLiquidityGrabOnly = true,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = true,
                hasFullBodyDisplacement = false
            )
        }

        return when {
            bullBodyBreak && bearTrend -> SmcDetectionResult(
                tag = "Bullish CHoCH",
                bias = SmcStructureBias.BULLISH,
                hasDisplacementFvg = hasDispFvg,
                isWickLiquidityGrabOnly = false,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = anyLiquiditySweep,
                hasFullBodyDisplacement = true
            )
            bearBodyBreak && bullTrend -> SmcDetectionResult(
                tag = "Bearish CHoCH",
                bias = SmcStructureBias.BEARISH,
                hasDisplacementFvg = hasDispFvg,
                isWickLiquidityGrabOnly = false,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = anyLiquiditySweep,
                hasFullBodyDisplacement = true
            )
            openBullFvg -> SmcDetectionResult(
                tag = "FVG Open ↑",
                bias = SmcStructureBias.BULLISH,
                hasDisplacementFvg = true,
                isWickLiquidityGrabOnly = false,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = anyLiquiditySweep,
                hasFullBodyDisplacement = hasFullBodyDisp
            )
            openBearFvg -> SmcDetectionResult(
                tag = "FVG Open ↓",
                bias = SmcStructureBias.BEARISH,
                hasDisplacementFvg = true,
                isWickLiquidityGrabOnly = false,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = anyLiquiditySweep,
                hasFullBodyDisplacement = hasFullBodyDisp
            )
            bullBodyBreak -> SmcDetectionResult(
                tag = "Bullish BOS",
                bias = SmcStructureBias.BULLISH,
                hasDisplacementFvg = hasDispFvg,
                isWickLiquidityGrabOnly = false,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = anyLiquiditySweep,
                hasFullBodyDisplacement = true
            )
            bearBodyBreak -> SmcDetectionResult(
                tag = "Bearish BOS",
                bias = SmcStructureBias.BEARISH,
                hasDisplacementFvg = hasDispFvg,
                isWickLiquidityGrabOnly = false,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = anyLiquiditySweep,
                hasFullBodyDisplacement = true
            )
            bullTrend && rsi14 > 54.0 -> SmcDetectionResult(
                tag = "Bullish BOS",
                bias = SmcStructureBias.BULLISH,
                hasDisplacementFvg = false,
                isWickLiquidityGrabOnly = false,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = anyLiquiditySweep,
                hasFullBodyDisplacement = displacementCandle
            )
            bearTrend && rsi14 < 46.0 -> SmcDetectionResult(
                tag = "Bearish BOS",
                bias = SmcStructureBias.BEARISH,
                hasDisplacementFvg = false,
                isWickLiquidityGrabOnly = false,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = anyLiquiditySweep,
                hasFullBodyDisplacement = displacementCandle
            )
            else -> SmcDetectionResult(
                tag = "Range / Wait",
                bias = SmcStructureBias.NEUTRAL,
                hasDisplacementFvg = false,
                isWickLiquidityGrabOnly = buySideWickGrab || sellSideWickGrab,
                swingHigh = recentSwingHigh,
                swingLow = recentSwingLow,
                hasLiquiditySweep = anyLiquiditySweep,
                hasFullBodyDisplacement = false
            )
        }
    }

    private fun detectVolatilityRegime(
        candles: List<OhlcCandle>,
        atr14: Double,
        ema20: Double,
        ema50: Double,
        ema200: Double,
        rsi14: Double
    ): VolatilityRegime {
        if (candles.size < 16 || atr14 <= 0.0) return VolatilityRegime.RANGE_CONSOLIDATION
        val curr = candles.last()
        val prev = candles[candles.lastIndex - 1]
        val currRange = curr.high - curr.low
        val prevRange = prev.high - prev.low
        val baselineRanges = candles.takeLast(min(30, candles.size)).map { it.high - it.low }
        val avgRange = baselineRanges.average().coerceAtLeast(1e-9)

        val isSpikeCandle = currRange >= atr14 * 2.1 || prevRange >= atr14 * 2.25
        val isAtrExpansionSpike = (atr14 / avgRange) >= 1.48
        if (isSpikeCandle || isAtrExpansionSpike) {
            return VolatilityRegime.HIGH_VOLATILITY_SPIKE
        }

        val fullEmaAligned = (ema20 > ema50 && ema50 > ema200) || (ema20 < ema50 && ema50 < ema200)
        val emaSpreadAtr = abs(ema20 - ema50) / atr14
        val strongMomentum = rsi14 >= 55.0 || rsi14 <= 45.0
        if (fullEmaAligned || (emaSpreadAtr >= 0.40 && strongMomentum)) {
            return VolatilityRegime.TRENDING_EXPANSION
        }
        return VolatilityRegime.RANGE_CONSOLIDATION
    }

    private fun detectRsiMomentumDivergence(
        candles: List<OhlcCandle>,
        closes: List<Double>,
        currentRsi: Double
    ): Boolean {
        if (candles.size < 24 || closes.size < 24) return false
        val splitIdx = closes.size - 8
        val earlierRsi = calculateRsi(closes.subList(0, splitIdx), period = 14)
        val earlierWindow = candles.subList((splitIdx - 10).coerceAtLeast(0), splitIdx)
        val recentWindow = candles.subList(splitIdx, candles.size)
        val earlierLow = earlierWindow.minOf { it.low }
        val recentLow = recentWindow.minOf { it.low }
        val earlierHigh = earlierWindow.maxOf { it.high }
        val recentHigh = recentWindow.maxOf { it.high }

        val bullishDiv = recentLow < earlierLow && currentRsi > earlierRsi + 2.0
        val bearishDiv = recentHigh > earlierHigh && currentRsi < earlierRsi - 2.0
        val strongMomentumShift = abs(currentRsi - earlierRsi) >= 6.5
        return bullishDiv || bearishDiv || strongMomentumShift
    }

    private fun detectCandlestickPattern(candles: List<OhlcCandle>, atr: Double): String {
        if (candles.size < 3) return "Balanced Candles"
        val curr = candles[candles.lastIndex]
        val prev = candles[candles.lastIndex - 1]
        val body = abs(curr.close - curr.open)
        val range = (curr.high - curr.low).coerceAtLeast(1e-9)
        val upperWick = curr.high - max(curr.open, curr.close)
        val lowerWick = min(curr.open, curr.close) - curr.low
        val prevBody = abs(prev.close - prev.open)

        return when {
            curr.close > curr.open && prev.close < prev.open &&
                curr.open <= prev.close && curr.close >= prev.open && body > prevBody ->
                "Bullish Engulfing"
            curr.close < curr.open && prev.close > prev.open &&
                curr.open >= prev.close && curr.close <= prev.open && body > prevBody ->
                "Bearish Engulfing"
            lowerWick >= body * 2.0 && lowerWick / range >= 0.55 ->
                "Bullish Pin Bar (Sell-Side Sweep Wick)"
            upperWick >= body * 2.0 && upperWick / range >= 0.55 ->
                "Bearish Pin Bar (Buy-Side Rejection Wick)"
            curr.high <= prev.high && curr.low >= prev.low ->
                "Inside Bar (Compression)"
            atr > 0.0 && body >= atr * 1.15 && curr.close > curr.open ->
                "Bullish Displacement Candle"
            atr > 0.0 && body >= atr * 1.15 && curr.close < curr.open ->
                "Bearish Displacement Candle"
            body / range <= 0.15 ->
                "Doji / Momentum Exhaustion"
            curr.close > curr.open -> "Bullish Expansion"
            curr.close < curr.open -> "Bearish Expansion"
            else -> "Neutral Consolidation"
        }
    }

    private fun calculateRsi(closes: List<Double>, period: Int): Double {
        if (closes.size <= period) return 50.0
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val delta = closes[i] - closes[i - 1]
            if (delta >= 0.0) gainSum += delta else lossSum += -delta
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period

        for (i in (period + 1) until closes.size) {
            val delta = closes[i] - closes[i - 1]
            val gain = if (delta > 0.0) delta else 0.0
            val loss = if (delta < 0.0) -delta else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
        }

        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun calculateEma(closes: List<Double>, period: Int): Double {
        if (closes.isEmpty()) return 0.0
        val effectivePeriod = minOf(period, closes.size)
        val multiplier = 2.0 / (effectivePeriod + 1.0)
        var ema = closes.take(effectivePeriod).average()
        for (i in effectivePeriod until closes.size) {
            ema = (closes[i] - ema) * multiplier + ema
        }
        return ema
    }

    private fun calculateBollingerBands(
        closes: List<Double>,
        period: Int,
        stdMultiplier: Double
    ): Triple<Double, Double, Double> {
        val window = closes.takeLast(minOf(period, closes.size))
        val mean = window.average()
        val variance = window.sumOf { (it - mean) * (it - mean) } / window.size
        val stdDev = sqrt(variance)
        return Triple(
            mean + stdMultiplier * stdDev,
            mean,
            mean - stdMultiplier * stdDev
        )
    }

    private fun calculateAtr(candles: List<OhlcCandle>, period: Int): Double {
        if (candles.size <= period) return 0.0
        val trueRanges = DoubleArray(candles.size - 1)
        for (i in 1 until candles.size) {
            val curr = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                curr.high - curr.low,
                max(abs(curr.high - prevClose), abs(curr.low - prevClose))
            )
            trueRanges[i - 1] = tr
        }
        var atr = trueRanges.take(period).average()
        for (i in period until trueRanges.size) {
            atr = ((atr * (period - 1)) + trueRanges[i]) / period
        }
        return atr
    }
}
