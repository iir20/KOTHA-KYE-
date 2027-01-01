package com.example.data

import com.example.data.db.DictionaryDao
import com.example.data.db.DictionaryWord
import kotlinx.coroutines.flow.Flow

class DictionaryRepository(private val dao: DictionaryDao) {
    val allWords: Flow<List<DictionaryWord>> = dao.observeAll()

    suspend fun seedDefaultsIfEmpty() {
        if (dao.count() == 0) {
            dao.insertAll(DEFAULT_SEED_WORDS)
        }
    }

    suspend fun addWord(word: String, shortcut: String, category: String) {
        val cleaned = word.trim()
        if (cleaned.isEmpty()) return
        dao.insert(
            DictionaryWord(
                word = cleaned,
                shortcut = shortcut.trim().lowercase(),
                category = category.ifBlank { "শব্দ" },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateWord(existing: DictionaryWord, newWord: String, newShortcut: String, newCategory: String) {
        val cleaned = newWord.trim()
        if (cleaned.isEmpty()) return
        dao.update(
            existing.copy(
                word = cleaned,
                shortcut = newShortcut.trim().lowercase(),
                category = newCategory.ifBlank { "শব্দ" },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteById(id: Int) = dao.deleteById(id)

    suspend fun recordUsage(word: String) = dao.incrementUsage(word.trim())

    suspend fun clearAll() = dao.clearAll()

    companion object {
        val DEFAULT_SEED_WORDS = listOf(
            DictionaryWord(word = "রাতুল", shortcut = "ratul", category = "নাম", usageCount = 5),
            DictionaryWord(word = "জামগড়া", shortcut = "jamgora", category = "স্থান", usageCount = 4),
            DictionaryWord(word = "আশুলিয়া", shortcut = "ashulia", category = "স্থান", usageCount = 4),
            DictionaryWord(word = "সাভার", shortcut = "savar", category = "স্থান", usageCount = 4)
        )
    }
}
