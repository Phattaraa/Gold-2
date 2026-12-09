package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TradingSymbol
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold
import java.util.Locale
import kotlin.math.abs

private val RISK_PRESETS = listOf("0.5", "1.0", "1.5", "2.0")

@Composable
fun ExnessRiskCalculatorPanel(
    copy: TerminalCopy,
    selectedSymbol: TradingSymbol,
    balanceInput: String,
    riskPercentInput: String,
    entryPriceInput: String,
    stopLossPriceInput: String,
    slDistanceInput: String,
    prefillSourceLabel: String?,
    onSelectSymbol: (TradingSymbol) -> Unit,
    onBalanceChange: (String) -> Unit,
    onRiskPercentChange: (String) -> Unit,
    onEntryPriceChange: (String) -> Unit,
    onStopLossPriceChange: (String) -> Unit,
    onSlDistanceChange: (String) -> Unit,
    onClearPrefill: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current

    val balance = balanceInput.replace(",", "").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val riskPct = riskPercentInput.replace(",", "").trim().toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
    val entryPrice = entryPriceInput.replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0.0 }
    val stopLossPrice = stopLossPriceInput.replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0.0 }
    val derivedDistance = if (entryPrice != null && stopLossPrice != null) abs(entryPrice - stopLossPrice) else null
    val slDistance = slDistanceInput.replace(",", "").trim().toDoubleOrNull()?.coerceAtLeast(0.0)
        ?: derivedDistance
        ?: 0.0

    // Exness MT5 Lot Math:
    // USD-quoted (XAUUSD=100, XAUT=100, BTC/ETH=1, EURUSD/GBPUSD=100,000, USOIL=1,000):
    //   USD per 1.0 price move per 1.0 lot = contractSizePerLot
    // JPY-quoted (USDJPY):
    //   USD per 1.0 price move per 1.0 lot = contractSizePerLot / entryPrice (default ~150.0)
    val usdPerUnitMovePerLot = if (selectedSymbol == TradingSymbol.USDJPY) {
        val jpyRate = (entryPrice ?: 150.0).coerceAtLeast(50.0)
        selectedSymbol.contractSizePerLot / jpyRate
    } else {
        selectedSymbol.contractSizePerLot
    }

    fun calcExnessLots(riskDollar: Double): Double =
        if (slDistance > 0.0 && usdPerUnitMovePerLot > 0.0) {
            (riskDollar / (slDistance * usdPerUnitMovePerLot)).coerceAtLeast(0.0)
        } else 0.0

    val riskAmount1Pct = balance * 0.01
    val riskAmount2Pct = balance * 0.02
    val lots1Pct = calcExnessLots(riskAmount1Pct)
    val lots2Pct = calcExnessLots(riskAmount2Pct)

    val riskAmount = balance * (riskPct / 100.0)
    val recommendedLots = calcExnessLots(riskAmount)
    val tp1Profit = riskAmount * 1.5
    val tp2Profit = riskAmount * 3.0

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.inputBg,
        unfocusedContainerColor = colors.inputBg,
        focusedBorderColor = colors.gold,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.gold,
        focusedLabelColor = colors.goldText,
        unfocusedLabelColor = colors.textSecondary
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("exness_risk_calculator_panel"),
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Calculate,
                    contentDescription = null,
                    tint = colors.goldText,
                    modifier = Modifier.size(19.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = copy.calcTitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${copy.calcSubtitle} · ${selectedSymbol.displayName}",
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 11.sp,
                        color = colors.textMuted
                    )
                }
            }

            // Pre-filled from AI Signal confirmation pill
            if (!prefillSourceLabel.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_prefill_banner"),
                    color = colors.goldContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colors.goldText,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${copy.calcPrefilledPrefix}: $prefillSourceLabel",
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colors.goldText
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear prefill badge",
                            tint = colors.goldText,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(onClick = onClearPrefill)
                        )
                    }
                }
            }

            // Instrument Selector Pills (so user can verify or switch Exness contract size)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TradingSymbol.entries.forEach { sym ->
                    val selected = sym == selectedSymbol
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.gold else colors.inputBg)
                            .border(
                                1.dp,
                                if (selected) colors.gold else colors.border,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectSymbol(sym) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("calc_symbol_${sym.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sym.shortPill,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (selected) OnBullionGold else colors.textPrimary
                        )
                    }
                }
            }

            // Entry Price & Stop Loss Price Row (auto-computes exact SL Distance)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = entryPriceInput,
                    onValueChange = onEntryPriceChange,
                    label = {
                        Text(copy.calcEntryLabel, fontFamily = NotoSansKhmerFamily, fontSize = 11.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(11.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calc_entry_input")
                )
                OutlinedTextField(
                    value = stopLossPriceInput,
                    onValueChange = onStopLossPriceChange,
                    label = {
                        Text(copy.calcStopLossLabel, fontFamily = NotoSansKhmerFamily, fontSize = 11.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(11.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calc_stop_loss_price_input")
                )
            }

            // Account Balance & Computed SL Distance Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = balanceInput,
                    onValueChange = onBalanceChange,
                    label = {
                        Text(copy.balanceLabel, fontFamily = NotoSansKhmerFamily, fontSize = 11.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(11.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1.15f)
                        .testTag("calc_balance_input")
                )
                OutlinedTextField(
                    value = slDistanceInput,
                    onValueChange = onSlDistanceChange,
                    label = {
                        Text(copy.slDistanceLabel, fontFamily = NotoSansKhmerFamily, fontSize = 11.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(11.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calc_sl_input")
                )
            }

            // Dedicated Side-by-Side 1% vs 2% Institutional Exness Lot Size Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_1_2_pct_comparison"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalcOutputTile(
                    label = copy.calcOnePercentTitle,
                    value = String.format(Locale.US, "%.2f lots", lots1Pct),
                    subValue = String.format(Locale.US, "Risk $%,.2f", riskAmount1Pct),
                    accent = colors.buyText,
                    bg = colors.buyContainer,
                    border = colors.buyBorder,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onRiskPercentChange("1.0") }
                        .testTag("calc_lot_1pct_tile")
                )
                CalcOutputTile(
                    label = copy.calcTwoPercentTitle,
                    value = String.format(Locale.US, "%.2f lots", lots2Pct),
                    subValue = String.format(Locale.US, "Risk $%,.2f", riskAmount2Pct),
                    accent = colors.goldText,
                    bg = colors.goldContainer,
                    border = colors.gold.copy(alpha = 0.55f),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onRiskPercentChange("2.0") }
                        .testTag("calc_lot_2pct_tile")
                )
            }

            // Custom Risk % Input + Quick 0.5% / 1% / 1.5% / 2% Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = riskPercentInput,
                    onValueChange = onRiskPercentChange,
                    label = {
                        Text(copy.riskPercentLabel, fontFamily = NotoSansKhmerFamily, fontSize = 11.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(11.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calc_risk_input")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1.6f)
                ) {
                    RISK_PRESETS.forEach { preset ->
                        val active = riskPercentInput.trim() == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) colors.gold else colors.inputBg)
                                .border(
                                    1.dp,
                                    if (active) colors.gold else colors.border,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable { onRiskPercentChange(preset) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$preset%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) OnBullionGold else colors.textPrimary
                            )
                        }
                    }
                }
            }

            // Calculated Institutional Outputs Grid (Custom Risk %)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalcOutputTile(
                    label = copy.riskAmountLabel,
                    value = String.format(Locale.US, "$%,.2f", riskAmount),
                    accent = colors.sellText,
                    bg = colors.sellContainer,
                    border = colors.sellBorder,
                    modifier = Modifier.weight(1f)
                )
                CalcOutputTile(
                    label = copy.recLotSizeLabel,
                    value = String.format(Locale.US, "%.2f lots", recommendedLots),
                    accent = colors.goldText,
                    bg = colors.goldContainer,
                    border = colors.gold.copy(alpha = 0.5f),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalcOutputTile(
                    label = copy.estTp1ProfitLabel,
                    value = String.format(Locale.US, "+$%,.2f", tp1Profit),
                    accent = colors.buyText,
                    bg = colors.buyContainer,
                    border = colors.buyBorder,
                    modifier = Modifier.weight(1f)
                )
                CalcOutputTile(
                    label = copy.estTp2ProfitLabel,
                    value = String.format(Locale.US, "+$%,.2f", tp2Profit),
                    accent = colors.buyText,
                    bg = colors.buyContainer,
                    border = colors.buyBorder,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CalcOutputTile(
    label: String,
    value: String,
    accent: Color,
    bg: Color,
    border: Color,
    subValue: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontFamily = NotoSansKhmerFamily,
                fontSize = 10.sp,
                color = colors.textSecondary
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                color = accent
            )
            if (!subValue.isNullOrBlank()) {
                Text(
                    text = subValue,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = colors.textMuted
                )
            }
        }
    }
}
