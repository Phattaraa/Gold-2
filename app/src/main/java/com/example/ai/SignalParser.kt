package com.example.ai

import com.example.model.FourPhaseChecklist
import com.example.model.ParsedSignalCard
import com.example.model.SignalDirection

object SignalParser {

    private val confidenceRegex = Regex("(\\d{1,3})\\s*%")
    private val rrRegex = Regex("R:R\\s*([0-9]+:[0-9]+(?:\\.[0-9]+)?)", RegexOption.IGNORE_CASE)
    private val rrRatioNumberRegex = Regex("([0-9]+(?:\\.[0-9]+)?)\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)")
    private val botHandleRegex = Regex("@?Ai_Xauusdtbot", RegexOption.IGNORE_CASE)
    private val numberTokenRegex = Regex("(?<![A-Za-z0-9])\\$?([0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]+)?|[0-9]+(?:\\.[0-9]+)?)")
    private val parenSegmentRegex = Regex("\\([^)]*\\)")

    fun parse(
        rawOutput: String,
        isMarketClosed: Boolean = false,
        reopenLabelEn: String? = null
    ): Pair<ParsedSignalCard?, String> {
        if (rawOutput.isBlank()) return null to ""
        val sanitizedRaw = botHandleRegex.replace(rawOutput, "Hyakki D4R4")

        val lines = sanitizedRaw.lines()
        val headerIndex = lines.indexOfLast { line ->
            val trimmed = cleanMarkdownLine(line)
            trimmed.contains("NEW XAUT SIGNAL", ignoreCase = true) ||
                trimmed.contains("XAUT SIGNAL STANDBY", ignoreCase = true) ||
                (trimmed.contains("STANDBY", ignoreCase = true) && trimmed.contains("LIQUIDITY SWEEP", ignoreCase = true)) ||
                (trimmed.startsWith("🟢") && trimmed.contains("SIGNAL", ignoreCase = true)) ||
                (trimmed.startsWith("🔴") && trimmed.contains("SIGNAL", ignoreCase = true)) ||
                (trimmed.startsWith("🟡") && (trimmed.contains("SIGNAL", ignoreCase = true) || trimmed.contains("STANDBY", ignoreCase = true)))
        }

        if (headerIndex == -1) {
            return null to rawOutput.trim()
        }

        val cardLines = mutableListOf<String>()
        val usedIndices = mutableSetOf<Int>()
        cardLines.add(cleanMarkdownLine(lines[headerIndex]))
        usedIndices.add(headerIndex)

        var cursor = headerIndex + 1
        while (cursor < lines.size && cardLines.size < 18) {
            val rawLine = lines[cursor].trim()
            if (rawLine.isEmpty()) {
                val nextNonEmpty = (cursor + 1 until lines.size).firstOrNull { lines[it].isNotBlank() }
                if (nextNonEmpty != null && isSignalFieldLine(lines[nextNonEmpty])) {
                    cursor++
                    continue
                } else {
                    break
                }
            }
            if (isSignalFieldLine(rawLine)) {
                cardLines.add(cleanMarkdownLine(rawLine))
                usedIndices.add(cursor)
                cursor++
            } else {
                break
            }
        }

        val headerLine = cardLines.firstOrNull().orEmpty()
        val joinedCard = cardLines.joinToString("\n")
        val direction = detectDirection(headerLine, joinedCard)

        val actionLine = cardLines.firstOrNull {
            it != headerLine && (
                it.startsWith("⤴") ||
                    it.startsWith("⤵") ||
                    it.startsWith("BUY", ignoreCase = true) ||
                    it.startsWith("SELL", ignoreCase = true) ||
                    it.contains("Trigger", ignoreCase = true) ||
                    it.contains("Wait", ignoreCase = true) ||
                    it.contains("រង់ចាំ")
                )
        }.orEmpty()

        val stopLossLine = cardLines.firstOrNull {
            it.contains("Stop Loss", ignoreCase = true) ||
                it.startsWith("🛑") ||
                it.startsWith("SL", ignoreCase = true)
        }.orEmpty()

        val tp1Line = cardLines.firstOrNull {
            it.contains("TP1", ignoreCase = true)
        }.orEmpty()

        val tp2Line = cardLines.firstOrNull {
            it.contains("TP2", ignoreCase = true)
        }.orEmpty()

        val confidenceMatch = confidenceRegex.find(joinedCard)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(1, 100)
        val rrMatch = rrRegex.find(joinedCard)?.groupValues?.getOrNull(1)

        val parsedFourPhase = parseFourPhaseChecklist(cardLines)

        val strategyLine = cardLines.firstOrNull {
            it.startsWith("🏷") || it.startsWith("Strategies:", ignoreCase = true)
        }
        val parsedStrategyTags = strategyLine
            ?.substringAfter(":", "")
            ?.split("+", "|", ",", "·")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() && it.length <= 40 }
            ?.distinct()
            ?.take(5)
            ?: emptyList()

        val riskWarningLine = cardLines.firstOrNull {
            it.startsWith("⚠") || it.startsWith("Risk Warning:", ignoreCase = true)
        }
        val parsedRiskWarning = riskWarningLine
            ?.substringAfter(":", "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        val primarySet = setOf(headerLine, actionLine, stopLossLine, tp1Line, tp2Line)
        val extraLines = cardLines.filter { line ->
            line !in primarySet &&
                line != strategyLine &&
                line != riskWarningLine &&
                !line.startsWith("📡") &&
                !line.startsWith("Regime:", ignoreCase = true) &&
                !line.contains("Analyst:", ignoreCase = true) &&
                !line.contains("Confidence:", ignoreCase = true) &&
                !isFourPhaseChecklistLine(line) &&
                line.isNotBlank()
        }

        val cleanCardLinesForCopy = cardLines.filterNot {
            isFourPhaseChecklistLine(it) ||
                it == strategyLine ||
                it == riskWarningLine ||
                it.startsWith("📡") ||
                it.startsWith("Regime:", ignoreCase = true)
        }
        val formattedSignalText = buildString {
            if (isMarketClosed) {
                appendLine("⚠️ MARKET CLOSED — PRE-OPEN SETUP ONLY")
                val reopenSuffix = reopenLabelEn?.let { " · Opens $it" }.orEmpty()
                appendLine("🕒 ផ្សារបិទ — ផែនការត្រៀមមុនបើកផ្សារ$reopenSuffix")
                appendLine()
            }
            append(cleanCardLinesForCopy.joinToString("\n"))
            if (!joinedCard.contains("Hyakki D4R4", ignoreCase = true)) {
                append("\n👤Analyst: Hyakki D4R4")
            }
        }

        val remainingBody = lines.mapIndexedNotNull { idx, line ->
            if (idx in usedIndices) null else line
        }.joinToString("\n").trim()

        val parsedEntry = extractPrice(actionLine)
        val parsedSl = extractPrice(stopLossLine)
        val parsedTp1 = extractPrice(tp1Line)
        val parsedTp2 = extractPrice(tp2Line)

        val parsedCard = ParsedSignalCard(
            direction = direction,
            headerLine = headerLine,
            actionLine = actionLine,
            stopLossLine = stopLossLine,
            tp1Line = tp1Line,
            tp2Line = tp2Line,
            confidencePercent = confidenceMatch,
            riskRewardRatio = rrMatch,
            extraLines = extraLines,
            copyableSignalText = formattedSignalText,
            isPreOpenMarketClosed = isMarketClosed,
            marketClosedReopenLabel = reopenLabelEn,
            entryPrice = parsedEntry,
            stopLossPrice = parsedSl,
            tp1Price = parsedTp1,
            tp2Price = parsedTp2,
            fourPhaseChecklist = parsedFourPhase,
            strategyConfluenceTags = parsedStrategyTags,
            primaryRiskWarningEn = parsedRiskWarning
        )

        return parsedCard to remainingBody
    }

    private fun isFourPhaseChecklistLine(line: String): Boolean {
        val t = line.trim()
        return t.contains("[1]") || t.contains("[2]") || t.contains("[3]") || t.contains("[4]") ||
            t.startsWith("🔎") || t.contains("4-Phase", ignoreCase = true)
    }

    private fun parseFourPhaseChecklist(cardLines: List<String>): FourPhaseChecklist? {
        var p1: Boolean? = null
        var p2: Boolean? = null
        var p3: Boolean? = null
        var p4: Boolean? = null

        fun isPass(line: String): Boolean {
            val upper = line.uppercase()
            if (line.contains("❌") || upper.contains("FAIL") || upper.contains("[X]")) return false
            return line.contains("✅") || line.contains("✓") || upper.contains("PASS") || upper.contains("CONFIRMED")
        }

        cardLines.forEach { line ->
            when {
                line.contains("[1]") || line.contains("Liquidity Sweep", ignoreCase = true) -> {
                    if (isFourPhaseChecklistLine(line)) p1 = isPass(line)
                }
                line.contains("[2]") || line.contains("RSI Divergence", ignoreCase = true) -> {
                    if (isFourPhaseChecklistLine(line)) p2 = isPass(line)
                }
                line.contains("[3]") || line.contains("Full-Body Displacement", ignoreCase = true) -> {
                    if (isFourPhaseChecklistLine(line)) p3 = isPass(line)
                }
                line.contains("[4]") || line.contains("FVG Entry", ignoreCase = true) -> {
                    if (isFourPhaseChecklistLine(line)) p4 = isPass(line)
                }
            }
        }

        if (p1 == null && p2 == null && p3 == null && p4 == null) return null
        return FourPhaseChecklist(
            liquiditySweep = p1 == true,
            momentumRsiDivergence = p2 == true,
            fullBodyDisplacement = p3 == true,
            fvgEntryZone = p4 == true
        )
    }

    /**
     * Extracts the primary execution price from a signal line (e.g.
     * "⤴ BUY LIMIT @ $2,652.40 – 2,654.20" -> 2653.30, or "🛑 Stop Loss: 2646.50 (-6.0 pts)" -> 2646.50).
     */
    fun extractPrice(line: String): Double? {
        if (line.isBlank()) return null
        // Strip parenthetical annotations like (-6.5 pts), (1:1.5), (M15) and label prefixes like TP1/TP2
        val withoutParens = parenSegmentRegex.replace(line, " ")
        val cleaned = withoutParens
            .replace(Regex("\\bTP[12]\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\b(?:M1|M5|M15|H1|H4|D1)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\d+\\s*%"), " ")
            .replace(Regex("R:R\\s*[0-9.]+:[0-9.]+", RegexOption.IGNORE_CASE), " ")

        val candidates = numberTokenRegex.findAll(cleaned)
            .mapNotNull { match ->
                match.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
            }
            .filter { it > 0.0 }
            .toList()

        if (candidates.isEmpty()) return null
        // If an entry zone range is provided (two close numbers within 5% of each other), use their midpoint
        if (candidates.size >= 2) {
            val first = candidates[0]
            val second = candidates[1]
            val relDiff = kotlin.math.abs(first - second) / kotlin.math.max(first, second)
            if (relDiff in 0.00001..0.05) {
                return (first + second) / 2.0
            }
        }
        return candidates.first()
    }

    /**
     * Parses a Risk:Reward string such as "1:2.5" into its reward multiple (2.5).
     */
    fun parseRewardMultiple(rrText: String?): Double? {
        if (rrText.isNullOrBlank()) return null
        val match = rrRatioNumberRegex.find(rrText) ?: return null
        val left = match.groupValues.getOrNull(1)?.toDoubleOrNull() ?: return null
        val right = match.groupValues.getOrNull(2)?.toDoubleOrNull() ?: return null
        if (left <= 0.0 || right <= 0.0) return null
        return (right / left).coerceIn(0.25, 15.0)
    }

    /**
     * Computes realized R-multiple for a logged history entry based on its outcome and actual
     * Entry / SL / TP1 / TP2 levels (falling back to the card's R:R or institutional 1.5R/3.0R).
     */
    fun computeRealizedR(entry: com.example.model.SignalHistoryEntry): Double {
        return when (entry.outcome) {
            com.example.model.SignalOutcome.PENDING -> 0.0
            com.example.model.SignalOutcome.BREAKEVEN -> 0.0
            com.example.model.SignalOutcome.SL_HIT -> -1.0
            com.example.model.SignalOutcome.TP1_HIT -> {
                val entryP = extractPrice(entry.actionLine)
                val slP = extractPrice(entry.stopLossLine)
                val tp1P = extractPrice(entry.tp1Line)
                if (entryP != null && slP != null && tp1P != null) {
                    val risk = kotlin.math.abs(entryP - slP)
                    if (risk > 0.0) {
                        return (kotlin.math.abs(tp1P - entryP) / risk).coerceIn(0.5, 10.0)
                    }
                }
                val parsedRr = parseRewardMultiple(entry.riskRewardRatio)
                if (parsedRr != null) {
                    if (parsedRr >= 2.4) (parsedRr * 0.5).coerceAtLeast(1.0) else parsedRr
                } else {
                    1.5
                }
            }
            com.example.model.SignalOutcome.TP2_HIT -> {
                val entryP = extractPrice(entry.actionLine)
                val slP = extractPrice(entry.stopLossLine)
                val tp2P = extractPrice(entry.tp2Line)
                if (entryP != null && slP != null && tp2P != null) {
                    val risk = kotlin.math.abs(entryP - slP)
                    if (risk > 0.0) {
                        return (kotlin.math.abs(tp2P - entryP) / risk).coerceIn(1.0, 15.0)
                    }
                }
                val parsedRr = parseRewardMultiple(entry.riskRewardRatio)
                parsedRr?.coerceAtLeast(1.8) ?: 3.0
            }
        }
    }

    private fun isSignalFieldLine(line: String): Boolean {
        val cleaned = cleanMarkdownLine(line)
        return cleaned.startsWith("⤴") ||
            cleaned.startsWith("⤵") ||
            cleaned.startsWith("🛑") ||
            cleaned.startsWith("🎯") ||
            cleaned.startsWith("⏸") ||
            cleaned.startsWith("📊") ||
            cleaned.startsWith("👤") ||
            cleaned.startsWith("🔑") ||
            cleaned.startsWith("🔺") ||
            cleaned.startsWith("🔻") ||
            cleaned.startsWith("⚡") ||
            cleaned.startsWith("✅") ||
            cleaned.startsWith("❌") ||
            cleaned.startsWith("🔎") ||
            cleaned.startsWith("🛡️") ||
            cleaned.startsWith("📡") ||
            cleaned.startsWith("🏷") ||
            cleaned.startsWith("⚠") ||
            cleaned.startsWith("[1]") ||
            cleaned.startsWith("[2]") ||
            cleaned.startsWith("[3]") ||
            cleaned.startsWith("[4]") ||
            cleaned.startsWith("BUY", ignoreCase = true) ||
            cleaned.startsWith("SELL", ignoreCase = true) ||
            cleaned.startsWith("Entry", ignoreCase = true) ||
            cleaned.startsWith("Stop Loss", ignoreCase = true) ||
            cleaned.startsWith("SL", ignoreCase = true) ||
            cleaned.startsWith("TP1", ignoreCase = true) ||
            cleaned.startsWith("TP2", ignoreCase = true) ||
            cleaned.startsWith("Confidence", ignoreCase = true) ||
            cleaned.startsWith("Regime", ignoreCase = true) ||
            cleaned.startsWith("Strategies", ignoreCase = true) ||
            cleaned.startsWith("Risk Warning", ignoreCase = true) ||
            cleaned.startsWith("Analyst", ignoreCase = true) ||
            cleaned.startsWith("Key Resistance", ignoreCase = true) ||
            cleaned.startsWith("Key Support", ignoreCase = true) ||
            cleaned.startsWith("Trigger", ignoreCase = true) ||
            cleaned.startsWith("Condition", ignoreCase = true)
    }

    private fun cleanMarkdownLine(line: String): String =
        line.trim()
            .removePrefix("```")
            .removeSuffix("```")
            .replace("**", "")
            .trim()

    private fun detectDirection(header: String, block: String): SignalDirection {
        val upperHeader = header.uppercase()
        val upperBlock = block.uppercase()
        return when {
            upperHeader.contains("STANDBY") || upperHeader.contains("WAIT") ||
                header.contains("🟡") || header.contains("⏸") ->
                SignalDirection.STANDBY
            header.contains("🔴") || header.contains("📉") ||
                (upperBlock.contains("⤵") && !upperBlock.contains("⤴")) ||
                (upperBlock.contains("SELL") && !upperBlock.contains("BUY")) ->
                SignalDirection.SELL
            header.contains("🟢") ||
                (upperBlock.contains("⤴") && !upperBlock.contains("⤵")) ||
                (upperBlock.contains("BUY") && !upperBlock.contains("SELL")) ->
                SignalDirection.BUY
            else -> SignalDirection.STANDBY
        }
    }
}
