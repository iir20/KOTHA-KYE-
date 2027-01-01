package com.example.data

import android.content.Context
import com.example.asr.TinyAsrEngine
import com.example.data.db.KothaKeyDatabase

/**
 * Lightweight manual DI container shared across MainActivity and KothaKeyImeService.
 * Strictly local — zero network clients, zero analytics, zero cloud APIs.
 */
class KothaKeyContainer private constructor(context: Context) {
    private val appContext = context.applicationContext
    val database: KothaKeyDatabase = KothaKeyDatabase.getInstance(appContext)
    val dictionaryRepository: DictionaryRepository = DictionaryRepository(database.dictionaryDao())
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val tinyAsrEngine: TinyAsrEngine = TinyAsrEngine(appContext)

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
