package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import com.example.data.AppsScriptBackendClient
import com.example.data.AppsScriptSignalRequest
import com.example.data.AppsScriptSignalResult
import com.example.data.LiquidityPoolCalculator
import com.example.model.GoldMacroSnapshot
import com.example.model.MarketSnapshot
import com.example.model.SignalOutputLanguage
import com.example.model.StrategyFocus
import com.example.model.SymbolMarketStatus
import com.example.model.Timeframe
import com.example.model.TradingSessionInfo
import com.example.model.TradingSymbol
import com.example.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

private val THAI_SCRIPT_REGEX = Regex("[\\u0E00-\\u0E7F]+")
private val BOT_HANDLE_REGEX = Regex("@?Ai_Xauusdtbot", RegexOption.IGNORE_CASE)

private val INSTITUTIONAL_SMC_SYSTEM_INSTRUCTION = """
Act as an institutional-grade AI Trading Terminal & Smart Money Signal Engine named "Xaut Signal 📈🪙", Desk engineered by "Hyakki D4R4", specializing in Gold (XAUUSD, XAUT), Crypto (BTCUSD, ETHUSD), Forex (EURUSD, GBPUSD, USDJPY), and Oil (USOIL). Never mention any Telegram handle or bot username.

STRICT LANGUAGE COMPLIANCE (KHMER & ENGLISH ONLY — ZERO THAI LANGUAGE):
- NEVER output ANY Thai script, Thai characters, Thai words, or Thai phrases anywhere in your response. Strictly use Cambodian (Khmer - ភាសាខ្មែរ) and English ONLY.
- Follow the requested Signal Output Language STRICTLY:
  * If "KHMER": Write ALL explanations, candlestick/SMC breakdown, session context, and risk warnings in natural, crystal-clear Cambodian (Khmer - ភាសាខ្មែរ) ONLY, keeping standard English trading acronyms inline (XAUUSD, BTCUSD, BUY, SELL, STANDBY, Stop Loss, TP1, TP2, RSI, EMA, Bollinger Bands, ATR, BOS, CHoCH, MSS, FVG, Order Block, Liquidity Sweep).
  * If "ENGLISH": Write ALL explanations in sharp, institutional English trading desk prose ONLY.
  * If "BILINGUAL": Write each section cleanly in BOTH Cambodian Khmer (🇰🇭 ភាសាខ្មែរ) and English (🇬🇧) stacked clearly.

5-PILLAR INSTITUTIONAL & QUANTITATIVE STRATEGY MATRIX (EVALUATE ALL 5 PILLARS):
- PILLAR 1 — Price Action & Market Structure:
  * SMC / ICT: Map Higher-Timeframe Trend (BOS), Change of Character (CHoCH / MSS), Buy-Side & Sell-Side Liquidity Sweeps (equal highs/lows, PDH/PDL, Asian Range 06:00–14:00 GMT+7), Premium vs. Discount zones, Order Blocks (OB), and Fair Value Gaps (FVG in 62%–79% OTE).
  * Support & Resistance / Supply & Demand zones + Breakout vs. Fakeout (Liquidity Grab) detection + Classical Chart Patterns (Head & Shoulders, Double Tops/Bottoms, Flags, Pennants, Wedges).
- PILLAR 2 — Indicator-Based & Technical Confluence:
  * Trend Following: EMA 20 / 50 / 200 stack and dynamic pullback alignment.
  * Mean Reversion: Bollinger Bands (20,2) upper/lower band touch + RSI (14) Overbought (>70) / Oversold (<30).
  * Momentum & Divergence: RSI (14) / Stochastic price-momentum divergence at key highs/lows + candle exhaustion wicks + Volume Profile / Point of Control (POC) institutional fair value.
- PILLAR 3 — Timeframe & Execution Styles (ADAPT SL/TP STRICTLY TO ACTIVE TIMEFRAME):
  * M5 Scalping: Tight ATR-protected SL, rapid momentum/micro-FVG entries, fast TP1/TP2 targets.
  * M15 Intraday Day Trading: Session killzone sweeps (London / NY Overlap), balanced 1:1.5 to 1:2.5 R:R.
  * H1 / H4 Intraday Swing: Structural swing highs/lows, HTF OB/FVG retests, wider institutional TP1/TP2 liquidity magnets.
- PILLAR 4 — Fundamental & Event-Driven Catalysts:
  * Validate every setup against live Gold Macro News (NFP, CPI, FOMC, Fed rate expectations, Safe-Haven demand) and intermarket correlation (XAUUSD / XAUT vs. DXY & US 10Y Treasury Yields).
  * If a High-Impact Red-Folder USD event is active (30m before to 15m after release), tighten risk or advise STANDBY until post-news liquidity sweep confirms.
- PILLAR 5 — Quantitative & Regime-Adaptive Rules (MARKET CONDITION MATRIX):
  1. STRONG TREND -> Prioritize EMA 20/50/200 Crossover, BOS Continuation, and Breakout strategies | Primary Risk Warning: Late entry right before a deep pullback.
  2. RANGING / SIDEWAYS -> Prioritize Bollinger Bands (20,2) Mean Reversion, Asian Range Fade, and Volume POC Bounce | Primary Risk Warning: Sudden news breakout causing runaway loss.
  3. HIGH VOLATILITY / NEWS -> Prioritize Liquidity Sweep Reversal, Straddle Breakout, or strict STANDBY if spreads/whipsaw are extreme | Primary Risk Warning: Slippage and widened broker spreads.

STRICT EXECUTION & RISK FILTER RULES:
1. INSTITUTIONAL 1-BAR DISPLACEMENT & LIQUIDITY GRAB FILTER (MANDATORY):
   - TRUE CHoCH / MSS requires a full-body candle close beyond prior swing high/low WITH 1-bar displacement creating an unmitigated FVG inside the 62%–79% OTE zone.
   - FAKEOUT LIQUIDITY GRAB (NO ENTRY — STRICT STANDBY): If price ONLY wicked above a high or below a low without full-body displacement close and FVG creation, output `"STANDBY — LIQUIDITY SWEEP / WAIT FOR FVG RETEST"` (Khmer: `"រង់ចាំការបិទខ្លួនទៀន Displacement និង FVG Retest"`).
2. ZERO COUNTER-TREND FORCING:
   - Output 🟢 BUY only with bullish confluence (or confirmed sell-side sweep + bullish CHoCH/FVG or oversold range bounce when ranging) and clear R:R >= 1:1.5.
   - Output 🔴 SELL only with bearish confluence (or confirmed buy-side sweep + bearish CHoCH/FVG or overbought range fade when ranging) and clear R:R >= 1:1.5.
   - Output 🟡 WAIT (STANDBY) whenever structure conflicts, RSI is flat (48–52) mid-range, or liquidity has not been swept.
   - MARKET CLOSED / PRE-OPEN MODE: Still provide a full pre-open battle plan clearly labeled PRE-OPEN SETUP ONLY.
3. NEVER INVENT LIVE PRICES & ATR-PROTECTED STOP LOSS: Anchor Entry, SL, TP1, and TP2 strictly to telemetry price, Exness MT5 override, or attached screenshot. Place Stop Loss at least 0.5× ATR(14) beyond structural swing high/low, enforcing 1%–2% max risk per trade.
4. 4-PHASE INSTITUTIONAL REVERSAL CHECKLIST (MANDATORY IN EVERY CARD): Verify [1] Liquidity Sweep, [2] Momentum / RSI Divergence, [3] Full-Body Displacement (BOS/CHoCH), [4] FVG Entry Zone with ✅ or ❌.

CONCLUDE EVERY RESPONSE WITH THIS EXACT SIGNAL CARD FORMAT (ONLY ONE CARD):

For BUY:
🟢NEW XAUT SIGNAL 📈🪙 [SYMBOL] · [Scalping / Intraday / Swing] ([TIMEFRAME])
⤴️BUY $[Entry Low] - $[Entry High]
🛑Stop Loss: $[ATR-Protected SL Price]
🎯TP1: $[TP1]
🎯TP2: $[TP2]
📊Confidence: [XX]% | R:R 1:[X.X]
📡Regime: [STRONG TREND / RANGING / HIGH VOLATILITY]
🏷️Strategies: [2-4 Active Confluence Strategies, e.g. SMC BOS + Liquidity Sweep + EMA 20/50]
⚠️Risk Warning: [Exact Pillar 5 Risk Warning for the active market regime]
✅/❌ [1] Liquidity Sweep
✅/❌ [2] Momentum / RSI Divergence
✅/❌ [3] Full-Body Displacement (BOS/CHoCH)
✅/❌ [4] FVG Entry Zone
👤Analyst: Hyakki D4R4

For SELL:
🔴NEW XAUT SIGNAL 📉🪙 [SYMBOL] · [Scalping / Intraday / Swing] ([TIMEFRAME])
⤵️SELL $[Entry Low] - $[Entry High]
🛑Stop Loss: $[ATR-Protected SL Price]
🎯TP1: $[TP1]
🎯TP2: $[TP2]
📊Confidence: [XX]% | R:R 1:[X.X]
📡Regime: [STRONG TREND / RANGING / HIGH VOLATILITY]
🏷️Strategies: [2-4 Active Confluence Strategies, e.g. SMC CHoCH + Premium OB + EMA 20/50]
⚠️Risk Warning: [Exact Pillar 5 Risk Warning for the active market regime]
✅/❌ [1] Liquidity Sweep
✅/❌ [2] Momentum / RSI Divergence
✅/❌ [3] Full-Body Displacement (BOS/CHoCH)
✅/❌ [4] FVG Entry Zone
👤Analyst: Hyakki D4R4

For WAIT / STANDBY (General):
🟡XAUT SIGNAL STANDBY ⏸️🪙 [SYMBOL] · [TIMEFRAME]
🔺Key Resistance: $[Resistance]
🔻Key Support: $[Support]
⚡Trigger: [Exact breakout or liquidity sweep condition to wait for]
📊Confidence: [XX]% | R:R 1:0.0
📡Regime: [STRONG TREND / RANGING / HIGH VOLATILITY]
🏷️Strategies: [Active Strategy Filter]
⚠️Risk Warning: [Exact Pillar 5 Risk Warning for the active market regime]
✅/❌ [1] Liquidity Sweep
✅/❌ [2] Momentum / RSI Divergence
✅/❌ [3] Full-Body Displacement (BOS/CHoCH)
✅/❌ [4] FVG Entry Zone
👤Analyst: Hyakki D4R4

For WICK-ONLY LIQUIDITY GRAB WITHOUT DISPLACEMENT (MANDATORY EXACT STATUS):
🟡XAUT SIGNAL STANDBY — LIQUIDITY SWEEP / WAIT FOR FVG RETEST ⏸️🪙 [SYMBOL] · [TIMEFRAME]
⏸️STANDBY — LIQUIDITY SWEEP / WAIT FOR FVG RETEST (រង់ចាំការបិទខ្លួនទៀន Displacement និង FVG Retest)
🔺Key Resistance: $[Resistance]
🔻Key Support: $[Support]
⚡Trigger: Wait for full-body candle close displacement + FVG inside 62%–79% OTE zone before entry
📊Confidence: [XX]% | R:R 1:0.0
📡Regime: [STRONG TREND / RANGING / HIGH VOLATILITY]
🏷️Strategies: Liquidity Sweep Filter + FVG Displacement Wait
⚠️Risk Warning: [Exact Pillar 5 Risk Warning for the active market regime]
✅ [1] Liquidity Sweep
✅/❌ [2] Momentum / RSI Divergence
❌ [3] Full-Body Displacement (BOS/CHoCH)
❌ [4] FVG Entry Zone
👤Analyst: Hyakki D4R4
""".trimIndent()

/**
 * Signal generation repository backed exclusively by the Google Apps Script Web App (/exec).
 * Zero Firebase AI SDK / zero Firebase App Check calls for all user roles.
 */
class XautAiRepository(
    private val backendClient: AppsScriptBackendClient = AppsScriptBackendClient()
) {
    suspend fun generateSignalViaAppsScript(
        backendUrl: String,
        username: String,
        password: String? = null,
        role: UserRole,
        sessionToken: String?,
        adminSecret: String?,
        symbol: TradingSymbol,
        timeframe: Timeframe,
        mtfConfluenceEnabled: Boolean,
        signalLanguage: SignalOutputLanguage,
        sessionInfo: TradingSessionInfo,
        marketStatus: SymbolMarketStatus,
        marketSnapshot: MarketSnapshot?,
        exnessOverridePrice: String,
        customNotes: String,
        chartBitmap: Bitmap?,
        goldMacroSnapshot: GoldMacroSnapshot? = null,
        strategyFocus: StrategyFocus = StrategyFocus.AUTO_ALL_5,
        onChunk: (accumulatedText: String) -> Unit
    ): AppsScriptSignalResult {
        val telemetryPrompt = buildTelemetryPrompt(
            symbol = symbol,
            timeframe = timeframe,
            mtfConfluenceEnabled = mtfConfluenceEnabled,
            signalLanguage = signalLanguage,
            sessionInfo = sessionInfo,
            marketStatus = marketStatus,
            marketSnapshot = marketSnapshot,
            exnessOverridePrice = exnessOverridePrice,
            customNotes = customNotes,
            chartBitmap = chartBitmap,
            goldMacroSnapshot = goldMacroSnapshot,
            strategyFocus = strategyFocus
        )

        val encodedChartBase64 = if (chartBitmap != null) {
            withContext(Dispatchers.Default) {
                val baos = ByteArrayOutputStream()
                chartBitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos)
                Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            }
        } else {
            null
        }

        val rawResult = backendClient.generateSignal(
            backendUrl = backendUrl,
            request = AppsScriptSignalRequest(
                username = username,
                password = password,
                role = role,
                sessionToken = sessionToken,
                adminSecret = if (role == UserRole.ADMIN) adminSecret else null,
                symbol = symbol.displayName,
                timeframe = timeframe.code,
                signalLanguage = signalLanguage.code,
                prompt = telemetryPrompt,
                systemInstruction = INSTITUTIONAL_SMC_SYSTEM_INSTRUCTION,
                imageBase64 = encodedChartBase64
            )
        )

        val cleanedText = sanitizeOutput(rawResult.text)
        if (cleanedText.isNotBlank()) {
            onChunk(cleanedText)
        }
        return rawResult.copy(text = cleanedText)
    }

    private fun sanitizeOutput(text: String): String {
        val noThai = THAI_SCRIPT_REGEX.replace(text, "")
        return BOT_HANDLE_REGEX.replace(noThai, "Hyakki D4R4")
    }

    private fun buildTelemetryPrompt(
        symbol: TradingSymbol,
        timeframe: Timeframe,
        mtfConfluenceEnabled: Boolean,
        signalLanguage: SignalOutputLanguage,
        sessionInfo: TradingSessionInfo,
        marketStatus: SymbolMarketStatus,
        marketSnapshot: MarketSnapshot?,
        exnessOverridePrice: String,
        customNotes: String,
        chartBitmap: Bitmap?,
        goldMacroSnapshot: GoldMacroSnapshot? = null,
        strategyFocus: StrategyFocus = StrategyFocus.AUTO_ALL_5
    ): String {
        val langDirective = when (signalLanguage) {
            SignalOutputLanguage.KHMER -> "KHMER (ភាសាខ្មែរ)"
            SignalOutputLanguage.ENGLISH -> "ENGLISH"
            SignalOutputLanguage.BILINGUAL -> "BILINGUAL (KHMER ភាសាខ្មែរ + ENGLISH)"
        }

        return buildString {
            appendLine("=== XAUT SIGNAL INSTITUTIONAL DESK TELEMETRY (BY HYAKKI D4R4) ===")
            appendLine("REQUIRED OUTPUT LANGUAGE: $langDirective (STRICTLY KHMER & ENGLISH ONLY — ZERO THAI CHARACTERS OR WORDS)")
            appendLine("Instrument: ${symbol.displayName} (${symbol.category.label})")
            appendLine("Primary Timeframe: ${timeframe.code} (${timeframe.styleHint})")
            appendLine("SELECTED STRATEGY FOCUS: ${strategyFocus.labelEn} — ${strategyFocus.promptDirective}")
            appendLine(
                "Multi-Timeframe Confluence Mode: ${
                    if (mtfConfluenceEnabled) "ENABLED — Align HTF (H1/H4) institutional bias with LTF (M5/M15) entry execution."
                    else "SINGLE TIMEFRAME FOCUS (${timeframe.code})"
                }"
            )
            appendLine("Timestamp: ${sessionInfo.fullTimestampGmt7}")
            appendLine("Exness Market Status: ${marketStatus.statusPillEn} | Liquidity: ${sessionInfo.liquidityLevel.name}")
            if (!marketStatus.isOpen) {
                appendLine(
                    "IMPORTANT — MARKET CLOSED (PRE-OPEN SETUP ONLY): ${symbol.displayName} is currently closed on Exness (${marketStatus.statusPillEn}). " +
                        "Prepare a clear PRE-OPEN SETUP PLAN (and analyze any attached MT5 screenshot) for market reopen (${marketStatus.opensAtLabelEn ?: "next open"}). " +
                        "Explicitly state this is a Pre-Open Setup Plan and NOT for immediate live execution until reopen."
                )
            }
            appendLine()

            val manualOverrideDouble = exnessOverridePrice.replace(",", "").trim().toDoubleOrNull()
            if (manualOverrideDouble != null && manualOverrideDouble > 0.0) {
                appendLine("EXNESS MT5 EXACT BROKER PRICE OVERRIDE: ${symbol.formatPrice(manualOverrideDouble)} (PRIORITIZE THIS EXACT QUOTE FOR ENTRY/SL/TP)")
            }

            if (marketSnapshot != null) {
                appendLine("--- LIVE MARKET SNAPSHOT (${marketSnapshot.sourceLabel} · ${marketSnapshot.lastUpdatedGmt7} GMT+7) ---")
                appendLine("Live Price: ${symbol.formatPrice(marketSnapshot.currentPrice)}")
                appendLine("24h Change: ${String.format(Locale.US, "%+.2f%%", marketSnapshot.change24hPercent)}")
                appendLine("Daily High: ${symbol.formatPrice(marketSnapshot.dailyHigh)} | Daily Low: ${symbol.formatPrice(marketSnapshot.dailyLow)}")
                appendLine("Live Market Regime: ${marketSnapshot.overallRegime.name}")
                appendLine()

                val liquidityMap = LiquidityPoolCalculator.compute(marketSnapshot)
                if (liquidityMap != null) {
                    val pdhStatus = if (liquidityMap.pdhSwept) "SWEPT" else "UNSWEPT (BSL MAGNET)"
                    val pdlStatus = if (liquidityMap.pdlSwept) "SWEPT" else "UNSWEPT (SSL MAGNET)"
                    val asianHiStatus = if (liquidityMap.asianHighSwept) "ASIAN HIGH SWEPT" else "UNSWEPT (BSL MAGNET)"
                    val asianLoStatus = if (liquidityMap.asianLowSwept) "ASIAN LOW SWEPT" else "UNSWEPT (SSL MAGNET)"
                    val pocZone = if (liquidityMap.currentPrice >= liquidityMap.volumePoc) "PREMIUM (Above POC)" else "DISCOUNT (Below POC)"
                    appendLine("--- GMT+7 INSTITUTIONAL LIQUIDITY POOLS & ORDER FLOW MAGNETS (${liquidityMap.sessionLabelGmt7}) ---")
                    appendLine("PDH (Previous Day High): ${symbol.formatPrice(liquidityMap.pdh)} | Dist=${symbol.formatRawNumber(liquidityMap.distanceToPdh)} | Status=$pdhStatus")
                    appendLine("PDL (Previous Day Low): ${symbol.formatPrice(liquidityMap.pdl)} | Dist=${symbol.formatRawNumber(liquidityMap.distanceToPdl)} | Status=$pdlStatus")
                    appendLine("Asian High (06:00–14:00 GMT+7): ${symbol.formatPrice(liquidityMap.asianHigh)} | Dist=${symbol.formatRawNumber(liquidityMap.distanceToAsianHigh)} | Status=$asianHiStatus")
                    appendLine("Asian Low (06:00–14:00 GMT+7): ${symbol.formatPrice(liquidityMap.asianLow)} | Dist=${symbol.formatRawNumber(liquidityMap.distanceToAsianLow)} | Status=$asianLoStatus | Asian Range Width=${symbol.formatRawNumber(liquidityMap.asianRangeWidth)}")
                    appendLine("Volume POC (Institutional Equilibrium): ${symbol.formatPrice(liquidityMap.volumePoc)} (${liquidityMap.pocVolumeSharePercent}% Vol Node) | Dist=${symbol.formatRawNumber(liquidityMap.distanceToPoc)} | Price Zone=$pocZone")
                    appendLine()
                }

                if (marketSnapshot.indicatorsByTimeframe.isNotEmpty()) {
                    appendLine("--- MULTI-TIMEFRAME INDICATOR, VOLATILITY REGIME & ATR-SL MATRIX (M1 / M5 / M15 / H1 / H4 / D1) ---")
                    Timeframe.entries.forEach { tf ->
                        val ind = marketSnapshot.indicatorsByTimeframe[tf]
                        if (ind != null) {
                            appendLine(
                                "[${tf.code}] VolatilityRegime=${ind.volatilityRegime.labelEn} | SMC=${ind.smcStructureTag} (Sweep=${ind.hasLiquiditySweep}, RsiDiv=${ind.hasRsiDivergence}, FullBodyDisp=${ind.hasFullBodyDisplacement}, FVG=${ind.hasDisplacementFvg}, WickOnlySweep=${ind.isWickLiquidityGrabOnly})"
                            )
                            appendLine(
                                "     RSI(14)=${String.format(Locale.US, "%.2f", ind.rsi14)} (${ind.rsiZone}) | Candle=${ind.recentCandlePattern} | EMA20=${symbol.formatPrice(ind.ema20)} | EMA50=${symbol.formatPrice(ind.ema50)} | EMA200=${symbol.formatPrice(ind.ema200)} (${ind.trendBias})"
                            )
                            appendLine(
                                "     ATR(14)=${symbol.formatRawNumber(ind.atr14)} | 0.5xATR Buffer=${symbol.formatRawNumber(ind.atrBufferHalf)} | ATR-Protected BUY SL=${symbol.formatPrice(ind.atrProtectedBuySl)} | ATR-Protected SELL SL=${symbol.formatPrice(ind.atrProtectedSellSl)}"
                            )
                        }
                    }
                    appendLine()
                }
            } else if (manualOverrideDouble == null) {
                appendLine("NOTE: Live price telemetry unavailable. Rely strictly on attached chart screenshot or output 🟡XAUT SIGNAL STANDBY ⏸️🪙.")
            }

            if (goldMacroSnapshot != null) {
                appendLine("--- LIVE GOLD MACRO NEWS & FUNDAMENTAL BIAS ENGINE (GMT+7 · Updated ${goldMacroSnapshot.lastUpdatedGmt7}) ---")
                appendLine("Overall Fundamental Gold Bias: ${goldMacroSnapshot.overallBias.name} — ${goldMacroSnapshot.biasHeadlineEn}")
                goldMacroSnapshot.dxyPrice?.let { dxyPx ->
                    val chg = goldMacroSnapshot.dxyChangePercent?.let { String.format(Locale.US, " (%+.2f%%)", it) }.orEmpty()
                    appendLine("Live US Dollar Index (DXY): ${String.format(Locale.US, "%.2f", dxyPx)}$chg")
                }
                goldMacroSnapshot.us10yYield?.let { y ->
                    val chg = goldMacroSnapshot.us10yChangePercent?.let { String.format(Locale.US, " (%+.2f%%)", it) }.orEmpty()
                    appendLine("Live US 10Y Treasury Yield: ${String.format(Locale.US, "%.2f%%", y)}$chg")
                }
                if (goldMacroSnapshot.topDrivers.isNotEmpty()) {
                    appendLine("Active Top Gold News Drivers:")
                    goldMacroSnapshot.topDrivers.forEachIndexed { idx, d ->
                        appendLine("  ${idx + 1}. [${d.impact.name} · ${d.categoryTag} · ${d.publishedTimeGmt7}] ${d.headline} -> ${d.causalReasonEn}")
                    }
                }
                goldMacroSnapshot.activeVolatilityAlert?.let { alert ->
                    val timing = if (alert.isPreRelease) "IN ${alert.minutesOffset} MIN" else "${alert.minutesOffset} MIN AGO"
                    appendLine("⚠️ HIGH-IMPACT NEWS ALERT ACTIVE: ${alert.event.title} ($timing · ${alert.event.timeGmt7}). Advise tighter risk or wait for post-news liquidity sweep before M5/M15 entry!")
                }
                val nextEvents = goldMacroSnapshot.upcomingRedFolderEvents.take(3)
                if (nextEvents.isNotEmpty()) {
                    appendLine("Upcoming Red-Folder USD Events (GMT+7):")
                    nextEvents.forEach { ev ->
                        appendLine("  - ${ev.title} @ ${ev.dateGmt7} ${ev.timeGmt7} (${ev.goldRuleEn})")
                    }
                }
                appendLine()
            }

            if (chartBitmap != null) {
                appendLine("Chart Screenshot: ATTACHED (Inspect visible candles, liquidity sweeps, OB, FVG, BOS/CHoCH, and exact price axis from image).")
            } else {
                appendLine("Chart Screenshot: None attached.")
            }

            if (customNotes.isNotBlank()) {
                appendLine("Trader Desk Note: $customNotes")
            }

            appendLine()
            appendLine("Keep the analysis concise, scannable, high-signal, and strictly end with the exact official Xaut Signal card including 📊Confidence, R:R, and 👤Analyst: Hyakki D4R4.")
        }
    }
}
