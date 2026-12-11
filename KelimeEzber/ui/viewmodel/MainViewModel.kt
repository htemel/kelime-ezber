package com.ornek.kelimeezber.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ornek.kelimeezber.data.local.AppDao
import com.ornek.kelimeezber.data.local.FolderEntity
import com.ornek.kelimeezber.data.local.WordEntity
import com.ornek.kelimeezber.data.session.SavedQuizQuestion
import com.ornek.kelimeezber.data.session.SavedSessionState
import com.ornek.kelimeezber.data.session.SessionManager
import com.ornek.kelimeezber.data.session.SessionType
import com.ornek.kelimeezber.domain.engine.QuizEngine
import com.ornek.kelimeezber.domain.parser.BulkWordParser
import com.ornek.kelimeezber.domain.parser.InvalidLineItem
import com.ornek.kelimeezber.domain.parser.ParsedWordItem
import com.ornek.kelimeezber.domain.tts.TtsHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val dao: AppDao,
    private val sessionManager: SessionManager,
    private val ttsHelper: TtsHelper
) : ViewModel() {

    private val _appState = MutableStateFlow(AppUiState())
    val appState: StateFlow<AppUiState> = _appState.asStateFlow()

    private val _bulkAddState = MutableStateFlow(BulkAddUiState())
    val bulkAddState: StateFlow<BulkAddUiState> = _bulkAddState.asStateFlow()

    private val _quizState = MutableStateFlow(QuizUiState())
    val quizState: StateFlow<QuizUiState> = _quizState.asStateFlow()

    private val _matchingState = MutableStateFlow(MatchingUiState())
    val matchingState: StateFlow<MatchingUiState> = _matchingState.asStateFlow()

    private var folderWordsJob: Job? = null
    private var currentAllFolderWordsCache: List<WordEntity> = emptyList()

    init {
        // Klasör listesini sürekli dinle
        viewModelScope.launch {
            dao.getFoldersWithWordCount().collectLatest { folderList ->
                _appState.update { it.copy(folders = folderList) }
            }
        }

        // Açılışta yarım kalan oturum var mı kontrol et
        viewModelScope.launch {
            val saved = sessionManager.savedSessionFlow.firstOrNull()
            if (saved != null && saved.remainingUniqueCount > 0) {
                _appState.update {
                    it.copy(
                        pendingResumeSession = saved,
                        showResumeDialog = true
                    )
                }
            }
        }
    }

    // =========================================================================
    // 1. EKRAN GEÇİŞLERİ VE BİLDİRİMLER
    // =========================================================================

    fun navigateTo(screen: Screen) {
        when (screen) {
            is Screen.FolderDetail -> observeFolderWords(screen.folderId)
            is Screen.AddWords -> {
                observeFolderWords(screen.folderId)
                viewModelScope.launch {
                    val words = dao.getWordsByFolderOnce(screen.folderId)
                    _bulkAddState.value = BulkAddUiState(beforeCount = words.size)
                }
            }
            else -> Unit
        }
        _appState.update { it.copy(currentScreen = screen, searchQuery = "") }
    }

    fun clearSnackbar() {
        _appState.update { it.copy(snackbarMessage = null) }
    }

    private fun showMessage(msg: String) {
        _appState.update { it.copy(snackbarMessage = msg) }
    }

    // =========================================================================
    // 2. SESLENDİRME (TTS)
    // =========================================================================

    fun speakWord(englishWord: String) {
        val success = ttsHelper.speakEnglishWord(englishWord)
        if (!success) {
            _appState.update { it.copy(showTtsMissingDialog = true) }
        }
    }

    fun dismissTtsDialog() {
        _appState.update { it.copy(showTtsMissingDialog = false) }
    }

    fun openTtsSettings(context: Context) {
        _appState.update { it.copy(showTtsMissingDialog = false) }
        ttsHelper.openTtsSettings(context)
    }

    // =========================================================================
    // 3. KLASÖR VE KELİME YÖNETİMİ
    // =========================================================================

    private fun observeFolderWords(folderId: Long) {
        folderWordsJob?.cancel()
        folderWordsJob = viewModelScope.launch {
            dao.getWordsByFolder(folderId).collectLatest { words ->
                currentAllFolderWordsCache = words
                _appState.update { it.copy(currentFolderWords = words) }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _appState.update { it.copy(searchQuery = query) }
    }

    fun toggleSortOrder() {
        _appState.update { it.copy(sortAscending = !it.sortAscending) }
    }

    fun createFolder(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            showMessage("Klasör adı boş olamaz.")
            return
        }
        viewModelScope.launch {
            dao.insertFolder(FolderEntity(name = trimmed))
            showMessage("'$trimmed' klasörü oluşturuldu.")
        }
    }

    fun renameFolder(folderId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            showMessage("Klasör adı boş olamaz.")
            return
        }
        viewModelScope.launch {
            val existing = dao.getFolderById(folderId) ?: return@launch
            dao.updateFolder(existing.copy(name = trimmed))
            val screen = _appState.value.currentScreen
            if (screen is Screen.FolderDetail && screen.folderId == folderId) {
                _appState.update {
                    it.copy(currentScreen = Screen.FolderDetail(folderId, trimmed))
                }
            }
            showMessage("Klasör adı güncellendi.")
        }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            val existing = dao.getFolderById(folderId) ?: return@launch
            dao.deleteFolder(existing)
            // Silinen klasöre ait kayıtlı bir oturum varsa temizle
            val saved = sessionManager.savedSessionFlow.firstOrNull()
            if (saved?.folderId == folderId) {
                sessionManager.clearSession()
            }
            showMessage("'${existing.name}' klasörü ve içindeki kelimeler silindi.")
        }
    }

    /**
     * Tekli kelime ekleme (büyük/küçük harf duyarsız tekrar kontrolü ile).
     */
    fun addSingleWord(
        folderId: Long,
        english: String,
        pronunciation: String,
        turkish: String,
        onSuccess: () -> Unit
    ) {
        val eng = english.trim()
        val pron = pronunciation.trim()
        val tr = turkish.trim()

        if (eng.isEmpty() || tr.isEmpty()) {
            showMessage("İngilizce kelime ve Türkçe anlam alanları zorunludur.")
            return
        }

        viewModelScope.launch {
            val exists = dao.isWordExistsInFolder(folderId, eng)
            if (exists) {
                showMessage("Uyarı: '$eng' kelimesi bu klasörde zaten mevcut!")
                return@launch
            }
            dao.insertWord(
                WordEntity(
                    folderId = folderId,
                    english = eng,
                    pronunciation = pron,
                    turkish = tr
                )
            )
            val updatedCount = dao.getWordsByFolderOnce(folderId).size
            _bulkAddState.update { it.copy(afterCount = updatedCount) }
            showMessage("'$eng' kelimesi eklendi.")
            onSuccess()
        }
    }

    fun updateWord(word: WordEntity, newEnglish: String, newPronunciation: String, newTurkish: String) {
        val eng = newEnglish.trim()
        val pron = newPronunciation.trim()
        val tr = newTurkish.trim()

        if (eng.isEmpty() || tr.isEmpty()) {
            showMessage("İngilizce kelime ve Türkçe anlam boş bırakılamaz.")
            return
        }

        viewModelScope.launch {
            val exists = dao.isWordExistsInFolder(
                folderId = word.folderId,
                english = eng,
                excludeId = word.id
            )
            if (exists) {
                showMessage("Uyarı: '$eng' kelimesi bu klasörde zaten mevcut!")
                return@launch
            }
            dao.updateWord(
                word.copy(
                    english = eng,
                    pronunciation = pron,
                    turkish = tr
                )
            )
            showMessage("Kelime güncellendi.")
        }
    }

    fun deleteWord(word: WordEntity) {
        viewModelScope.launch {
            dao.deleteWord(word)
            showMessage("'${word.english}' silindi.")
        }
    }

    // =========================================================================
    // 4. TOPLU KELİME EKLEME (AYRIŞTIRMA VE HATALI SATIR DÜZELTME)
    // =========================================================================

    fun onBulkRawTextChanged(newText: String) {
        _bulkAddState.update {
            it.copy(
                rawText = newText,
                isParsed = false,
                summaryMessage = null
            )
        }
    }

    /**
     * Yapıştırılan metni ayrıştırır; geçerli ve hatalı satırları listeler.
     */
    fun analyzeBulkText(folderId: Long) {
        viewModelScope.launch {
            val existingWords = dao.getWordsByFolderOnce(folderId)
            val existingSetLower = existingWords.map { it.english.trim().lowercase() }.toSet()

            val result = BulkWordParser.parse(
                rawInput = _bulkAddState.value.rawText,
                existingEnglishWordsLower = existingSetLower
            )

            _bulkAddState.update {
                it.copy(
                    validItems = result.validItems,
                    invalidItems = result.invalidItems,
                    isParsed = true,
                    beforeCount = existingWords.size,
                    afterCount = null,
                    summaryMessage = null
                )
            }
        }
    }

    /**
     * Kullanıcının hatalı bir satır üzerinde yaptığı düzeltmeyi onaylayıp geçerli listeye taşır.
     */
    fun fixInvalidLine(
        folderId: Long,
        invalidItem: InvalidLineItem,
        correctedEnglish: String,
        correctedPronunciation: String,
        correctedTurkish: String
    ) {
        val eng = correctedEnglish.trim()
        val pron = correctedPronunciation.trim()
        val tr = correctedTurkish.trim()

        if (eng.isEmpty() || tr.isEmpty()) {
            showMessage("Düzeltilen satırda İngilizce kelime ve Türkçe anlam boş olamaz.")
            return
        }

        viewModelScope.launch {
            val existsInDb = dao.isWordExistsInFolder(folderId, eng)
            val existsInValidList = _bulkAddState.value.validItems.any {
                it.english.equals(eng, ignoreCase = true)
            }

            if (existsInDb || existsInValidList) {
                showMessage("'$eng' kelimesi zaten klasörde veya eklenecekler listesinde mevcut.")
                return@launch
            }

            _bulkAddState.update { state ->
                val updatedInvalid = state.invalidItems.filterNot { it.lineNumber == invalidItem.lineNumber }
                val updatedValid = state.validItems + ParsedWordItem(
                    lineNumber = invalidItem.lineNumber,
                    english = eng,
                    pronunciation = pron,
                    turkish = tr
                )
                state.copy(
                    validItems = updatedValid.sortedBy { it.lineNumber },
                    invalidItems = updatedInvalid
                )
            }
        }
    }

    /**
     * Geçerli kelimeleri veritabanına kaydeder ve "X kelime eklendi, Y satır hatalı" özetini gösterir.
     */
    fun commitBulkWords(folderId: Long) {
        viewModelScope.launch {
            val state = _bulkAddState.value
            val beforeCount = dao.getWordsByFolderOnce(folderId).size
            var insertedCount = 0

            for (item in state.validItems) {
                val duplicate = dao.isWordExistsInFolder(folderId, item.english)
                if (!duplicate) {
                    dao.insertWord(
                        WordEntity(
                            folderId = folderId,
                            english = item.english.trim(),
                            pronunciation = item.pronunciation.trim(),
                            turkish = item.turkish.trim()
                        )
                    )
                    insertedCount++
                }
            }

            val afterCount = dao.getWordsByFolderOnce(folderId).size
            val errorCount = state.invalidItems.size
            val summary = "$insertedCount kelime eklendi, $errorCount satır hatalı."

            _bulkAddState.update {
                it.copy(
                    rawText = if (errorCount == 0) "" else it.rawText,
                    validItems = emptyList(),
                    beforeCount = beforeCount,
                    afterCount = afterCount,
                    summaryMessage = summary
                )
            }
            showMessage(summary)
        }
    }

    // =========================================================================
    // 5. ÇOKTAN SEÇMELİ TEST (4 SEÇENEKLİ)
    // =========================================================================

    fun startQuiz(folderId: Long, folderName: String, requestedCount: Int) {
        viewModelScope.launch {
            val allWords = dao.getWordsByFolderOnce(folderId)
            if (allWords.size < 4) {
                showMessage("Test başlatmak için bu klasörde en az 4 kelime bulunmalıdır.")
                return@launch
            }

            val finalCount = if (requestedCount > allWords.size) {
                showMessage("Girilen sayı klasördeki kelime sayısından büyük olduğu için ${allWords.size} olarak eşitlendi.")
                allWords.size
            } else {
                requestedCount.coerceAtLeast(1)
            }

            currentAllFolderWordsCache = allWords
            val selectedWords = allWords.shuffled().take(finalCount)
            val questions = QuizEngine.generateQuestions(selectedWords, allWords)

            val newQuizState = QuizUiState(
                folderId = folderId,
                folderName = folderName,
                questions = questions,
                currentIndex = 0,
                initialTotalCount = finalCount,
                remainingUniqueCount = finalCount,
                wrongAttemptsCount = 0,
                firstTryCorrectCount = 0,
                wrongWordIds = emptySet(),
                selectedOption = null,
                isAnswered = false,
                isCompleted = false
            )
            _quizState.value = newQuizState
            _appState.update { it.copy(currentScreen = Screen.Quiz) }
            persistQuizSession(newQuizState)
        }
    }

    fun selectQuizOption(option: String) {
        val state = _quizState.value
        if (state.isAnswered || state.isCompleted) return
        val currentQ = state.currentQuestion ?: return

        val isCorrect = option.equals(currentQ.correctTurkish, ignoreCase = true)

        if (isCorrect) {
            // Doğru cevap: kalan soru sayısı her doğru cevapta 1 azalır (benzersiz soru doğru bilindi)
            val newRemaining = (state.remainingUniqueCount - 1).coerceAtLeast(0)
            val newFirstTryCorrect = if (!currentQ.isRetry) {
                state.firstTryCorrectCount + 1
            } else {
                state.firstTryCorrectCount
            }

            val updated = state.copy(
                selectedOption = option,
                isAnswered = true,
                remainingUniqueCount = newRemaining,
                firstTryCorrectCount = newFirstTryCorrect
            )
            _quizState.value = updated
            viewModelScope.launch { persistQuizSession(updated) }
        } else {
            // Yanlış cevap:
            // 1. Yanlış sayacı 1 artar.
            // 2. Kalan soru sayısı değişmez.
            // 3. Yanlış cevaplanan soru hemen sorulmaz; kuyruğun sonuna eklenir ve sonda karışık sırayla tekrar sorulur.
            val targetWord = currentAllFolderWordsCache.find { it.id == currentQ.wordId }
            val retryQuestion = if (targetWord != null && currentAllFolderWordsCache.size >= 4) {
                QuizEngine.buildQuestionForWord(targetWord, currentAllFolderWordsCache, isRetry = true)
            } else {
                currentQ.copy(options = currentQ.options.shuffled(), isRetry = true)
            }

            val updatedQueue = insertRetryQuestionShuffledAtTail(
                currentQuestions = state.questions,
                currentIndex = state.currentIndex,
                retryQuestion = retryQuestion
            )

            val updated = state.copy(
                questions = updatedQueue,
                selectedOption = option,
                isAnswered = true,
                wrongAttemptsCount = state.wrongAttemptsCount + 1,
                wrongWordIds = state.wrongWordIds + currentQ.wordId
            )
            _quizState.value = updated
            viewModelScope.launch { persistQuizSession(updated) }
        }
    }

    /**
     * Yanlış yapılan soruyu, testin sonundaki tekrar havuzuna karışık sırayla yerleştirir.
     */
    private fun insertRetryQuestionShuffledAtTail(
        currentQuestions: List<SavedQuizQuestion>,
        currentIndex: Int,
        retryQuestion: SavedQuizQuestion
    ): List<SavedQuizQuestion> {
        val headAndCurrent = currentQuestions.take(currentIndex + 1)
        val upcoming = currentQuestions.drop(currentIndex + 1)
        val normalUpcoming = upcoming.filter { !it.isRetry }
        val retryPool = (upcoming.filter { it.isRetry } + retryQuestion).shuffled()
        return headAndCurrent + normalUpcoming + retryPool
    }

    fun nextQuizQuestion() {
        val state = _quizState.value
        if (state.remainingUniqueCount <= 0 || state.currentIndex + 1 >= state.questions.size) {
            val finished = state.copy(isCompleted = true, selectedOption = null, isAnswered = false)
            _quizState.value = finished
            viewModelScope.launch { sessionManager.clearSession() }
        } else {
            val nextState = state.copy(
                currentIndex = state.currentIndex + 1,
                selectedOption = null,
                isAnswered = false
            )
            _quizState.value = nextState
            viewModelScope.launch { persistQuizSession(nextState) }
        }
    }

    /**
     * Yanlış sayısına tıklandığında veya test sonunda "Yanlışları Çöz" seçildiğinde:
     * Yalnızca o ana kadar yanlış cevaplanan soruların yeniden çözüldüğü yeni bir test başlar.
     */
    fun startQuizWithOnlyWrongQuestions() {
        val state = _quizState.value
        if (state.wrongWordIds.isEmpty()) {
            showMessage("Henüz yanlış cevaplanan soru bulunmuyor.")
            return
        }

        viewModelScope.launch {
            val allWords = dao.getWordsByFolderOnce(state.folderId)
            if (allWords.size < 4) return@launch
            currentAllFolderWordsCache = allWords

            val wrongWords = allWords.filter { it.id in state.wrongWordIds }
            if (wrongWords.isEmpty()) return@launch

            val questions = QuizEngine.generateQuestions(wrongWords, allWords)
            val newQuizState = QuizUiState(
                folderId = state.folderId,
                folderName = state.folderName,
                questions = questions,
                currentIndex = 0,
                initialTotalCount = wrongWords.size,
                remainingUniqueCount = wrongWords.size,
                wrongAttemptsCount = 0,
                firstTryCorrectCount = 0,
                wrongWordIds = emptySet(),
                selectedOption = null,
                isAnswered = false,
                isCompleted = false
            )
            _quizState.value = newQuizState
            persistQuizSession(newQuizState)
            showMessage("Yalnızca yanlış cevaplanan ${wrongWords.size} kelime için yeni test başlatıldı.")
        }
    }

    private suspend fun persistQuizSession(state: QuizUiState) {
        if (state.isCompleted || state.remainingUniqueCount <= 0) {
            sessionManager.clearSession()
            return
        }
        sessionManager.saveSession(
            SavedSessionState(
                type = SessionType.QUIZ,
                folderId = state.folderId,
                folderName = state.folderName,
                initialTotalCount = state.initialTotalCount,
                remainingUniqueCount = state.remainingUniqueCount,
                wrongAttemptsCount = state.wrongAttemptsCount,
                firstTryCorrectCount = state.firstTryCorrectCount,
                wrongWordIds = state.wrongWordIds,
                quizQueue = state.questions,
                currentQuestionIndex = state.currentIndex
            )
        )
    }

    // =========================================================================
    // 6. KELİME EŞLEŞTİRME OYUNU
    // =========================================================================

    fun startMatchingGame(folderId: Long, folderName: String, requestedCount: Int) {
        viewModelScope.launch {
            val allWords = dao.getWordsByFolderOnce(folderId)
            if (allWords.isEmpty()) {
                showMessage("Bu klasörde henüz kelime bulunmuyor.")
                return@launch
            }

            val finalCount = if (requestedCount > allWords.size) {
                showMessage("Girilen sayı klasördeki kelime sayısından büyük olduğu için ${allWords.size} olarak eşitlendi.")
                allWords.size
            } else {
                requestedCount.coerceAtLeast(1)
            }

            currentAllFolderWordsCache = allWords
            val selectedWords = allWords.shuffled().take(finalCount)
            val activeIds = selectedWords.map { it.id }

            val newMatchState = buildMatchingColumns(
                folderId = folderId,
                folderName = folderName,
                initialTotal = finalCount,
                remainingCount = finalCount,
                wrongAttempts = 0,
                activeIds = activeIds,
                retryIds = emptyList(),
                wrongWordIds = emptySet()
            )

            _matchingState.value = newMatchState
            _appState.update { it.copy(currentScreen = Screen.Matching) }
            persistMatchingSession(newMatchState)
        }
    }

    private fun buildMatchingColumns(
        folderId: Long,
        folderName: String,
        initialTotal: Int,
        remainingCount: Int,
        wrongAttempts: Int,
        activeIds: List<Long>,
        retryIds: List<Long>,
        wrongWordIds: Set<Long>
    ): MatchingUiState {
        val wordMap = currentAllFolderWordsCache.associateBy { it.id }
        val activeWords = activeIds.mapNotNull { wordMap[it] }

        val leftItems = activeWords.map { MatchColumnItem(it.id, it.english) }.shuffled()
        val rightItems = activeWords.map { MatchColumnItem(it.id, it.turkish) }.shuffled()

        return MatchingUiState(
            folderId = folderId,
            folderName = folderName,
            initialTotalCount = initialTotal,
            remainingCount = remainingCount,
            wrongAttemptsCount = wrongAttempts,
            leftEnglishItems = leftItems,
            rightTurkishItems = rightItems,
            activeWordIds = activeIds,
            retryWordIds = retryIds,
            wrongWordIds = wrongWordIds,
            isCompleted = remainingCount <= 0
        )
    }

    fun selectEnglishForMatch(wordId: Long) {
        val state = _matchingState.value
        if (state.feedbackPair != null || state.isCompleted) return
        _matchingState.update { it.copy(selectedEnglishWordId = wordId) }
        checkMatchIfBothSelected()
    }

    fun selectTurkishForMatch(wordId: Long) {
        val state = _matchingState.value
        if (state.feedbackPair != null || state.isCompleted) return
        _matchingState.update { it.copy(valselectedTurkishWordId = wordId) }
        checkMatchIfBothSelected()
    }

    private fun checkMatchIfBothSelected() {
        val state = _matchingState.value
        val engId = state.selectedEnglishWordId ?: return
        val trId = state.valselectedTurkishWordId ?: return

        val isCorrect = (engId == trId)

        if (isCorrect) {
            // Doğru eşleştirme: iki öğe yeşil olur, kısa süre sonra oyundan çıkar ve kalan sayı 1 azalır
            _matchingState.update {
                it.copy(
                    feedbackPair = engId to trId,
                    isFeedbackSuccess = true
                )
            }
            viewModelScope.launch {
                delay(450)
                val current = _matchingState.value
                val newRemaining = (current.remainingCount - 1).coerceAtLeast(0)
                val remainingActiveIds = current.activeWordIds.filterNot { it == engId }

                // Aktif tur bittiyse ancak yanlış yapılıp sona eklenen (retryWordIds) kelimeler varsa
                // onları karışık sırayla yeni tur olarak ekrana getir
                if (remainingActiveIds.isEmpty() && current.retryWordIds.isNotEmpty()) {
                    val nextRoundIds = current.retryWordIds.distinct().shuffled()
                    val nextRoundState = buildMatchingColumns(
                        folderId = current.folderId,
                        folderName = current.folderName,
                        initialTotal = current.initialTotalCount,
                        remainingCount = newRemaining,
                        wrongAttempts = current.wrongAttemptsCount,
                        activeIds = nextRoundIds,
                        retryIds = emptyList(),
                        wrongWordIds = current.wrongWordIds
                    )
                    _matchingState.value = nextRoundState
                    persistMatchingSession(nextRoundState)
                } else {
                    val newLeft = current.leftEnglishItems.filterNot { it.wordId == engId }
                    val newRight = current.rightTurkishItems.filterNot { it.wordId == trId }
                    val completed = newRemaining <= 0 || (newLeft.isEmpty() && current.retryWordIds.isEmpty())

                    val updated = current.copy(
                        remainingCount = newRemaining,
                        leftEnglishItems = newLeft,
                        rightTurkishItems = newRight,
                        activeWordIds = remainingActiveIds,
                        selectedEnglishWordId = null,
                        valselectedTurkishWordId = null,
                        feedbackPair = null,
                        isFeedbackSuccess = null,
                        isCompleted = completed
                    )
                    _matchingState.value = updated
                    persistMatchingSession(updated)
                }
            }
        } else {
            // Yanlış eşleştirme:
            // İki öğe kısa süre kırmızı yanar, kalan sayı değişmez.
            // Yanlış eşleştirilen kelime oyunun sonuna (retryWordIds) eklenir; mevcut turdan çıkarılıp
            // oyun sonunda karışık sırayla yeniden sorulur.
            _matchingState.update {
                it.copy(
                    wrongAttemptsCount = it.wrongAttemptsCount + 1,
                    wrongWordIds = it.wrongWordIds + engId,
                    feedbackPair = engId to trId,
                    isFeedbackSuccess = false
                )
            }
            viewModelScope.launch {
                delay(650)
                val current = _matchingState.value
                // Yanlış eşleşen kelimeyi mevcut aktif listeden çıkarıp oyun sonu kuyruğuna (retryWordIds) taşıyoruz
                // Böylece oyun sonunda yanlış yapılan tüm kelimeler karışık sırayla tekrar sorulur,
                // kalan kelime sayısı ise doğru yapılana kadar düşmez.
                val remainingActiveIds = current.activeWordIds.filterNot { it == engId }
                val updatedRetryIds = (current.retryWordIds + engId).distinct()

                if (remainingActiveIds.isEmpty() && updatedRetryIds.isNotEmpty()) {
                    // Sona gelindi: yanlış yapılan kelimeleri karıştırarak yeniden ekrana diz
                    val nextRoundIds = updatedRetryIds.shuffled()
                    val nextRoundState = buildMatchingColumns(
                        folderId = current.folderId,
                        folderName = current.folderName,
                        initialTotal = current.initialTotalCount,
                        remainingCount = current.remainingCount,
                        wrongAttempts = current.wrongAttemptsCount,
                        activeIds = nextRoundIds,
                        retryIds = emptyList(),
                        wrongWordIds = current.wrongWordIds
                    )
                    _matchingState.value = nextRoundState
                    persistMatchingSession(nextRoundState)
                } else {
                    val newLeft = current.leftEnglishItems.filterNot { it.wordId == engId }
                    val newRight = current.rightTurkishItems.filterNot { it.wordId == engId }

                    val updated = current.copy(
                        leftEnglishItems = newLeft,
                        rightTurkishItems = newRight,
                        activeWordIds = remainingActiveIds,
                        retryWordIds = updatedRetryIds,
                        selectedEnglishWordId = null,
                        valselectedTurkishWordId = null,
                        feedbackPair = null,
                        isFeedbackSuccess = null
                    )
                    _matchingState.value = updated
                    persistMatchingSession(updated)
                }
            }
        }
    }

    private suspend fun persistMatchingSession(state: MatchingUiState) {
        if (state.isCompleted || state.remainingCount <= 0) {
            sessionManager.clearSession()
            return
        }
        sessionManager.saveSession(
            SavedSessionState(
                type = SessionType.MATCHING,
                folderId = state.folderId,
                folderName = state.folderName,
                initialTotalCount = state.initialTotalCount,
                remainingUniqueCount = state.remainingCount,
                wrongAttemptsCount = state.wrongAttemptsCount,
                wrongWordIds = state.wrongWordIds,
                activeMatchWordIds = state.activeWordIds,
                retryMatchWordIds = state.retryWordIds
            )
        )
    }

    // =========================================================================
    // 7. OTURUM DEVAM ETTİRME ("Kaldığın yerden devam etmek ister misin?")
    // =========================================================================

    /**
     * Kullanıcı "Evet" dediğinde: kayıtlı durumdan kaldığı soruyla/eşleştirmeyle devam eder.
     */
    fun confirmResumeSession() {
        val saved = _appState.value.pendingResumeSession ?: return
        _appState.update { it.copy(showResumeDialog = false, pendingResumeSession = null) }

        viewModelScope.launch {
            val allWords = dao.getWordsByFolderOnce(saved.folderId)
            currentAllFolderWordsCache = allWords

            when (saved.type) {
                SessionType.QUIZ -> {
                    if (saved.quizQueue.isEmpty() || allWords.size < 4) {
                        sessionManager.clearSession()
                        return@launch
                    }
                    _quizState.value = QuizUiState(
                        folderId = saved.folderId,
                        folderName = saved.folderName,
                        questions = saved.quizQueue,
                        currentIndex = saved.currentQuestionIndex.coerceIn(0, saved.quizQueue.lastIndex),
                        initialTotalCount = saved.initialTotalCount,
                        remainingUniqueCount = saved.remainingUniqueCount,
                        wrongAttemptsCount = saved.wrongAttemptsCount,
                        firstTryCorrectCount = saved.firstTryCorrectCount,
                        wrongWordIds = saved.wrongWordIds
                    )
                    _appState.update { it.copy(currentScreen = Screen.Quiz) }
                }

                SessionType.MATCHING -> {
                    if (allWords.isEmpty()) {
                        sessionManager.clearSession()
                        return@launch
                    }
                    val restored = buildMatchingColumns(
                        folderId = saved.folderId,
                        folderName = saved.folderName,
                        initialTotal = saved.initialTotalCount,
                        remainingCount = saved.remainingUniqueCount,
                        wrongAttempts = saved.wrongAttemptsCount,
                        activeIds = saved.activeMatchWordIds,
                        retryIds = saved.retryMatchWordIds,
                        wrongWordIds = saved.wrongWordIds
                    )
                    _matchingState.value = restored
                    _appState.update { it.copy(currentScreen = Screen.Matching) }
                }
            }
        }
    }

    /**
     * Kullanıcı "Hayır" dediğinde: kayıtlı ilerleme silinir ve aynı klasör/sayı ile test/eşleştirme baştan başlar.
     */
    fun discardAndRestartSession() {
        val saved = _appState.value.pendingResumeSession
        _appState.update { it.copy(showResumeDialog = false, pendingResumeSession = null) }

        viewModelScope.launch {
            sessionManager.clearSession()
            if (saved != null) {
                when (saved.type) {
                    SessionType.QUIZ -> startQuiz(
                        folderId = saved.folderId,
                        folderName = saved.folderName,
                        requestedCount = saved.initialTotalCount
                    )
                    SessionType.MATCHING -> startMatchingGame(
                        folderId = saved.folderId,
                        folderName = saved.folderName,
                        requestedCount = saved.initialTotalCount
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        ttsHelper.shutdown()
    }
}

/**
 * ViewModel Factory
 */
class MainViewModelFactory(
    private val dao: AppDao,
    private val sessionManager: SessionManager,
    private val ttsHelper: TtsHelper
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return MainViewModel(dao, sessionManager, ttsHelper) as T
    }
}
