package com.ornek.kelimeezber

import com.ornek.kelimeezber.data.local.WordEntity
import com.ornek.kelimeezber.domain.quiz.QuizEngine
import com.ornek.kelimeezber.domain.quiz.QuizQuestion
import org.junit.Assert.*
import org.junit.Test

class QuizEngineTest {

    private val sampleFolderWords = listOf(
        WordEntity(id = 1, folderId = 1, english = "apple", pronunciation = "epıl", turkish = "elma"),
        WordEntity(id = 2, folderId = 1, english = "book", pronunciation = "buk", turkish = "kitap"),
        WordEntity(id = 3, folderId = 1, english = "car", pronunciation = "kar", turkish = "araba"),
        WordEntity(id = 4, folderId = 1, english = "house", pronunciation = "hauz", turkish = "ev"),
        WordEntity(id = 5, folderId = 1, english = "water", pronunciation = "votır", turkish = "su")
    )

    @Test
    fun `her soru icin 1 dogru ve 3 farkli yanlis olmak uzere 4 benzersiz sik uretir`() {
        val questions = QuizEngine.generateQuestions(
            allFolderWords = sampleFolderWords,
            questionCount = 5
        )

        assertEquals(5, questions.size)

        questions.forEach { q ->
            assertEquals(4, q.options.size)
            // Şıklar birbirinden farklı olmalı
            assertEquals(4, q.options.map { it.lowercase() }.distinct().size)
            // Doğru cevap şıklar içinde mutlaka yer almalı
            assertTrue(q.options.contains(q.correctTurkish))
        }
    }

    @Test
    fun `ayni turkce anlama sahip farkli kelimeler ayni soruda yanlis sik olarak secilmez`() {
        val wordsWithDuplicateMeaning = listOf(
            WordEntity(id = 1, folderId = 1, english = "car", pronunciation = "kar", turkish = "araba"),
            WordEntity(id = 2, folderId = 1, english = "automobile", pronunciation = "otomobil", turkish = "araba"),
            WordEntity(id = 3, folderId = 1, english = "book", pronunciation = "buk", turkish = "kitap"),
            WordEntity(id = 4, folderId = 1, english = "house", pronunciation = "hauz", turkish = "ev"),
            WordEntity(id = 5, folderId = 1, english = "water", pronunciation = "votır", turkish = "su")
        )

        val question = QuizEngine.buildSingleQuestion(
            target = wordsWithDuplicateMeaning[0],
            allFolderWords = wordsWithDuplicateMeaning,
            isRetry = false
        )

        // "araba" şıklarda yalnızca 1 kez bulunmalı
        val arabaCount = question.options.count { it.equals("araba", ignoreCase = true) }
        assertEquals(1, arabaCount)
    }

    @Test
    fun `dogru ve yanlis cevaplarda kuyruk ve sayaclar kurallara gore calisir`() {
        val initialQueue = ArrayDeque<QuizQuestion>(
            QuizEngine.generateQuestions(sampleFolderWords, questionCount = 3)
        )

        var remainingCount = initialQueue.size // 3
        var wrongCount = 0

        // 1. Soruya YANLIŞ cevap verilsin
        val firstQuestion = initialQueue.removeFirst()
        val wrongOption = firstQuestion.options.first { it != firstQuestion.correctTurkish }
        val isFirstCorrect = wrongOption.equals(firstQuestion.correctTurkish, ignoreCase = true)

        assertFalse(isFirstCorrect)
        if (!isFirstCorrect) {
            wrongCount += 1
            // Kalan soru sayısı değişmez, soru yeni şıklarla kuyruğun sonuna eklenir
            val retryQuestion = QuizEngine.buildSingleQuestion(
                target = sampleFolderWords.first { it.id == firstQuestion.wordId },
                allFolderWords = sampleFolderWords,
                isRetry = true
            )
            initialQueue.addLast(retryQuestion)
        }

        assertEquals(3, remainingCount)
        assertEquals(1, wrongCount)
        assertEquals(3, initialQueue.size)
        assertTrue(initialQueue.last().isRetry)

        // Sıradaki 3 soruya DOĞRU cevap verilsin
        while (initialQueue.isNotEmpty()) {
            val current = initialQueue.removeFirst()
            val selected = current.correctTurkish
            if (selected.equals(current.correctTurkish, ignoreCase = true)) {
                remainingCount -= 1
            }
        }

        // Tüm sorular doğru cevaplandığında kalan soru 0 olmalı, yanlış sayısı 1 kalmalı
        assertEquals(0, remainingCount)
        assertEquals(1, wrongCount)
    }
}