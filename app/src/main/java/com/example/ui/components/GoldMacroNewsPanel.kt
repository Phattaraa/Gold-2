package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GoldMacroBias
import com.example.model.GoldMacroSnapshot
import com.example.model.GoldNewsDriver
import com.example.model.NewsGoldImpact
import com.example.model.NewsVolatilityAlert
import com.example.model.RedFolderUsdEvent
import com.example.model.UiLanguage
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import java.util.Locale

/**
 * Institutional Gold Macro News & Fundamental Bias Card (Chart & AI Signal Tabs).
 * Displays live DXY/US10Y telemetry, overall Gold Fundamental Bias (UP/DOWN/NEUTRAL),
 * Top 3 Active Gold Market Drivers with bilingual EN+KH causal chains, GMT+7 Red-Folder
 * USD Economic Calendar, and automatic 30m-pre / 15m-post High-Impact News Volatility Guard.
 */
@Composable
fun GoldMacroNewsPanel(
    copy: TerminalCopy,
    uiLanguage: UiLanguage,
    macroSnapshot: GoldMacroSnapshot?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    compactDefault: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val isKhmer = uiLanguage == UiLanguage.KHMER
    var expandedDetails by remember(compactDefault) { mutableStateOf(!compactDefault) }

    val bias = macroSnapshot?.overallBias ?: GoldMacroBias.NEUTRAL_AWAITING
    val biasAccent = when (bias) {
        GoldMacroBias.BULLISH_GOLD -> colors.buyText
        GoldMacroBias.BEARISH_GOLD -> colors.sellText
        GoldMacroBias.NEUTRAL_AWAITING -> colors.goldText
    }
    val biasBg = when (bias) {
        GoldMacroBias.BULLISH_GOLD -> colors.buyContainer
        GoldMacroBias.BEARISH_GOLD -> colors.sellContainer
        GoldMacroBias.NEUTRAL_AWAITING -> colors.goldContainer
    }
    val biasBorder = when (bias) {
        GoldMacroBias.BULLISH_GOLD -> colors.buyBorder
        GoldMacroBias.BEARISH_GOLD -> colors.sellBorder
        GoldMacroBias.NEUTRAL_AWAITING -> colors.gold.copy(alpha = 0.55f)
    }
    val biasIcon = when (bias) {
        GoldMacroBias.BULLISH_GOLD -> Icons.AutoMirrored.Rounded.TrendingUp
        GoldMacroBias.BEARISH_GOLD -> Icons.AutoMirrored.Rounded.TrendingDown
        GoldMacroBias.NEUTRAL_AWAITING -> Icons.Rounded.Schedule
    }
    val biasHeadline = when (bias) {
        GoldMacroBias.BULLISH_GOLD -> copy.macroBiasBullish
        GoldMacroBias.BEARISH_GOLD -> copy.macroBiasBearish
        GoldMacroBias.NEUTRAL_AWAITING -> copy.macroBiasNeutral
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("gold_macro_news_panel"),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (macroSnapshot?.activeVolatilityAlert != null) 1.4.dp else 1.dp,
            color = if (macroSnapshot?.activeVolatilityAlert != null) colors.sellBorder else colors.border
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Header Row: Title + GMT+7 Sync Stamp + Sync Button + Collapse Toggle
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
                        imageVector = Icons.Rounded.Newspaper,
                        contentDescription = null,
                        tint = colors.goldText,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = copy.macroCardTitle,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val syncStamp = macroSnapshot?.lastUpdatedGmt7?.let { "$it GMT+7" }
                            ?: if (isKhmer) "កំពុងទាញព័ត៌មាន…" else "Syncing live feeds…"
                        Text(
                            text = "XAUUSD / XAUT · $syncStamp",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.5.sp,
                            color = colors.textMuted
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(enabled = !isLoading, onClick = onRefresh)
                            .testTag("macro_news_refresh_button"),
                        color = colors.inputBg,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.8.dp,
                                    color = colors.goldText
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = copy.macroRefreshBtn,
                                    tint = colors.goldText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = copy.macroRefreshBtn,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.inputBg)
                            .clickable { expandedDetails = !expandedDetails }
                            .testTag("macro_news_expand_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (expandedDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expandedDetails) "Collapse news" else "Expand news",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 2. Automatic HIGH-IMPACT NEWS ALERT (30m before to 15m after Red-Folder USD release)
            macroSnapshot?.activeVolatilityAlert?.let { alert ->
                HighImpactVolatilityAlertBanner(
                    copy = copy,
                    isKhmer = isKhmer,
                    alert = alert
                )
            }

            // 3. Overall Fundamental Gold Bias Badge
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("macro_overall_gold_bias_badge"),
                color = biasBg,
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(1.dp, biasBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(biasAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = biasIcon,
                            contentDescription = null,
                            tint = biasAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = biasHeadline,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp,
                        lineHeight = 16.5.sp,
                        color = biasAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Live Intermarket Metrics Strip (DXY & US 10Y Treasury Yield -> Gold Inverse Readout)
            if (macroSnapshot != null && (macroSnapshot.dxyPrice != null || macroSnapshot.us10yYield != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    macroSnapshot.dxyPrice?.let { dxyPx ->
                        val chg = macroSnapshot.dxyChangePercent ?: 0.0
                        val goldEffectUp = chg < 0.0
                        IntermarketMetricChip(
                            title = "USD INDEX (DXY)",
                            value = String.format(Locale.US, "%.2f", dxyPx),
                            changeText = String.format(Locale.US, "%+.2f%%", chg),
                            goldEffectLabel = if (absVal(chg) < 0.05) "GOLD · FLAT" else if (goldEffectUp) copy.macroGoldUpBadge else copy.macroGoldDownBadge,
                            effectColor = if (absVal(chg) < 0.05) colors.goldText else if (goldEffectUp) colors.buyText else colors.sellText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    macroSnapshot.us10yYield?.let { yieldVal ->
                        val chg = macroSnapshot.us10yChangePercent ?: 0.0
                        val goldEffectUp = chg < 0.0
                        IntermarketMetricChip(
                            title = "US 10Y YIELD",
                            value = String.format(Locale.US, "%.2f%%", yieldVal),
                            changeText = String.format(Locale.US, "%+.2f%%", chg),
                            goldEffectLabel = if (absVal(chg) < 0.15) "GOLD · FLAT" else if (goldEffectUp) copy.macroGoldUpBadge else copy.macroGoldDownBadge,
                            effectColor = if (absVal(chg) < 0.15) colors.goldText else if (goldEffectUp) colors.buyText else colors.sellText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 5. Expanded Details: Top 3 Active Gold Drivers + Red-Folder USD Economic Calendar (GMT+7)
            if (expandedDetails && macroSnapshot != null) {
                if (macroSnapshot.topDrivers.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            text = copy.macroTopDriversTitle,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = colors.textMuted
                        )
                        macroSnapshot.topDrivers.forEach { driver ->
                            GoldDriverRow(
                                copy = copy,
                                isKhmer = isKhmer,
                                driver = driver
                            )
                        }
                    }
                }

                if (macroSnapshot.upcomingRedFolderEvents.isNotEmpty()) {
                    HorizontalDivider(color = colors.border.copy(alpha = 0.7f), thickness = 1.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = colors.sellText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = copy.macroCalendarTitle,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = colors.textMuted
                            )
                        }
                        macroSnapshot.upcomingRedFolderEvents.take(4).forEach { ev ->
                            RedFolderCalendarRow(
                                copy = copy,
                                isKhmer = isKhmer,
                                event = ev
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighImpactVolatilityAlertBanner(
    copy: TerminalCopy,
    isKhmer: Boolean,
    alert: NewsVolatilityAlert
) {
    val colors = LocalTerminalColors.current
    val timingText = if (alert.isPreRelease) {
        if (isKhmer) "ក្នុងរយៈពេល ${alert.minutesOffset} នាទីទៀត" else "IN ${alert.minutesOffset} MIN"
    } else {
        if (isKhmer) "ទើបចេញ ${alert.minutesOffset} នាទីមុន" else "${alert.minutesOffset} MIN AGO"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("macro_high_impact_alert_banner"),
        color = colors.sellContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, colors.sellBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = copy.macroVolatilityAlertTitle,
                tint = colors.sellText,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${copy.macroVolatilityAlertTitle} · $timingText",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    color = colors.sellText
                )
                Text(
                    text = "${alert.event.title} (${alert.event.timeGmt7})",
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = colors.textPrimary
                )
                Text(
                    text = copy.macroVolatilityAdvice,
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 11.sp,
                    lineHeight = 15.5.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun IntermarketMetricChip(
    title: String,
    value: String,
    changeText: String,
    goldEffectLabel: String,
    effectColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = modifier,
        color = colors.inputBg,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.5.sp,
                    color = colors.textMuted,
                    maxLines = 1
                )
                Text(
                    text = goldEffectLabel,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.5.sp,
                    color = effectColor,
                    maxLines = 1
                )
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.5.sp,
                    color = colors.textPrimary
                )
                Text(
                    text = changeText,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun GoldDriverRow(
    copy: TerminalCopy,
    isKhmer: Boolean,
    driver: GoldNewsDriver
) {
    val colors = LocalTerminalColors.current
    val (badgeLabel, badgeTextColor, badgeBg, badgeBorder) = when (driver.impact) {
        NewsGoldImpact.GOLD_UP -> DriverBadgeStyle(
            copy.macroGoldUpBadge,
            colors.buyText,
            colors.buyContainer,
            colors.buyBorder
        )
        NewsGoldImpact.GOLD_DOWN -> DriverBadgeStyle(
            copy.macroGoldDownBadge,
            colors.sellText,
            colors.sellContainer,
            colors.sellBorder
        )
        NewsGoldImpact.NEUTRAL -> DriverBadgeStyle(
            copy.macroGoldNeutralBadge,
            colors.goldText,
            colors.goldContainer,
            colors.gold.copy(alpha = 0.5f)
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.cardElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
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
                    Surface(
                        color = colors.inputBg,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = driver.categoryTag,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            color = colors.goldText,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = driver.publishedTimeGmt7,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, badgeBorder)
                ) {
                    Text(
                        text = badgeLabel,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.5.sp,
                        color = badgeTextColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = driver.headline,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Concise 1-line Khmer + English causal reason explaining UP/DOWN push on Gold
            val causalText = if (isKhmer) {
                "${driver.causalReasonKm}\n${driver.causalReasonEn}"
            } else {
                driver.causalReasonEn
            }
            Text(
                text = causalText,
                fontFamily = NotoSansKhmerFamily,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                color = badgeTextColor.copy(alpha = 0.92f)
            )
        }
    }
}

@Composable
private fun RedFolderCalendarRow(
    copy: TerminalCopy,
    isKhmer: Boolean,
    event: RedFolderUsdEvent
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.inputBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (event.isTodayGmt7) colors.sellBorder else colors.border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.sell)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = event.title,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (event.isTodayGmt7) {
                        Surface(
                            color = colors.sellContainer,
                            shape = RoundedCornerShape(5.dp),
                            border = BorderStroke(1.dp, colors.sellBorder)
                        ) {
                            Text(
                                text = copy.macroTodayBadge,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 8.sp,
                                color = colors.sellText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (isKhmer) event.goldRuleKm else event.goldRuleEn,
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 10.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = event.timeGmt7,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = colors.goldText
                )
                Text(
                    text = event.dateGmt7,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = colors.textMuted
                )
            }
        }
    }
}

private data class DriverBadgeStyle(
    val label: String,
    val textColor: Color,
    val bgColor: Color,
    val borderColor: Color
)

private fun absVal(v: Double): Double = if (v < 0.0) -v else v
