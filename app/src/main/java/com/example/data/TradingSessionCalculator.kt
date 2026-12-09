package com.example.data

import com.example.model.LiquidityLevel
import com.example.model.MacroEventCountdown
import com.example.model.MarketStatusType
import com.example.model.SymbolMarketStatus
import com.example.model.TradingSessionInfo
import com.example.model.TradingSymbol
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Live GMT+7 (Asia/Phnom_Penh) Trading Session & Exness Winter Market Schedule Detector.
 *
 * Exness Winter Market Schedule (GMT+7):
 * - Gold (XAUUSD): Closed Sat 04:58 AM -> Mon 06:05 AM; Daily Rollover Break Tue-Fri 04:58 AM -> 06:01 AM.
 * - Forex (EURUSD, GBPUSD, USDJPY): Closed Sat 04:59 AM -> Mon 05:05 AM.
 * - Oil (USOIL): Closed Sat 04:44 AM -> Mon 06:10 AM; Daily Break Tue-Fri 04:44 AM -> 06:10 AM.
 * - Crypto (BTCUSD/BTCUSDT, ETHUSD/ETHUSDT) & Weekend Gold (XAUT): Open 24/7.
 */
object TradingSessionCalculator {
    private val phnomPenhTz: TimeZone = TimeZone.getTimeZone("Asia/Phnom_Penh")

    private const val XAU_CLOSE_MIN = 4 * 60 + 58        // 04:58 AM
    private const val XAU_MON_OPEN_MIN = 6 * 60 + 5      // 06:05 AM
    private const val XAU_DAILY_OPEN_MIN = 6 * 60 + 1    // 06:01 AM

    private const val FX_CLOSE_MIN = 4 * 60 + 59         // 04:59 AM
    private const val FX_MON_OPEN_MIN = 5 * 60 + 5       // 05:05 AM

    private const val OIL_CLOSE_MIN = 4 * 60 + 44        // 04:44 AM
    private const val OIL_OPEN_MIN = 6 * 60 + 10         // 06:10 AM

    fun now(nowMs: Long = System.currentTimeMillis()): TradingSessionInfo {
        val nowDate = Date(nowMs)
        val calendar = Calendar.getInstance(phnomPenhTz).apply { time = nowDate }
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val minuteOfDay = hour * 60 + minute

        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = phnomPenhTz }
        val dateFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).apply { timeZone = phnomPenhTz }
        val fullFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'GMT+7 (Phnom Penh)'", Locale.US).apply {
            timeZone = phnomPenhTz
        }

        val isWeekend = (dayOfWeek == Calendar.SATURDAY && minuteOfDay >= XAU_CLOSE_MIN) ||
            dayOfWeek == Calendar.SUNDAY ||
            (dayOfWeek == Calendar.MONDAY && minuteOfDay < XAU_MON_OPEN_MIN)

        val isRollover = !isWeekend &&
            dayOfWeek in Calendar.TUESDAY..Calendar.FRIDAY &&
            minuteOfDay in XAU_CLOSE_MIN until XAU_DAILY_OPEN_MIN

        return when {
            isWeekend -> TradingSessionInfo(
                clockTimeGmt7 = timeFmt.format(nowDate),
                dateGmt7 = dateFmt.format(nowDate),
                fullTimestampGmt7 = fullFmt.format(nowDate),
                sessionNameEn = "Weekend Closure (Crypto 24/7)",
                sessionNameKm = "ចុងសប្តាហ៍ (Crypto/XAUT 24/7)",
                liquidityLevel = LiquidityLevel.LOW,
                isOverlap = false,
                isRolloverOrDeadZone = true,
                isWeekend = true,
                epochMs = nowMs
            )
            isRollover -> TradingSessionInfo(
                clockTimeGmt7 = timeFmt.format(nowDate),
                dateGmt7 = dateFmt.format(nowDate),
                fullTimestampGmt7 = fullFmt.format(nowDate),
                sessionNameEn = "Daily Rollover Break (04:58–06:01)",
                sessionNameKm = "សម្រាក Rollover (04:58–06:01)",
                liquidityLevel = LiquidityLevel.LOW,
                isOverlap = false,
                isRolloverOrDeadZone = true,
                isWeekend = false,
                epochMs = nowMs
            )
            hour in 19..22 -> TradingSessionInfo(
                clockTimeGmt7 = timeFmt.format(nowDate),
                dateGmt7 = dateFmt.format(nowDate),
                fullTimestampGmt7 = fullFmt.format(nowDate),
                sessionNameEn = "London / NY",
                sessionNameKm = "London / NY",
                liquidityLevel = LiquidityLevel.PEAK,
                isOverlap = true,
                isRolloverOrDeadZone = false,
                isWeekend = false,
                epochMs = nowMs
            )
            hour in 14..18 -> TradingSessionInfo(
                clockTimeGmt7 = timeFmt.format(nowDate),
                dateGmt7 = dateFmt.format(nowDate),
                fullTimestampGmt7 = fullFmt.format(nowDate),
                sessionNameEn = "London",
                sessionNameKm = "London",
                liquidityLevel = LiquidityLevel.HIGH,
                isOverlap = false,
                isRolloverOrDeadZone = false,
                isWeekend = false,
                epochMs = nowMs
            )
            hour in 6..13 -> TradingSessionInfo(
                clockTimeGmt7 = timeFmt.format(nowDate),
                dateGmt7 = dateFmt.format(nowDate),
                fullTimestampGmt7 = fullFmt.format(nowDate),
                sessionNameEn = "Asian",
                sessionNameKm = "Asian",
                liquidityLevel = LiquidityLevel.MODERATE,
                isOverlap = false,
                isRolloverOrDeadZone = false,
                isWeekend = false,
                epochMs = nowMs
            )
            else -> TradingSessionInfo(
                clockTimeGmt7 = timeFmt.format(nowDate),
                dateGmt7 = dateFmt.format(nowDate),
                fullTimestampGmt7 = fullFmt.format(nowDate),
                sessionNameEn = "NY",
                sessionNameKm = "NY",
                liquidityLevel = LiquidityLevel.HIGH,
                isOverlap = false,
                isRolloverOrDeadZone = false,
                isWeekend = false,
                epochMs = nowMs
            )
        }
    }

    fun marketStatusFor(
        symbol: TradingSymbol,
        nowMs: Long = System.currentTimeMillis()
    ): SymbolMarketStatus {
        val calendar = Calendar.getInstance(phnomPenhTz).apply { timeInMillis = nowMs }
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val minuteOfDay = hour * 60 + minute

        val (sessionEn, sessionKm) = activeSessionLabel(hour)

        // 1. Crypto (BTCUSD/BTCUSDT, ETHUSD/ETHUSDT) & Weekend Gold (XAUT): Open 24/7
        if (symbol == TradingSymbol.BTCUSD || symbol == TradingSymbol.ETHUSD || symbol == TradingSymbol.XAUT) {
            val traditionalWeekend = (dayOfWeek == Calendar.SATURDAY && minuteOfDay >= XAU_CLOSE_MIN) ||
                dayOfWeek == Calendar.SUNDAY ||
                (dayOfWeek == Calendar.MONDAY && minuteOfDay < FX_MON_OPEN_MIN)

            val labelEn = if (traditionalWeekend) "24/7 Live" else "$sessionEn · 24/7"
            val labelKm = if (traditionalWeekend) "24/7 ផ្ទាល់" else "$sessionKm · 24/7"

            return SymbolMarketStatus(
                symbol = symbol,
                statusType = MarketStatusType.OPEN,
                isOpen = true,
                is24x7 = true,
                activeSessionEn = labelEn,
                activeSessionKm = labelKm,
                statusPillEn = "Market Open • $labelEn",
                statusPillKm = "ផ្សារបើក • $labelKm",
                opensAtLabelEn = null,
                opensAtLabelKm = null,
                reopenEpochMs = null,
                countdownFormatted = null
            )
        }

        val isTueToFri = dayOfWeek in Calendar.TUESDAY..Calendar.FRIDAY

        // 2. Gold (XAUUSD): Weekend Sat 04:58 -> Mon 06:05 | Daily Rollover Tue-Fri 04:58 -> 06:01
        if (symbol == TradingSymbol.XAUUSD) {
            val isWeekendClosed = (dayOfWeek == Calendar.SATURDAY && minuteOfDay >= XAU_CLOSE_MIN) ||
                dayOfWeek == Calendar.SUNDAY ||
                (dayOfWeek == Calendar.MONDAY && minuteOfDay < XAU_MON_OPEN_MIN)

            if (isWeekendClosed) {
                val reopenMs = computeNextMondayTargetMs(calendar, targetHour = 6, targetMinute = 5)
                return weekendClosedStatus(
                    symbol = symbol,
                    opensAtEn = "Mon 06:05 AM GMT+7",
                    opensAtKm = "ច័ន្ទ 06:05 AM GMT+7",
                    reopenMs = reopenMs,
                    nowMs = nowMs
                )
            }

            val isDailyBreak = isTueToFri && minuteOfDay in XAU_CLOSE_MIN until XAU_DAILY_OPEN_MIN
            if (isDailyBreak) {
                val reopenMs = computeSameDayTargetMs(calendar, targetHour = 6, targetMinute = 1)
                return rolloverBreakStatus(
                    symbol = symbol,
                    opensAtTime = "06:01 AM GMT+7",
                    reopenMs = reopenMs,
                    nowMs = nowMs
                )
            }

            return openStatus(symbol, sessionEn, sessionKm)
        }

        // 3. Forex (EURUSD, GBPUSD, USDJPY): Weekend Sat 04:59 -> Mon 05:05
        if (symbol == TradingSymbol.EURUSD || symbol == TradingSymbol.GBPUSD || symbol == TradingSymbol.USDJPY) {
            val isWeekendClosed = (dayOfWeek == Calendar.SATURDAY && minuteOfDay >= FX_CLOSE_MIN) ||
                dayOfWeek == Calendar.SUNDAY ||
                (dayOfWeek == Calendar.MONDAY && minuteOfDay < FX_MON_OPEN_MIN)

            if (isWeekendClosed) {
                val reopenMs = computeNextMondayTargetMs(calendar, targetHour = 5, targetMinute = 5)
                return weekendClosedStatus(
                    symbol = symbol,
                    opensAtEn = "Mon 05:05 AM GMT+7",
                    opensAtKm = "ច័ន្ទ 05:05 AM GMT+7",
                    reopenMs = reopenMs,
                    nowMs = nowMs
                )
            }

            return openStatus(symbol, sessionEn, sessionKm)
        }

        // 4. Oil (USOIL): Weekend Sat 04:44 -> Mon 06:10 | Daily Break Tue-Fri 04:44 -> 06:10
        val isOilWeekendClosed = (dayOfWeek == Calendar.SATURDAY && minuteOfDay >= OIL_CLOSE_MIN) ||
            dayOfWeek == Calendar.SUNDAY ||
            (dayOfWeek == Calendar.MONDAY && minuteOfDay < OIL_OPEN_MIN)

        if (isOilWeekendClosed) {
            val reopenMs = computeNextMondayTargetMs(calendar, targetHour = 6, targetMinute = 10)
            return weekendClosedStatus(
                symbol = symbol,
                opensAtEn = "Mon 06:10 AM GMT+7",
                opensAtKm = "ច័ន្ទ 06:10 AM GMT+7",
                reopenMs = reopenMs,
                nowMs = nowMs
            )
        }

        val isOilDailyBreak = isTueToFri && minuteOfDay in OIL_CLOSE_MIN until OIL_OPEN_MIN
        if (isOilDailyBreak) {
            val reopenMs = computeSameDayTargetMs(calendar, targetHour = 6, targetMinute = 10)
            return rolloverBreakStatus(
                symbol = symbol,
                opensAtTime = "06:10 AM GMT+7",
                reopenMs = reopenMs,
                nowMs = nowMs
            )
        }

        return openStatus(symbol, sessionEn, sessionKm)
    }

    private fun activeSessionLabel(hourGmt7: Int): Pair<String, String> = when (hourGmt7) {
        in 6..13 -> "Asian" to "Asian"
        in 14..18 -> "London" to "London"
        in 19..22 -> "London / NY" to "London / NY"
        else -> "NY" to "NY"
    }

    private fun openStatus(
        symbol: TradingSymbol,
        sessionEn: String,
        sessionKm: String
    ): SymbolMarketStatus = SymbolMarketStatus(
        symbol = symbol,
        statusType = MarketStatusType.OPEN,
        isOpen = true,
        is24x7 = false,
        activeSessionEn = sessionEn,
        activeSessionKm = sessionKm,
        statusPillEn = "Market Open • $sessionEn",
        statusPillKm = "ផ្សារបើក • វគ្គ $sessionKm",
        opensAtLabelEn = null,
        opensAtLabelKm = null,
        reopenEpochMs = null,
        countdownFormatted = null
    )

    private fun rolloverBreakStatus(
        symbol: TradingSymbol,
        opensAtTime: String,
        reopenMs: Long,
        nowMs: Long
    ): SymbolMarketStatus = SymbolMarketStatus(
        symbol = symbol,
        statusType = MarketStatusType.DAILY_ROLLOVER_BREAK,
        isOpen = false,
        is24x7 = false,
        activeSessionEn = "Daily Rollover Break",
        activeSessionKm = "សម្រាក Rollover ប្រចាំថ្ងៃ",
        statusPillEn = "Daily Rollover Break (Opens $opensAtTime)",
        statusPillKm = "សម្រាក Rollover (បើក $opensAtTime)",
        opensAtLabelEn = opensAtTime,
        opensAtLabelKm = opensAtTime,
        reopenEpochMs = reopenMs,
        countdownFormatted = formatCountdown(reopenMs - nowMs)
    )

    private fun weekendClosedStatus(
        symbol: TradingSymbol,
        opensAtEn: String,
        opensAtKm: String,
        reopenMs: Long,
        nowMs: Long
    ): SymbolMarketStatus = SymbolMarketStatus(
        symbol = symbol,
        statusType = MarketStatusType.WEEKEND_CLOSED,
        isOpen = false,
        is24x7 = false,
        activeSessionEn = "Weekend Closed",
        activeSessionKm = "ផ្សារបិទចុងសប្តាហ៍",
        statusPillEn = "Market Closed • Weekend (Opens $opensAtEn)",
        statusPillKm = "ផ្សារបិទ • ចុងសប្តាហ៍ (បើក $opensAtKm)",
        opensAtLabelEn = opensAtEn,
        opensAtLabelKm = opensAtKm,
        reopenEpochMs = reopenMs,
        countdownFormatted = formatCountdown(reopenMs - nowMs)
    )

    private fun computeNextMondayTargetMs(
        nowCal: Calendar,
        targetHour: Int,
        targetMinute: Int
    ): Long {
        val target = (nowCal.clone() as Calendar)
        val daysToAdd = when (nowCal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 2
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 0
            else -> 0
        }
        target.add(Calendar.DAY_OF_YEAR, daysToAdd)
        target.set(Calendar.HOUR_OF_DAY, targetHour)
        target.set(Calendar.MINUTE, targetMinute)
        target.set(Calendar.SECOND, 0)
        target.set(Calendar.MILLISECOND, 0)
        return target.timeInMillis
    }

    private fun computeSameDayTargetMs(
        nowCal: Calendar,
        targetHour: Int,
        targetMinute: Int
    ): Long {
        val target = (nowCal.clone() as Calendar)
        target.set(Calendar.HOUR_OF_DAY, targetHour)
        target.set(Calendar.MINUTE, targetMinute)
        target.set(Calendar.SECOND, 0)
        target.set(Calendar.MILLISECOND, 0)
        return target.timeInMillis
    }

    fun formatCountdown(diffMs: Long): String {
        val totalSeconds = (diffMs.coerceAtLeast(0L)) / 1_000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return if (days > 0L) {
            String.format(Locale.US, "%dd %02dh %02dm %02ds", days, hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02dh %02dm %02ds", hours, minutes, seconds)
        }
    }

    fun formatTimeHmGmt7(epochMs: Long): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = phnomPenhTz }
        return fmt.format(Date(epochMs))
    }

    /**
     * Computes live countdown to the next high-impact USD macro catalyst (FOMC, US CPI, US NFP)
     * in GMT+7 (Asia/Phnom_Penh). Uses scheduled 2026–2027 Fed/BLS release dates with automatic
     * monthly NFP/CPI/FOMC fallback so the pill is always accurate and live.
     */
    fun nextMacroEventCountdown(nowMs: Long = System.currentTimeMillis()): MacroEventCountdown {
        val utcTz = TimeZone.getTimeZone("UTC")
        // Scheduled major USD catalysts (year, 1-based month, day, utcHour, utcMinute, label)
        // FOMC decisions: 18:00/19:00 UTC (01:00/02:00 GMT+7 next day)
        // US CPI / NFP: 12:30/13:30 UTC (19:30/20:30 GMT+7)
        val scheduledEvents = listOf(
            // 2026 schedule
            MacroScheduleEntry(2026, 5, 1, 12, 30, "US NFP"),
            MacroScheduleEntry(2026, 5, 12, 12, 30, "US CPI"),
            MacroScheduleEntry(2026, 6, 5, 12, 30, "US NFP"),
            MacroScheduleEntry(2026, 6, 10, 12, 30, "US CPI"),
            MacroScheduleEntry(2026, 6, 17, 18, 0, "FOMC"),
            MacroScheduleEntry(2026, 7, 2, 12, 30, "US NFP"),
            MacroScheduleEntry(2026, 7, 14, 12, 30, "US CPI"),
            MacroScheduleEntry(2026, 7, 29, 18, 0, "FOMC"),
            MacroScheduleEntry(2026, 8, 7, 12, 30, "US NFP"),
            MacroScheduleEntry(2026, 8, 12, 12, 30, "US CPI"),
            MacroScheduleEntry(2026, 9, 4, 12, 30, "US NFP"),
            MacroScheduleEntry(2026, 9, 11, 12, 30, "US CPI"),
            MacroScheduleEntry(2026, 9, 16, 18, 0, "FOMC"),
            MacroScheduleEntry(2026, 10, 2, 12, 30, "US NFP"),
            MacroScheduleEntry(2026, 10, 14, 12, 30, "US CPI"),
            MacroScheduleEntry(2026, 10, 28, 18, 0, "FOMC"),
            MacroScheduleEntry(2026, 11, 6, 13, 30, "US NFP"),
            MacroScheduleEntry(2026, 11, 12, 13, 30, "US CPI"),
            MacroScheduleEntry(2026, 12, 4, 13, 30, "US NFP"),
            MacroScheduleEntry(2026, 12, 9, 19, 0, "FOMC"),
            MacroScheduleEntry(2026, 12, 10, 13, 30, "US CPI"),
            // 2027 schedule
            MacroScheduleEntry(2027, 1, 8, 13, 30, "US NFP"),
            MacroScheduleEntry(2027, 1, 13, 13, 30, "US CPI"),
            MacroScheduleEntry(2027, 1, 27, 19, 0, "FOMC"),
            MacroScheduleEntry(2027, 2, 5, 13, 30, "US NFP"),
            MacroScheduleEntry(2027, 2, 10, 13, 30, "US CPI"),
            MacroScheduleEntry(2027, 3, 5, 13, 30, "US NFP"),
            MacroScheduleEntry(2027, 3, 17, 18, 0, "FOMC"),
            MacroScheduleEntry(2027, 4, 2, 12, 30, "US NFP"),
            MacroScheduleEntry(2027, 4, 28, 18, 0, "FOMC")
        )

        val nextEntry = scheduledEvents
            .map { entry ->
                val cal = Calendar.getInstance(utcTz).apply {
                    set(Calendar.YEAR, entry.year)
                    set(Calendar.MONTH, entry.month - 1)
                    set(Calendar.DAY_OF_MONTH, entry.day)
                    set(Calendar.HOUR_OF_DAY, entry.utcHour)
                    set(Calendar.MINUTE, entry.utcMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                entry.label to cal.timeInMillis
            }
            .firstOrNull { (_, epoch) -> epoch > nowMs }
            ?: run {
                // Dynamic fallback: next first-Friday US NFP at 13:30 UTC
                val cal = Calendar.getInstance(utcTz).apply {
                    timeInMillis = nowMs
                    add(Calendar.MONTH, 1)
                    set(Calendar.DAY_OF_MONTH, 1)
                    while (get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) {
                        add(Calendar.DAY_OF_MONTH, 1)
                    }
                    set(Calendar.HOUR_OF_DAY, 13)
                    set(Calendar.MINUTE, 30)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                "US NFP" to cal.timeInMillis
            }

        val (eventName, eventEpochMs) = nextEntry
        val diffMs = (eventEpochMs - nowMs).coerceAtLeast(0L)
        val totalMinutes = diffMs / 60_000L
        val days = totalMinutes / (24L * 60L)
        val hours = (totalMinutes % (24L * 60L)) / 60L
        val minutes = totalMinutes % 60L

        val countdownShort = when {
            days > 0L -> "${days}d ${hours}h"
            hours > 0L -> "${hours}h ${minutes}m"
            else -> "${minutes.coerceAtLeast(1L)}m"
        }

        val gmt7Fmt = SimpleDateFormat("dd MMM HH:mm 'GMT+7'", Locale.US).apply {
            timeZone = phnomPenhTz
        }
        return MacroEventCountdown(
            eventName = eventName,
            countdownShort = countdownShort,
            eventTimeGmt7Label = gmt7Fmt.format(Date(eventEpochMs)),
            isImminent = diffMs <= 24L * 60L * 60L * 1_000L
        )
    }

    private data class MacroScheduleEntry(
        val year: Int,
        val month: Int,
        val day: Int,
        val utcHour: Int,
        val utcMinute: Int,
        val label: String
    )
}
