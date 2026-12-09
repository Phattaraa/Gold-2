package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ADMIN_USERNAME
import com.example.model.AccountStatus
import com.example.model.BuiltInAccountsFactory
import com.example.model.DEFAULT_USER_DAILY_LIMIT
import com.example.model.DailyRiskGuardSettings
import com.example.model.MAX_HISTORY_PER_USER
import com.example.model.SecureSessionRecord
import com.example.model.SignalDirection
import com.example.model.SignalHistoryEntry
import com.example.model.SignalOutcome
import com.example.model.SignalOutputLanguage
import com.example.model.TerminalAccount
import com.example.model.UiLanguage
import com.example.model.UserRole
import com.example.security.DecryptResult
import com.example.security.SecurityCryptoVault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.terminalDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "xaut_terminal_prefs"
)

data class PersistedTerminalPrefs(
    val isDarkTheme: Boolean = true,
    val isLiveFxEnabled: Boolean = true,
    val uiLanguage: UiLanguage = UiLanguage.KHMER,
    val signalLanguage: SignalOutputLanguage = SignalOutputLanguage.KHMER,
    val autoClearChart: Boolean = false,
    val multiTimeframeConfluence: Boolean = true,
    val history: List<SignalHistoryEntry> = emptyList(),
    val accounts: List<TerminalAccount> = emptyList(),
    val hasStoredAccounts: Boolean = false,
    val storageWasTampered: Boolean = false,
    val session: SecureSessionRecord? = null,
    val deviceId: String = "",
    val clockAnchorWallMs: Long? = null,
    val clockAnchorElapsedMs: Long? = null,
    val riskGuardSettings: DailyRiskGuardSettings = DailyRiskGuardSettings(),
    val appsScriptUrl: String = AppsScriptBackendClient.DEFAULT_APPS_SCRIPT_URL
) {
    val loggedInUsername: String?
        get() = session?.username
}

/**
 * Hardened DataStore backed by Android Keystore AES-256-GCM encryption & HMAC-SHA256
 * integrity verification. Stores accounts, sessions (never raw passwords), anti-clock-rollback
 * anchors, and per-user signal histories (capped at latest 30 entries per user).
 */
class TerminalPreferencesStore(private val context: Context) {

    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val IS_LIVE_FX_ENABLED = booleanPreferencesKey("is_live_fx_enabled")
        val UI_LANGUAGE = stringPreferencesKey("ui_language")
        val SIGNAL_LANGUAGE = stringPreferencesKey("signal_language")
        val AUTO_CLEAR_CHART = booleanPreferencesKey("auto_clear_chart")
        val MTF_CONFLUENCE = booleanPreferencesKey("mtf_confluence")
        val RISK_GUARD_ENABLED = booleanPreferencesKey("risk_guard_enabled")
        val RISK_GUARD_MAX_SL = intPreferencesKey("risk_guard_max_sl")
        val RISK_GUARD_MAX_LOSS_PCT = doublePreferencesKey("risk_guard_max_loss_pct")
        val APPS_SCRIPT_URL = stringPreferencesKey("apps_script_web_app_url")
        val APPS_SCRIPT_URL_VERSION = intPreferencesKey("apps_script_web_app_url_version")

        // Encrypted + HMAC-SHA256 signed vault keys
        val ACCOUNTS_VAULT = stringPreferencesKey("xaut_accounts_vault_v2")
        val SESSION_VAULT = stringPreferencesKey("xaut_session_vault_v2")
        val DEVICE_ID_VAULT = stringPreferencesKey("xaut_device_id_vault_v2")
        val CLOCK_ANCHOR_VAULT = stringPreferencesKey("xaut_clock_anchor_vault_v2")

        // Legacy plaintext keys (migrated once then removed)
        val LEGACY_ACCOUNTS_JSON = stringPreferencesKey("xaut_accounts_json")
        val LEGACY_LOGGED_IN_USER = stringPreferencesKey("xaut_logged_in_user")
        val LEGACY_SIGNAL_HISTORY_JSON = stringPreferencesKey("signal_history_json")

        fun userHistoryVaultKey(username: String): Preferences.Key<String> =
            stringPreferencesKey("signal_history_vault_${username.trim().lowercase()}")

        fun legacyUserHistoryKey(username: String): Preferences.Key<String> =
            stringPreferencesKey("signal_history_user_${username.trim().lowercase()}")
    }

    val prefsFlow: Flow<PersistedTerminalPrefs> = context.terminalDataStore.data.map { prefs ->
        val uiLang = when (prefs[Keys.UI_LANGUAGE]) {
            UiLanguage.ENGLISH.code -> UiLanguage.ENGLISH
            else -> UiLanguage.KHMER
        }
        val sigLang = when (prefs[Keys.SIGNAL_LANGUAGE]) {
            SignalOutputLanguage.ENGLISH.code -> SignalOutputLanguage.ENGLISH
            SignalOutputLanguage.BILINGUAL.code -> SignalOutputLanguage.BILINGUAL
            else -> SignalOutputLanguage.KHMER
        }

        var tampered = false

        // 1. Device ID (persistent per installation)
        val deviceId = when (val devRes = SecurityCryptoVault.verifyAndDecrypt(prefs[Keys.DEVICE_ID_VAULT])) {
            is DecryptResult.Valid -> devRes.plaintext.takeIf { it.isNotBlank() } ?: ""
            DecryptResult.Tampered -> {
                tampered = true
                ""
            }
            DecryptResult.Empty -> ""
        }

        // 2. Accounts ledger (AES-256-GCM + HMAC-SHA256 verified; migrates legacy key once)
        val vaultAccountsRes = SecurityCryptoVault.verifyAndDecrypt(prefs[Keys.ACCOUNTS_VAULT])
        val parsedAccounts: List<TerminalAccount>
        val hasStoredVault: Boolean
        when (vaultAccountsRes) {
            is DecryptResult.Valid -> {
                parsedAccounts = deserializeAccounts(vaultAccountsRes.plaintext)
                hasStoredVault = parsedAccounts.isNotEmpty()
            }
            DecryptResult.Tampered -> {
                tampered = true
                parsedAccounts = emptyList()
                hasStoredVault = false
            }
            DecryptResult.Empty -> {
                val legacy = deserializeAccounts(prefs[Keys.LEGACY_ACCOUNTS_JSON])
                parsedAccounts = legacy
                hasStoredVault = false // trigger one-time migration into encrypted vault
            }
        }
        val effectiveAccounts = if (parsedAccounts.isNotEmpty()) {
            parsedAccounts
        } else {
            BuiltInAccountsFactory.generateDefaultAccounts()
        }

        // 3. Active Session (stores ONLY username, role, sessionToken, deviceId — NEVER raw password)
        val session: SecureSessionRecord? = when (val sessRes = SecurityCryptoVault.verifyAndDecrypt(prefs[Keys.SESSION_VAULT])) {
            is DecryptResult.Valid -> deserializeSession(sessRes.plaintext)
            DecryptResult.Tampered -> {
                tampered = true
                null
            }
            DecryptResult.Empty -> {
                val legacyUser = prefs[Keys.LEGACY_LOGGED_IN_USER]?.trim()?.takeIf { it.isNotBlank() }
                legacyUser?.let { uname ->
                    val role = if (uname.equals(ADMIN_USERNAME, ignoreCase = true)) UserRole.ADMIN else UserRole.USER
                    SecureSessionRecord(
                        username = uname,
                        role = role,
                        sessionToken = SecurityCryptoVault.generateSessionToken(),
                        deviceId = deviceId.ifBlank { SecurityCryptoVault.generateDeviceId() }
                    )
                }
            }
        }

        // 4. Anti-clock-rollback anchors
        val clockPair: Pair<Long?, Long?> = when (val clockRes = SecurityCryptoVault.verifyAndDecrypt(prefs[Keys.CLOCK_ANCHOR_VAULT])) {
            is DecryptResult.Valid -> deserializeClockAnchor(clockRes.plaintext)
            DecryptResult.Tampered -> {
                tampered = true
                null to null
            }
            DecryptResult.Empty -> null to null
        }

        // 5. Per-user encrypted signal history (strictly isolated per account, capped at latest 30)
        val activeUsername = session?.username
        val scopedHistory = if (!activeUsername.isNullOrBlank()) {
            when (val histRes = SecurityCryptoVault.verifyAndDecrypt(prefs[Keys.userHistoryVaultKey(activeUsername)])) {
                is DecryptResult.Valid -> deserializeHistory(histRes.plaintext).take(MAX_HISTORY_PER_USER)
                DecryptResult.Tampered -> {
                    tampered = true
                    emptyList()
                }
                DecryptResult.Empty -> {
                    val legacyUserRaw = prefs[Keys.legacyUserHistoryKey(activeUsername)]
                    if (legacyUserRaw != null) {
                        deserializeHistory(legacyUserRaw).take(MAX_HISTORY_PER_USER)
                    } else if (activeUsername.equals(ADMIN_USERNAME, ignoreCase = true)) {
                        deserializeHistory(prefs[Keys.LEGACY_SIGNAL_HISTORY_JSON]).take(MAX_HISTORY_PER_USER)
                    } else {
                        emptyList()
                    }
                }
            }
        } else {
            emptyList()
        }

        PersistedTerminalPrefs(
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            isLiveFxEnabled = prefs[Keys.IS_LIVE_FX_ENABLED] ?: true,
            uiLanguage = uiLang,
            signalLanguage = sigLang,
            autoClearChart = prefs[Keys.AUTO_CLEAR_CHART] ?: false,
            multiTimeframeConfluence = prefs[Keys.MTF_CONFLUENCE] ?: true,
            history = scopedHistory,
            accounts = effectiveAccounts,
            hasStoredAccounts = hasStoredVault,
            storageWasTampered = tampered,
            session = session,
            deviceId = deviceId,
            clockAnchorWallMs = clockPair.first,
            clockAnchorElapsedMs = clockPair.second,
            riskGuardSettings = DailyRiskGuardSettings(
                enabled = prefs[Keys.RISK_GUARD_ENABLED] ?: true,
                maxConsecutiveSlHits = (prefs[Keys.RISK_GUARD_MAX_SL] ?: 2).coerceIn(1, 5),
                maxDailyLossPercent = (prefs[Keys.RISK_GUARD_MAX_LOSS_PCT] ?: 3.0).coerceIn(1.0, 10.0)
            ),
            appsScriptUrl = if ((prefs[Keys.APPS_SCRIPT_URL_VERSION] ?: 0) < STANDALONE_BACKEND_URL_VERSION) {
                AppsScriptBackendClient.DEFAULT_APPS_SCRIPT_URL
            } else {
                prefs[Keys.APPS_SCRIPT_URL]
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: AppsScriptBackendClient.DEFAULT_APPS_SCRIPT_URL
            }
        )
    }

    suspend fun ensureEncryptedVaultInitialized(accountsToPersist: List<TerminalAccount>) {
        context.terminalDataStore.edit { prefs ->
            val currentDevice = SecurityCryptoVault.verifyAndDecrypt(prefs[Keys.DEVICE_ID_VAULT])
            if (currentDevice !is DecryptResult.Valid || currentDevice.plaintext.isBlank()) {
                prefs[Keys.DEVICE_ID_VAULT] = SecurityCryptoVault.encryptAndSign(SecurityCryptoVault.generateDeviceId())
            }
            val currentAccounts = SecurityCryptoVault.verifyAndDecrypt(prefs[Keys.ACCOUNTS_VAULT])
            if (currentAccounts !is DecryptResult.Valid || deserializeAccounts(currentAccounts.plaintext).isEmpty()) {
                val seed = if (accountsToPersist.isNotEmpty()) accountsToPersist else BuiltInAccountsFactory.generateDefaultAccounts()
                prefs[Keys.ACCOUNTS_VAULT] = SecurityCryptoVault.encryptAndSign(serializeAccounts(seed))
            }
            // Overwrite any old /exec URL on startup so the standalone APK connects immediately
            if ((prefs[Keys.APPS_SCRIPT_URL_VERSION] ?: 0) < STANDALONE_BACKEND_URL_VERSION ||
                prefs[Keys.APPS_SCRIPT_URL].isNullOrBlank()
            ) {
                prefs[Keys.APPS_SCRIPT_URL] = AppsScriptBackendClient.DEFAULT_APPS_SCRIPT_URL
                prefs[Keys.APPS_SCRIPT_URL_VERSION] = STANDALONE_BACKEND_URL_VERSION
            }
            // Scrub legacy unencrypted keys after migration
            prefs.remove(Keys.LEGACY_ACCOUNTS_JSON)
            prefs.remove(Keys.LEGACY_LOGGED_IN_USER)
        }
    }

    suspend fun saveAccounts(accounts: List<TerminalAccount>) {
        context.terminalDataStore.edit { prefs ->
            prefs[Keys.ACCOUNTS_VAULT] = SecurityCryptoVault.encryptAndSign(serializeAccounts(accounts))
            prefs.remove(Keys.LEGACY_ACCOUNTS_JSON)
        }
    }

    suspend fun setSession(session: SecureSessionRecord?) {
        context.terminalDataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.SESSION_VAULT)
            } else {
                prefs[Keys.SESSION_VAULT] = SecurityCryptoVault.encryptAndSign(serializeSession(session))
            }
            prefs.remove(Keys.LEGACY_LOGGED_IN_USER)
        }
    }

    suspend fun saveAccountsAndSession(accounts: List<TerminalAccount>, session: SecureSessionRecord?) {
        context.terminalDataStore.edit { prefs ->
            prefs[Keys.ACCOUNTS_VAULT] = SecurityCryptoVault.encryptAndSign(serializeAccounts(accounts))
            if (session == null) {
                prefs.remove(Keys.SESSION_VAULT)
            } else {
                prefs[Keys.SESSION_VAULT] = SecurityCryptoVault.encryptAndSign(serializeSession(session))
            }
            prefs.remove(Keys.LEGACY_ACCOUNTS_JSON)
            prefs.remove(Keys.LEGACY_LOGGED_IN_USER)
        }
    }

    suspend fun saveClockAnchor(wallClockMs: Long, elapsedRealtimeMs: Long) {
        val payload = JSONObject().apply {
            put("wall", wallClockMs)
            put("elapsed", elapsedRealtimeMs)
        }.toString()
        context.terminalDataStore.edit { prefs ->
            prefs[Keys.CLOCK_ANCHOR_VAULT] = SecurityCryptoVault.encryptAndSign(payload)
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.terminalDataStore.edit { it[Keys.IS_DARK_THEME] = isDark }
    }

    suspend fun setLiveFxEnabled(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.IS_LIVE_FX_ENABLED] = enabled }
    }

    suspend fun setUiLanguage(language: UiLanguage) {
        context.terminalDataStore.edit { it[Keys.UI_LANGUAGE] = language.code }
    }

    suspend fun setSignalLanguage(language: SignalOutputLanguage) {
        context.terminalDataStore.edit { it[Keys.SIGNAL_LANGUAGE] = language.code }
    }

    suspend fun setAutoClearChart(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.AUTO_CLEAR_CHART] = enabled }
    }

    suspend fun setMtfConfluence(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.MTF_CONFLUENCE] = enabled }
    }

    suspend fun saveRiskGuardSettings(settings: DailyRiskGuardSettings) {
        context.terminalDataStore.edit { prefs ->
            prefs[Keys.RISK_GUARD_ENABLED] = settings.enabled
            prefs[Keys.RISK_GUARD_MAX_SL] = settings.maxConsecutiveSlHits.coerceIn(1, 5)
            prefs[Keys.RISK_GUARD_MAX_LOSS_PCT] = settings.maxDailyLossPercent.coerceIn(1.0, 10.0)
        }
    }

    suspend fun saveAppsScriptUrl(url: String) {
        context.terminalDataStore.edit { prefs ->
            val trimmed = url.trim()
            prefs[Keys.APPS_SCRIPT_URL] = trimmed.ifBlank {
                AppsScriptBackendClient.DEFAULT_APPS_SCRIPT_URL
            }
            prefs[Keys.APPS_SCRIPT_URL_VERSION] = STANDALONE_BACKEND_URL_VERSION
        }
    }

    suspend fun saveHistory(username: String, entries: List<SignalHistoryEntry>) {
        val cleanedUser = username.trim()
        if (cleanedUser.isBlank()) return
        val trimmed = entries.take(MAX_HISTORY_PER_USER)
        val encrypted = SecurityCryptoVault.encryptAndSign(serializeHistory(trimmed))
        context.terminalDataStore.edit { prefs ->
            prefs[Keys.userHistoryVaultKey(cleanedUser)] = encrypted
            prefs.remove(Keys.legacyUserHistoryKey(cleanedUser))
            if (cleanedUser.equals(ADMIN_USERNAME, ignoreCase = true)) {
                prefs.remove(Keys.LEGACY_SIGNAL_HISTORY_JSON)
            }
        }
    }

    private fun serializeSession(session: SecureSessionRecord): String =
        JSONObject().apply {
            put("username", session.username)
            put("role", session.role.code)
            put("sessionToken", session.sessionToken)
            put("deviceId", session.deviceId)
            if (session.role == UserRole.ADMIN && !session.adminSecret.isNullOrBlank()) {
                put("adminSecret", session.adminSecret)
            }
            if (!session.sessionPassword.isNullOrBlank()) {
                put("sessionPassword", session.sessionPassword)
            }
        }.toString()

    private fun deserializeSession(raw: String): SecureSessionRecord? =
        runCatching {
            val obj = JSONObject(raw)
            val username = obj.optString("username", "").trim()
            if (username.isBlank()) return@runCatching null
            val role = UserRole.fromCode(obj.optString("role", "user"))
            val adminSecret = if (role == UserRole.ADMIN) {
                obj.optString("adminSecret", "").takeIf { it.isNotBlank() }
            } else {
                null
            }
            val sessionPassword = obj.optString("sessionPassword", "").takeIf { it.isNotBlank() }
            SecureSessionRecord(
                username = username,
                role = role,
                sessionToken = obj.optString("sessionToken", ""),
                deviceId = obj.optString("deviceId", ""),
                adminSecret = adminSecret,
                sessionPassword = sessionPassword
            )
        }.getOrNull()

    private fun deserializeClockAnchor(raw: String): Pair<Long?, Long?> =
        runCatching {
            val obj = JSONObject(raw)
            val wall = obj.optLong("wall", 0L).takeIf { it > 0L }
            val elapsed = obj.optLong("elapsed", 0L).takeIf { it > 0L }
            wall to elapsed
        }.getOrDefault(null to null)

    private fun serializeAccounts(accounts: List<TerminalAccount>): String {
        val arr = JSONArray()
        accounts.forEach { acc ->
            val obj = JSONObject().apply {
                put("username", acc.username)
                put("password", acc.password)
                put("role", acc.role.code)
                if (acc.dailyLimit != null) put("dailyLimit", acc.dailyLimit) else put("dailyLimit", JSONObject.NULL)
                put("usedToday", acc.usedToday)
                put("lastResetDate", acc.lastResetDate)
                if (acc.firstLoginAt != null) put("firstLoginAt", acc.firstLoginAt) else put("firstLoginAt", JSONObject.NULL)
                if (acc.expiresAt != null) put("expiresAt", acc.expiresAt) else put("expiresAt", JSONObject.NULL)
                put("status", acc.status.code)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun deserializeAccounts(raw: String?): List<TerminalAccount> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val username = obj.optString("username", "").trim()
                val password = obj.optString("password", "")
                if (username.isBlank()) return@mapNotNull null
                val role = UserRole.fromCode(obj.optString("role", "user"))
                val dailyLimit = if (obj.isNull("dailyLimit")) {
                    if (role == UserRole.ADMIN) null else DEFAULT_USER_DAILY_LIMIT
                } else {
                    obj.optInt("dailyLimit", DEFAULT_USER_DAILY_LIMIT)
                }
                val firstLoginAt = if (obj.isNull("firstLoginAt")) null else obj.optLong("firstLoginAt").takeIf { it > 0L }
                val expiresAt = if (obj.isNull("expiresAt")) null else obj.optLong("expiresAt").takeIf { it > 0L }
                TerminalAccount(
                    username = username,
                    password = password,
                    role = role,
                    dailyLimit = dailyLimit,
                    usedToday = obj.optInt("usedToday", 0).coerceAtLeast(0),
                    lastResetDate = obj.optString("lastResetDate", ""),
                    firstLoginAt = firstLoginAt,
                    expiresAt = expiresAt,
                    status = AccountStatus.fromCode(obj.optString("status", "active"))
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeHistory(entries: List<SignalHistoryEntry>): String {
        val arr = JSONArray()
        entries.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("timestampGmt7", item.timestampGmt7)
                put("symbol", item.symbol)
                put("timeframe", item.timeframe)
                put("direction", item.direction.name)
                put("headerLine", item.headerLine)
                put("actionLine", item.actionLine)
                put("stopLossLine", item.stopLossLine)
                put("tp1Line", item.tp1Line)
                put("tp2Line", item.tp2Line)
                put("confidencePercent", item.confidencePercent ?: -1)
                put("riskRewardRatio", item.riskRewardRatio.orEmpty())
                put("copyableSignalText", item.copyableSignalText)
                put("outcome", item.outcome.code)
                put("isPreOpenSetup", item.isPreOpenSetup)
                put("dateGmt7", item.dateGmt7)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun deserializeHistory(raw: String?): List<SignalHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val dir = runCatching {
                    SignalDirection.valueOf(obj.optString("direction", "STANDBY"))
                }.getOrDefault(SignalDirection.STANDBY)
                val out = SignalOutcome.fromCode(obj.optString("outcome", "PENDING"))
                val conf = obj.optInt("confidencePercent", -1).takeIf { it in 1..100 }
                val rr = obj.optString("riskRewardRatio", "").takeIf { it.isNotBlank() }

                val copyText = obj.optString("copyableSignalText", "")
                    .ifBlank { obj.optString("telegramText", "") }
                SignalHistoryEntry(
                    id = obj.optString("id", idx.toString()),
                    timestampGmt7 = obj.optString("timestampGmt7", ""),
                    symbol = obj.optString("symbol", "XAUUSD"),
                    timeframe = obj.optString("timeframe", "M15"),
                    direction = dir,
                    headerLine = obj.optString("headerLine", ""),
                    actionLine = obj.optString("actionLine", ""),
                    stopLossLine = obj.optString("stopLossLine", ""),
                    tp1Line = obj.optString("tp1Line", ""),
                    tp2Line = obj.optString("tp2Line", ""),
                    confidencePercent = conf,
                    riskRewardRatio = rr,
                    copyableSignalText = copyText,
                    outcome = out,
                    isPreOpenSetup = obj.optBoolean("isPreOpenSetup", false),
                    dateGmt7 = obj.optString("dateGmt7", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val STANDALONE_BACKEND_URL_VERSION = 3
    }
}
