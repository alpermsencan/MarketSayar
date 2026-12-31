package com.marketsayar.app.parser

import com.marketsayar.app.model.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceTagParserTest {

    @Test
    fun parsesStandardTurkishShelfTagIgnoringUnitPriceAndDate() {
        val lines = listOf(
            OcrLine("SÜTAŞ TAM YAĞLI SÜT 1 LT", 20, 20, 400, 60),
            OcrLine("YERLİ ÜRETİM", 20, 70, 180, 92),
            OcrLine("44,90 ₺", 120, 110, 360, 210),
            OcrLine("Birim Fiyatı: 44,90 TL/LT", 20, 225, 320, 250),
            OcrLine("Fiyat Değişiklik Tarihi: 12.11.2025", 20, 260, 360, 282),
            OcrLine("8690504012345", 20, 290, 220, 310)
        )

        val result = PriceTagParser.parse(lines)
        assertNotNull(result)
        assertEquals(44.90, result!!.price, 0.001)
        assertFalse(result.isPerKg)
        assertTrue(result.productName!!.contains("Sütaş", ignoreCase = true))
        assertTrue(result.productName!!.contains("Süt", ignoreCase = true))
    }

    @Test
    fun parsesSplitSuperscriptKurusTag() {
        val lines = listOf(
            OcrLine("ÜLKER ÇİKOLATALI GOFRET 5'Lİ", 20, 15, 420, 55),
            OcrLine("129", 100, 90, 260, 195),
            OcrLine(",95 TL", 265, 95, 350, 145),
            OcrLine("1 KG = 649,75 TL", 20, 220, 260, 244)
        )

        val result = PriceTagParser.parse(lines)
        assertNotNull(result)
        assertEquals(129.95, result!!.price, 0.001)
        assertFalse(result.isPerKg)
        assertTrue(result.productName!!.contains("Ülker", ignoreCase = true))
    }

    @Test
    fun parsesThousandsSeparatorPrice() {
        val lines = listOf(
            OcrLine("KOMİLİ RİVİERA ZEYTİNYAĞI 5 LT", 10, 10, 460, 55),
            OcrLine("1.249,90 TL", 80, 90, 380, 185),
            OcrLine("Birim Fiyat: 249,98 TL/LT", 10, 200, 300, 225)
        )

        val result = PriceTagParser.parse(lines)
        assertNotNull(result)
        assertEquals(1249.90, result!!.price, 0.001)
        assertFalse(result.isPerKg)
        assertTrue(result.productName!!.contains("Zeytinyağı", ignoreCase = true))
    }

    @Test
    fun detectsPerKgProduceTagWithTlPerKg() {
        val lines = listOf(
            OcrLine("SALKIM DOMATES", 20, 15, 360, 58),
            OcrLine("49,90 TL/KG", 80, 90, 380, 185)
        )

        val result = PriceTagParser.parse(lines)
        assertNotNull(result)
        assertEquals(49.90, result!!.price, 0.001)
        assertTrue(result.isPerKg)
        assertTrue(result.productName!!.contains("Domates", ignoreCase = true))
    }

    @Test
    fun detectsPerKgTagWithStandaloneKiloLabel() {
        val lines = listOf(
            OcrLine("DANA KIYMA", 20, 15, 320, 55),
            OcrLine("KİLO FİYATI", 20, 62, 180, 88),
            OcrLine("549", 90, 95, 250, 195),
            OcrLine(",90 ₺", 255, 100, 340, 148)
        )

        val result = PriceTagParser.parse(lines)
        assertNotNull(result)
        assertEquals(549.90, result!!.price, 0.001)
        assertTrue(result.isPerKg)
        assertTrue(result.productName!!.contains("Dana", ignoreCase = true))
    }

    @Test
    fun packagedMultiKgProductIsNotTreatedAsPerKg() {
        val lines = listOf(
            OcrLine("SÖKE UN 5 KG", 20, 15, 340, 58),
            OcrLine("119,90 TL", 90, 95, 340, 190),
            OcrLine("Birim Fiyatı: 23,98 TL/KG", 20, 210, 300, 234)
        )

        val result = PriceTagParser.parse(lines)
        assertNotNull(result)
        assertEquals(119.90, result!!.price, 0.001)
        assertFalse(result.isPerKg)
    }

    @Test
    fun stabilizerConfirmsAfterTwoMatchingFramesAndBlocksDuplicate() {
        val stabilizer = ScanStabilizer(requiredMatches = 2, cooldownMs = 1500L, clearResetMs = 500L)
        val tag = com.marketsayar.app.model.ParsedTag("Sütaş Süt", 44.90)

        val r1 = stabilizer.onFrame(tag, 1000L)
        assertTrue(r1 is ScanStabilizer.Result.Reading)

        val r2 = stabilizer.onFrame(tag, 1200L)
        assertTrue(r2 is ScanStabilizer.Result.Confirmed)
        assertEquals(44.90, (r2 as ScanStabilizer.Result.Confirmed).tag.price, 0.001)

        val r3 = stabilizer.onFrame(tag, 1400L)
        assertTrue(r3 is ScanStabilizer.Result.Cooldown)

        stabilizer.onFrame(null, 1600L)
        stabilizer.onFrame(null, 2200L)

        val tag2 = com.marketsayar.app.model.ParsedTag("Domates", 49.90, isPerKg = true)
        assertTrue(stabilizer.onFrame(tag2, 2300L) is ScanStabilizer.Result.Reading)
        val confirmed2 = stabilizer.onFrame(tag2, 2450L)
        assertTrue(confirmed2 is ScanStabilizer.Result.Confirmed)
        assertEquals(49.90, (confirmed2 as ScanStabilizer.Result.Confirmed).tag.price, 0.001)
        assertTrue(confirmed2.tag.isPerKg)
    }
}
