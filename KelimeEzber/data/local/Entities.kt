package com.ornek.kelimeezber.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Klasör tablosu: id, ad, oluşturulma tarihi.
 */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Klasör listesinde kelime sayısını doğrudan göstermek için kullanılan özet model.
 */
data class FolderWithCount(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val wordCount: Int
)

/**
 * Kelime tablosu: id, klasörId, İngilizce kelime, Türkçe okunuşu, Türkçe anlamı, eklenme tarihi.
 * Klasör silindiğinde (CASCADE) içindeki tüm kelimeler otomatik olarak silinir.
 */
@Entity(
    tableName = "words",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["folderId"])]
)
data class WordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val folderId: Long,
    val english: String,
    val pronunciation: String,
    val turkish: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    /**
     * İstenen biçim: İngilizce kelime (Türkçe okunuşu) – Türkçe anlamı
     * Örnek: apple (epıl) – elma
     */
    val formattedDisplay: String
        get() = if (pronunciation.isNotBlank()) {
            "$english ($pronunciation) – $turkish"
        } else {
            "$english – $turkish"
        }
}
