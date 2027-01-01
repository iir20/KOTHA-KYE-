package com.example.data

import com.example.data.db.ClipboardDao
import com.example.data.db.ClipboardItem
import kotlinx.coroutines.flow.Flow

/**
 * Pure local clipboard history repository.
 * Pinned clips survive app/phone restarts and auto-clear pruning.
 */
class ClipboardRepository(private val dao: ClipboardDao) {
    val items: Flow<List<ClipboardItem>> = dao.observeAll()

    suspend fun saveClip(rawText: String, maxItems: Int, autoClearHours: Int) {
        val cleaned = rawText.take(MAX_CLIP_LENGTH)
        if (cleaned.isBlank()) return
        val now = System.currentTimeMillis()
        val existing = dao.findByText(cleaned)
        if (existing != null) {
            dao.touch(existing.id, now)
        } else {
            dao.insert(ClipboardItem(text = cleaned, isPinned = false, createdAt = now))
        }
        prune(maxItems, autoClearHours, now)
    }

    suspend fun getPinnedClips(): List<ClipboardItem> = dao.getPinned()

    suspend fun restorePinnedClips(texts: List<String>) {
        val now = System.currentTimeMillis()
        texts.forEach { text ->
            val cleaned = text.take(MAX_CLIP_LENGTH)
            if (cleaned.isNotBlank() && dao.findByText(cleaned) == null) {
                dao.insert(ClipboardItem(text = cleaned, isPinned = true, createdAt = now))
            }
        }
    }

    suspend fun togglePin(item: ClipboardItem) {
        dao.setPinned(item.id, !item.isPinned)
    }

    suspend fun deleteById(id: Int) = dao.deleteById(id)

    suspend fun clearUnpinned() = dao.clearUnpinned()

    suspend fun clearAll() = dao.clearAll()

    suspend fun prune(maxItems: Int, autoClearHours: Int, nowMs: Long = System.currentTimeMillis()) {
        if (autoClearHours > 0) {
            val cutoff = nowMs - autoClearHours * 3_600_000L
            dao.deleteUnpinnedOlderThan(cutoff)
        }
        if (maxItems > 0) {
            dao.trimUnpinned(maxItems)
        }
    }

    companion object {
        const val MAX_CLIP_LENGTH = 50_000
    }
}
