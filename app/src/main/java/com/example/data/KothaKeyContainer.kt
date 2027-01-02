package com.example.data

import android.content.Context
import com.example.asr.TinyAsrEngine
import com.example.data.db.KothaKeyDatabase

class KothaKeyContainer private constructor(context: Context) {
    private val appContext = context.applicationContext
    val database: KothaKeyDatabase = KothaKeyDatabase.getInstance(appContext)
    val dictionaryRepository: DictionaryRepository = DictionaryRepository(database.dictionaryDao())
    val clipboardRepository: ClipboardRepository = ClipboardRepository(database.clipboardDao(), appContext)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val tinyAsrEngine: TinyAsrEngine = TinyAsrEngine(appContext)

    @Volatile
    var lastKeyCommitLatencyUs: Long = 0L

    @Volatile
    var lastSuggestionLatencyMs: Long = 0L

    companion object {
        @Volatile
        private var instance: KothaKeyContainer? = null

        fun getInstance(context: Context): KothaKeyContainer {
            return instance ?: synchronized(this) {
                instance ?: KothaKeyContainer(context).also { instance = it }
            }
        }
    }
}
