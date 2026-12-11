package com.ornek.kelimeezber.domain.parser

/**
 * Başarıyla ayrıştırılmış bir kelime satırı.
 */
data class ParsedWordItem(
    val lineNumber: Int,
    val english: String,
    val pronunciation: String,
    val turkish: String
)

/**
 * Biçime uymayan veya tekrar eden hatalı satır modeli.
 * Kullanıcı arayüzünde düzenlenip onaylanabilir.
 */
data class InvalidLineItem(
    val lineNumber: Int,
    val rawText: String,
    val reason: String,
    val suggestedEnglish: String = "",
    val suggestedPronunciation: String = "",
    val suggestedTurkish: String = ""
)

/**
 * Toplu ayrıştırma sonucu.
 */
data class BulkParseResult(
    val validItems: List<ParsedWordItem>,
    val invalidItems: List<InvalidLineItem>
)

object BulkWordParser {

    /**
     * Kabul edilen ana biçim: [İngilizceKelime (okunuş), TürkçeAnlam]
     * Köşeli parantezler opsiyonel ve boşluklar esnek olacak şekilde ayrıştırılır.
     * Örnek: [apple (epıl), elma] veya apple (epıl), elma
     */
    private val FLEXIBLE_PATTERN = Regex(
        pattern = """^\s*\[?\s*([^(\],]+?)\s*\(\s*([^)]+?)\s*\)\s*[,;-]\s*(.+?)\s*\]?\s*$"""
    )

    /**
     * Okunuş parantezi unutulmuş ancak virgülle ayrılmış satırları yakalamak için yardımcı desen.
     */
    private val NO_PRONUNCIATION_PATTERN = Regex(
        pattern = """^\s*\[?\s*([^(\],]+?)\s*[,;-]\s*(.+?)\s*\]?\s*$"""
    )

    /**
     * Çok satırlı metni ayrıştırır.
     * @param rawInput Kullanıcının yapıştırdığı metin
     * @param existingEnglishWordsLower Klasörde halihazırda bulunan İngilizce kelimeler (küçük harf)
     */
    fun parse(
        rawInput: String,
        existingEnglishWordsLower: Set<String> = emptySet()
    ): BulkParseResult {
        val validList = mutableListOf<ParsedWordItem>()
        val invalidList = mutableListOf<InvalidLineItem>()
        val seenInBatchLower = mutableSetOf<String>()

        val lines = rawInput.lines()
        lines.forEachIndexed { index, line ->
            val lineNumber = index + 1
            val trimmed = line.trim()

            // Tamamen boş satırları yoksay
            if (trimmed.isEmpty()) return@forEachIndexed

            val match = FLEXIBLE_PATTERN.matchEntire(trimmed)
            if (match != null) {
                val english = match.groupValues[1].trim()
                val pronunciation = match.groupValues[2].trim()
                val turkish = match.groupValues[3].trim()

                validateAndCollect(
                    lineNumber = lineNumber,
                    rawLine = trimmed,
                    english = english,
                    pronunciation = pronunciation,
                    turkish = turkish,
                    existingLower = existingEnglishWordsLower,
                    seenInBatchLower = seenInBatchLower,
                    validList = validList,
                    invalidList = invalidList
                )
            } else {
                // Okunuş parantezi eksik mi kontrol et, kullanıcıya düzeltme önerisi sun
                val fallback = NO_PRONUNCIATION_PATTERN.matchEntire(trimmed)
                if (fallback != null) {
                    val eng = fallback.groupValues[1].trim()
                    val tr = fallback.groupValues[2].trim()
                    invalidList.add(
                        InvalidLineItem(
                            lineNumber = lineNumber,
                            rawText = trimmed,
                            reason = "Parantez içinde Türkçe okunuş eksik. Biçim: [kelime (okunuş), anlam]",
                            suggestedEnglish = eng,
                            suggestedPronunciation = "",
                            suggestedTurkish = tr
                        )
                    )
                } else {
                    invalidList.add(
                        InvalidLineItem(
                            lineNumber = lineNumber,
                            rawText = trimmed,
                            reason = "Biçim geçersiz. Beklenen biçim: [apple (epıl), elma]",
                            suggestedEnglish = trimmed
                        )
                    )
                }
            }
        }

        return BulkParseResult(validItems = validList, invalidItems = invalidList)
    }

    private fun validateAndCollect(
        lineNumber: Int,
        rawLine: String,
        english: String,
        pronunciation: String,
        turkish: String,
        existingLower: Set<String>,
        seenInBatchLower: MutableSet<String>,
        validList: MutableList<ParsedWordItem>,
        invalidList: MutableList<InvalidLineItem>
    ) {
        val lowerEng = english.lowercase()
        when {
            english.isEmpty() || turkish.isEmpty() -> {
                invalidList.add(
                    InvalidLineItem(
                        lineNumber = lineNumber,
                        rawText = rawLine,
                        reason = "İngilizce kelime veya Türkçe anlam boş bırakılamaz.",
                        suggestedEnglish = english,
                        suggestedPronunciation = pronunciation,
                        suggestedTurkish = turkish
                    )
                )
            }
            existingLower.contains(lowerEng) -> {
                invalidList.add(
                    InvalidLineItem(
                        lineNumber = lineNumber,
                        rawText = rawLine,
                        reason = "'$english' kelimesi bu klasörde zaten mevcut.",
                        suggestedEnglish = english,
                        suggestedPronunciation = pronunciation,
                        suggestedTurkish = turkish
                    )
                )
            }
            !seenInBatchLower.add(lowerEng) -> {
                invalidList.add(
                    InvalidLineItem(
                        lineNumber = lineNumber,
                        rawText = rawLine,
                        reason = "'$english' kelimesi yapıştırılan listede birden fazla kez geçiyor.",
                        suggestedEnglish = english,
                        suggestedPronunciation = pronunciation,
                        suggestedTurkish = turkish
                    )
                )
            }
            else -> {
                validList.add(
                    ParsedWordItem(
                        lineNumber = lineNumber,
                        english = english,
                        pronunciation = pronunciation,
                        turkish = turkish
                    )
                )
            }
        }
    }
}
