package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.TradingSessionInfo
import com.example.model.UiLanguage
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import kotlinx.coroutines.flow.StateFlow
import java.util.Calendar
import java.util.TimeZone

private const val ASIAN_START_MIN = 6 * 60      // 06:00 GMT+7
private const val ASIAN_END_MIN = 14 * 60       // 14:00 GMT+7
private const val LONDON_START_MIN = 14 * 60    // 14:00 GMT+7
private const val LONDON_END_MIN = 17 * 60      // 17:00 GMT+7
private const val NY_OVERLAP_START_MIN = 19 * 60 // 19:00 GMT+7
private const val NY_OVERLAP_END_MIN = 23 * 60   // 23:00 GMT+7
private const val MINUTES_PER_DAY = 24 * 60

private enum class ActiveKillzoneWindow {
    ASIAN_RANGE,
    LONDON_KILLZONE,
    NY_OVERLAP,
    OFF_HOURS,
    WEEKEND
}

/**
 * Live GMT+7 (Asia/Phnom_Penh) Session Killzone & Asian Range timeline bar.
 * Displays Asian Range (06:00–14:00), London Killzone (14:00–17:00), and NY Overlap (19:00–23:00)
 * on a 24-hour institutional track with a live moving time cursor and high-liquidity highlight badge.
 */
@Composable
fun Gmt7KillzoneBar(
    copy: TerminalCopy,
    uiLanguage: UiLanguage,
    sessionFlow: StateFlow<TradingSessionInfo>,
    isLiveFxActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val sessionInfo by sessionFlow.collectAsStateWithLifecycle()

    val phnomPenhCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Phnom_Penh")).apply {
        timeInMillis = sessionInfo.epochMs
    }
    val hour = phnomPenhCal.get(Calendar.HOUR_OF_DAY)
    val minute = phnomPenhCal.get(Calendar.MINUTE)
    val minuteOfDay = (hour * 60 + minute).coerceIn(0, MINUTES_PER_DAY - 1)
    val nowFraction = minuteOfDay / MINUTES_PER_DAY.toFloat()

    val activeWindow = when {
        sessionInfo.isWeekend -> ActiveKillzoneWindow.WEEKEND
        minuteOfDay in LONDON_START_MIN until LONDON_END_MIN -> ActiveKillzoneWindow.LONDON_KILLZONE
        minuteOfDay in NY_OVERLAP_START_MIN until NY_OVERLAP_END_MIN -> ActiveKillzoneWindow.NY_OVERLAP
        minuteOfDay in ASIAN_START_MIN until ASIAN_END_MIN -> ActiveKillzoneWindow.ASIAN_RANGE
        else -> ActiveKillzoneWindow.OFF_HOURS
    }

    val isHighLiquidityKillzone = activeWindow == ActiveKillzoneWindow.LONDON_KILLZONE ||
        activeWindow == ActiveKillzoneWindow.NY_OVERLAP

    val asianColor = colors.info
    val londonColor = colors.gold
    val nyOverlapColor = colors.buy

    val statusText: String
    val statusAccent: Color
    val statusBg: Color
    val statusBorder: Color

    when (activeWindow) {
        ActiveKillzoneWindow.LONDON_KILLZONE -> {
            statusText = "${copy.killzoneActiveBadge} · London"
            statusAccent = colors.goldText
            statusBg = colors.goldContainer
            statusBorder = colors.gold.copy(alpha = 0.65f)
        }
        ActiveKillzoneWindow.NY_OVERLAP -> {
            statusText = "${copy.killzoneActiveBadge} · NY Overlap"
            statusAccent = colors.buyText
            statusBg = colors.buyContainer
            statusBorder = colors.buyBorder
        }
        ActiveKillzoneWindow.ASIAN_RANGE -> {
            statusText = if (uiLanguage == UiLanguage.KHMER) {
                "ASIAN RANGE · កំពុងបង្កើតតំបន់សាច់ប្រាក់"
            } else {
                "ASIAN RANGE · LIQUIDITY BUILDUP"
            }
            statusAccent = colors.info
            statusBg = colors.info.copy(alpha = 0.14f)
            statusBorder = colors.info.copy(alpha = 0.45f)
        }
        ActiveKillzoneWindow.WEEKEND -> {
            statusText = if (uiLanguage == UiLanguage.KHMER) {
                "ចុងសប្តាហ៍ · Crypto/XAUT 24/7"
            } else {
                "WEEKEND · 24/7 CRYPTO / XAUT ONLY"
            }
            statusAccent = colors.standbyText
            statusBg = colors.standbyContainer
            statusBorder = colors.standbyBorder
        }
        ActiveKillzoneWindow.OFF_HOURS -> {
            statusText = copy.killzoneOffHoursBadge
            statusAccent = colors.textSecondary
            statusBg = colors.inputBg
            statusBorder = colors.border
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isHighLiquidityKillzone && isLiveFxActive) {
                    Modifier.shimmerGoldBorder(
                        shape = RoundedCornerShape(16.dp),
                        enabled = true,
                        borderWidth = 1.3.dp,
                        baseColor = statusBorder
                    )
                } else Modifier
            )
            .testTag("gmt7_killzone_bar"),
        color = colors.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isHighLiquidityKillzone) statusBorder else colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Top Row: Title + Live GMT+7 Clock
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isHighLiquidityKillzone) Icons.Rounded.Bolt else Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = if (isHighLiquidityKillzone) statusAccent else colors.goldText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = copy.killzoneTitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${sessionInfo.clockTimeGmt7.substring(0, 5)} GMT+7",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = colors.goldText
                )
            }

            // Active Killzone Status Highlight Pill
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("killzone_status_pill"),
                color = statusBg,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, statusBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusAccent)
                    )
                    Text(
                        text = statusText,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = statusAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 24-Hour GMT+7 Visual Session Timeline Canvas
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val trackColor = colors.inputBg
                val cursorColor = colors.textPrimary
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val trackY = h * 0.25f
                    val trackH = h * 0.50f
                    val corner = CornerRadius(trackH * 0.5f, trackH * 0.5f)

                    // Base 24h dark glass track
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(0f, trackY),
                        size = Size(w, trackH),
                        cornerRadius = corner
                    )

                    fun drawZone(startMin: Int, endMin: Int, tint: Color, active: Boolean) {
                        val x1 = (startMin / MINUTES_PER_DAY.toFloat()) * w
                        val x2 = (endMin / MINUTES_PER_DAY.toFloat()) * w
                        drawRoundRect(
                            color = tint.copy(alpha = if (active) 0.92f else 0.36f),
                            topLeft = Offset(x1, trackY),
                            size = Size((x2 - x1).coerceAtLeast(2f), trackH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }

                    drawZone(
                        ASIAN_START_MIN,
                        ASIAN_END_MIN,
                        asianColor,
                        activeWindow == ActiveKillzoneWindow.ASIAN_RANGE
                    )
                    drawZone(
                        LONDON_START_MIN,
                        LONDON_END_MIN,
                        londonColor,
                        activeWindow == ActiveKillzoneWindow.LONDON_KILLZONE
                    )
                    drawZone(
                        NY_OVERLAP_START_MIN,
                        NY_OVERLAP_END_MIN,
                        nyOverlapColor,
                        activeWindow == ActiveKillzoneWindow.NY_OVERLAP
                    )

                    // Live GMT+7 Current Time Cursor Needle + Halo Dot
                    val cursorX = (nowFraction * w).coerceIn(3.dp.toPx(), w - 3.dp.toPx())
                    drawLine(
                        color = cursorColor,
                        start = Offset(cursorX, 1.dp.toPx()),
                        end = Offset(cursorX, h - 1.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawCircle(
                        color = statusAccent.copy(alpha = 0.35f),
                        radius = 5.5.dp.toPx(),
                        center = Offset(cursorX, h * 0.5f)
                    )
                    drawCircle(
                        color = cursorColor,
                        radius = 2.8.dp.toPx(),
                        center = Offset(cursorX, h * 0.5f)
                    )
                }

                // Hour Scale Labels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("00:00", "06:00", "14:00", "17:00", "19:00", "23:00").forEach { tick ->
                        Text(
                            text = tick,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = colors.textMuted
                        )
                    }
                }
            }

            // Three Session Schedule Pills (Asian Range · London Killzone · NY Overlap)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KillzoneSegmentPill(
                    title = copy.killzoneAsianLabel,
                    windowRange = "06:00–14:00",
                    accent = asianColor,
                    isActive = activeWindow == ActiveKillzoneWindow.ASIAN_RANGE,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kz_pill_asian")
                )
                KillzoneSegmentPill(
                    title = copy.killzoneLondonLabel,
                    windowRange = "14:00–17:00",
                    accent = londonColor,
                    isActive = activeWindow == ActiveKillzoneWindow.LONDON_KILLZONE,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kz_pill_london")
                )
                KillzoneSegmentPill(
                    title = copy.killzoneNyOverlapLabel,
                    windowRange = "19:00–23:00",
                    accent = nyOverlapColor,
                    isActive = activeWindow == ActiveKillzoneWindow.NY_OVERLAP,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kz_pill_ny_overlap")
                )
            }
        }
    }
}

@Composable
private fun KillzoneSegmentPill(
    title: String,
    windowRange: String,
    accent: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) accent.copy(alpha = 0.16f) else colors.inputBg)
            .border(
                width = if (isActive) 1.2.dp else 1.dp,
                color = if (isActive) accent else colors.border,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 7.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (isActive) accent else accent.copy(alpha = 0.45f))
            )
            Text(
                text = title,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (isActive) accent else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = windowRange,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            fontSize = 9.5.sp,
            color = if (isActive) colors.textPrimary else colors.textMuted,
            maxLines = 1
        )
    }
}
