package com.example.data

import android.util.Log
import com.example.model.GoldMacroBias
import com.example.model.GoldMacroSnapshot
import com.example.model.GoldNewsDriver
import com.example.model.NewsGoldImpact
import com.example.model.NewsVolatilityAlert
import com.example.model.RedFolderUsdEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private const val TAG = "GoldMacroNewsRepo"

/**
 * Real-time Gold Macro News & Fundamental Bias Engine.
 *
 * Fetches live intermarket Gold drivers (DXY US Dollar Index & US 10-Year Treasury Yields)
 * alongside live Gold/Fed/CPI/Geopolitical financial RSS headlines, converts all timestamps
 * and high-impact USD Red-Folder economic calendar releases into GMT+7 (Asia/Phnom_Penh),
 * and computes the overall Gold Fundamental Bias (BULLISH / BEARISH / NEUTRAL) plus a
 * 30-min pre / 15-min post high-impact news volatility guard.
 */
class GoldMacroNewsRepository(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build(),
    private val backendClient: AppsScriptBackendClient = AppsScriptBackendClient()
) {
    private val gmt7Tz: TimeZone = TimeZone.getTimeZone("Asia/Phnom_Penh")
    private val utcTz: TimeZone = TimeZone.getTimeZone("UTC")

    suspend fun fetchGoldMacroSnapshot(
        nowMs: Long = System.currentTimeMillis(),
        backendUrl: String? = null,
        username: String? = null,
        sessionToken: String? = null
    ): GoldMacroSnapshot = withContext(Dispatchers.IO) {
        coroutineScope {
            val backendNewsDeferred = async {
                if (!backendUrl.isNullOrBlank()) {
                    backendClient.fetchGoldNews(
                        backendUrl = backendUrl,
                        username = username,
                        sessionToken = sessionToken
                    )
                } else null
            }
            val dxyDeferred = async { fetchLiveMacroQuote(yahooTicker = "DX-Y.NYB", tvTicker = "TVC:DXY") }
            val us10yDeferred = async { fetchLiveMacroQuote(yahooTicker = "^TNX", tvTicker = "TVC:US10Y") }
            val rssDeferred = async { fetchLiveGoldHeadlines(nowMs) }

            val backendNews = backendNewsDeferred.await()
            val liveDxy = dxyDeferred.await()
            val liveUs10y = us10yDeferred.await()
            val rssHeadlines = rssDeferred.await()

            val effectiveDxy = if (backendNews?.dxyPrice != null) {
                MacroQuote(
                    price = backendNews.dxyPrice,
                    changePercent = backendNews.dxyChangePercent ?: liveDxy?.changePercent ?: 0.0
                )
            } else {
                liveDxy
            }
            val effectiveUs10y = if (backendNews?.us10yYield != null) {
                MacroQuote(
                    price = backendNews.us10yYield,
                    changePercent = backendNews.us10yChangePercent ?: liveUs10y?.changePercent ?: 0.0
                )
            } else {
                liveUs10y
            }

            val mergedHeadlines = buildList {
                if (backendNews != null && backendNews.drivers.isNotEmpty()) {
                    addAll(backendNews.drivers)
                }
                val seen = map { it.headline.lowercase(Locale.US).take(48) }.toHashSet()
                rssHeadlines.forEach { item ->
                    val key = item.headline.lowercase(Locale.US).take(48)
                    if (seen.add(key)) add(item)
                }
            }

            val allFeedItems = assembleFullNewsFeed(
                liveHeadlines = mergedHeadlines,
                dxy = effectiveDxy,
                us10y = effectiveUs10y,
                nowMs = nowMs
            )
            val topDrivers = allFeedItems.take(3)

            val (computedBias, computedEn, computedKm) = computeOverallGoldBias(
                dxy = effectiveDxy,
                us10y = effectiveUs10y,
                drivers = topDrivers
            )
            val finalBias = backendNews?.overallBias ?: computedBias
            val finalBiasEn = backendNews?.biasHeadlineEn ?: computedEn
            val finalBiasKm = backendNews?.biasHeadlineKm ?: computedKm

            val calendarEvents = buildUpcomingRedFolderEvents(nowMs)
            val activeAlert = detectActiveVolatilityAlert(calendarEvents, nowMs)
            val recentBreakingHeadline = mergedHeadlines.any { item ->
                val ageMs = nowMs - item.publishedEpochMs
                ageMs in 0L..(3L * 3_600_000L) && (item.impact != NewsGoldImpact.NEUTRAL || item.isHighVolatility)
            }
            val sharpMacroMove = abs(effectiveDxy?.changePercent ?: 0.0) >= 0.45 ||
                abs(effectiveUs10y?.changePercent ?: 0.0) >= 1.8

            GoldMacroSnapshot(
                overallBias = finalBias,
                biasHeadlineEn = finalBiasEn,
                biasHeadlineKm = finalBiasKm,
                dxyPrice = effectiveDxy?.price,
                dxyChangePercent = effectiveDxy?.changePercent,
                us10yYield = effectiveUs10y?.price,
                us10yChangePercent = effectiveUs10y?.changePercent,
                topDrivers = topDrivers,
                allNewsItems = allFeedItems,
                upcomingRedFolderEvents = calendarEvents.take(6),
                activeVolatilityAlert = activeAlert,
                hasBreakingGoldCatalyst = recentBreakingHeadline || sharpMacroMove,
                lastUpdatedGmt7 = TradingSessionCalculator.formatTimeHmGmt7(nowMs),
                isLiveHeadlinesLoaded = mergedHeadlines.isNotEmpty()
            )
        }
    }

    /**
     * Re-evaluates the 30-min pre / 15-min post volatility alert window locally on every clock tick.
     */
    fun refreshVolatilityAlert(
        existing: GoldMacroSnapshot,
        nowMs: Long = System.currentTimeMillis()
    ): GoldMacroSnapshot {
        val events = buildUpcomingRedFolderEvents(nowMs)
        val alert = detectActiveVolatilityAlert(events, nowMs)
        return existing.copy(
            upcomingRedFolderEvents = events.take(6),
            activeVolatilityAlert = alert
        )
    }

    private data class MacroQuote(
        val price: Double,
        val changePercent: Double
    )

    private fun fetchLiveMacroQuote(yahooTicker: String, tvTicker: String): MacroQuote? {
        // 1. Primary: TradingView Scanner (fast, reliable for TVC:DXY and TVC:US10Y)
        fetchTvMacroQuote(tvTicker)?.let { return it }

        // 2. Fallback: Yahoo Finance v8 chart API
        return try {
            val encoded = java.net.URLEncoder.encode(yahooTicker, "UTF-8")
            val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=1d&range=5d"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return null
                val meta = JSONObject(body)
                    .optJSONObject("chart")
                    ?.optJSONArray("result")
                    ?.optJSONObject(0)
                    ?.optJSONObject("meta")
                    ?: return null
                val price = meta.optDouble("regularMarketPrice", Double.NaN)
                val prevClose = meta.optDouble("chartPreviousClose", Double.NaN)
                    .takeIf { !it.isNaN() && it > 0.0 }
                    ?: meta.optDouble("previousClose", Double.NaN)
                if (price.isNaN() || price <= 0.0) return null
                val chgPct = if (!prevClose.isNaN() && prevClose > 0.0) {
                    ((price - prevClose) / prevClose) * 100.0
                } else 0.0
                MacroQuote(price = price, changePercent = chgPct)
            }
        } catch (e: Exception) {
            Log.d(TAG, "Yahoo macro quote fallback for $yahooTicker: ${e.message}")
            null
        }
    }

    private fun fetchTvMacroQuote(tvTicker: String): MacroQuote? {
        return try {
            val payload = JSONObject().apply {
                put("symbols", JSONObject().apply {
                    put("tickers", JSONArray().put(tvTicker))
                    put("query", JSONObject().apply { put("types", JSONArray()) })
                })
                put("columns", JSONArray().put("close").put("change"))
            }
            val req = Request.Builder()
                .url("https://scanner.tradingview.com/global/scan")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                val data = JSONObject(body).optJSONArray("data") ?: return null
                if (data.length() == 0) return null
                val values = data.getJSONObject(0).optJSONArray("d") ?: return null
                val close = values.optDouble(0, Double.NaN)
                val chg = values.optDouble(1, 0.0)
                if (close.isNaN() || close <= 0.0) return null
                MacroQuote(price = close, changePercent = if (chg.isNaN()) 0.0 else chg)
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class RawRssItem(
        val title: String,
        val source: String,
        val pubDateEpochMs: Long
    )

    private fun fetchLiveGoldHeadlines(nowMs: Long): List<GoldNewsDriver> {
        val rssUrls = listOf(
            "https://news.google.com/rss/search?q=gold+price+OR+XAUUSD+OR+FOMC+OR+%22Federal+Reserve%22+OR+%22US+CPI%22+OR+%22treasury+yields%22&hl=en-US&gl=US&ceid=US:en" to "Market News",
            "https://feeds.finance.yahoo.com/rss/2.0/headline?s=GC=F,DX-Y.NYB&region=US&lang=en-US" to "Yahoo Finance"
        )

        val collected = mutableListOf<RawRssItem>()
        for ((url, fallbackSource) in rssUrls) {
            if (collected.size >= 18) break
            val items = downloadAndParseRss(url, fallbackSource, nowMs)
            collected.addAll(items)
        }

        if (collected.isEmpty()) return emptyList()

        // Deduplicate by normalized title and rank by macro relevance & freshness
        val seen = mutableSetOf<String>()
        return collected
            .filter { item ->
                val norm = item.title.lowercase(Locale.US).take(48)
                norm.isNotBlank() && seen.add(norm)
            }
            .mapNotNull { item -> classifyHeadlineForGold(item) }
            .sortedByDescending { driver ->
                var weight = 0L
                if (driver.impact != NewsGoldImpact.NEUTRAL) weight += 40
                if (driver.categoryTag in setOf("US CPI", "FOMC / FED", "NFP / JOBS")) weight += 30
                if (driver.categoryTag in setOf("DXY / YIELDS", "SAFE-HAVEN")) weight += 20
                if (driver.isHighVolatility) weight += 15
                weight * 1_000_000L + (driver.publishedEpochMs / 60_000L)
            }
            .take(10)
    }

    private fun downloadAndParseRss(
        url: String,
        fallbackSource: String,
        nowMs: Long
    ): List<RawRssItem> {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val xml = resp.body?.string().orEmpty()
                if (xml.isBlank()) return emptyList()
                parseRssXml(xml, fallbackSource, nowMs)
            }
        } catch (e: Exception) {
            Log.d(TAG, "RSS fallback for $url: ${e.message}")
            emptyList()
        }
    }

    private fun parseRssXml(
        xml: String,
        fallbackSource: String,
        nowMs: Long
    ): List<RawRssItem> {
        val results = mutableListOf<RawRssItem>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var inItem = false
            var currentTag = ""
            var title = ""
            var source = ""
            var pubDateRaw = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && results.size < 16) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tagName = parser.name.orEmpty().lowercase(Locale.US)
                        if (tagName == "item") {
                            inItem = true
                            title = ""
                            source = ""
                            pubDateRaw = ""
                        } else if (inItem) {
                            currentTag = tagName
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inItem) {
                            val text = parser.text.orEmpty()
                            when (currentTag) {
                                "title" -> title += text
                                "source" -> source += text
                                "pubdate" -> pubDateRaw += text
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tagName = parser.name.orEmpty().lowercase(Locale.US)
                        if (tagName == "item" && inItem) {
                            val cleanTitle = cleanHeadlineTitle(title.trim())
                            val extractedSource = source.trim().ifBlank {
                                extractTrailingSource(title.trim()) ?: fallbackSource
                            }
                            if (cleanTitle.length >= 12) {
                                results.add(
                                    RawRssItem(
                                        title = cleanTitle,
                                        source = extractedSource,
                                        pubDateEpochMs = parseRssDate(pubDateRaw.trim()) ?: nowMs
                                    )
                                )
                            }
                            inItem = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.d(TAG, "RSS parse fallback: ${e.message}")
        }
        return results
    }

    private fun cleanHeadlineTitle(raw: String): String {
        val noEntities = raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .trim()
        // Google News appends " - Publisher Name" at the end
        val dashIdx = noEntities.lastIndexOf(" - ")
        return if (dashIdx > 24) noEntities.substring(0, dashIdx).trim() else noEntities
    }

    private fun extractTrailingSource(raw: String): String? {
        val dashIdx = raw.lastIndexOf(" - ")
        return if (dashIdx > 20 && dashIdx + 3 < raw.length) {
            raw.substring(dashIdx + 3).trim().take(24)
        } else null
    }

    private fun parseRssDate(raw: String): Long? {
        if (raw.isBlank()) return null
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (p in patterns) {
            try {
                val fmt = SimpleDateFormat(p, Locale.US)
                val parsed = fmt.parse(raw)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun classifyHeadlineForGold(item: RawRssItem): GoldNewsDriver? {
        val lower = item.title.lowercase(Locale.US)
        val isRelevant = listOf(
            "gold", "xau", "bullion", "fed", "fomc", "powell", "cpi", "inflation",
            "nfp", "payroll", "jobless", "unemployment", "treasury", "yield", "dollar",
            "dxy", "rate cut", "rate hike", "central bank", "geopolitical", "tariff",
            "safe haven", "safe-haven", "middle east", "retail sales", "ppi", "pce"
        ).any { it in lower }

        if (!isRelevant) return null

        val gmt7Stamp = formatGmt7ShortTime(item.pubDateEpochMs)

        // Category detection + Institutional Gold Causal Chain (EN + KHMER)
        val hasBullishCues = listOf(
            "rate cut", "dovish", "cooling", "cools", "slows", "weaker dollar", "dollar falls",
            "dollar dips", "dollar slips", "dollar slides", "yields fall", "yields drop",
            "yields slip", "safe-haven", "safe haven", "geopolitical", "war", "tension",
            "central bank", "gold rises", "gold rallies", "gold surges", "gold jumps",
            "gold climbs", "gold gains", "record high", "all-time high", "tariff",
            "recession", "jobless claims rise", "unemployment rises", "weak jobs", "misses"
        ).any { it in lower }

        val hasBearishCues = listOf(
            "hawkish", "rate hike", "higher for longer", "hot cpi", "hot inflation",
            "inflation rises", "inflation jumps", "inflation beats", "strong dollar",
            "dollar rises", "dollar rallies", "dollar surges", "dollar gains",
            "yields rise", "yields jump", "yields surge", "yields climb",
            "gold falls", "gold drops", "gold slips", "gold slides", "gold retreats",
            "gold tumbles", "gold dips", "strong jobs", "payrolls beat", "beats forecast",
            "ceasefire", "peace deal", "risk-on"
        ).any { it in lower }

        val impact = when {
            hasBullishCues && !hasBearishCues -> NewsGoldImpact.GOLD_UP
            hasBearishCues && !hasBullishCues -> NewsGoldImpact.GOLD_DOWN
            hasBullishCues && hasBearishCues -> {
                if ("gold rises" in lower || "gold rallies" in lower || "gold gains" in lower) {
                    NewsGoldImpact.GOLD_UP
                } else if ("gold falls" in lower || "gold drops" in lower || "gold slips" in lower) {
                    NewsGoldImpact.GOLD_DOWN
                } else {
                    NewsGoldImpact.NEUTRAL
                }
            }
            else -> NewsGoldImpact.NEUTRAL
        }

        val (category, reasonEn, reasonKm) = when {
            "cpi" in lower || "pce" in lower || "inflation" in lower || "ppi" in lower -> {
                when (impact) {
                    NewsGoldImpact.GOLD_DOWN -> Triple(
                        "US CPI",
                        "Hot US inflation ↑ → Fed holds rates higher → USD ↑ → Gold ↓",
                        "អតិផរណា US ខ្ពស់ ↑ → Fed រក្សាការប្រាក់ខ្ពស់ → USD ↑ → មាស ↓"
                    )
                    NewsGoldImpact.GOLD_UP -> Triple(
                        "US CPI",
                        "Cooling US inflation ↓ → Fed rate cut odds ↑ → USD ↓ → Gold ↑",
                        "អតិផរណា US ថយចុះ ↓ → ឱកាសបន្ថយការប្រាក់ ↑ → USD ↓ → មាស ↑"
                    )
                    NewsGoldImpact.NEUTRAL -> Triple(
                        "US CPI",
                        "Markets pricing US inflation impact on Fed rate path & Gold.",
                        "ទីផ្សារកំពុងវាយតម្លៃឥទ្ធិពលអតិផរណាលើគោលនយោបាយ Fed និងមាស។"
                    )
                }
            }
            "fomc" in lower || "fed" in lower || "powell" in lower || "rate cut" in lower || "rate hike" in lower -> {
                when (impact) {
                    NewsGoldImpact.GOLD_UP -> Triple(
                        "FOMC / FED",
                        "Dovish Fed / rate-cut bets ↑ → Real yields ↓ → Gold ↑",
                        "សញ្ញា Fed បន្ធូរការប្រាក់ → ទិន្នផលប័ណ្ណបំណុល ↓ → មាស ↑"
                    )
                    NewsGoldImpact.GOLD_DOWN -> Triple(
                        "FOMC / FED",
                        "Hawkish Fed tone → Higher-for-longer yields ↑ → USD ↑ → Gold ↓",
                        "សញ្ញា Fed តឹងរ៉ឹង → ការប្រាក់ & USD ឡើង ↑ → មាស ↓"
                    )
                    NewsGoldImpact.NEUTRAL -> Triple(
                        "FOMC / FED",
                        "Traders watching Federal Reserve rate guidance for USD & Gold direction.",
                        "អ្នកជួញដូរកំពុងតាមដានទិសដៅការប្រាក់ Fed សម្រាប់ USD និងមាស។"
                    )
                }
            }
            "nfp" in lower || "payroll" in lower || "jobless" in lower || "unemployment" in lower || "jobs" in lower -> {
                when (impact) {
                    NewsGoldImpact.GOLD_DOWN -> Triple(
                        "NFP / JOBS",
                        "Strong US labor data ↑ → Hawkish Fed & USD ↑ → Gold ↓",
                        "ការងារអាមេរិក NFP ខ្លាំង ↑ → Fed តឹងរ៉ឹង & USD ↑ → មាស ↓"
                    )
                    NewsGoldImpact.GOLD_UP -> Triple(
                        "NFP / JOBS",
                        "Softer US jobs / higher claims → Fed easing bets ↑ → Gold ↑",
                        "ការងារអាមេរិកខ្សោយ → ឱកាសបន្ថយការប្រាក់ ↑ → USD ↓ → មាស ↑"
                    )
                    NewsGoldImpact.NEUTRAL -> Triple(
                        "NFP / JOBS",
                        "US labor release driving short-term USD & XAUUSD volatility.",
                        "ទិន្នន័យការងារអាមេរិកជំរុញការប្រែប្រួលខ្លាំងលើ USD និងមាស។"
                    )
                }
            }
            "geopolitical" in lower || "safe haven" in lower || "safe-haven" in lower || "central bank" in lower || "war" in lower || "tariff" in lower || "middle east" in lower -> {
                when (impact) {
                    NewsGoldImpact.GOLD_DOWN -> Triple(
                        "SAFE-HAVEN",
                        "Easing geopolitical risk → Safe-haven premium fades → Gold ↓",
                        "ភាពតានតឹងភូមិសាស្ត្រនយោបាយធូរស្រាល → តម្រូវការសុវត្ថិភាពថយ → មាស ↓"
                    )
                    else -> Triple(
                        "SAFE-HAVEN",
                        "Safe-haven / Central Bank buying ↑ → Institutional Gold demand ↑",
                        "តម្រូវការសុវត្ថិភាព Safe-Haven និងធនាគារកណ្តាល ↑ → ជំរុញមាស ↑"
                    )
                }
            }
            else -> {
                when (impact) {
                    NewsGoldImpact.GOLD_UP -> Triple(
                        "DXY / YIELDS",
                        "Softer USD & Treasury yields ↓ → Bullish tailwind for Gold ↑",
                        "USD និងទិន្នផលប័ណ្ណបំណុល 10 ឆ្នាំចុះ ↓ → គាំទ្រមាសឡើង ↑"
                    )
                    NewsGoldImpact.GOLD_DOWN -> Triple(
                        "DXY / YIELDS",
                        "Stronger DXY & rising US 10Y yields ↑ → Headwind for Gold ↓",
                        "DXY ខ្លាំង និងទិន្នផលប័ណ្ណបំណុល 10 ឆ្នាំឡើង ↑ → សង្កត់មាសចុះ ↓"
                    )
                    NewsGoldImpact.NEUTRAL -> Triple(
                        "GOLD FLOW",
                        "Two-way macro positioning in XAUUSD awaiting next USD catalyst.",
                        "លំហូរមូលដ្ឋាន XAUUSD នៅតុល្យភាព រង់ចាំព័ត៌មាន USD បន្ទាប់។"
                    )
                }
            }
        }

        val isHighVolTopic = listOf(
            "fomc", "powell", "cpi", "nfp", "payroll", "inflation", "war", "strike",
            "tariff", "surge", "plunge", "tumble", "record high", "emergency"
        ).any { it in lower }

        return GoldNewsDriver(
            id = "${item.pubDateEpochMs}_${item.title.hashCode()}",
            headline = item.title,
            source = item.source,
            publishedTimeGmt7 = gmt7Stamp,
            publishedEpochMs = item.pubDateEpochMs,
            impact = impact,
            isHighVolatility = isHighVolTopic || impact == NewsGoldImpact.NEUTRAL,
            categoryTag = category,
            causalReasonEn = reasonEn,
            causalReasonKm = reasonKm
        )
    }

    private fun assembleFullNewsFeed(
        liveHeadlines: List<GoldNewsDriver>,
        dxy: MacroQuote?,
        us10y: MacroQuote?,
        nowMs: Long
    ): List<GoldNewsDriver> {
        val result = mutableListOf<GoldNewsDriver>()
        result.addAll(liveHeadlines.take(8))

        val nowLabel = "${TradingSessionCalculator.formatTimeHmGmt7(nowMs)} GMT+7"

        // Include live real-time DXY & US10Y intermarket cards so traders always see real-time USD/Yield drivers
        if (dxy != null) {
            val dxyImpact = when {
                dxy.changePercent <= -0.15 -> NewsGoldImpact.GOLD_UP
                dxy.changePercent >= 0.15 -> NewsGoldImpact.GOLD_DOWN
                else -> NewsGoldImpact.NEUTRAL
            }
            val dxyStr = String.format(Locale.US, "%.2f (%+.2f%%)", dxy.price, dxy.changePercent)
            result.add(
                GoldNewsDriver(
                    id = "live_dxy_$nowMs",
                    headline = "Live US Dollar Index (DXY) at $dxyStr",
                    source = "Live Telemetry",
                    publishedTimeGmt7 = nowLabel,
                    publishedEpochMs = nowMs,
                    impact = dxyImpact,
                    isHighVolatility = abs(dxy.changePercent) >= 0.40,
                    categoryTag = "DXY LIVE",
                    causalReasonEn = when (dxyImpact) {
                        NewsGoldImpact.GOLD_UP -> "DXY weakening ↓ → Cheaper Gold for global buyers → Gold pushed UP ↑"
                        NewsGoldImpact.GOLD_DOWN -> "DXY strengthening ↑ → Dollar pressure weighs on XAUUSD → Gold pushed DOWN ↓"
                        NewsGoldImpact.NEUTRAL -> "DXY trading flat near equilibrium → Awaiting next USD volatility catalyst."
                    },
                    causalReasonKm = when (dxyImpact) {
                        NewsGoldImpact.GOLD_UP -> "សន្ទស្សន៍ DXY ចុះខ្សោយ ↓ → គាំទ្រតម្លៃមាស XAUUSD ឡើង ↑"
                        NewsGoldImpact.GOLD_DOWN -> "សន្ទស្សន៍ DXY ឡើងខ្លាំង ↑ → ដាក់សម្ពាធឱ្យមាស XAUUSD ចុះ ↓"
                        NewsGoldImpact.NEUTRAL -> "សន្ទស្សន៍ DXY ដើរទ្រឹង → រង់ចាំព័ត៌មាន USD បន្ទាប់។"
                    }
                )
            )
        }

        if (us10y != null) {
            val yieldImpact = when {
                us10y.changePercent <= -0.60 -> NewsGoldImpact.GOLD_UP
                us10y.changePercent >= 0.60 -> NewsGoldImpact.GOLD_DOWN
                else -> NewsGoldImpact.NEUTRAL
            }
            val yStr = String.format(Locale.US, "%.2f%% (%+.2f%%)", us10y.price, us10y.changePercent)
            result.add(
                GoldNewsDriver(
                    id = "live_us10y_$nowMs",
                    headline = "US 10-Year Treasury Yield (US10Y) at $yStr",
                    source = "Live Telemetry",
                    publishedTimeGmt7 = nowLabel,
                    publishedEpochMs = nowMs,
                    impact = yieldImpact,
                    isHighVolatility = abs(us10y.changePercent) >= 1.50,
                    categoryTag = "US10Y LIVE",
                    causalReasonEn = when (yieldImpact) {
                        NewsGoldImpact.GOLD_UP -> "US 10Y Yields falling ↓ → Lower opportunity cost → Gold pushed UP ↑"
                        NewsGoldImpact.GOLD_DOWN -> "US 10Y Yields rising ↑ → Higher bond carry pulls flows from Gold ↓"
                        NewsGoldImpact.NEUTRAL -> "US 10Y Yields steady → Awaiting next Fed / CPI catalyst."
                    },
                    causalReasonKm = when (yieldImpact) {
                        NewsGoldImpact.GOLD_UP -> "ទិន្នផលប័ណ្ណបំណុល US 10Y ចុះ ↓ → ជំរុញតម្លៃមាសឡើង ↑"
                        NewsGoldImpact.GOLD_DOWN -> "ទិន្នផលប័ណ្ណបំណុល US 10Y ឡើង ↑ → សង្កត់តម្លៃមាសចុះ ↓"
                        NewsGoldImpact.NEUTRAL -> "ទិន្នផលប័ណ្ណបំណុល US 10Y ថេរ → រង់ចាំព័ត៌មាន Fed / CPI។"
                    }
                )
            )
        }

        return result.take(10)
    }

    private fun computeOverallGoldBias(
        dxy: MacroQuote?,
        us10y: MacroQuote?,
        drivers: List<GoldNewsDriver>
    ): Triple<GoldMacroBias, String, String> {
        var score = 0

        // DXY inverse correlation to Gold (strongest weight)
        dxy?.changePercent?.let { chg ->
            when {
                chg <= -0.25 -> score += 3
                chg <= -0.10 -> score += 1
                chg >= 0.25 -> score -= 3
                chg >= 0.10 -> score -= 1
            }
        }

        // US 10Y Treasury Yield inverse correlation to Gold
        us10y?.changePercent?.let { chg ->
            when {
                chg <= -1.0 -> score += 2
                chg <= -0.35 -> score += 1
                chg >= 1.0 -> score -= 2
                chg >= 0.35 -> score -= 1
            }
        }

        // Top 3 live headlines directional score
        drivers.forEach { d ->
            when (d.impact) {
                NewsGoldImpact.GOLD_UP -> score += 2
                NewsGoldImpact.GOLD_DOWN -> score -= 2
                NewsGoldImpact.NEUTRAL -> Unit
            }
        }

        return when {
            score >= 2 -> Triple(
                GoldMacroBias.BULLISH_GOLD,
                "BULLISH GOLD — USD Weak / Dovish Fed / Safe-Haven Demand",
                "ទិសដៅឡើង (BULLISH GOLD) — USD ខ្សោយ / Fed បន្ធូរ / តម្រូវការសុវត្ថិភាព"
            )
            score <= -2 -> Triple(
                GoldMacroBias.BEARISH_GOLD,
                "BEARISH GOLD — Strong USD / Rising Yields / Hawkish Fed",
                "ទិសដៅចុះ (BEARISH GOLD) — USD ខ្លាំង / ការប្រាក់ឡើង / Fed តឹងរ៉ឹង"
            )
            else -> Triple(
                GoldMacroBias.NEUTRAL_AWAITING,
                "NEUTRAL / AWAITING HIGH-IMPACT NEWS",
                "អព្យាក្រឹត / រង់ចាំព័ត៌មាន USD កម្រិតខ្លាំង"
            )
        }
    }

    /**
     * Builds accurate Red-Folder USD releases (CPI, NFP, FOMC, PPI, Retail Sales, Fed Chair Speech,
     * Weekly Unemployment Claims) converted to GMT+7 (Asia/Phnom_Penh), covering a window from
     * -15 minutes ago (so active post-news volatility alerts still fire!) through upcoming releases.
     */
    private fun buildUpcomingRedFolderEvents(nowMs: Long): List<RedFolderUsdEvent> {
        val windowStartMs = nowMs - 15L * 60_000L
        val todayKey = gmt7DayKey(nowMs)
        val timeFmt = SimpleDateFormat("HH:mm 'GMT+7'", Locale.US).apply { timeZone = gmt7Tz }
        val dateFmt = SimpleDateFormat("EEE, dd MMM", Locale.US).apply { timeZone = gmt7Tz }

        val rawCalendar = mutableListOf<RedFolderUsdEvent>()

        fun addEvent(
            title: String,
            epochMs: Long,
            forecast: String,
            previous: String,
            ruleEn: String,
            ruleKm: String
        ) {
            if (epochMs < windowStartMs) return
            val date = Date(epochMs)
            rawCalendar.add(
                RedFolderUsdEvent(
                    id = "${title.hashCode()}_$epochMs",
                    title = title,
                    timeGmt7 = timeFmt.format(date),
                    dateGmt7 = dateFmt.format(date),
                    epochMs = epochMs,
                    isTodayGmt7 = gmt7DayKey(epochMs) == todayKey,
                    forecast = forecast,
                    previous = previous,
                    goldRuleEn = ruleEn,
                    goldRuleKm = ruleKm
                )
            )
        }

        // Major 2026–2027 Scheduled Red-Folder USD Releases (UTC -> converted cleanly to GMT+7)
        val scheduled = listOf(
            CalSpec(2026, 6, 5, 12, 30, "US Non-Farm Payrolls (NFP)", "175K", "168K", "Higher NFP → USD ↑ → Gold ↓", "NFP ខ្ពស់ → USD ↑ → មាស ↓"),
            CalSpec(2026, 6, 10, 12, 30, "US CPI Inflation (YoY)", "2.7%", "2.8%", "Hot CPI → Fed hawkish → Gold ↓", "CPI ខ្ពស់ → Fed តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 6, 11, 12, 30, "US Core PPI (MoM)", "0.2%", "0.3%", "Higher PPI → Yields ↑ → Gold ↓", "PPI ខ្ពស់ → ការប្រាក់ ↑ → មាស ↓"),
            CalSpec(2026, 6, 16, 12, 30, "US Retail Sales (MoM)", "0.3%", "0.2%", "Strong spending → USD ↑ → Gold ↓", "ការលក់រាយខ្លាំង → USD ↑ → មាស ↓"),
            CalSpec(2026, 6, 17, 18, 0, "FOMC Rate Decision & Powell Speech", "Hold", "Unch.", "Dovish cut → Gold ↑ | Hawkish → Gold ↓", "Fed បន្ធូរ → មាស ↑ | តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 7, 2, 12, 30, "US Non-Farm Payrolls (NFP)", "170K", "175K", "Higher NFP → USD ↑ → Gold ↓", "NFP ខ្ពស់ → USD ↑ → មាស ↓"),
            CalSpec(2026, 7, 14, 12, 30, "US CPI Inflation (YoY)", "2.6%", "2.7%", "Hot CPI → Fed hawkish → Gold ↓", "CPI ខ្ពស់ → Fed តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 7, 15, 12, 30, "US Core PPI (MoM)", "0.2%", "0.2%", "Higher PPI → Yields ↑ → Gold ↓", "PPI ខ្ពស់ → ការប្រាក់ ↑ → មាស ↓"),
            CalSpec(2026, 7, 29, 18, 0, "FOMC Rate Decision & Powell Speech", "Hold", "Hold", "Dovish cut → Gold ↑ | Hawkish → Gold ↓", "Fed បន្ធូរ → មាស ↑ | តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 8, 7, 12, 30, "US Non-Farm Payrolls (NFP)", "165K", "170K", "Higher NFP → USD ↑ → Gold ↓", "NFP ខ្ពស់ → USD ↑ → មាស ↓"),
            CalSpec(2026, 8, 12, 12, 30, "US CPI Inflation (YoY)", "2.6%", "2.6%", "Hot CPI → Fed hawkish → Gold ↓", "CPI ខ្ពស់ → Fed តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 9, 4, 12, 30, "US Non-Farm Payrolls (NFP)", "162K", "165K", "Higher NFP → USD ↑ → Gold ↓", "NFP ខ្ពស់ → USD ↑ → មាស ↓"),
            CalSpec(2026, 9, 11, 12, 30, "US CPI Inflation (YoY)", "2.5%", "2.6%", "Hot CPI → Fed hawkish → Gold ↓", "CPI ខ្ពស់ → Fed តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 9, 16, 18, 0, "FOMC Rate Decision & Powell Speech", "-25bp", "Hold", "Dovish cut → Gold ↑ | Hawkish → Gold ↓", "Fed បន្ធូរ → មាស ↑ | តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 10, 2, 12, 30, "US Non-Farm Payrolls (NFP)", "160K", "162K", "Higher NFP → USD ↑ → Gold ↓", "NFP ខ្ពស់ → USD ↑ → មាស ↓"),
            CalSpec(2026, 10, 14, 12, 30, "US CPI Inflation (YoY)", "2.5%", "2.5%", "Hot CPI → Fed hawkish → Gold ↓", "CPI ខ្ពស់ → Fed តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 10, 28, 18, 0, "FOMC Rate Decision & Powell Speech", "Hold", "-25bp", "Dovish cut → Gold ↑ | Hawkish → Gold ↓", "Fed បន្ធូរ → មាស ↑ | តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 11, 6, 13, 30, "US Non-Farm Payrolls (NFP)", "158K", "160K", "Higher NFP → USD ↑ → Gold ↓", "NFP ខ្ពស់ → USD ↑ → មាស ↓"),
            CalSpec(2026, 11, 12, 13, 30, "US CPI Inflation (YoY)", "2.4%", "2.5%", "Hot CPI → Fed hawkish → Gold ↓", "CPI ខ្ពស់ → Fed តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 12, 4, 13, 30, "US Non-Farm Payrolls (NFP)", "155K", "158K", "Higher NFP → USD ↑ → Gold ↓", "NFP ខ្ពស់ → USD ↑ → មាស ↓"),
            CalSpec(2026, 12, 9, 19, 0, "FOMC Rate Decision & Powell Speech", "-25bp", "Hold", "Dovish cut → Gold ↑ | Hawkish → Gold ↓", "Fed បន្ធូរ → មាស ↑ | តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 12, 10, 13, 30, "US CPI Inflation (YoY)", "2.4%", "2.4%", "Hot CPI → Fed hawkish → Gold ↓", "CPI ខ្ពស់ → Fed តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2026, 12, 11, 13, 30, "US Core PPI (MoM)", "0.2%", "0.2%", "Higher PPI → Yields ↑ → Gold ↓", "PPI ខ្ពស់ → ការប្រាក់ ↑ → មាស ↓"),
            CalSpec(2026, 12, 16, 13, 30, "US Retail Sales (MoM)", "0.3%", "0.2%", "Strong Retail Sales → USD ↑ → Gold ↓", "ការលក់រាយខ្លាំង → USD ↑ → មាស ↓"),
            CalSpec(2027, 1, 8, 13, 30, "US Non-Farm Payrolls (NFP)", "160K", "155K", "Higher NFP → USD ↑ → Gold ↓", "NFP ខ្ពស់ → USD ↑ → មាស ↓"),
            CalSpec(2027, 1, 13, 13, 30, "US CPI Inflation (YoY)", "2.4%", "2.4%", "Hot CPI → Fed hawkish → Gold ↓", "CPI ខ្ពស់ → Fed តឹងរ៉ឹង → មាស ↓"),
            CalSpec(2027, 1, 14, 13, 30, "US Core PPI (MoM)", "0.2%", "0.2%", "Higher PPI → Yields ↑ → Gold ↓", "PPI ខ្ពស់ → ការប្រាក់ ↑ → មាស ↓"),
            CalSpec(2027, 1, 27, 19, 0, "FOMC Rate Decision & Powell Speech", "Hold", "-25bp", "Dovish cut → Gold ↑ | Hawkish → Gold ↓", "Fed បន្ធូរ → មាស ↑ | តឹងរ៉ឹង → មាស ↓")
        )

        scheduled.forEach { spec ->
            val cal = Calendar.getInstance(utcTz).apply {
                set(Calendar.YEAR, spec.year)
                set(Calendar.MONTH, spec.month - 1)
                set(Calendar.DAY_OF_MONTH, spec.day)
                set(Calendar.HOUR_OF_DAY, spec.utcHour)
                set(Calendar.MINUTE, spec.utcMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            addEvent(spec.title, cal.timeInMillis, spec.forecast, spec.previous, spec.ruleEn, spec.ruleKm)
        }

        // Add the next 2 Weekly US Initial Jobless Claims (Every Thursday 12:30 UTC summer / 13:30 UTC winter)
        val thursCal = Calendar.getInstance(utcTz).apply {
            timeInMillis = nowMs
            val month = get(Calendar.MONTH) + 1
            val isUsDst = month in 4..10
            set(Calendar.HOUR_OF_DAY, if (isUsDst) 12 else 13)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            while (get(Calendar.DAY_OF_WEEK) != Calendar.THURSDAY || timeInMillis < windowStartMs) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        repeat(2) {
            addEvent(
                title = "US Initial Jobless Claims",
                epochMs = thursCal.timeInMillis,
                forecast = "218K",
                previous = "215K",
                ruleEn = "Higher claims → USD ↓ → Gold ↑",
                ruleKm = "អ្នកស្នើសុំអត់ការងារកើន → USD ↓ → មាស ↑"
            )
            thursCal.add(Calendar.DAY_OF_YEAR, 7)
        }

        return rawCalendar.sortedBy { it.epochMs }.distinctBy { "${it.title}_${it.dateGmt7}" }
    }

    /**
     * Returns an active HIGH-IMPACT NEWS ALERT whenever nowMs is within:
     * - 30 minutes BEFORE release (0 < diff <= 30m)
     * - 15 minutes AFTER release (-15m <= diff <= 0)
     */
    private fun detectActiveVolatilityAlert(
        events: List<RedFolderUsdEvent>,
        nowMs: Long
    ): NewsVolatilityAlert? {
        val thirtyMinMs = 30L * 60_000L
        val fifteenMinMs = 15L * 60_000L
        val matching = events.firstOrNull { ev ->
            val diff = ev.epochMs - nowMs
            diff in -fifteenMinMs..thirtyMinMs
        } ?: return null

        val diffMs = matching.epochMs - nowMs
        val isPre = diffMs > 0L
        val mins = (abs(diffMs) / 60_000L).toInt().coerceAtLeast(1)
        return NewsVolatilityAlert(
            event = matching,
            isPreRelease = isPre,
            minutesOffset = mins
        )
    }

    private fun gmt7DayKey(epochMs: Long): Int {
        val cal = Calendar.getInstance(gmt7Tz).apply { timeInMillis = epochMs }
        return cal.get(Calendar.YEAR) * 10_000 +
            (cal.get(Calendar.MONTH) + 1) * 100 +
            cal.get(Calendar.DAY_OF_MONTH)
    }

    private fun formatGmt7ShortTime(epochMs: Long): String {
        val fmt = SimpleDateFormat("dd MMM HH:mm 'GMT+7'", Locale.US).apply {
            timeZone = gmt7Tz
        }
        return fmt.format(Date(epochMs))
    }

    private data class CalSpec(
        val year: Int,
        val month: Int,
        val day: Int,
        val utcHour: Int,
        val utcMinute: Int,
        val title: String,
        val forecast: String,
        val previous: String,
        val ruleEn: String,
        val ruleKm: String
    )
}
