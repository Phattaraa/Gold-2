package com.example.model

import com.example.security.SecurityCryptoVault
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

val ADMIN_USERNAME: String
    get() = SecurityCryptoVault.resolveAdminUsername()

const val DEFAULT_USER_DAILY_LIMIT = 20
const val MAX_HISTORY_PER_USER = 30
const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L
private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

/** Active session payload stored AES-256-GCM encrypted & HMAC-signed in Android Keystore vault. */
data class SecureSessionRecord(
    val username: String,
    val role: UserRole,
    val sessionToken: String,
    val deviceId: String,
    val adminSecret: String? = null,
    val sessionPassword: String? = null
)

enum class UserRole(val code: String) {
    ADMIN("admin"),
    USER("user");

    companion object {
        fun fromCode(code: String?): UserRole = when (code?.lowercase()) {
            "admin" -> ADMIN
            else -> USER
        }
    }
}

enum class AccountStatus(val code: String) {
    ACTIVE("active"),
    EXPIRED("expired"),
    DISABLED("disabled");

    companion object {
        fun fromCode(code: String?): AccountStatus = when (code?.lowercase()) {
            "expired" -> EXPIRED
            "disabled" -> DISABLED
            else -> ACTIVE
        }
    }
}

data class TerminalAccount(
    val username: String,
    val password: String,
    val role: UserRole,
    val dailyLimit: Int?,
    val usedToday: Int = 0,
    val lastResetDate: String = "",
    val firstLoginAt: Long? = null,
    val expiresAt: Long? = null,
    val status: AccountStatus = AccountStatus.ACTIVE
) {
    val isAdmin: Boolean
        get() = role == UserRole.ADMIN

    fun effectiveUsedToday(todayGmt7: String): Int {
        if (isAdmin) return 0
        return if (lastResetDate == todayGmt7) usedToday.coerceAtLeast(0) else 0
    }

    fun remainingQuotaToday(todayGmt7: String): Int {
        if (isAdmin) return Int.MAX_VALUE
        val limit = dailyLimit ?: DEFAULT_USER_DAILY_LIMIT
        return (limit - effectiveUsedToday(todayGmt7)).coerceAtLeast(0)
    }

    fun isExpiredAt(nowMs: Long): Boolean {
        if (isAdmin) return false
        val exp = expiresAt ?: return false
        return nowMs > exp
    }

    fun effectiveStatusAt(nowMs: Long): AccountStatus {
        if (isAdmin) return AccountStatus.ACTIVE
        if (status == AccountStatus.DISABLED) return AccountStatus.DISABLED
        if (status == AccountStatus.EXPIRED || isExpiredAt(nowMs)) return AccountStatus.EXPIRED
        return AccountStatus.ACTIVE
    }

    fun remainingDaysAt(nowMs: Long): Int? {
        if (isAdmin) return null
        val exp = expiresAt ?: return null
        val diff = exp - nowMs
        if (diff <= 0L) return 0
        return (diff / ONE_DAY_MS).toInt().coerceAtLeast(0)
    }
}

object BuiltInAccountsFactory {
    fun generateDefaultAccounts(): List<TerminalAccount> {
        val list = ArrayList<TerminalAccount>(101)
        list.add(
            TerminalAccount(
                username = SecurityCryptoVault.resolveAdminUsername(),
                password = SecurityCryptoVault.resolveDefaultAdminPassword(),
                role = UserRole.ADMIN,
                dailyLimit = null,
                usedToday = 0,
                lastResetDate = "",
                firstLoginAt = null,
                expiresAt = null,
                status = AccountStatus.ACTIVE
            )
        )
        for (i in 1..100) {
            val userNum = i.toString().padStart(3, '0')
            list.add(
                TerminalAccount(
                    username = "user$userNum",
                    password = SecurityCryptoVault.deriveMemberPassword(i),
                    role = UserRole.USER,
                    dailyLimit = DEFAULT_USER_DAILY_LIMIT,
                    usedToday = 0,
                    lastResetDate = "",
                    firstLoginAt = null,
                    expiresAt = null,
                    status = AccountStatus.ACTIVE
                )
            )
        }
        return list
    }
}

object AuthTimeUtils {
    private val phnomPenhTz: TimeZone = TimeZone.getTimeZone("Asia/Phnom_Penh")

    fun todayGmt7Date(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = phnomPenhTz
        }
        return sdf.format(Date(nowMs))
    }

    fun formatGmt7DateTime(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = phnomPenhTz
        }
        return sdf.format(Date(epochMs))
    }

    fun formatGmt7DateShort(epochMs: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = phnomPenhTz
        }
        return sdf.format(Date(epochMs))
    }
}
