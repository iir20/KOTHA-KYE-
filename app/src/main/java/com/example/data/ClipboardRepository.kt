package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.db.ClipboardDao
import com.example.data.db.ClipboardItem
import com.example.text.SmartTextTools
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Pure local clipboard history repository supporting BOTH text and copied screenshots/images.
 *
 * - Blocks OTP/PIN/password/bank-card text via [SmartTextTools.isSensitiveClipboardText].
 * - Copies clipboard image URIs into app-private `filesDir/clipboard_images/` (8 MB cap)
 *   with SHA-256 duplicate detection and automatic orphan file cleanup.
 * - Uses zero storage permissions.
 */
class ClipboardRepository(
    private val dao: ClipboardDao,
    private val appContext: Context? = null
) {
    val items: Flow<List<ClipboardItem>> = dao.observeAll()

    suspend fun saveClip(rawText: String, maxItems: Int, autoClearHours: Int): Boolean {
        val cleaned = rawText.take(MAX_CLIP_LENGTH)
        if (cleaned.isBlank()) return false
        if (SmartTextTools.isSensitiveClipboardText(cleaned)) return false
        val now = System.currentTimeMillis()
        val existing = dao.findByText(cleaned)
        if (existing != null) {
            dao.touch(existing.id, now)
        } else {
            dao.insert(ClipboardItem(text = cleaned, isPinned = false, createdAt = now, itemType = ClipboardItem.TYPE_TEXT))
        }
        prune(maxItems, autoClearHours, now)
        return true
    }

    suspend fun saveImageClip(
        uri: Uri,
        mimeType: String,
        sourceLabel: String?,
        maxItems: Int,
        autoClearHours: Int
    ): Boolean {
        val ctx = appContext ?: return false
        val cleanMime = mimeType.lowercase().trim()
        if (cleanMime !in SUPPORTED_IMAGE_MIMES) return false

        return runCatching {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > MAX_IMAGE_BYTES) return false
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: return false

            if (bytes.isEmpty()) return false
            val hash = sha256Hex(bytes)
            val now = System.currentTimeMillis()
            val existing = dao.findImageByHash(hash)
            if (existing != null) {
                dao.touch(existing.id, now)
                prune(maxItems, autoClearHours, now)
                return true
            }

            val dir = File(ctx.filesDir, IMAGE_DIR_NAME).apply { mkdirs() }
            val ext = when (cleanMime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val dest = File(dir, "clip_${hash.take(16)}.$ext")
            FileOutputStream(dest).use { it.write(bytes) }

            dao.insert(
                ClipboardItem(
                    text = hash,
                    isPinned = false,
                    createdAt = now,
                    itemType = ClipboardItem.TYPE_IMAGE,
                    imagePath = dest.absolutePath,
                    mimeType = cleanMime,
                    sourceLabel = sourceLabel?.take(40)
                )
            )
            prune(maxItems, autoClearHours, now)
            true
        }.getOrDefault(false)
    }

    suspend fun getPinnedClips(): List<ClipboardItem> = dao.getPinned()

    suspend fun restorePinnedClips(texts: List<String>) {
        val now = System.currentTimeMillis()
        texts.forEach { text ->
            val cleaned = text.take(MAX_CLIP_LENGTH)
            if (cleaned.isNotBlank() && dao.findByText(cleaned) == null) {
                dao.insert(ClipboardItem(text = cleaned, isPinned = true, createdAt = now, itemType = ClipboardItem.TYPE_TEXT))
            }
        }
    }

    suspend fun togglePin(item: ClipboardItem) {
        dao.setPinned(item.id, !item.isPinned)
    }

    suspend fun deleteById(id: Int) {
        val existing = dao.getById(id)
        dao.deleteById(id)
        if (existing?.imagePath != null) {
            runCatching { File(existing.imagePath).delete() }
        }
    }

    suspend fun clearUnpinned() {
        dao.clearUnpinned()
        cleanupOrphanImages()
    }

    suspend fun clearAll() {
        dao.clearAll()
        cleanupOrphanImages()
    }

    suspend fun prune(maxItems: Int, autoClearHours: Int, nowMs: Long = System.currentTimeMillis()) {
        if (autoClearHours > 0) {
            val cutoff = nowMs - autoClearHours * 3_600_000L
            dao.deleteUnpinnedOlderThan(cutoff)
        }
        if (maxItems > 0) {
            dao.trimUnpinned(maxItems)
        }
        cleanupOrphanImages()
    }

    private suspend fun cleanupOrphanImages() {
        val ctx = appContext ?: return
        runCatching {
            val dir = File(ctx.filesDir, IMAGE_DIR_NAME)
            if (!dir.exists()) return
            val referenced = dao.getAllImagePaths().toSet()
            dir.listFiles()?.forEach { file ->
                if (file.absolutePath !in referenced) file.delete()
            }
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val MAX_CLIP_LENGTH = 50_000
        const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
        const val IMAGE_DIR_NAME = "clipboard_images"
        val SUPPORTED_IMAGE_MIMES = setOf("image/png", "image/jpeg", "image/jpg", "image/webp")
    }
}
