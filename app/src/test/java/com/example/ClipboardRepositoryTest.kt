package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ClipboardRepository
import com.example.data.db.KothaKeyDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClipboardRepositoryTest {

    private lateinit var db: KothaKeyDatabase
    private lateinit var repo: ClipboardRepository

    @Before
    fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, KothaKeyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ClipboardRepository(db.clipboardDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun saveDeduplicatesAndPinnedSurvivesClearUnpinnedAndTrim() = runBlocking {
        repo.saveClip("প্রথম ক্লিপ", maxItems = 10, autoClearHours = 0)
        repo.saveClip("প্রথম ক্লিপ", maxItems = 10, autoClearHours = 0)
        repo.saveClip("দ্বিতীয় ক্লিপ", maxItems = 10, autoClearHours = 0)
        repo.saveClip("তৃতীয় ক্লিপ", maxItems = 10, autoClearHours = 0)

        val all = repo.items.first()
        assertEquals(3, all.size)

        val pinTarget = all.first { it.text == "প্রথম ক্লিপ" }
        repo.togglePin(pinTarget)

        repo.prune(maxItems = 1, autoClearHours = 0)
        val afterTrim = repo.items.first()
        assertTrue(afterTrim.any { it.text == "প্রথম ক্লিপ" && it.isPinned })
        assertEquals(2, afterTrim.size) // 1 pinned + 1 unpinned

        repo.clearUnpinned()
        val afterClearUnpinned = repo.items.first()
        assertEquals(1, afterClearUnpinned.size)
        assertEquals("প্রথম ক্লিপ", afterClearUnpinned[0].text)

        repo.deleteById(afterClearUnpinned[0].id)
        assertTrue(repo.items.first().isEmpty())

        repo.restorePinnedClips(listOf("পুনরুদ্ধার ক্লিপ"))
        assertTrue(repo.getPinnedClips().any { it.text == "পুনরুদ্ধার ক্লিপ" })

        repo.clearAll()
        assertTrue(repo.items.first().isEmpty())
    }
}
