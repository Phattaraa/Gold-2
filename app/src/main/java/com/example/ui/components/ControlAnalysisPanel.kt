package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DailyRiskGuardSettings
import com.example.model.DailyRiskStatus
import com.example.model.MarketSnapshot
import com.example.model.SignalOutputLanguage
import com.example.model.SmcStructureBias
import com.example.model.StrategyFocus
import com.example.model.Timeframe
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

private val QUICK_DESK_NOTES = listOf(
    "Check M15 liquidity sweep",
    "London OB & FVG confluence",
    "Exness XAUT vs XAUUSD spread"
)

@Composable
fun ControlAnalysisPanel(
    copy: TerminalCopy,
    uiLanguage: UiLanguage,
    selectedSymbol: TradingSymbol,
    selectedTimeframe: Timeframe,
    mtfConfluenceEnabled: Boolean,
    signalLanguage: SignalOutputLanguage,
    exnessOverrideInput: String,
    customNotes: String,
    chartBitmap: Bitmap?,
    chartMetaLabel: String?,
    autoClearChart: Boolean,
    isAdmin: Boolean,
    remainingSignalsToday: Int,
    dailySignalLimit: Int,
    cooldownSeconds: Int,
    isClockTampered: Boolean,
    isAnalyzing: Boolean,
    sessionFlow: StateFlow<TradingSessionInfo>,
    onSelectSymbol: (TradingSymbol) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onToggleMtfConfluence: (Boolean) -> Unit,
    onSelectSignalLanguage: (SignalOutputLanguage) -> Unit,
    onExnessOverrideChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onQuickPromptClick: (String) -> Unit,
    onPickChartScreenshot: () -> Unit,
    onRemoveChartScreenshot: () -> Unit,
    onToggleAutoClearChart: (Boolean) -> Unit,
    onGenerateSignal: () -> Unit,
    isLiveFxActive: Boolean = false,
    marketSnapshot: MarketSnapshot? = null,
    dailyRiskStatus: DailyRiskStatus = DailyRiskStatus(),
    riskGuardSettings: DailyRiskGuardSettings = DailyRiskGuardSettings(),
    riskGuardOverrideUnlocked: Boolean = false,
    onOpenRiskGuardSettings: () -> Unit = {},
    onUnlockRiskGuardOverride: () -> Unit = {},
    onBuildFvgTradePlan: () -> Unit = {},
    selectedStrategyFocus: StrategyFocus = StrategyFocus.AUTO_ALL_5,
    onSelectStrategyFocus: (StrategyFocus) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    var langMenuExpanded by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.inputBg,
        unfocusedContainerColor = colors.inputBg,
        focusedBorderColor = colors.gold,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.gold
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("control_analysis_panel"),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section Title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.goldText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = copy.scannerTitle,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = colors.textPrimary
                )
            }

            // 1. Symbol Selector (XAUUSD, BTCUSD, XAUT, ETHUSD, EURUSD, GBPUSD, USDJPY, USOIL) + Live Regime Pill
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = copy.symbolLabel,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = colors.textSecondary
                    )
                    marketSnapshot?.let { snap ->
                        VolatilityRegimePill(
                            regime = snap.volatilityRegimeFor(selectedTimeframe),
                            isKhmer = uiLanguage == UiLanguage.KHMER
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    TradingSymbol.entries.forEach { sym ->
                        val isSelected = sym == selectedSymbol
                        Surface(
                            modifier = Modifier
                                .height(46.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable { onSelectSymbol(sym) }
                                .testTag("symbol_chip_${sym.name.lowercase()}"),
                            color = if (isSelected) colors.goldContainer else colors.inputBg,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) colors.gold else colors.border
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = sym.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) colors.goldText else colors.textPrimary,
                                    fontSize = 12.5.sp
                                )
                                Text(
                                    text = sym.category.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) colors.goldText.copy(alpha = 0.8f) else colors.textMuted,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }

            // 1B. Live GMT+7 Market Closed / Rollover Notice Card with 24/7 Quick-Switch
            MarketClosedNoticeBanner(
                selectedSymbol = selectedSymbol,
                uiLanguage = uiLanguage,
                sessionFlow = sessionFlow,
                onSwitchSymbol = onSelectSymbol
            )

            // 2. Primary Timeframe Selector (M1, M5, M15, H1, H4, D1)
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = copy.timeframeLabel,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.inputBg)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Timeframe.entries.forEach { tf ->
                        val isSelected = tf == selectedTimeframe
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isSelected) colors.buyContainer else Color.Transparent)
                                .then(
                                    if (isSelected) {
                                        Modifier.shimmerGoldBorder(
                                            shape = RoundedCornerShape(9.dp),
                                            enabled = isLiveFxActive,
                                            borderWidth = 1.4.dp,
                                            baseColor = colors.gold.copy(alpha = 0.7f)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onSelectTimeframe(tf) }
                                .testTag("timeframe_chip_${tf.code.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tf.code,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) colors.buyText else colors.textSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. Multi-Timeframe Confluence Toggle (HTF H1/H4 + LTF M5/M15)
            Surface(
                color = colors.inputBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (mtfConfluenceEnabled) colors.buyBorder else colors.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleMtfConfluence(!mtfConfluenceEnabled) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = if (mtfConfluenceEnabled) colors.buyText else colors.textMuted,
                            modifier = Modifier.size(19.dp)
                        )
                        Column {
                            Text(
                                text = copy.mtfConfluenceTitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = colors.textPrimary
                            )
                            Text(
                                text = copy.mtfConfluenceSubtitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontSize = 11.sp,
                                color = colors.textMuted
                            )
                        }
                    }
                    Switch(
                        checked = mtfConfluenceEnabled,
                        onCheckedChange = onToggleMtfConfluence,
                        modifier = Modifier.testTag("mtf_confluence_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnBullionGold,
                            checkedTrackColor = colors.buy
                        )
                    )
                }
            }

            // 4. Signal Output Language Dropdown (Khmer / English / Khmer + English)
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = copy.signalLanguageLabel,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    val activeLangLabel = if (uiLanguage == UiLanguage.KHMER) {
                        signalLanguage.labelKm
                    } else {
                        signalLanguage.labelEn
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { langMenuExpanded = true }
                            .testTag("signal_language_dropdown"),
                        color = colors.inputBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    tint = colors.goldText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = activeLangLabel,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = colors.textPrimary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.textSecondary
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = langMenuExpanded,
                        onDismissRequest = { langMenuExpanded = false },
                        containerColor = colors.cardElevated
                    ) {
                        SignalOutputLanguage.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (uiLanguage == UiLanguage.KHMER) option.labelKm else option.labelEn,
                                        fontFamily = NotoSansKhmerFamily,
                                        fontWeight = if (option == signalLanguage) FontWeight.Bold else FontWeight.Normal,
                                        color = if (option == signalLanguage) colors.goldText else colors.textPrimary
                                    )
                                },
                                onClick = {
                                    onSelectSignalLanguage(option)
                                    langMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // 5. Optional Exness MT5 Exact Price Override
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = copy.exnessOverrideLabel,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
                OutlinedTextField(
                    value = exnessOverrideInput,
                    onValueChange = onExnessOverrideChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = copy.exnessOverridePlaceholder,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 12.sp,
                            color = colors.textMuted
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exness_price_override_input")
                )
            }

            // 6. Client-Side Compressed Chart Screenshot Upload (900px · 70% JPEG) + Auto-Clear
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = copy.chartUploadLabel,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
                if (chartBitmap == null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onPickChartScreenshot)
                            .testTag("upload_chart_button"),
                        color = colors.inputBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.goldContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = copy.chartUploadTitle,
                                    tint = colors.goldText,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = copy.chartUploadTitle,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = copy.chartUploadSubtitle,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    val imageBitmap = remember(chartBitmap) { chartBitmap.asImageBitmap() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.inputBg)
                            .border(1.2.dp, colors.buy, RoundedCornerShape(14.dp))
                    ) {
                        Column {
                            Image(
                                bitmap = imageBitmap,
                                contentDescription = "Chart Screenshot Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(165.dp)
                                    .clickable(onClick = onPickChartScreenshot)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = colors.buyText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = chartMetaLabel ?: "Compressed JPEG",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.buyText
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = copy.changeChart,
                                        fontFamily = NotoSansKhmerFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.goldText,
                                        modifier = Modifier
                                            .clickable(onClick = onPickChartScreenshot)
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                    IconButton(
                                        onClick = onRemoveChartScreenshot,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("remove_chart_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove chart",
                                            tint = colors.sellText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Auto-clear chart toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAutoClearChart(!autoClearChart) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = autoClearChart,
                        onCheckedChange = onToggleAutoClearChart,
                        colors = CheckboxDefaults.colors(
                            checkedColor = colors.gold,
                            checkmarkColor = OnBullionGold
                        )
                    )
                    Text(
                        text = copy.autoClearLabel,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }

            // 7. Custom Prompt / Desk Note + Quick Chips
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = copy.customNoteLabel,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
                OutlinedTextField(
                    value = customNotes,
                    onValueChange = onNotesChange,
                    placeholder = {
                        Text(
                            text = copy.customNotePlaceholder,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 12.sp,
                            color = colors.textMuted
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_notes_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUICK_DESK_NOTES.forEach { snippet ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onQuickPromptClick(snippet) },
                            color = colors.inputBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Text(
                                text = "+ $snippet",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Anti-Clock-Rollback Warning Banner
            if (isClockTampered) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clock_tamper_banner"),
                    color = colors.sellContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.sellBorder)
                ) {
                    Text(
                        text = copy.clockTamperWarning,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.sellText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            // Daily Limit Warning Banner for Normal Users (when 0/20 remaining)
            val quotaExhausted = !isAdmin && remainingSignalsToday <= 0
            if (quotaExhausted) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_quota_exhausted_banner"),
                    color = colors.sellContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.sellBorder)
                ) {
                    Text(
                        text = copy.dailyLimitReachedNotice,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.sellText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            // 8B. Multi-Timeframe SMC Confluence Matrix (H4, H1, M15, M5) directly above Generate AI Signal
            SmcConfluenceMatrixStrip(
                copy = copy,
                marketSnapshot = marketSnapshot,
                selectedTimeframe = selectedTimeframe,
                onSelectTimeframe = onSelectTimeframe
            )

            // 8C. Disciplined Daily Risk & Tilt Guard Cooldown Notice
            val isTiltLocked = dailyRiskStatus.isGuardTriggered && !riskGuardOverrideUnlocked
            if (isTiltLocked) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tilt_guard_cooldown_banner"),
                    color = colors.sellContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, colors.sellBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = colors.sellText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = copy.riskGuardTriggeredTitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = colors.sellText
                            )
                        }
                        val detailText = if (uiLanguage == UiLanguage.KHMER) {
                            "ថ្ងៃនេះឈានដល់ដែនកំណត់ការពារ (${dailyRiskStatus.consecutiveSlHitsToday}/${riskGuardSettings.maxConsecutiveSlHits} SL ជាប់គ្នា · ខាត ${String.format(Locale.US, "%.1f", dailyRiskStatus.todayLossPercent)}% / ${riskGuardSettings.maxDailyLossPercent.toInt()}%)។ សូមសម្រាក និងរក្សាវិន័យជួញដូរ។"
                        } else {
                            "Daily protection limit reached (${dailyRiskStatus.consecutiveSlHitsToday}/${riskGuardSettings.maxConsecutiveSlHits} consecutive SL · ${String.format(Locale.US, "%.1f", dailyRiskStatus.todayLossPercent)}% / ${riskGuardSettings.maxDailyLossPercent.toInt()}% daily loss). Step back to avoid revenge trading."
                        }
                        Text(
                            text = detailText,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = colors.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable(onClick = onOpenRiskGuardSettings)
                                    .testTag("tilt_guard_config_button"),
                                color = colors.inputBg,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = copy.riskGuardConfigBtn,
                                        fontFamily = NotoSansKhmerFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable(onClick = onUnlockRiskGuardOverride)
                                    .testTag("tilt_guard_unlock_button"),
                                color = colors.goldContainer,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.6f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = copy.riskGuardUnlockBtn,
                                        fontFamily = NotoSansKhmerFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = colors.goldText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 8D. 5-Pillar AI Strategy Focus Selector Pills directly above Generate AI Signal
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("strategy_focus_selector_section"),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = copy.strategyFocusLabel,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    StrategyFocus.entries.forEach { focus ->
                        val isSelected = focus == selectedStrategyFocus
                        Surface(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectStrategyFocus(focus) }
                                .testTag("strategy_pill_${focus.code.lowercase()}"),
                            color = if (isSelected) colors.goldContainer else colors.inputBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.4.dp else 1.dp,
                                color = if (isSelected) colors.gold else colors.border
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (uiLanguage == UiLanguage.KHMER) focus.labelKm else focus.labelEn,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    color = if (isSelected) colors.goldText else colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 9. Double-Tap Locked Primary CTA: Generate AI Signal (with 10s Cooldown, Clock & Tilt Guard)
            val isCoolingDown = cooldownSeconds > 0
            val canGenerate = !isAnalyzing && !quotaExhausted && !isCoolingDown && !isClockTampered && !isTiltLocked
            Button(
                onClick = onGenerateSignal,
                enabled = canGenerate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .then(
                        if (canGenerate) {
                            Modifier.shimmerGoldBorder(
                                shape = RoundedCornerShape(14.dp),
                                enabled = isLiveFxActive,
                                borderWidth = 1.7.dp
                            )
                        } else Modifier
                    )
                    .testTag("generate_signal_button"),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    disabledContainerColor = colors.goldContainer,
                    contentColor = OnBullionGold,
                    disabledContentColor = colors.goldText
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(
                            when {
                                quotaExhausted || isClockTampered || isTiltLocked -> Brush.horizontalGradient(
                                    listOf(colors.sellContainer, colors.sellContainer)
                                )
                                canGenerate -> Brush.horizontalGradient(
                                    listOf(BullionGold, BullionGoldDeep)
                                )
                                else -> Brush.horizontalGradient(
                                    listOf(colors.goldContainer, colors.goldContainer)
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when {
                            isAnalyzing -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = colors.goldText
                                )
                                Text(
                                    text = copy.analyzingSignalBtn,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    color = colors.goldText
                                )
                            }
                            isTiltLocked -> {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = colors.sellText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = copy.riskGuardTriggeredTitle,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = colors.sellText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            quotaExhausted -> {
                                Text(
                                    text = copy.dailyLimitReachedBtn,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = colors.sellText
                                )
                            }
                            isCoolingDown -> {
                                Text(
                                    text = copy.cooldownBtnLabel(cooldownSeconds),
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = colors.goldText
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = OnBullionGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (isAdmin) {
                                        copy.generateSignalBtn
                                    } else {
                                        "${copy.generateSignalBtn} ($remainingSignalsToday/$dailySignalLimit)"
                                    },
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = OnBullionGold
                                )
                            }
                        }
                    }
                }
            }

            // 9B. Secondary Institutional CTA: Arm FVG Pullback Trade Plan (A plan, not a live trade)
            OutlinedButton(
                onClick = onBuildFvgTradePlan,
                enabled = marketSnapshot != null && !isClockTampered,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("build_fvg_trade_plan_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.buyBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.buyContainer,
                    contentColor = colors.buyText,
                    disabledContainerColor = colors.inputBg,
                    disabledContentColor = colors.textMuted
                ),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = "${copy.planBuildBtn} (${selectedSymbol.displayName} · ${selectedTimeframe.tvShortLabel})",
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private val SMC_MATRIX_TIMEFRAMES = listOf(
    Timeframe.H4,
    Timeframe.H1,
    Timeframe.M15,
    Timeframe.M5
)

@Composable
private fun SmcConfluenceMatrixStrip(
    copy: TerminalCopy,
    marketSnapshot: MarketSnapshot?,
    selectedTimeframe: Timeframe,
    onSelectTimeframe: (Timeframe) -> Unit
) {
    val colors = LocalTerminalColors.current
    val byTf = marketSnapshot?.indicatorsByTimeframe.orEmpty()

    val h4Bias = byTf[Timeframe.H4]?.smcBias
    val h1Bias = byTf[Timeframe.H1]?.smcBias
    val m15Bias = byTf[Timeframe.M15]?.smcBias
    val m5Bias = byTf[Timeframe.M5]?.smcBias

    val htfBull = h4Bias == SmcStructureBias.BULLISH || h1Bias == SmcStructureBias.BULLISH
    val htfBear = h4Bias == SmcStructureBias.BEARISH || h1Bias == SmcStructureBias.BEARISH
    val ltfBull = m15Bias == SmcStructureBias.BULLISH || m5Bias == SmcStructureBias.BULLISH
    val ltfBear = m15Bias == SmcStructureBias.BEARISH || m5Bias == SmcStructureBias.BEARISH

    val (alignLabel, alignTextColor, alignBg, alignBorder) = when {
        htfBull && ltfBull && !htfBear -> SmcAlignStyle(copy.smcAlignedBull, colors.buyText, colors.buyContainer, colors.buyBorder)
        htfBear && ltfBear && !htfBull -> SmcAlignStyle(copy.smcAlignedBear, colors.sellText, colors.sellContainer, colors.sellBorder)
        else -> SmcAlignStyle(copy.smcMixedBias, colors.standbyText, colors.standbyContainer, colors.standbyBorder)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smc_confluence_matrix_strip"),
        color = colors.inputBg,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = copy.smcMatrixTitle,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = alignBg,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, alignBorder)
                ) {
                    Text(
                        text = alignLabel,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = alignTextColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SMC_MATRIX_TIMEFRAMES.forEach { tf ->
                    val ind = byTf[tf]
                    val isSelected = tf == selectedTimeframe
                    val bias = ind?.smcBias ?: SmcStructureBias.NEUTRAL
                    val isHtf = tf == Timeframe.H4 || tf == Timeframe.H1

                    val dotColor = when (bias) {
                        SmcStructureBias.BULLISH -> colors.buy
                        SmcStructureBias.BEARISH -> colors.sell
                        SmcStructureBias.NEUTRAL -> colors.standby
                    }
                    val tagColor = when {
                        ind?.isWickLiquidityGrabOnly == true -> colors.standbyText
                        bias == SmcStructureBias.BULLISH -> colors.buyText
                        bias == SmcStructureBias.BEARISH -> colors.sellText
                        else -> colors.textSecondary
                    }
                    val cardBg = when {
                        isSelected -> colors.goldContainer
                        ind?.isWickLiquidityGrabOnly == true -> colors.standbyContainer
                        bias == SmcStructureBias.BULLISH -> colors.buyContainer.copy(alpha = 0.55f)
                        bias == SmcStructureBias.BEARISH -> colors.sellContainer.copy(alpha = 0.55f)
                        else -> colors.card
                    }
                    val cardBorder = when {
                        isSelected -> colors.gold
                        ind?.isWickLiquidityGrabOnly == true -> colors.standbyBorder
                        bias == SmcStructureBias.BULLISH -> colors.buyBorder
                        bias == SmcStructureBias.BEARISH -> colors.sellBorder
                        else -> colors.border
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onSelectTimeframe(tf) }
                            .testTag("smc_matrix_cell_${tf.code.lowercase()}"),
                        color = cardBg,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(if (isSelected) 1.3.dp else 1.dp, cardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = tf.code,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        color = if (isSelected) colors.goldText else colors.textPrimary
                                    )
                                }
                                Text(
                                    text = if (isHtf) "HTF" else "LTF",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 8.sp,
                                    color = colors.textMuted
                                )
                            }

                            Text(
                                text = ind?.smcStructureTag ?: "Syncing…",
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.2.sp,
                                lineHeight = 12.sp,
                                color = tagColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (ind?.isWickLiquidityGrabOnly == true) {
                                Text(
                                    text = "Wick Grab",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 7.8.sp,
                                    color = colors.standbyText,
                                    maxLines = 1
                                )
                            } else if (ind?.hasDisplacementFvg == true) {
                                Text(
                                    text = "1-Bar FVG",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 7.8.sp,
                                    color = colors.goldText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class SmcAlignStyle(
    val label: String,
    val textColor: Color,
    val bgColor: Color,
    val borderColor: Color
)

