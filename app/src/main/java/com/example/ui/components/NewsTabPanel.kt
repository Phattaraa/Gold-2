package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TradingSessionCalculator
import com.example.model.GoldMacroBias
import com.example.model.GoldMacroSnapshot
import com.example.model.GoldNewsDriver
import com.example.model.NewsGoldImpact
import com.example.model.RedFolderUsdEvent
import com.example.model.TradingSessionInfo
import com.example.model.UiLanguage
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs

private enum class NewsFeedFilter {
    ALL,
    GOLD_UP,
    GOLD_DOWN,
    HIGH_VOL
}

/**
 * Dedicated "News" (ព័ត៌មាន) Tab Screen for Xaut Signal.
 *
 * Includes:
 * 1. Prominent XAUUSD / XAUT Fundamental Bias Hero Card (Bullish / Bearish / Neutral)
 *    with live DXY & US10Y metrics.
 * 2. Live Gold & USD Macro News Feed with GMT+7 timestamps, GOLD UP ↑ / GOLD DOWN ↓ /
 *    HIGH VOLATILITY ⚡ tags, and bilingual English + Khmer 1-sentence impact explanations.
 * 3. Today's Red-Folder USD Economic Calendar (GMT+7) with Forecast vs. Previous numbers,
 *    live 1-second ticking countdown timer, and automatic 30-min High-Impact Spread Warning.
 */
@Composable
fun NewsTabPanel(
    copy: TerminalCopy,
    uiLanguage: UiLanguage,
    macroSnapshot: GoldMacroSnapshot?,
    isLoading: Boolean,
    sessionFlow: StateFlow<TradingSessionInfo>,
    onRefresh: () -> Unit,
    onGoToAiSignal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val isKhmer = uiLanguage == UiLanguage.KHMER
    var activeFilter by remember { mutableStateOf(NewsFeedFilter.ALL) }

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
        GoldMacroBias.NEUTRAL_AWAITING -> colors.gold.copy(alpha = 0.6f)
    }
    val biasIcon = when (bias) {
        GoldMacroBias.BULLISH_GOLD -> Icons.AutoMirrored.Rounded.TrendingUp
        GoldMacroBias.BEARISH_GOLD -> Icons.AutoMirrored.Rounded.TrendingDown
        GoldMacroBias.NEUTRAL_AWAITING -> Icons.Rounded.Schedule
    }
    val biasFullText = when (bias) {
        GoldMacroBias.BULLISH_GOLD -> copy.newsBiasBullishFull
        GoldMacroBias.BEARISH_GOLD -> copy.newsBiasBearishFull
        GoldMacroBias.NEUTRAL_AWAITING -> copy.newsBiasNeutralFull
    }

    val allFeed = macroSnapshot?.allNewsItems.orEmpty()
    val filteredFeed = remember(allFeed, activeFilter) {
        when (activeFilter) {
            NewsFeedFilter.ALL -> allFeed
            NewsFeedFilter.GOLD_UP -> allFeed.filter { it.impact == NewsGoldImpact.GOLD_UP }
            NewsFeedFilter.GOLD_DOWN -> allFeed.filter { it.impact == NewsGoldImpact.GOLD_DOWN }
            NewsFeedFilter.HIGH_VOL -> allFeed.filter { it.isHighVolatility || it.impact == NewsGoldImpact.NEUTRAL }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_tab_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Gold Macro Bias & News Impact Hero Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("news_bias_header_card"),
            color = colors.card,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.3.dp, biasBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                // Title + Refresh Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = colors.goldText,
                            modifier = Modifier.size(19.dp)
                        )
                        Column {
                            Text(
                                text = copy.newsTabBiasHeaderTitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val updatedText = macroSnapshot?.lastUpdatedGmt7?.let {
                                "GMT+7 (Phnom Penh) · Synced $it"
                            } ?: if (isKhmer) "កំពុងទាញព័ត៌មានទីផ្សារ…" else "Syncing live Gold & USD feeds…"
                            Text(
                                text = updatedText,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.5.sp,
                                color = colors.textMuted
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("news_tab_refresh_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.inputBg,
                            contentColor = colors.goldText
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = colors.goldText
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = copy.macroRefreshBtn,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = copy.macroRefreshBtn,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        )
                    }
                }

                // Prominent Directional Fundamental Bias Banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = biasBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.1.dp, biasBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(biasAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = biasIcon,
                                contentDescription = null,
                                tint = biasAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = biasFullText,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = biasAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Live DXY & US10Y Yield Telemetry Row
                if (macroSnapshot != null && (macroSnapshot.dxyPrice != null || macroSnapshot.us10yYield != null)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        macroSnapshot.dxyPrice?.let { px ->
                            val chg = macroSnapshot.dxyChangePercent ?: 0.0
                            val goldUp = chg < 0.0
                            NewsMacroMetricBox(
                                label = "USD INDEX (DXY)",
                                value = String.format(Locale.US, "%.2f", px),
                                change = String.format(Locale.US, "%+.2f%%", chg),
                                badge = if (abs(chg) < 0.05) "FLAT" else if (goldUp) copy.macroGoldUpBadge else copy.macroGoldDownBadge,
                                badgeColor = if (abs(chg) < 0.05) colors.goldText else if (goldUp) colors.buyText else colors.sellText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        macroSnapshot.us10yYield?.let { y ->
                            val chg = macroSnapshot.us10yChangePercent ?: 0.0
                            val goldUp = chg < 0.0
                            NewsMacroMetricBox(
                                label = "US 10Y YIELD",
                                value = String.format(Locale.US, "%.2f%%", y),
                                change = String.format(Locale.US, "%+.2f%%", chg),
                                badge = if (abs(chg) < 0.15) "FLAT" else if (goldUp) copy.macroGoldUpBadge else copy.macroGoldDownBadge,
                                badgeColor = if (abs(chg) < 0.15) colors.goldText else if (goldUp) colors.buyText else colors.sellText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Auto-Connected to Generate AI Signal Strip
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.inputBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.buyText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = copy.newsAutoConnectedBadge,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable(onClick = onGoToAiSignal)
                                .testTag("news_jump_to_ai_signal_btn"),
                            color = colors.goldContainer,
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.goldText,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = copy.newsOpenAiSignalBtn,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = colors.goldText
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Live Gold & USD Macro News Feed Section
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("news_live_feed_section"),
            color = colors.card,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Newspaper,
                            contentDescription = null,
                            tint = colors.goldText,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = copy.newsFeedSectionTitle,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = "${filteredFeed.size} LIVE",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = colors.goldText
                    )
                }

                // Quick Impact Filter Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        NewsFeedFilter.ALL to copy.newsFilterAll,
                        NewsFeedFilter.GOLD_UP to copy.newsFilterUp,
                        NewsFeedFilter.GOLD_DOWN to copy.newsFilterDown,
                        NewsFeedFilter.HIGH_VOL to copy.newsFilterVolatility
                    ).forEach { (filter, label) ->
                        val selected = activeFilter == filter
                        Surface(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { activeFilter = filter }
                                .testTag("news_filter_${filter.name.lowercase()}"),
                            color = if (selected) colors.goldContainer else colors.inputBg,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) colors.gold else colors.border
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                    color = if (selected) colors.goldText else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                if (filteredFeed.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isLoading) {
                                if (isKhmer) "កំពុងទាញព័ត៌មានមាស និង USD ផ្ទាល់…" else "Loading live Gold & USD headlines…"
                            } else {
                                if (isKhmer) "មិនមានព័ត៌មានត្រូវតាមតម្រងនេះទេ។" else "No active headlines match this filter."
                            },
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.5.sp,
                            color = colors.textMuted
                        )
                    }
                } else {
                    filteredFeed.forEach { item ->
                        NewsFeedCardItem(
                            copy = copy,
                            driver = item
                        )
                    }
                }
            }
        }

        // 3. Today's High-Impact Red-Folder USD Economic Calendar (GMT+7) with Live Countdown
        LiveRedFolderCalendarCard(
            copy = copy,
            isKhmer = isKhmer,
            events = macroSnapshot?.upcomingRedFolderEvents.orEmpty(),
            sessionFlow = sessionFlow
        )
    }
}

@Composable
private fun NewsMacroMetricBox(
    label: String,
    value: String,
    change: String,
    badge: String,
    badgeColor: Color,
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
                    text = label,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.5.sp,
                    color = colors.textMuted
                )
                Text(
                    text = badge,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.5.sp,
                    color = badgeColor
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
                    fontSize = 14.sp,
                    color = colors.textPrimary
                )
                Text(
                    text = change,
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
private fun NewsFeedCardItem(
    copy: TerminalCopy,
    driver: GoldNewsDriver
) {
    val colors = LocalTerminalColors.current
    val (impactLabel, accentColor, bgColor, borderColor) = when (driver.impact) {
        NewsGoldImpact.GOLD_UP -> NewsBadgeStyle(
            label = copy.newsSentimentBullish,
            textColor = colors.buyText,
            bgColor = colors.buyContainer,
            borderColor = colors.buyBorder
        )
        NewsGoldImpact.GOLD_DOWN -> NewsBadgeStyle(
            label = copy.newsSentimentBearish,
            textColor = colors.sellText,
            bgColor = colors.sellContainer,
            borderColor = colors.sellBorder
        )
        NewsGoldImpact.NEUTRAL -> NewsBadgeStyle(
            label = copy.newsSentimentNeutral,
            textColor = colors.goldText,
            bgColor = colors.goldContainer,
            borderColor = colors.gold.copy(alpha = 0.6f)
        )
    }

    val severityCode = when (driver.impactLevel.uppercase(Locale.US)) {
        "HIGH" -> copy.newsImpactHigh
        "LOW" -> copy.newsImpactLow
        else -> if (driver.isHighVolatility) copy.newsImpactHigh else copy.newsImpactMedium
    }
    val (severityTextColor, severityBgColor, severityBorderColor) = when (severityCode) {
        copy.newsImpactHigh -> Triple(colors.sellText, colors.sellContainer, colors.sellBorder)
        copy.newsImpactLow -> Triple(colors.textSecondary, colors.inputBg, colors.border)
        else -> Triple(colors.goldText, colors.goldContainer, colors.gold.copy(alpha = 0.55f))
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.cardElevated,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Meta Row: Impact Level (HIGH/MEDIUM/LOW) + Category + GMT+7 Timestamp + Bullish/Bearish XAU Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = severityBgColor,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, severityBorderColor)
                    ) {
                        Text(
                            text = severityCode,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.5.sp,
                            color = severityTextColor,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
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

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (driver.isHighVolatility && driver.impact != NewsGoldImpact.NEUTRAL) {
                        Surface(
                            color = colors.goldContainer,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.5f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = copy.newsHighVolBadge,
                                tint = colors.goldText,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .size(13.dp)
                            )
                        }
                    }
                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Text(
                            text = impactLabel,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.5.sp,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Headline
            Text(
                text = driver.headline,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = colors.textPrimary
            )

            // Bilingual EN + KH 1-Sentence Explanation Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = bgColor.copy(alpha = 0.45f),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, borderColor.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = driver.causalReasonEn,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        color = accentColor
                    )
                    Text(
                        text = driver.causalReasonKm,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 10.5.sp,
                        lineHeight = 15.5.sp,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveRedFolderCalendarCard(
    copy: TerminalCopy,
    isKhmer: Boolean,
    events: List<RedFolderUsdEvent>,
    sessionFlow: StateFlow<TradingSessionInfo>
) {
    val colors = LocalTerminalColors.current
    val session by sessionFlow.collectAsStateWithLifecycle()
    val nowMs = session.epochMs

    val thirtyMinMs = 30L * 60_000L
    val fifteenMinMs = 15L * 60_000L

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("news_red_folder_calendar_card"),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = colors.sellText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = copy.newsCalendarSectionTitle,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    color = colors.textPrimary
                )
            }

            if (events.isEmpty()) {
                Text(
                    text = if (isKhmer) "កំពុងផ្ទុកប្រតិទិនព័ត៌មាន USD (GMT+7)…" else "Loading Red-Folder USD schedule (GMT+7)…",
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 11.5.sp,
                    color = colors.textMuted
                )
            } else {
                events.forEach { ev ->
                    val diffMs = ev.epochMs - nowMs
                    val isSpreadWarningWindow = diffMs in -fifteenMinMs..thirtyMinMs
                    val countdownText = when {
                        diffMs > 0L -> TradingSessionCalculator.formatCountdown(diffMs)
                        diffMs >= -fifteenMinMs -> if (isKhmer) "ទើបចេញផ្សាយ LIVE" else "RELEASED LIVE"
                        else -> if (isKhmer) "បានបញ្ចប់" else "COMPLETED"
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = if (isSpreadWarningWindow) colors.sellContainer else colors.cardElevated,
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(
                            width = if (isSpreadWarningWindow) 1.3.dp else 1.dp,
                            color = if (isSpreadWarningWindow) colors.sellBorder else colors.border
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            if (isSpreadWarningWindow) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = copy.newsSpreadWarningBadge,
                                        tint = colors.sellText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = copy.newsSpreadWarningBadge,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.5.sp,
                                        color = colors.sellText
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val evImpact = ev.impactLevel.uppercase(Locale.US)
                                    val (evImpColor, evImpBg, evImpBorder) = when (evImpact) {
                                        "LOW" -> Triple(colors.textSecondary, colors.inputBg, colors.border)
                                        "MEDIUM" -> Triple(colors.goldText, colors.goldContainer, colors.gold.copy(alpha = 0.55f))
                                        else -> Triple(colors.sellText, colors.sellContainer, colors.sellBorder)
                                    }
                                    Surface(
                                        color = evImpBg,
                                        shape = RoundedCornerShape(5.dp),
                                        border = BorderStroke(1.dp, evImpBorder)
                                    ) {
                                        Text(
                                            text = evImpact,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 8.sp,
                                            color = evImpColor,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = ev.title,
                                            fontFamily = NotoSansKhmerFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "${ev.dateGmt7} · ${ev.timeGmt7} GMT+7",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 9.5.sp,
                                            color = colors.textMuted
                                        )
                                    }
                                }

                                Surface(
                                    color = if (isSpreadWarningWindow) colors.sell.copy(alpha = 0.22f) else colors.goldContainer,
                                    shape = RoundedCornerShape(7.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSpreadWarningWindow) colors.sellBorder else colors.gold.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Text(
                                        text = countdownText,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.5.sp,
                                        color = if (isSpreadWarningWindow) colors.sellText else colors.goldText,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            // Forecast vs. Previous Strip + Gold Impact Rule
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = colors.inputBg,
                                    shape = RoundedCornerShape(7.dp),
                                    border = BorderStroke(1.dp, colors.border)
                                ) {
                                    Text(
                                        text = "${copy.newsForecastLabel}: ${ev.forecast}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.5.sp,
                                        color = colors.goldText,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    color = colors.inputBg,
                                    shape = RoundedCornerShape(7.dp),
                                    border = BorderStroke(1.dp, colors.border)
                                ) {
                                    Text(
                                        text = "${copy.newsPreviousLabel}: ${ev.previous}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 9.5.sp,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(
                                text = if (isKhmer) "${ev.goldRuleKm} (${ev.goldRuleEn})" else ev.goldRuleEn,
                                fontFamily = NotoSansKhmerFamily,
                                fontSize = 10.5.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class NewsBadgeStyle(
    val label: String,
    val textColor: Color,
    val bgColor: Color,
    val borderColor: Color
)
