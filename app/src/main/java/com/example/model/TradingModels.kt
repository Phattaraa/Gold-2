package com.example.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class UiLanguage(val code: String, val label: String) {
    KHMER("km", "ភាសាខ្មែរ"),
    ENGLISH("en", "English")
}

enum class SignalOutputLanguage(
    val code: String,
    val labelEn: String,
    val labelKm: String
) {
    KHMER("km", "ភាសាខ្មែរ (Khmer)", "ភាសាខ្មែរ (Khmer)"),
    ENGLISH("en", "English", "English (អង់គ្លេស)"),
    BILINGUAL("bi", "Khmer + English (ទាំងពីរភាសា)", "ភាសាខ្មែរ + English (ទាំងពីរភាសា)")
}

enum class AssetCategory(val label: String) {
    GOLD("GOLD"),
    FOREX("FOREX"),
    CRYPTO("CRYPTO"),
    COMMODITY("OIL")
}

enum class TradingSymbol(
    val displayName: String,
    val shortPill: String,
    val category: AssetCategory,
    val decimals: Int,
    val pricePrefix: String,
    val tvEmbedSymbol: String,
    val tvScannerTicker: String?,
    val tvWebPath: String,
    val binanceSymbol: String?,
    val okxInstId: String?,
    val bybitSymbol: String?,
    val fxRateCode: String?,
    val yahooSymbol: String,
    val contractSizePerLot: Double
) {
    XAUUSD(
        displayName = "XAUUSD",
        shortPill = "XAUUSD",
        category = AssetCategory.GOLD,
        decimals = 2,
        pricePrefix = "$",
        tvEmbedSymbol = "OANDA:XAUUSD",
        tvScannerTicker = "FX_IDC:XAUUSD",
        tvWebPath = "XAUUSD",
        binanceSymbol = "PAXGUSDT",
        okxInstId = "XAUT-USDT",
        bybitSymbol = "XAUTUSDT",
        fxRateCode = null,
        yahooSymbol = "GC=F",
        contractSizePerLot = 100.0
    ),
    BTCUSD(
        displayName = "BTCUSD",
        shortPill = "BTCUSD",
        category = AssetCategory.CRYPTO,
        decimals = 2,
        pricePrefix = "$",
        tvEmbedSymbol = "BINANCE:BTCUSDT",
        tvScannerTicker = null,
        tvWebPath = "BTCUSD",
        binanceSymbol = "BTCUSDT",
        okxInstId = "BTC-USDT",
        bybitSymbol = "BTCUSDT",
        fxRateCode = null,
        yahooSymbol = "BTC-USD",
        contractSizePerLot = 1.0
    ),
    XAUT(
        displayName = "XAUT",
        shortPill = "XAUT",
        category = AssetCategory.GOLD,
        decimals = 2,
        pricePrefix = "$",
        tvEmbedSymbol = "BYBIT:XAUTUSDT",
        tvScannerTicker = null,
        tvWebPath = "BYBIT-XAUTUSDT",
        binanceSymbol = "PAXGUSDT",
        okxInstId = "XAUT-USDT",
        bybitSymbol = "XAUTUSDT",
        fxRateCode = null,
        yahooSymbol = "GC=F",
        contractSizePerLot = 100.0
    ),
    ETHUSD(
        displayName = "ETHUSD",
        shortPill = "ETHUSD",
        category = AssetCategory.CRYPTO,
        decimals = 2,
        pricePrefix = "$",
        tvEmbedSymbol = "BINANCE:ETHUSDT",
        tvScannerTicker = null,
        tvWebPath = "ETHUSD",
        binanceSymbol = "ETHUSDT",
        okxInstId = "ETH-USDT",
        bybitSymbol = "ETHUSDT",
        fxRateCode = null,
        yahooSymbol = "ETH-USD",
        contractSizePerLot = 1.0
    ),
    EURUSD(
        displayName = "EURUSD",
        shortPill = "EURUSD",
        category = AssetCategory.FOREX,
        decimals = 5,
        pricePrefix = "",
        tvEmbedSymbol = "FX:EURUSD",
        tvScannerTicker = "FX_IDC:EURUSD",
        tvWebPath = "EURUSD",
        binanceSymbol = "EURUSDT",
        okxInstId = null,
        bybitSymbol = null,
        fxRateCode = "EUR",
        yahooSymbol = "EURUSD=X",
        contractSizePerLot = 100_000.0
    ),
    GBPUSD(
        displayName = "GBPUSD",
        shortPill = "GBPUSD",
        category = AssetCategory.FOREX,
        decimals = 5,
        pricePrefix = "",
        tvEmbedSymbol = "FX:GBPUSD",
        tvScannerTicker = "FX_IDC:GBPUSD",
        tvWebPath = "GBPUSD",
        binanceSymbol = "GBPUSDT",
        okxInstId = null,
        bybitSymbol = null,
        fxRateCode = "GBP",
        yahooSymbol = "GBPUSD=X",
        contractSizePerLot = 100_000.0
    ),
    USDJPY(
        displayName = "USDJPY",
        shortPill = "USDJPY",
        category = AssetCategory.FOREX,
        decimals = 3,
        pricePrefix = "",
        tvEmbedSymbol = "FX:USDJPY",
        tvScannerTicker = "FX_IDC:USDJPY",
        tvWebPath = "USDJPY",
        binanceSymbol = null,
        okxInstId = null,
        bybitSymbol = null,
        fxRateCode = "JPY",
        yahooSymbol = "JPY=X",
        contractSizePerLot = 1000.0
    ),
    USOIL(
        displayName = "USOIL",
        shortPill = "USOIL",
        category = AssetCategory.COMMODITY,
        decimals = 2,
        pricePrefix = "$",
        tvEmbedSymbol = "TVC:USOIL",
        tvScannerTicker = "TVC:USOIL",
        tvWebPath = "USOIL",
        binanceSymbol = null,
        okxInstId = null,
        bybitSymbol = null,
        fxRateCode = null,
        yahooSymbol = "CL=F",
        contractSizePerLot = 1000.0
    );

    fun formatPrice(value: Double): String {
        val pattern = buildString {
            append("#,##0.")
            repeat(decimals) { append('0') }
        }
        val df = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        return "$pricePrefix${df.format(value)}"
    }

    fun formatRawNumber(value: Double): String {
        val pattern = buildString {
            append("0.")
            repeat(decimals) { append('0') }
        }
        val df = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        return df.format(value)
    }

    companion object {
        val chartQuickPills = listOf(XAUUSD, BTCUSD, XAUT, EURUSD, ETHUSD)
        val telemetryQuickPills = listOf(XAUUSD, BTCUSD, XAUT, ETHUSD)
    }
}

enum class Timeframe(
    val code: String,
    val tvShortLabel: String,
    val styleHint: String,
    val durationMs: Long,
    val tvInterval: String,
    val binanceInterval: String,
    val okxBar: String,
    val yahooInterval: String,
    val yahooRange: String
) {
    M1("M1", "1m", "Ultra-Scalping", 60_000L, "1", "1m", "1m", "1m", "1d"),
    M5("M5", "5m", "Scalping", 300_000L, "5", "5m", "5m", "5m", "5d"),
    M15("M15", "15m", "Scalping / Intraday", 900_000L, "15", "15m", "15m", "15m", "5d"),
    H1("H1", "1H", "Intraday", 3_600_000L, "60", "1h", "1H", "60m", "1mo"),
    H4("H4", "4H", "Intraday / Swing", 14_400_000L, "240", "4h", "4H", "60m", "3mo"),
    D1("D1", "1D", "Swing", 86_400_000L, "D", "1d", "1D", "1d", "1y")
}

enum class MarketRegime {
    STRONG_BULLISH,
    STRONG_BEARISH,
    CONSOLIDATION_STANDBY
}

enum class StrategyFocus(
    val code: String,
    val labelEn: String,
    val labelKm: String,
    val promptDirective: String
) {
    AUTO_ALL_5(
        code = "AUTO_ALL_5",
        labelEn = "AUTO AI (All 5 Pillars)",
        labelKm = "AUTO AI (5 យុទ្ធសាស្ត្រ)",
        promptDirective = "AUTO-SELECT the highest-probability confluence across ALL 5 PILLARS (SMC/ICT + EMA/Bollinger/RSI + Timeframe Execution + Fundamental Macro + Market Condition Matrix)."
    ),
    SMC_ICT(
        code = "SMC_ICT",
        labelEn = "SMC / ICT",
        labelKm = "SMC / ICT",
        promptDirective = "PRIORITIZE PILLAR 1 SMC / ICT Institutional Price Action: BOS, CHoCH/MSS, Order Blocks (OB), Fair Value Gaps (FVG) in 62%–79% OTE, PDH/PDL & Asian Range Liquidity Sweeps."
    ),
    EMA_BB_RSI(
        code = "EMA_BB_RSI",
        labelEn = "EMA + Bollinger + RSI",
        labelKm = "EMA + Bollinger + RSI",
        promptDirective = "PRIORITIZE PILLAR 2 Indicator Confluence: EMA 20/50/200 Trend Stack, Bollinger Bands (20,2) Mean Reversion or Squeeze Expansion, RSI(14) >70/<30 & Divergence, and Volume POC."
    ),
    BREAKOUT_LIQUIDITY(
        code = "BREAKOUT_LIQUIDITY",
        labelEn = "Breakout / Liquidity Sweep",
        labelKm = "Breakout / ជូត Liquidity",
        promptDirective = "PRIORITIZE Breakout vs. Fakeout (Liquidity Grab) & Chart Patterns (Head & Shoulders, Double Tops/Bottoms, Flags, Wedges) around PDH/PDL and Asian Session boundaries."
    ),
    SCALPING_M5(
        code = "SCALPING_M5",
        labelEn = "Scalping (M5)",
        labelKm = "Scalping (M5)",
        promptDirective = "PRIORITIZE PILLAR 3 Ultra-Tight M5 Scalping Execution: rapid momentum pullbacks to EMA 20 / micro-FVG / liquidity sweeps with tight ATR-protected SL and fast TP1/TP2 scalps."
    )
}

enum class VolatilityRegime(
    val labelEn: String,
    val labelKm: String,
    val primaryRiskWarningEn: String,
    val primaryRiskWarningKm: String,
    val recommendedStrategiesEn: String
) {
    TRENDING_EXPANSION(
        labelEn = "STRONG TREND",
        labelKm = "និន្នាការខ្លាំង",
        primaryRiskWarningEn = "Late entry right before a deep pullback — wait for EMA 20 / FVG retest instead of chasing extended candles.",
        primaryRiskWarningKm = "ប្រយ័ត្នចូលអ័រឌ័រយឺតមុនពេលទីផ្សារដកថយជ្រៅ — កុំដេញទៀនវែង សូមរង់ចាំការថយមកតេស្ត EMA 20 ឬ FVG។",
        recommendedStrategiesEn = "EMA 20/50/200 Crossover · BOS Continuation · Breakout"
    ),
    RANGE_CONSOLIDATION(
        labelEn = "RANGING",
        labelKm = "ដើរទ្រឹង / ប្រអប់",
        primaryRiskWarningEn = "Sudden news breakout causing runaway loss — trade range extremes with tight ATR-protected Stop Loss.",
        primaryRiskWarningKm = "ប្រយ័ត្នព័ត៌មានទម្លុះប្រអប់ភ្លាមៗបណ្តាលឱ្យខាតធ្ងន់ — ជួញដូរតាមព្រំដែនប្រអប់ និងត្រូវដាក់ Stop Loss ជានិច្ច។",
        recommendedStrategiesEn = "Bollinger (20,2) Mean Reversion · Asian Range Fade · Volume POC Bounce"
    ),
    HIGH_VOLATILITY_SPIKE(
        labelEn = "HIGH VOLATILITY",
        labelKm = "ប្រែប្រួលខ្លាំង · ព័ត៌មាន",
        primaryRiskWarningEn = "Slippage and widened broker spreads — reduce lot size or stay STANDBY until post-news sweep confirms.",
        primaryRiskWarningKm = "ប្រយ័ត្ន Slippage និង Spread រីកធំ — បន្ថយទំហំ Lot ឬរង់ចាំ (STANDBY) រហូតការជូត Liquidity ក្រោយព័ត៌មានបញ្ចប់។",
        recommendedStrategiesEn = "Liquidity Sweep Reversal · Straddle Breakout · STANDBY Filter"
    )
}

enum class ConfidenceSizingTier(
    val labelEn: String,
    val labelKm: String
) {
    HIGH_CONVICTION(
        labelEn = "HIGH CONVICTION • 1.5%–2% RISK",
        labelKm = "ទំនុកចិត្តខ្ពស់ • ហានិភ័យ 1.5%–2%"
    ),
    MODERATE_SETUP(
        labelEn = "MODERATE SETUP • 0.5%–1% RISK",
        labelKm = "សញ្ញាមធ្យម • ហានិភ័យ 0.5%–1%"
    ),
    LOW_PROBABILITY(
        labelEn = "LOW PROBABILITY • STANDBY / NO TRADE",
        labelKm = "ប្រូបាប៊ីលីតេទាប • រង់ចាំ / កុំចូលអ័រឌ័រ"
    );

    companion object {
        fun fromScore(scorePercent: Int): ConfidenceSizingTier = when {
            scorePercent >= 80 -> HIGH_CONVICTION
            scorePercent >= 60 -> MODERATE_SETUP
            else -> LOW_PROBABILITY
        }
    }
}

data class FourPhaseChecklist(
    val liquiditySweep: Boolean = false,
    val momentumRsiDivergence: Boolean = false,
    val fullBodyDisplacement: Boolean = false,
    val fvgEntryZone: Boolean = false
) {
    val passedCount: Int
        get() = listOf(
            liquiditySweep,
            momentumRsiDivergence,
            fullBodyDisplacement,
            fvgEntryZone
        ).count { it }

    fun formatChecklistBlock(): String = buildString {
        appendLine("🔎 4-Phase Institutional Check ($passedCount/4):")
        appendLine("${if (liquiditySweep) "✅" else "❌"} [1] Liquidity Sweep (PDH/PDL · Session H/L)")
        appendLine("${if (momentumRsiDivergence) "✅" else "❌"} [2] Momentum / RSI Divergence")
        appendLine("${if (fullBodyDisplacement) "✅" else "❌"} [3] Full-Body Displacement (BOS/CHoCH)")
        append("${if (fvgEntryZone) "✅" else "❌"} [4] Fair Value Gap (FVG) Entry Zone")
    }
}

data class ConfidenceBreakdown(
    val scorePercent: Int,
    val tier: ConfidenceSizingTier,
    val htfAligned: Boolean,
    val rsiEmaAligned: Boolean,
    val atrHealthy: Boolean,
    val inKillzone: Boolean
)

data class OhlcCandle(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0
)

data class LiquidityPoolMap(
    val currentPrice: Double,
    val pdh: Double,
    val pdl: Double,
    val pdhSwept: Boolean,
    val pdlSwept: Boolean,
    val asianHigh: Double,
    val asianLow: Double,
    val asianRangeWidth: Double,
    val asianHighSwept: Boolean,
    val asianLowSwept: Boolean,
    val volumePoc: Double,
    val pocVolumeSharePercent: Int,
    val sessionLabelGmt7: String
) {
    val distanceToPdh: Double get() = pdh - currentPrice
    val distanceToPdl: Double get() = pdl - currentPrice
    val distanceToAsianHigh: Double get() = asianHigh - currentPrice
    val distanceToAsianLow: Double get() = asianLow - currentPrice
    val distanceToPoc: Double get() = volumePoc - currentPrice
}

data class LivePriceTick(
    val symbol: TradingSymbol,
    val price: Double,
    val changePercent: Double? = null,
    val dailyHigh: Double? = null,
    val dailyLow: Double? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class SmcStructureBias {
    BULLISH,
    BEARISH,
    NEUTRAL
}

data class TechnicalIndicators(
    val timeframe: Timeframe,
    val rsi14: Double,
    val ema20: Double,
    val ema50: Double,
    val ema200: Double,
    val bollingerUpper: Double,
    val bollingerMiddle: Double,
    val bollingerLower: Double,
    val atr14: Double,
    val candleCount: Int,
    val lastClose: Double = 0.0,
    val recentCandlePattern: String = "Balanced Price Action",
    val smcStructureTag: String = "Range / Standby",
    val smcBias: SmcStructureBias = SmcStructureBias.NEUTRAL,
    val hasDisplacementFvg: Boolean = false,
    val isWickLiquidityGrabOnly: Boolean = false,
    val volatilityRegime: VolatilityRegime = VolatilityRegime.RANGE_CONSOLIDATION,
    val swingHigh: Double = 0.0,
    val swingLow: Double = 0.0,
    val atrBufferHalf: Double = 0.0,
    val atrProtectedBuySl: Double = 0.0,
    val atrProtectedSellSl: Double = 0.0,
    val hasLiquiditySweep: Boolean = false,
    val hasRsiDivergence: Boolean = false,
    val hasFullBodyDisplacement: Boolean = false
) {
    val regime: MarketRegime
        get() = when {
            rsi14 > 54.0 && ema20 > ema50 && lastClose >= ema20 -> MarketRegime.STRONG_BULLISH
            rsi14 < 46.0 && ema20 < ema50 && lastClose <= ema20 -> MarketRegime.STRONG_BEARISH
            else -> MarketRegime.CONSOLIDATION_STANDBY
        }

    val trendBias: String
        get() = when {
            ema20 > ema50 && ema50 > ema200 -> "Bullish Alignment"
            ema20 < ema50 && ema50 < ema200 -> "Bearish Alignment"
            ema20 > ema50 -> "Bullish Short-Term"
            ema20 < ema50 -> "Bearish Short-Term"
            else -> "Neutral / Flat"
        }

    val rsiZone: String
        get() = when {
            rsi14 >= 70.0 -> "Overbought"
            rsi14 <= 30.0 -> "Oversold"
            rsi14 > 52.0 -> "Bullish"
            rsi14 < 48.0 -> "Bearish"
            else -> "Neutral (48–52)"
        }
}

data class MarketSnapshot(
    val symbol: TradingSymbol,
    val currentPrice: Double,
    val change24hPercent: Double,
    val dailyHigh: Double,
    val dailyLow: Double,
    val indicatorsByTimeframe: Map<Timeframe, TechnicalIndicators>,
    val candlesByTimeframe: Map<Timeframe, List<OhlcCandle>> = emptyMap(),
    val sourceLabel: String,
    val lastUpdatedGmt7: String,
    val isManualOverride: Boolean = false,
    val isLiveFeed: Boolean = true
) {
    fun indicatorsFor(tf: Timeframe): TechnicalIndicators? =
        indicatorsByTimeframe[tf]
            ?: indicatorsByTimeframe[Timeframe.M15]
            ?: indicatorsByTimeframe[Timeframe.H1]
            ?: indicatorsByTimeframe.values.firstOrNull()

    fun candlesFor(tf: Timeframe): List<OhlcCandle> =
        candlesByTimeframe[tf]
            ?: candlesByTimeframe[Timeframe.M15]
            ?: candlesByTimeframe[Timeframe.H1]
            ?: candlesByTimeframe.values.firstOrNull()
            ?: emptyList()

    val overallRegime: MarketRegime
        get() {
            val h1 = indicatorsByTimeframe[Timeframe.H1]
            val m15 = indicatorsByTimeframe[Timeframe.M15]
            val h4 = indicatorsByTimeframe[Timeframe.H4]
            val scores = listOfNotNull(h4, h1, m15).map { ind ->
                when (ind.regime) {
                    MarketRegime.STRONG_BULLISH -> 1
                    MarketRegime.STRONG_BEARISH -> -1
                    MarketRegime.CONSOLIDATION_STANDBY -> 0
                }
            }
            if (scores.isEmpty()) return MarketRegime.CONSOLIDATION_STANDBY
            val sum = scores.sum()
            return when {
                sum >= 2 -> MarketRegime.STRONG_BULLISH
                sum <= -2 -> MarketRegime.STRONG_BEARISH
                else -> MarketRegime.CONSOLIDATION_STANDBY
            }
        }

    fun volatilityRegimeFor(tf: Timeframe): VolatilityRegime =
        indicatorsFor(tf)?.volatilityRegime ?: VolatilityRegime.RANGE_CONSOLIDATION
}

enum class LiquidityLevel {
    PEAK, HIGH, MODERATE, LOW
}

enum class MarketStatusType {
    OPEN,
    DAILY_ROLLOVER_BREAK,
    WEEKEND_CLOSED
}

data class SymbolMarketStatus(
    val symbol: TradingSymbol,
    val statusType: MarketStatusType,
    val isOpen: Boolean,
    val is24x7: Boolean,
    val activeSessionEn: String,
    val activeSessionKm: String,
    val statusPillEn: String,
    val statusPillKm: String,
    val opensAtLabelEn: String?,
    val opensAtLabelKm: String?,
    val reopenEpochMs: Long?,
    val countdownFormatted: String?
)

data class TradingSessionInfo(
    val clockTimeGmt7: String,
    val dateGmt7: String,
    val fullTimestampGmt7: String,
    val sessionNameEn: String,
    val sessionNameKm: String,
    val liquidityLevel: LiquidityLevel,
    val isOverlap: Boolean,
    val isRolloverOrDeadZone: Boolean,
    val isWeekend: Boolean,
    val epochMs: Long = System.currentTimeMillis()
)

enum class SignalDirection {
    BUY, SELL, STANDBY
}

enum class SignalOutcome(val code: String) {
    PENDING("PENDING"),
    TP1_HIT("TP1_HIT"),
    TP2_HIT("TP2_HIT"),
    SL_HIT("SL_HIT"),
    BREAKEVEN("BREAKEVEN");

    val isWin: Boolean
        get() = this == TP1_HIT || this == TP2_HIT

    val isLoss: Boolean
        get() = this == SL_HIT

    val isResolved: Boolean
        get() = this != PENDING

    companion object {
        fun fromCode(raw: String?): SignalOutcome = when (raw?.trim()?.uppercase()) {
            "TP1_HIT", "WIN" -> TP1_HIT
            "TP2_HIT" -> TP2_HIT
            "SL_HIT", "LOSS" -> SL_HIT
            "BREAKEVEN", "BE" -> BREAKEVEN
            else -> PENDING
        }
    }
}

data class ParsedSignalCard(
    val direction: SignalDirection,
    val headerLine: String,
    val actionLine: String,
    val stopLossLine: String,
    val tp1Line: String,
    val tp2Line: String,
    val confidencePercent: Int?,
    val riskRewardRatio: String?,
    val extraLines: List<String>,
    val copyableSignalText: String,
    val isPreOpenMarketClosed: Boolean = false,
    val marketClosedReopenLabel: String? = null,
    val entryPrice: Double? = null,
    val stopLossPrice: Double? = null,
    val tp1Price: Double? = null,
    val tp2Price: Double? = null,
    val setupConfidenceScore: Int? = null,
    val confidenceBreakdown: ConfidenceBreakdown? = null,
    val atrProtectedSlPrice: Double? = null,
    val atrBufferAmount: Double? = null,
    val fourPhaseChecklist: FourPhaseChecklist? = null,
    val volatilityRegime: VolatilityRegime? = null,
    val macroNewsImpactLine: String? = null,
    val strategyConfluenceTags: List<String> = emptyList(),
    val primaryRiskWarningEn: String? = null,
    val primaryRiskWarningKm: String? = null,
    val strategyFocusUsed: StrategyFocus = StrategyFocus.AUTO_ALL_5
)

data class SignalHistoryEntry(
    val id: String,
    val timestampGmt7: String,
    val symbol: String,
    val timeframe: String,
    val direction: SignalDirection,
    val headerLine: String,
    val actionLine: String,
    val stopLossLine: String,
    val tp1Line: String,
    val tp2Line: String,
    val confidencePercent: Int?,
    val riskRewardRatio: String?,
    val copyableSignalText: String,
    val outcome: SignalOutcome = SignalOutcome.PENDING,
    val isPreOpenSetup: Boolean = false,
    val dateGmt7: String = ""
)

data class DailyRiskGuardSettings(
    val enabled: Boolean = true,
    val maxConsecutiveSlHits: Int = 2,
    val maxDailyLossPercent: Double = 3.0
)

data class DailyRiskStatus(
    val consecutiveSlHitsToday: Int = 0,
    val todayLossPercent: Double = 0.0,
    val todayNetR: Double = 0.0,
    val isGuardTriggered: Boolean = false,
    val triggeredBySlStreak: Boolean = false,
    val triggeredByLossCap: Boolean = false,
    val riskUtilizationFraction: Float = 0f
)

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data object Loading : AnalysisUiState
    data class Streaming(
        val rawText: String,
        val parsedCard: ParsedSignalCard?,
        val analysisBody: String,
        val isPreOpenMarketClosed: Boolean = false,
        val marketClosedReopenLabel: String? = null
    ) : AnalysisUiState
    data class Success(
        val rawText: String,
        val parsedCard: ParsedSignalCard?,
        val analysisBody: String,
        val generatedAtGmt7: String,
        val symbol: TradingSymbol,
        val timeframe: Timeframe,
        val usedChartImage: Boolean,
        val isPreOpenMarketClosed: Boolean = false,
        val marketClosedReopenLabel: String? = null
    ) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

enum class TradePlanDirection {
    BUY,
    SELL
}

enum class TradePlanStatus {
    READY,
    ARMED,
    TRIGGERED,
    RECHECKING,
    CANCELLED,
    EXPIRED
}

data class PendingTradePlan(
    val id: String,
    val symbol: TradingSymbol,
    val timeframe: Timeframe,
    val styleLabel: String,
    val direction: TradePlanDirection,
    val entryZoneLow: Double,
    val entryZoneHigh: Double,
    val triggerPrice: Double,
    val slPrice: Double,
    val atr14Used: Double,
    val tp1Price: Double?,
    val usesConfirmingScanTp1: Boolean,
    val rrFloor: Double = 1.35,
    val validUntilEpochMs: Long,
    val validUntilTimeGmt7: String,
    val triggerRuleEn: String,
    val triggerRuleKm: String,
    val whyDirectionEn: String,
    val whyDirectionKm: String,
    val whyPlanNotTradeEn: String,
    val whyPlanNotTradeKm: String,
    val status: TradePlanStatus = TradePlanStatus.ARMED,
    val alertArmed: Boolean = true,
    val autoRecheckEnabled: Boolean = true,
    val autoRechecksRemainingToday: Int = 3,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    val isLiveAndMonitoring: Boolean
        get() = alertArmed && (status == TradePlanStatus.READY || status == TradePlanStatus.ARMED)

    val entryMidpoint: Double
        get() = (entryZoneLow + entryZoneHigh) / 2.0
}

data class MacroEventCountdown(
    val eventName: String,
    val countdownShort: String,
    val eventTimeGmt7Label: String,
    val isImminent: Boolean
)

enum class GoldMacroBias {
    BULLISH_GOLD,
    BEARISH_GOLD,
    NEUTRAL_AWAITING
}

enum class NewsGoldImpact {
    GOLD_UP,
    GOLD_DOWN,
    NEUTRAL
}

data class GoldNewsDriver(
    val id: String,
    val headline: String,
    val source: String,
    val publishedTimeGmt7: String,
    val publishedEpochMs: Long = System.currentTimeMillis(),
    val impact: NewsGoldImpact,
    val isHighVolatility: Boolean = false,
    val impactLevel: String = if (isHighVolatility) "HIGH" else "MEDIUM",
    val categoryTag: String,
    val causalReasonEn: String,
    val causalReasonKm: String
)

data class RedFolderUsdEvent(
    val id: String,
    val title: String,
    val timeGmt7: String,
    val dateGmt7: String,
    val epochMs: Long,
    val isTodayGmt7: Boolean,
    val impactLevel: String = "HIGH",
    val forecast: String = "—",
    val previous: String = "—",
    val goldRuleEn: String,
    val goldRuleKm: String
)

data class NewsVolatilityAlert(
    val event: RedFolderUsdEvent,
    val isPreRelease: Boolean,
    val minutesOffset: Int
)

data class GoldMacroSnapshot(
    val overallBias: GoldMacroBias,
    val biasHeadlineEn: String,
    val biasHeadlineKm: String,
    val dxyPrice: Double?,
    val dxyChangePercent: Double?,
    val us10yYield: Double?,
    val us10yChangePercent: Double?,
    val topDrivers: List<GoldNewsDriver>,
    val allNewsItems: List<GoldNewsDriver> = topDrivers,
    val upcomingRedFolderEvents: List<RedFolderUsdEvent>,
    val activeVolatilityAlert: NewsVolatilityAlert?,
    val hasBreakingGoldCatalyst: Boolean = false,
    val lastUpdatedGmt7: String,
    val isLiveHeadlinesLoaded: Boolean
) {
    val shouldShowNewsBadgeDot: Boolean
        get() = activeVolatilityAlert != null || hasBreakingGoldCatalyst

    fun formatMacroSummaryLine(): String {
        val biasTag = when (overallBias) {
            GoldMacroBias.BULLISH_GOLD -> "BULLISH GOLD ↑ (ទិសដៅឡើង)"
            GoldMacroBias.BEARISH_GOLD -> "BEARISH GOLD ↓ (ទិសដៅចុះ)"
            GoldMacroBias.NEUTRAL_AWAITING -> "NEUTRAL ⏸️ (រង់ចាំព័ត៌មាន)"
        }
        val dxyPart = dxyPrice?.let { px ->
            val chg = dxyChangePercent?.let { String.format(Locale.US, " %+.2f%%", it) }.orEmpty()
            "DXY ${String.format(Locale.US, "%.2f", px)}$chg"
        }
        val yieldPart = us10yYield?.let { y ->
            val chg = us10yChangePercent?.let { String.format(Locale.US, " %+.2f%%", it) }.orEmpty()
            "US10Y ${String.format(Locale.US, "%.2f%%", y)}$chg"
        }
        val metrics = listOfNotNull(dxyPart, yieldPart).joinToString(" · ")
        val alertPart = activeVolatilityAlert?.let { " · ⚠️ ${it.event.title} (${it.event.timeGmt7})" }.orEmpty()
        return if (metrics.isNotBlank()) {
            "📰 Macro News Impact (ឥទ្ធិពលព័ត៌មាន): $biasTag | $metrics$alertPart"
        } else {
            "📰 Macro News Impact (ឥទ្ធិពលព័ត៌មាន): $biasTag$alertPart"
        }
    }
}


