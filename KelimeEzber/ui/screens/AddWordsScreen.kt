package com.ornek.kelimeezber.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ornek.kelimeezber.domain.parser.InvalidLineItem
import com.ornek.kelimeezber.ui.viewmodel.BulkAddUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWordsScreen(
    folderName: String,
    currentWordCount: Int,
    bulkState: BulkAddUiState,
    onBack: () -> Unit,
    onRawTextChanged: (String) -> Unit,
    onAnalyzeBulk: () -> Unit,
    onFixInvalidLine: (InvalidLineItem, String, String, String) -> Unit,
    onCommitBulk: () -> Unit,
    onAddSingleWord: (String, String, String, () -> Unit) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("$folderName - Kelime Ekle", fontWeight = FontWeight.Bold)
                        val countInfo = if (bulkState.afterCount != null) {
                            "Önceki: ${bulkState.beforeCount} kelime | Güncel: ${bulkState.afterCount} kelime"
                        } else {
                            "Klasördeki mevcut kelime sayısı: $currentWordCount"
                        }
                        Text(countInfo, style = MaterialTheme.typography.labelMedium)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Toplu Yapıştır (100+)") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Tek Tek Ekle") }
                )
            }

            if (selectedTab == 0) {
                BulkPasteTab(
                    bulkState = bulkState,
                    onRawTextChanged = onRawTextChanged,
                    onAnalyzeBulk = onAnalyzeBulk,
                    onFixInvalidLine = onFixInvalidLine,
                    onCommitBulk = onCommitBulk
                )
            } else {
                SingleWordTab(onAddSingleWord = onAddSingleWord)
            }
        }
    }
}

@Composable
private fun BulkPasteTab(
    bulkState: BulkAddUiState,
    onRawTextChanged: (String) -> Unit,
    onAnalyzeBulk: () -> Unit,
    onFixInvalidLine: (InvalidLineItem, String, String, String) -> Unit,
    onCommitBulk: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Her satıra bir kelime gelecek şekilde yapıştırın.\nBiçim: [İngilizceKelime (okunuşu), TürkçeAnlamı]",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = bulkState.rawText,
                onValueChange = onRawTextChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 260.dp),
                placeholder = {
                    Text("[apple (epıl), elma]\n[book (buk), kitap]")
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAnalyzeBulk,
                    enabled = bulkState.rawText.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Satırları Kontrol Et ve Ayrıştır")
                }
                if (bulkState.isParsed && bulkState.validItems.isNotEmpty()) {
                    Button(
                        onClick = onCommitBulk,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("${bulkState.validItems.size} Kelimeyi Kaydet")
                    }
                }
            }
        }

        bulkState.summaryMessage?.let { summary ->
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = summary,
                        modifier = Modifier.padding(12.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (bulkState.isParsed && bulkState.invalidItems.isNotEmpty()) {
            item {
                Text(
                    text = "Hatalı Satırlar (${bulkState.invalidItems.size}) – Düzenleyip Onaylayabilirsiniz:",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
            items(bulkState.invalidItems, key = { it.lineNumber }) { item ->
                var eng by rememberSaveable(item.lineNumber) { mutableStateOf(item.suggestedEnglish) }
                var pron by rememberSaveable(item.lineNumber) { mutableStateOf(item.suggestedPronunciation) }
                var tr by rememberSaveable(item.lineNumber) { mutableStateOf(item.suggestedTurkish) }

                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Satır ${item.lineNumber}: ${item.rawText}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Neden: ${item.reason}",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = eng,
                                onValueChange = { eng = it },
                                label = { Text("İngilizce") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = pron,
                                onValueChange = { pron = it },
                                label = { Text("Okunuş") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tr,
                                onValueChange = { tr = it },
                                label = { Text("Anlam") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = { onFixInvalidLine(item, eng, pron, tr) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Düzelt ve Ekleneceklere Taşı")
                        }
                    }
                }
            }
        }

        if (bulkState.isParsed && bulkState.validItems.isNotEmpty()) {
            item {
                Text(
                    text = "Eklenecek Geçerli Kelimeler (${bulkState.validItems.size}):",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(bulkState.validItems, key = { it.lineNumber }) { valid ->
                Text(
                    text = "• ${valid.english} (${valid.pronunciation}) – ${valid.turkish}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun SingleWordTab(
    onAddSingleWord: (String, String, String, () -> Unit) -> Unit
) {
    var english by rememberSaveable { mutableStateOf("") }
    var pronunciation by rememberSaveable { mutableStateOf("") }
    var turkish by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = english,
            onValueChange = { english = it },
            label = { Text("İngilizce Kelime (Örn: apple)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pronunciation,
            onValueChange = { pronunciation = it },
            label = { Text("Türkçe Okunuşu (Örn: epıl)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = turkish,
            onValueChange = { turkish = it },
            label = { Text("Türkçe Anlamı (Örn: elma)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onAddSingleWord(english, pronunciation, turkish) {
                    english = ""
                    pronunciation = ""
                    turkish = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Kelimeyi Klasöre Ekle")
        }
    }
}
