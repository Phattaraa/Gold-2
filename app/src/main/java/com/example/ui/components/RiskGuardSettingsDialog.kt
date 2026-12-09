package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DailyRiskGuardSettings
import com.example.model.DailyRiskStatus
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold
import java.util.Locale

private val SL_STREAK_OPTIONS = listOf(1, 2, 3, 4)
private val DAILY_LOSS_OPTIONS = listOf(1.0, 2.0, 3.0, 5.0)

@Composable
fun RiskGuardSettingsDialog(
    copy: TerminalCopy,
    currentSettings: DailyRiskGuardSettings,
    dailyRiskStatus: DailyRiskStatus,
    onDismiss: () -> Unit,
    onSave: (DailyRiskGuardSettings) -> Unit
) {
    val colors = LocalTerminalColors.current
    var enabled by remember(currentSettings) { mutableStateOf(currentSettings.enabled) }
    var maxSlHits by remember(currentSettings) { mutableIntStateOf(currentSettings.maxConsecutiveSlHits) }
    var maxLossPct by remember(currentSettings) { mutableDoubleStateOf(currentSettings.maxDailyLossPercent) }

    val meterAccent = when {
        !enabled -> colors.textMuted
        dailyRiskStatus.isGuardTriggered -> colors.sell
        dailyRiskStatus.riskUtilizationFraction >= 0.5f -> colors.standby
        else -> colors.buy
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.testTag("risk_guard_settings_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (dailyRiskStatus.isGuardTriggered) colors.sellContainer else colors.goldContainer
                        )
                        .border(
                            1.dp,
                            if (dailyRiskStatus.isGuardTriggered) colors.sellBorder else colors.gold.copy(alpha = 0.6f),
                            RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (dailyRiskStatus.isGuardTriggered) colors.sellText else colors.goldText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = copy.riskGuardTitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = copy.riskGuardSubtitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 11.sp,
                        color = colors.textMuted
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Today's Drawdown & SL Streak Meter Preview
                Surface(
                    color = colors.inputBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (dailyRiskStatus.isGuardTriggered) colors.sellBorder else colors.border
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TODAY'S RISK EXPOSURE",
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = colors.textMuted
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.1f", dailyRiskStatus.todayLossPercent)}% / ${String.format(Locale.US, "%.0f", maxLossPct)}% · ${dailyRiskStatus.consecutiveSlHitsToday}/$maxSlHits SL",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = meterAccent
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.border)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(dailyRiskStatus.riskUtilizationFraction.coerceIn(0.04f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(meterAccent)
                            )
                        }
                    }
                }

                // Enable / Disable Guard Toggle
                Surface(
                    color = colors.inputBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (enabled) colors.gold.copy(alpha = 0.5f) else colors.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { enabled = !enabled }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = copy.riskGuardEnableLabel,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            modifier = Modifier.testTag("risk_guard_enable_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OnBullionGold,
                                checkedTrackColor = colors.gold
                            )
                        )
                    }
                }

                // Max Consecutive SL Hits selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = copy.riskGuardMaxSlLabel,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SL_STREAK_OPTIONS.forEach { count ->
                            val selected = maxSlHits == count
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.goldContainer else colors.inputBg)
                                    .border(
                                        width = if (selected) 1.4.dp else 1.dp,
                                        color = if (selected) colors.gold else colors.border,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { maxSlHits = count }
                                    .testTag("risk_guard_sl_$count"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$count SL",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = if (selected) colors.goldText else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                // Max Daily Loss % selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = copy.riskGuardMaxLossLabel,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DAILY_LOSS_OPTIONS.forEach { pct ->
                            val selected = maxLossPct == pct
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.sellContainer else colors.inputBg)
                                    .border(
                                        width = if (selected) 1.4.dp else 1.dp,
                                        color = if (selected) colors.sellBorder else colors.border,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { maxLossPct = pct }
                                    .testTag("risk_guard_loss_${pct.toInt()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${pct.toInt()}%",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = if (selected) colors.sellText else colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        DailyRiskGuardSettings(
                            enabled = enabled,
                            maxConsecutiveSlHits = maxSlHits,
                            maxDailyLossPercent = maxLossPct
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.gold,
                    contentColor = OnBullionGold
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("risk_guard_save_button")
            ) {
                Text(
                    text = copy.riskGuardSaveBtn,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = copy.cancel,
                    fontFamily = NotoSansKhmerFamily,
                    color = colors.textSecondary
                )
            }
        }
    )
}
