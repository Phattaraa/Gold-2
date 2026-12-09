package com.example.ui

import android.app.Application
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SignalParser
import com.example.ai.XautAiRepository
import com.example.data.AppsScriptBackendClient
import com.example.data.AppsScriptBackendException
import com.example.data.GoldMacroNewsRepository
import com.example.data.IndicatorCalculator
import com.example.data.InstitutionalSetupAnalyzer
import com.example.data.MarketDataRepository
import com.example.data.TerminalPreferencesStore
import com.example.data.TradePlanEngine
import com.example.data.TradePlanTickEvent
import com.example.data.TradingSessionCalculator
import com.example.model.AccountStatus
import com.example.model.AnalysisUiState
import com.example.model.AuthTimeUtils
import com.example.model.BuiltInAccountsFactory
import com.example.model.DEFAULT_USER_DAILY_LIMIT
import com.example.model.DailyRiskGuardSettings
import com.example.model.DailyRiskStatus
import com.example.model.GoldMacroSnapshot
import com.example.model.LivePriceTick
import com.example.model.MAX_HISTORY_PER_USER
import com.example.model.MarketSnapshot
import com.example.model.OhlcCandle
import com.example.model.ParsedSignalCard
import com.example.model.PendingTradePlan
import com.example.model.SecureSessionRecord
import com.example.model.SignalHistoryEntry
import com.example.model.SignalOutcome
import com.example.model.SignalOutputLanguage
import com.example.model.StrategyFocus
import com.example.model.THIRTY_DAYS_MS
import com.example.model.TerminalAccount
import com.example.model.Timeframe
import com.example.model.TradePlanDirection
import com.example.model.TradePlanStatus
import com.example.model.TradingSessionInfo
import com.example.model.TradingSymbol
import com.example.model.UiLanguage
import com.example.model.UserRole
import com.example.security.SecurityCryptoVault
import com.example.security.SecurityIntegrityGuard
import com.example.security.SecurityIntegrityReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max

private const val TAG = "TerminalViewModel"
private const val MAX_CHART_DIMENSION_PX = 900
private const val CHART_JPEG_QUALITY = 70
private const val CRYPTO_TICK_INTERVAL_MS = 1_500L
private const val SPOT_CFD_TICK_INTERVAL_MS = 2_000L
private const val CHART_HISTORY_RESYNC_MS = 30_000L
private const val BACKGROUND_REFRESH_INTERVAL_MS = 25_000L
private const val AI_SIGNAL_CACHE_TTL_MS = 120_000L
private const val USER_SCAN_COOLDOWN_SECONDS = 10
private const val ADMIN_SCAN_COOLDOWN_SECONDS = 3

private const val EXPIRED_ACCOUNT_BILINGUAL_MSG =
    "គណនីរបស់អ្នកបានផុតកំណត់រយៈពេល 1 ខែ (30 ថ្ងៃ) ហើយ! សូមទាក់ទង Admin (Hyakki D4R4) ដើម្បីបន្តសុពលភាព (Your 30-day subscription has expired. Contact Hyakki D4R4 to renew)."
private const val DISABLED_ACCOUNT_BILINGUAL_MSG =
    "គណនីនេះត្រូវបានបិទដោយ Admin! សូមទាក់ទង Hyakki D4R4 (This account has been disabled by Admin. Contact Hyakki D4R4)."
private const val INVALID_CREDENTIALS_BILINGUAL_MSG =
    "ឈ្មោះគណនី ឬពាក្យសម្ងាត់មិនត្រឹមត្រូវ! សូមពិនិត្យម្តងទៀត (Invalid username or password)."
private const val EMPTY_CREDENTIALS_BILINGUAL_MSG =
    "សូមបញ្ចូលឈ្មោះគណនី និងពាក្យសម្ងាត់ (Please enter both username and password)."
private const val MISSING_BACKEND_URL_BILINGUAL_MSG =
    "សូមកំណត់តំណភ្ជាប់ Google Apps Script Web App (/exec) ជាមុនសិន (Please configure your Google Apps Script /exec backend URL first)."

enum class TerminalNavTab {
    CHART,
    AI_SIGNAL,
    NEWS,
    CALCULATOR,
    HISTORY,
    ADMIN
}

private data class CachedSignalEntry(
    val rawText: String,
    val cachedAtMs: Long
)

data class TerminalUiState(
    val isAuthReady: Boolean = false,
    val securityReport: SecurityIntegrityReport = SecurityIntegrityReport(isCompromised = false),
    val isClockTampered: Boolean = false,
    val currentUser: TerminalAccount? = null,
    val deviceId: String = "",
    val sessionToken: String? = null,
    val sessionPassword: String? = null,
    val adminSecret: String? = null,
    val isLoggingIn: Boolean = false,
    val appsScriptUrl: String = AppsScriptBackendClient.DEFAULT_APPS_SCRIPT_URL,
    val isAdminSyncing: Boolean = false,
    val adminSyncError: String? = null,
    val accounts: List<TerminalAccount> = emptyList(),
    val loginError: String? = null,
    val activeTab: TerminalNavTab = TerminalNavTab.CHART,
    val showAdminPanel: Boolean = false,
    val todayGmt7Date: String = AuthTimeUtils.todayGmt7Date(),
    val isDarkTheme: Boolean = true,
    val isLiveFxEnabled: Boolean = true,
    val isAppForeground: Boolean = true,
    val uiLanguage: UiLanguage = UiLanguage.KHMER,
    val signalLanguage: SignalOutputLanguage = SignalOutputLanguage.KHMER,
    val selectedSymbol: TradingSymbol = TradingSymbol.XAUUSD,
    val chartSymbol: TradingSymbol = TradingSymbol.XAUUSD,
    val isChartVisible: Boolean = true,
    val selectedTimeframe: Timeframe = Timeframe.M15,
    val indicatorTab: Timeframe = Timeframe.M15,
    val multiTimeframeConfluence: Boolean = true,
    val selectedStrategyFocus: StrategyFocus = StrategyFocus.AUTO_ALL_5,
    val marketSnapshot: MarketSnapshot? = null,
    val priceTickDirection: Int = 0,
    val lastTickEpochMs: Long = 0L,
    val isLoadingMarket: Boolean = false,
    val marketError: String? = null,
    val showManualPriceDialog: Boolean = false,
    val exnessOverrideInput: String = "",
    val customNotes: String = "",
    val chartBitmap: Bitmap? = null,
    val chartMetaLabel: String? = null,
    val autoClearChart: Boolean = false,
    val scanCooldownSeconds: Int = 0,
    val lastSignalWasCached: Boolean = false,
    val analysisState: AnalysisUiState = AnalysisUiState.Idle,
    val signalHistory: List<SignalHistoryEntry> = emptyList(),
    // Exness MT5 Position & Risk Calculator
    val calcSymbol: TradingSymbol = TradingSymbol.XAUUSD,
    val calcBalanceInput: String = "1000",
    val calcRiskPercentInput: String = "1.5",
    val calcEntryPriceInput: String = "",
    val calcStopLossPriceInput: String = "",
    val calcSlDistanceInput: String = "6.0",
    val calcPrefillSourceLabel: String? = null,
    // Daily Risk & Tilt Guard
    val riskGuardSettings: DailyRiskGuardSettings = DailyRiskGuardSettings(),
    val showRiskGuardDialog: Boolean = false,
    val riskGuardOverrideUnlocked: Boolean = false,
    // Pending FVG Trade Plan ("A plan, not a live trade") & Live Zone Alert
    val armedTradePlan: PendingTradePlan? = null,
    val planAlertBanner: String? = null,
    val autoRechecksRemainingBySymbol: Map<TradingSymbol, Int> = emptyMap(),
    val autoRecheckDateGmt7: String = AuthTimeUtils.todayGmt7Date(),
    // Gold Macro News & Fundamental Bias Engine
    val goldMacroSnapshot: GoldMacroSnapshot? = null,
    val isLoadingMacroNews: Boolean = false
) {
    val isGenerating: Boolean
        get() = analysisState is AnalysisUiState.Loading || analysisState is AnalysisUiState.Streaming

    val isAdmin: Boolean
        get() = currentUser?.role == UserRole.ADMIN

    val effectiveBackendUrl: String
        get() = AppsScriptBackendClient.validateBackendUrl(appsScriptUrl)
            ?: AppsScriptBackendClient.DEFAULT_APPS_SCRIPT_URL

    val hasConfiguredBackendUrl: Boolean
        get() = true

    val dailySignalLimit: Int
        get() = currentUser?.dailyLimit ?: DEFAULT_USER_DAILY_LIMIT

    val remainingSignalsToday: Int
        get() = currentUser?.remainingQuotaToday(todayGmt7Date) ?: 0

    val isDailyQuotaExhausted: Boolean
        get() = currentUser != null && !isAdmin && remainingSignalsToday <= 0

    val dailyRiskStatus: DailyRiskStatus
        get() {
            val todayEntries = signalHistory.filter {
                it.outcome.isResolved && (it.dateGmt7.isBlank() || it.dateGmt7 == todayGmt7Date)
            }
            var consecutiveSl = 0
            for (entry in todayEntries) {
                if (entry.outcome == SignalOutcome.SL_HIT) {
                    consecutiveSl++
                } else {
                    break
                }
            }
            val netR = todayEntries.sumOf { SignalParser.computeRealizedR(it) }
            val riskPerTrade = calcRiskPercentInput.replace(",", "").trim()
                .toDoubleOrNull()
                ?.coerceIn(0.5, 5.0)
                ?: 1.5
            val lossPct = if (netR < 0.0) (-netR * riskPerTrade) else 0.0
            val triggeredBySl = riskGuardSettings.enabled &&
                consecutiveSl >= riskGuardSettings.maxConsecutiveSlHits
            val triggeredByLoss = riskGuardSettings.enabled &&
                lossPct >= (riskGuardSettings.maxDailyLossPercent - 0.001)
            val slRatio = if (riskGuardSettings.maxConsecutiveSlHits > 0) {
                consecutiveSl.toFloat() / riskGuardSettings.maxConsecutiveSlHits.toFloat()
            } else 0f
            val lossRatio = if (riskGuardSettings.maxDailyLossPercent > 0.0) {
                (lossPct / riskGuardSettings.maxDailyLossPercent).toFloat()
            } else 0f
            return DailyRiskStatus(
                consecutiveSlHitsToday = consecutiveSl,
                todayLossPercent = lossPct,
                todayNetR = netR,
                isGuardTriggered = triggeredBySl || triggeredByLoss,
                triggeredBySlStreak = triggeredBySl,
                triggeredByLossCap = triggeredByLoss,
                riskUtilizationFraction = maxOf(slRatio, lossRatio).coerceIn(0f, 1f)
            )
        }
}

class TerminalViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsStore = TerminalPreferencesStore(application.applicationContext)
    private val backendClient = AppsScriptBackendClient()
    private val marketRepository = MarketDataRepository()
    private val macroNewsRepository = GoldMacroNewsRepository(backendClient = backendClient)
    private val aiRepository = XautAiRepository(backendClient = backendClient)

    // Isolated 1-second clock StateFlow so ticking NEVER recomposes charts, forms, or lists!
    private val _sessionFlow = MutableStateFlow(TradingSessionCalculator.now())
    val sessionFlow: StateFlow<TradingSessionInfo> = _sessionFlow.asStateFlow()

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    // Instant 0ms in-memory snapshot cache per symbol + full MTF sync throttle map
    private val snapshotCache = ConcurrentHashMap<TradingSymbol, MarketSnapshot>()
    private val lastFullMatrixSyncMs = ConcurrentHashMap<TradingSymbol, Long>()
    // 120-second AI Signal Cache keyed by Symbol|TF|Language|MTF|Override|Notes
    private val aiSignalCache = ConcurrentHashMap<String, CachedSignalEntry>()

    private var marketFetchJob: Job? = null
    private var macroNewsFetchJob: Job? = null
    private var analysisJob: Job? = null
    private var cooldownJob: Job? = null
    private var loginJob: Job? = null
    private var adminSyncJob: Job? = null
    private var lastGenerateTapMs: Long = 0L
    private var hasSyncedAdminOnStartup: Boolean = false

    @Volatile
    private var isAppInForeground: Boolean = true

    private var lastClockAnchorWallMs: Long? = null
    private var lastClockAnchorElapsedMs: Long? = null
    private var lastPersistedClockAnchorAtMs: Long = 0L

    init {
        val integrityReport = SecurityIntegrityGuard.evaluateEnvironment(application.applicationContext)
        _uiState.update { it.copy(securityReport = integrityReport) }

        if (!integrityReport.isCompromised) {
            observePreferences()
            startGmt7Clock()
            startAutoRefreshLoop()
            startLiveTickStreamLoop()
            startMacroNewsRefreshLoop()
        }
    }

    fun setAppForeground(inForeground: Boolean) {
        val wasInForeground = isAppInForeground
        isAppInForeground = inForeground
        _uiState.update { it.copy(isAppForeground = inForeground) }
        if (inForeground && !wasInForeground && !_uiState.value.securityReport.isCompromised) {
            _sessionFlow.value = TradingSessionCalculator.now()
            val audit = SecurityIntegrityGuard.auditClockRollback(
                anchorWallMs = lastClockAnchorWallMs,
                anchorElapsedMs = lastClockAnchorElapsedMs
            )
            _uiState.update { it.copy(isClockTampered = audit.isTampered) }
            if (!audit.isTampered) {
                lastClockAnchorWallMs = audit.nextAnchorWallMs
                lastClockAnchorElapsedMs = audit.nextAnchorElapsedMs
                persistClockAnchorIfDue(audit.nextAnchorWallMs, audit.nextAnchorElapsedMs)
            }
            checkActiveSessionClockRollover()
            val state = _uiState.value
            if (state.currentUser != null && state.marketSnapshot?.isManualOverride != true && !state.isLoadingMarket) {
                refreshMarketData(silent = true, forceFullMatrix = false)
            }
        }
    }

    private fun persistClockAnchorIfDue(wallMs: Long, elapsedMs: Long, force: Boolean = false) {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (force || nowElapsed - lastPersistedClockAnchorAtMs >= 60_000L) {
            lastPersistedClockAnchorAtMs = nowElapsed
            viewModelScope.launch {
                prefsStore.saveClockAnchor(wallMs, elapsedMs)
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefsStore.prefsFlow.collect { saved ->
                val nowMs = System.currentTimeMillis()
                val todayGmt7 = AuthTimeUtils.todayGmt7Date(nowMs)
                var accountsChanged = false

                // Anti-clock-rollback audit against persisted Keystore-signed wall+uptime anchors
                val audit = SecurityIntegrityGuard.auditClockRollback(
                    anchorWallMs = saved.clockAnchorWallMs ?: lastClockAnchorWallMs,
                    anchorElapsedMs = saved.clockAnchorElapsedMs ?: lastClockAnchorElapsedMs,
                    nowWallMs = nowMs
                )
                if (!audit.isTampered) {
                    lastClockAnchorWallMs = audit.nextAnchorWallMs
                    lastClockAnchorElapsedMs = audit.nextAnchorElapsedMs
                    persistClockAnchorIfDue(
                        wallMs = audit.nextAnchorWallMs,
                        elapsedMs = audit.nextAnchorElapsedMs,
                        force = saved.clockAnchorWallMs == null
                    )
                }

                // Synchronize expired status & daily GMT+7 resets across accounts
                val syncedAccounts = saved.accounts.map { acc ->
                    var updated = acc
                    if (!updated.isAdmin && updated.status == AccountStatus.ACTIVE && updated.isExpiredAt(nowMs)) {
                        updated = updated.copy(status = AccountStatus.EXPIRED)
                        accountsChanged = true
                    }
                    if (!updated.isAdmin && updated.lastResetDate.isNotEmpty() && updated.lastResetDate != todayGmt7 && updated.usedToday > 0) {
                        updated = updated.copy(usedToday = 0, lastResetDate = todayGmt7)
                        accountsChanged = true
                    }
                    updated
                }

                if (!saved.hasStoredAccounts || saved.deviceId.isBlank()) {
                    launch { prefsStore.ensureEncryptedVaultInitialized(syncedAccounts) }
                }

                val savedSession = saved.session
                val loggedInName = savedSession?.username
                var resolvedUser: TerminalAccount? = null
                var forcedError: String? = null
                var shouldClearSession = false

                if (!loggedInName.isNullOrBlank()) {
                    val found = syncedAccounts.firstOrNull {
                        it.username.equals(loggedInName, ignoreCase = true)
                    }
                    when {
                        found == null && savedSession != null -> {
                            resolvedUser = TerminalAccount(
                                username = savedSession.username,
                                password = "",
                                role = savedSession.role,
                                dailyLimit = if (savedSession.role == UserRole.ADMIN) null else DEFAULT_USER_DAILY_LIMIT,
                                usedToday = 0,
                                lastResetDate = todayGmt7,
                                status = AccountStatus.ACTIVE
                            )
                        }
                        found == null -> {
                            shouldClearSession = true
                        }
                        found.status == AccountStatus.DISABLED -> {
                            shouldClearSession = true
                            forcedError = DISABLED_ACCOUNT_BILINGUAL_MSG
                        }
                        !found.isAdmin && (found.status == AccountStatus.EXPIRED || found.isExpiredAt(nowMs)) -> {
                            shouldClearSession = true
                            forcedError = EXPIRED_ACCOUNT_BILINGUAL_MSG
                        }
                        else -> {
                            resolvedUser = if (savedSession != null && found.role != savedSession.role) {
                                found.copy(role = savedSession.role)
                            } else {
                                found
                            }
                        }
                    }
                }

                if (accountsChanged || shouldClearSession) {
                    launch {
                        if (shouldClearSession) {
                            prefsStore.saveAccountsAndSession(syncedAccounts, null)
                        } else {
                            prefsStore.saveAccounts(syncedAccounts)
                        }
                    }
                }

                val resolvedIsAdmin = resolvedUser?.role == UserRole.ADMIN
                val restoredAdminSecret = if (resolvedIsAdmin) {
                    savedSession?.adminSecret?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
                val restoredSessionPassword = if (resolvedUser != null) {
                    savedSession?.sessionPassword?.takeIf { it.isNotBlank() }
                        ?: resolvedUser.password.takeIf { it.isNotBlank() }
                } else {
                    null
                }

                _uiState.update { current ->
                    val switchedAccount =
                        current.currentUser?.username != resolvedUser?.username
                    val safeTab = if (!resolvedIsAdmin && current.activeTab == TerminalNavTab.ADMIN) {
                        TerminalNavTab.CHART
                    } else {
                        current.activeTab
                    }
                    current.copy(
                        isAuthReady = true,
                        isClockTampered = audit.isTampered,
                        deviceId = saved.deviceId.ifBlank { current.deviceId },
                        sessionToken = if (resolvedUser != null) savedSession?.sessionToken else null,
                        sessionPassword = restoredSessionPassword,
                        adminSecret = restoredAdminSecret,
                        appsScriptUrl = saved.appsScriptUrl,
                        accounts = syncedAccounts,
                        currentUser = resolvedUser,
                        activeTab = if (resolvedUser == null) TerminalNavTab.CHART else safeTab,
                        showAdminPanel = if (resolvedIsAdmin) current.showAdminPanel else false,
                        loginError = forcedError ?: if (resolvedUser != null) null else current.loginError,
                        todayGmt7Date = todayGmt7,
                        isDarkTheme = saved.isDarkTheme,
                        isLiveFxEnabled = saved.isLiveFxEnabled,
                        uiLanguage = saved.uiLanguage,
                        signalLanguage = saved.signalLanguage,
                        autoClearChart = saved.autoClearChart,
                        multiTimeframeConfluence = saved.multiTimeframeConfluence,
                        riskGuardSettings = saved.riskGuardSettings,
                        analysisState = if (switchedAccount) AnalysisUiState.Idle else current.analysisState,
                        signalHistory = if (resolvedUser != null) saved.history.take(MAX_HISTORY_PER_USER) else emptyList()
                    )
                }

                if (resolvedIsAdmin && !restoredAdminSecret.isNullOrBlank() && !hasSyncedAdminOnStartup) {
                    hasSyncedAdminOnStartup = true
                    refreshAdminUsers(silent = true)
                }
            }
        }
    }

    private fun startGmt7Clock() {
        viewModelScope.launch {
            while (isActive) {
                if (isAppInForeground) {
                    _sessionFlow.value = TradingSessionCalculator.now()
                    checkActiveSessionClockRollover()
                }
                delay(1_000L)
            }
        }
    }

    private fun checkActiveSessionClockRollover() {
        val state = _uiState.value
        val nowMs = System.currentTimeMillis()
        val today = AuthTimeUtils.todayGmt7Date(nowMs)
        val user = state.currentUser ?: return

        if (!user.isAdmin && user.isExpiredAt(nowMs)) {
            expireAndForceLogout(user.username)
            return
        }

        if (today != state.todayGmt7Date) {
            val updatedAccounts = state.accounts.map { acc ->
                if (!acc.isAdmin && acc.lastResetDate != today && acc.usedToday > 0) {
                    acc.copy(usedToday = 0, lastResetDate = today)
                } else acc
            }
            val updatedUser = updatedAccounts.firstOrNull { it.username == user.username } ?: user
            _uiState.update {
                it.copy(
                    todayGmt7Date = today,
                    accounts = updatedAccounts,
                    currentUser = updatedUser
                )
            }
            viewModelScope.launch { prefsStore.saveAccounts(updatedAccounts) }
        }
    }

    fun selectTab(tab: TerminalNavTab) {
        if (tab == TerminalNavTab.ADMIN && !_uiState.value.isAdmin) return
        _uiState.update {
            it.copy(
                activeTab = tab,
                showAdminPanel = tab == TerminalNavTab.ADMIN
            )
        }
        if (tab == TerminalNavTab.ADMIN && _uiState.value.isAdmin) {
            refreshAdminUsers(silent = false)
        }
    }

    fun clearLoginError() {
        if (_uiState.value.loginError != null) {
            _uiState.update { it.copy(loginError = null) }
        }
    }

    /**
     * Globally saves the Google Apps Script Web App URL (/exec) so all logged-in users
     * (Admin & user001..user100) share the same working backend automatically.
     * Returns a validation error message if invalid, or null on success.
     */
    fun saveAppsScriptUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            val defaultUrl = AppsScriptBackendClient.DEFAULT_APPS_SCRIPT_URL
            _uiState.update { it.copy(appsScriptUrl = defaultUrl, loginError = null) }
            viewModelScope.launch { prefsStore.saveAppsScriptUrl(defaultUrl) }
            return null
        }
        val validated = AppsScriptBackendClient.validateBackendUrl(trimmed)
            ?: return "URL must be a valid public https:// Google Apps Script Web App URL (ending in /exec)."
        _uiState.update { it.copy(appsScriptUrl = validated, loginError = null) }
        viewModelScope.launch {
            prefsStore.saveAppsScriptUrl(validated)
        }
        if (_uiState.value.isAdmin && !_uiState.value.adminSecret.isNullOrBlank()) {
            refreshAdminUsers(silent = true)
        }
        refreshGoldMacroNews(silent = true)
        return null
    }

    fun login(usernameInput: String, passwordInput: String) {
        val trimmedUser = usernameInput.trim()
        val trimmedPassword = passwordInput.trim()
        if (trimmedUser.isBlank() || trimmedPassword.isBlank()) {
            _uiState.update { it.copy(loginError = EMPTY_CREDENTIALS_BILINGUAL_MSG) }
            return
        }

        val state = _uiState.value
        val backendUrl = state.effectiveBackendUrl
        if (backendUrl.isBlank()) {
            _uiState.update { it.copy(loginError = MISSING_BACKEND_URL_BILINGUAL_MSG) }
            return
        }

        if (state.isLoggingIn) return

        loginJob?.cancel()
        loginJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            try {
                val auth = backendClient.login(
                    backendUrl = backendUrl,
                    username = trimmedUser,
                    password = trimmedPassword
                )

                val nowMs = System.currentTimeMillis()
                val todayGmt7 = AuthTimeUtils.todayGmt7Date(nowMs)

                if (auth.status == AccountStatus.DISABLED) {
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = DISABLED_ACCOUNT_BILINGUAL_MSG
                        )
                    }
                    return@launch
                }

                if (auth.role != UserRole.ADMIN &&
                    (auth.status == AccountStatus.EXPIRED || (auth.expiresAtMs != null && nowMs > auth.expiresAtMs))
                ) {
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = EXPIRED_ACCOUNT_BILINGUAL_MSG
                        )
                    }
                    return@launch
                }

                val isAdminRole = auth.role == UserRole.ADMIN
                val loggedInAccount = TerminalAccount(
                    username = auth.username,
                    password = trimmedPassword,
                    role = auth.role,
                    dailyLimit = if (isAdminRole) null else (auth.dailyLimit ?: DEFAULT_USER_DAILY_LIMIT),
                    usedToday = if (isAdminRole) 0 else auth.usedToday.coerceAtLeast(0),
                    lastResetDate = todayGmt7,
                    firstLoginAt = auth.firstLoginAtMs ?: if (isAdminRole) null else nowMs,
                    expiresAt = if (isAdminRole) null else auth.expiresAtMs,
                    status = AccountStatus.ACTIVE
                )

                val latestState = _uiState.value
                val existingList = latestState.accounts
                val updatedAccounts = if (existingList.any { it.username.equals(loggedInAccount.username, ignoreCase = true) }) {
                    existingList.map { acc ->
                        if (acc.username.equals(loggedInAccount.username, ignoreCase = true)) {
                            loggedInAccount
                        } else acc
                    }
                } else {
                    listOf(loggedInAccount) + existingList
                }

                val activeDeviceId = latestState.deviceId.ifBlank { SecurityCryptoVault.generateDeviceId() }
                // Strict role separation: adminSecret is ONLY stored when server returns role === "admin"
                val safeAdminSecret = if (isAdminRole) auth.adminSecret else null
                val newSession = SecureSessionRecord(
                    username = loggedInAccount.username,
                    role = loggedInAccount.role,
                    sessionToken = auth.sessionToken ?: SecurityCryptoVault.generateSessionToken(),
                    deviceId = activeDeviceId,
                    adminSecret = safeAdminSecret,
                    sessionPassword = trimmedPassword
                )

                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        accounts = updatedAccounts,
                        currentUser = loggedInAccount,
                        deviceId = activeDeviceId,
                        sessionToken = newSession.sessionToken,
                        sessionPassword = trimmedPassword,
                        adminSecret = safeAdminSecret,
                        adminSyncError = null,
                        loginError = null,
                        activeTab = TerminalNavTab.CHART,
                        showAdminPanel = false,
                        todayGmt7Date = todayGmt7,
                        analysisState = AnalysisUiState.Idle,
                        signalHistory = emptyList(),
                        customNotes = "",
                        chartBitmap = null,
                        chartMetaLabel = null,
                        lastSignalWasCached = false
                    )
                }

                prefsStore.saveAccountsAndSession(updatedAccounts, newSession)

                // Immediately sync live Gold macro news & Admin user list from backend
                refreshGoldMacroNews(silent = true)
                if (isAdminRole && !safeAdminSecret.isNullOrBlank()) {
                    hasSyncedAdminOnStartup = true
                    refreshAdminUsers(silent = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppsScriptBackendException) {
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginError = e.message
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Apps Script login failed", e)
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginError = "Connection error: Unable to reach Apps Script backend. Please check your internet or /exec URL."
                    )
                }
            }
        }
    }

    fun logout() {
        loginJob?.cancel()
        adminSyncJob?.cancel()
        analysisJob?.cancel()
        cooldownJob?.cancel()
        hasSyncedAdminOnStartup = false
        _uiState.update {
            it.copy(
                currentUser = null,
                sessionToken = null,
                sessionPassword = null,
                adminSecret = null,
                isLoggingIn = false,
                isAdminSyncing = false,
                adminSyncError = null,
                activeTab = TerminalNavTab.CHART,
                showAdminPanel = false,
                loginError = null,
                scanCooldownSeconds = 0,
                lastSignalWasCached = false,
                analysisState = AnalysisUiState.Idle,
                signalHistory = emptyList(),
                customNotes = "",
                chartBitmap = null,
                chartMetaLabel = null
            )
        }
        viewModelScope.launch {
            prefsStore.setSession(null)
        }
    }

    private fun expireAndForceLogout(username: String) {
        loginJob?.cancel()
        adminSyncJob?.cancel()
        analysisJob?.cancel()
        cooldownJob?.cancel()
        val updatedAccounts = _uiState.value.accounts.map { acc ->
            if (acc.username == username) acc.copy(status = AccountStatus.EXPIRED) else acc
        }
        _uiState.update {
            it.copy(
                accounts = updatedAccounts,
                currentUser = null,
                sessionToken = null,
                adminSecret = null,
                activeTab = TerminalNavTab.CHART,
                showAdminPanel = false,
                scanCooldownSeconds = 0,
                lastSignalWasCached = false,
                analysisState = AnalysisUiState.Idle,
                signalHistory = emptyList(),
                customNotes = "",
                chartBitmap = null,
                chartMetaLabel = null,
                loginError = EXPIRED_ACCOUNT_BILINGUAL_MSG
            )
        }
        viewModelScope.launch {
            prefsStore.saveAccountsAndSession(updatedAccounts, null)
        }
    }

    fun openAdminPanel() {
        selectTab(TerminalNavTab.ADMIN)
    }

    fun closeAdminPanel() {
        selectTab(TerminalNavTab.CHART)
    }

    fun refreshAdminUsers(silent: Boolean = false) {
        val state = _uiState.value
        val secret = state.adminSecret
        val backendUrl = state.effectiveBackendUrl
        if (!state.isAdmin || secret.isNullOrBlank() || backendUrl.isBlank()) {
            if (state.isAdmin && secret.isNullOrBlank()) {
                _uiState.update {
                    it.copy(adminSyncError = "Admin token missing. Please sign out and sign in as Admin again.")
                }
            }
            return
        }

        adminSyncJob?.cancel()
        adminSyncJob = viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isAdminSyncing = true, adminSyncError = null) }
            }
            try {
                val liveUsers = backendClient.adminListUsers(
                    backendUrl = backendUrl,
                    adminSecret = secret
                )
                val activeAdmin = _uiState.value.currentUser
                val merged = if (activeAdmin != null && liveUsers.none { it.username.equals(activeAdmin.username, ignoreCase = true) }) {
                    listOf(activeAdmin) + liveUsers
                } else {
                    liveUsers
                }
                _uiState.update {
                    it.copy(
                        accounts = merged,
                        isAdminSyncing = false,
                        adminSyncError = null,
                        todayGmt7Date = AuthTimeUtils.todayGmt7Date()
                    )
                }
                prefsStore.saveAccounts(merged)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync live users via admin_listUsers", e)
                _uiState.update {
                    it.copy(
                        isAdminSyncing = false,
                        adminSyncError = e.message ?: "Failed to load live users from backend."
                    )
                }
            }
        }
    }

    fun adminCreateUser(
        newUsername: String,
        newPassword: String,
        dailyLimit: Int,
        expiresAt: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val state = _uiState.value
        val secret = state.adminSecret
        val backendUrl = state.effectiveBackendUrl
        if (!state.isAdmin || secret.isNullOrBlank()) {
            onResult(false, "Admin authorization required.")
            return
        }
        val cleanUser = newUsername.trim()
        val cleanPass = newPassword.trim()
        if (cleanUser.length < 3 || cleanPass.length < 4) {
            onResult(false, "Username (3+ chars) and Password (4+ chars) required.")
            return
        }
        if (backendUrl.isBlank()) {
            onResult(false, "Backend URL is not configured.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAdminSyncing = true, adminSyncError = null) }
            try {
                val msg = backendClient.adminCreateUser(
                    backendUrl = backendUrl,
                    adminSecret = secret,
                    newUsername = cleanUser,
                    newPassword = cleanPass,
                    dailyLimit = dailyLimit,
                    expiresAt = expiresAt
                )
                onResult(true, msg)
                refreshAdminUsers(silent = false)
            } catch (e: Exception) {
                _uiState.update { it.copy(isAdminSyncing = false, adminSyncError = e.message) }
                onResult(false, e.message ?: "Failed to create user.")
            }
        }
    }

    fun adminUpdateUser(
        targetUsername: String,
        newUsername: String? = null,
        newPassword: String? = null,
        dailyLimit: Int? = null,
        active: Boolean? = null,
        expiresAt: String? = null,
        resetQuota: Boolean = false,
        onResult: ((success: Boolean, message: String) -> Unit)? = null
    ) {
        val state = _uiState.value
        val secret = state.adminSecret
        val backendUrl = state.effectiveBackendUrl
        if (!state.isAdmin || secret.isNullOrBlank()) {
            onResult?.invoke(false, "Admin authorization required.")
            return
        }
        if (backendUrl.isBlank()) {
            onResult?.invoke(false, "Backend URL is not configured.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAdminSyncing = true, adminSyncError = null) }
            try {
                val msg = backendClient.adminUpdateUser(
                    backendUrl = backendUrl,
                    adminSecret = secret,
                    targetUsername = targetUsername,
                    newUsername = newUsername?.takeIf { it.isNotBlank() },
                    newPassword = newPassword?.takeIf { it.isNotBlank() },
                    dailyLimit = dailyLimit,
                    active = active,
                    expiresAt = expiresAt,
                    resetQuota = resetQuota
                )
                onResult?.invoke(true, msg)
                refreshAdminUsers(silent = false)
            } catch (e: Exception) {
                _uiState.update { it.copy(isAdminSyncing = false, adminSyncError = e.message) }
                onResult?.invoke(false, e.message ?: "Failed to update user.")
            }
        }
    }

    fun adminDeleteUser(
        targetUsername: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val state = _uiState.value
        val secret = state.adminSecret
        val backendUrl = state.effectiveBackendUrl
        if (!state.isAdmin || secret.isNullOrBlank()) {
            onResult(false, "Admin authorization required.")
            return
        }
        if (backendUrl.isBlank()) {
            onResult(false, "Backend URL is not configured.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAdminSyncing = true, adminSyncError = null) }
            try {
                val msg = backendClient.adminDeleteUser(
                    backendUrl = backendUrl,
                    adminSecret = secret,
                    targetUsername = targetUsername
                )
                onResult(true, msg)
                refreshAdminUsers(silent = false)
            } catch (e: Exception) {
                _uiState.update { it.copy(isAdminSyncing = false, adminSyncError = e.message) }
                onResult(false, e.message ?: "Failed to delete user.")
            }
        }
    }

    fun adminRenewUser30Days(targetUsername: String, onResult: ((Boolean, String) -> Unit)? = null) {
        if (!_uiState.value.isAdmin) return
        val newExpiresIso = AppsScriptBackendClient.formatExpiresAtIsoDate(
            System.currentTimeMillis() + THIRTY_DAYS_MS
        )
        adminUpdateUser(
            targetUsername = targetUsername,
            active = true,
            expiresAt = newExpiresIso,
            resetQuota = false,
            onResult = onResult
        )
    }

    fun adminResetUserDailyQuota(targetUsername: String, onResult: ((Boolean, String) -> Unit)? = null) {
        if (!_uiState.value.isAdmin) return
        adminUpdateUser(
            targetUsername = targetUsername,
            resetQuota = true,
            onResult = onResult
        )
    }

    fun adminToggleUserStatus(targetUsername: String, onResult: ((Boolean, String) -> Unit)? = null) {
        if (!_uiState.value.isAdmin) return
        val existing = _uiState.value.accounts.firstOrNull { it.username == targetUsername }
        val nextActive = existing?.status == AccountStatus.DISABLED
        adminUpdateUser(
            targetUsername = targetUsername,
            active = nextActive,
            resetQuota = false,
            onResult = onResult
        )
    }

    private fun startAutoRefreshLoop() {
        viewModelScope.launch {
            refreshMarketData(silent = false, forceFullMatrix = true)
            // Warm up quick-pill symbols in background after initial XAUUSD load for instant 0ms chart switches
            launch(Dispatchers.IO) {
                delay(1_200L)
                TradingSymbol.chartQuickPills
                    .filter { it != _uiState.value.selectedSymbol }
                    .forEach { sym ->
                        if (isAppInForeground && !snapshotCache.containsKey(sym)) {
                            marketRepository.fetchFastSnapshot(sym, Timeframe.M15).onSuccess { snap ->
                                snapshotCache[sym] = mergeSnapshots(snapshotCache[sym], snap)
                            }
                            delay(250L)
                        }
                    }
            }
            while (isActive) {
                val stateNow = _uiState.value
                val intervalMs = if (stateNow.activeTab == TerminalNavTab.CHART) {
                    CHART_HISTORY_RESYNC_MS
                } else {
                    BACKGROUND_REFRESH_INTERVAL_MS
                }
                delay(intervalMs)
                val current = _uiState.value
                if (isAppInForeground &&
                    current.currentUser != null &&
                    current.marketSnapshot?.isManualOverride != true &&
                    !current.isLoadingMarket &&
                    (current.activeTab == TerminalNavTab.CHART || current.activeTab == TerminalNavTab.AI_SIGNAL)
                ) {
                    refreshMarketData(silent = true, forceFullMatrix = false)
                }
            }
        }
    }

    /**
     * Ultra-fast 1.5s–2.0s real-time tick stream driving the native Pro chart's active rightmost
     * candle body, wick, automatic timeframe rollover, live EMA/BB recalculation, and flash indicator.
     */
    private fun startLiveTickStreamLoop() {
        viewModelScope.launch {
            while (isActive) {
                val current = _uiState.value
                val symbol = current.selectedSymbol
                val intervalMs = when (symbol) {
                    TradingSymbol.BTCUSD, TradingSymbol.ETHUSD, TradingSymbol.XAUT -> CRYPTO_TICK_INTERVAL_MS
                    else -> SPOT_CFD_TICK_INTERVAL_MS
                }
                delay(intervalMs)

                val stateAfterDelay = _uiState.value
                val snapshot = stateAfterDelay.marketSnapshot
                val hasActivePlanOnSymbol = stateAfterDelay.armedTradePlan?.let {
                    it.symbol == stateAfterDelay.selectedSymbol && it.isLiveAndMonitoring
                } == true
                if (!isAppInForeground ||
                    stateAfterDelay.currentUser == null ||
                    (stateAfterDelay.activeTab != TerminalNavTab.CHART && !hasActivePlanOnSymbol) ||
                    snapshot == null ||
                    snapshot.isManualOverride ||
                    snapshot.symbol != stateAfterDelay.selectedSymbol
                ) {
                    continue
                }

                val activeSymbol = stateAfterDelay.selectedSymbol
                val tick = marketRepository.fetchUltraFastLiveTick(activeSymbol) ?: continue

                // Verify symbol didn't switch while tick was in flight
                val latestState = _uiState.value
                val latestSnap = latestState.marketSnapshot
                if (latestState.selectedSymbol != activeSymbol ||
                    latestSnap == null ||
                    latestSnap.isManualOverride
                ) {
                    continue
                }

                val prevPrice = latestSnap.currentPrice
                val tickDir = when {
                    tick.price > prevPrice -> 1
                    tick.price < prevPrice -> -1
                    else -> 0
                }
                val mutatedSnapshot = applyLiveTickToSnapshot(
                    snapshot = latestSnap,
                    tick = tick,
                    activeTf = latestState.selectedTimeframe
                )
                snapshotCache[activeSymbol] = mutatedSnapshot
                _uiState.update { st ->
                    if (st.selectedSymbol == activeSymbol) {
                        st.copy(
                            marketSnapshot = mutatedSnapshot,
                            priceTickDirection = if (tickDir != 0) tickDir else st.priceTickDirection,
                            lastTickEpochMs = tick.timestampMs
                        )
                    } else st
                }
                evaluateArmedTradePlan(mutatedSnapshot, tick.timestampMs)
            }
        }
    }

    private fun applyLiveTickToSnapshot(
        snapshot: MarketSnapshot,
        tick: LivePriceTick,
        activeTf: Timeframe
    ): MarketSnapshot {
        val nowMs = tick.timestampMs
        val newPrice = tick.price
        val updatedCandlesByTf = snapshot.candlesByTimeframe.mapValues { (tf, candles) ->
            if (candles.isEmpty()) {
                candles
            } else {
                val last = candles.last()
                val bucketStartMs = (nowMs / tf.durationMs) * tf.durationMs
                val shouldRollOver = last.openTimeMs < bucketStartMs && (nowMs - last.openTimeMs) >= tf.durationMs
                if (shouldRollOver) {
                    val openPrice = last.close
                    val rolled = OhlcCandle(
                        openTimeMs = bucketStartMs,
                        open = openPrice,
                        high = max(openPrice, newPrice),
                        low = minOf(openPrice, newPrice),
                        close = newPrice
                    )
                    val appended = candles + rolled
                    if (appended.size > 260) appended.takeLast(260) else appended
                } else {
                    val mutatedLast = last.copy(
                        close = newPrice,
                        high = max(last.high, newPrice),
                        low = minOf(last.low, newPrice)
                    )
                    candles.dropLast(1) + mutatedLast
                }
            }
        }

        val activeCandles = updatedCandlesByTf[activeTf]
        val updatedIndicators = if (activeCandles != null && activeCandles.isNotEmpty()) {
            val freshInd = IndicatorCalculator.calculate(activeTf, activeCandles)
            if (freshInd != null) {
                snapshot.indicatorsByTimeframe + (activeTf to freshInd)
            } else snapshot.indicatorsByTimeframe
        } else {
            snapshot.indicatorsByTimeframe
        }

        val nextHigh = maxOf(snapshot.dailyHigh, tick.dailyHigh ?: newPrice, newPrice)
        val nextLow = minOf(snapshot.dailyLow, tick.dailyLow ?: newPrice, newPrice)

        return snapshot.copy(
            currentPrice = newPrice,
            change24hPercent = tick.changePercent ?: snapshot.change24hPercent,
            dailyHigh = nextHigh,
            dailyLow = nextLow,
            candlesByTimeframe = updatedCandlesByTf,
            indicatorsByTimeframe = updatedIndicators,
            lastUpdatedGmt7 = TradingSessionCalculator.now().clockTimeGmt7,
            isLiveFeed = true
        )
    }

    fun toggleTheme() {
        val nextDark = !_uiState.value.isDarkTheme
        _uiState.update { it.copy(isDarkTheme = nextDark) }
        viewModelScope.launch { prefsStore.setDarkTheme(nextDark) }
    }

    fun toggleLiveFx() {
        val nextLiveFx = !_uiState.value.isLiveFxEnabled
        _uiState.update { it.copy(isLiveFxEnabled = nextLiveFx) }
        viewModelScope.launch { prefsStore.setLiveFxEnabled(nextLiveFx) }
    }

    fun setUiLanguage(language: UiLanguage) {
        if (_uiState.value.uiLanguage == language) return
        _uiState.update { it.copy(uiLanguage = language) }
        viewModelScope.launch { prefsStore.setUiLanguage(language) }
    }

    fun setSignalLanguage(language: SignalOutputLanguage) {
        if (_uiState.value.signalLanguage == language) return
        _uiState.update { it.copy(signalLanguage = language) }
        viewModelScope.launch { prefsStore.setSignalLanguage(language) }
    }

    fun toggleChartVisibility() {
        _uiState.update { it.copy(isChartVisible = !it.isChartVisible) }
    }

    fun selectChartSymbol(symbol: TradingSymbol) {
        if (_uiState.value.chartSymbol == symbol && _uiState.value.selectedSymbol == symbol) return
        selectSymbol(symbol)
    }

    fun selectSymbol(symbol: TradingSymbol) {
        if (_uiState.value.selectedSymbol == symbol && _uiState.value.chartSymbol == symbol) return
        val cached = snapshotCache[symbol]
        _uiState.update {
            it.copy(
                selectedSymbol = symbol,
                chartSymbol = symbol,
                calcSymbol = if (it.calcPrefillSourceLabel == null) symbol else it.calcSymbol,
                marketSnapshot = cached,
                marketError = null,
                exnessOverrideInput = ""
            )
        }
        refreshMarketData(silent = cached != null, forceFullMatrix = false)
    }

    fun selectTimeframe(timeframe: Timeframe) {
        val current = _uiState.value
        _uiState.update {
            it.copy(
                selectedTimeframe = timeframe,
                indicatorTab = timeframe
            )
        }
        val cached = snapshotCache[current.selectedSymbol]
        if (cached == null || cached.candlesFor(timeframe).isEmpty()) {
            refreshMarketData(silent = cached != null, forceFullMatrix = false)
        }
    }

    fun selectIndicatorTab(timeframe: Timeframe) {
        _uiState.update { it.copy(indicatorTab = timeframe) }
    }

    fun toggleMtfConfluence(enabled: Boolean) {
        _uiState.update { it.copy(multiTimeframeConfluence = enabled) }
        viewModelScope.launch { prefsStore.setMtfConfluence(enabled) }
    }

    fun selectStrategyFocus(focus: StrategyFocus) {
        _uiState.update { it.copy(selectedStrategyFocus = focus) }
    }

    fun updateExnessOverrideInput(value: String) {
        _uiState.update { it.copy(exnessOverrideInput = value) }
    }

    fun applyQuickMt5PriceSync(rawPrice: String) {
        applyManualPrice(priceInput = rawPrice, highInput = "", lowInput = "")
    }

    fun clearMt5PriceOverride() {
        val sym = _uiState.value.selectedSymbol
        snapshotCache.remove(sym)
        _uiState.update {
            it.copy(
                exnessOverrideInput = "",
                marketSnapshot = it.marketSnapshot?.copy(isManualOverride = false)
            )
        }
        refreshMarketData(silent = false, forceFullMatrix = true)
    }

    fun toggleAutoClearChart(enabled: Boolean) {
        _uiState.update { it.copy(autoClearChart = enabled) }
        viewModelScope.launch { prefsStore.setAutoClearChart(enabled) }
    }

    fun refreshMarketData(silent: Boolean = false, forceFullMatrix: Boolean = !silent) {
        val symbol = _uiState.value.selectedSymbol
        val activeTf = _uiState.value.selectedTimeframe
        marketFetchJob?.cancel()
        marketFetchJob = viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLoadingMarket = true, marketError = null) }
            }

            // Stage 1: Ultra-fast single-timeframe quote + candles (~250ms)
            val fastResult = marketRepository.fetchFastSnapshot(symbol, activeTf)
            fastResult.onSuccess { fastSnap ->
                val merged = mergeSnapshots(snapshotCache[symbol], fastSnap)
                snapshotCache[symbol] = merged
                if (_uiState.value.selectedSymbol == symbol) {
                    _uiState.update {
                        it.copy(
                            marketSnapshot = merged,
                            isLoadingMarket = false,
                            marketError = null
                        )
                    }
                    evaluateArmedTradePlan(merged, System.currentTimeMillis())
                }
            }

            // Stage 2: Full M1–D1 multi-timeframe matrix sync only when needed or every 60s
            val nowMs = System.currentTimeMillis()
            val lastFullMs = lastFullMatrixSyncMs[symbol] ?: 0L
            val cachedMatrixSize = snapshotCache[symbol]?.indicatorsByTimeframe?.size ?: 0
            val needsFullMatrix = forceFullMatrix || cachedMatrixSize < 4 || (nowMs - lastFullMs >= 60_000L)

            if (!needsFullMatrix) {
                if (_uiState.value.selectedSymbol == symbol && _uiState.value.isLoadingMarket) {
                    _uiState.update { it.copy(isLoadingMarket = false) }
                }
                return@launch
            }

            val fullResult = marketRepository.fetchMarketSnapshot(symbol)
            fullResult.fold(
                onSuccess = { fullSnapshot ->
                    lastFullMatrixSyncMs[symbol] = System.currentTimeMillis()
                    snapshotCache[symbol] = fullSnapshot
                    if (_uiState.value.selectedSymbol == symbol) {
                        _uiState.update {
                            it.copy(
                                marketSnapshot = fullSnapshot,
                                isLoadingMarket = false,
                                marketError = null
                            )
                        }
                        evaluateArmedTradePlan(fullSnapshot, System.currentTimeMillis())
                    }
                },
                onFailure = { error ->
                    Log.w(TAG, "Market fetch failed for ${symbol.displayName}", error)
                    if (_uiState.value.selectedSymbol == symbol) {
                        _uiState.update {
                            it.copy(
                                isLoadingMarket = false,
                                marketError = if (it.marketSnapshot == null) {
                                    error.localizedMessage ?: "Live market feed unavailable."
                                } else null
                            )
                        }
                    }
                }
            )
        }
    }

    private fun mergeSnapshots(old: MarketSnapshot?, fresh: MarketSnapshot): MarketSnapshot {
        if (old == null || old.symbol != fresh.symbol) return fresh
        return fresh.copy(
            indicatorsByTimeframe = old.indicatorsByTimeframe + fresh.indicatorsByTimeframe,
            candlesByTimeframe = old.candlesByTimeframe + fresh.candlesByTimeframe
        )
    }

    fun openManualPriceDialog() {
        _uiState.update { it.copy(showManualPriceDialog = true) }
    }

    fun dismissManualPriceDialog() {
        _uiState.update { it.copy(showManualPriceDialog = false) }
    }

    fun applyManualPrice(priceInput: String, highInput: String, lowInput: String) {
        val parsedPrice = priceInput.replace(",", "").trim().toDoubleOrNull() ?: return
        if (parsedPrice <= 0.0) return

        val state = _uiState.value
        val existing = state.marketSnapshot
        val parsedHigh = highInput.replace(",", "").trim().toDoubleOrNull()
            ?: existing?.dailyHigh?.let { max(it, parsedPrice) }
            ?: parsedPrice
        val parsedLow = lowInput.replace(",", "").trim().toDoubleOrNull()
            ?: existing?.dailyLow?.let { minOf(it, parsedPrice) }
            ?: parsedPrice

        val updatedSnapshot = MarketSnapshot(
            symbol = state.selectedSymbol,
            currentPrice = parsedPrice,
            change24hPercent = existing?.change24hPercent ?: 0.0,
            dailyHigh = max(parsedHigh, parsedPrice),
            dailyLow = minOf(parsedLow, parsedPrice),
            indicatorsByTimeframe = existing?.indicatorsByTimeframe ?: emptyMap(),
            candlesByTimeframe = existing?.candlesByTimeframe ?: emptyMap(),
            sourceLabel = "Exness MT5 Manual Quote",
            lastUpdatedGmt7 = TradingSessionCalculator.now().clockTimeGmt7,
            isManualOverride = true,
            isLiveFeed = false
        )
        snapshotCache[state.selectedSymbol] = updatedSnapshot

        _uiState.update {
            it.copy(
                marketSnapshot = updatedSnapshot,
                exnessOverrideInput = state.selectedSymbol.formatRawNumber(parsedPrice),
                marketError = null,
                showManualPriceDialog = false
            )
        }
    }

    fun updateCustomNotes(notes: String) {
        _uiState.update { it.copy(customNotes = notes) }
    }

    fun applyQuickPromptChip(snippet: String) {
        _uiState.update { current ->
            val updated = if (current.customNotes.isBlank()) {
                snippet
            } else if (current.customNotes.contains(snippet, ignoreCase = true)) {
                current.customNotes
            } else {
                "${current.customNotes.trim()} · $snippet"
            }
            current.copy(customNotes = updated)
        }
    }

    fun attachChartFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                decodeAndCompressChart(contentResolver, uri)
            }
            if (result != null) {
                val (bitmap, sizeKb) = result
                _uiState.update {
                    it.copy(
                        chartBitmap = bitmap,
                        chartMetaLabel = "${bitmap.width}×${bitmap.height}px · ${sizeKb}KB JPEG"
                    )
                }
            }
        }
    }

    fun clearChartImage() {
        _uiState.update { it.copy(chartBitmap = null, chartMetaLabel = null) }
    }

    private fun startScanCooldown(seconds: Int) {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _uiState.update { it.copy(scanCooldownSeconds = remaining) }
                delay(1_000L)
            }
            _uiState.update { it.copy(scanCooldownSeconds = 0) }
        }
    }

    private fun buildSignalCacheKey(state: TerminalUiState, isMarketClosed: Boolean): String =
        "${state.selectedSymbol.name}|${state.selectedTimeframe.code}|${state.signalLanguage.code}|" +
            "${state.multiTimeframeConfluence}|${state.selectedStrategyFocus.code}|${state.exnessOverrideInput.trim()}|${state.customNotes.trim()}|$isMarketClosed"

    fun generateAiSignal() {
        val nowMs = System.currentTimeMillis()
        val state = _uiState.value
        if (state.isGenerating || state.scanCooldownSeconds > 0 || nowMs - lastGenerateTapMs < 800L) return

        val activeUser = state.currentUser ?: return
        val todayGmt7 = AuthTimeUtils.todayGmt7Date(nowMs)

        // Anti-clock-rollback enforcement before firing any AI scan
        val clockAudit = SecurityIntegrityGuard.auditClockRollback(
            anchorWallMs = lastClockAnchorWallMs,
            anchorElapsedMs = lastClockAnchorElapsedMs,
            nowWallMs = nowMs
        )
        if (clockAudit.isTampered && !activeUser.isAdmin) {
            _uiState.update {
                it.copy(
                    isClockTampered = true,
                    analysisState = AnalysisUiState.Error(
                        TerminalStrings.forLanguage(state.uiLanguage).clockTamperWarning
                    )
                )
            }
            return
        }

        // Strict pre-scan enforcement: disabled check, 30-day expiration check, and 20/day GMT+7 quota check
        if (!activeUser.isAdmin) {
            if (activeUser.status == AccountStatus.DISABLED) {
                _uiState.update {
                    it.copy(
                        currentUser = null,
                        sessionToken = null,
                        loginError = DISABLED_ACCOUNT_BILINGUAL_MSG
                    )
                }
                viewModelScope.launch { prefsStore.setSession(null) }
                return
            }
            if (activeUser.status == AccountStatus.EXPIRED || activeUser.isExpiredAt(nowMs)) {
                expireAndForceLogout(activeUser.username)
                return
            }
            val used = activeUser.effectiveUsedToday(todayGmt7)
            val limit = activeUser.dailyLimit ?: DEFAULT_USER_DAILY_LIMIT
            if (used >= limit) {
                _uiState.update {
                    it.copy(
                        todayGmt7Date = todayGmt7,
                        analysisState = AnalysisUiState.Error(
                            TerminalStrings.forLanguage(state.uiLanguage).dailyLimitReachedNotice
                        )
                    )
                }
                return
            }
        }

        lastGenerateTapMs = nowMs

        // Deduct 1 daily signal immediately for normal members (refunded automatically if network fails)
        var quotaDeductedForUsername: String? = null
        if (!activeUser.isAdmin) {
            val nextUsed = activeUser.effectiveUsedToday(todayGmt7) + 1
            val updatedAccounts = state.accounts.map { acc ->
                if (acc.username == activeUser.username) {
                    acc.copy(usedToday = nextUsed, lastResetDate = todayGmt7)
                } else acc
            }
            val updatedUser = updatedAccounts.firstOrNull { it.username == activeUser.username }
            quotaDeductedForUsername = activeUser.username
            _uiState.update {
                it.copy(
                    todayGmt7Date = todayGmt7,
                    accounts = updatedAccounts,
                    currentUser = updatedUser ?: it.currentUser
                )
            }
            viewModelScope.launch { prefsStore.saveAccounts(updatedAccounts) }
        }

        fun refundQuotaIfNeeded() {
            val targetName = quotaDeductedForUsername ?: return
            quotaDeductedForUsername = null
            val latest = _uiState.value
            val refundedAccounts = latest.accounts.map { acc ->
                if (acc.username == targetName && !acc.isAdmin && acc.lastResetDate == todayGmt7) {
                    acc.copy(usedToday = (acc.usedToday - 1).coerceAtLeast(0))
                } else acc
            }
            val refundedUser = refundedAccounts.firstOrNull { it.username == targetName }
            _uiState.update {
                it.copy(
                    accounts = refundedAccounts,
                    currentUser = if (it.currentUser?.username == targetName) refundedUser else it.currentUser
                )
            }
            viewModelScope.launch { prefsStore.saveAccounts(refundedAccounts) }
        }

        val cooldownSecs = if (activeUser.isAdmin) ADMIN_SCAN_COOLDOWN_SECONDS else USER_SCAN_COOLDOWN_SECONDS
        val currentMarketStatus = TradingSessionCalculator.marketStatusFor(state.selectedSymbol, nowMs)
        val isMarketClosed = !currentMarketStatus.isOpen
        val closedReopenLabel = currentMarketStatus.opensAtLabelEn

        // 120-Second In-Memory AI Signal Cache (< 0.1s instant response when no screenshot is attached)
        val cacheKey = if (state.chartBitmap == null) buildSignalCacheKey(state, isMarketClosed) else null
        val cachedEntry = cacheKey?.let { aiSignalCache[it] }
        if (cachedEntry != null && (nowMs - cachedEntry.cachedAtMs) <= AI_SIGNAL_CACHE_TTL_MS) {
            val cleanedText = cachedEntry.rawText
                .replace(Regex("\\s*\\(@Ai_Xauusdtbot\\)", RegexOption.IGNORE_CASE), "")
                .replace(Regex("@Ai_Xauusdtbot", RegexOption.IGNORE_CASE), "")
            val currentSessionNow = TradingSessionCalculator.now()
            val (rawCard, body) = SignalParser.parse(
                rawOutput = cleanedText,
                isMarketClosed = isMarketClosed,
                reopenLabelEn = closedReopenLabel
            )
            val card = rawCard?.let {
                InstitutionalSetupAnalyzer.enrichParsedCard(
                    card = it,
                    symbol = state.selectedSymbol,
                    timeframe = state.selectedTimeframe,
                    marketSnapshot = state.marketSnapshot,
                    sessionInfo = currentSessionNow,
                    goldMacroSnapshot = state.goldMacroSnapshot,
                    strategyFocus = state.selectedStrategyFocus
                )
            }
            val completedTime = currentSessionNow.clockTimeGmt7

            val autoPlan = state.marketSnapshot?.let { snap ->
                TradePlanEngine.buildPendingTradePlan(
                    symbol = state.selectedSymbol,
                    timeframe = state.selectedTimeframe,
                    snapshot = snap,
                    parsedCard = card,
                    nowMs = currentSessionNow.epochMs,
                    autoRechecksRemainingToday = remainingAutoRechecksFor(state.selectedSymbol)
                )
            }
            _uiState.update { current ->
                current.copy(
                    lastSignalWasCached = true,
                    armedTradePlan = autoPlan ?: current.armedTradePlan,
                    analysisState = AnalysisUiState.Success(
                        rawText = cleanedText,
                        parsedCard = card,
                        analysisBody = body,
                        generatedAtGmt7 = completedTime,
                        symbol = state.selectedSymbol,
                        timeframe = state.selectedTimeframe,
                        usedChartImage = false,
                        isPreOpenMarketClosed = isMarketClosed,
                        marketClosedReopenLabel = closedReopenLabel
                    )
                )
            }
            startScanCooldown(cooldownSecs)

            if (card != null && _uiState.value.currentUser?.username == activeUser.username) {
                val entry = SignalHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    timestampGmt7 = completedTime,
                    symbol = state.selectedSymbol.displayName,
                    timeframe = state.selectedTimeframe.code,
                    direction = card.direction,
                    headerLine = card.headerLine,
                    actionLine = card.actionLine,
                    stopLossLine = card.stopLossLine,
                    tp1Line = card.tp1Line,
                    tp2Line = card.tp2Line,
                    confidencePercent = card.confidencePercent,
                    riskRewardRatio = card.riskRewardRatio,
                    copyableSignalText = card.copyableSignalText,
                    outcome = SignalOutcome.PENDING,
                    isPreOpenSetup = isMarketClosed
                )
                val updatedHistory = (listOf(entry) + _uiState.value.signalHistory).take(MAX_HISTORY_PER_USER)
                _uiState.update { it.copy(signalHistory = updatedHistory) }
                viewModelScope.launch { prefsStore.saveHistory(activeUser.username, updatedHistory) }
            }
            return
        }

        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    lastSignalWasCached = false,
                    analysisState = AnalysisUiState.Loading
                )
            }
            try {
                val freshSession = TradingSessionCalculator.now()
                val freshMarketStatus = TradingSessionCalculator.marketStatusFor(
                    state.selectedSymbol,
                    freshSession.epochMs
                )
                val closedNow = !freshMarketStatus.isOpen
                val reopenNowLabel = freshMarketStatus.opensAtLabelEn

                val backendUrl = state.effectiveBackendUrl
                if (backendUrl.isBlank()) {
                    throw AppsScriptBackendException(MISSING_BACKEND_URL_BILINGUAL_MSG)
                }

                val effectivePassword = state.sessionPassword?.takeIf { it.isNotBlank() }
                    ?: activeUser.password.takeIf { it.isNotBlank() }

                val signalResult = aiRepository.generateSignalViaAppsScript(
                    backendUrl = backendUrl,
                    username = activeUser.username,
                    password = effectivePassword,
                    role = activeUser.role,
                    sessionToken = state.sessionToken,
                    adminSecret = if (activeUser.isAdmin) state.adminSecret else null,
                    symbol = state.selectedSymbol,
                    timeframe = state.selectedTimeframe,
                    mtfConfluenceEnabled = state.multiTimeframeConfluence,
                    signalLanguage = state.signalLanguage,
                    sessionInfo = freshSession,
                    marketStatus = freshMarketStatus,
                    marketSnapshot = state.marketSnapshot,
                    exnessOverridePrice = state.exnessOverrideInput,
                    customNotes = state.customNotes,
                    chartBitmap = state.chartBitmap,
                    goldMacroSnapshot = state.goldMacroSnapshot,
                    strategyFocus = state.selectedStrategyFocus
                ) { accumulated ->
                    val (rawCard, body) = SignalParser.parse(
                        rawOutput = accumulated,
                        isMarketClosed = closedNow,
                        reopenLabelEn = reopenNowLabel
                    )
                    val card = rawCard?.let {
                        InstitutionalSetupAnalyzer.enrichParsedCard(
                            card = it,
                            symbol = state.selectedSymbol,
                            timeframe = state.selectedTimeframe,
                            marketSnapshot = state.marketSnapshot,
                            sessionInfo = freshSession,
                            goldMacroSnapshot = state.goldMacroSnapshot,
                            strategyFocus = state.selectedStrategyFocus
                        )
                    }
                    _uiState.update {
                        it.copy(
                            analysisState = AnalysisUiState.Streaming(
                                rawText = accumulated,
                                parsedCard = card,
                                analysisBody = body,
                                isPreOpenMarketClosed = closedNow,
                                marketClosedReopenLabel = reopenNowLabel
                            )
                        )
                    }
                }

                // Sync authoritative server quota if returned by Apps Script
                if (!activeUser.isAdmin &&
                    (signalResult.usedToday != null || signalResult.remainingQuota != null || signalResult.dailyLimit != null)
                ) {
                    val latest = _uiState.value
                    val syncedAccounts = latest.accounts.map { acc ->
                        if (acc.username.equals(activeUser.username, ignoreCase = true)) {
                            val lim = signalResult.dailyLimit ?: acc.dailyLimit ?: DEFAULT_USER_DAILY_LIMIT
                            val used = signalResult.usedToday
                                ?: signalResult.remainingQuota?.let { (lim - it).coerceAtLeast(0) }
                                ?: acc.usedToday
                            acc.copy(dailyLimit = lim, usedToday = used, lastResetDate = todayGmt7)
                        } else acc
                    }
                    val syncedUser = syncedAccounts.firstOrNull { it.username.equals(activeUser.username, ignoreCase = true) }
                    _uiState.update {
                        it.copy(
                            accounts = syncedAccounts,
                            currentUser = syncedUser ?: it.currentUser
                        )
                    }
                    viewModelScope.launch { prefsStore.saveAccounts(syncedAccounts) }
                }

                val fullText = signalResult.text
                if (fullText.isNotBlank()) {
                    if (cacheKey != null) {
                        aiSignalCache[cacheKey] = CachedSignalEntry(
                            rawText = fullText,
                            cachedAtMs = System.currentTimeMillis()
                        )
                    }
                    val completedSession = TradingSessionCalculator.now()
                    val (rawCard, body) = SignalParser.parse(
                        rawOutput = fullText,
                        isMarketClosed = closedNow,
                        reopenLabelEn = reopenNowLabel
                    )
                    val card = rawCard?.let {
                        InstitutionalSetupAnalyzer.enrichParsedCard(
                            card = it,
                            symbol = state.selectedSymbol,
                            timeframe = state.selectedTimeframe,
                            marketSnapshot = state.marketSnapshot,
                            sessionInfo = completedSession,
                            goldMacroSnapshot = state.goldMacroSnapshot,
                            strategyFocus = state.selectedStrategyFocus
                        )
                    }
                    val completedTime = completedSession.clockTimeGmt7
                    val autoPlan = state.marketSnapshot?.let { snap ->
                        TradePlanEngine.buildPendingTradePlan(
                            symbol = state.selectedSymbol,
                            timeframe = state.selectedTimeframe,
                            snapshot = snap,
                            parsedCard = card,
                            nowMs = completedSession.epochMs,
                            autoRechecksRemainingToday = remainingAutoRechecksFor(state.selectedSymbol)
                        )
                    }
                    _uiState.update { current ->
                        current.copy(
                            armedTradePlan = autoPlan ?: current.armedTradePlan,
                            analysisState = AnalysisUiState.Success(
                                rawText = fullText,
                                parsedCard = card,
                                analysisBody = body,
                                generatedAtGmt7 = completedTime,
                                symbol = state.selectedSymbol,
                                timeframe = state.selectedTimeframe,
                                usedChartImage = state.chartBitmap != null,
                                isPreOpenMarketClosed = closedNow,
                                marketClosedReopenLabel = reopenNowLabel
                            ),
                            chartBitmap = if (current.autoClearChart) null else current.chartBitmap,
                            chartMetaLabel = if (current.autoClearChart) null else current.chartMetaLabel
                        )
                    }
                    startScanCooldown(cooldownSecs)

                    if (card != null) {
                        val entry = SignalHistoryEntry(
                            id = UUID.randomUUID().toString(),
                            timestampGmt7 = completedTime,
                            symbol = state.selectedSymbol.displayName,
                            timeframe = state.selectedTimeframe.code,
                            direction = card.direction,
                            headerLine = card.headerLine,
                            actionLine = card.actionLine,
                            stopLossLine = card.stopLossLine,
                            tp1Line = card.tp1Line,
                            tp2Line = card.tp2Line,
                            confidencePercent = card.confidencePercent,
                            riskRewardRatio = card.riskRewardRatio,
                            copyableSignalText = card.copyableSignalText,
                            outcome = SignalOutcome.PENDING,
                            isPreOpenSetup = closedNow,
                            dateGmt7 = AuthTimeUtils.todayGmt7Date()
                        )
                        if (_uiState.value.currentUser?.username == activeUser.username) {
                            val updatedHistory = (listOf(entry) + _uiState.value.signalHistory)
                                .take(MAX_HISTORY_PER_USER)
                            _uiState.update { it.copy(signalHistory = updatedHistory) }
                            prefsStore.saveHistory(activeUser.username, updatedHistory)
                        }
                    }
                } else {
                    refundQuotaIfNeeded()
                    _uiState.update {
                        it.copy(
                            analysisState = AnalysisUiState.Error(
                                "AI engine returned an empty response. Please retry."
                            )
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                refundQuotaIfNeeded()
                Log.e(TAG, "AI signal generation timed out", e)
                _uiState.update {
                    it.copy(
                        analysisState = AnalysisUiState.Error(
                            "Scan timed out due to network latency. Please tap Retry Scan."
                        )
                    )
                }
            } catch (e: CancellationException) {
                refundQuotaIfNeeded()
                throw e
            } catch (e: AppsScriptBackendException) {
                refundQuotaIfNeeded()
                Log.w(TAG, "AI signal backend rejected request: ${e.message}")
                val friendly = if (e.isAuthFailure) {
                    if (state.uiLanguage == UiLanguage.KHMER) {
                        "ការផ្ទៀងផ្ទាត់គណនីផុតកំណត់ ឬពាក្យសម្ងាត់មិនត្រឹមត្រូវ — សូមចាកចេញ ហើយចូលគណនីម្តងទៀត។"
                    } else {
                        "Session verification expired or credentials changed — please sign out and sign in again."
                    }
                } else {
                    e.message
                }
                _uiState.update {
                    it.copy(analysisState = AnalysisUiState.Error(friendly))
                }
            } catch (e: Exception) {
                refundQuotaIfNeeded()
                Log.e(TAG, "AI signal generation failed", e)
                val friendly = e.localizedMessage
                    ?.takeUnless { it.contains("503") && it.length > 180 }
                    ?: "Institutional AI desk is busy. Please retry in a moment."
                _uiState.update {
                    it.copy(analysisState = AnalysisUiState.Error(friendly))
                }
            }
        }
    }

    fun updateHistoryOutcome(entryId: String, outcome: SignalOutcome) {
        val activeUsername = _uiState.value.currentUser?.username ?: return
        val today = AuthTimeUtils.todayGmt7Date()
        val updated = _uiState.value.signalHistory.map {
            if (it.id == entryId) {
                it.copy(
                    outcome = outcome,
                    dateGmt7 = it.dateGmt7.ifBlank { today }
                )
            } else it
        }
        _uiState.update { state ->
            state.copy(
                signalHistory = updated,
                riskGuardOverrideUnlocked = if (outcome == SignalOutcome.SL_HIT) false else state.riskGuardOverrideUnlocked
            )
        }
        viewModelScope.launch { prefsStore.saveHistory(activeUsername, updated) }
    }

    fun openRiskGuardDialog() {
        _uiState.update { it.copy(showRiskGuardDialog = true) }
    }

    fun dismissRiskGuardDialog() {
        _uiState.update { it.copy(showRiskGuardDialog = false) }
    }

    fun updateRiskGuardSettings(settings: DailyRiskGuardSettings) {
        _uiState.update {
            it.copy(
                riskGuardSettings = settings,
                showRiskGuardDialog = false,
                riskGuardOverrideUnlocked = false
            )
        }
        viewModelScope.launch { prefsStore.saveRiskGuardSettings(settings) }
    }

    fun unlockRiskGuardOverride() {
        _uiState.update { it.copy(riskGuardOverrideUnlocked = true) }
    }

    fun clearHistory() {
        val activeUsername = _uiState.value.currentUser?.username ?: return
        _uiState.update { it.copy(signalHistory = emptyList()) }
        viewModelScope.launch { prefsStore.saveHistory(activeUsername, emptyList()) }
    }

    fun updateCalcSymbol(symbol: TradingSymbol) {
        _uiState.update { it.copy(calcSymbol = symbol, calcPrefillSourceLabel = null) }
    }

    fun updateCalcBalance(value: String) {
        _uiState.update { it.copy(calcBalanceInput = value) }
    }

    fun updateCalcRiskPercent(value: String) {
        _uiState.update { it.copy(calcRiskPercentInput = value) }
    }

    fun updateCalcEntryPrice(value: String) {
        _uiState.update { state ->
            val entry = value.replace(",", "").trim().toDoubleOrNull()
            val sl = state.calcStopLossPriceInput.replace(",", "").trim().toDoubleOrNull()
            val nextDistance = if (entry != null && sl != null && entry > 0.0 && sl > 0.0) {
                formatDecimalClean(abs(entry - sl), state.calcSymbol.decimals)
            } else {
                state.calcSlDistanceInput
            }
            state.copy(
                calcEntryPriceInput = value,
                calcSlDistanceInput = nextDistance
            )
        }
    }

    fun updateCalcStopLossPrice(value: String) {
        _uiState.update { state ->
            val entry = state.calcEntryPriceInput.replace(",", "").trim().toDoubleOrNull()
            val sl = value.replace(",", "").trim().toDoubleOrNull()
            val nextDistance = if (entry != null && sl != null && entry > 0.0 && sl > 0.0) {
                formatDecimalClean(abs(entry - sl), state.calcSymbol.decimals)
            } else {
                state.calcSlDistanceInput
            }
            state.copy(
                calcStopLossPriceInput = value,
                calcSlDistanceInput = nextDistance
            )
        }
    }

    fun updateCalcSlDistance(value: String) {
        _uiState.update { it.copy(calcSlDistanceInput = value) }
    }

    fun clearCalcPrefill() {
        _uiState.update { it.copy(calcPrefillSourceLabel = null) }
    }

    fun sendSignalToLotCalculator(
        symbol: TradingSymbol,
        card: ParsedSignalCard,
        timeframeCode: String? = null
    ) {
        val currentLivePrice = snapshotCache[symbol]?.currentPrice
            ?: _uiState.value.marketSnapshot?.takeIf { it.symbol == symbol }?.currentPrice
        val entry = card.entryPrice ?: SignalParser.extractPrice(card.actionLine) ?: currentLivePrice
        val sl = card.atrProtectedSlPrice ?: card.stopLossPrice ?: SignalParser.extractPrice(card.stopLossLine)
        val slDistance = if (entry != null && sl != null && abs(entry - sl) > 0.0) {
            abs(entry - sl)
        } else {
            null
        }
        val decimals = symbol.decimals
        val entryText = entry?.let { formatDecimalClean(it, decimals) } ?: ""
        val slText = sl?.let { formatDecimalClean(it, decimals) } ?: ""
        val distText = slDistance?.let { formatDecimalClean(it, decimals) }
            ?: _uiState.value.calcSlDistanceInput

        val sourceLabel = buildString {
            append(symbol.displayName)
            if (!timeframeCode.isNullOrBlank()) append(" · $timeframeCode")
            append(" · ${card.direction.name}")
            if (card.atrProtectedSlPrice != null) append(" · ATR-SL")
        }

        _uiState.update {
            it.copy(
                calcSymbol = symbol,
                calcEntryPriceInput = entryText,
                calcStopLossPriceInput = slText,
                calcSlDistanceInput = distText,
                calcPrefillSourceLabel = sourceLabel,
                activeTab = TerminalNavTab.CALCULATOR
            )
        }
    }

    private fun remainingAutoRechecksFor(symbol: TradingSymbol): Int {
        val state = _uiState.value
        val today = AuthTimeUtils.todayGmt7Date()
        if (state.autoRecheckDateGmt7 != today) {
            return TradePlanEngine.DAILY_MAX_AUTO_RECHECKS
        }
        return state.autoRechecksRemainingBySymbol[symbol] ?: TradePlanEngine.DAILY_MAX_AUTO_RECHECKS
    }

    fun buildAndArmFvgPlan() {
        val state = _uiState.value
        val snapshot = state.marketSnapshot ?: snapshotCache[state.selectedSymbol] ?: return
        val existingCard = (state.analysisState as? AnalysisUiState.Success)
            ?.takeIf { it.symbol == state.selectedSymbol && it.timeframe == state.selectedTimeframe }
            ?.parsedCard
        val nowMs = System.currentTimeMillis()
        val plan = TradePlanEngine.buildPendingTradePlan(
            symbol = state.selectedSymbol,
            timeframe = state.selectedTimeframe,
            snapshot = snapshot,
            parsedCard = existingCard,
            nowMs = nowMs,
            autoRechecksRemainingToday = remainingAutoRechecksFor(state.selectedSymbol)
        ) ?: return

        val dirTag = if (plan.direction == TradePlanDirection.BUY) "PLAN · BUY" else "PLAN · SELL"
        val alertText = if (state.uiLanguage == UiLanguage.KHMER) {
            "🔔 បានបើកការដាស់តឿន $dirTag (${plan.symbol.displayName}) នៅ ${plan.symbol.formatPrice(plan.triggerPrice)}"
        } else {
            "🔔 Alert armed for $dirTag (${plan.symbol.displayName}) at ${plan.symbol.formatPrice(plan.triggerPrice)}"
        }
        _uiState.update {
            it.copy(
                armedTradePlan = plan,
                planAlertBanner = alertText
            )
        }
    }

    fun togglePlanAlertArmed() {
        _uiState.update { state ->
            val plan = state.armedTradePlan ?: return@update state
            if (plan.status == TradePlanStatus.CANCELLED || plan.status == TradePlanStatus.EXPIRED) {
                return@update state
            }
            val nextArmed = !plan.alertArmed
            state.copy(
                armedTradePlan = plan.copy(
                    alertArmed = nextArmed,
                    status = if (nextArmed) TradePlanStatus.ARMED else TradePlanStatus.READY
                )
            )
        }
    }

    fun togglePlanAutoRecheck() {
        _uiState.update { state ->
            val plan = state.armedTradePlan ?: return@update state
            state.copy(
                armedTradePlan = plan.copy(autoRecheckEnabled = !plan.autoRecheckEnabled)
            )
        }
    }

    fun dismissTradePlan() {
        _uiState.update { it.copy(armedTradePlan = null) }
    }

    fun clearPlanAlertBanner() {
        _uiState.update { it.copy(planAlertBanner = null) }
    }

    fun sendTradePlanToLotCalculator(plan: PendingTradePlan) {
        val decimals = plan.symbol.decimals
        val entry = plan.triggerPrice
        val sl = plan.slPrice
        val slDist = abs(entry - sl)
        val dirLabel = if (plan.direction == TradePlanDirection.BUY) "PLAN BUY" else "PLAN SELL"
        _uiState.update {
            it.copy(
                calcSymbol = plan.symbol,
                calcEntryPriceInput = formatDecimalClean(entry, decimals),
                calcStopLossPriceInput = formatDecimalClean(sl, decimals),
                calcSlDistanceInput = formatDecimalClean(slDist, decimals),
                calcPrefillSourceLabel = "${plan.symbol.displayName} · ${plan.timeframe.code} · $dirLabel (1 ATR SL)",
                activeTab = TerminalNavTab.CALCULATOR
            )
        }
    }

    private fun evaluateArmedTradePlan(snapshot: MarketSnapshot, nowMs: Long) {
        val state = _uiState.value
        val plan = state.armedTradePlan ?: return
        if (plan.symbol != snapshot.symbol) return

        val candles = snapshot.candlesFor(plan.timeframe)
        when (val event = TradePlanEngine.evaluateTick(plan, snapshot.currentPrice, candles, nowMs)) {
            TradePlanTickEvent.None -> Unit
            TradePlanTickEvent.Expired -> {
                val msg = if (state.uiLanguage == UiLanguage.KHMER) {
                    "⏱ ផែនការ ${plan.symbol.displayName} ${plan.timeframe.tvShortLabel} បានផុតសុពលភាព (${plan.validUntilTimeGmt7} GMT+7)។"
                } else {
                    "⏱ ${plan.symbol.displayName} ${plan.timeframe.tvShortLabel} trade plan expired at ${plan.validUntilTimeGmt7} GMT+7."
                }
                _uiState.update {
                    it.copy(
                        armedTradePlan = plan.copy(status = TradePlanStatus.EXPIRED, alertArmed = false),
                        planAlertBanner = msg
                    )
                }
            }
            is TradePlanTickEvent.CancelledByCandleClose -> {
                val dirWordEn = if (plan.direction == TradePlanDirection.BUY) "below" else "above"
                val dirWordKm = if (plan.direction == TradePlanDirection.BUY) "ក្រោម" else "លើស"
                val msg = if (state.uiLanguage == UiLanguage.KHMER) {
                    "✕ ផែនការត្រូវបានបោះបង់៖ ទៀន ${plan.timeframe.tvShortLabel} បិទ${dirWordKm} ${plan.symbol.formatPrice(plan.slPrice)}។"
                } else {
                    "✕ Plan cancelled: ${plan.timeframe.tvShortLabel} candle closed $dirWordEn ${plan.symbol.formatPrice(plan.slPrice)}."
                }
                _uiState.update {
                    it.copy(
                        armedTradePlan = plan.copy(status = TradePlanStatus.CANCELLED, alertArmed = false),
                        planAlertBanner = msg
                    )
                }
            }
            is TradePlanTickEvent.Triggered -> {
                val today = AuthTimeUtils.todayGmt7Date()
                val remaining = remainingAutoRechecksFor(plan.symbol)
                val shouldAutoRecheck = plan.autoRecheckEnabled &&
                    remaining > 0 &&
                    !state.isGenerating &&
                    state.scanCooldownSeconds <= 0 &&
                    !state.isDailyQuotaExhausted &&
                    !state.isClockTampered

                val nextRemaining = if (shouldAutoRecheck) (remaining - 1).coerceAtLeast(0) else remaining
                val updatedMap = (if (state.autoRecheckDateGmt7 == today) state.autoRechecksRemainingBySymbol else emptyMap()) +
                    (plan.symbol to nextRemaining)

                val msg = if (state.uiLanguage == UiLanguage.KHMER) {
                    if (shouldAutoRecheck) {
                        "🔔 តម្លៃ ${plan.symbol.displayName} បានដល់តំបន់ FVG (${plan.symbol.formatPrice(event.hitPrice)})! កំពុងផ្ទៀងផ្ទាត់ AI ស្វ័យប្រវត្តិ…"
                    } else {
                        "🔔 តម្លៃ ${plan.symbol.displayName} បានដល់តំបន់ FVG (${plan.symbol.formatPrice(event.hitPrice)})!"
                    }
                } else {
                    if (shouldAutoRecheck) {
                        "🔔 ${plan.symbol.displayName} hit FVG alert at ${plan.symbol.formatPrice(event.hitPrice)}! Running confirming AI re-check…"
                    } else {
                        "🔔 ${plan.symbol.displayName} reached your armed FVG zone at ${plan.symbol.formatPrice(event.hitPrice)}!"
                    }
                }

                _uiState.update {
                    it.copy(
                        armedTradePlan = plan.copy(
                            status = if (shouldAutoRecheck) TradePlanStatus.RECHECKING else TradePlanStatus.TRIGGERED,
                            alertArmed = false,
                            autoRechecksRemainingToday = nextRemaining
                        ),
                        autoRechecksRemainingBySymbol = updatedMap,
                        autoRecheckDateGmt7 = today,
                        planAlertBanner = msg
                    )
                }
                if (shouldAutoRecheck) {
                    generateAiSignal()
                }
            }
        }
    }

    private fun startMacroNewsRefreshLoop() {
        refreshGoldMacroNews(silent = true)
        viewModelScope.launch {
            var minuteTick = 0
            while (isActive) {
                delay(60_000L)
                minuteTick++
                if (!isAppInForeground) continue
                val currentMacro = _uiState.value.goldMacroSnapshot
                if (currentMacro != null) {
                    val refreshedAlert = macroNewsRepository.refreshVolatilityAlert(
                        existing = currentMacro,
                        nowMs = System.currentTimeMillis()
                    )
                    _uiState.update { it.copy(goldMacroSnapshot = refreshedAlert) }
                }
                if (minuteTick % 4 == 0) {
                    refreshGoldMacroNews(silent = true)
                }
            }
        }
    }

    fun refreshGoldMacroNews(silent: Boolean = false) {
        macroNewsFetchJob?.cancel()
        macroNewsFetchJob = viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLoadingMacroNews = true) }
            }
            try {
                val stateNow = _uiState.value
                val snapshot = macroNewsRepository.fetchGoldMacroSnapshot(
                    nowMs = System.currentTimeMillis(),
                    backendUrl = stateNow.effectiveBackendUrl.takeIf { it.isNotBlank() },
                    username = stateNow.currentUser?.username,
                    sessionToken = stateNow.sessionToken
                )
                _uiState.update {
                    it.copy(
                        goldMacroSnapshot = snapshot,
                        isLoadingMacroNews = false
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gold macro news refresh failed", e)
                _uiState.update { it.copy(isLoadingMacroNews = false) }
            }
        }
    }

    private fun formatDecimalClean(value: Double, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", value)

    private fun decodeAndCompressChart(
        contentResolver: ContentResolver,
        uri: Uri
    ): Pair<Bitmap, Int>? {
        return try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            val srcWidth = boundsOptions.outWidth
            val srcHeight = boundsOptions.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) return null

            var sampleSize = 1
            val longest = max(srcWidth, srcHeight)
            while (longest / sampleSize > MAX_CHART_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawDecoded = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            val maxDim = max(rawDecoded.width, rawDecoded.height)
            val scaled = if (maxDim <= MAX_CHART_DIMENSION_PX) {
                rawDecoded
            } else {
                val scale = MAX_CHART_DIMENSION_PX.toFloat() / maxDim.toFloat()
                val targetW = (rawDecoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (rawDecoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rawDecoded, targetW, targetH, true).also {
                    if (it != rawDecoded) rawDecoded.recycle()
                }
            }

            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, CHART_JPEG_QUALITY, baos)
            val bytes = baos.toByteArray()
            val compressedBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: scaled
            if (compressedBitmap != scaled) scaled.recycle()

            val sizeKb = (bytes.size / 1024).coerceAtLeast(1)
            compressedBitmap to sizeKb
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode/compress chart screenshot", e)
            null
        }
    }
}
