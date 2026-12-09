package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MarketSnapshot
import com.example.model.OhlcCandle
import com.example.model.Timeframe
import com.example.model.TradingSessionInfo
import com.example.model.TradingSymbol
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

import android.annotation.SuppressLint
import android.os.Build
import android.util.Log
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder

private enum class ChartStyleMode {
    TRADINGVIEW_LIVE,
    CANDLES,
    AREA
}

// Authentic TradingView Mobile visual palette
private val TvBullishGreen = Color(0xFF089981)
private val TvBearishRed = Color(0xFFF23645)
private val TvDarkGrid = Color(0xFF1E293B)
private val TvLightGrid = Color(0xFFE2E8F0)
private val TvEma20Gold = Color(0xFFF5C451)
private val TvEma50Cyan = Color(0xFF22D3EE)
private val TvBbLine = Color(0xFF38BDF8)

private const val MIN_VISIBLE_CANDLES = 15
private const val DEFAULT_VISIBLE_CANDLES = 56
private const val MAX_VISIBLE_CANDLES = 250
private val PRICE_AXIS_WIDTH = 68.dp
private val HUD_TOP_PADDING = 48.dp
private val TIME_AXIS_HEIGHT = 20.dp

/**
 * 100% Native 60fps TradingView Mobile-Grade Institutional Chart.
 * Features live 1.5s–2s active candle mutation & rollover, kinetic 1-finger pan inertia,
 * 2-finger pinch-to-zoom (15–250 candles), manual vertical price-scale drag, long-press
 * magnet crosshair with Y-axis price pill & X-axis GMT+7 timestamp pill, eye-toggle
 * EMA20/EMA50/BB indicators, live price tag with tick flash, and live candle countdown timer.
 */
@Composable
fun TradingViewChartPanel(
    copy: TerminalCopy,
    chartSymbol: TradingSymbol,
    timeframe: Timeframe,
    marketSnapshot: MarketSnapshot?,
    isDarkTheme: Boolean,
    isVisible: Boolean,
    chartHeight: Dp,
    onSelectChartSymbol: (TradingSymbol) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onToggleVisibility: () -> Unit,
    onPopOutTradingView: (TradingSymbol) -> Unit,
    priceTickDirection: Int = 0,
    lastTickEpochMs: Long = 0L,
    isLiveFxActive: Boolean = false,
    sessionFlow: StateFlow<TradingSessionInfo>? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    var chartStyle by remember { mutableStateOf(ChartStyleMode.CANDLES) }
    var tvWidgetFailed by remember(chartSymbol, timeframe, isDarkTheme) { mutableStateOf(false) }
    var isExpandedHeight by remember { mutableStateOf(false) }

    val animatedHeight by animateDpAsState(
        targetValue = if (isExpandedHeight) chartHeight + 145.dp else chartHeight,
        animationSpec = tween(durationMillis = 220),
        label = "chart_height_anim"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tradingview_chart_panel"),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Header Row: Title + Hide/Show Toggle + External TradingView Pop-out
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CandlestickChart,
                        contentDescription = null,
                        tint = colors.goldText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = copy.liveChartTitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onToggleVisibility,
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("toggle_chart_visibility_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.inputBg,
                            contentColor = colors.textSecondary
                        ),
                        contentPadding = PaddingValues(horizontal = 9.dp)
                    ) {
                        Icon(
                            imageVector = if (isVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isVisible) copy.hideChart else copy.showChart,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = { onPopOutTradingView(chartSymbol) },
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("tradingview_popout_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.goldContainer,
                            contentColor = colors.goldText
                        ),
                        contentPadding = PaddingValues(horizontal = 9.dp)
                    ) {
                        Text(
                            text = copy.tradingViewPopOut,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open TradingView",
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            // Row 2: Quick Symbol Pills + Native Chart Style Switch (Candles / Area)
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
                    TradingSymbol.chartQuickPills.forEach { sym ->
                        val selected = sym == chartSymbol
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) colors.gold else colors.inputBg)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.gold else colors.border,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable { onSelectChartSymbol(sym) }
                                .padding(horizontal = 10.dp)
                                .testTag("chart_pill_${sym.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = sym.shortPill,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) OnBullionGold else colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.inputBg)
                        .border(1.dp, colors.border, RoundedCornerShape(9.dp))
                        .padding(2.dp)
                ) {
                    listOf(
                        ChartStyleMode.CANDLES to "Pro",
                        ChartStyleMode.TRADINGVIEW_LIVE to "TV Live",
                        ChartStyleMode.AREA to "Area"
                    ).forEach { (style, label) ->
                        val selected = chartStyle == style
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (selected) TvBullishGreen.copy(alpha = 0.20f) else Color.Transparent)
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) TvBullishGreen else Color.Transparent,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable {
                                    chartStyle = style
                                    if (style == ChartStyleMode.TRADINGVIEW_LIVE) {
                                        tvWidgetFailed = false
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("chart_style_${label.lowercase().replace(" ", "_")}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) TvBullishGreen else colors.textMuted
                            )
                        }
                    }
                }
            }

            // Row 3: Official TradingView-Style Clickable Timeframe Strip + Next High-Impact Macro Countdown Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chart_timeframe_strip"),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Timeframe.entries.forEach { tf ->
                        val active = tf == timeframe
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) colors.goldContainer else colors.inputBg)
                                .then(
                                    if (active) {
                                        Modifier.shimmerGoldBorder(
                                            shape = RoundedCornerShape(8.dp),
                                            enabled = isLiveFxActive,
                                            borderWidth = 1.4.dp
                                        )
                                    } else {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = colors.border,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    }
                                )
                                .clickable { onSelectTimeframe(tf) }
                                .padding(horizontal = 10.dp)
                                .testTag("chart_tf_${tf.code.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tf.code,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = if (active) colors.goldText else colors.textSecondary
                            )
                        }
                    }
                }
                if (sessionFlow != null) {
                    MacroEventCountdownPill(sessionFlow = sessionFlow)
                }
            }

            // Row 3B: Live Chart Symbol Header + Automatic Market Regime Pill + 0.5x ATR SL Buffer
            if (marketSnapshot != null) {
                val activeInd = marketSnapshot.indicatorsFor(timeframe)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${chartSymbol.displayName} · ${timeframe.code}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = colors.goldText
                    )
                    VolatilityRegimePill(
                        regime = marketSnapshot.volatilityRegimeFor(timeframe),
                        isKhmer = copy.analystCredit.contains("អ្នកវិភាគ")
                    )
                    if (activeInd != null && activeInd.atrBufferHalf > 0.0) {
                        Surface(
                            color = colors.inputBg,
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Text(
                                text = "0.5×ATR ±${chartSymbol.formatRawNumber(activeInd.atrBufferHalf)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.2.sp,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Live 60fps TradingView Mobile Pro Native Viewport
            AnimatedVisibility(
                visible = isVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val candles = remember(marketSnapshot, timeframe) {
                    val exact = marketSnapshot?.candlesFor(timeframe).orEmpty()
                    if (exact.isNotEmpty()) {
                        exact
                    } else {
                        marketSnapshot?.candlesByTimeframe?.values?.firstOrNull { it.isNotEmpty() }.orEmpty()
                    }
                }
                var isTvCanvasReady by remember(chartSymbol, timeframe, isDarkTheme, chartStyle) {
                    mutableStateOf(false)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(animatedHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDarkTheme) Color(0xFF0A0F1A) else Color(0xFFFBFCFE))
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                ) {
                    val showTvWebView = chartStyle == ChartStyleMode.TRADINGVIEW_LIVE && !tvWidgetFailed
                    val fallbackStyle = if (chartStyle == ChartStyleMode.AREA) {
                        ChartStyleMode.AREA
                    } else {
                        ChartStyleMode.CANDLES
                    }

                    // Mount TradingView WebView first at full opacity (MATCH_PARENT) so Chromium
                    // always rasterizes its canvas; keep the instant 60fps native live chart on top
                    // until TradingView confirms a painted canvas, or permanently on fallback.
                    if (showTvWebView) {
                        OfficialTradingViewWebView(
                            tvSymbol = chartSymbol.tvEmbedSymbol,
                            tvInterval = timeframe.tvInterval,
                            isDarkTheme = isDarkTheme,
                            isCanvasReady = isTvCanvasReady,
                            isExpandedHeight = isExpandedHeight,
                            onCanvasReady = { isTvCanvasReady = true },
                            onToggleExpandHeight = { isExpandedHeight = !isExpandedHeight },
                            onLoadFailed = {
                                isTvCanvasReady = false
                                tvWidgetFailed = true
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (!showTvWebView || !isTvCanvasReady) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(if (isDarkTheme) Color(0xFF0A0F1A) else Color(0xFFFBFCFE))
                        ) {
                            TradingViewMobileProCanvas(
                                symbol = chartSymbol,
                                timeframe = timeframe,
                                candles = candles,
                                livePrice = marketSnapshot?.currentPrice,
                                isDarkTheme = isDarkTheme,
                                chartStyle = fallbackStyle,
                                priceTickDirection = priceTickDirection,
                                lastTickEpochMs = lastTickEpochMs,
                                isExpandedHeight = isExpandedHeight,
                                onToggleExpandHeight = { isExpandedHeight = !isExpandedHeight },
                                modifier = Modifier.fillMaxSize()
                            )

                            if (showTvWebView) {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 8.dp),
                                    color = colors.card.copy(alpha = 0.90f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(11.dp),
                                            strokeWidth = 1.6.dp,
                                            color = colors.goldText
                                        )
                                        Text(
                                            text = "TV Live…",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.goldText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun OfficialTradingViewWebView(
    tvSymbol: String,
    tvInterval: String,
    isDarkTheme: Boolean,
    isCanvasReady: Boolean,
    isExpandedHeight: Boolean,
    onCanvasReady: () -> Unit,
    onToggleExpandHeight: () -> Unit,
    onLoadFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val safeSymbol = remember(tvSymbol) { tvSymbol.replace("'", "").replace("\"", "").trim() }
    val safeInterval = remember(tvInterval) { tvInterval.replace("'", "").replace("\"", "").trim() }
    val embedUrl = remember(safeSymbol, safeInterval, isDarkTheme) {
        val encodedSymbol = URLEncoder.encode(safeSymbol, "UTF-8")
        val encodedInterval = URLEncoder.encode(safeInterval, "UTF-8")
        val themeName = if (isDarkTheme) "dark" else "light"
        val bgNoHash = if (isDarkTheme) "0A0F1A" else "FBFCFE"
        "https://s.tradingview.com/widgetembed/?" +
            "frameElementId=tv_xaut_live" +
            "&symbol=$encodedSymbol" +
            "&interval=$encodedInterval" +
            "&hidesidetoolbar=1" +
            "&symboledit=0" +
            "&saveimage=0" +
            "&toolbarbg=$bgNoHash" +
            "&studies=%5B%5D" +
            "&theme=$themeName" +
            "&style=1" +
            "&timezone=Asia%2FPhnom_Penh" +
            "&withdateranges=1" +
            "&hide_top_toolbar=0" +
            "&hide_legend=0" +
            "&locale=en"
    }

    // Active DOM canvas watchdog: reveal TradingView WebView ONLY once it has painted a real
    // chart canvas (> 60x60px); if TradingView fails to paint within 7.5s, fall back cleanly to
    // the already-rendered 60fps native live candlestick chart so the viewport is never blank.
    LaunchedEffect(embedUrl, webViewRef) {
        val view = webViewRef ?: return@LaunchedEffect
        var readyConfirmed = false
        repeat(16) {
            delay(450L)
            if (readyConfirmed) return@LaunchedEffect
            view.evaluateJavascript(
                "(function(){try{var cs=document.querySelectorAll('canvas');" +
                    "for(var i=0;i<cs.length;i++){if(cs[i].width>60&&cs[i].height>60)return 'READY';}" +
                    "return 'WAIT';}catch(e){return 'WAIT';}})();"
            ) { result ->
                if (!readyConfirmed && result?.contains("READY") == true) {
                    readyConfirmed = true
                    onCanvasReady()
                }
            }
        }
        if (!readyConfirmed) {
            onLoadFailed()
        }
    }

    Box(modifier = modifier.testTag("tradingview_live_webview")) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    // Explicit MATCH_PARENT prevents 0px height collapse inside Compose AndroidView.
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(
                        if (isDarkTheme) 0xFF0A0F1A.toInt()
                        else 0xFFFBFCFE.toInt()
                    )
                    val wv = this
                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(wv, true)
                    }
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        loadsImagesAutomatically = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        cacheMode = WebSettings.LOAD_DEFAULT
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        javaScriptCanOpenWindowsAutomatically = false
                    }
                    // Prevent parent LazyColumn from stealing chart pan/zoom touches
                    setOnTouchListener { v, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                detail?.didCrash()
                            } else {
                                null
                            }
                            Log.d(
                                "TradingViewChart",
                                "WebView renderer process gone (didCrash=$didCrash); switching to native Pro chart."
                            )
                            if (webViewRef === view) {
                                webViewRef = null
                            }
                            runCatching {
                                (view?.parent as? ViewGroup)?.removeView(view)
                                view?.destroy()
                            }
                            onLoadFailed()
                            return true
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            if (request?.isForMainFrame == true) {
                                onLoadFailed()
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            super.onReceivedHttpError(view, request, errorResponse)
                            if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                                onLoadFailed()
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val host = request?.url?.host.orEmpty()
                            return !(host.endsWith("tradingview.com") || host.endsWith("tradingview-widget.com"))
                        }
                    }
                    tag = ""
                    webViewRef = this
                }
            },
            update = { webView ->
                webViewRef = webView
                if (webView.tag != embedUrl) {
                    webView.tag = embedUrl
                    webView.setBackgroundColor(
                        if (isDarkTheme) 0xFF0A0F1A.toInt()
                        else 0xFFFBFCFE.toInt()
                    )
                    webView.loadUrl(embedUrl)
                }
            },
            onRelease = { webView ->
                val stillAlive = webViewRef === webView
                if (stillAlive) {
                    webViewRef = null
                }
                runCatching {
                    webView.stopLoading()
                    if (stillAlive) {
                        webView.destroy()
                    }
                }
            }
        )

        if (isCanvasReady) {
            // Expand / Collapse Chart Height Floating Button
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleExpandHeight)
                    .testTag("tv_chart_expand_button"),
                color = colors.card.copy(alpha = 0.86f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, colors.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isExpandedHeight) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                        contentDescription = if (isExpandedHeight) "Collapse chart" else "Expand chart",
                        tint = colors.goldText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private data class ChartComputedGeometry(
    val visibleCandles: List<OhlcCandle>,
    val minLow: Double,
    val maxHigh: Double,
    val priceRange: Double,
    val lastClose: Double,
    val ema20: List<Double>,
    val ema50: List<Double>,
    val bbUpper: List<Double>,
    val bbLower: List<Double>,
    val firstTs: String,
    val midTs: String,
    val lastTs: String,
    val isShowingLiveEdge: Boolean
)

@Composable
private fun TradingViewMobileProCanvas(
    symbol: TradingSymbol,
    timeframe: Timeframe,
    candles: List<OhlcCandle>,
    livePrice: Double?,
    isDarkTheme: Boolean,
    chartStyle: ChartStyleMode,
    priceTickDirection: Int,
    lastTickEpochMs: Long,
    isExpandedHeight: Boolean,
    onToggleExpandHeight: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val selectedIndexState = remember(symbol, timeframe) { mutableIntStateOf(-1) }
    var crosshairMode by remember(symbol, timeframe) { mutableStateOf(false) }

    // Eye-toggleable indicators (EMA 20 gold, EMA 50 cyan, Bollinger Bands)
    var showEma20 by remember { mutableStateOf(true) }
    var showEma50 by remember { mutableStateOf(true) }
    var showBollinger by remember { mutableStateOf(true) }

    // Interactive zoom (15..250 candles), kinetic pan offset, & manual Y-axis scale factor
    var visibleCountFloat by remember(symbol, timeframe) {
        mutableFloatStateOf(DEFAULT_VISIBLE_CANDLES.toFloat())
    }
    val panOffsetAnim = remember(symbol, timeframe) { Animatable(0f) }
    var verticalScaleFactor by remember(symbol, timeframe) { mutableFloatStateOf(1.0f) }

    // Live 1-second candle countdown timer state
    var nowClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timeframe) {
        while (isActive) {
            nowClockMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    // Subtle green/red tick flash animation whenever live price ticks up or down
    val tickFlashAlpha = remember { Animatable(0f) }
    LaunchedEffect(lastTickEpochMs) {
        if (lastTickEpochMs > 0L && priceTickDirection != 0) {
            tickFlashAlpha.snapTo(0.85f)
            tickFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 520))
        }
    }

    // Pre-compute full indicator series & live rightmost candle mutation once per tick
    val fullSeries = remember(candles, livePrice) {
        if (candles.isEmpty()) return@remember null
        val updatedCandles = if (livePrice != null && livePrice > 0.0) {
            val last = candles.last()
            val updatedLast = last.copy(
                close = livePrice,
                high = max(last.high, livePrice),
                low = min(last.low, livePrice)
            )
            candles.dropLast(1) + updatedLast
        } else {
            candles
        }
        val closes = DoubleArray(updatedCandles.size) { updatedCandles[it].close }
        val ema20All = computeEmaSeriesAll(closes, 20)
        val ema50All = computeEmaSeriesAll(closes, 50)
        val (bbUpperAll, bbLowerAll) = computeBollingerSeriesAll(closes, 20, 2.0)
        QuadSeries(updatedCandles, ema20All, ema50All, bbUpperAll, bbLowerAll)
    }

    if (fullSeries == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    color = colors.gold,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = "Syncing ${symbol.displayName} ${timeframe.tvShortLabel} live candles…",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
        return
    }

    val totalCount = fullSeries.candles.size
    val maxAllowedVisible = min(MAX_VISIBLE_CANDLES, totalCount).coerceAtLeast(1)
    val minAllowedVisible = min(MIN_VISIBLE_CANDLES, maxAllowedVisible)
    val clampedVisibleCount = visibleCountFloat.roundToInt().coerceIn(minAllowedVisible, maxAllowedVisible)
    val maxPan = (totalCount - clampedVisibleCount).coerceAtLeast(0)
    val clampedPan = panOffsetAnim.value.roundToInt().coerceIn(0, maxPan)

    val geometry = remember(fullSeries, clampedVisibleCount, clampedPan, livePrice, verticalScaleFactor) {
        val endExclusive = (totalCount - clampedPan).coerceIn(1, totalCount)
        val startIndex = (endExclusive - clampedVisibleCount).coerceAtLeast(0)
        val visible = fullSeries.candles.subList(startIndex, endExclusive)
        val ema20 = fullSeries.ema20.subList(startIndex, endExclusive)
        val ema50 = fullSeries.ema50.subList(startIndex, endExclusive)
        val bbUpper = fullSeries.bbUpper.subList(startIndex, endExclusive)
        val bbLower = fullSeries.bbLower.subList(startIndex, endExclusive)

        val rawMinLow = visible.minOf { it.low }
        val rawMaxHigh = visible.maxOf { it.high }
        val rawRange = (rawMaxHigh - rawMinLow).coerceAtLeast(1e-6)
        val midPrice = (rawMaxHigh + rawMinLow) / 2.0
        // Manual vertical price-scale drag stretches/compresses around the viewport midpoint
        val scaledHalfRange = (rawRange / 2.0) / verticalScaleFactor.toDouble().coerceIn(0.45, 2.6)
        val minLow = midPrice - scaledHalfRange
        val maxHigh = midPrice + scaledHalfRange
        val priceRange = (maxHigh - minLow).coerceAtLeast(1e-6)
        val lastClose = livePrice ?: fullSeries.candles.last().close

        val fmt = SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Phnom_Penh")
        }
        ChartComputedGeometry(
            visibleCandles = visible,
            minLow = minLow,
            maxHigh = maxHigh,
            priceRange = priceRange,
            lastClose = lastClose,
            ema20 = ema20,
            ema50 = ema50,
            bbUpper = bbUpper,
            bbLower = bbLower,
            firstTs = fmt.format(Date(visible.first().openTimeMs)),
            midTs = fmt.format(Date(visible[visible.size / 2].openTimeMs)),
            lastTs = fmt.format(Date(visible.last().openTimeMs)),
            isShowingLiveEdge = clampedPan == 0
        )
    }

    val activeCandle = geometry.visibleCandles.last()
    val isLiveCandleBull = activeCandle.close >= activeCandle.open
    val liveTagColor = if (isLiveCandleBull) TvBullishGreen else TvBearishRed
    val tickFlashColor = when {
        priceTickDirection > 0 -> TvBullishGreen
        priceTickDirection < 0 -> TvBearishRed
        else -> liveTagColor
    }

    // Live candle remaining countdown (e.g. "04:18" for 15m, "00:42" for 1m, "01:12:45" for 4H)
    val countdownLabel = remember(nowClockMs, timeframe) {
        val elapsedInBucket = nowClockMs % timeframe.durationMs
        val remainingSec = ((timeframe.durationMs - elapsedInBucket) / 1000L).coerceAtLeast(0L)
        val hrs = remainingSec / 3600L
        val mins = (remainingSec % 3600L) / 60L
        val secs = remainingSec % 60L
        if (hrs > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "tv_live_pulse")
    val livePulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "tv_live_dot_alpha"
    )
    val livePulseRadius by pulseTransition.animateFloat(
        initialValue = 4.5f,
        targetValue = 9.5f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "tv_live_ring_radius"
    )

    val resetToAutoFit: () -> Unit = {
        visibleCountFloat = DEFAULT_VISIBLE_CANDLES.toFloat()
        verticalScaleFactor = 1.0f
        selectedIndexState.intValue = -1
        scope.launch {
            panOffsetAnim.animateTo(0f, animationSpec = tween(220))
        }
    }

    val isModifiedViewport = clampedPan > 0 ||
        abs(visibleCountFloat - DEFAULT_VISIBLE_CANDLES) > 4f ||
        abs(verticalScaleFactor - 1.0f) > 0.04f

    BoxWithConstraints(modifier = modifier.padding(start = 8.dp, top = 6.dp, bottom = 4.dp, end = 4.dp)) {
        val totalW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val totalH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val hudTopPx = with(density) { HUD_TOP_PADDING.toPx() }
        val timeBottomPx = with(density) { TIME_AXIS_HEIGHT.toPx() }
        val priceAxisPx = with(density) { PRICE_AXIS_WIDTH.toPx() }
        val chartW = (totalW - priceAxisPx).coerceAtLeast(1f)
        val chartH = (totalH - hudTopPx - timeBottomPx).coerceAtLeast(1f)
        val padTop = chartH * 0.05f
        val padBottom = chartH * 0.05f
        val usableH = (chartH - padTop - padBottom).coerceAtLeast(1f)

        fun priceToChartY(p: Double): Float {
            val norm = ((p - geometry.minLow) / geometry.priceRange).toFloat().coerceIn(0f, 1f)
            return padTop + usableH * (1f - norm)
        }

        val yLiveInChart = priceToChartY(geometry.lastClose)
        val yLiveAbsolute = (hudTopPx + yLiveInChart).coerceIn(hudTopPx + 14f, totalH - timeBottomPx - 28f)

        // 1. Floating Top-Left TradingView OHLC + Change% + Eye-Toggle EMA20/EMA50/BB Legend
        TradingViewFloatingLegend(
            symbol = symbol,
            timeframe = timeframe,
            geometry = geometry,
            selectedIndexState = selectedIndexState,
            livePulseAlpha = livePulseAlpha,
            showEma20 = showEma20,
            showEma50 = showEma50,
            showBollinger = showBollinger,
            onToggleEma20 = { showEma20 = !showEma20 },
            onToggleEma50 = { showEma50 = !showEma50 },
            onToggleBollinger = { showBollinger = !showBollinger },
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = PRICE_AXIS_WIDTH + 4.dp)
                .align(Alignment.TopStart)
        )

        // 2. Right-Hand Interactive Price Scale (Drag vertically to stretch/compress candle height!)
        Box(
            modifier = Modifier
                .width(PRICE_AXIS_WIDTH)
                .fillMaxHeight()
                .align(Alignment.CenterEnd)
                .padding(top = HUD_TOP_PADDING, bottom = TIME_AXIS_HEIGHT)
                .pointerInput(symbol, timeframe) {
                    detectVerticalDragGestures { _, dragAmount ->
                        // Dragging up stretches candles taller; dragging down compresses
                        val delta = -dragAmount / 240f
                        verticalScaleFactor = (verticalScaleFactor * (1f + delta)).coerceIn(0.45f, 2.6f)
                    }
                }
                .pointerInput(symbol, timeframe) {
                    detectTapGestures(onDoubleTap = { verticalScaleFactor = 1.0f })
                }
                .testTag("chart_price_scale_axis")
        ) {
            // Subtle vertical divider separating candles from price scale
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .align(Alignment.CenterStart)
                    .background(if (isDarkTheme) TvDarkGrid else TvLightGrid)
            )

            // 5 crisp price level ticks
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 5.dp, end = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(symbol.formatRawNumber(geometry.maxHigh), fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = colors.textMuted)
                Text(symbol.formatRawNumber(geometry.maxHigh - geometry.priceRange * 0.25), fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = colors.textMuted)
                Text(symbol.formatRawNumber((geometry.maxHigh + geometry.minLow) / 2.0), fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = colors.textMuted)
                Text(symbol.formatRawNumber(geometry.minLow + geometry.priceRange * 0.25), fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = colors.textMuted)
                Text(symbol.formatRawNumber(geometry.minLow), fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = colors.textMuted)
            }
        }

        // 3. Right-Edge Dynamic Live Price Tag + Live Candle Countdown Timer (Positioned at exact yLive!)
        Column(
            modifier = Modifier
                .width(PRICE_AXIS_WIDTH)
                .align(Alignment.TopEnd)
                .offset {
                    IntOffset(
                        x = 0,
                        y = (yLiveAbsolute - with(density) { 10.dp.toPx() }).roundToInt()
                    )
                }
                .padding(start = 2.dp)
                .testTag("chart_live_price_tag"),
            horizontalAlignment = Alignment.End
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(liveTagColor)
                    .background(tickFlashColor.copy(alpha = tickFlashAlpha.value * 0.55f))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = symbol.formatRawNumber(geometry.lastClose),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = Color.White,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 1.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(liveTagColor.copy(alpha = 0.22f))
                    .border(0.6.dp, liveTagColor.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = countdownLabel,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.5.sp,
                    color = liveTagColor,
                    maxLines = 1
                )
            }
        }

        // 4. Bottom GMT+7 Time Axis
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(TIME_AXIS_HEIGHT)
                .align(Alignment.BottomStart)
                .padding(end = PRICE_AXIS_WIDTH + 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${geometry.firstTs} GMT+7", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = colors.textMuted)
            Text(geometry.midTs, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = colors.textMuted)
            Text("${geometry.lastTs} GMT+7", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = colors.textMuted)
        }

        val chartAreaModifier = Modifier
            .fillMaxSize()
            .padding(top = HUD_TOP_PADDING, end = PRICE_AXIS_WIDTH, bottom = TIME_AXIS_HEIGHT)

        // 5. LAYER 1: Cached GPU Candlestick / Area + Dashed Grid + Indicator Draw Layer
        Box(
            modifier = chartAreaModifier.drawWithCache {
                val w = size.width
                val h = size.height
                val pTop = h * 0.05f
                val pBot = h * 0.05f
                val uH = (h - pTop - pBot).coerceAtLeast(1f)
                val count = geometry.visibleCandles.size
                val slotW = if (count > 0) w / count.toFloat() else 1f
                // Dynamic TradingView-style candle width & wick thickness scaling across 15..250 bars
                val bodyW = (slotW * 0.68f).coerceIn(1.8f, 22f)
                val wickW = (slotW * 0.14f).coerceIn(1.1f, 2.5f)

                fun priceToY(p: Double): Float {
                    val norm = ((p - geometry.minLow) / geometry.priceRange).toFloat().coerceIn(0f, 1f)
                    return pTop + uH * (1f - norm)
                }

                val upperPath = Path()
                val lowerPath = Path()
                val hasBb = showBollinger && geometry.bbUpper.size == count && geometry.bbLower.size == count
                if (hasBb && w > 0f && h > 0f) {
                    for (idx in 0 until count) {
                        val x = slotW * idx + slotW * 0.5f
                        val yU = priceToY(geometry.bbUpper[idx])
                        val yL = priceToY(geometry.bbLower[idx])
                        if (idx == 0) {
                            upperPath.moveTo(x, yU)
                            lowerPath.moveTo(x, yL)
                        } else {
                            upperPath.lineTo(x, yU)
                            lowerPath.lineTo(x, yL)
                        }
                    }
                }

                val path20 = Path()
                val hasEma20 = showEma20 && geometry.ema20.size == count
                if (hasEma20 && w > 0f && h > 0f) {
                    for (idx in 0 until count) {
                        val x = slotW * idx + slotW * 0.5f
                        val y = priceToY(geometry.ema20[idx])
                        if (idx == 0) path20.moveTo(x, y) else path20.lineTo(x, y)
                    }
                }

                val path50 = Path()
                val hasEma50 = showEma50 && geometry.ema50.size == count
                if (hasEma50 && w > 0f && h > 0f) {
                    for (idx in 0 until count) {
                        val x = slotW * idx + slotW * 0.5f
                        val y = priceToY(geometry.ema50[idx])
                        if (idx == 0) path50.moveTo(x, y) else path50.lineTo(x, y)
                    }
                }

                val areaLinePath = Path()
                val areaFillPath = Path()
                val isAreaMode = chartStyle == ChartStyleMode.AREA
                if (isAreaMode && count > 0 && w > 0f && h > 0f) {
                    val candlesList = geometry.visibleCandles
                    var firstX = 0f
                    var lastX = 0f
                    for (idx in 0 until count) {
                        val x = slotW * idx + slotW * 0.5f
                        val y = priceToY(candlesList[idx].close)
                        if (idx == 0) {
                            firstX = x
                            areaLinePath.moveTo(x, y)
                            areaFillPath.moveTo(x, h - pBot)
                            areaFillPath.lineTo(x, y)
                        } else {
                            areaLinePath.lineTo(x, y)
                            areaFillPath.lineTo(x, y)
                        }
                        lastX = x
                    }
                    areaFillPath.lineTo(lastX, h - pBot)
                    areaFillPath.lineTo(firstX, h - pBot)
                    areaFillPath.close()
                }

                val gridColor = if (isDarkTheme) TvDarkGrid else TvLightGrid
                val gridDash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                val bbColor = TvBbLine.copy(alpha = 0.42f)
                val bbStroke = Stroke(width = 1.2f)
                val ema20Stroke = Stroke(width = 2.0f)
                val ema50Stroke = Stroke(width = 1.8f)
                val areaStroke = Stroke(width = 2.5f, cap = StrokeCap.Round)
                val areaBrush = Brush.verticalGradient(
                    colors = listOf(
                        liveTagColor.copy(alpha = 0.30f),
                        liveTagColor.copy(alpha = 0.02f)
                    ),
                    startY = pTop,
                    endY = h - pBot
                )
                val liveDash = PathEffect.dashPathEffect(floatArrayOf(9f, 6f), 0f)
                val yLive = priceToY(geometry.lastClose)
                val lastCandleX = if (count > 0) slotW * (count - 1) + slotW * 0.5f else w

                onDrawBehind {
                    if (w <= 0f || h <= 0f) return@onDrawBehind

                    // Crisp TradingView dashed horizontal & vertical gridlines
                    for (step in 0..4) {
                        val y = pTop + uH * (step / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f,
                            pathEffect = gridDash
                        )
                    }
                    for (vStep in 1..3) {
                        val x = w * (vStep / 4f)
                        drawLine(
                            color = gridColor.copy(alpha = 0.7f),
                            start = Offset(x, pTop),
                            end = Offset(x, h - pBot),
                            strokeWidth = 1f,
                            pathEffect = gridDash
                        )
                    }

                    if (hasBb) {
                        drawPath(path = upperPath, color = bbColor, style = bbStroke)
                        drawPath(path = lowerPath, color = bbColor, style = bbStroke)
                    }

                    if (isAreaMode) {
                        drawPath(path = areaFillPath, brush = areaBrush)
                        drawPath(path = areaLinePath, color = liveTagColor, style = areaStroke)
                    } else {
                        val candlesList = geometry.visibleCandles
                        for (idx in 0 until count) {
                            val candle = candlesList[idx]
                            val centerX = slotW * idx + slotW * 0.5f
                            val candleColor = if (candle.close >= candle.open) TvBullishGreen else TvBearishRed

                            val yHigh = priceToY(candle.high)
                            val yLow = priceToY(candle.low)
                            val yOpen = priceToY(candle.open)
                            val yClose = priceToY(candle.close)

                            drawLine(
                                color = candleColor,
                                start = Offset(centerX, yHigh),
                                end = Offset(centerX, yLow),
                                strokeWidth = wickW,
                                cap = StrokeCap.Round
                            )

                            val bodyTop = min(yOpen, yClose)
                            val bodyH = max(abs(yClose - yOpen), 1.8f)
                            drawRect(
                                color = candleColor,
                                topLeft = Offset(centerX - bodyW / 2f, bodyTop),
                                size = Size(bodyW, bodyH)
                            )
                        }
                    }

                    if (hasEma20) {
                        drawPath(path = path20, color = TvEma20Gold, style = ema20Stroke)
                    }
                    if (hasEma50) {
                        drawPath(path = path50, color = TvEma50Cyan, style = ema50Stroke)
                    }

                    // Dashed horizontal live price line synced directly to right-edge Live Price Tag
                    drawLine(
                        color = liveTagColor.copy(alpha = 0.85f),
                        start = Offset(0f, yLive),
                        end = Offset(w, yLive),
                        strokeWidth = 1.4f,
                        pathEffect = liveDash
                    )

                    // Subtle flash highlight & pulsing live dot on active rightmost candle tip
                    if (geometry.isShowingLiveEdge) {
                        if (tickFlashAlpha.value > 0.01f) {
                            drawCircle(
                                color = tickFlashColor.copy(alpha = tickFlashAlpha.value * 0.45f),
                                radius = 14f,
                                center = Offset(lastCandleX, yLive)
                            )
                        }
                        drawCircle(
                            color = liveTagColor.copy(alpha = livePulseAlpha * 0.35f),
                            radius = livePulseRadius,
                            center = Offset(lastCandleX, yLive)
                        )
                        drawCircle(
                            color = liveTagColor,
                            radius = 3.8f,
                            center = Offset(lastCandleX, yLive)
                        )
                    }
                }
            }
        )

        // 6. LAYER 2: Interactive Kinetic Pan, 2-Finger Pinch-to-Zoom, Long-Press Magnet Crosshair & Double-Tap Reset
        val crossDash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f) }
        val crossLineColor = colors.textPrimary.copy(alpha = 0.72f)
        val crossDotColor = TvEma20Gold

        Canvas(
            modifier = chartAreaModifier
                .pointerInput(symbol, timeframe, geometry.visibleCandles.size) {
                    detectTapGestures(
                        onTap = { offset ->
                            val count = geometry.visibleCandles.size
                            if (count == 0) return@detectTapGestures
                            val idx = ((offset.x / size.width.coerceAtLeast(1)) * count)
                                .toInt()
                                .coerceIn(0, count - 1)
                            selectedIndexState.intValue = if (selectedIndexState.intValue == idx) -1 else idx
                        },
                        onDoubleTap = { resetToAutoFit() }
                    )
                }
                .pointerInput(symbol, timeframe, crosshairMode, totalCount, maxPan) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        scope.launch { panOffsetAnim.stop() }
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                        val downTimeMs = down.uptimeMillis
                        val downPos = down.position
                        var movedPastSlop = false
                        var longPressMagnetActive = crosshairMode
                        var didHorizontalPan = false

                        do {
                            val event = awaitPointerEvent()
                            val activePointers = event.changes.count { it.pressed }
                            if (activePointers >= 2) {
                                // 2-Finger Pinch-to-Zoom (15..250 candles)
                                longPressMagnetActive = false
                                val zoom = event.calculateZoom()
                                if (zoom != 1f && zoom.isFinite()) {
                                    val next = (visibleCountFloat / zoom)
                                        .coerceIn(minAllowedVisible.toFloat(), maxAllowedVisible.toFloat())
                                    visibleCountFloat = next
                                    val newMaxPan = (totalCount - next.roundToInt()).coerceAtLeast(0).toFloat()
                                    if (panOffsetAnim.value > newMaxPan) {
                                        scope.launch { panOffsetAnim.snapTo(newMaxPan) }
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (activePointers == 1) {
                                val change = event.changes.first()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val distFromDown = (change.position - downPos).getDistance()
                                if (distFromDown > 14f) {
                                    movedPastSlop = true
                                }
                                // Activate Long-Press Magnet Crosshair if held steady for >= 260ms
                                if (!longPressMagnetActive && !movedPastSlop && (change.uptimeMillis - downTimeMs) >= 260L) {
                                    longPressMagnetActive = true
                                    val chartWidth = size.width.coerceAtLeast(1).toFloat()
                                    val count = geometry.visibleCandles.size
                                    if (count > 0) {
                                        val idx = ((change.position.x / chartWidth) * count)
                                            .toInt()
                                            .coerceIn(0, count - 1)
                                        selectedIndexState.intValue = idx
                                    }
                                }

                                val pan = event.calculatePan()
                                if (longPressMagnetActive) {
                                    val chartWidth = size.width.coerceAtLeast(1).toFloat()
                                    val count = geometry.visibleCandles.size
                                    if (count > 0) {
                                        val idx = ((change.position.x / chartWidth) * count)
                                            .toInt()
                                            .coerceIn(0, count - 1)
                                        selectedIndexState.intValue = idx
                                    }
                                    change.consume()
                                } else if (abs(pan.x) > abs(pan.y) * 1.05f && abs(pan.x) > 1.2f) {
                                    didHorizontalPan = true
                                    val chartWidth = size.width.coerceAtLeast(1).toFloat()
                                    val candlesPerPx = visibleCountFloat / chartWidth
                                    val nextPan = (panOffsetAnim.value + pan.x * candlesPerPx)
                                        .coerceIn(0f, maxPan.toFloat())
                                    scope.launch { panOffsetAnim.snapTo(nextPan) }
                                    selectedIndexState.intValue = -1
                                    change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        // Apply kinetic inertia decay after 1-finger horizontal pan release
                        if (didHorizontalPan && !longPressMagnetActive && maxPan > 0) {
                            val velPxPerSec = velocityTracker.calculateVelocity().x
                            val chartWidth = size.width.coerceAtLeast(1).toFloat()
                            val velCandlesPerSec = velPxPerSec * (visibleCountFloat / chartWidth)
                            if (abs(velCandlesPerSec) > 3.5f) {
                                scope.launch {
                                    panOffsetAnim.updateBounds(lowerBound = 0f, upperBound = maxPan.toFloat())
                                    panOffsetAnim.animateDecay(
                                        initialVelocity = velCandlesPerSec,
                                        animationSpec = exponentialDecay(frictionMultiplier = 2.4f)
                                    )
                                }
                            }
                        }
                    }
                }
        ) {
            val selIdx = selectedIndexState.intValue
            if (selIdx < 0 || selIdx >= geometry.visibleCandles.size) return@Canvas
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val pTop = h * 0.05f
            val pBot = h * 0.05f
            val uH = (h - pTop - pBot).coerceAtLeast(1f)
            val slotW = w / geometry.visibleCandles.size.toFloat()
            val c = geometry.visibleCandles[selIdx]
            val cx = slotW * selIdx + slotW * 0.5f
            val norm = ((c.close - geometry.minLow) / geometry.priceRange).toFloat().coerceIn(0f, 1f)
            val cy = pTop + uH * (1f - norm)

            drawLine(
                color = crossLineColor,
                start = Offset(cx, pTop),
                end = Offset(cx, h - pBot),
                strokeWidth = 1.2f,
                pathEffect = crossDash
            )
            drawLine(
                color = crossLineColor,
                start = Offset(0f, cy),
                end = Offset(w, cy),
                strokeWidth = 1.2f,
                pathEffect = crossDash
            )
            drawCircle(
                color = crossDotColor,
                radius = 4.5f,
                center = Offset(cx, cy)
            )
        }

        // 7. Crosshair Dynamic Y-Axis Price Pill & X-Axis GMT+7 Timestamp Pill
        val selIdx = selectedIndexState.intValue
        if (selIdx in geometry.visibleCandles.indices) {
            val selCandle = geometry.visibleCandles[selIdx]
            val selYInChart = priceToChartY(selCandle.close)
            val selYAbs = (hudTopPx + selYInChart).coerceIn(hudTopPx + 10f, totalH - timeBottomPx - 14f)
            val selXAbs = ((selIdx + 0.5f) / geometry.visibleCandles.size.toFloat()) * chartW
            val selTsText = remember(selCandle.openTimeMs) {
                SimpleDateFormat("dd MMM HH:mm", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Phnom_Penh")
                }.format(Date(selCandle.openTimeMs))
            }

            // Crosshair Y-axis Price Pill
            Box(
                modifier = Modifier
                    .width(PRICE_AXIS_WIDTH)
                    .align(Alignment.TopEnd)
                    .offset {
                        IntOffset(
                            x = 0,
                            y = (selYAbs - with(density) { 9.dp.toPx() }).roundToInt()
                        )
                    }
                    .padding(start = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.gold)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = symbol.formatRawNumber(selCandle.close),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = OnBullionGold,
                    maxLines = 1
                )
            }

            // Crosshair X-axis GMT+7 Timestamp Pill
            val pillHalfW = with(density) { 42.dp.toPx() }
            val clampedPillX = (selXAbs - pillHalfW).coerceIn(0f, (chartW - pillHalfW * 2f).coerceAtLeast(0f))
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset { IntOffset(x = clampedPillX.roundToInt(), y = 0) }
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.gold)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$selTsText GMT+7",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    color = OnBullionGold,
                    maxLines = 1
                )
            }
        }

        // 8. Bottom-Left Compact Zoom (+ / - / Crosshair / Expand) Controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = TIME_AXIS_HEIGHT + 4.dp, start = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartControlPill(
                icon = Icons.Rounded.Add,
                contentDescription = "Zoom In",
                active = false,
                testTag = "chart_zoom_in_button",
                onClick = {
                    val next = (visibleCountFloat * 0.72f)
                        .coerceIn(minAllowedVisible.toFloat(), maxAllowedVisible.toFloat())
                    visibleCountFloat = next
                }
            )
            ChartControlPill(
                icon = Icons.Rounded.Remove,
                contentDescription = "Zoom Out",
                active = false,
                testTag = "chart_zoom_out_button",
                onClick = {
                    val next = (visibleCountFloat * 1.35f)
                        .coerceIn(minAllowedVisible.toFloat(), maxAllowedVisible.toFloat())
                    visibleCountFloat = next
                    val newMaxPan = (totalCount - next.roundToInt()).coerceAtLeast(0).toFloat()
                    if (panOffsetAnim.value > newMaxPan) {
                        scope.launch { panOffsetAnim.snapTo(newMaxPan) }
                    }
                }
            )
            ChartControlPill(
                icon = Icons.Rounded.MyLocation,
                contentDescription = "Crosshair Mode",
                active = crosshairMode,
                testTag = "chart_crosshair_toggle_button",
                onClick = {
                    crosshairMode = !crosshairMode
                    if (!crosshairMode) selectedIndexState.intValue = -1
                }
            )
            ChartControlPill(
                icon = if (isExpandedHeight) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                contentDescription = if (isExpandedHeight) "Compact Chart Height" else "Expand Chart Height",
                active = isExpandedHeight,
                testTag = "chart_expand_height_button",
                onClick = onToggleExpandHeight
            )
        }

        // 9. Bottom-Right Floating "⌖ Auto / Reset" Pill (just inside the price axis like TradingView Mobile)
        if (isModifiedViewport || selIdx >= 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = PRICE_AXIS_WIDTH + 6.dp, bottom = TIME_AXIS_HEIGHT + 5.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = resetToAutoFit)
                    .testTag("chart_reset_zoom_button"),
                color = colors.surface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.65f))
            ) {
                Text(
                    text = "⌖ Auto",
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

@Composable
private fun TradingViewFloatingLegend(
    symbol: TradingSymbol,
    timeframe: Timeframe,
    geometry: ChartComputedGeometry,
    selectedIndexState: IntState,
    livePulseAlpha: Float,
    showEma20: Boolean,
    showEma50: Boolean,
    showBollinger: Boolean,
    onToggleEma20: () -> Unit,
    onToggleEma50: () -> Unit,
    onToggleBollinger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val selIdx = selectedIndexState.intValue
    val effectiveIdx = if (selIdx in geometry.visibleCandles.indices) selIdx else geometry.visibleCandles.lastIndex
    val candle = geometry.visibleCandles[effectiveIdx]
    val candleChangePct = if (candle.open > 0.0) ((candle.close - candle.open) / candle.open) * 100.0 else 0.0
    val candleBull = candle.close >= candle.open
    val changeColor = if (candleBull) TvBullishGreen else TvBearishRed
    val ema20Val = geometry.ema20.getOrNull(effectiveIdx)
    val ema50Val = geometry.ema50.getOrNull(effectiveIdx)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Line 1: Symbol · Timeframe + Live OHLC + Candle Change %
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(livePulseAlpha)
                    .clip(CircleShape)
                    .background(TvBullishGreen)
            )
            Text(
                text = "${symbol.displayName} · ${timeframe.tvShortLabel}",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = colors.textPrimary
            )
            Text("O ${symbol.formatRawNumber(candle.open)}", fontFamily = JetBrainsMonoFamily, fontSize = 9.5.sp, color = colors.textSecondary)
            Text("H ${symbol.formatRawNumber(candle.high)}", fontFamily = JetBrainsMonoFamily, fontSize = 9.5.sp, color = TvBullishGreen)
            Text("L ${symbol.formatRawNumber(candle.low)}", fontFamily = JetBrainsMonoFamily, fontSize = 9.5.sp, color = TvBearishRed)
            Text("C ${symbol.formatRawNumber(candle.close)}", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = changeColor)
            val pctText = String.format(Locale.US, "%+.2f%%", candleChangePct)
            Text(pctText, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = changeColor)
        }

        // Line 2: Eye-Toggle Indicators (EMA20 Gold, EMA50 Cyan, Bollinger Bands)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IndicatorEyeChip(
                label = if (ema20Val != null) "EMA20 ${symbol.formatRawNumber(ema20Val)}" else "EMA20",
                active = showEma20,
                activeColor = TvEma20Gold,
                testTag = "chart_indicator_ema20",
                onClick = onToggleEma20
            )
            IndicatorEyeChip(
                label = if (ema50Val != null) "EMA50 ${symbol.formatRawNumber(ema50Val)}" else "EMA50",
                active = showEma50,
                activeColor = TvEma50Cyan,
                testTag = "chart_indicator_ema50",
                onClick = onToggleEma50
            )
            IndicatorEyeChip(
                label = "BB(20)",
                active = showBollinger,
                activeColor = TvBbLine,
                testTag = "chart_indicator_bb",
                onClick = onToggleBollinger
            )
        }
    }
}

@Composable
private fun IndicatorEyeChip(
    label: String,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalTerminalColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (active) activeColor.copy(alpha = 0.13f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 1.5.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = if (active) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
            contentDescription = label,
            tint = if (active) activeColor else colors.textMuted.copy(alpha = 0.45f),
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            color = if (active) activeColor else colors.textMuted.copy(alpha = 0.45f),
            maxLines = 1
        )
    }
}

@Composable
private fun ChartControlPill(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalTerminalColors.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (active) colors.goldContainer else colors.surface.copy(alpha = 0.88f)
            )
            .border(
                width = 1.dp,
                color = if (active) colors.gold else colors.border,
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) colors.goldText else colors.textSecondary,
            modifier = Modifier.size(15.dp)
        )
    }
}

private data class QuadSeries(
    val candles: List<OhlcCandle>,
    val ema20: List<Double>,
    val ema50: List<Double>,
    val bbUpper: List<Double>,
    val bbLower: List<Double>
)

private fun computeEmaSeriesAll(values: DoubleArray, period: Int): List<Double> {
    if (values.isEmpty()) return emptyList()
    val k = 2.0 / (period + 1.0)
    val result = ArrayList<Double>(values.size)
    var ema = values[0]
    result.add(ema)
    for (i in 1 until values.size) {
        ema = (values[i] - ema) * k + ema
        result.add(ema)
    }
    return result
}

private fun computeBollingerSeriesAll(
    values: DoubleArray,
    period: Int,
    stdMult: Double
): Pair<List<Double>, List<Double>> {
    if (values.isEmpty()) return emptyList<Double>() to emptyList()
    val uppers = ArrayList<Double>(values.size)
    val lowers = ArrayList<Double>(values.size)
    var sum = 0.0
    var sumSq = 0.0
    for (i in values.indices) {
        val v = values[i]
        sum += v
        sumSq += v * v
        if (i >= period) {
            val old = values[i - period]
            sum -= old
            sumSq -= old * old
        }
        val count = min(i + 1, period)
        val mean = sum / count
        val variance = (sumSq / count - mean * mean).coerceAtLeast(0.0)
        val std = sqrt(variance)
        uppers.add(mean + stdMult * std)
        lowers.add(mean - stdMult * std)
    }
    return uppers to lowers
}
