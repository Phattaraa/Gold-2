package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.TradingSessionCalculator
import com.example.model.DailyRiskGuardSettings
import com.example.model.DailyRiskStatus
import com.example.model.MarketStatusType
import com.example.model.TerminalAccount
import com.example.model.TradingSessionInfo
import com.example.model.TradingSymbol
import com.example.model.UiLanguage
import com.example.ui.TerminalCopy
import com.example.ui.theme.BullionGold
import com.example.ui.theme.BullionGoldDeep
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
fun TerminalHeader(
    copy: TerminalCopy,
    isDarkTheme: Boolean,
    uiLanguage: UiLanguage,
    selectedSymbol: TradingSymbol,
    currentUser: TerminalAccount?,
    remainingSignalsToday: Int,
    dailySignalLimit: Int,
    sessionFlow: StateFlow<TradingSessionInfo>,
    onToggleTheme: () -> Unit,
    onSelectLanguage: (UiLanguage) -> Unit,
    onOpenAdminPanel: () -> Unit,
    onLogout: () -> Unit,
    isLiveFxEnabled: Boolean = true,
    onToggleLiveFx: () -> Unit = {},
    dailyRiskStatus: DailyRiskStatus = DailyRiskStatus(),
    riskGuardSettings: DailyRiskGuardSettings = DailyRiskGuardSettings(),
    onOpenRiskGuardSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sticky_terminal_header"),
        color = colors.surface,
        shadowElevation = if (isDarkTheme) 6.dp else 3.dp,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isDarkTheme) {
                Image(
                    painter = painterResource(id = R.drawable.img_terminal_hero_1796245581949),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.09f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Row 1: Brand + Hyakki D4R4 Metallic Badge + Theme Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AnimatedGifLogo(
                            gifResId = R.raw.xaut_logo_anim,
                            fallbackResId = R.drawable.ic_xaut_emblem,
                            contentDescription = "Xaut Signal Animated Logo",
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .border(1.2.dp, colors.gold.copy(alpha = 0.8f), RoundedCornerShape(11.dp))
                                .testTag("header_animated_logo")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Xaut Signal 📈🪙",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(BullionGold, BullionGoldDeep)
                                            )
                                        )
                                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                ) {
                                    Text(
                                        text = copy.deskByCreator,
                                        fontFamily = NotoSansKhmerFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = OnBullionGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isDarkTheme) {
                            Row(
                                modifier = Modifier
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isLiveFxEnabled) colors.goldContainer else colors.inputBg)
                                    .border(
                                        1.dp,
                                        if (isLiveFxEnabled) colors.gold.copy(alpha = 0.55f) else colors.border,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable(onClick = onToggleLiveFx)
                                    .padding(horizontal = 9.dp)
                                    .testTag("live_fx_toggle_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLiveFxEnabled) Icons.Rounded.AutoAwesome else Icons.Rounded.Layers,
                                    contentDescription = if (isLiveFxEnabled) "Switch to Static Dark Mode" else "Switch to Live FX Background",
                                    tint = if (isLiveFxEnabled) colors.goldText else colors.textMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isLiveFxEnabled) "Live FX" else "Static",
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (isLiveFxEnabled) colors.goldText else colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.inputBg)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .clickable(onClick = onToggleTheme)
                                .testTag("theme_toggle_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (isDarkTheme) "Switch to Light Mode" else "Switch to Dark Mode",
                                tint = colors.goldText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Row 2: Segmented Language Switcher + Live GMT+7 Digital Clock
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.inputBg)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .padding(2.dp)
                            .testTag("ui_language_switcher"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UiLanguage.entries.forEach { lang ->
                            val selected = lang == uiLanguage
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) colors.gold else Color.Transparent)
                                    .clickable { onSelectLanguage(lang) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                    .testTag("lang_pill_${lang.code}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang.label,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (selected) OnBullionGold else colors.textSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IsolatedGmt7ClockPill(sessionFlow = sessionFlow)
                }

                // Row 2B: Symbol-Aware Live Exness Market Status Pill (Green Open / Amber Rollover / Red Weekend)
                IsolatedMarketStatusBannerPill(
                    selectedSymbol = selectedSymbol,
                    uiLanguage = uiLanguage,
                    sessionFlow = sessionFlow
                )

                // Row 3: Account Role / Quota + Days Left / Admin Panel + Logout
                if (currentUser != null) {
                    val daysLeft = remember(currentUser.expiresAt) {
                        currentUser.remainingDaysAt(System.currentTimeMillis())
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (currentUser.isAdmin) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            Brush.horizontalGradient(listOf(BullionGold, BullionGoldDeep))
                                        )
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                        .testTag("admin_role_badge")
                                ) {
                                    Text(
                                        text = copy.adminUnlimitedBadge,
                                        fontFamily = NotoSansKhmerFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = OnBullionGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                DailyRiskMeterPill(
                                    dailyRiskStatus = dailyRiskStatus,
                                    riskGuardSettings = riskGuardSettings,
                                    onClick = onOpenRiskGuardSettings
                                )

                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onOpenAdminPanel)
                                        .testTag("open_admin_panel_button"),
                                    color = colors.goldContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.65f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = copy.adminPanelBtn,
                                            tint = colors.goldText,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = copy.adminPanelBtn,
                                            fontFamily = NotoSansKhmerFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = colors.goldText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        } else {
                            val exhausted = remainingSignalsToday <= 0
                            val quotaAccent = if (exhausted) colors.sellText else colors.buyText
                            val quotaBg = if (exhausted) colors.sellContainer else colors.buyContainer
                            val quotaBorder = if (exhausted) colors.sellBorder else colors.buyBorder

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Surface(
                                    color = colors.inputBg,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, colors.border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = colors.goldText,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = currentUser.username,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp,
                                            color = colors.textPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }

                                DailyRiskMeterPill(
                                    dailyRiskStatus = dailyRiskStatus,
                                    riskGuardSettings = riskGuardSettings,
                                    onClick = onOpenRiskGuardSettings
                                )

                                Surface(
                                    modifier = Modifier.testTag("user_quota_badge"),
                                    color = quotaBg,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, quotaBorder)
                                ) {
                                    Text(
                                        text = copy.quotaAndDaysBadge(
                                            remainingQuota = remainingSignalsToday,
                                            limit = dailySignalLimit,
                                            daysLeft = daysLeft
                                        ),
                                        fontFamily = NotoSansKhmerFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = quotaAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Logout Button
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onLogout)
                                .testTag("logout_button"),
                            color = colors.sellContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, colors.sellBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = copy.logoutBtn,
                                    tint = colors.sellText,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = copy.logoutBtn,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    color = colors.sellText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IsolatedGmt7ClockPill(
    sessionFlow: StateFlow<TradingSessionInfo>
) {
    val colors = LocalTerminalColors.current
    val sessionInfo by sessionFlow.collectAsStateWithLifecycle()

    Surface(
        color = colors.inputBg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AccessTime,
                contentDescription = null,
                tint = colors.goldText,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "${sessionInfo.clockTimeGmt7} GMT+7",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = colors.textPrimary,
                modifier = Modifier.testTag("gmt7_digital_clock")
            )
        }
    }
}

@Composable
private fun IsolatedMarketStatusBannerPill(
    selectedSymbol: TradingSymbol,
    uiLanguage: UiLanguage,
    sessionFlow: StateFlow<TradingSessionInfo>,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val sessionInfo by sessionFlow.collectAsStateWithLifecycle()
    val marketStatus = TradingSessionCalculator.marketStatusFor(selectedSymbol, sessionInfo.epochMs)

    val dotColor: Color
    val textColor: Color
    val bgColor: Color
    val borderColor: Color

    when (marketStatus.statusType) {
        MarketStatusType.OPEN -> {
            dotColor = colors.buy
            textColor = colors.buyText
            bgColor = colors.buyContainer
            borderColor = colors.buyBorder
        }
        MarketStatusType.DAILY_ROLLOVER_BREAK -> {
            dotColor = colors.standby
            textColor = colors.standbyText
            bgColor = colors.standbyContainer
            borderColor = colors.standbyBorder
        }
        MarketStatusType.WEEKEND_CLOSED -> {
            dotColor = colors.sell
            textColor = colors.sellText
            bgColor = colors.sellContainer
            borderColor = colors.sellBorder
        }
    }

    val statusLabel = if (uiLanguage == UiLanguage.KHMER) {
        marketStatus.statusPillKm
    } else {
        marketStatus.statusPillEn
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_session_badge"),
        color = bgColor,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 5.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (marketStatus.isOpen && sessionInfo.isOverlap && !marketStatus.is24x7) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = dotColor,
                        modifier = Modifier.size(13.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Text(
                    text = statusLabel,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = selectedSymbol.displayName,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = textColor.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun DailyRiskMeterPill(
    dailyRiskStatus: DailyRiskStatus,
    riskGuardSettings: DailyRiskGuardSettings,
    onClick: () -> Unit
) {
    val colors = LocalTerminalColors.current
    val isDisabled = !riskGuardSettings.enabled
    val isTriggered = dailyRiskStatus.isGuardTriggered
    val isWarning = !isDisabled && !isTriggered && dailyRiskStatus.riskUtilizationFraction >= 0.5f

    val accentColor = when {
        isDisabled -> colors.textMuted
        isTriggered -> colors.sellText
        isWarning -> colors.standbyText
        else -> colors.buyText
    }
    val bgColor = when {
        isDisabled -> colors.inputBg
        isTriggered -> colors.sellContainer
        isWarning -> colors.standbyContainer
        else -> colors.buyContainer
    }
    val borderColor = when {
        isDisabled -> colors.border
        isTriggered -> colors.sellBorder
        isWarning -> colors.standbyBorder
        else -> colors.buyBorder
    }

    val labelText = when {
        isDisabled -> "Guard Off"
        isTriggered -> "TILT · ${dailyRiskStatus.consecutiveSlHitsToday}/${riskGuardSettings.maxConsecutiveSlHits}SL"
        else -> "${String.format(Locale.US, "%.1f", dailyRiskStatus.todayLossPercent)}/${riskGuardSettings.maxDailyLossPercent.toInt()}% · ${dailyRiskStatus.consecutiveSlHitsToday}/${riskGuardSettings.maxConsecutiveSlHits}SL"
    }

    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("daily_risk_meter_pill"),
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Daily Risk & Tilt Guard",
                    tint = accentColor,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = labelText,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = accentColor,
                    maxLines = 1
                )
            }
            if (!isDisabled) {
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.border)
                ) {
                    Box(
                        modifier = Modifier
                            .width((68f * dailyRiskStatus.riskUtilizationFraction.coerceIn(0.06f, 1f)).dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accentColor)
                    )
                }
            }
        }
    }
}

