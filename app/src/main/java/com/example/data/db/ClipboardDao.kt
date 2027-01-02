package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipboardDao {
    @Query("SELECT * FROM clipboard_items ORDER BY isPinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<ClipboardItem>>

    @Query("SELECT * FROM clipboard_items WHERE isPinned = 1 ORDER BY createdAt DESC")
    suspend fun getPinned(): List<ClipboardItem>

    @Query("SELECT * FROM clipboard_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): ClipboardItem?

    @Query("SELECT * FROM clipboard_items ORDER BY isPinned DESC, createdAt DESC LIMIT 1")
    suspend fun getLatest(): ClipboardItem?

    @Query("SELECT * FROM clipboard_items WHERE itemType = 'TEXT' AND text = :text LIMIT 1")
    suspend fun findByText(text: String): ClipboardItem?

    @Query("SELECT * FROM clipboard_items WHERE itemType = 'IMAGE' AND text = :hash LIMIT 1")
    suspend fun findImageByHash(hash: String): ClipboardItem?

    @Query("SELECT imagePath FROM clipboard_items WHERE imagePath IS NOT NULL")
    suspend fun getAllImagePaths(): List<String>

    @Insert
    suspend fun insert(item: ClipboardItem): Long

    @Query("UPDATE clipboard_items SET createdAt = :now WHERE id = :id")
    suspend fun touch(id: Int, now: Long)

    @Query("UPDATE clipboard_items SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Int, pinned: Boolean)

    @Query("DELETE FROM clipboard_items WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0")
    suspend fun clearUnpinned()

    @Query("DELETE FROM clipboard_items")
    suspend fun clearAll()

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0 AND createdAt < :cutoffMs")
    suspend fun deleteUnpinnedOlderThan(cutoffMs: Long)

    @Query(
        "DELETE FROM clipboard_items WHERE isPinned = 0 AND id NOT IN " +
            "(SELECT id FROM clipboard_items WHERE isPinned = 0 ORDER BY createdAt DESC LIMIT :keepCount)"
    )
    suspend fun trimUnpinned(keepCount: Int)
}
