package com.example.data

import com.example.model.LiquidityPoolMap
import com.example.model.MarketSnapshot
import com.example.model.OhlcCandle
import com.example.model.Timeframe
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Calculates institutional GMT+7 (Asia/Phnom_Penh) Liquidity Pools & Order Flow Magnets:
 * - PDH (Previous Day High) & PDL (Previous Day Low) from prior daily session candle
 * - Asian Range High & Low (06:00–14:00 GMT+7) + London/NY sweep detection
 * - Volume POC (Point of Control) highest-volume price node from recent session candles
 */
object LiquidityPoolCalculator {

    private val gmt7TimeZone: TimeZone = TimeZone.getTimeZone("Asia/Phnom_Penh")
    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
    private const val POC_BINS = 24

    fun compute(snapshot: MarketSnapshot?): LiquidityPoolMap? {
        if (snapshot == null || snapshot.currentPrice <= 0.0) return null
        val livePrice = snapshot.currentPrice

        // Prefer intraday candles with timestamps (M15 -> H1 -> M5 -> H4 -> D1)
        val intradayCandles = snapshot.candlesByTimeframe[Timeframe.M15]?.takeIf { it.size >= 8 }
            ?: snapshot.candlesByTimeframe[Timeframe.H1]?.takeIf { it.size >= 6 }
            ?: snapshot.candlesByTimeframe[Timeframe.M5]?.takeIf { it.size >= 12 }
            ?: snapshot.candlesByTimeframe[Timeframe.H4]?.takeIf { it.size >= 4 }
            ?: snapshot.candlesByTimeframe.values.maxByOrNull { it.size }
            ?: return null

        val d1Candles = snapshot.candlesByTimeframe[Timeframe.D1].orEmpty()
        val h1Candles = snapshot.candlesByTimeframe[Timeframe.H1].orEmpty()

        val latestCandleTimeMs = intradayCandles.lastOrNull()?.openTimeMs ?: System.currentTimeMillis()
        val refDayKey = gmt7DayKey(latestCandleTimeMs)

        // 1. PDH & PDL (Previous completed daily session candle in GMT+7/UTC)
        val (pdh, pdl, todaySessionCandles) = computePreviousDayLevels(
            d1Candles = d1Candles,
            h1Candles = h1Candles,
            intradayCandles = intradayCandles,
            refDayKey = refDayKey,
            fallbackHigh = snapshot.dailyHigh,
            fallbackLow = snapshot.dailyLow
        )
        val pdhSwept = livePrice >= pdh || todaySessionCandles.any { it.high >= pdh }
        val pdlSwept = livePrice <= pdl || todaySessionCandles.any { it.low <= pdl }

        // 2. Asian Range High & Low (06:00–14:00 GMT+7) + Post-Asian London/NY Sweep Detection
        val asianResult = computeAsianSessionRange(
            candles = intradayCandles,
            fallbackHigh = snapshot.dailyHigh,
            fallbackLow = snapshot.dailyLow,
            livePrice = livePrice
        )

        // 3. Volume POC (Point of Control) from recent 24h–48h session candles
        val pocCandles = when {
            snapshot.candlesByTimeframe[Timeframe.M15]?.size?.let { it >= 24 } == true ->
                snapshot.candlesByTimeframe[Timeframe.M15]!!.takeLast(96)
            h1Candles.size >= 16 -> h1Candles.takeLast(48)
            else -> intradayCandles.takeLast(96)
        }
        val (volumePoc, pocSharePct) = computeVolumePoc(pocCandles, livePrice)

        return LiquidityPoolMap(
            currentPrice = livePrice,
            pdh = pdh,
            pdl = pdl,
            pdhSwept = pdhSwept,
            pdlSwept = pdlSwept,
            asianHigh = asianResult.high,
            asianLow = asianResult.low,
            asianRangeWidth = (asianResult.high - asianResult.low).coerceAtLeast(0.0),
            asianHighSwept = asianResult.highSwept,
            asianLowSwept = asianResult.lowSwept,
            volumePoc = volumePoc,
            pocVolumeSharePercent = pocSharePct,
            sessionLabelGmt7 = asianResult.dayLabel
        )
    }

    private data class PreviousDayResult(
        val pdh: Double,
        val pdl: Double,
        val todayCandles: List<OhlcCandle>
    )

    private fun computePreviousDayLevels(
        d1Candles: List<OhlcCandle>,
        h1Candles: List<OhlcCandle>,
        intradayCandles: List<OhlcCandle>,
        refDayKey: String,
        fallbackHigh: Double,
        fallbackLow: Double
    ): PreviousDayResult {
        val intradayToday = intradayCandles.filter { gmt7DayKey(it.openTimeMs) == refDayKey }
        val effectiveToday = intradayToday.ifEmpty { intradayCandles.takeLast(min(24, intradayCandles.size)) }

        // Priority 1: Use D1 prior completed session candle
        if (d1Candles.size >= 2) {
            val lastD1 = d1Candles.last()
            val prevD1 = if (gmt7DayKey(lastD1.openTimeMs) == refDayKey ||
                (System.currentTimeMillis() - lastD1.openTimeMs) < ONE_DAY_MS
            ) {
                d1Candles[d1Candles.lastIndex - 1]
            } else {
                lastD1
            }
            if (prevD1.high > 0.0 && prevD1.low > 0.0 && prevD1.high >= prevD1.low) {
                return PreviousDayResult(prevD1.high, prevD1.low, effectiveToday)
            }
        }

        // Priority 2: Group H1 or intraday candles by GMT+7 calendar day and take the previous trading day
        val sourceForDays = if (h1Candles.size >= 24) h1Candles else intradayCandles
        val byDay = sourceForDays.groupBy { gmt7DayKey(it.openTimeMs) }
        val sortedDays = byDay.keys.sorted()
        val prevDayKey = sortedDays.lastOrNull { it < refDayKey }
        if (prevDayKey != null) {
            val prevDayCandles = byDay[prevDayKey].orEmpty()
            if (prevDayCandles.isNotEmpty()) {
                return PreviousDayResult(
                    pdh = prevDayCandles.maxOf { it.high },
                    pdl = prevDayCandles.minOf { it.low },
                    todayCandles = effectiveToday
                )
            }
        }

        // Priority 3: Prior 24h rolling window fallback
        val earlierSlice = intradayCandles.dropLast(min(16, intradayCandles.size / 2))
            .ifEmpty { intradayCandles }
        return PreviousDayResult(
            pdh = earlierSlice.maxOfOrNull { it.high } ?: fallbackHigh,
            pdl = earlierSlice.minOfOrNull { it.low } ?: fallbackLow,
            todayCandles = effectiveToday
        )
    }

    private data class AsianSessionResult(
        val high: Double,
        val low: Double,
        val highSwept: Boolean,
        val lowSwept: Boolean,
        val dayLabel: String
    )

    private fun computeAsianSessionRange(
        candles: List<OhlcCandle>,
        fallbackHigh: Double,
        fallbackLow: Double,
        livePrice: Double
    ): AsianSessionResult {
        val byDay = candles.groupBy { gmt7DayKey(it.openTimeMs) }
        val sortedDaysDesc = byDay.keys.sortedDescending()

        // Find the most recent GMT+7 day with candles inside 06:00–14:00 GMT+7
        for (dayKey in sortedDaysDesc) {
            val dayCandles = byDay[dayKey].orEmpty()
            val asianCandles = dayCandles.filter { candle ->
                val hour = gmt7HourOfDay(candle.openTimeMs)
                hour in 6..13
            }
            if (asianCandles.size >= 2) {
                val asianHigh = asianCandles.maxOf { it.high }
                val asianLow = asianCandles.minOf { it.low }
                val asianEndMs = asianCandles.maxOf { it.openTimeMs }
                val postAsianCandles = candles.filter { it.openTimeMs > asianEndMs }
                val highSwept = postAsianCandles.any { it.high > asianHigh } ||
                    (postAsianCandles.isNotEmpty() && livePrice > asianHigh)
                val lowSwept = postAsianCandles.any { it.low < asianLow } ||
                    (postAsianCandles.isNotEmpty() && livePrice < asianLow)
                return AsianSessionResult(
                    high = asianHigh,
                    low = asianLow,
                    highSwept = highSwept,
                    lowSwept = lowSwept,
                    dayLabel = "06:00–14:00 GMT+7 ($dayKey)"
                )
            }
        }

        // Fallback if only sparse candles exist (e.g. fast single fetch on D1/H4)
        val window = candles.takeLast(min(32, candles.size))
        val hi = window.maxOfOrNull { it.high } ?: fallbackHigh
        val lo = window.minOfOrNull { it.low } ?: fallbackLow
        return AsianSessionResult(
            high = hi,
            low = lo,
            highSwept = livePrice > hi,
            lowSwept = livePrice < lo,
            dayLabel = "06:00–14:00 GMT+7"
        )
    }

    /**
     * Volume Profile Point of Control (POC):
     * Bins recent session candle volume (or TPO price-activity proxy when broker feed reports 0 volume)
     * across 24 price levels and returns the highest-volume institutional equilibrium price node.
     */
    private fun computeVolumePoc(
        candles: List<OhlcCandle>,
        fallbackPrice: Double
    ): Pair<Double, Int> {
        if (candles.isEmpty()) return fallbackPrice to 0
        val minLow = candles.minOf { it.low }
        val maxHigh = candles.maxOf { it.high }
        val span = maxHigh - minLow
        if (span <= 1e-9) return fallbackPrice to 100

        val hasRealVolume = candles.any { it.volume > 0.0 }
        val bins = DoubleArray(POC_BINS)
        val binSize = span / POC_BINS.toDouble()

        candles.forEach { c ->
            val weight = if (hasRealVolume && c.volume > 0.0) {
                c.volume
            } else {
                val range = (c.high - c.low).coerceAtLeast(binSize * 0.2)
                val body = abs(c.close - c.open)
                range * 0.65 + body * 0.35
            }
            val startBin = ((c.low - minLow) / binSize).toInt().coerceIn(0, POC_BINS - 1)
            val endBin = ((c.high - minLow) / binSize).toInt().coerceIn(0, POC_BINS - 1)
            val count = (endBin - startBin + 1).coerceAtLeast(1)
            val perBin = weight / count.toDouble()
            for (b in startBin..endBin) {
                bins[b] += perBin
            }
            val typical = (c.high + c.low + c.close) / 3.0
            val typicalBin = ((typical - minLow) / binSize).toInt().coerceIn(0, POC_BINS - 1)
            bins[typicalBin] += weight * 0.35
        }

        var maxIdx = 0
        var maxVal = -1.0
        var totalVal = 0.0
        for (i in 0 until POC_BINS) {
            totalVal += bins[i]
            if (bins[i] > maxVal) {
                maxVal = bins[i]
                maxIdx = i
            }
        }
        val pocPrice = minLow + (maxIdx + 0.5) * binSize
        val sharePct = if (totalVal > 0.0) ((maxVal / totalVal) * 100.0).roundToInt().coerceIn(5, 65) else 15
        return pocPrice to sharePct
    }

    private fun gmt7DayKey(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = gmt7TimeZone
        return sdf.format(Date(epochMs))
    }

    private fun gmt7HourOfDay(epochMs: Long): Int {
        val cal = Calendar.getInstance(gmt7TimeZone)
        cal.timeInMillis = epochMs
        return cal.get(Calendar.HOUR_OF_DAY)
    }
}
