package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clipboard_items")
data class ClipboardItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val text: String,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val itemType: String = TYPE_TEXT,
    val imagePath: String? = null,
    val mimeType: String? = null,
    val sourceLabel: String? = null
) {
    val isImage: Boolean get() = itemType == TYPE_IMAGE && !imagePath.isNullOrBlank()

    companion object {
        const val TYPE_TEXT = "TEXT"
        const val TYPE_IMAGE = "IMAGE"
    }
}
