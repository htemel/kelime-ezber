package com.ornek.kelimeezber.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ornek.kelimeezber.data.local.FolderWithCount

private enum class ActionMode {
    ADD_WORDS,
    START_QUIZ,
    START_MATCHING
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    folders: List<FolderWithCount>,
    onOpenFolder: (FolderWithCount) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (Long, String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onNavigateAddWords: (FolderWithCount) -> Unit,
    onStartQuiz: (FolderWithCount, Int) -> Unit,
    onStartMatching: (FolderWithCount, Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var folderToRename by remember { mutableStateOf<FolderWithCount?>(null) }
    var folderToDelete by remember { mutableStateOf<FolderWithCount?>(null) }

    var pendingActionMode by remember { mutableStateOf<ActionMode?>(null) }
    var selectedFolderForCount by remember { mutableStateOf<FolderWithCount?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("İngilizce Kelime Öğren", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "Yeni Klasör")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Yeni Klasör") }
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
            // Ana Aksiyon Butonları: "Kelime Ekle", "Testi Başlat", "Eşleştirme Oyunu"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (folders.isEmpty()) onShowMessage("Önce bir klasör oluşturun.")
                        else pendingActionMode = ActionMode.ADD_WORDS
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Kelime Ekle")
                }

                Button(
                    onClick = {
                        if (folders.isEmpty()) onShowMessage("Önce bir klasör oluşturun.")
                        else pendingActionMode = ActionMode.START_QUIZ
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Testi Başlat")
                }
            }

            OutlinedButton(
                onClick = {
                    if (folders.isEmpty()) onShowMessage("Önce bir klasör oluşturun.")
                    else pendingActionMode = ActionMode.START_MATCHING
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CompareArrows, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Eşleştirme Oyunu")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "Klasörlerim (${folders.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            if (folders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Henüz klasör yok. Sağ alttaki 'Yeni Klasör' düğmesiyle başlayın.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(folders, key = { it.id }) { folder ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenFolder(folder) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${folder.wordCount} kelime",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { folderToRename = folder }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Yeniden Adlandır")
                                }
                                IconButton(onClick = { folderToDelete = folder }) {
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

    // 1. Yeni Klasör Oluşturma Diyaloğu
    if (showCreateDialog) {
        var name by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Yeni Klasör Oluştur") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Klasör Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateFolder(name)
                    showCreateDialog = false
                }) { Text("Oluştur") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("İptal") }
            }
        )
    }

    // 2. Klasör Yeniden Adlandırma Diyaloğu
    folderToRename?.let { folder ->
        var newName by rememberSaveable(folder.id) { mutableStateOf(folder.name) }
        AlertDialog(
            onDismissRequest = { folderToRename = null },
            title = { Text("Klasörü Yeniden Adlandır") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Yeni Klasör Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameFolder(folder.id, newName)
                    folderToRename = null
                }) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { folderToRename = null }) { Text("İptal") }
            }
        )
    }

    // 3. Klasör Silme Onay Penceresi
    folderToDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text("Klasörü Sil") },
            text = {
                Text("'${folder.name}' klasörünü ve içindeki ${folder.wordCount} kelimeyi kalıcı olarak silmek istediğinize emin misiniz?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFolder(folder.id)
                        folderToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Evet, Sil") }
            },
            dismissButton = {
                TextButton(onClick = { folderToDelete = null }) { Text("İptal") }
            }
        )
    }

    // 4. Klasör Seçim Diyaloğu (Kelime Ekle / Test / Eşleştirme için)
    pendingActionMode?.let { mode ->
        AlertDialog(
            onDismissRequest = { pendingActionMode = null },
            title = {
                Text(
                    when (mode) {
                        ActionMode.ADD_WORDS -> "Kelime Eklenecek Klasörü Seçin"
                        ActionMode.START_QUIZ -> "Test İçin Klasör Seçin"
                        ActionMode.START_MATCHING -> "Eşleştirme İçin Klasör Seçin"
                    }
                )
            },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when (mode) {
                                        ActionMode.ADD_WORDS -> {
                                            pendingActionMode = null
                                            onNavigateAddWords(folder)
                                        }
                                        ActionMode.START_QUIZ -> {
                                            if (folder.wordCount < 4) {
                                                onShowMessage("Test başlatmak için klasörde en az 4 kelime olmalıdır (Mevcut: ${folder.wordCount}).")
                                            } else {
                                                selectedFolderForCount = folder
                                            }
                                        }
                                        ActionMode.START_MATCHING -> {
                                            if (folder.wordCount < 1) {
                                                onShowMessage("Bu klasörde henüz kelime bulunmuyor.")
                                            } else {
                                                selectedFolderForCount = folder
                                            }
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(folder.name, fontWeight = FontWeight.Medium)
                                Text("${folder.wordCount} kelime")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingActionMode = null }) { Text("Kapat") }
            }
        )
    }

    // 5. Soru / Kelime Sayısı Giriş Diyaloğu
    val activeFolder = selectedFolderForCount
    val activeMode = pendingActionMode
    if (activeFolder != null && (activeMode == ActionMode.START_QUIZ || activeMode == ActionMode.START_MATCHING)) {
        var countText by rememberSaveable(activeFolder.id) {
            mutableStateOf(activeFolder.wordCount.toString())
        }
        val promptQuestion = if (activeMode == ActionMode.START_QUIZ) {
            "Bu klasörden kaç soru çözmek istersin? (En fazla: ${activeFolder.wordCount})"
        } else {
            "Kaç kelime ile eşleştirme yapmak istersin? (En fazla: ${activeFolder.wordCount})"
        }

        AlertDialog(
            onDismissRequest = {
                selectedFolderForCount = null
                pendingActionMode = null
            },
            title = { Text(activeFolder.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(promptQuestion)
                    OutlinedTextField(
                        value = countText,
                        onValueChange = { countText = it.filter { ch -> ch.isDigit() } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        label = { Text("Adet") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val requested = countText.toIntOrNull() ?: activeFolder.wordCount
                    selectedFolderForCount = null
                    pendingActionMode = null
                    if (activeMode == ActionMode.START_QUIZ) {
                        onStartQuiz(activeFolder, requested)
                    } else {
                        onStartMatching(activeFolder, requested)
                    }
                }) {
                    Text("Başlat")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    selectedFolderForCount = null
                    pendingActionMode = null
                }) { Text("İptal") }
            }
        )
    }
}
