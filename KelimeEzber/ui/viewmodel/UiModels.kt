package com.ornek.kelimeezber.ui.viewmodel

import com.ornek.kelimeezber.data.local.FolderWithCount
import com.ornek.kelimeezber.data.local.WordEntity
import com.ornek.kelimeezber.data.session.SavedQuizQuestion
import com.ornek.kelimeezber.data.session.SavedSessionState
import com.ornek.kelimeezber.domain.parser.InvalidLineItem
import com.ornek.kelimeezber.domain.parser.ParsedWordItem

/**
 * Uygulama içi ekran rotaları (Tek Activity - Compose durum tabanlı navigasyon).
 */
sealed class Screen {
    data object Home : Screen()
    data class FolderDetail(val folderId: Long, val folderName: String) : Screen()
    data class AddWords(val folderId: Long, val folderName: String) : Screen()
    data object Quiz : Screen()
    data object Matching : Screen()
}

/**
 * Toplu kelime ekleme ekranında ayrıştırma ve düzeltme durumu.
 */
data class BulkAddUiState(
    val rawText: String = "",
    val validItems: List<ParsedWordItem> = emptyList(),
    val invalidItems: List<InvalidLineItem> = emptyList(),
    val isParsed: Boolean = false,
    val beforeCount: Int = 0,
    val afterCount: Int? = null,
    val summaryMessage: String? = null
)

/**
 * Çoktan seçmeli test ekranı durumu.
 */
data class QuizUiState(
    val folderId: Long = 0,
    val folderName: String = "",
    val questions: List<SavedQuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val initialTotalCount: Int = 0,
    val remainingUniqueCount: Int = 0,
    val wrongAttemptsCount: Int = 0,
    val firstTryCorrectCount: Int = 0,
    val wrongWordIds: Set<Long> = emptySet(),
    val selectedOption: String? = null,
    val isAnswered: Boolean = false,
    val isCompleted: Boolean = false
) {
    val currentQuestion: SavedQuizQuestion?
        get() = questions.getOrNull(currentIndex)
}

/**
 * Eşleştirme oyunundaki sol (İngilizce) ve sağ (Türkçe) sütun öğeleri.
 */
data class MatchColumnItem(
    val wordId: Long,
    val text: String
)

/**
 * Kelime eşleştirme oyunu ekranı durumu.
 */
data class MatchingUiState(
    val folderId: Long = 0,
    val folderName: String = "",
    val initialTotalCount: Int = 0,
    val remainingCount: Int = 0,
    val wrongAttemptsCount: Int = 0,
    val leftEnglishItems: List<MatchColumnItem> = emptyList(),
    val rightTurkishItems: List<MatchColumnItem> = emptyList(),
    val activeWordIds: List<Long> = emptyList(),
    val retryWordIds: List<Long> = emptyList(),
    val wrongWordIds: Set<Long> = emptySet(),
    val selectedEnglishWordId: Long? = null,
    valselectedTurkishWordId: Long? = null,
    val feedbackPair: Pair<Long, Long>? = null, // (englishWordId, turkishWordId)
    val isFeedbackSuccess: Boolean? = null,
    val isCompleted: Boolean = false
)

/**
 * Ana uygulama durumu.
 */
data class AppUiState(
    val currentScreen: Screen = Screen.Home,
    val folders: List<FolderWithCount> = emptyList(),
    val currentFolderWords: List<WordEntity> = emptyList(),
    val searchQuery: String = "",
    val sortAscending: Boolean = true,
    val pendingResumeSession: SavedSessionState? = null,
    val showResumeDialog: Boolean = false,
    val showTtsMissingDialog: Boolean = false,
    val snackbarMessage: String? = null
)
