package com.ornek.kelimeezber.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.ornek.kelimeezber.data.local.AppDatabase
import com.ornek.kelimeezber.data.session.SessionManager
import com.ornek.kelimeezber.data.session.SessionType
import com.ornek.kelimeezber.domain.tts.TtsHelper
import com.ornek.kelimeezber.ui.screens.*
import com.ornek.kelimeezber.ui.viewmodel.MainViewModel
import com.ornek.kelimeezber.ui.viewmodel.MainViewModelFactory
import com.ornek.kelimeezber.ui.viewmodel.Screen

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val db = AppDatabase.getInstance(applicationContext)
        val sessionManager = SessionManager(applicationContext)
        val ttsHelper = TtsHelper(applicationContext)
        MainViewModelFactory(db.appDao(), sessionManager, ttsHelper)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val appState by viewModel.appState.collectAsState()
                val bulkState by viewModel.bulkAddState.collectAsState()
                val quizState by viewModel.quizState.collectAsState()
                val matchingState by viewModel.matchingState.collectAsState()

                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(appState.snackbarMessage) {
                    appState.snackbarMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearSnackbar()
                    }
                }

                // Sistem geri tuşu yönetimi
                BackHandler(enabled = appState.currentScreen != Screen.Home) {
                    viewModel.navigateTo(Screen.Home)
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (val screen = appState.currentScreen) {
                            is Screen.Home -> {
                                HomeScreen(
                                    folders = appState.folders,
                                    onOpenFolder = {
                                        viewModel.navigateTo(Screen.FolderDetail(it.id, it.name))
                                    },
                                    onCreateFolder = viewModel::createFolder,
                                    onRenameFolder = viewModel::renameFolder,
                                    onDeleteFolder = viewModel::deleteFolder,
                                    onNavigateAddWords = {
                                        viewModel.navigateTo(Screen.AddWords(it.id, it.name))
                                    },
                                    onStartQuiz = { folder, count ->
                                        viewModel.startQuiz(folder.id, folder.name, count)
                                    },
                                    onStartMatching = { folder, count ->
                                        viewModel.startMatchingGame(folder.id, folder.name, count)
                                    },
                                    onShowMessage = { msg ->
                                        // Snackbar mesajı tetikle
                                        viewModel.createFolder("") // Boş kontrolü yerine doğrudan mesaj
                                    }
                                )
                            }

                            is Screen.FolderDetail -> {
                                FolderDetailScreen(
                                    folderId = screen.folderId,
                                    folderName = screen.folderName,
                                    words = appState.currentFolderWords,
                                    searchQuery = appState.searchQuery,
                                    sortAscending = appState.sortAscending,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onToggleSort = viewModel::toggleSortOrder,
                                    onBack = { viewModel.navigateTo(Screen.Home) },
                                    onNavigateAddWords = {
                                        viewModel.navigateTo(
                                            Screen.AddWords(screen.folderId, screen.folderName)
                                        )
                                    },
                                    onSpeakWord = viewModel::speakWord,
                                    onUpdateWord = viewModel::updateWord,
                                    onDeleteWord = viewModel::deleteWord
                                )
                            }

                            is Screen.AddWords -> {
                                AddWordsScreen(
                                    folderName = screen.folderName,
                                    currentWordCount = appState.currentFolderWords.size,
                                    bulkState = bulkState,
                                    onBack = {
                                        viewModel.navigateTo(
                                            Screen.FolderDetail(screen.folderId, screen.folderName)
                                        )
                                    },
                                    onRawTextChanged = viewModel::onBulkRawTextChanged,
                                    onAnalyzeBulk = { viewModel.analyzeBulkText(screen.folderId) },
                                    onFixInvalidLine = { item, eng, pron, tr ->
                                        viewModel.fixInvalidLine(screen.folderId, item, eng, pron, tr)
                                    },
                                    onCommitBulk = { viewModel.commitBulkWords(screen.folderId) },
                                    onAddSingleWord = { eng, pron, tr, onClear ->
                                        viewModel.addSingleWord(screen.folderId, eng, pron, tr, onClear)
                                    }
                                )
                            }

                            is Screen.Quiz -> {
                                QuizScreen(
                                    state = quizState,
                                    onBackHome = { viewModel.navigateTo(Screen.Home) },
                                    onSpeakWord = viewModel::speakWord,
                                    onSelectOption = viewModel::selectQuizOption,
                                    onNextQuestion = viewModel::nextQuizQuestion,
                                    onStartWrongOnlyQuiz = viewModel::startQuizWithOnlyWrongQuestions
                                )
                            }

                            is Screen.Matching -> {
                                MatchingScreen(
                                    state = matchingState,
                                    onBackHome = { viewModel.navigateTo(Screen.Home) },
                                    onSpeakWord = viewModel::speakWord,
                                    onSelectEnglish = viewModel::selectEnglishForMatch,
                                    onSelectTurkish = viewModel::selectTurkishForMatch
                                )
                            }
                        }
                    }
                }

                // Açılış Diyaloğu: "Kaldığın yerden devam etmek ister misin?"
                if (appState.showResumeDialog && appState.pendingResumeSession != null) {
                    val saved = appState.pendingResumeSession!!
                    val modeName = if (saved.type == SessionType.QUIZ) "Test" else "Eşleştirme Oyunu"
                    AlertDialog(
                        onDismissRequest = {},
                        title = { Text("Kaldığın yerden devam etmek ister misin?") },
                        text = {
                            Text(
                                "'${saved.folderName}' klasöründeki $modeName oturumunda " +
                                    "kalan ${saved.remainingUniqueCount} kelime ve " +
                                    "${saved.wrongAttemptsCount} yanlış bulunuyor."
                            )
                        },
                        confirmButton = {
                            Button(onClick = viewModel::confirmResumeSession) {
                                Text("Evet")
                            }
                        },
                        dismissButton = {
                            OutlinedButton(onClick = viewModel::discardAndRestartSession) {
                                Text("Hayır (Baştan Başla)")
                            }
                        }
                    )
                }

                // İngilizce TTS Dil Paketi Eksik Uyarı Diyaloğu
                if (appState.showTtsMissingDialog) {
                    AlertDialog(
                        onDismissRequest = viewModel::dismissTtsDialog,
                        title = { Text("İngilizce Ses Motoru Bulunamadı") },
                        text = {
                            Text(
                                "Cihazınızda İngilizce (ABD) seslendirme motoru yüklü veya aktif değil. " +
                                    "Ses ayarlarına giderek İngilizce ses paketini indirmek ister misiniz?"
                            )
                        },
                        confirmButton = {
                            Button(onClick = { viewModel.openTtsSettings(this@MainActivity) }) {
                                Text("Ses Ayarlarını Aç")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = viewModel::dismissTtsDialog) {
                                Text("Kapat")
                            }
                        }
                    )
                }
            }
        }
    }
}
