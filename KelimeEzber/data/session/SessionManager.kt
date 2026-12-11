package com.ornek.kelimeezber.data.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "active_session_prefs")

/**
 * Kaydedilebilir oturum türleri: Çoktan Seçmeli Test veya Kelime Eşleştirme Oyunu.
 */
@Serializable
enum class SessionType {
    QUIZ,
    MATCHING
}

/**
 * Testteki tek bir soru öğesinin serileştirilebilir durumu.
 */
@Serializable
data class SavedQuizQuestion(
    val wordId: Long,
    val english: String,
    val pronunciation: String,
    val correctTurkish: String,
    val options: List<String>,
    val isRetry: Boolean = false // Yanlış yapılıp sona eklenen tekrar sorusu mu?
)

/**
 * Hem Çoktan Seçmeli Test hem de Eşleştirme Oyunu için kalıcı oturum modeli.
 */
@Serializable
data class SavedSessionState(
    val type: SessionType,
    val folderId: Long,
    val folderName: String,
    val initialTotalCount: Int,
    val remainingUniqueCount: Int,      // Kalan benzersiz soru/kelime sayısı
    val wrongAttemptsCount: Int,        // Toplam yanlış işaretleme sayısı
    val firstTryCorrectCount: Int = 0,  // İlk denemede doğru bilinenlerin sayısı
    val wrongWordIds: Set<Long> = emptySet(), // Yanlış cevaplanan kelimelerin ID listesi

    // Çoktan Seçmeli Test (QUIZ) için özel alanlar:
    val quizQueue: List<SavedQuizQuestion> = emptyList(),
    val currentQuestionIndex: Int = 0,

    // Eşleştirme Oyunu (MATCHING) için özel alanlar:
    val activeMatchWordIds: List<Long> = emptyList(), // Ekranda henüz eşleşmemiş kelime ID'leri
    val retryMatchWordIds: List<Long> = emptyList()   // Yanlış eşleştirilip sona eklenen kelime ID'leri
)

/**
 * DataStore tabanlı oturum yöneticisi.
 */
class SessionManager(private val context: Context) {

    private val sessionKey = stringPreferencesKey("saved_session_json")
    private val json = Json { ignoreUnknownKeys = true }

    val savedSessionFlow: Flow<SavedSessionState?> = context.dataStore.data.map { prefs ->
        val raw = prefs[sessionKey] ?: return@map null
        runCatching { json.decodeFromString<SavedSessionState>(raw) }.getOrNull()
    }

    suspend fun saveSession(state: SavedSessionState) {
        val encoded = json.encodeToString(state)
        context.dataStore.edit { prefs ->
            prefs[sessionKey] = encoded
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(sessionKey)
        }
    }
}
