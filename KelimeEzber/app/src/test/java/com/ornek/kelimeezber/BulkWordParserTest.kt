package com.ornek.kelimeezber

import com.ornek.kelimeezber.domain.parser.BulkWordParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkWordParserTest {

    @Test
    fun `kuralli ve koseli parantezsiz satirlari dogru ayristirir`() {
        val rawInput = """
            [apple (epıl), elma]
            book (buk), kitap
            [computer (kompütır), bilgisayar, hesap makinesi]
        """.trimIndent()

        val result = BulkWordParser.parse(rawInput, existingEnglishWordsLower = emptySet())

        assertEquals(3, result.validItems.size)
        assertEquals(0, result.invalidItems.size)

        assertEquals("apple", result.validItems[0].english)
        assertEquals("epıl", result.validItems[0].pronunciation)
        assertEquals("elma", result.validItems[0].turkish)

        // Anlam içinde virgül geçse bile ilk virgülden sonrasını tam almalı
        assertEquals("bilgisayar, hesap makinesi", result.validItems[2].turkish)
    }

    @Test
    fun `hatali ve mukerrer satirlari nedenleriyle raporlar`() {
        val existing = setOf("apple")
        val rawInput = """
            [apple (epıl), elma]
            [banana epıl, muz]
            [car (kar) araba]
            [orange (orınc), ]
            [pear (peır), armut]
            [PEAR (peır), armut]
        """.trimIndent()

        val result = BulkWordParser.parse(rawInput, existingEnglishWordsLower = existing)

        // Sadece ilk "pear" geçerli olmalı
        assertEquals(1, result.validItems.size)
        assertEquals("pear", result.validItems.first().english)

        // 5 hatalı satır raporlanmalı (1 klasörde mevcut, 1 parantez yok, 1 virgül yok, 1 anlam boş, 1 metin içi mükerrer)
        assertEquals(5, result.invalidItems.size)
        assertTrue(result.invalidItems[0].reason.contains("klasörde zaten mevcut"))
        assertTrue(result.invalidItems[1].reason.contains("parantez"))
        assertTrue(result.invalidItems[2].reason.contains("virgül"))
        assertTrue(result.invalidItems[3].reason.contains("boş bırakılamaz"))
        assertTrue(result.invalidItems[4].reason.contains("birden fazla kez"))
    }

    @Test
    fun `120 satirlik toplu veriyi eksiksiz ayristirir`() {
        val lines = (1..120).joinToString("\n") { i ->
            "[word$i (okunus$i), anlam$i]"
        }

        val result = BulkWordParser.parse(lines, existingEnglishWordsLower = emptySet())

        assertEquals(120, result.validItems.size)
        assertEquals(0, result.invalidItems.size)
    }
}