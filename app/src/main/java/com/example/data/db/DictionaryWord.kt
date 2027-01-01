package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "dictionary_words",
    indices = [Index(value = ["word"], unique = true)]
)
data class DictionaryWord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val word: String,
    val shortcut: String = "",
    val category: String = "শব্দ",
    val usageCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)
