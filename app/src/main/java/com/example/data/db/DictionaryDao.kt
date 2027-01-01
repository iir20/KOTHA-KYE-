package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DictionaryDao {
    @Query("SELECT * FROM dictionary_words ORDER BY usageCount DESC, updatedAt DESC")
    fun observeAll(): Flow<List<DictionaryWord>>

    @Query("SELECT COUNT(*) FROM dictionary_words")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(word: DictionaryWord)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(words: List<DictionaryWord>)

    @Update
    suspend fun update(word: DictionaryWord)

    @Delete
    suspend fun delete(word: DictionaryWord)

    @Query("DELETE FROM dictionary_words WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("UPDATE dictionary_words SET usageCount = usageCount + 1, updatedAt = :now WHERE word = :word")
    suspend fun incrementUsage(word: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM dictionary_words")
    suspend fun clearAll()
}
