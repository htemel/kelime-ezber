package com.ornek.kelimeezber.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ornek.kelimeezber.ui.viewmodel.QuizUiState

private val CorrectGreen = Color(0xFF2E7D32)
private val WrongRed = Color(0xFFC62828)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    state: QuizUiState,
    onBackHome: () -> Unit,
    onSpeakWord: (String) -> Unit,
    onSelectOption: (String) -> Unit,
    onNextQuestion: () -> Unit,
    onStartWrongOnlyQuiz: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${state.folderName} - Test", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackHome) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Çıkış")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sayaçlar: Kalan soru sayısı ve tıklanabilir Yanlış sayısı
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            "Kalan Soru: ${state.remainingUniqueCount}",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = state.wrongWordIds.isNotEmpty()) {
                            onStartWrongOnlyQuiz()
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Yanlış: ${state.wrongAttemptsCount} (Tıkla: Yanlışları Çöz)",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (state.isCompleted) {
                // Test Sonu Özeti
                val firstTryRate = if (state.initialTotalCount > 0) {
                    (state.firstTryCorrectCount * 100) / state.initialTotalCount
                } else 100

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Tebrikler! Tüm Sorular Doğru Cevaplandı",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text("Toplam Benzersiz Soru: ${state.initialTotalCount}")
                        Text("Toplam Yanlış Deneme: ${state.wrongAttemptsCount}")
                        Text("İlk Denemede Doğru Oranı: %$firstTryRate (${state.firstTryCorrectCount}/${state.initialTotalCount})")

                        if (state.wrongWordIds.isNotEmpty()) {
                            Button(
                                onClick = onStartWrongOnlyQuiz,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Yanlışları Çöz (${state.wrongWordIds.size} Kelime)")
                            }
                        }

                        OutlinedButton(
                            onClick = onBackHome,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ana Ekrana Dön")
                        }
                    }
                }
            } else {
                val question = state.currentQuestion ?: return@Column

                // Soru Kartı (İngilizce kelime + dinle düğmesi)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (question.isRetry) {
                                Text(
                                    "Tekrar Sorusu (Önceki Yanlış)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = question.english,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (question.pronunciation.isNotBlank()) {
                                Text(
                                    text = "(${question.pronunciation})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FilledTonalIconButton(onClick = { onSpeakWord(question.english) }) {
                            Icon(Icons.Default.VolumeUp, contentDescription = "Dinle")
                        }
                    }
                }

                // 4 Şık
                question.options.forEach { option ->
                    val isSelected = state.selectedOption == option
                    val isCorrectOption = option.equals(question.correctTurkish, ignoreCase = true)

                    val containerColor = when {
                        !state.isAnswered -> MaterialTheme.colorScheme.surface
                        isCorrectOption -> CorrectGreen.copy(alpha = 0.18f)
                        isSelected && !isCorrectOption -> WrongRed.copy(alpha = 0.18f)
                        else -> MaterialTheme.colorScheme.surface
                    }

                    val borderColor = when {
                        !state.isAnswered -> MaterialTheme.colorScheme.outline
                        isCorrectOption -> CorrectGreen
                        isSelected && !isCorrectOption -> WrongRed
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }

                    OutlinedCard(
                        onClick = { onSelectOption(option) },
                        enabled = !state.isAnswered,
                        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
                        border = BorderStroke(2.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = option,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                if (state.isAnswered) {
                    Button(
                        onClick = onNextQuestion,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sonraki")
                    }
                }
            }
        }
    }
}
