package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DictionaryWord::class, ClipboardItem::class],
    version = 3,
    exportSchema = false
)
abstract class KothaKeyDatabase : RoomDatabase() {
    abstract fun dictionaryDao(): DictionaryDao
    abstract fun clipboardDao(): ClipboardDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `clipboard_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `text` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `clipboard_items` ADD COLUMN `itemType` TEXT NOT NULL DEFAULT 'TEXT'")
                db.execSQL("ALTER TABLE `clipboard_items` ADD COLUMN `imagePath` TEXT")
                db.execSQL("ALTER TABLE `clipboard_items` ADD COLUMN `mimeType` TEXT")
                db.execSQL("ALTER TABLE `clipboard_items` ADD COLUMN `sourceLabel` TEXT")
            }
        }

        @Volatile
        private var instance: KothaKeyDatabase? = null

        fun getInstance(context: Context): KothaKeyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KothaKeyDatabase::class.java,
                    "kothakey_local.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
        }
    }
}
