package com.ornek.kelimeezber.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ornek.kelimeezber.data.local.WordEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(
    folderId: Long,
    folderName: String,
    words: List<WordEntity>,
    searchQuery: String,
    sortAscending: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onToggleSort: () -> Unit,
    onBack: () -> Unit,
    onNavigateAddWords: () -> Unit,
    onSpeakWord: (String) -> Unit,
    onUpdateWord: (WordEntity, String, String, String) -> Unit,
    onDeleteWord: (WordEntity) -> Unit
) {
    var wordToEdit by remember { mutableStateOf<WordEntity?>(null) }

    val filteredWords = remember(words, searchQuery, sortAscending) {
        val queried = if (searchQuery.isBlank()) {
            words
        } else {
            val q = searchQuery.trim().lowercase()
            words.filter {
                it.english.lowercase().contains(q) ||
                    it.pronunciation.lowercase().contains(q) ||
                    it.turkish.lowercase().contains(q)
            }
        }
        if (sortAscending) {
            queried.sortedBy { it.english.lowercase() }
        } else {
            queried.sortedByDescending { it.english.lowercase() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(folderName, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Toplam ${words.size} kelime",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    IconButton(onClick = onToggleSort) {
                        Icon(
                            Icons.Default.SortByAlpha,
                            contentDescription = if (sortAscending) "A-Z Sıralı" else "Z-A Sıralı"
                        )
                    }
                    IconButton(onClick = onNavigateAddWords) {
                        Icon(Icons.Default.Add, contentDescription = "Kelime Ekle")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNavigateAddWords,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Kelime Ekle") }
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
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Temizle")
                        }
                    }
                },
                label = { Text("Kelime veya anlam ara (${if (sortAscending) "A-Z" else "Z-A"})") },
                singleLine = true
            )

            if (filteredWords.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (words.isEmpty()) "Bu klasörde henüz kelime yok."
                        else "Arama kriterine uygun kelime bulunamadı."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredWords, key = { it.id }) { word ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Dinle simgesi: yalnızca İngilizce kelimeyi TTS ile seslendirir
                                IconButton(onClick = { onSpeakWord(word.english) }) {
                                    Icon(
                                        Icons.Default.VolumeUp,
                                        contentDescription = "Dinle",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = word.formattedDisplay,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp)
                                )
                                IconButton(onClick = { wordToEdit = word }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Düzenle")
                                }
                                IconButton(onClick = { onDeleteWord(word) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Sil",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Kelime Düzenleme Diyaloğu
    wordToEdit?.let { word ->
        var eng by rememberSaveable(word.id) { mutableStateOf(word.english) }
        var pron by rememberSaveable(word.id) { mutableStateOf(word.pronunciation) }
        var tr by rememberSaveable(word.id) { mutableStateOf(word.turkish) }

        AlertDialog(
            onDismissRequest = { wordToEdit = null },
            title = { Text("Kelimeyi Düzenle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = eng,
                        onValueChange = { eng = it },
                        label = { Text("İngilizce Kelime") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pron,
                        onValueChange = { pron = it },
                        label = { Text("Türkçe Okunuşu") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = tr,
                        onValueChange = { tr = it },
                        label = { Text("Türkçe Anlamı") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateWord(word, eng, pron, tr)
                    wordToEdit = null
                }) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { wordToEdit = null }) { Text("İptal") }
            }
        )
    }
}
