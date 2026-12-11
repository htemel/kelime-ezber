package com.ornek.kelimeezber.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.ornek.kelimeezber.ui.viewmodel.MatchingUiState

private val MatchGreen = Color(0xFF2E7D32)
private val MatchRed = Color(0xFFC62828)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchingScreen(
    state: MatchingUiState,
    onBackHome: () -> Unit,
    onSpeakWord: (String) -> Unit,
    onSelectEnglish: (Long) -> Unit,
    onSelectTurkish: (Long) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${state.folderName} - Eşleştirme", fontWeight = FontWeight.Bold) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sürekli görünen sayaçlar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AssistChip(
                    onClick = {},
                    label = { Text("Kalan kelime: ${state.remainingCount}", fontWeight = FontWeight.Bold) }
                )
                AssistChip(
                    onClick = {},
                    label = { Text("Yanlış sayısı: ${state.wrongAttemptsCount}") }
                )
            }

            if (state.isCompleted) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Eşleştirme Tamamlandı!",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text("Toplam Eşleştirilen Kelime: ${state.initialTotalCount}")
                        Text("Toplam Yanlış Eşleştirme Sayısı: ${state.wrongAttemptsCount}")
                        Button(
                            onClick = onBackHome,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ana Ekrana Dön")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Sol Sütun: İngilizce Kelimeler
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text(
                                "İngilizce",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(state.leftEnglishItems, key = { "eng_${it.wordId}" }) { item ->
                            val isSelected = state.selectedEnglishWordId == item.wordId
                            val isFeedbackTarget = state.feedbackPair?.first == item.wordId
                            val borderColor = when {
                                isFeedbackTarget && state.isFeedbackSuccess == true -> MatchGreen
                                isFeedbackTarget && state.isFeedbackSuccess == false -> MatchRed
                                isSelected -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            val bgColor = when {
                                isFeedbackTarget && state.isFeedbackSuccess == true -> MatchGreen.copy(alpha = 0.2f)
                                isFeedbackTarget && state.isFeedbackSuccess == false -> MatchRed.copy(alpha = 0.2f)
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            }

                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectEnglish(item.wordId) },
                                border = BorderStroke(2.dp, borderColor),
                                colors = CardDefaults.outlinedCardColors(containerColor = bgColor)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.text,
                                        modifier = Modifier.weight(1f),
                                        fontWeight = FontWeight.Medium
                                    )
                                    IconButton(
                                        onClick = { onSpeakWord(item.text) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.VolumeUp,
                                            contentDescription = "Dinle",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sağ Sütun: Türkçe Anlamlar
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text(
                                "Türkçe Anlamı",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(state.rightTurkishItems, key = { "tr_${it.wordId}" }) { item ->
                            val isSelected = state.valselectedTurkishWordId == item.wordId
                            val isFeedbackTarget = state.feedbackPair?.second == item.wordId
                            val borderColor = when {
                                isFeedbackTarget && state.isFeedbackSuccess == true -> MatchGreen
                                isFeedbackTarget && state.isFeedbackSuccess == false -> MatchRed
                                isSelected -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            val bgColor = when {
                                isFeedbackTarget && state.isFeedbackSuccess == true -> MatchGreen.copy(alpha = 0.2f)
                                isFeedbackTarget && state.isFeedbackSuccess == false -> MatchRed.copy(alpha = 0.2f)
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            }

                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTurkish(item.wordId) },
                                border = BorderStroke(2.dp, borderColor),
                                colors = CardDefaults.outlinedCardColors(containerColor = bgColor)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = item.text,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
