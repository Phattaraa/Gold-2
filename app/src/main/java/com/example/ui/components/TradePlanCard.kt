package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.model.PendingTradePlan
import com.example.model.TradePlanDirection
import com.example.model.TradePlanStatus
import com.example.model.TradingSessionInfo
import com.example.model.UiLanguage
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

/**
 * Live High-Impact Economic Event Countdown Pill ("FOMC in 2d 18h", "US CPI in 14h 20m", "US NFP").
 * Updates continuously from the live GMT+7 sessionFlow.
 */
@Composable
fun MacroEventCountdownPill(
    sessionFlow: StateFlow<TradingSessionInfo>,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val session by sessionFlow.collectAsStateWithLifecycle()
    val minuteBucket = session.epochMs / 60_000L
    val event = remember(minuteBucket) {
        TradingSessionCalculator.nextMacroEventCountdown(session.epochMs)
    }

    val accent = if (event.isImminent) colors.goldText else Color(0xFF60A5FA)
    val bgColor = if (event.isImminent) {
        colors.goldContainer
    } else {
        Color(0xFF1E3A5F).copy(alpha = 0.32f)
    }
    val borderColor = if (event.isImminent) {
        colors.gold.copy(alpha = 0.65f)
    } else {
        Color(0xFF38BDF8).copy(alpha = 0.42f)
    }

    Surface(
        modifier = modifier
            .height(30.dp)
            .testTag("macro_event_countdown_pill"),
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = "Upcoming high-impact economic event",
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "${event.eventName} in ${event.countdownShort}",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Institutional Pending Trade Plan Card ("PLAN • BUY" / "PLAN • SELL" — "A plan, not a live trade")
 * with 1 ATR structural invalidation, 1:1.35 R:R lane floor discipline, GMT+7 validity window,
 * candle-close cancellation rule, and auto-armed price zone alert with confirming AI re-check.
 */
@Composable
fun PendingTradePlanCard(
    copy: TerminalCopy,
    uiLanguage: UiLanguage,
    plan: PendingTradePlan,
    livePrice: Double?,
    onToggleArmAlert: () -> Unit,
    onToggleAutoRecheck: () -> Unit,
    onRebuildPlan: () -> Unit,
    onSendToLotCalc: (PendingTradePlan) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val isKhmer = uiLanguage == UiLanguage.KHMER
    val isBuy = plan.direction == TradePlanDirection.BUY

    val dirAccent = if (isBuy) colors.buy else colors.sell
    val dirTextColor = if (isBuy) colors.buyText else colors.sellText
    val dirContainer = if (isBuy) colors.buyContainer else colors.sellContainer
    val dirBorder = if (isBuy) colors.buyBorder else colors.sellBorder

    val statusLabel = when (plan.status) {
        TradePlanStatus.READY -> copy.planStatusReady
        TradePlanStatus.ARMED -> copy.planStatusArmed
        TradePlanStatus.TRIGGERED -> copy.planStatusTriggered
        TradePlanStatus.RECHECKING -> copy.planStatusRechecking
        TradePlanStatus.CANCELLED -> copy.planStatusCancelled
        TradePlanStatus.EXPIRED -> copy.planStatusExpired
    }
    val statusDotColor = when (plan.status) {
        TradePlanStatus.READY, TradePlanStatus.ARMED -> colors.buy
        TradePlanStatus.TRIGGERED, TradePlanStatus.RECHECKING -> colors.gold
        TradePlanStatus.CANCELLED, TradePlanStatus.EXPIRED -> colors.sell
    }

    val sym = plan.symbol
    val zoneLowStr = sym.formatPrice(plan.entryZoneLow)
    val zoneHighStr = sym.formatPrice(plan.entryZoneHigh)
    val triggerStr = sym.formatPrice(plan.triggerPrice)
    val slStr = sym.formatPrice(plan.slPrice)
    val dirWord = if (isBuy) "BUY" else "SELL"
    val tfShort = plan.timeframe.tvShortLabel

    val distanceToTriggerText = livePrice?.takeIf { it > 0.0 }?.let { price ->
        val diff = abs(price - plan.triggerPrice)
        if (isKhmer) {
            "ចម្ងាយ ${sym.formatRawNumber(diff)} ដល់តំបន់"
        } else {
            "${sym.formatRawNumber(diff)} away from zone"
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_trade_plan_card"),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, dirBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Top Instrument & Live Status Row ("XAUUSD · 15m    ● ARMED")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(colors.goldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(colors.gold)
                        )
                    }
                    Text(
                        text = "${sym.displayName} · $tfShort",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        color = colors.textPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Text(
                        text = statusLabel,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        color = statusDotColor
                    )
                }
            }

            // 2. Plan Summary Banner ("PLAN • BUY  |  A plan, not a live trade  |  ● Completed")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = dirContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, dirBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.width(64.dp)) {
                        Text(
                            text = "PLAN ·",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            color = dirTextColor
                        )
                        Text(
                            text = dirWord,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = dirTextColor
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = copy.planNotLiveTrade,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (isKhmer) {
                                "${plan.styleLabel} · សុពលភាពដល់ ${plan.validUntilTimeGmt7} (GMT+7)"
                            } else {
                                "${plan.styleLabel} · Valid until ${plan.validUntilTimeGmt7} (GMT+7)"
                            },
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 10.5.sp,
                            color = colors.textSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Text(
                            text = if (plan.status == TradePlanStatus.ARMED || plan.status == TradePlanStatus.READY) {
                                copy.planCompletedPill
                            } else {
                                statusLabel
                            },
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            color = statusDotColor,
                            maxLines = 1
                        )
                    }
                }
            }

            // 3. Detailed Execution Zone Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.cardElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, dirBorder.copy(alpha = 0.72f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Entry Zone Range Headline
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "PLAN · $dirWord $zoneLowStr – $zoneHighStr",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            color = dirTextColor
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isKhmer) plan.triggerRuleKm else plan.triggerRuleEn,
                                fontFamily = NotoSansKhmerFamily,
                                fontSize = 12.sp,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (distanceToTriggerText != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = distanceToTriggerText,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp,
                                    color = colors.goldText
                                )
                            }
                        }
                    }

                    // 3-Column Metrics Row: SL · 1 ATR BEYOND | TP1 | VALID UNTIL
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Tile 1: SL · 1 ATR BEYOND
                        PlanMetricTile(
                            label = copy.planSlAtrLabel,
                            value = slStr,
                            valueIsMono = true,
                            valueColor = colors.textPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        // Tile 2: TP1 (Confirming scan or exact target)
                        PlanMetricTile(
                            label = copy.planTp1Label,
                            value = if (plan.usesConfirmingScanTp1 || plan.tp1Price == null) {
                                copy.planTp1ConfirmingScan
                            } else {
                                sym.formatPrice(plan.tp1Price)
                            },
                            valueIsMono = !plan.usesConfirmingScanTp1 && plan.tp1Price != null,
                            valueColor = if (plan.usesConfirmingScanTp1) colors.textPrimary else dirTextColor,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        // Tile 3: VALID UNTIL (GMT+7)
                        PlanMetricTile(
                            label = copy.planValidUntilLabel,
                            value = "${plan.validUntilTimeGmt7}\n(GMT+7)",
                            valueIsMono = true,
                            valueColor = colors.textPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    // 1:1.35 R:R Floor Discipline Explanation
                    if (plan.usesConfirmingScanTp1) {
                        Text(
                            text = copy.planRrFloorExplanation,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.5.sp,
                            color = colors.textSecondary
                        )
                    }

                    // Bold Candle-Close Invalidation Rule
                    val cancelRuleText = if (isKhmer) {
                        val sideKm = if (isBuy) "ក្រោម" else "លើស"
                        "បោះបង់ភ្លាម ប្រសិនបើទៀន $tfShort បិទ${sideKm} $slStr។"
                    } else {
                        val sideEn = if (isBuy) "below" else "above"
                        "Cancelled if a $tfShort candle closes $sideEn $slStr."
                    }
                    Text(
                        text = cancelRuleText,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = colors.textPrimary
                    )

                    // Why BUY/SELL + Why this is a plan, not a trade
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = if (isKhmer) {
                                "ហេតុផល $dirWord: ${plan.whyDirectionKm}"
                            } else {
                                "Why $dirWord: ${plan.whyDirectionEn}"
                            },
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.5.sp,
                            color = colors.textSecondary
                        )
                        Text(
                            text = if (isKhmer) {
                                "ហេតុអ្វីនេះជាផែនការ មិនមែនអ័រឌ័រផ្ទាល់៖ ${plan.whyPlanNotTradeKm}"
                            } else {
                                "Why this is a plan, not a trade: ${plan.whyPlanNotTradeEn}"
                            },
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.5.sp,
                            color = colors.textSecondary
                        )
                    }

                    // 4. Auto-Armed Price Zone Alert Box (Bell Icon + Auto Re-Check Status)
                    val alertActive = plan.isLiveAndMonitoring
                    val alertBg = when {
                        plan.status == TradePlanStatus.CANCELLED || plan.status == TradePlanStatus.EXPIRED -> colors.sellContainer
                        plan.status == TradePlanStatus.TRIGGERED || plan.status == TradePlanStatus.RECHECKING -> colors.goldContainer
                        alertActive -> dirContainer
                        else -> colors.inputBg
                    }
                    val alertBorderColor = when {
                        plan.status == TradePlanStatus.CANCELLED || plan.status == TradePlanStatus.EXPIRED -> colors.sellBorder
                        plan.status == TradePlanStatus.TRIGGERED || plan.status == TradePlanStatus.RECHECKING -> colors.gold.copy(alpha = 0.7f)
                        alertActive -> dirBorder
                        else -> colors.border
                    }
                    val alertTextColor = when {
                        plan.status == TradePlanStatus.CANCELLED || plan.status == TradePlanStatus.EXPIRED -> colors.sellText
                        plan.status == TradePlanStatus.TRIGGERED || plan.status == TradePlanStatus.RECHECKING -> colors.goldText
                        alertActive -> dirTextColor
                        else -> colors.textSecondary
                    }

                    val alertBodyText = when (plan.status) {
                        TradePlanStatus.CANCELLED -> if (isKhmer) {
                            "ផែនការត្រូវបានបោះបង់ដោយស្វ័យប្រវត្តិ (ទៀន $tfShort បិទហួស $slStr)។ ចុច បង្កើតឡើងវិញ ដើម្បីស្កេនតំបន់ FVG ថ្មី។"
                        } else {
                            "Plan cancelled automatically after $tfShort candle close beyond $slStr. Tap Rebuild to scan a fresh FVG zone."
                        }
                        TradePlanStatus.EXPIRED -> if (isKhmer) {
                            "ផែនការបានផុតសុពលភាពនៅម៉ោង ${plan.validUntilTimeGmt7} (GMT+7)។ ចុច បង្កើតឡើងវិញ ដើម្បីគណនាតំបន់ថ្មី។"
                        } else {
                            "Trade plan expired at ${plan.validUntilTimeGmt7} (GMT+7). Tap Rebuild to arm a fresh FVG zone."
                        }
                        TradePlanStatus.RECHECKING -> if (isKhmer) {
                            "តម្លៃបានដល់ $triggerStr ហើយ! កំពុងដំណើរការវិភាគ AI បញ្ជាក់ដោយស្វ័យប្រវត្តិ (នៅសល់ ${plan.autoRechecksRemainingToday} ដងថ្ងៃនេះ)…"
                        } else {
                            "Price hit $triggerStr! Running automatic confirming AI re-check now (${plan.autoRechecksRemainingToday} left today)…"
                        }
                        TradePlanStatus.TRIGGERED -> if (isKhmer) {
                            "តម្លៃបានប៉ះតំបន់ដាស់តឿន $triggerStr ហើយ! សូមពិនិត្យទៀនបញ្ជាក់មុនចូលអ័រឌ័រ។"
                        } else {
                            "Price reached your armed trigger at $triggerStr! Check rejection candle confirmation before executing."
                        }
                        else -> if (alertActive) {
                            if (isKhmer) {
                                val autoPart = if (plan.autoRecheckEnabled) {
                                    " និងផ្ទៀងផ្ទាត់ AI ដោយស្វ័យប្រវត្តិ (នៅសល់ ${plan.autoRechecksRemainingToday} ដងថ្ងៃនេះ)។"
                                } else {
                                    " (បិទការផ្ទៀងផ្ទាត់ស្វ័យប្រវត្តិ)។"
                                }
                                "បានបើកការដាស់តឿននៅ $triggerStr។ ពេលតម្លៃមកដល់ យើងនឹងជូនដំណឹងអ្នកភ្លាម$autoPart"
                            } else {
                                val autoPart = if (plan.autoRecheckEnabled) {
                                    " and re-check it automatically while today's automatic re-checks for this market last (${plan.autoRechecksRemainingToday} left)."
                                } else {
                                    " (auto re-check paused)."
                                }
                                "Alert armed at $triggerStr. When price gets there we tell you,$autoPart"
                            }
                        } else {
                            if (isKhmer) {
                                "ការដាស់តឿននៅ $triggerStr ត្រូវបានផ្អាក។ ចុច បើកការដាស់តឿន ដើម្បីតាមដានតម្លៃផ្ទាល់វិញ។"
                            } else {
                                "Alert at $triggerStr is paused. Tap Arm Alert to resume live tick monitoring."
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trade_plan_alert_box"),
                        color = alertBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, alertBorderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (alertActive || plan.status == TradePlanStatus.TRIGGERED || plan.status == TradePlanStatus.RECHECKING) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.NotificationsOff
                                },
                                contentDescription = "Price Zone Alert",
                                tint = alertTextColor,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Text(
                                text = alertBodyText,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                lineHeight = 17.sp,
                                color = alertTextColor
                            )
                        }
                    }

                    // 5. Interactive Controls Row: Arm/Disarm · Auto Re-Check · Lot Calc · Clear
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isTerminalState = plan.status == TradePlanStatus.CANCELLED ||
                            plan.status == TradePlanStatus.EXPIRED ||
                            plan.status == TradePlanStatus.TRIGGERED

                        OutlinedButton(
                            onClick = if (isTerminalState) onRebuildPlan else onToggleArmAlert,
                            modifier = Modifier
                                .weight(1.1f)
                                .height(36.dp)
                                .testTag("plan_toggle_arm_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (alertActive) dirAccent else colors.border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (alertActive) dirContainer else colors.inputBg,
                                contentColor = if (alertActive) dirTextColor else colors.textPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isTerminalState -> Icons.Rounded.Refresh
                                    alertActive -> Icons.Rounded.NotificationsOff
                                    else -> Icons.Rounded.NotificationsActive
                                },
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when {
                                    isTerminalState -> if (isKhmer) "បង្កើតថ្មី" else "Rebuild"
                                    alertActive -> copy.planDisarmAlertBtn
                                    else -> copy.planArmAlertBtn
                                },
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onToggleAutoRecheck,
                            modifier = Modifier
                                .weight(1.15f)
                                .height(36.dp)
                                .testTag("plan_toggle_recheck_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (plan.autoRecheckEnabled) colors.gold.copy(alpha = 0.65f) else colors.border
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (plan.autoRecheckEnabled) colors.goldContainer else colors.inputBg,
                                contentColor = if (plan.autoRecheckEnabled) colors.goldText else colors.textSecondary
                            ),
                            contentPadding = PaddingValues(horizontal = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoMode,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${copy.planAutoRecheckLabel} (${plan.autoRechecksRemainingToday})",
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { onSendToLotCalc(plan) },
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("plan_send_to_lot_calc_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.goldContainer,
                                contentColor = colors.goldText
                            ),
                            contentPadding = PaddingValues(horizontal = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Calculate,
                                contentDescription = copy.planCalculateLotBtn,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = copy.planCalculateLotBtn,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                maxLines = 1
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.inputBg)
                                .clickable(onClick = onDismiss)
                                .testTag("plan_dismiss_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = copy.planDismissBtn,
                                tint = colors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanMetricTile(
    label: String,
    value: String,
    valueIsMono: Boolean,
    valueColor: Color,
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
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.sp,
                lineHeight = 12.sp,
                color = colors.textMuted
            )
            Text(
                text = value,
                fontFamily = if (valueIsMono) JetBrainsMonoFamily else NotoSansKhmerFamily,
                fontWeight = if (valueIsMono) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontSize = if (valueIsMono) 13.sp else 11.sp,
                lineHeight = if (valueIsMono) 17.sp else 15.sp,
                color = valueColor
            )
        }
    }
}

/**
 * Compact 1-row live monitor pill on the Chart tab showing the active armed FVG Trade Plan
 * so traders can track their armed zone while reading candlesticks and jump straight to the card.
 */
@Composable
fun ArmedPlanMiniBanner(
    plan: PendingTradePlan,
    uiLanguage: UiLanguage,
    onOpenPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val isBuy = plan.direction == TradePlanDirection.BUY
    val accent = if (isBuy) colors.buyText else colors.sellText
    val bg = if (isBuy) colors.buyContainer else colors.sellContainer
    val border = if (isBuy) colors.buyBorder else colors.sellBorder
    val dirLabel = if (isBuy) "PLAN · BUY" else "PLAN · SELL"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenPlan)
            .testTag("chart_armed_plan_mini_banner"),
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "$dirLabel ${plan.symbol.displayName} ${plan.symbol.formatPrice(plan.entryZoneLow)}–${plan.symbol.formatPrice(plan.entryZoneHigh)}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (uiLanguage == UiLanguage.KHMER) {
                    "ដល់ ${plan.validUntilTimeGmt7}"
                } else {
                    "Until ${plan.validUntilTimeGmt7}"
                },
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = accent
            )
        }
    }
}
