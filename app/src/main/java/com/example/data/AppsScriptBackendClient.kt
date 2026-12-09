package com.example.data

import android.util.Log
import com.example.model.AccountStatus
import com.example.model.AuthTimeUtils
import com.example.model.DEFAULT_USER_DAILY_LIMIT
import com.example.model.GoldMacroBias
import com.example.model.GoldMacroSnapshot
import com.example.model.GoldNewsDriver
import com.example.model.NewsGoldImpact
import com.example.model.TerminalAccount
import com.example.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private const val TAG = "AppsScriptClient"
private val TEXT_PLAIN_UTF8_MEDIA_TYPE = "text/plain;charset=utf-8".toMediaType()
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val HTML_TAG_REGEX = Regex("<[^>]+>")
private val HTML_STRIP_NON_CONTENT_REGEX = Regex(
    """<(head|style|script|noscript|svg)[^>]*>.*?</\1>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)
private val HTML_BODY_REGEX = Regex(
    """<body[^>]*>(.*?)</body>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)
private val HTML_ERROR_MSG_REGEX = Regex(
    """<div[^>]*class=["'][^"']*errorMessage[^"']*["'][^>]*>(.*?)</div>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)
private val HTML_MONOSPACE_DIV_REGEX = Regex(
    """<div[^>]*style=["'][^"']*font-family\s*:\s*monospace[^"']*["'][^>]*>(.*?)</div>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)
private val HTML_TITLE_REGEX = Regex(
    """<title[^>]*>(.*?)</title>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)
private val HTML_PRE_REGEX = Regex(
    """<pre[^>]*>(.*?)</pre>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)
private val USER_HTML_JSON_REGEX = Regex("""\\?"userHtml\\?"\s*:\s*"((?:\\.|[^"\\])*)"""")

data class AppsScriptLoginResult(
    val username: String,
    val role: UserRole,
    val adminSecret: String?,
    val sessionToken: String?,
    val dailyLimit: Int?,
    val usedToday: Int,
    val remainingQuota: Int?,
    val expiresAtMs: Long?,
    val firstLoginAtMs: Long?,
    val status: AccountStatus
)

data class AppsScriptSignalRequest(
    val username: String,
    val password: String? = null,
    val role: UserRole,
    val sessionToken: String?,
    val adminSecret: String?,
    val symbol: String,
    val timeframe: String,
    val signalLanguage: String,
    val prompt: String,
    val systemInstruction: String,
    val imageBase64: String? = null
)

data class AppsScriptSignalResult(
    val text: String,
    val usedToday: Int? = null,
    val remainingQuota: Int? = null,
    val dailyLimit: Int? = null
)

data class AppsScriptGoldNewsPayload(
    val overallBias: GoldMacroBias?,
    val biasHeadlineEn: String?,
    val biasHeadlineKm: String?,
    val dxyPrice: Double?,
    val dxyChangePercent: Double?,
    val us10yYield: Double?,
    val us10yChangePercent: Double?,
    val drivers: List<GoldNewsDriver>
)

data class AppsScriptBackendException(
    override val message: String,
    val isAuthFailure: Boolean = false,
    val isQuotaFailure: Boolean = false
) : Exception(message)

/**
 * Pure OkHttp JSON POST client for the Xaut Signal Google Apps Script Web App (/exec).
 * Replaces direct Firebase AI / App Check SDK calls for ALL roles (Admin & Regular Users).
 */
class AppsScriptBackendClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
) {
    companion object {
        const val DEFAULT_APPS_SCRIPT_URL =
            "https://script.google.com/macros/s/AKfycbxGz5-DE8wnakp0VM30LLAwPQUmKEOWDXmv5woIUe0fzAEUdXI6FVQcjLyzFNSODRQC/exec"

        private val GMT7_TZ: TimeZone = TimeZone.getTimeZone("Asia/Phnom_Penh")

        /**
         * Validates that a configured backend URL is a safe public HTTPS endpoint
         * (blocking non-HTTPS schemes, loopback, private LAN ranges, and link-local hosts).
         */
        fun validateBackendUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) return null
            val normalized = if (!trimmed.contains("://") && !trimmed.contains(":")) {
                "https://$trimmed"
            } else {
                trimmed
            }
            val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            val host = uri.host?.lowercase(Locale.US)?.trim().orEmpty()
            if (host.isBlank()) return null
            if (isBlockedHost(host)) return null
            return normalized
        }

        private fun isBlockedHost(host: String): Boolean {
            if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return true
            if (host == "127.0.0.1" || host == "0.0.0.0" || host == "::1") return true
            if (host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")) return true
            if (host.startsWith("172.")) {
                val secondOctet = host.split(".").getOrNull(1)?.toIntOrNull()
                if (secondOctet != null && secondOctet in 16..31) return true
            }
            return false
        }

        fun formatExpiresAtIsoDate(epochMs: Long?): String {
            if (epochMs == null || epochMs <= 0L) return ""
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = GMT7_TZ
            }
            return sdf.format(java.util.Date(epochMs))
        }

        fun parseFlexibleEpochMs(raw: Any?): Long? {
            if (raw == null || raw == JSONObject.NULL) return null
            when (raw) {
                is Number -> {
                    val v = raw.toLong()
                    if (v <= 0L) return null
                    // Handle seconds vs milliseconds timestamps
                    return if (v < 10_000_000_000L) v * 1000L else v
                }
                is String -> {
                    val text = raw.trim()
                    if (text.isBlank() || text.equals("null", ignoreCase = true) || text.equals("never", ignoreCase = true)) {
                        return null
                    }
                    text.toLongOrNull()?.let { num ->
                        return if (num <= 0L) null else if (num < 10_000_000_000L) num * 1000L else num
                    }
                    val patterns = listOf(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        "yyyy-MM-dd'T'HH:mm:ss'Z'",
                        "yyyy-MM-dd'T'HH:mm:ssXXX",
                        "yyyy-MM-dd HH:mm:ss",
                        "yyyy-MM-dd HH:mm",
                        "yyyy-MM-dd"
                    )
                    for (pattern in patterns) {
                        val parsed = runCatching {
                            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                                timeZone = if (pattern.contains("'Z'")) TimeZone.getTimeZone("UTC") else GMT7_TZ
                            }
                            sdf.parse(text)?.time
                        }.getOrNull()
                        if (parsed != null) {
                            // If date-only yyyy-MM-dd, set to end-of-day 23:59:59 GMT+7 so users aren't expired early
                            return if (pattern == "yyyy-MM-dd") {
                                parsed + (23L * 3600L + 59L * 60L + 59L) * 1000L
                            } else {
                                parsed
                            }
                        }
                    }
                }
            }
            return null
        }
    }

    suspend fun login(
        backendUrl: String,
        username: String,
        password: String
    ): AppsScriptLoginResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("action", "login")
            put("username", username.trim())
            put("password", password.trim())
        }
        val json = postJson(backendUrl, payload)
        ensureOk(json, defaultError = "Invalid username or password.")

        val userObj = json.optJSONObject("user") ?: json.optJSONObject("data") ?: json
        val roleStr = json.optString("role", userObj.optString("role", "user")).trim()
        val role = if (roleStr.equals("admin", ignoreCase = true)) UserRole.ADMIN else UserRole.USER

        val resolvedUsername = userObj.optString("username", json.optString("username", username.trim()))
            .trim()
            .ifBlank { username.trim() }

        // Strictly isolate adminSecret: only read/retain when role === "admin"
        val adminSecret = if (role == UserRole.ADMIN) {
            listOf(
                json.optString("adminSecret", ""),
                userObj.optString("adminSecret", ""),
                json.optString("secret", ""),
                json.optString("adminToken", "")
            ).firstOrNull { it.isNotBlank() }
        } else {
            null
        }

        val sessionToken = listOf(
            json.optString("sessionToken", ""),
            json.optString("token", ""),
            userObj.optString("sessionToken", ""),
            userObj.optString("token", "")
        ).firstOrNull { it.isNotBlank() }

        val dailyLimit = if (role == UserRole.ADMIN) {
            null
        } else {
            optPositiveInt(userObj, "dailyLimit", "limit", "quotaLimit")
                ?: optPositiveInt(json, "dailyLimit", "limit", "quotaLimit")
                ?: DEFAULT_USER_DAILY_LIMIT
        }

        val remainingQuota = optNonNegativeInt(userObj, "remainingQuota", "remaining", "signalsRemaining")
            ?: optNonNegativeInt(json, "remainingQuota", "remaining", "signalsRemaining")

        val usedToday = optNonNegativeInt(userObj, "usedToday", "used", "quotaUsed", "signalsUsedToday")
            ?: optNonNegativeInt(json, "usedToday", "used", "quotaUsed", "signalsUsedToday")
            ?: if (dailyLimit != null && remainingQuota != null) (dailyLimit - remainingQuota).coerceAtLeast(0) else 0

        val expiresAtMs = parseFlexibleEpochMs(
            userObj.opt("expiresAt") ?: userObj.opt("expiry") ?: userObj.opt("expireDate") ?: json.opt("expiresAt")
        )
        val firstLoginAtMs = parseFlexibleEpochMs(userObj.opt("firstLoginAt") ?: json.opt("firstLoginAt"))
        val status = parseAccountStatus(userObj, json)

        AppsScriptLoginResult(
            username = resolvedUsername,
            role = role,
            adminSecret = adminSecret,
            sessionToken = sessionToken,
            dailyLimit = dailyLimit,
            usedToday = usedToday,
            remainingQuota = remainingQuota,
            expiresAtMs = expiresAtMs,
            firstLoginAtMs = firstLoginAtMs,
            status = status
        )
    }

    suspend fun generateSignal(
        backendUrl: String,
        request: AppsScriptSignalRequest
    ): AppsScriptSignalResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("action", "generateSignal")
            put("username", request.username)
            if (!request.password.isNullOrBlank()) {
                put("password", request.password)
            }
            put("role", request.role.code)
            if (!request.sessionToken.isNullOrBlank()) {
                put("sessionToken", request.sessionToken)
            }
            if (request.role == UserRole.ADMIN && !request.adminSecret.isNullOrBlank()) {
                put("adminSecret", request.adminSecret)
            }
            put("symbol", request.symbol)
            put("timeframe", request.timeframe)
            put("signalLanguage", request.signalLanguage)
            put("language", request.signalLanguage)
            put("prompt", request.prompt)
            put("systemInstruction", request.systemInstruction)
            if (!request.imageBase64.isNullOrBlank()) {
                put("imageBase64", request.imageBase64)
                put("imageMimeType", "image/jpeg")
            }
        }

        val json = postJson(backendUrl, payload)
        ensureOk(json, defaultError = "Backend AI signal generation failed.")

        val nested = json.optJSONObject("data")
        val text = listOf(
            json.optString("text", ""),
            json.optString("signal", ""),
            json.optString("analysis", ""),
            json.optString("output", ""),
            json.optString("reply", ""),
            json.optString("result", ""),
            json.optString("content", ""),
            nested?.optString("text", "").orEmpty(),
            nested?.optString("signal", "").orEmpty(),
            nested?.optString("analysis", "").orEmpty()
        ).firstOrNull { it.isNotBlank() }.orEmpty()

        if (text.isBlank()) {
            throw AppsScriptBackendException("Apps Script backend returned an empty signal response.")
        }

        val usedToday = optNonNegativeInt(json, "usedToday", "used")
            ?: nested?.let { optNonNegativeInt(it, "usedToday", "used") }
        val remainingQuota = optNonNegativeInt(json, "remainingQuota", "remaining")
            ?: nested?.let { optNonNegativeInt(it, "remainingQuota", "remaining") }
        val dailyLimit = optPositiveInt(json, "dailyLimit", "limit")
            ?: nested?.let { optPositiveInt(it, "dailyLimit", "limit") }

        AppsScriptSignalResult(
            text = text,
            usedToday = usedToday,
            remainingQuota = remainingQuota,
            dailyLimit = dailyLimit
        )
    }

    suspend fun fetchGoldNews(
        backendUrl: String,
        username: String?,
        sessionToken: String?
    ): AppsScriptGoldNewsPayload? = withContext(Dispatchers.IO) {
        val validUrl = validateBackendUrl(backendUrl) ?: return@withContext null
        runCatching {
            val payload = JSONObject().apply {
                put("action", "news")
                if (!username.isNullOrBlank()) put("username", username)
                if (!sessionToken.isNullOrBlank()) put("sessionToken", sessionToken)
            }
            val json = postJson(validUrl, payload)
            if (!isResponseOk(json)) return@runCatching null

            val root = json.optJSONObject("data") ?: json
            val biasRaw = root.optString("overallBias", root.optString("bias", "")).uppercase(Locale.US)
            val parsedBias = when {
                biasRaw.contains("BULL") || biasRaw.contains("UP") -> GoldMacroBias.BULLISH_GOLD
                biasRaw.contains("BEAR") || biasRaw.contains("DOWN") -> GoldMacroBias.BEARISH_GOLD
                biasRaw.contains("NEUT") -> GoldMacroBias.NEUTRAL_AWAITING
                else -> null
            }

            val arr = root.optJSONArray("drivers")
                ?: root.optJSONArray("news")
                ?: root.optJSONArray("items")
                ?: root.optJSONArray("articles")
                ?: JSONArray()

            val nowMs = System.currentTimeMillis()
            val drivers = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val headline = obj.optString("headline", obj.optString("title", "")).trim()
                if (headline.isBlank()) return@mapNotNull null
                val impStr = obj.optString("impact", obj.optString("goldImpact", "NEUTRAL")).uppercase(Locale.US)
                val impact = when {
                    impStr.contains("UP") || impStr.contains("BULL") -> NewsGoldImpact.GOLD_UP
                    impStr.contains("DOWN") || impStr.contains("BEAR") -> NewsGoldImpact.GOLD_DOWN
                    else -> NewsGoldImpact.NEUTRAL
                }
                val publishedMs = parseFlexibleEpochMs(obj.opt("publishedEpochMs") ?: obj.opt("publishedAt")) ?: nowMs
                val timeGmt7 = obj.optString("publishedTimeGmt7", "").ifBlank {
                    TradingSessionCalculator.formatTimeHmGmt7(publishedMs) + " GMT+7"
                }
                val reasonEn = obj.optString("causalReasonEn", obj.optString("reasonEn", obj.optString("summary", ""))).trim()
                    .ifBlank {
                        when (impact) {
                            NewsGoldImpact.GOLD_UP -> "Macro catalyst supports Gold upside."
                            NewsGoldImpact.GOLD_DOWN -> "Macro catalyst pressures Gold downside."
                            NewsGoldImpact.NEUTRAL -> "Key Gold macro headline — monitor USD reaction."
                        }
                    }
                val reasonKm = obj.optString("causalReasonKm", obj.optString("reasonKm", "")).trim()
                    .ifBlank {
                        when (impact) {
                            NewsGoldImpact.GOLD_UP -> "ព័ត៌មានម៉ាក្រូជួយជំរុញឱ្យមាសឡើង (Gold UP)"
                            NewsGoldImpact.GOLD_DOWN -> "ព័ត៌មានម៉ាក្រូដាក់សម្ពាធឱ្យមាសចុះ (Gold DOWN)"
                            NewsGoldImpact.NEUTRAL -> "ព័ត៌មានម៉ាក្រូសំខាន់ — តាមដានប្រតិកម្ម USD"
                        }
                    }

                GoldNewsDriver(
                    id = obj.optString("id", "gas_news_$idx"),
                    headline = headline,
                    source = obj.optString("source", "Xaut Backend"),
                    publishedTimeGmt7 = timeGmt7,
                    impact = impact,
                    causalReasonEn = reasonEn,
                    causalReasonKm = reasonKm,
                    categoryTag = obj.optString("categoryTag", obj.optString("category", "MACRO")),
                    publishedEpochMs = publishedMs,
                    isHighVolatility = obj.optBoolean("isHighVolatility", impact != NewsGoldImpact.NEUTRAL)
                )
            }

            if (drivers.isEmpty() && parsedBias == null && !root.has("dxyPrice") && !root.has("us10yYield")) {
                return@runCatching null
            }

            AppsScriptGoldNewsPayload(
                overallBias = parsedBias,
                biasHeadlineEn = root.optString("biasHeadlineEn", "").takeIf { it.isNotBlank() },
                biasHeadlineKm = root.optString("biasHeadlineKm", "").takeIf { it.isNotBlank() },
                dxyPrice = optFiniteDouble(root, "dxyPrice", "dxy"),
                dxyChangePercent = optFiniteDouble(root, "dxyChangePercent", "dxyChange"),
                us10yYield = optFiniteDouble(root, "us10yYield", "us10y"),
                us10yChangePercent = optFiniteDouble(root, "us10yChangePercent", "us10yChange"),
                drivers = drivers
            )
        }.onFailure {
            Log.d(TAG, "Backend gold_news endpoint unavailable or custom schema; using direct live feeds.")
        }.getOrNull()
    }

    suspend fun adminListUsers(
        backendUrl: String,
        adminSecret: String
    ): List<TerminalAccount> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("action", "admin_listUsers")
            put("adminSecret", adminSecret)
        }
        val json = postJson(backendUrl, payload)
        ensureOk(json, defaultError = "Failed to fetch live users from backend.")

        val arr = json.optJSONArray("users")
            ?: json.optJSONArray("data")
            ?: json.optJSONArray("accounts")
            ?: JSONArray()

        val todayGmt7 = AuthTimeUtils.todayGmt7Date()
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            parseUserRecord(obj, todayGmt7)
        }
    }

    suspend fun adminCreateUser(
        backendUrl: String,
        adminSecret: String,
        newUsername: String,
        newPassword: String,
        dailyLimit: Int,
        expiresAt: String
    ): String = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("action", "admin_createUser")
            put("adminSecret", adminSecret)
            put("newUsername", newUsername.trim())
            put("newPassword", newPassword.trim())
            put("dailyLimit", dailyLimit.coerceIn(1, 500))
            put("expiresAt", expiresAt.trim())
        }
        val json = postJson(backendUrl, payload)
        ensureOk(json, defaultError = "Failed to create user.")
        json.optString("message", "Created user ${newUsername.trim()} ✓")
    }

    suspend fun adminUpdateUser(
        backendUrl: String,
        adminSecret: String,
        targetUsername: String,
        newUsername: String? = null,
        newPassword: String? = null,
        dailyLimit: Int? = null,
        active: Boolean? = null,
        expiresAt: String? = null,
        resetQuota: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("action", "admin_updateUser")
            put("adminSecret", adminSecret)
            put("targetUsername", targetUsername.trim())
            if (!newUsername.isNullOrBlank()) put("newUsername", newUsername.trim())
            if (!newPassword.isNullOrBlank()) put("newPassword", newPassword.trim())
            if (dailyLimit != null) put("dailyLimit", dailyLimit.coerceIn(1, 500))
            if (active != null) put("active", active)
            if (expiresAt != null) put("expiresAt", expiresAt.trim())
            put("resetQuota", resetQuota)
        }
        val json = postJson(backendUrl, payload)
        ensureOk(json, defaultError = "Failed to update user $targetUsername.")
        json.optString("message", "Updated ${newUsername?.trim()?.ifBlank { targetUsername } ?: targetUsername} ✓")
    }

    suspend fun adminDeleteUser(
        backendUrl: String,
        adminSecret: String,
        targetUsername: String
    ): String = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("action", "admin_deleteUser")
            put("adminSecret", adminSecret)
            put("targetUsername", targetUsername.trim())
        }
        val json = postJson(backendUrl, payload)
        ensureOk(json, defaultError = "Failed to delete user $targetUsername.")
        json.optString("message", "Deleted user $targetUsername ✓")
    }

    private fun postJson(backendUrl: String, payload: JSONObject): JSONObject {
        val validUrl = validateBackendUrl(backendUrl)
            ?: throw AppsScriptBackendException(
                "Invalid or missing Google Apps Script Web App URL. Please configure a valid https://.../exec URL."
            )

        assertNotPrivateHost(validUrl)
        val bodyString = payload.toString()

        // 1. Primary: text/plain;charset=utf-8 + redirect follow (standalone Google Apps Script CORS-safe POST).
        val firstAttempt = executePostWithRedirects(
            initialUrl = validUrl,
            requestBodyProvider = { bodyString.toRequestBody(TEXT_PLAIN_UTF8_MEDIA_TYPE) }
        )
        if (firstAttempt.json != null) {
            return firstAttempt.json
        }
        if (firstAttempt.isGoogleSignInWall) {
            throw AppsScriptBackendException(firstAttempt.errorMessage)
        }

        // 2. Fallback: application/json; charset=utf-8
        val jsonAttempt = executePostWithRedirects(
            initialUrl = validUrl,
            requestBodyProvider = { bodyString.toRequestBody(JSON_MEDIA_TYPE) }
        )
        if (jsonAttempt.json != null) {
            return jsonAttempt.json
        }
        if (jsonAttempt.isGoogleSignInWall) {
            throw AppsScriptBackendException(jsonAttempt.errorMessage)
        }

        // 3. Fallback for read/auth actions: application/x-www-form-urlencoded (populates e.parameter in Apps Script).
        val action = payload.optString("action", "")
        if (action in setOf("login", "news", "admin_listUsers")) {
            val formAttempt = executePostWithRedirects(
                initialUrl = validUrl,
                requestBodyProvider = { buildFormBody(payload, bodyString) }
            )
            if (formAttempt.json != null) {
                return formAttempt.json
            }
        }

        val bestError = firstAttempt.errorMessage.ifBlank { jsonAttempt.errorMessage }
        throw AppsScriptBackendException(bestError)
    }

    private fun buildFormBody(payload: JSONObject, rawJson: String): RequestBody {
        val builder = FormBody.Builder()
        val keys = payload.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = payload.opt(key)
            if (value != null && value != JSONObject.NULL) {
                builder.add(key, value.toString())
            }
        }
        builder.add("payload", rawJson)
        return builder.build()
    }

    private data class PostAttemptResult(
        val json: JSONObject? = null,
        val errorMessage: String = "",
        val isGoogleSignInWall: Boolean = false
    )

    private fun executePostWithRedirects(
        initialUrl: String,
        requestBodyProvider: () -> RequestBody
    ): PostAttemptResult {
        // Scope cookies strictly by host so script.google.com cookies are NEVER leaked to script.googleusercontent.com.
        val cookiesByHost = LinkedHashMap<String, LinkedHashMap<String, String>>()
        var currentUrl = initialUrl
        var currentRequest = Request.Builder()
            .url(currentUrl)
            .post(requestBodyProvider())
            .header("Accept", "application/json, text/plain, */*")
            .build()

        var hops = 0
        while (hops < 6) {
            hops++
            httpClient.newCall(currentRequest).execute().use { response ->
                val currentHost = response.request.url.host.lowercase(Locale.US)
                response.headers("Set-Cookie").forEach { rawCookie ->
                    val nameValue = rawCookie.substringBefore(';').trim()
                    val eqIdx = nameValue.indexOf('=')
                    if (eqIdx > 0) {
                        val hostJar = cookiesByHost.getOrPut(currentHost) { LinkedHashMap() }
                        hostJar[nameValue.substring(0, eqIdx).trim()] = nameValue.substring(eqIdx + 1).trim()
                    }
                }

                val code = response.code
                val location = response.header("Location")
                if (code in setOf(301, 302, 303, 307, 308) && !location.isNullOrBlank()) {
                    val resolvedHttpUrl = response.request.url.resolve(location)
                        ?: return PostAttemptResult(errorMessage = "Apps Script returned an invalid redirect URL.")
                    val resolvedUrl = resolvedHttpUrl.toString()

                    val lowerRedirect = resolvedUrl.lowercase(Locale.US)
                    if ("accounts.google.com" in lowerRedirect || "servicelogin" in lowerRedirect) {
                        return PostAttemptResult(
                            errorMessage = "Google Apps Script redirected to Google Sign-In. Redeploy Web App with 'Execute as: Me' and 'Who has access: Anyone'.",
                            isGoogleSignInWall = true
                        )
                    }

                    val safeNextUrl = validateBackendUrl(resolvedUrl)
                        ?: return PostAttemptResult(errorMessage = "Blocked unsafe redirect from backend.")
                    assertNotPrivateHost(safeNextUrl)

                    currentUrl = safeNextUrl
                    val nextHost = resolvedHttpUrl.host.lowercase(Locale.US)
                    val cookieHeader = cookiesByHost[nextHost]
                        ?.entries
                        ?.joinToString("; ") { "${it.key}=${it.value}" }
                        .orEmpty()

                    val nextBuilder = Request.Builder()
                        .url(currentUrl)
                        .header("Accept", "application/json, text/plain, */*")

                    // Preserve POST + body on 307/308; convert to GET on 301/302/303 (standard Apps Script /macros/echo flow).
                    if (code == 307 || code == 308) {
                        nextBuilder.post(requestBodyProvider())
                    } else {
                        nextBuilder.get()
                    }
                    if (cookieHeader.isNotBlank()) {
                        nextBuilder.header("Cookie", cookieHeader)
                    }
                    currentRequest = nextBuilder.build()
                    return@use
                }

                val rawBody = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful) {
                    val extracted = extractHtmlErrorDetail(rawBody)
                    val detail = extracted?.let { " ($it)" }.orEmpty()
                    return PostAttemptResult(
                        errorMessage = "Backend HTTP $code$detail"
                    )
                }
                if (rawBody.isBlank()) {
                    return PostAttemptResult(errorMessage = "Apps Script Web App returned an empty response.")
                }

                // 1. Direct JSON object or JSON array response
                tryParseJsonObject(rawBody)?.let { parsed ->
                    return PostAttemptResult(json = parsed)
                }

                // 2. HTML response handling
                val lower = rawBody.lowercase(Locale.US)
                if (lower.startsWith("<!doctype") || lower.startsWith("<html") || "<html" in lower) {
                    // Attempt to unwrap JSON if Apps Script returned HtmlService or <pre>-wrapped JSON
                    extractEmbeddedJsonFromHtml(rawBody)?.let { unwrapped ->
                        return PostAttemptResult(json = unwrapped)
                    }

                    val isLoginWall = "accounts.google.com" in lower ||
                        "servicelogin" in lower ||
                        "sign in - google accounts" in lower
                    if (isLoginWall) {
                        return PostAttemptResult(
                            errorMessage = "Google Apps Script requires Google Sign-In. Redeploy Web App with 'Execute as: Me' and 'Who has access: Anyone'.",
                            isGoogleSignInWall = true
                        )
                    }

                    val scriptErr = extractHtmlErrorDetail(rawBody)
                    val msg = if (!scriptErr.isNullOrBlank()) {
                        "Apps Script error: $scriptErr"
                    } else {
                        "Apps Script returned HTML instead of JSON. Ensure doPost(e) returns ContentService.createTextOutput(JSON.stringify(...)).setMimeType(ContentService.MimeType.JSON) and Web App access is 'Anyone'."
                    }
                    return PostAttemptResult(errorMessage = msg)
                }

                return PostAttemptResult(
                    errorMessage = "Invalid JSON response from Apps Script backend."
                )
            }
        }
        return PostAttemptResult(errorMessage = "Too many redirects from Google Apps Script backend.")
    }

    private fun assertNotPrivateHost(url: String) {
        val host = runCatching { URI(url).host }.getOrNull().orEmpty()
        val resolvedPrivate = runCatching {
            val addr = InetAddress.getByName(host)
            addr.isLoopbackAddress || addr.isAnyLocalAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress
        }.getOrDefault(false)
        if (resolvedPrivate) {
            throw AppsScriptBackendException("Blocked private/loopback backend host.")
        }
    }

    private fun tryParseJsonObject(raw: String): JSONObject? {
        val trimmed = raw.trim().removePrefix("\uFEFF")
        if (trimmed.startsWith("{")) {
            return runCatching { JSONObject(trimmed) }.getOrNull()
        }
        if (trimmed.startsWith("[")) {
            return runCatching { JSONObject().put("data", JSONArray(trimmed)) }.getOrNull()
        }
        return null
    }

    private fun extractEmbeddedJsonFromHtml(html: String): JSONObject? {
        // Check <pre>...</pre> wrapped JSON
        HTML_PRE_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { preInner ->
            val unescaped = decodeBasicHtmlEntities(preInner).trim()
            tryParseJsonObject(unescaped)?.let { return it }
        }
        // Check Apps Script HtmlService userHtml escaped payload
        USER_HTML_JSON_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { escaped ->
            val unescaped = unescapeJsString(escaped)
            val stripped = decodeBasicHtmlEntities(HTML_TAG_REGEX.replace(unescaped, "")).trim()
            tryParseJsonObject(stripped)?.let { return it }
        }
        // Check plain stripped body if it is purely a JSON object
        val strippedAll = decodeBasicHtmlEntities(HTML_TAG_REGEX.replace(html, "")).trim()
        if (strippedAll.startsWith("{") && strippedAll.endsWith("}")) {
            tryParseJsonObject(strippedAll)?.let { return it }
        }
        return null
    }

    private fun extractHtmlErrorDetail(html: String): String? {
        fun cleanSnippet(raw: String): String =
            decodeBasicHtmlEntities(HTML_TAG_REGEX.replace(raw, " "))
                .replace(Regex("\\s+"), " ")
                .trim()

        // 1. Explicit Google Docs / Apps Script errorMessage container
        HTML_ERROR_MSG_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { match ->
            val cleaned = cleanSnippet(match)
            if (cleaned.isNotBlank() && !cleaned.equals("Error", ignoreCase = true)) {
                return cleaned.take(260)
            }
        }

        // 2. Standard Google Apps Script runtime exception div (font-family:monospace)
        HTML_MONOSPACE_DIV_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { match ->
            val cleaned = cleanSnippet(match)
            if (cleaned.isNotBlank() && !cleaned.equals("Error", ignoreCase = true)) {
                return cleaned.take(260)
            }
        }

        // 3. Visible <body> text (stripping <head>, <style>, <script>, <noscript>, <svg>)
        val bodySource = HTML_BODY_REGEX.find(html)?.groupValues?.getOrNull(1) ?: html
        val stripped = HTML_STRIP_NON_CONTENT_REGEX.replace(bodySource, " ")
        val cleanedBody = cleanSnippet(stripped)
            .removePrefix("Google Apps Script")
            .removePrefix("Google Drive")
            .trim()
        if (cleanedBody.isNotBlank() && !cleanedBody.equals("Error", ignoreCase = true)) {
            return cleanedBody.take(260)
        }

        // 4. Fallback to non-generic <title>
        HTML_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { match ->
            val title = cleanSnippet(match)
            if (title.isNotBlank() && !title.equals("Error", ignoreCase = true)) {
                return title.take(180)
            }
        }
        return null
    }

    private fun decodeBasicHtmlEntities(text: String): String =
        text.replace("&quot;", "\"")
            .replace("&#34;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")

    private fun unescapeJsString(input: String): String =
        input.replace("\\\"", "\"")
            .replace("\\/", "/")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\u003c", "<")
            .replace("\\u003e", ">")
            .replace("\\u0026", "&")
            .replace("\\\\", "\\")

    private fun isResponseOk(json: JSONObject): Boolean {
        if (json.has("ok") && !json.optBoolean("ok", true)) return false
        if (json.has("success") && !json.optBoolean("success", true)) return false
        if (json.optString("status", "").equals("error", ignoreCase = true)) return false
        return true
    }

    private fun ensureOk(json: JSONObject, defaultError: String) {
        if (isResponseOk(json)) return
        val errMsg = listOf(
            json.optString("error", ""),
            json.optString("message", ""),
            json.optString("detail", "")
        ).firstOrNull { it.isNotBlank() } ?: defaultError
        val lower = errMsg.lowercase(Locale.US)
        throw AppsScriptBackendException(
            message = errMsg,
            isAuthFailure = "invalid" in lower || "unauthorized" in lower || "forbidden" in lower || "secret" in lower || "password" in lower,
            isQuotaFailure = "quota" in lower || "limit" in lower
        )
    }

    private fun parseUserRecord(obj: JSONObject, todayGmt7: String): TerminalAccount? {
        val username = obj.optString("username", "").trim()
        if (username.isBlank()) return null
        val role = UserRole.fromCode(obj.optString("role", "user"))
        val dailyLimit = if (role == UserRole.ADMIN) {
            null
        } else {
            optPositiveInt(obj, "dailyLimit", "limit") ?: DEFAULT_USER_DAILY_LIMIT
        }
        val usedToday = optNonNegativeInt(obj, "usedToday", "used", "signalsUsedToday") ?: 0
        val lastResetDate = obj.optString("lastResetDate", "").ifBlank { todayGmt7 }
        val firstLoginAt = parseFlexibleEpochMs(obj.opt("firstLoginAt"))
        val expiresAt = parseFlexibleEpochMs(obj.opt("expiresAt") ?: obj.opt("expiry"))
        val status = parseAccountStatus(obj, obj)

        return TerminalAccount(
            username = username,
            password = obj.optString("password", ""),
            role = role,
            dailyLimit = dailyLimit,
            usedToday = usedToday,
            lastResetDate = lastResetDate,
            firstLoginAt = firstLoginAt,
            expiresAt = expiresAt,
            status = status
        )
    }

    private fun parseAccountStatus(primary: JSONObject, fallback: JSONObject): AccountStatus {
        if (primary.has("active") && !primary.isNull("active")) {
            return if (primary.optBoolean("active", true)) AccountStatus.ACTIVE else AccountStatus.DISABLED
        }
        if (fallback.has("active") && !fallback.isNull("active")) {
            return if (fallback.optBoolean("active", true)) AccountStatus.ACTIVE else AccountStatus.DISABLED
        }
        val statusRaw = primary.optString("status", fallback.optString("status", "active")).lowercase(Locale.US)
        return when {
            statusRaw.contains("disable") || statusRaw.contains("ban") || statusRaw.contains("suspend") || statusRaw == "false" ->
                AccountStatus.DISABLED
            statusRaw.contains("expir") -> AccountStatus.EXPIRED
            else -> AccountStatus.ACTIVE
        }
    }

    private fun optPositiveInt(obj: JSONObject, vararg keys: String): Int? {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val value = obj.optInt(k, -1)
                if (value > 0) return value
                val strVal = obj.optString(k, "").trim().toIntOrNull()
                if (strVal != null && strVal > 0) return strVal
            }
        }
        return null
    }

    private fun optNonNegativeInt(obj: JSONObject, vararg keys: String): Int? {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val value = obj.optInt(k, -1)
                if (value >= 0) return value
                val strVal = obj.optString(k, "").trim().toIntOrNull()
                if (strVal != null && strVal >= 0) return strVal
            }
        }
        return null
    }

    private fun optFiniteDouble(obj: JSONObject, vararg keys: String): Double? {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val v = obj.optDouble(k, Double.NaN)
                if (v.isFinite()) return v
                val strVal = obj.optString(k, "").trim().toDoubleOrNull()
                if (strVal != null && strVal.isFinite()) return strVal
            }
        }
        return null
    }
}
