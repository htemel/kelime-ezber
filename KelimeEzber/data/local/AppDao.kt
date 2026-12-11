package com.ornek.kelimeezber.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // --- KLASÖR İŞLEMLERİ ---

    @Query(
        """
        SELECT f.id, f.name, f.createdAt, COUNT(w.id) AS wordCount
        FROM folders f
        LEFT JOIN words w ON f.id = w.folderId
        GROUP BY f.id
        ORDER BY f.createdAt DESC
        """
    )
    fun getFoldersWithWordCount(): Flow<List<FolderWithCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Delete
    suspend fun deleteFolder(folder: FolderEntity)

    @Query("SELECT * FROM folders WHERE id = :folderId LIMIT 1")
    suspend fun getFolderById(folderId: Long): FolderEntity?

    // --- KELİME İŞLEMLERİ ---

    @Query("SELECT * FROM words WHERE folderId = :folderId ORDER BY english COLLATE NOCASE ASC")
    fun getWordsByFolder(folderId: Long): Flow<List<WordEntity>>

    @Query("SELECT * FROM words WHERE folderId = :folderId")
    suspend fun getWordsByFolderOnce(folderId: Long): List<WordEntity>

    /**
     * Aynı klasörde aynı İngilizce kelimenin (büyük/küçük harf duyarsız) olup olmadığını kontrol eder.
     * Düzenleme sırasında mevcut kelimenin kendi ID'sini hariç tutmak için excludeId kullanılır.
     */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM words 
            WHERE folderId = :folderId 
              AND LOWER(TRIM(english)) = LOWER(TRIM(:english))
              AND id != :excludeId
        )
        """
    )
    suspend fun isWordExistsInFolder(
        folderId: Long,
        english: String,
        excludeId: Long = -1L
    ): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWord(word: WordEntity): Long

    @Update
    suspend fun updateWord(word: WordEntity)

    @Delete
    suspend fun deleteWord(word: WordEntity)
}
