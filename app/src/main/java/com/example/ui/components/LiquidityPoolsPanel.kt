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
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LiquidityPoolMap
import com.example.model.TradingSymbol
import com.example.ui.TerminalCopy
import com.example.ui.theme.BullionGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Institutional GMT+7 Liquidity Pools & Order Flow Magnets Panel:
 * - Visual Price-Ladder Mini-Map Bar (BSL Crimson above price, SSL Emerald below price, Gold Volume POC)
 * - PDH & PDL Cards with proximity distance & UNSWEPT/SWEPT magnet status
 * - Asian Range Box (06:00–14:00 GMT+7) with range width & ASIAN HIGH/LOW SWEPT flags
 * - Volume POC (Point of Control) glowing gold institutional equilibrium card
 */
@Composable
fun LiquidityPoolsPanel(
    copy: TerminalCopy,
    symbol: TradingSymbol,
    poolMap: LiquidityPoolMap,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val isKhmer = copy.analystCredit.contains("អ្នកវិភាគ")

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("liquidity_pools_panel"),
        color = colors.surface.copy(alpha = if (colors.isDark) 0.78f else 0.96f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row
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
                        imageVector = Icons.Rounded.AdsClick,
                        contentDescription = null,
                        tint = colors.goldText,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = copy.liquidityPanelTitle,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = colors.goldContainer,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "GMT+7",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = colors.goldText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // 1. Visual Liquidity Ladder / Mini-Map Bar
            VisualLiquidityLadderBar(
                copy = copy,
                symbol = symbol,
                poolMap = poolMap
            )

            // 2. PDH & PDL Side-by-Side Level Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidityLevelCard(
                    title = "PDH · BSL",
                    priceText = symbol.formatPrice(poolMap.pdh),
                    distanceText = formatSignedDistance(symbol, poolMap.distanceToPdh),
                    swept = poolMap.pdhSwept,
                    sweptLabel = copy.liquiditySwept,
                    unsweptLabel = copy.liquidityUnsweptMagnet,
                    isBuySideAbove = poolMap.pdh >= poolMap.currentPrice,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("liquidity_pdh_card")
                )
                LiquidityLevelCard(
                    title = "PDL · SSL",
                    priceText = symbol.formatPrice(poolMap.pdl),
                    distanceText = formatSignedDistance(symbol, poolMap.distanceToPdl),
                    swept = poolMap.pdlSwept,
                    sweptLabel = copy.liquiditySwept,
                    unsweptLabel = copy.liquidityUnsweptMagnet,
                    isBuySideAbove = poolMap.pdl >= poolMap.currentPrice,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("liquidity_pdl_card")
                )
            }

            // 3. Asian Range Box Card (06:00–14:00 GMT+7)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("liquidity_asian_range_card"),
                color = colors.inputBg,
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(
                    1.dp,
                    if (poolMap.asianHighSwept || poolMap.asianLowSwept) {
                        colors.standbyBorder
                    } else {
                        colors.border
                    }
                )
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = colors.standbyText,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = copy.asianRangeBoxTitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = colors.standbyContainer,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, colors.standbyBorder)
                        ) {
                            Text(
                                text = "${copy.asianRangeWidthLabel}: ${symbol.formatRawNumber(poolMap.asianRangeWidth)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.2.sp,
                                color = colors.standbyText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        AsianBoundaryTile(
                            label = "ASIAN HIGH",
                            priceText = symbol.formatPrice(poolMap.asianHigh),
                            distanceText = formatSignedDistance(symbol, poolMap.distanceToAsianHigh),
                            swept = poolMap.asianHighSwept,
                            sweptLabel = copy.asianHighSweptBadge,
                            unsweptLabel = copy.liquidityUnsweptMagnet,
                            accentColor = colors.sellText,
                            accentBg = colors.sellContainer,
                            accentBorder = colors.sellBorder,
                            modifier = Modifier.weight(1f)
                        )
                        AsianBoundaryTile(
                            label = "ASIAN LOW",
                            priceText = symbol.formatPrice(poolMap.asianLow),
                            distanceText = formatSignedDistance(symbol, poolMap.distanceToAsianLow),
                            swept = poolMap.asianLowSwept,
                            sweptLabel = copy.asianLowSweptBadge,
                            unsweptLabel = copy.liquidityUnsweptMagnet,
                            accentColor = colors.buyText,
                            accentBg = colors.buyContainer,
                            accentBorder = colors.buyBorder,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Volume POC (Point of Control) Glowing Gold Institutional Equilibrium Card
            val pocDelta = poolMap.distanceToPoc
            val zoneTag = when {
                abs(pocDelta) <= max(poolMap.asianRangeWidth * 0.08, 1e-6) ->
                    if (isKhmer) "នៅចំណុចតុល្យភាព POC" else "AT EQUILIBRIUM"
                pocDelta < 0.0 ->
                    if (isKhmer) "តំបន់ Premium (លើ POC)" else "PREMIUM · ABOVE POC"
                else ->
                    if (isKhmer) "តំបន់ Discount (ក្រោម POC)" else "DISCOUNT · BELOW POC"
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                BullionGold.copy(alpha = if (colors.isDark) 0.22f else 0.14f),
                                colors.goldContainer,
                                BullionGold.copy(alpha = if (colors.isDark) 0.16f else 0.10f)
                            )
                        )
                    )
                    .border(1.2.dp, BullionGold.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 9.dp)
                    .testTag("liquidity_poc_card")
            ) {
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
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BullionGold.copy(alpha = 0.20f))
                                .border(1.dp, BullionGold.copy(alpha = 0.65f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = copy.volumePocTitle,
                                tint = BullionGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = copy.volumePocTitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colors.goldText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$zoneTag · ${poolMap.pocVolumeSharePercent}% Vol",
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = symbol.formatPrice(poolMap.volumePoc),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = colors.goldText
                        )
                        Text(
                            text = formatSignedDistance(symbol, pocDelta),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.8.sp,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualLiquidityLadderBar(
    copy: TerminalCopy,
    symbol: TradingSymbol,
    poolMap: LiquidityPoolMap
) {
    val colors = LocalTerminalColors.current
    val levels = listOf(
        poolMap.pdh,
        poolMap.pdl,
        poolMap.asianHigh,
        poolMap.asianLow,
        poolMap.volumePoc,
        poolMap.currentPrice
    )
    val rawMin = levels.minOrNull() ?: poolMap.currentPrice
    val rawMax = levels.maxOrNull() ?: poolMap.currentPrice
    val pad = max((rawMax - rawMin) * 0.08, poolMap.currentPrice * 0.0005)
    val minPrice = rawMin - pad
    val maxPrice = rawMax + pad
    val span = (maxPrice - minPrice).coerceAtLeast(1e-6)

    fun norm(price: Double): Float = ((price - minPrice) / span).toFloat().coerceIn(0.03f, 0.97f)

    val liveX = norm(poolMap.currentPrice)
    val pdhX = norm(poolMap.pdh)
    val pdlX = norm(poolMap.pdl)
    val asianHiX = norm(poolMap.asianHigh)
    val asianLoX = norm(poolMap.asianLow)
    val pocX = norm(poolMap.volumePoc)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("liquidity_ladder_bar"),
        color = colors.inputBg,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = copy.liquidityLadderTitle,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.2.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "LIVE ${symbol.formatPrice(poolMap.currentPrice)}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = colors.textPrimary
                )
            }

            // Horizontal Price Ladder Rail Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            ) {
                val railY = size.height * 0.54f
                val railHeight = 7.dp.toPx()
                val w = size.width

                // Base track gradient: SSL Emerald (left / lower prices) -> Gold POC -> BSL Crimson (right / higher prices)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            colors.buy.copy(alpha = 0.28f),
                            colors.border.copy(alpha = 0.75f),
                            colors.sell.copy(alpha = 0.28f)
                        )
                    ),
                    topLeft = Offset(0f, railY - railHeight / 2f),
                    size = Size(w, railHeight),
                    cornerRadius = CornerRadius(railHeight / 2f, railHeight / 2f)
                )

                // Shaded Asian Range Box Band
                val aLeft = min(asianLoX, asianHiX) * w
                val aRight = max(asianLoX, asianHiX) * w
                drawRoundRect(
                    color = colors.standby.copy(alpha = 0.30f),
                    topLeft = Offset(aLeft, railY - railHeight * 0.9f),
                    size = Size((aRight - aLeft).coerceAtLeast(4.dp.toPx()), railHeight * 1.8f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                // Draw SSL / BSL markers (PDL, Asian Low, Asian High, PDH)
                fun drawPoolNode(xFrac: Float, isAboveLive: Boolean, isMajor: Boolean) {
                    val cx = xFrac * w
                    val nodeColor = if (isAboveLive) colors.sell else colors.buy
                    val radius = if (isMajor) 5.5.dp.toPx() else 4.dp.toPx()
                    drawCircle(
                        color = nodeColor.copy(alpha = 0.28f),
                        radius = radius + 3.5.dp.toPx(),
                        center = Offset(cx, railY)
                    )
                    drawCircle(
                        color = nodeColor,
                        radius = radius,
                        center = Offset(cx, railY)
                    )
                }

                drawPoolNode(pdlX, poolMap.pdl >= poolMap.currentPrice, isMajor = true)
                drawPoolNode(asianLoX, poolMap.asianLow >= poolMap.currentPrice, isMajor = false)
                drawPoolNode(asianHiX, poolMap.asianHigh >= poolMap.currentPrice, isMajor = false)
                drawPoolNode(pdhX, poolMap.pdh >= poolMap.currentPrice, isMajor = true)

                // Glowing Gold Volume POC diamond & vertical equilibrium line
                val pocPx = pocX * w
                drawLine(
                    color = BullionGold.copy(alpha = 0.75f),
                    start = Offset(pocPx, 2.dp.toPx()),
                    end = Offset(pocPx, size.height - 2.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val d = 6.dp.toPx()
                val diamond = Path().apply {
                    moveTo(pocPx, railY - d)
                    lineTo(pocPx + d, railY)
                    lineTo(pocPx, railY + d)
                    lineTo(pocPx - d, railY)
                    close()
                }
                drawPath(path = diamond, color = BullionGold)

                // Bright Live Price Indicator Cursor
                val livePx = liveX * w
                drawLine(
                    color = colors.textPrimary,
                    start = Offset(livePx, 1.dp.toPx()),
                    end = Offset(livePx, size.height - 1.dp.toPx()),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = colors.textPrimary,
                    radius = 4.dp.toPx(),
                    center = Offset(livePx, 5.dp.toPx())
                )
            }

            // Color-Coded Legend Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LadderLegendChip("SSL Below", colors.buyText, colors.buy)
                LadderLegendChip("Asian Box", colors.standbyText, colors.standby)
                LadderLegendChip("Volume POC", colors.goldText, BullionGold)
                LadderLegendChip("BSL Above", colors.sellText, colors.sell)
            }
        }
    }
}

@Composable
private fun LadderLegendChip(
    label: String,
    textColor: Color,
    dotColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.4.sp,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun LiquidityLevelCard(
    title: String,
    priceText: String,
    distanceText: String,
    swept: Boolean,
    sweptLabel: String,
    unsweptLabel: String,
    isBuySideAbove: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    val sideAccent = if (isBuySideAbove) colors.sellText else colors.buyText
    val sideBg = if (isBuySideAbove) colors.sellContainer else colors.buyContainer
    val sideBorder = if (isBuySideAbove) colors.sellBorder else colors.buyBorder

    val statusText = if (swept) sweptLabel else unsweptLabel
    val statusColor = if (swept) colors.textMuted else sideAccent
    val statusBg = if (swept) colors.card else sideBg
    val statusBorder = if (swept) colors.border else sideBorder

    Surface(
        modifier = modifier,
        color = colors.inputBg,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, if (swept) colors.border else sideBorder.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = sideAccent
                )
                Text(
                    text = distanceText,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = colors.textSecondary
                )
            }
            Text(
                text = priceText,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = colors.textPrimary
            )
            Surface(
                color = statusBg,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(0.8.dp, statusBorder)
            ) {
                Text(
                    text = statusText,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.6.sp,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun AsianBoundaryTile(
    label: String,
    priceText: String,
    distanceText: String,
    swept: Boolean,
    sweptLabel: String,
    unsweptLabel: String,
    accentColor: Color,
    accentBg: Color,
    accentBorder: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = modifier,
        color = if (swept) accentBg.copy(alpha = 0.55f) else colors.card,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (swept) accentBorder else colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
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
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = accentColor
                )
                Text(
                    text = distanceText,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp,
                    color = colors.textMuted
                )
            }
            Text(
                text = priceText,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = colors.textPrimary
            )
            Text(
                text = if (swept) sweptLabel else unsweptLabel,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                color = if (swept) accentColor else colors.standbyText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatSignedDistance(symbol: TradingSymbol, delta: Double): String {
    val sign = if (delta >= 0.0) "+" else "-"
    return "$sign${symbol.formatRawNumber(abs(delta))}"
}
