package com.marketsayar.app.parser

import com.marketsayar.app.model.OcrLine
import com.marketsayar.app.model.ParsedTag
import java.util.Locale
import kotlin.math.abs

/**
 * Parses Turkish supermarket shelf price tags from ML Kit OCR lines.
 *
 * Handles:
 * - Turkish comma decimals (49,90 / 1.249,90) and dot decimals (49.90)
 * - Superscript / split kuruş layout (e.g., big "49" next to smaller ",90" or "90")
 * - Detecting weighed / per-kg items (manav, kasap, şarküteri: "TL/KG", "KİLO", "KG FİYATI")
 * - Filtering out unit-price footnotes ("Birim Fiyatı", "1 KG = ..."), dates, barcodes, and weights
 * - Extracting clean product names above the main price
 */
object PriceTagParser {

    private val trLocale = Locale("tr", "TR")

    // Matches dates like 12.11.2025, 01/05/26, 2025-11-12
    private val dateRegex = Regex("""\b(\d{1,2}[./-]\d{1,2}[./-]\d{2,4}|\d{4}[./-]\d{1,2}[./-]\d{1,2})\b""")

    // Matches barcodes or long product codes (6+ consecutive digits)
    private val barcodeRegex = Regex("""\b\d{6,}\b""")

    // Matches Turkish thousands + decimal (1.249,90) or standard decimal (49,90 or 49.90)
    private val decimalPriceRegex = Regex(
        """(?<![\d.,])(?:₺|TL|tl)?\s*(\d{1,3}(?:\.\d{3})+,\d{2}|\d{1,5}[.,]\d{2})\s*(?:₺|TL|tl|Ł|t\b)?(?![\d.,])"""
    )

    // Matches space-separated lira + kurus on same line: "49 90", "49 ,90", "49, 90"
    private val splitSameLinePriceRegex = Regex(
        """(?<![\d.,])(?:₺|TL|tl)?\s*(\d{1,4})\s*[.,]?\s*(\d{2})\s*(?:₺|TL|tl|Ł)?(?![\d.,])"""
    )

    // Matches whole lira with explicit currency marker: "150 TL", "₺ 75", "120₺"
    private val currencyWholePriceRegex = Regex(
        """(?<![\d.,])(?:(?:₺|TL|tl)\s*(\d{1,5})|(\d{1,5})\s*(?:₺|TL|tl))(?![\d.,])"""
    )

    // Matches standalone integer (for pairing with adjacent superscript kurus or very large whole price)
    private val standaloneIntRegex = Regex("""^\s*(?:₺|TL|tl)?\s*(\d{1,4})\s*$""")

    // Matches standalone kurus like ",90", ".95", "90", "90 TL", "95₺", ",90 TL/KG"
    private val standaloneKurusRegex = Regex("""^\s*[.,]?\s*(\d{2})\s*(?:₺|TL|tl|Ł|t)?(?:\s*/\s*kg|\s*kg)?\s*$""", RegexOption.IGNORE_CASE)

    // Explicit unit-price footnotes on packaged products (always penalized)
    private val explicitUnitFootnoteKeywords = listOf(
        "birim", "100 g", "100g", "100 gr", "100gr", "100 ml", "100ml",
        "1 kg =", "1kg =", "1 lt =", "1lt =", "adet fiyat", "/gr", "/ml", "/lt", "/ad"
    )

    // Per-kg indicators when attached to the main price or standing as a kg-price label
    private val perKgPriceRegex = Regex(
        """(?:/\s*kg\b|\btl\s*/\s*kg\b|₺\s*/\s*kg\b|\bkg\s*fiyat|\bkilo\s*fiyat|\bkilogram\b|\bkilo\b|\bkg\s*$)""",
        RegexOption.IGNORE_CASE
    )

    // Standalone KG / KİLO / TL/KG marker line near a main price (NOT a packaged weight like "5 KG UN")
    private val standaloneKgLabelRegex = Regex(
        """^\s*(?:₺|tl)?\s*/?\s*(?:1\s*)?(?:kg|kilo|kilogram)(?:\s*fiyat[ıi]?)?\s*$""",
        RegexOption.IGNORE_CASE
    )

    // Packaged multi-kg weight inside a product name (e.g. "5 KG", "2,5 KG") -> NOT a weighed produce tag
    private val packagedMultiKgRegex = Regex("""\b(?:[2-9]|\d{2,}|0[.,]\d+)\s*kg\b""", RegexOption.IGNORE_CASE)

    // Boilerplate lines to exclude when extracting product name
    private val boilerplateKeywords = listOf(
        "birim fiyat", "birim fiyati", "birim fiyatı",
        "fiyat değişik", "fiyat degisik", "değişiklik tarih", "degisiklik tarih",
        "yerli üretim", "yerli uretim", "menşei", "mensei", "menşe",
        "türkiye", "turkiye", "kdv dahil", "kdv", "barkod", "ürün kodu", "urun kodu",
        "eski fiyat", "yeni fiyat", "indirim", "kampanya", "stok",
        "money", "migros", "carrefour", "a101", "bim", "şok", "sok", "tarım kredi",
        "fiyatı", "fiyati", "tarihi", "tarih:", "kg fiyat", "kilo fiyat"
    )

    private val weightTokenRegex = Regex("""\b\d+\s*(?:kg|gr|g|lt|l|ml|cl|adet|ad|li|lı|lu|lü)\b""", RegexOption.IGNORE_CASE)

    private data class PriceCandidate(
        val price: Double,
        val score: Float,
        val primaryLineIndex: Int,
        val secondaryLineIndex: Int? = null,
        val lineHasPerKg: Boolean = false
    )

    fun parse(lines: List<OcrLine>): ParsedTag? {
        if (lines.isEmpty()) return null

        val sortedHeights = lines.map { it.height }.sorted()
        val medianHeight = sortedHeights[sortedHeights.size / 2].coerceAtLeast(1).toFloat()

        val candidates = mutableListOf<PriceCandidate>()

        lines.forEachIndexed { index, line ->
            val raw = line.text.trim()
            if (raw.isEmpty()) return@forEachIndexed
            if (barcodeRegex.containsMatchIn(raw)) return@forEachIndexed

            val lower = raw.lowercase(trLocale)
            val isExplicitUnitFootnote = explicitUnitFootnoteKeywords.any { lower.contains(it) }
            val hasPerKg = !isExplicitUnitFootnote && perKgPriceRegex.containsMatchIn(lower)
            val hasCurrency = raw.contains("₺") || Regex("""\bTL\b""", RegexOption.IGNORE_CASE).containsMatchIn(raw)
            val hasPercent = raw.contains("%")

            // Remove dates so we don't parse "12.11" from "12.11.2025" as 12.11 TL
            val cleaned = dateRegex.replace(raw, " ")

            // 1. Standard decimal prices (49,90 / 1.249,90 / 49.90 / 49,90 TL/KG)
            var matchedDecimal = false
            decimalPriceRegex.findAll(cleaned).forEach { match ->
                val numStr = match.groupValues[1]
                val price = parseTurkishNumber(numStr)
                if (price != null && isValidPrice(price)) {
                    matchedDecimal = true
                    var score = (line.height / medianHeight) * 50f + 40f
                    if (hasCurrency) score += 25f
                    if (isExplicitUnitFootnote) score -= 85f
                    if (hasPercent) score -= 40f
                    candidates.add(
                        PriceCandidate(
                            price = price,
                            score = score,
                            primaryLineIndex = index,
                            lineHasPerKg = hasPerKg
                        )
                    )
                }
            }

            // 2. Same-line split lira + kurus ("49 90" or "49 ,90")
            if (!matchedDecimal && !weightTokenRegex.containsMatchIn(cleaned)) {
                splitSameLinePriceRegex.find(cleaned)?.let { match ->
                    val lira = match.groupValues[1].toIntOrNull()
                    val kurus = match.groupValues[2].toIntOrNull()
                    if (lira != null && kurus != null) {
                        val price = lira + kurus / 100.0
                        if (isValidPrice(price)) {
                            var score = (line.height / medianHeight) * 45f + 22f
                            if (hasCurrency) score += 25f
                            if (isExplicitUnitFootnote) score -= 85f
                            if (hasPercent) score -= 40f
                            if (hasCurrency || line.height >= medianHeight * 1.15f) {
                                candidates.add(
                                    PriceCandidate(
                                        price = price,
                                        score = score,
                                        primaryLineIndex = index,
                                        lineHasPerKg = hasPerKg
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 3. Whole lira with currency ("150 TL", "₺ 75", "80 TL/KG")
            if (!matchedDecimal) {
                currencyWholePriceRegex.findAll(cleaned).forEach { match ->
                    val numStr = match.groupValues[1].ifEmpty { match.groupValues[2] }
                    val price = numStr.toDoubleOrNull()
                    if (price != null && isValidPrice(price)) {
                        var score = (line.height / medianHeight) * 45f + 20f
                        if (isExplicitUnitFootnote) score -= 85f
                        if (hasPercent) score -= 40f
                        candidates.add(
                            PriceCandidate(
                                price = price,
                                score = score,
                                primaryLineIndex = index,
                                lineHasPerKg = hasPerKg
                            )
                        )
                    }
                }
            }

            // 4. Two-box superscript kurus: big "49" paired with right-adjacent smaller ",90" / "90"
            if (!matchedDecimal && !isExplicitUnitFootnote) {
                standaloneIntRegex.find(cleaned)?.let { intMatch ->
                    val lira = intMatch.groupValues[1].toIntOrNull()
                    if (lira != null && lira in 1..25000) {
                        val pairIndex = findAdjacentKurusLine(lines, index, line)
                        if (pairIndex != null) {
                            val pairText = lines[pairIndex].text.trim()
                            val kurusMatch = standaloneKurusRegex.find(pairText)
                            val kurus = kurusMatch?.groupValues?.get(1)?.toIntOrNull()
                            if (kurus != null) {
                                val price = lira + kurus / 100.0
                                if (isValidPrice(price)) {
                                    var score = (line.height / medianHeight) * 55f + 42f
                                    if (hasCurrency || pairText.contains("₺") || pairText.contains("TL", ignoreCase = true)) {
                                        score += 20f
                                    }
                                    val pairHasPerKg = perKgPriceRegex.containsMatchIn(pairText.lowercase(trLocale))
                                    candidates.add(
                                        PriceCandidate(
                                            price = price,
                                            score = score,
                                            primaryLineIndex = index,
                                            secondaryLineIndex = pairIndex,
                                            lineHasPerKg = hasPerKg || pairHasPerKg
                                        )
                                    )
                                }
                            }
                        } else if (line.height >= medianHeight * 1.6f) {
                            val price = lira.toDouble()
                            if (isValidPrice(price)) {
                                val score = (line.height / medianHeight) * 35f
                                candidates.add(
                                    PriceCandidate(
                                        price = price,
                                        score = score,
                                        primaryLineIndex = index,
                                        lineHasPerKg = hasPerKg
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        val best = candidates
            .filter { it.score > 15f }
            .maxByOrNull { it.score }
            ?: return null

        val excludedIndices = buildSet {
            add(best.primaryLineIndex)
            best.secondaryLineIndex?.let { add(it) }
        }

        val priceTop = lines[best.primaryLineIndex].top
        val productName = extractProductName(lines, excludedIndices, priceTop)
        val isPerKg = detectPerKgTag(lines, best, productName)

        return ParsedTag(
            productName = productName,
            price = Math.round(best.price * 100.0) / 100.0,
            isPerKg = isPerKg
        )
    }

    private fun detectPerKgTag(
        lines: List<OcrLine>,
        best: PriceCandidate,
        productName: String?
    ): Boolean {
        if (best.lineHasPerKg) return true

        // If product name explicitly indicates a packaged multi-kg item (e.g. "Söke Un 5 Kg"), it's sold by package
        if (productName != null && packagedMultiKgRegex.containsMatchIn(productName.lowercase(trLocale))) {
            return false
        }

        // Check if any other non-footnote line is a standalone KG / KİLO / KG FİYATI label
        return lines.any { line ->
            val lower = line.text.trim().lowercase(trLocale)
            if (explicitUnitFootnoteKeywords.any { lower.contains(it) }) {
                false
            } else {
                standaloneKgLabelRegex.matches(lower)
            }
        }
    }

    private fun findAdjacentKurusLine(lines: List<OcrLine>, sourceIndex: Int, source: OcrLine): Int? {
        var bestIdx: Int? = null
        var bestDist = Float.MAX_VALUE

        lines.forEachIndexed { idx, other ->
            if (idx == sourceIndex) return@forEachIndexed
            if (!standaloneKurusRegex.matches(other.text.trim())) return@forEachIndexed

            val horizontalGap = other.left - source.right
            val withinHorizontal = horizontalGap >= -source.height * 0.25f && horizontalGap <= source.height * 1.25f
            val withinVertical = other.top >= source.top - source.height * 0.35f &&
                other.bottom <= source.bottom + source.height * 0.35f

            if (withinHorizontal && withinVertical) {
                val dist = abs(horizontalGap.toFloat())
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = idx
                }
            }
        }
        return bestIdx
    }

    private fun extractProductName(
        lines: List<OcrLine>,
        excludedIndices: Set<Int>,
        priceTop: Int
    ): String? {
        data class NameLine(val text: String, val top: Int, val score: Float)

        val nameCandidates = mutableListOf<NameLine>()

        lines.forEachIndexed { index, line ->
            if (index in excludedIndices) return@forEachIndexed
            val raw = line.text.trim()
            if (raw.length < 2) return@forEachIndexed

            val lower = raw.lowercase(trLocale)
            if (standaloneKgLabelRegex.matches(lower)) return@forEachIndexed
            if (boilerplateKeywords.any { lower.contains(it) }) return@forEachIndexed
            if (explicitUnitFootnoteKeywords.any { lower.contains(it) } && decimalPriceRegex.containsMatchIn(raw)) return@forEachIndexed
            if (dateRegex.containsMatchIn(raw)) return@forEachIndexed
            if (barcodeRegex.containsMatchIn(raw)) return@forEachIndexed

            // Remove embedded prices or currency markers if OCR merged name + price
            var cleaned = decimalPriceRegex.replace(raw, " ")
            cleaned = currencyWholePriceRegex.replace(cleaned, " ")
            cleaned = cleaned.replace("₺", " ").replace(Regex("""\s+"""), " ").trim()
            cleaned = cleaned.trim('-', ':', '/', '|', '*', '.', ',')

            val letterCount = cleaned.count { it.isLetter() }
            if (letterCount < 2) return@forEachIndexed

            // Reject if mostly digits/symbols
            if (letterCount.toFloat() / cleaned.length < 0.45f) return@forEachIndexed

            var score = line.height.toFloat()
            // Strongly prefer lines above the main price (standard shelf-tag layout)
            if (line.bottom <= priceTop + 20) {
                score += 60f
            }
            score += (letterCount.coerceAtMost(24) * 1.2f)

            nameCandidates.add(NameLine(cleaned, line.top, score))
        }

        if (nameCandidates.isEmpty()) return null

        val topLines = nameCandidates
            .sortedByDescending { it.score }
            .take(2)
            .sortedBy { it.top }

        val combined = topLines.joinToString(" ") { it.text }
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(48)

        return if (combined.length >= 2) toTurkishTitleCase(combined) else null
    }

    fun parseTurkishNumber(raw: String): Double? {
        val trimmed = raw.trim()
        val normalized = when {
            trimmed.contains(".") && trimmed.contains(",") -> {
                if (trimmed.lastIndexOf(',') > trimmed.lastIndexOf('.')) {
                    trimmed.replace(".", "").replace(",", ".")
                } else {
                    trimmed.replace(",", "")
                }
            }
            trimmed.contains(",") -> trimmed.replace(",", ".")
            else -> trimmed
        }
        return normalized.toDoubleOrNull()
    }

    private fun isValidPrice(price: Double): Boolean = price in 0.25..50000.0

    private fun toTurkishTitleCase(input: String): String {
        return input.split(" ").joinToString(" ") { word ->
            if (word.isEmpty()) {
                word
            } else if (word.any { it.isDigit() } && word.length <= 5) {
                word.lowercase(trLocale)
            } else {
                val lower = word.lowercase(trLocale)
                lower.replaceFirstChar { ch -> ch.titlecase(trLocale) }
            }
        }
    }
}
