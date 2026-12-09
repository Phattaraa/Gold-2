package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AnalysisUiState
import com.example.model.MarketRegime
import com.example.model.SignalDirection
import com.example.model.TradingSymbol
import com.example.ui.components.AdminUserManagementPanel
import com.example.ui.components.ArmedPlanMiniBanner
import com.example.ui.components.ControlAnalysisPanel
import com.example.ui.components.ExnessRiskCalculatorPanel
import com.example.ui.components.Gmt7KillzoneBar
import com.example.ui.components.InstitutionalLiveBackground
import com.example.ui.components.LoginGateScreen
import com.example.ui.components.ManualPriceDialog
import com.example.ui.components.MarketClosedNoticeBanner
import com.example.ui.components.MarketTickerPanel
import com.example.ui.components.Mt5QuickSyncBar
import com.example.ui.components.NewsTabPanel
import com.example.ui.components.PendingTradePlanCard
import com.example.ui.components.RiskGuardSettingsDialog
import com.example.ui.components.SignalHistoryTabPanel
import com.example.ui.components.SignalOutputPanel
import com.example.ui.components.TerminalHeader
import com.example.ui.components.TradingViewChartPanel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold
import kotlinx.coroutines.launch

private data class TerminalTabSpec(
    val tab: TerminalNavTab,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun XautTerminalScreen(
    uiState: TerminalUiState,
    viewModel: TerminalViewModel
) {
    val colors = LocalTerminalColors.current
    val copy = remember(uiState.uiLanguage) { TerminalStrings.forLanguage(uiState.uiLanguage) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val isLiveFxActive = uiState.isDarkTheme && uiState.isLiveFxEnabled && uiState.isAppForeground
    val activeMarketRegime = remember(uiState.analysisState, uiState.marketSnapshot) {
        val latestSignalDirection = when (val analysis = uiState.analysisState) {
            is AnalysisUiState.Success -> analysis.parsedCard?.direction
            is AnalysisUiState.Streaming -> analysis.parsedCard?.direction
            else -> null
        }
        when (latestSignalDirection) {
            SignalDirection.BUY -> MarketRegime.STRONG_BULLISH
            SignalDirection.SELL -> MarketRegime.STRONG_BEARISH
            else -> uiState.marketSnapshot?.overallRegime ?: MarketRegime.CONSOLIDATION_STANDBY
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Multi-layered hardware-accelerated institutional live animated background behind ALL screens
        InstitutionalLiveBackground(
            isDarkTheme = uiState.isDarkTheme,
            isLiveFxEnabled = uiState.isLiveFxEnabled,
            isAppInForeground = uiState.isAppForeground,
            marketRegime = activeMarketRegime,
            modifier = Modifier.fillMaxSize()
        )

        // STEP 0: Wait briefly for encrypted DataStore session check to avoid any flash
        if (!uiState.isAuthReady) {
            return@Box
        }

        // STEP 1: Opening Authentication Gate (Locks terminal until signed in)
        val currentUser = uiState.currentUser
        if (currentUser == null) {
            LoginGateScreen(
                copy = copy,
                isDarkTheme = uiState.isDarkTheme,
                uiLanguage = uiState.uiLanguage,
                errorMessage = uiState.loginError,
                isLoggingIn = uiState.isLoggingIn,
                effectiveBackendUrl = uiState.effectiveBackendUrl,
                onSaveBackendUrl = viewModel::saveAppsScriptUrl,
                onToggleTheme = viewModel::toggleTheme,
                onSelectLanguage = viewModel::setUiLanguage,
                onClearError = viewModel::clearLoginError,
                onSignIn = viewModel::login,
                isLiveFxEnabled = uiState.isLiveFxEnabled,
                isLiveFxActive = isLiveFxActive,
                onToggleLiveFx = viewModel::toggleLiveFx
            )
            return@Box
        }

    // Back press on secondary tabs smoothly returns to Tab 1 (Chart & Market)
    BackHandler(enabled = uiState.activeTab != TerminalNavTab.CHART) {
        viewModel.selectTab(TerminalNavTab.CHART)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.attachChartFromUri(context.contentResolver, uri)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = "Compressed chart attached (max 900px · 70% JPEG)",
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    val openTradingViewSymbol: (TradingSymbol) -> Unit = { sym ->
        val url = "https://www.tradingview.com/symbols/${sym.tvWebPath}/"
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    val copySignal: (String) -> Unit = { signalText ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Xaut Signal", signalText))
        coroutineScope.launch {
            snackbarHostState.showSnackbar(
                message = "Copied Xaut Signal card ✓",
                duration = SnackbarDuration.Short
            )
        }
    }

    val shareAnalysis: (String) -> Unit = { fullText ->
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Xaut Signal 📈🪙 by Hyakki D4R4")
            putExtra(Intent.EXTRA_TEXT, fullText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Share Xaut Signal"))
        }
    }

    val triggerGenerate: () -> Unit = {
        viewModel.generateAiSignal()
    }

    // 5 Tabs for Normal Users; 6 Tabs (+ Admin) exclusively for hyakki_admin
    val tabs = remember(copy, uiState.isAdmin) {
        buildList {
            add(TerminalTabSpec(TerminalNavTab.CHART, copy.tabChart, Icons.Rounded.CandlestickChart, "nav_tab_chart"))
            add(TerminalTabSpec(TerminalNavTab.AI_SIGNAL, copy.tabAiSignal, Icons.Rounded.AutoAwesome, "nav_tab_ai_signal"))
            add(TerminalTabSpec(TerminalNavTab.NEWS, copy.tabNews, Icons.Rounded.Newspaper, "nav_tab_news"))
            add(TerminalTabSpec(TerminalNavTab.CALCULATOR, copy.tabCalculator, Icons.Rounded.Calculate, "nav_tab_calculator"))
            add(TerminalTabSpec(TerminalNavTab.HISTORY, copy.tabHistory, Icons.Rounded.History, "nav_tab_history"))
            if (uiState.isAdmin) {
                add(TerminalTabSpec(TerminalNavTab.ADMIN, copy.tabAdmin, Icons.Rounded.AdminPanelSettings, "nav_tab_admin"))
            }
        }
    }

    val showNewsAlertDot = uiState.goldMacroSnapshot?.shouldShowNewsBadgeDot == true
    val isHighImpactNewsImminent = uiState.goldMacroSnapshot?.activeVolatilityAlert != null

    // Preserve scroll position smoothly across tabs
    val chartTabListState = rememberLazyListState()
    val aiTabListState = rememberLazyListState()
    val newsTabListState = rememberLazyListState()
    val calcTabListState = rememberLazyListState()
    val historyTabListState = rememberLazyListState()

    // Smooth auto-scroll directly to generated Signal Card or Armed Trade Plan on Tab 2
    val hapticFeedback = LocalHapticFeedback.current
    val successStamp = (uiState.analysisState as? AnalysisUiState.Success)?.generatedAtGmt7
    val armedPlanId = uiState.armedTradePlan?.id
    LaunchedEffect(successStamp, armedPlanId, uiState.activeTab) {
        if ((successStamp != null || armedPlanId != null) && uiState.activeTab == TerminalNavTab.AI_SIGNAL) {
            aiTabListState.animateScrollToItem(index = 2)
        }
    }

    // Live Zone-Alert Haptic + Snackbar Feedback (Armed / Triggered / Cancelled / Expired)
    LaunchedEffect(uiState.planAlertBanner) {
        val alertMessage = uiState.planAlertBanner ?: return@LaunchedEffect
        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        snackbarHostState.showSnackbar(
            message = alertMessage,
            duration = SnackbarDuration.Long
        )
        viewModel.clearPlanAlertBanner()
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val isExpandedLayout = maxWidth >= 840.dp
        val chartHeight = if (isExpandedLayout) 430.dp else 365.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .statusBarsPadding()
                ) {
                    TerminalHeader(
                        copy = copy,
                        isDarkTheme = uiState.isDarkTheme,
                        uiLanguage = uiState.uiLanguage,
                        selectedSymbol = uiState.selectedSymbol,
                        currentUser = currentUser,
                        remainingSignalsToday = uiState.remainingSignalsToday,
                        dailySignalLimit = uiState.dailySignalLimit,
                        sessionFlow = viewModel.sessionFlow,
                        onToggleTheme = viewModel::toggleTheme,
                        onSelectLanguage = viewModel::setUiLanguage,
                        onOpenAdminPanel = viewModel::openAdminPanel,
                        onLogout = viewModel::logout,
                        isLiveFxEnabled = uiState.isLiveFxEnabled,
                        onToggleLiveFx = viewModel::toggleLiveFx,
                        dailyRiskStatus = uiState.dailyRiskStatus,
                        riskGuardSettings = uiState.riskGuardSettings,
                        onOpenRiskGuardSettings = viewModel::openRiskGuardDialog
                    )
                }
            },
            bottomBar = {
                if (!isExpandedLayout) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = colors.border, thickness = 1.dp)
                        NavigationBar(
                            containerColor = colors.surface,
                            contentColor = colors.textPrimary,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                            modifier = Modifier.testTag("terminal_bottom_nav")
                        ) {
                            tabs.forEach { spec ->
                                val selected = uiState.activeTab == spec.tab
                                val showDotOnTab = spec.tab == TerminalNavTab.NEWS && showNewsAlertDot
                                val dotColor = if (isHighImpactNewsImminent) colors.sell else colors.gold
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(spec.tab) },
                                    modifier = Modifier.testTag(spec.testTag),
                                    icon = {
                                        Box(contentAlignment = Alignment.TopEnd) {
                                            Icon(
                                                imageVector = spec.icon,
                                                contentDescription = spec.label,
                                                modifier = Modifier.size(21.dp)
                                            )
                                            if (showDotOnTab) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor.copy(alpha = 0.35f))
                                                        .testTag("news_tab_alert_badge"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(dotColor)
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = spec.label,
                                            fontFamily = NotoSansKhmerFamily,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = if (tabs.size >= 6) 9.sp else 10.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = colors.goldText,
                                        selectedTextColor = colors.goldText,
                                        indicatorColor = colors.goldContainer,
                                        unselectedIconColor = colors.textMuted,
                                        unselectedTextColor = colors.textMuted
                                    )
                                )
                            }
                        }
                    }
                }
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        actionColor = colors.goldText
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpandedLayout) {
                    NavigationRail(
                        containerColor = colors.surface,
                        contentColor = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxHeight()
                            .testTag("terminal_nav_rail")
                    ) {
                        Spacer(modifier = Modifier.height(10.dp))
                        tabs.forEach { spec ->
                            val selected = uiState.activeTab == spec.tab
                            val showDotOnTab = spec.tab == TerminalNavTab.NEWS && showNewsAlertDot
                            val dotColor = if (isHighImpactNewsImminent) colors.sell else colors.gold
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(spec.tab) },
                                modifier = Modifier.testTag(spec.testTag),
                                icon = {
                                    Box(contentAlignment = Alignment.TopEnd) {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = spec.label,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        if (showDotOnTab) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor.copy(alpha = 0.35f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                )
                                            }
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        text = spec.label,
                                        fontFamily = NotoSansKhmerFamily,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 10.5.sp,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.goldText,
                                    selectedTextColor = colors.goldText,
                                    indicatorColor = colors.goldContainer,
                                    unselectedIconColor = colors.textMuted,
                                    unselectedTextColor = colors.textMuted
                                )
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(colors.border)
                    )
                }

                // Active Tab Viewport (Instant 60fps Tab Switching — Only Active Tab Renders!)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (uiState.activeTab) {
                        TerminalNavTab.CHART -> {
                            LazyColumn(
                                state = chartTabListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item(key = "live_chart") {
                                    TradingViewChartPanel(
                                        copy = copy,
                                        chartSymbol = uiState.chartSymbol,
                                        timeframe = uiState.selectedTimeframe,
                                        marketSnapshot = uiState.marketSnapshot,
                                        isDarkTheme = uiState.isDarkTheme,
                                        isVisible = uiState.isChartVisible,
                                        chartHeight = chartHeight,
                                        onSelectChartSymbol = viewModel::selectChartSymbol,
                                        onSelectTimeframe = viewModel::selectTimeframe,
                                        onToggleVisibility = viewModel::toggleChartVisibility,
                                        onPopOutTradingView = openTradingViewSymbol,
                                        priceTickDirection = uiState.priceTickDirection,
                                        lastTickEpochMs = uiState.lastTickEpochMs,
                                        isLiveFxActive = isLiveFxActive,
                                        sessionFlow = viewModel.sessionFlow
                                    )
                                }
                                uiState.armedTradePlan?.let { activePlan ->
                                    item(key = "chart_armed_plan_banner") {
                                        ArmedPlanMiniBanner(
                                            plan = activePlan,
                                            uiLanguage = uiState.uiLanguage,
                                            onOpenPlan = { viewModel.selectTab(TerminalNavTab.AI_SIGNAL) }
                                        )
                                    }
                                }
                                item(key = "chart_killzone_bar") {
                                    Gmt7KillzoneBar(
                                        copy = copy,
                                        uiLanguage = uiState.uiLanguage,
                                        sessionFlow = viewModel.sessionFlow,
                                        isLiveFxActive = isLiveFxActive
                                    )
                                }
                                item(key = "chart_market_closed_banner") {
                                    MarketClosedNoticeBanner(
                                        selectedSymbol = uiState.selectedSymbol,
                                        uiLanguage = uiState.uiLanguage,
                                        sessionFlow = viewModel.sessionFlow,
                                        onSwitchSymbol = viewModel::selectSymbol
                                    )
                                }
                                item(key = "market_telemetry") {
                                    MarketTickerPanel(
                                        copy = copy,
                                        symbol = uiState.selectedSymbol,
                                        snapshot = uiState.marketSnapshot,
                                        indicatorTab = uiState.indicatorTab,
                                        isLoading = uiState.isLoadingMarket,
                                        errorMessage = uiState.marketError,
                                        onSelectQuickSymbol = viewModel::selectSymbol,
                                        onSelectIndicatorTab = viewModel::selectIndicatorTab,
                                        onRefresh = { viewModel.refreshMarketData(silent = false) },
                                        onOpenManualPrice = viewModel::openManualPriceDialog,
                                        isLiveFxActive = isLiveFxActive,
                                        exnessOverrideInput = uiState.exnessOverrideInput,
                                        onExnessOverrideChange = viewModel::updateExnessOverrideInput,
                                        onApplyQuickMt5Price = viewModel::applyQuickMt5PriceSync,
                                        onClearMt5Override = viewModel::clearMt5PriceOverride
                                    )
                                }
                                item(key = "chart_footer") {
                                    TerminalFooter(copy = copy, isAdmin = uiState.isAdmin)
                                }
                            }
                        }

                        TerminalNavTab.AI_SIGNAL -> {
                            LazyColumn(
                                state = aiTabListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item(key = "ai_mt5_price_sync") {
                                    Mt5QuickSyncBar(
                                        copy = copy,
                                        symbol = uiState.selectedSymbol,
                                        snapshot = uiState.marketSnapshot,
                                        overrideInput = uiState.exnessOverrideInput,
                                        onOverrideInputChange = viewModel::updateExnessOverrideInput,
                                        onApplyMt5Price = viewModel::applyQuickMt5PriceSync,
                                        onClearOverride = viewModel::clearMt5PriceOverride,
                                        showCompactPriceHeader = true
                                    )
                                }
                                item(key = "ai_scanner_form") {
                                    ControlAnalysisPanel(
                                        copy = copy,
                                        uiLanguage = uiState.uiLanguage,
                                        selectedSymbol = uiState.selectedSymbol,
                                        selectedTimeframe = uiState.selectedTimeframe,
                                        mtfConfluenceEnabled = uiState.multiTimeframeConfluence,
                                        signalLanguage = uiState.signalLanguage,
                                        exnessOverrideInput = uiState.exnessOverrideInput,
                                        customNotes = uiState.customNotes,
                                        chartBitmap = uiState.chartBitmap,
                                        chartMetaLabel = uiState.chartMetaLabel,
                                        autoClearChart = uiState.autoClearChart,
                                        isAdmin = uiState.isAdmin,
                                        remainingSignalsToday = uiState.remainingSignalsToday,
                                        dailySignalLimit = uiState.dailySignalLimit,
                                        cooldownSeconds = uiState.scanCooldownSeconds,
                                        isClockTampered = uiState.isClockTampered,
                                        isAnalyzing = uiState.isGenerating,
                                        sessionFlow = viewModel.sessionFlow,
                                        onSelectSymbol = viewModel::selectSymbol,
                                        onSelectTimeframe = viewModel::selectTimeframe,
                                        onToggleMtfConfluence = viewModel::toggleMtfConfluence,
                                        onSelectSignalLanguage = viewModel::setSignalLanguage,
                                        onExnessOverrideChange = viewModel::updateExnessOverrideInput,
                                        onNotesChange = viewModel::updateCustomNotes,
                                        onQuickPromptClick = viewModel::applyQuickPromptChip,
                                        onPickChartScreenshot = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onRemoveChartScreenshot = viewModel::clearChartImage,
                                        onToggleAutoClearChart = viewModel::toggleAutoClearChart,
                                        onGenerateSignal = triggerGenerate,
                                        isLiveFxActive = isLiveFxActive,
                                        marketSnapshot = uiState.marketSnapshot,
                                        dailyRiskStatus = uiState.dailyRiskStatus,
                                        riskGuardSettings = uiState.riskGuardSettings,
                                        riskGuardOverrideUnlocked = uiState.riskGuardOverrideUnlocked,
                                        onOpenRiskGuardSettings = viewModel::openRiskGuardDialog,
                                        onUnlockRiskGuardOverride = viewModel::unlockRiskGuardOverride,
                                        onBuildFvgTradePlan = viewModel::buildAndArmFvgPlan,
                                        selectedStrategyFocus = uiState.selectedStrategyFocus,
                                        onSelectStrategyFocus = viewModel::selectStrategyFocus
                                    )
                                }
                                uiState.armedTradePlan?.let { activePlan ->
                                    item(key = "ai_pending_trade_plan") {
                                        PendingTradePlanCard(
                                            copy = copy,
                                            uiLanguage = uiState.uiLanguage,
                                            plan = activePlan,
                                            livePrice = uiState.marketSnapshot
                                                ?.takeIf { it.symbol == activePlan.symbol }
                                                ?.currentPrice,
                                            onToggleArmAlert = viewModel::togglePlanAlertArmed,
                                            onToggleAutoRecheck = viewModel::togglePlanAutoRecheck,
                                            onRebuildPlan = viewModel::buildAndArmFvgPlan,
                                            onSendToLotCalc = viewModel::sendTradePlanToLotCalculator,
                                            onDismiss = viewModel::dismissTradePlan
                                        )
                                    }
                                }
                                item(key = "ai_signal_output") {
                                    SignalOutputPanel(
                                        copy = copy,
                                        isAdmin = uiState.isAdmin,
                                        analysisState = uiState.analysisState,
                                        signalHistory = uiState.signalHistory,
                                        onCopySignal = copySignal,
                                        onShareSignal = shareAnalysis,
                                        onRetry = triggerGenerate,
                                        onUpdateHistoryOutcome = viewModel::updateHistoryOutcome,
                                        onClearHistory = viewModel::clearHistory,
                                        activeSymbol = uiState.selectedSymbol,
                                        activeTimeframeCode = uiState.selectedTimeframe.code,
                                        isLiveFxActive = isLiveFxActive,
                                        onSendToLotCalc = viewModel::sendSignalToLotCalculator,
                                        showHistorySection = false
                                    )
                                }
                                item(key = "ai_footer") {
                                    TerminalFooter(copy = copy, isAdmin = uiState.isAdmin)
                                }
                            }
                        }

                        TerminalNavTab.NEWS -> {
                            LazyColumn(
                                state = newsTabListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item(key = "dedicated_news_panel") {
                                    NewsTabPanel(
                                        copy = copy,
                                        uiLanguage = uiState.uiLanguage,
                                        macroSnapshot = uiState.goldMacroSnapshot,
                                        isLoading = uiState.isLoadingMacroNews,
                                        sessionFlow = viewModel.sessionFlow,
                                        onRefresh = { viewModel.refreshGoldMacroNews(silent = false) },
                                        onGoToAiSignal = { viewModel.selectTab(TerminalNavTab.AI_SIGNAL) }
                                    )
                                }
                                item(key = "news_footer") {
                                    TerminalFooter(copy = copy, isAdmin = uiState.isAdmin)
                                }
                            }
                        }

                        TerminalNavTab.CALCULATOR -> {
                            LazyColumn(
                                state = calcTabListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 760.dp),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item(key = "calc_presets") {
                                    CalculatorQuickPresetsCard(
                                        currentBalance = uiState.calcBalanceInput,
                                        currentRisk = uiState.calcRiskPercentInput,
                                        onSelectBalance = viewModel::updateCalcBalance,
                                        onSelectRisk = viewModel::updateCalcRiskPercent
                                    )
                                }
                                item(key = "risk_calculator") {
                                    ExnessRiskCalculatorPanel(
                                        copy = copy,
                                        selectedSymbol = uiState.calcSymbol,
                                        balanceInput = uiState.calcBalanceInput,
                                        riskPercentInput = uiState.calcRiskPercentInput,
                                        entryPriceInput = uiState.calcEntryPriceInput,
                                        stopLossPriceInput = uiState.calcStopLossPriceInput,
                                        slDistanceInput = uiState.calcSlDistanceInput,
                                        prefillSourceLabel = uiState.calcPrefillSourceLabel,
                                        onSelectSymbol = viewModel::updateCalcSymbol,
                                        onBalanceChange = viewModel::updateCalcBalance,
                                        onRiskPercentChange = viewModel::updateCalcRiskPercent,
                                        onEntryPriceChange = viewModel::updateCalcEntryPrice,
                                        onStopLossPriceChange = viewModel::updateCalcStopLossPrice,
                                        onSlDistanceChange = viewModel::updateCalcSlDistance,
                                        onClearPrefill = viewModel::clearCalcPrefill
                                    )
                                }
                                item(key = "calc_footer") {
                                    TerminalFooter(copy = copy, isAdmin = uiState.isAdmin)
                                }
                            }
                        }

                        TerminalNavTab.HISTORY -> {
                            LazyColumn(
                                state = historyTabListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item(key = "history_panel") {
                                    SignalHistoryTabPanel(
                                        copy = copy,
                                        isAdmin = uiState.isAdmin,
                                        history = uiState.signalHistory,
                                        onCopy = copySignal,
                                        onUpdateOutcome = viewModel::updateHistoryOutcome,
                                        onClearHistory = viewModel::clearHistory
                                    )
                                }
                                item(key = "history_footer") {
                                    TerminalFooter(copy = copy, isAdmin = uiState.isAdmin)
                                }
                            }
                        }

                        TerminalNavTab.ADMIN -> {
                            if (uiState.isAdmin) {
                                AdminUserManagementPanel(
                                    copy = copy,
                                    accounts = uiState.accounts,
                                    todayGmt7Date = uiState.todayGmt7Date,
                                    isAdminSyncing = uiState.isAdminSyncing,
                                    adminSyncError = uiState.adminSyncError,
                                    effectiveBackendUrl = uiState.effectiveBackendUrl,
                                    onSaveBackendUrl = viewModel::saveAppsScriptUrl,
                                    onRefreshLiveUsers = { viewModel.refreshAdminUsers(silent = false) },
                                    onClose = viewModel::closeAdminPanel,
                                    onCopyLogin = { username, password ->
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val text = "Xaut Signal Login\nUsername: $username\nPassword: $password"
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Xaut Member Login", text))
                                    },
                                    onCopyAllLogins = { bulkText ->
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Xaut Signal Member Logins", bulkText))
                                    },
                                    onExportCsv = { csvContent ->
                                        val exportIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/csv"
                                            putExtra(Intent.EXTRA_SUBJECT, "Xaut_Signal_Users_${uiState.todayGmt7Date}.csv")
                                            putExtra(Intent.EXTRA_TEXT, csvContent)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(exportIntent, "Export Users CSV Backup"))
                                        }
                                    },
                                    onCreateUser = viewModel::adminCreateUser,
                                    onUpdateUser = viewModel::adminUpdateUser,
                                    onDeleteUser = viewModel::adminDeleteUser,
                                    onRenew30Days = viewModel::adminRenewUser30Days,
                                    onResetDailyQuota = viewModel::adminResetUserDailyQuota,
                                    onToggleStatus = viewModel::adminToggleUserStatus,
                                    embeddedInTab = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showManualPriceDialog) {
        ManualPriceDialog(
            copy = copy,
            symbol = uiState.selectedSymbol,
            currentSnapshot = uiState.marketSnapshot,
            onDismiss = viewModel::dismissManualPriceDialog,
            onConfirm = viewModel::applyManualPrice
        )
    }

    if (uiState.showRiskGuardDialog) {
        RiskGuardSettingsDialog(
            copy = copy,
            currentSettings = uiState.riskGuardSettings,
            dailyRiskStatus = uiState.dailyRiskStatus,
            onDismiss = viewModel::dismissRiskGuardDialog,
            onSave = viewModel::updateRiskGuardSettings
        )
    }
    }
}

@Composable
private fun CalculatorQuickPresetsCard(
    currentBalance: String,
    currentRisk: String,
    onSelectBalance: (String) -> Unit,
    onSelectRisk: (String) -> Unit
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.card,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "QUICK ACCOUNT & RISK PRESETS",
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = colors.textMuted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("500", "1000", "5000", "10000").forEach { bal ->
                    val selected = currentBalance.trim() == bal
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.gold else colors.inputBg)
                            .border(
                                1.dp,
                                if (selected) colors.gold else colors.border,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectBalance(bal) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$$bal",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = if (selected) OnBullionGold else colors.textPrimary
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("0.5", "1.0", "1.5", "2.0").forEach { r ->
                    val selected = currentRisk.trim() == r
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.buyContainer else colors.inputBg)
                            .border(
                                1.dp,
                                if (selected) colors.buyText else colors.border,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectRisk(r) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Risk $r%",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (selected) colors.buyText else colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalFooter(
    copy: TerminalCopy,
    isAdmin: Boolean
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("terminal_footer"),
        color = colors.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = copy.footerForRole(isAdmin),
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = colors.goldText,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Xaut Signal 📈🪙 · Institutional Smart Money Terminal · Risk 1%–2% Max",
                fontFamily = NotoSansKhmerFamily,
                fontSize = 10.5.sp,
                color = colors.textMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
