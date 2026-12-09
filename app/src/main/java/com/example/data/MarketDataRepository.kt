package com.example.data

import android.util.Log
import com.example.model.LivePriceTick
import com.example.model.MarketSnapshot
import com.example.model.OhlcCandle
import com.example.model.TechnicalIndicators
import com.example.model.Timeframe
import com.example.model.TradingSymbol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "MarketDataRepository"
private const val BINANCE_PUBLIC_BASE = "https://api.binance.com/api/v3"
private const val BINANCE_VISION_BASE = "https://data-api.binance.vision/api/v3"

class MarketDataRepository(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()
) {
    private val allTimeframes = Timeframe.entries
    @Volatile
    private var lastKnownXauBasisOffset: Double = 0.0

    private val xauTvTickers = listOf("OANDA:XAUUSD", "FX_IDC:XAUUSD", "FOREXCOM:XAUUSD", "TVC:GOLD")

    /**
     * Ultra-lightweight (~40-200 byte) live spot/CFD price tick for 1.5s-2s real-time candle
     * breathing without re-downloading full historical candle arrays.
     */
    suspend fun fetchUltraFastLiveTick(symbol: TradingSymbol): LivePriceTick? =
        withContext(Dispatchers.IO) {
            val nowMs = System.currentTimeMillis()
            try {
                when (symbol) {
                    TradingSymbol.XAUUSD -> {
                        // Primary: exact TradingView Spot Gold (OANDA:XAUUSD) so price matches TradingView 1:1
                        val tv = fetchTradingViewQuote(xauTvTickers)
                        if (tv != null) {
                            LivePriceTick(
                                symbol = symbol,
                                price = tv.price,
                                changePercent = tv.changePercent,
                                dailyHigh = tv.high,
                                dailyLow = tv.low,
                                timestampMs = nowMs
                            )
                        } else {
                            // Secondary: real physical Spot Gold (Gold-API XAU)
                            val spotXau = fetchGoldApiSpotXau()
                            if (spotXau != null) {
                                LivePriceTick(symbol = symbol, price = spotXau, timestampMs = nowMs)
                            } else {
                                // Tertiary: Binance PAXGUSDT shifted by last known OANDA-PAXG spot basis offset
                                val paxgPrice = symbol.binanceSymbol?.let { fetchBinanceLastPrice(it) }
                                if (paxgPrice != null) {
                                    LivePriceTick(
                                        symbol = symbol,
                                        price = paxgPrice + lastKnownXauBasisOffset,
                                        timestampMs = nowMs
                                    )
                                } else {
                                    fetchOkxLiveTick(symbol, nowMs)?.let {
                                        it.copy(price = it.price + lastKnownXauBasisOffset)
                                    } ?: fetchBybitLiveTick(symbol, nowMs)?.let {
                                        it.copy(price = it.price + lastKnownXauBasisOffset)
                                    }
                                }
                            }
                        }
                    }
                    TradingSymbol.XAUT -> {
                        // Tether Gold (XAUT): prioritize live XAUT exchange tickers (Bybit/OKX) then Binance PAXG
                        fetchBybitLiveTick(symbol, nowMs)
                            ?: fetchOkxLiveTick(symbol, nowMs)
                            ?: symbol.binanceSymbol?.let { fetchBinanceLastPrice(it) }?.let { px ->
                                LivePriceTick(symbol = symbol, price = px, timestampMs = nowMs)
                            }
                            ?: fetchTradingViewQuote(listOf("BYBIT:XAUTUSDT", "OKX:XAUTUSDT", "OANDA:XAUUSD"))?.let { tv ->
                                LivePriceTick(
                                    symbol = symbol,
                                    price = tv.price,
                                    changePercent = tv.changePercent,
                                    dailyHigh = tv.high,
                                    dailyLow = tv.low,
                                    timestampMs = nowMs
                                )
                            }
                    }
                    TradingSymbol.BTCUSD, TradingSymbol.ETHUSD -> {
                        val pair = symbol.binanceSymbol
                        val binancePrice = pair?.let { fetchBinanceLastPrice(it) }
                        if (binancePrice != null) {
                            LivePriceTick(symbol = symbol, price = binancePrice, timestampMs = nowMs)
                        } else {
                            fetchOkxLiveTick(symbol, nowMs) ?: fetchBybitLiveTick(symbol, nowMs)
                        }
                    }
                    TradingSymbol.EURUSD, TradingSymbol.GBPUSD, TradingSymbol.USDJPY -> {
                        val ticker = symbol.tvScannerTicker
                        val tv = ticker?.let { fetchTradingViewQuote(listOf(it)) }
                        if (tv != null) {
                            LivePriceTick(
                                symbol = symbol,
                                price = tv.price,
                                changePercent = tv.changePercent,
                                dailyHigh = tv.high,
                                dailyLow = tv.low,
                                timestampMs = nowMs
                            )
                        } else {
                            fetchLiveForexSpot(symbol)?.let { fxRate ->
                                LivePriceTick(symbol = symbol, price = fxRate, timestampMs = nowMs)
                            } ?: symbol.binanceSymbol?.let { fetchBinanceLastPrice(it) }?.let { px ->
                                LivePriceTick(symbol = symbol, price = px, timestampMs = nowMs)
                            }
                        }
                    }
                    TradingSymbol.USOIL -> {
                        val ticker = symbol.tvScannerTicker
                        val tv = ticker?.let { fetchTradingViewQuote(listOf(it)) }
                        if (tv != null) {
                            LivePriceTick(
                                symbol = symbol,
                                price = tv.price,
                                changePercent = tv.changePercent,
                                dailyHigh = tv.high,
                                dailyLow = tv.low,
                                timestampMs = nowMs
                            )
                        } else {
                            null
                        }
                    }
                }
            } catch (_: Exception) {
                null
            }
        }

    private fun fetchBinanceJson(pathAndQuery: String): String? {
        return getJson("$BINANCE_PUBLIC_BASE$pathAndQuery")
            ?: getJson("$BINANCE_VISION_BASE$pathAndQuery")
    }

    private fun fetchBinanceLastPrice(pair: String): Double? {
        val raw = fetchBinanceJson("/ticker/price?symbol=$pair") ?: return null
        val price = JSONObject(raw).optString("price").toDoubleOrNull()
        return price?.takeIf { !it.isNaN() && it > 0.0 }
    }

    private fun fetchBybitLiveTick(symbol: TradingSymbol, nowMs: Long): LivePriceTick? {
        val bybitSym = symbol.bybitSymbol ?: return null
        val raw = getJson("https://api.bybit.com/v5/market/tickers?category=spot&symbol=$bybitSym") ?: return null
        val list = JSONObject(raw).optJSONObject("result")?.optJSONArray("list") ?: return null
        if (list.length() == 0) return null
        val item = list.getJSONObject(0)
        val last = item.optString("lastPrice").toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val pct = item.optString("price24hPcnt").toDoubleOrNull()?.times(100.0)
        return LivePriceTick(
            symbol = symbol,
            price = last,
            changePercent = pct,
            dailyHigh = item.optString("highPrice24h").toDoubleOrNull(),
            dailyLow = item.optString("lowPrice24h").toDoubleOrNull(),
            timestampMs = nowMs
        )
    }

    private fun fetchLiveForexSpot(symbol: TradingSymbol): Double? {
        val fxCode = symbol.fxRateCode ?: return null
        // 1. Primary: Open Exchange Rates API (https://open.er-api.com/v6/latest/USD)
        try {
            val raw = getJson("https://open.er-api.com/v6/latest/USD")
            if (!raw.isNullOrBlank()) {
                val rates = JSONObject(raw).optJSONObject("rates")
                val usdToCode = rates?.optDouble(fxCode, Double.NaN)
                if (usdToCode != null && !usdToCode.isNaN() && usdToCode > 0.0) {
                    return if (symbol == TradingSymbol.USDJPY) usdToCode else (1.0 / usdToCode)
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "open.er-api.com fallback for ${symbol.displayName}: ${e.message}")
        }
        // 2. Fallback: Frankfurter ECB Spot API
        return try {
            val raw = getJson("https://api.frankfurter.app/latest?from=USD&to=$fxCode") ?: return null
            val rates = JSONObject(raw).optJSONObject("rates") ?: return null
            val usdToCode = rates.optDouble(fxCode, Double.NaN)
            if (usdToCode.isNaN() || usdToCode <= 0.0) null
            else if (symbol == TradingSymbol.USDJPY) usdToCode else (1.0 / usdToCode)
        } catch (e: Exception) {
            Log.d(TAG, "Frankfurter API fallback for ${symbol.displayName}: ${e.message}")
            null
        }
    }

    private fun fetchOkxLiveTick(symbol: TradingSymbol, nowMs: Long): LivePriceTick? {
        val instId = symbol.okxInstId ?: return null
        val raw = getJson("https://www.okx.com/api/v5/market/ticker?instId=$instId") ?: return null
        val arr = JSONObject(raw).optJSONArray("data") ?: return null
        if (arr.length() == 0) return null
        val ticker = arr.getJSONObject(0)
        val last = ticker.optString("last").toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val open24h = ticker.optString("open24h").toDoubleOrNull()
        val changePct = if (open24h != null && open24h > 0.0) ((last - open24h) / open24h) * 100.0 else null
        return LivePriceTick(
            symbol = symbol,
            price = last,
            changePercent = changePct,
            dailyHigh = ticker.optString("high24h").toDoubleOrNull(),
            dailyLow = ticker.optString("low24h").toDoubleOrNull(),
            timestampMs = nowMs
        )
    }

    /**
     * Ultra-fast single-timeframe snapshot (~300ms) so switching symbols paints live price
     * and primary indicators immediately before the full M1-D1 matrix completes.
     */
    suspend fun fetchFastSnapshot(symbol: TradingSymbol, primaryTf: Timeframe): Result<MarketSnapshot> =
        withContext(Dispatchers.IO) {
            val timestamp = TradingSessionCalculator.now().clockTimeGmt7
            val snap = when (symbol) {
                TradingSymbol.XAUUSD -> {
                    fetchFastXauSpotAligned(primaryTf, timestamp)
                }
                TradingSymbol.XAUT -> {
                    fetchBybitFastSingle(symbol, primaryTf, timestamp)
                        ?: fetchOkxFastSingle(symbol, primaryTf, timestamp)
                        ?: fetchBinanceFastSingle(symbol, primaryTf, timestamp)
                        ?: fetchFastCfdWithCandles(
                            symbol = symbol,
                            tvTickers = listOf("BYBIT:XAUTUSDT", "OKX:XAUTUSDT", "OANDA:XAUUSD"),
                            primaryTf = primaryTf,
                            timestamp = timestamp
                        )
                }
                TradingSymbol.BTCUSD, TradingSymbol.ETHUSD -> {
                    fetchBinanceFastSingle(symbol, primaryTf, timestamp)
                        ?: fetchOkxFastSingle(symbol, primaryTf, timestamp)
                        ?: fetchBybitFastSingle(symbol, primaryTf, timestamp)
                }
                TradingSymbol.EURUSD, TradingSymbol.GBPUSD, TradingSymbol.USDJPY, TradingSymbol.USOIL -> {
                    val tickers = listOfNotNull(symbol.tvScannerTicker)
                    fetchFastCfdWithCandles(
                        symbol = symbol,
                        tvTickers = tickers,
                        primaryTf = primaryTf,
                        timestamp = timestamp
                    )
                }
            }
            if (snap != null) Result.success(snap) else Result.failure(IllegalStateException("Fast quote unavailable"))
        }

    private suspend fun fetchFastCfdWithCandles(
        symbol: TradingSymbol,
        tvTickers: List<String>,
        primaryTf: Timeframe,
        timestamp: String
    ): MarketSnapshot? = coroutineScope {
        val tvDef = async { if (tvTickers.isNotEmpty()) fetchTradingViewQuote(tvTickers) else null }
        val yahooDef = async {
            runCatching {
                val encodedSym = URLEncoder.encode(symbol.yahooSymbol, "UTF-8")
                val fetchTf = if (primaryTf == Timeframe.H4) Timeframe.H1 else primaryTf
                val result = fetchYahooChart(encodedSym, fetchTf) ?: return@runCatching null
                val rawCandles = result.second
                val finalCandles = if (primaryTf == Timeframe.H4) aggregateCandles(rawCandles, 4) else rawCandles
                result.first to finalCandles
            }.getOrNull()
        }

        val tv = tvDef.await()
        val yahoo = yahooDef.await()
        val candles = yahoo?.second?.takeIf { it.isNotEmpty() }
        val indicator = candles?.let { IndicatorCalculator.calculate(primaryTf, it) }

        if (tv != null) {
            MarketSnapshot(
                symbol = symbol,
                currentPrice = tv.price,
                change24hPercent = tv.changePercent,
                dailyHigh = maxOf(tv.high, tv.price),
                dailyLow = minOf(tv.low, tv.price),
                indicatorsByTimeframe = if (indicator != null) mapOf(primaryTf to indicator) else emptyMap(),
                candlesByTimeframe = if (candles != null) mapOf(primaryTf to candles) else emptyMap(),
                sourceLabel = "TradingView ${tv.ticker}",
                lastUpdatedGmt7 = timestamp,
                isLiveFeed = true
            )
        } else if (yahoo != null && candles != null) {
            val meta = yahoo.first
            val price = meta.optDouble("regularMarketPrice", Double.NaN)
                .takeIf { !it.isNaN() && it > 0.0 }
                ?: candles.last().close
            val prevClose = meta.optDouble("chartPreviousClose", price)
            val changePct = if (prevClose > 0.0) ((price - prevClose) / prevClose) * 100.0 else 0.0
            MarketSnapshot(
                symbol = symbol,
                currentPrice = price,
                change24hPercent = changePct,
                dailyHigh = candles.takeLast(64).maxOf { it.high },
                dailyLow = candles.takeLast(64).minOf { it.low },
                indicatorsByTimeframe = if (indicator != null) mapOf(primaryTf to indicator) else emptyMap(),
                candlesByTimeframe = mapOf(primaryTf to candles),
                sourceLabel = "Global Feed (${symbol.yahooSymbol})",
                lastUpdatedGmt7 = timestamp,
                isLiveFeed = true
            )
        } else if (symbol.fxRateCode != null) {
            val fxSpot = fetchLiveForexSpot(symbol)
            if (fxSpot != null) {
                MarketSnapshot(
                    symbol = symbol,
                    currentPrice = fxSpot,
                    change24hPercent = 0.0,
                    dailyHigh = fxSpot,
                    dailyLow = fxSpot,
                    indicatorsByTimeframe = if (indicator != null) mapOf(primaryTf to indicator) else emptyMap(),
                    candlesByTimeframe = if (candles != null) mapOf(primaryTf to candles) else emptyMap(),
                    sourceLabel = "Live FX Spot (OpenER)",
                    lastUpdatedGmt7 = timestamp,
                    isLiveFeed = true
                )
            } else null
        } else {
            null
        }
    }

    private suspend fun fetchBinanceFastSingle(
        symbol: TradingSymbol,
        tf: Timeframe,
        timestamp: String
    ): MarketSnapshot? = coroutineScope {
        val pair = symbol.binanceSymbol ?: return@coroutineScope null
        try {
            val tickerDef = async { fetchBinanceJson("/ticker/24hr?symbol=$pair") }
            val klineDef = async {
                fetchBinanceJson("/klines?symbol=$pair&interval=${tf.binanceInterval}&limit=250")
            }
            val tickerRaw = tickerDef.await() ?: return@coroutineScope null
            val tickerObj = JSONObject(tickerRaw)
            val lastPrice = tickerObj.optDouble("lastPrice", Double.NaN)
            if (lastPrice.isNaN() || lastPrice <= 0.0) return@coroutineScope null

            val candles = klineDef.await()?.let { raw ->
                val arr = JSONArray(raw)
                ArrayList<OhlcCandle>(arr.length()).apply {
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONArray(i)
                        add(
                            OhlcCandle(
                                openTimeMs = item.getLong(0),
                                open = item.getString(1).toDouble(),
                                high = item.getString(2).toDouble(),
                                low = item.getString(3).toDouble(),
                                close = item.getString(4).toDouble(),
                                volume = item.optString(5).toDoubleOrNull()?.takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
                            )
                        )
                    }
                }
            }
            val ind = candles?.let { IndicatorCalculator.calculate(tf, it) }

            MarketSnapshot(
                symbol = symbol,
                currentPrice = lastPrice,
                change24hPercent = tickerObj.optDouble("priceChangePercent", 0.0),
                dailyHigh = tickerObj.optDouble("highPrice", lastPrice),
                dailyLow = tickerObj.optDouble("lowPrice", lastPrice),
                indicatorsByTimeframe = if (ind != null) mapOf(tf to ind) else emptyMap(),
                candlesByTimeframe = if (candles != null) mapOf(tf to candles) else emptyMap(),
                sourceLabel = if (symbol == TradingSymbol.XAUUSD || symbol == TradingSymbol.XAUT) {
                    "Binance Live Gold ($pair)"
                } else {
                    "Binance Live ($pair)"
                },
                lastUpdatedGmt7 = timestamp,
                isLiveFeed = true
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun bybitIntervalFor(tf: Timeframe): String = when (tf) {
        Timeframe.M1 -> "1"
        Timeframe.M5 -> "5"
        Timeframe.M15 -> "15"
        Timeframe.H1 -> "60"
        Timeframe.H4 -> "240"
        Timeframe.D1 -> "D"
    }

    private suspend fun fetchBybitFastSingle(
        symbol: TradingSymbol,
        tf: Timeframe,
        timestamp: String
    ): MarketSnapshot? = coroutineScope {
        val bybitSym = symbol.bybitSymbol ?: return@coroutineScope null
        try {
            val tickerDef = async { getJson("https://api.bybit.com/v5/market/tickers?category=spot&symbol=$bybitSym") }
            val klineDef = async {
                getJson("https://api.bybit.com/v5/market/kline?category=spot&symbol=$bybitSym&interval=${bybitIntervalFor(tf)}&limit=200")
            }
            val tickerRaw = tickerDef.await() ?: return@coroutineScope null
            val list = JSONObject(tickerRaw).optJSONObject("result")?.optJSONArray("list") ?: return@coroutineScope null
            if (list.length() == 0) return@coroutineScope null
            val item = list.getJSONObject(0)
            val lastPrice = item.optString("lastPrice").toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@coroutineScope null
            val changePct = item.optString("price24hPcnt").toDoubleOrNull()?.times(100.0) ?: 0.0
            val high24h = item.optString("highPrice24h").toDoubleOrNull() ?: lastPrice
            val low24h = item.optString("lowPrice24h").toDoubleOrNull() ?: lastPrice

            val candles = klineDef.await()?.let { raw ->
                val arr = JSONObject(raw).optJSONObject("result")?.optJSONArray("list") ?: return@let null
                ArrayList<OhlcCandle>(arr.length()).apply {
                    for (i in (arr.length() - 1) downTo 0) {
                        val row = arr.getJSONArray(i)
                        add(
                            OhlcCandle(
                                openTimeMs = row.getString(0).toLong(),
                                open = row.getString(1).toDouble(),
                                high = row.getString(2).toDouble(),
                                low = row.getString(3).toDouble(),
                                close = row.getString(4).toDouble(),
                                volume = row.optString(5).toDoubleOrNull()?.takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
                            )
                        )
                    }
                }
            }
            val ind = candles?.let { IndicatorCalculator.calculate(tf, it) }

            MarketSnapshot(
                symbol = symbol,
                currentPrice = lastPrice,
                change24hPercent = changePct,
                dailyHigh = high24h,
                dailyLow = low24h,
                indicatorsByTimeframe = if (ind != null) mapOf(tf to ind) else emptyMap(),
                candlesByTimeframe = if (candles != null) mapOf(tf to candles) else emptyMap(),
                sourceLabel = "Bybit Spot ($bybitSym)",
                lastUpdatedGmt7 = timestamp,
                isLiveFeed = true
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchOkxFastSingle(
        symbol: TradingSymbol,
        tf: Timeframe,
        timestamp: String
    ): MarketSnapshot? = coroutineScope {
        val instId = symbol.okxInstId ?: return@coroutineScope null
        try {
            val tickerDef = async { getJson("https://www.okx.com/api/v5/market/ticker?instId=$instId") }
            val klineDef = async {
                getJson("https://www.okx.com/api/v5/market/candles?instId=$instId&bar=${tf.okxBar}&limit=250")
            }
            val tickerRaw = tickerDef.await() ?: return@coroutineScope null
            val dataArr = JSONObject(tickerRaw).optJSONArray("data") ?: return@coroutineScope null
            if (dataArr.length() == 0) return@coroutineScope null
            val ticker = dataArr.getJSONObject(0)
            val lastPrice = ticker.optString("last").toDoubleOrNull() ?: return@coroutineScope null
            val open24h = ticker.optString("open24h").toDoubleOrNull() ?: lastPrice
            val changePct = if (open24h > 0.0) ((lastPrice - open24h) / open24h) * 100.0 else 0.0

            val candles = klineDef.await()?.let { raw ->
                val arr = JSONObject(raw).optJSONArray("data") ?: return@let null
                ArrayList<OhlcCandle>(arr.length()).apply {
                    for (i in (arr.length() - 1) downTo 0) {
                        val row = arr.getJSONArray(i)
                        add(
                            OhlcCandle(
                                openTimeMs = row.getString(0).toLong(),
                                open = row.getString(1).toDouble(),
                                high = row.getString(2).toDouble(),
                                low = row.getString(3).toDouble(),
                                close = row.getString(4).toDouble(),
                                volume = row.optString(5).toDoubleOrNull()?.takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
                            )
                        )
                    }
                }
            }
            val ind = candles?.let { IndicatorCalculator.calculate(tf, it) }

            MarketSnapshot(
                symbol = symbol,
                currentPrice = lastPrice,
                change24hPercent = changePct,
                dailyHigh = ticker.optString("high24h").toDoubleOrNull() ?: lastPrice,
                dailyLow = ticker.optString("low24h").toDoubleOrNull() ?: lastPrice,
                indicatorsByTimeframe = if (ind != null) mapOf(tf to ind) else emptyMap(),
                candlesByTimeframe = if (candles != null) mapOf(tf to candles) else emptyMap(),
                sourceLabel = "OKX Spot ($instId)",
                lastUpdatedGmt7 = timestamp
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchMarketSnapshot(symbol: TradingSymbol): Result<MarketSnapshot> =
        withContext(Dispatchers.IO) {
            val timestamp = TradingSessionCalculator.now().clockTimeGmt7
            val snapshot = when (symbol) {
                TradingSymbol.XAUUSD, TradingSymbol.XAUT -> fetchGoldLive(symbol, timestamp)
                TradingSymbol.BTCUSD, TradingSymbol.ETHUSD -> {
                    tryBinanceVision(symbol, timestamp)
                        ?: tryOkx(symbol, timestamp)
                        ?: tryBybit(symbol, timestamp)
                        ?: tryYahoo(symbol, timestamp)
                }
                TradingSymbol.EURUSD, TradingSymbol.GBPUSD, TradingSymbol.USDJPY, TradingSymbol.USOIL -> {
                    fetchCfdOrFxLive(symbol, timestamp)
                }
            }

            if (snapshot != null) {
                Result.success(snapshot)
            } else {
                Result.failure(
                    IllegalStateException(
                        "Unable to reach live market feeds for ${symbol.displayName}. Tap MT5 Price to input your broker quote or Refresh."
                    )
                )
            }
        }

    private suspend fun fetchFastXauSpotAligned(
        primaryTf: Timeframe,
        timestamp: String
    ): MarketSnapshot? = coroutineScope {
        val tvDef = async { fetchTradingViewQuote(xauTvTickers) }
        val goldApiDef = async { fetchGoldApiSpotXau() }
        val baseCandlesDef = async {
            fetchBinanceFastSingle(TradingSymbol.XAUUSD, primaryTf, timestamp)
                ?: fetchOkxFastSingle(TradingSymbol.XAUUSD, primaryTf, timestamp)
                ?: fetchBybitFastSingle(TradingSymbol.XAUUSD, primaryTf, timestamp)
        }

        val tvQuote = tvDef.await()
        val goldApiSpot = if (tvQuote == null) goldApiDef.await() else null
        val baseSnap = baseCandlesDef.await()

        when {
            baseSnap != null -> alignSnapshotToSpotAnchor(
                baseSnap = baseSnap,
                tvQuote = tvQuote,
                goldApiSpot = goldApiSpot,
                timestamp = timestamp
            )
            else -> fetchFastCfdWithCandles(
                symbol = TradingSymbol.XAUUSD,
                tvTickers = xauTvTickers,
                primaryTf = primaryTf,
                timestamp = timestamp
            )
        }
    }

    private fun alignSnapshotToSpotAnchor(
        baseSnap: MarketSnapshot,
        tvQuote: TvQuote?,
        goldApiSpot: Double?,
        timestamp: String
    ): MarketSnapshot {
        val anchorPrice = tvQuote?.price ?: goldApiSpot ?: return baseSnap
        if (anchorPrice <= 0.0 || baseSnap.currentPrice <= 0.0) return baseSnap

        val basisOffset = anchorPrice - baseSnap.currentPrice
        val relativeDiff = kotlin.math.abs(basisOffset) / anchorPrice
        // Guard against corrupt feeds (> 8% divergence)
        if (relativeDiff > 0.08) return baseSnap

        if (baseSnap.symbol == TradingSymbol.XAUUSD) {
            lastKnownXauBasisOffset = basisOffset
        }

        val alignedCandlesByTf = baseSnap.candlesByTimeframe.mapValues { (_, list) ->
            list.map { c ->
                c.copy(
                    open = c.open + basisOffset,
                    high = c.high + basisOffset,
                    low = c.low + basisOffset,
                    close = c.close + basisOffset
                )
            }
        }

        val alignedIndicatorsByTf = mutableMapOf<Timeframe, TechnicalIndicators>()
        alignedCandlesByTf.forEach { (tf, candles) ->
            IndicatorCalculator.calculate(tf, candles)?.let { ind ->
                alignedIndicatorsByTf[tf] = ind
            }
        }

        val sourceLabel = when {
            tvQuote != null -> "TradingView ${tvQuote.ticker}"
            goldApiSpot != null -> "Spot Gold XAUUSD"
            else -> baseSnap.sourceLabel
        }

        val shiftedHigh = baseSnap.dailyHigh + basisOffset
        val shiftedLow = baseSnap.dailyLow + basisOffset
        val resolvedHigh = tvQuote?.high?.let { maxOf(it, anchorPrice) } ?: maxOf(shiftedHigh, anchorPrice)
        val resolvedLow = tvQuote?.low?.let { minOf(it, anchorPrice) } ?: minOf(shiftedLow, anchorPrice)

        return baseSnap.copy(
            currentPrice = anchorPrice,
            change24hPercent = tvQuote?.changePercent ?: baseSnap.change24hPercent,
            dailyHigh = resolvedHigh,
            dailyLow = resolvedLow,
            candlesByTimeframe = alignedCandlesByTf,
            indicatorsByTimeframe = if (alignedIndicatorsByTf.isNotEmpty()) alignedIndicatorsByTf else baseSnap.indicatorsByTimeframe,
            sourceLabel = sourceLabel,
            lastUpdatedGmt7 = timestamp,
            isLiveFeed = true
        )
    }

    private suspend fun fetchGoldLive(symbol: TradingSymbol, timestamp: String): MarketSnapshot? = coroutineScope {
        if (symbol == TradingSymbol.XAUT) {
            // Tether Gold (XAUT): prioritize real XAUT exchange spot feeds (Bybit / OKX) then Binance PAXG
            tryBybit(symbol, timestamp)?.let { return@coroutineScope it }
            tryOkx(symbol, timestamp)?.let { return@coroutineScope it }
            tryBinanceVision(symbol, timestamp)?.let { return@coroutineScope it }
        }

        // For XAUUSD (Spot Gold): fetch exact TradingView OANDA:XAUUSD quote in parallel with
        // full M1-D1 candlesticks, then basis-anchor all candles & indicators to TradingView's exact price!
        val tvQuoteDeferred = async { fetchTradingViewQuote(xauTvTickers) }
        val goldApiDeferred = async { fetchGoldApiSpotXau() }
        val baseCandlesDeferred = async {
            tryBinanceVision(symbol, timestamp)
                ?: tryOkx(symbol, timestamp)
                ?: tryBybit(symbol, timestamp)
                ?: tryYahoo(symbol, timestamp)
        }

        val tvQuote = tvQuoteDeferred.await()
        val goldApiSpot = if (tvQuote == null) goldApiDeferred.await() else null
        val baseSnapshot = baseCandlesDeferred.await()

        when {
            baseSnapshot != null -> alignSnapshotToSpotAnchor(
                baseSnap = baseSnapshot,
                tvQuote = tvQuote,
                goldApiSpot = goldApiSpot,
                timestamp = timestamp
            )
            tvQuote != null -> MarketSnapshot(
                symbol = symbol,
                currentPrice = tvQuote.price,
                change24hPercent = tvQuote.changePercent,
                dailyHigh = maxOf(tvQuote.high, tvQuote.price),
                dailyLow = minOf(tvQuote.low, tvQuote.price),
                indicatorsByTimeframe = emptyMap(),
                sourceLabel = "TradingView ${tvQuote.ticker}",
                lastUpdatedGmt7 = timestamp,
                isLiveFeed = true
            )
            goldApiSpot != null -> MarketSnapshot(
                symbol = symbol,
                currentPrice = goldApiSpot,
                change24hPercent = 0.0,
                dailyHigh = goldApiSpot,
                dailyLow = goldApiSpot,
                indicatorsByTimeframe = emptyMap(),
                sourceLabel = "Gold-API Spot XAU",
                lastUpdatedGmt7 = timestamp,
                isLiveFeed = true
            )
            else -> null
        }
    }

    private suspend fun fetchCfdOrFxLive(symbol: TradingSymbol, timestamp: String): MarketSnapshot? =
        coroutineScope {
            val tvTicker = symbol.tvScannerTicker
            val tvQuoteDeferred = async {
                if (tvTicker != null) fetchTradingViewQuote(listOf(tvTicker)) else null
            }
            val fxSpotDeferred = async {
                if (symbol.fxRateCode != null) fetchLiveForexSpot(symbol) else null
            }
            val baseSnapshot = tryYahoo(symbol, timestamp) ?: tryBinanceVision(symbol, timestamp)
            val tvQuote = tvQuoteDeferred.await()
            val fxSpot = fxSpotDeferred.await()

            when {
                tvQuote != null && baseSnapshot != null -> baseSnapshot.copy(
                    currentPrice = tvQuote.price,
                    change24hPercent = tvQuote.changePercent,
                    dailyHigh = maxOf(tvQuote.high, tvQuote.price),
                    dailyLow = minOf(tvQuote.low, tvQuote.price),
                    sourceLabel = "TradingView ${tvQuote.ticker}",
                    lastUpdatedGmt7 = timestamp,
                    isLiveFeed = true
                )
                tvQuote != null -> MarketSnapshot(
                    symbol = symbol,
                    currentPrice = tvQuote.price,
                    change24hPercent = tvQuote.changePercent,
                    dailyHigh = tvQuote.high,
                    dailyLow = tvQuote.low,
                    indicatorsByTimeframe = emptyMap(),
                    sourceLabel = "TradingView ${tvQuote.ticker}",
                    lastUpdatedGmt7 = timestamp,
                    isLiveFeed = true
                )
                fxSpot != null && baseSnapshot != null -> baseSnapshot.copy(
                    currentPrice = fxSpot,
                    dailyHigh = maxOf(baseSnapshot.dailyHigh, fxSpot),
                    dailyLow = minOf(baseSnapshot.dailyLow, fxSpot),
                    sourceLabel = "Live FX Spot (OpenER)",
                    lastUpdatedGmt7 = timestamp,
                    isLiveFeed = true
                )
                fxSpot != null -> MarketSnapshot(
                    symbol = symbol,
                    currentPrice = fxSpot,
                    change24hPercent = 0.0,
                    dailyHigh = fxSpot,
                    dailyLow = fxSpot,
                    indicatorsByTimeframe = emptyMap(),
                    sourceLabel = "Live FX Spot (OpenER)",
                    lastUpdatedGmt7 = timestamp,
                    isLiveFeed = true
                )
                else -> baseSnapshot
            }
        }

    private data class TvQuote(
        val ticker: String,
        val price: Double,
        val changePercent: Double,
        val high: Double,
        val low: Double
    )

    private fun fetchTradingViewQuote(tickers: List<String>): TvQuote? {
        // 1. Primary: TradingView lightweight direct symbol GET endpoint (exact OANDA:XAUUSD real-time quote)
        for (ticker in tickers) {
            try {
                val encoded = URLEncoder.encode(ticker, "UTF-8")
                val raw = getJson(
                    "https://scanner.tradingview.com/symbol?symbol=$encoded&fields=close,change,high,low"
                ) ?: continue
                val obj = JSONObject(raw)
                val close = obj.optDouble("close", Double.NaN)
                if (!close.isNaN() && close > 0.0) {
                    val change = obj.optDouble("change", 0.0).let { if (it.isNaN()) 0.0 else it }
                    val high = obj.optDouble("high", close).let { if (it.isNaN() || it <= 0.0) close else it }
                    val low = obj.optDouble("low", close).let { if (it.isNaN() || it <= 0.0) close else it }
                    return TvQuote(ticker, close, change, high, low)
                }
            } catch (_: Exception) {
                // Try next ticker or scanner POST fallback
            }
        }

        // 2. Fallback: TradingView Scanner POST endpoints (cfd / forex / global)
        return try {
            val endpoints = listOf(
                "https://scanner.tradingview.com/cfd/scan",
                "https://scanner.tradingview.com/forex/scan",
                "https://scanner.tradingview.com/global/scan"
            )
            val payload = JSONObject().apply {
                put("symbols", JSONObject().put("tickers", JSONArray(tickers)))
                put("columns", JSONArray(listOf("close", "change", "high", "low")))
            }.toString()
            val body = payload.toRequestBody("application/json; charset=utf-8".toMediaType())

            for (url in endpoints) {
                val request = Request.Builder()
                    .url(url)
                    .post(body)
                    .header("User-Agent", "Mozilla/5.0 (Android; XautSignalTerminal/2.0)")
                    .header("Accept", "application/json")
                    .build()
                httpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) continue
                    val raw = resp.body?.string() ?: continue
                    val data = JSONObject(raw).optJSONArray("data") ?: continue
                    for (i in 0 until data.length()) {
                        val row = data.optJSONObject(i) ?: continue
                        val s = row.optString("s")
                        val d = row.optJSONArray("d") ?: continue
                        val close = d.optDouble(0, Double.NaN)
                        if (close.isNaN() || close <= 0.0) continue
                        val change = d.optDouble(1, 0.0).let { if (it.isNaN()) 0.0 else it }
                        val high = d.optDouble(2, close).let { if (it.isNaN() || it <= 0.0) close else it }
                        val low = d.optDouble(3, close).let { if (it.isNaN() || it <= 0.0) close else it }
                        return TvQuote(s, close, change, high, low)
                    }
                }
            }
            null
        } catch (e: Exception) {
            Log.d(TAG, "TradingView scanner fallback for $tickers: ${e.message}")
            null
        }
    }

    private fun fetchGoldApiSpotXau(): Double? {
        return try {
            val raw = getJson("https://api.gold-api.com/price/XAU") ?: return null
            val price = JSONObject(raw).optDouble("price", Double.NaN)
            price.takeIf { !it.isNaN() && it > 0.0 }
        } catch (e: Exception) {
            Log.d(TAG, "Gold-API fallback unavailable: ${e.message}")
            null
        }
    }

    private suspend fun tryBinanceVision(
        symbol: TradingSymbol,
        timestamp: String
    ): MarketSnapshot? {
        val pair = symbol.binanceSymbol ?: return null
        return try {
            val tickerJson = fetchBinanceJson("/ticker/24hr?symbol=$pair") ?: return null
            val tickerObj = JSONObject(tickerJson)
            val lastPrice = tickerObj.optDouble("lastPrice", Double.NaN)
            if (lastPrice.isNaN() || lastPrice <= 0.0) return null
            val changePct = tickerObj.optDouble("priceChangePercent", 0.0)
            val high24h = tickerObj.optDouble("highPrice", lastPrice)
            val low24h = tickerObj.optDouble("lowPrice", lastPrice)

            val tfData = fetchAllTimeframeData { tf ->
                val raw = fetchBinanceJson(
                    "/klines?symbol=$pair&interval=${tf.binanceInterval}&limit=250"
                ) ?: return@fetchAllTimeframeData null
                val arr = JSONArray(raw)
                val candles = ArrayList<OhlcCandle>(arr.length())
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONArray(i)
                    candles.add(
                        OhlcCandle(
                            openTimeMs = item.getLong(0),
                            open = item.getString(1).toDouble(),
                            high = item.getString(2).toDouble(),
                            low = item.getString(3).toDouble(),
                            close = item.getString(4).toDouble(),
                            volume = item.optString(5).toDoubleOrNull()?.takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
                        )
                    )
                }
                val ind = IndicatorCalculator.calculate(tf, candles) ?: return@fetchAllTimeframeData null
                ind to candles
            }

            MarketSnapshot(
                symbol = symbol,
                currentPrice = lastPrice,
                change24hPercent = changePct,
                dailyHigh = high24h,
                dailyLow = low24h,
                indicatorsByTimeframe = tfData.mapValues { it.value.first },
                candlesByTimeframe = tfData.mapValues { it.value.second },
                sourceLabel = if (symbol == TradingSymbol.XAUUSD || symbol == TradingSymbol.XAUT) {
                    "Binance Live Gold ($pair)"
                } else {
                    "Binance Live ($pair)"
                },
                lastUpdatedGmt7 = timestamp,
                isManualOverride = false,
                isLiveFeed = true
            )
        } catch (e: Exception) {
            Log.d(TAG, "Binance fallback for ${symbol.displayName}: ${e.message}")
            null
        }
    }

    private suspend fun tryBybit(
        symbol: TradingSymbol,
        timestamp: String
    ): MarketSnapshot? {
        val bybitSym = symbol.bybitSymbol ?: return null
        return try {
            val tickerRaw = getJson("https://api.bybit.com/v5/market/tickers?category=spot&symbol=$bybitSym") ?: return null
            val list = JSONObject(tickerRaw).optJSONObject("result")?.optJSONArray("list") ?: return null
            if (list.length() == 0) return null
            val item = list.getJSONObject(0)
            val lastPrice = item.optString("lastPrice").toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
            val changePct = item.optString("price24hPcnt").toDoubleOrNull()?.times(100.0) ?: 0.0
            val high24h = item.optString("highPrice24h").toDoubleOrNull() ?: lastPrice
            val low24h = item.optString("lowPrice24h").toDoubleOrNull() ?: lastPrice

            val tfData = fetchAllTimeframeData { tf ->
                val raw = getJson(
                    "https://api.bybit.com/v5/market/kline?category=spot&symbol=$bybitSym&interval=${bybitIntervalFor(tf)}&limit=200"
                ) ?: return@fetchAllTimeframeData null
                val arr = JSONObject(raw).optJSONObject("result")?.optJSONArray("list") ?: return@fetchAllTimeframeData null
                val candles = ArrayList<OhlcCandle>(arr.length())
                for (i in (arr.length() - 1) downTo 0) {
                    val row = arr.getJSONArray(i)
                    candles.add(
                        OhlcCandle(
                            openTimeMs = row.getString(0).toLong(),
                            open = row.getString(1).toDouble(),
                            high = row.getString(2).toDouble(),
                            low = row.getString(3).toDouble(),
                            close = row.getString(4).toDouble(),
                            volume = row.optString(5).toDoubleOrNull()?.takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
                        )
                    )
                }
                val ind = IndicatorCalculator.calculate(tf, candles) ?: return@fetchAllTimeframeData null
                ind to candles
            }

            MarketSnapshot(
                symbol = symbol,
                currentPrice = lastPrice,
                change24hPercent = changePct,
                dailyHigh = high24h,
                dailyLow = low24h,
                indicatorsByTimeframe = tfData.mapValues { it.value.first },
                candlesByTimeframe = tfData.mapValues { it.value.second },
                sourceLabel = "Bybit Spot ($bybitSym)",
                lastUpdatedGmt7 = timestamp,
                isManualOverride = false,
                isLiveFeed = true
            )
        } catch (e: Exception) {
            Log.d(TAG, "Bybit fallback for ${symbol.displayName}: ${e.message}")
            null
        }
    }

    private suspend fun tryOkx(
        symbol: TradingSymbol,
        timestamp: String
    ): MarketSnapshot? {
        val instId = symbol.okxInstId ?: return null
        return try {
            val tickerRaw = getJson("https://www.okx.com/api/v5/market/ticker?instId=$instId") ?: return null
            val dataArr = JSONObject(tickerRaw).optJSONArray("data") ?: return null
            if (dataArr.length() == 0) return null
            val ticker = dataArr.getJSONObject(0)
            val lastPrice = ticker.optString("last").toDoubleOrNull() ?: return null
            val open24h = ticker.optString("open24h").toDoubleOrNull() ?: lastPrice
            val high24h = ticker.optString("high24h").toDoubleOrNull() ?: lastPrice
            val low24h = ticker.optString("low24h").toDoubleOrNull() ?: lastPrice
            val changePct = if (open24h > 0.0) ((lastPrice - open24h) / open24h) * 100.0 else 0.0

            val tfData = fetchAllTimeframeData { tf ->
                val raw = getJson(
                    "https://www.okx.com/api/v5/market/candles?instId=$instId&bar=${tf.okxBar}&limit=250"
                ) ?: return@fetchAllTimeframeData null
                val arr = JSONObject(raw).optJSONArray("data") ?: return@fetchAllTimeframeData null
                val candles = ArrayList<OhlcCandle>(arr.length())
                for (i in (arr.length() - 1) downTo 0) {
                    val row = arr.getJSONArray(i)
                    candles.add(
                        OhlcCandle(
                            openTimeMs = row.getString(0).toLong(),
                            open = row.getString(1).toDouble(),
                            high = row.getString(2).toDouble(),
                            low = row.getString(3).toDouble(),
                            close = row.getString(4).toDouble(),
                            volume = row.optString(5).toDoubleOrNull()?.takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
                        )
                    )
                }
                val ind = IndicatorCalculator.calculate(tf, candles) ?: return@fetchAllTimeframeData null
                ind to candles
            }

            MarketSnapshot(
                symbol = symbol,
                currentPrice = lastPrice,
                change24hPercent = changePct,
                dailyHigh = high24h,
                dailyLow = low24h,
                indicatorsByTimeframe = tfData.mapValues { it.value.first },
                candlesByTimeframe = tfData.mapValues { it.value.second },
                sourceLabel = "OKX Spot ($instId)",
                lastUpdatedGmt7 = timestamp,
                isManualOverride = false,
                isLiveFeed = true
            )
        } catch (e: Exception) {
            Log.d(TAG, "OKX fallback for ${symbol.displayName}: ${e.message}")
            null
        }
    }

    private suspend fun tryYahoo(
        symbol: TradingSymbol,
        timestamp: String
    ): MarketSnapshot? {
        return try {
            val encodedSym = URLEncoder.encode(symbol.yahooSymbol, "UTF-8")
            val primaryResult = fetchYahooChart(encodedSym, Timeframe.M15) ?: return null
            val meta = primaryResult.first
            val m15Candles = primaryResult.second

            val currentPrice = meta.optDouble("regularMarketPrice", Double.NaN)
                .takeIf { !it.isNaN() && it > 0.0 }
                ?: m15Candles.lastOrNull()?.close
                ?: return null

            val prevClose = meta.optDouble("chartPreviousClose", Double.NaN)
                .takeIf { !it.isNaN() && it > 0.0 }
                ?: meta.optDouble("previousClose", currentPrice)
            val changePct = if (prevClose > 0.0) ((currentPrice - prevClose) / prevClose) * 100.0 else 0.0

            val dayHigh = meta.optDouble("regularMarketDayHigh", Double.NaN)
                .takeIf { !it.isNaN() && it > 0.0 }
                ?: m15Candles.takeLast(96).maxOfOrNull { it.high }
                ?: currentPrice
            val dayLow = meta.optDouble("regularMarketDayLow", Double.NaN)
                .takeIf { !it.isNaN() && it > 0.0 }
                ?: m15Candles.takeLast(96).minOfOrNull { it.low }
                ?: currentPrice

            val (indicators, candlesMap) = coroutineScope {
                val m1Def = async { fetchYahooChart(encodedSym, Timeframe.M1)?.second }
                val m5Def = async { fetchYahooChart(encodedSym, Timeframe.M5)?.second }
                val h1Def = async { fetchYahooChart(encodedSym, Timeframe.H1)?.second }
                val d1Def = async { fetchYahooChart(encodedSym, Timeframe.D1)?.second }

                val m1Candles = m1Def.await()
                val m5Candles = m5Def.await()
                val h1Candles = h1Def.await()
                val h4Candles = h1Candles?.let { aggregateCandles(it, 4) }
                val d1Candles = d1Def.await()

                val inds = buildMap {
                    m1Candles?.let { IndicatorCalculator.calculate(Timeframe.M1, it) }?.let { put(Timeframe.M1, it) }
                    m5Candles?.let { IndicatorCalculator.calculate(Timeframe.M5, it) }?.let { put(Timeframe.M5, it) }
                    IndicatorCalculator.calculate(Timeframe.M15, m15Candles)?.let { put(Timeframe.M15, it) }
                    h1Candles?.let { IndicatorCalculator.calculate(Timeframe.H1, it) }?.let { put(Timeframe.H1, it) }
                    h4Candles?.let { IndicatorCalculator.calculate(Timeframe.H4, it) }?.let { put(Timeframe.H4, it) }
                    d1Candles?.let { IndicatorCalculator.calculate(Timeframe.D1, it) }?.let { put(Timeframe.D1, it) }
                }

                val cMap = buildMap {
                    m1Candles?.let { put(Timeframe.M1, it) }
                    m5Candles?.let { put(Timeframe.M5, it) }
                    put(Timeframe.M15, m15Candles)
                    h1Candles?.let { put(Timeframe.H1, it) }
                    h4Candles?.let { put(Timeframe.H4, it) }
                    d1Candles?.let { put(Timeframe.D1, it) }
                }
                inds to cMap
            }

            MarketSnapshot(
                symbol = symbol,
                currentPrice = currentPrice,
                change24hPercent = changePct,
                dailyHigh = dayHigh,
                dailyLow = dayLow,
                indicatorsByTimeframe = indicators,
                candlesByTimeframe = candlesMap,
                sourceLabel = "Global Feed (${symbol.yahooSymbol})",
                lastUpdatedGmt7 = timestamp,
                isManualOverride = false,
                isLiveFeed = true
            )
        } catch (e: Exception) {
            Log.d(TAG, "Yahoo fallback for ${symbol.displayName}: ${e.message}")
            null
        }
    }

    private fun aggregateCandles(candles: List<OhlcCandle>, groupSize: Int): List<OhlcCandle> {
        if (candles.size < groupSize) return candles
        return candles.chunked(groupSize).map { chunk ->
            OhlcCandle(
                openTimeMs = chunk.first().openTimeMs,
                open = chunk.first().open,
                high = chunk.maxOf { it.high },
                low = chunk.minOf { it.low },
                close = chunk.last().close,
                volume = chunk.sumOf { it.volume }
            )
        }
    }

    private fun fetchYahooChart(
        encodedSymbol: String,
        tf: Timeframe
    ): Pair<JSONObject, List<OhlcCandle>>? {
        val url =
            "https://query1.finance.yahoo.com/v8/finance/chart/$encodedSymbol?interval=${tf.yahooInterval}&range=${tf.yahooRange}"
        val raw = getJson(url) ?: return null
        val chart = JSONObject(raw).optJSONObject("chart") ?: return null
        val results = chart.optJSONArray("result") ?: return null
        if (results.length() == 0) return null
        val resultObj = results.getJSONObject(0)
        val meta = resultObj.optJSONObject("meta") ?: JSONObject()
        val timestamps = resultObj.optJSONArray("timestamp") ?: return null
        val quote = resultObj
            .optJSONObject("indicators")
            ?.optJSONArray("quote")
            ?.optJSONObject(0) ?: return null

        val opens = quote.optJSONArray("open") ?: return null
        val highs = quote.optJSONArray("high") ?: return null
        val lows = quote.optJSONArray("low") ?: return null
        val closes = quote.optJSONArray("close") ?: return null
        val volumes = quote.optJSONArray("volume")

        val candles = ArrayList<OhlcCandle>(timestamps.length())
        for (i in 0 until timestamps.length()) {
            if (opens.isNull(i) || highs.isNull(i) || lows.isNull(i) || closes.isNull(i)) continue
            val o = opens.optDouble(i, Double.NaN)
            val h = highs.optDouble(i, Double.NaN)
            val l = lows.optDouble(i, Double.NaN)
            val c = closes.optDouble(i, Double.NaN)
            if (o.isNaN() || h.isNaN() || l.isNaN() || c.isNaN()) continue
            val v = if (volumes != null && !volumes.isNull(i)) {
                volumes.optDouble(i, 0.0).takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
            } else 0.0
            candles.add(
                OhlcCandle(
                    openTimeMs = timestamps.getLong(i) * 1000L,
                    open = o,
                    high = h,
                    low = l,
                    close = c,
                    volume = v
                )
            )
        }
        return meta to candles
    }

    private suspend fun fetchAllTimeframeData(
        fetcher: (Timeframe) -> Pair<TechnicalIndicators, List<OhlcCandle>>?
    ): Map<Timeframe, Pair<TechnicalIndicators, List<OhlcCandle>>> = coroutineScope {
        allTimeframes.map { tf ->
            async { tf to fetcher(tf) }
        }.mapNotNull { deferred ->
            val (tf, value) = deferred.await()
            value?.let { tf to it }
        }.toMap()
    }

    private fun getJson(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android; XautSignalTerminal/2.0)")
            .header("Accept", "application/json")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body?.string()
        }
    }
}
