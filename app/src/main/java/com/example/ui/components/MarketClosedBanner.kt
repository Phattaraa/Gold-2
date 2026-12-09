package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TradingSessionCalculator
import com.example.model.MarketStatusType
import com.example.model.TradingSessionInfo
import com.example.model.TradingSymbol
import com.example.model.UiLanguage
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import kotlinx.coroutines.flow.StateFlow

/**
 * Isolated 1Hz GMT+7 Closed-Market & Rollover Notice Card placed directly beneath the symbol selector.
 * Shows exact reopening countdown in Asia/Phnom_Penh (GMT+7) and one-tap switch buttons to 24/7 live markets.
 */
@Composable
fun MarketClosedNoticeBanner(
    selectedSymbol: TradingSymbol,
    uiLanguage: UiLanguage,
    sessionFlow: StateFlow<TradingSessionInfo>,
    onSwitchSymbol: (TradingSymbol) -> Unit,
    modifier: Modifier = Modifier
) {
    val sessionInfo by sessionFlow.collectAsStateWithLifecycle()
    val marketStatus = TradingSessionCalculator.marketStatusFor(selectedSymbol, sessionInfo.epochMs)
    val colors = LocalTerminalColors.current
    val isKhmer = uiLanguage == UiLanguage.KHMER

    AnimatedVisibility(
        visible = !marketStatus.isOpen,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val isWeekend = marketStatus.statusType == MarketStatusType.WEEKEND_CLOSED
        val accentColor = if (isWeekend) colors.sellText else colors.standbyText
        val dotColor = if (isWeekend) colors.sell else colors.standby
        val containerColor = if (isWeekend) colors.sellContainer else colors.standbyContainer
        val borderColor = if (isWeekend) colors.sellBorder else colors.standbyBorder

        val titleText = when {
            isWeekend && isKhmer -> "${selectedSymbol.displayName} ផ្សារបិទចុងសប្តាហ៍ (Exness GMT+7)"
            isWeekend -> "${selectedSymbol.displayName} Market Closed • Weekend (Exness GMT+7)"
            isKhmer -> "${selectedSymbol.displayName} សម្រាក Rollover ប្រចាំថ្ងៃ (Exness GMT+7)"
            else -> "${selectedSymbol.displayName} Daily Rollover Break (Exness GMT+7)"
        }

        val opensAt = if (isKhmer) marketStatus.opensAtLabelKm.orEmpty() else marketStatus.opensAtLabelEn.orEmpty()
        val countdown = marketStatus.countdownFormatted.orEmpty()
        val countdownLine = if (isKhmer) {
            "បើកផ្សារវិញក្នុង $countdown · $opensAt"
        } else {
            "Reopens in $countdown · $opensAt"
        }

        val helperText = if (isKhmer) {
            "អ្នកនៅតែអាចប្រើ AI Signal ដើម្បីវិភាគរូបភាពក្រាហ្វ MT5 ឬរៀបចំផែនការមុនបើកផ្សារថ្ងៃច័ន្ទបាន ឬប្តូរទៅទីផ្សារ 24/7 ខាងក្រោម។"
        } else {
            "AI Signal remains active for MT5 screenshot audits & Monday pre-open plans — or switch to a live 24/7 market below."
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("market_closed_notice_banner"),
            color = containerColor,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header Row: Red/Amber Dot + Status Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = titleText,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = accentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Live GMT+7 Reopening Countdown Pill
                Surface(
                    color = colors.surface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = countdownLine,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("market_reopen_countdown_text")
                        )
                    }
                }

                Text(
                    text = helperText,
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colors.textSecondary
                )

                // Quick-Switch 24/7 Live Buttons (BTCUSDT & XAUT)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSwitchSymbol(TradingSymbol.BTCUSD) }
                            .testTag("quick_switch_btcusdt_button"),
                        color = colors.buyContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.buyBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = colors.buyText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isKhmer) "ប្តូរទៅ BTCUSDT (24/7)" else "Switch to BTCUSDT (24/7)",
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = colors.buyText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSwitchSymbol(TradingSymbol.XAUT) }
                            .testTag("quick_switch_xaut_button"),
                        color = colors.goldContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = colors.goldText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isKhmer) "ប្តូរទៅ XAUT (Live 24/7)" else "Switch to XAUT (Live 24/7)",
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = colors.goldText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
