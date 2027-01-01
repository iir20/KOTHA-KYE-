package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DictionaryWord::class], version = 1, exportSchema = false)
abstract class KothaKeyDatabase : RoomDatabase() {
    abstract fun dictionaryDao(): DictionaryDao

    companion object {
        @Volatile
        private var instance: KothaKeyDatabase? = null

        fun getInstance(context: Context): KothaKeyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KothaKeyDatabase::class.java,
                    "kothakey_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
