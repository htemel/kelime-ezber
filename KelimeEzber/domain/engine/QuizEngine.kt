package com.ornek.kelimeezber.domain.engine

import com.ornek.kelimeezber.data.local.WordEntity
import com.ornek.kelimeezber.data.session.SavedQuizQuestion

object QuizEngine {

    /**
     * Seçilen kelimelerden çoktan seçmeli soru kuyruğu üretir.
     * @param selectedWords Testte sorulacak kelimeler
     * @param allFolderWords Yanlış şıkların seçileceği tüm klasör kelimeleri (en az 4 kelime olmalı)
     */
    fun generateQuestions(
        selectedWords: List<WordEntity>,
        allFolderWords: List<WordEntity>
    ): List<SavedQuizQuestion> {
        require(allFolderWords.size >= 4) {
            "Test başlatmak için klasörde en az 4 kelime bulunmalıdır."
        }

        return selectedWords.shuffled().map { targetWord ->
            buildQuestionForWord(targetWord, allFolderWords, isRetry = false)
        }
    }

    /**
     * Tek bir kelime için 1 doğru + 3 benzersiz yanlış şıklı soru oluşturur.
     */
    fun buildQuestionForWord(
        targetWord: WordEntity,
        allFolderWords: List<WordEntity>,
        isRetry: Boolean
    ): SavedQuizQuestion {
        val correctMeaning = targetWord.turkish.trim()

        // Aynı anlamın iki kez şıklarda çıkmaması için farklı Türkçe anlamları filtrele
        val distinctWrongMeanings = allFolderWords
            .asSequence()
            .filter { it.id != targetWord.id }
            .map { it.turkish.trim() }
            .filter { !it.equals(correctMeaning, ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .shuffled()
            .take(3)
            .toMutableList()

        // Klasörde 4 farklı kelime olup bazı kelimelerin Türkçe anlamları birebir aynıysa
        // şık sayısını 4'e tamamlamak için diğer kelimelerden tamamla
        if (distinctWrongMeanings.size < 3) {
            val fallbackOthers = allFolderWords
                .filter { it.id != targetWord.id && it.turkish.trim() !in distinctWrongMeanings }
                .map { it.turkish.trim() }
                .shuffled()
            for (meaning in fallbackOthers) {
                if (distinctWrongMeanings.size >= 3) break
                distinctWrongMeanings.add(meaning)
            }
        }

        val options = (distinctWrongMeanings + correctMeaning).shuffled()

        return SavedQuizQuestion(
            wordId = targetWord.id,
            english = targetWord.english,
            pronunciation = targetWord.pronunciation,
            correctTurkish = correctMeaning,
            options = options,
            isRetry = isRetry
        )
    }
}
