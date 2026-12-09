package com.example.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import com.example.BuildConfig
import java.io.File
import java.security.MessageDigest

data class SecurityIntegrityReport(
    val isCompromised: Boolean,
    val reasonEn: String = "",
    val reasonKm: String = ""
)

data class ClockAuditResult(
    val isTampered: Boolean,
    val nextAnchorWallMs: Long,
    val nextAnchorElapsedMs: Long
)

/**
 * Runtime integrity, anti-tamper, anti-repackaging, anti-hooking, and anti-clock-rollback guard.
 * Enforces strict lockouts in release builds without blocking authorized development previews.
 */
object SecurityIntegrityGuard {

    // Allow 2 minutes of normal NTP/timezone drift before flagging backward clock rollback cheating
    private const val CLOCK_ROLLBACK_TOLERANCE_MS = 120_000L

    private val HOOKING_CLASSES = listOf(
        "de.robv.android.xposed.XposedBridge",
        "de.robv.android.xposed.XposedHelpers",
        "com.saurik.substrate.MS"
    )

    private val FRIDA_PATHS = listOf(
        "/data/local/tmp/frida-server",
        "/data/local/tmp/re.frida.server",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su"
    )

    fun evaluateEnvironment(context: Context): SecurityIntegrityReport {
        // 1. Live debugger attachment check (always block active JDB/JDWP attach in non-debug builds)
        if (!BuildConfig.DEBUG && (Debug.isDebuggerConnected() || Debug.waitingForDebugger())) {
            return SecurityIntegrityReport(
                isCompromised = true,
                reasonEn = "Active debugger detected. Execution halted for terminal protection.",
                reasonKm = "រកឃើញកម្មវិធី Debugger។ ប្រព័ន្ធសុវត្ថិភាពបានផ្អាកដំណើរការ។"
            )
        }

        // 2. Repackaged release APK check: FLAG_DEBUGGABLE patched into a release manifest
        val isFlagDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!BuildConfig.DEBUG && isFlagDebuggable) {
            return SecurityIntegrityReport(
                isCompromised = true,
                reasonEn = "Unauthorized APK modification detected (FLAG_DEBUGGABLE tampered).",
                reasonKm = "រកឃើញការកែប្រែឯកសារ APK ដោយគ្មានការអនុញ្ញាត។"
            )
        }

        // 3. Signing certificate integrity check (ensure APK has a valid signing certificate digest)
        val certHash = computeSigningCertificateSha256(context)
        if (!BuildConfig.DEBUG && certHash.isNullOrBlank()) {
            return SecurityIntegrityReport(
                isCompromised = true,
                reasonEn = "Invalid or stripped APK signing certificate.",
                reasonKm = "ហត្ថលេខាសុវត្ថិភាព APK មិនត្រឹមត្រូវ។"
            )
        }

        // 4. Runtime hooking framework detection (Xposed / Substrate / Frida)
        if (hasHookingFramework()) {
            return SecurityIntegrityReport(
                isCompromised = true,
                reasonEn = "Runtime hooking framework (Frida / Xposed) detected.",
                reasonKm = "រកឃើញឧបករណ៍លួចកែប្រែប្រព័ន្ធ (Frida / Xposed)។"
            )
        }

        // 5. Release-only Frida binary check
        if (!BuildConfig.DEBUG && hasFridaArtifacts()) {
            return SecurityIntegrityReport(
                isCompromised = true,
                reasonEn = "Tampered or rooted environment detected.",
                reasonKm = "រកឃើញបរិស្ថានទូរស័ព្ទដែលត្រូវបាន Root ឬកែប្រែ។"
            )
        }

        return SecurityIntegrityReport(isCompromised = false)
    }

    /**
     * Verifies monotonic clock progression against saved wall-clock & uptime anchors.
     * Detects backward clock manipulation aimed at cheating the 30-day license or 20/day quota.
     */
    fun auditClockRollback(
        anchorWallMs: Long?,
        anchorElapsedMs: Long?,
        nowWallMs: Long = System.currentTimeMillis(),
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): ClockAuditResult {
        if (anchorWallMs == null || anchorWallMs <= 0L || anchorElapsedMs == null || anchorElapsedMs <= 0L) {
            return ClockAuditResult(
                isTampered = false,
                nextAnchorWallMs = nowWallMs,
                nextAnchorElapsedMs = nowElapsedMs
            )
        }

        // Case A: Same boot session (monotonic uptime moved forward)
        if (nowElapsedMs >= anchorElapsedMs) {
            val expectedMinWallMs = anchorWallMs + (nowElapsedMs - anchorElapsedMs) - CLOCK_ROLLBACK_TOLERANCE_MS
            if (nowWallMs < expectedMinWallMs) {
                return ClockAuditResult(
                    isTampered = true,
                    nextAnchorWallMs = anchorWallMs,
                    nextAnchorElapsedMs = anchorElapsedMs
                )
            }
        } else {
            // Case B: Device rebooted — wall clock still must never jump backward below last seen time
            if (nowWallMs < anchorWallMs - CLOCK_ROLLBACK_TOLERANCE_MS) {
                return ClockAuditResult(
                    isTampered = true,
                    nextAnchorWallMs = anchorWallMs,
                    nextAnchorElapsedMs = anchorElapsedMs
                )
            }
        }

        return ClockAuditResult(
            isTampered = false,
            nextAnchorWallMs = maxOf(anchorWallMs, nowWallMs),
            nextAnchorElapsedMs = nowElapsedMs
        )
    }

    private fun hasHookingFramework(): Boolean {
        val loader = SecurityIntegrityGuard::class.java.classLoader
        for (className in HOOKING_CLASSES) {
            val present = runCatching {
                Class.forName(className, false, loader)
                true
            }.getOrDefault(false)
            if (present) return true
        }
        return false
    }

    private fun hasFridaArtifacts(): Boolean {
        for (path in FRIDA_PATHS) {
            if (runCatching { File(path).exists() }.getOrDefault(false)) {
                return true
            }
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun computeSigningCertificateSha256(context: Context): String? {
        return runCatching {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                info.signingInfo?.apkContentsSigners
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures
            }
            val firstCert = signatures?.firstOrNull()?.toByteArray() ?: return null
            val digest = MessageDigest.getInstance("SHA-256").digest(firstCert)
            digest.joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }
}
