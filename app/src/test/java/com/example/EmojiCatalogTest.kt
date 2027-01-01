package com.example

import com.example.emoji.EmojiCatalog
import com.example.emoji.EmojiCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiCatalogTest {

    @Test
    fun catalogHasTenCategories() {
        assertEquals(10, EmojiCategory.entries.size)
        EmojiCategory.entries.filter { it != EmojiCategory.RECENT }.forEach { category ->
            assertTrue("Expected entries in $category", EmojiCatalog.getEntriesForCategory(category, emptyList()).isNotEmpty())
        }
    }

    @Test
    fun searchesEnglishBanglaAndBanglishKeywords() {
        assertTrue(EmojiCatalog.search("love").any { it.char == "❤️" })
        assertTrue(EmojiCatalog.search("হাসি").any { it.char == "😀" })
        assertTrue(EmojiCatalog.search("hashi").any { it.char == "😂" })
        assertTrue(EmojiCatalog.search("cha").any { it.char == "☕" })
        assertTrue(EmojiCatalog.search("bd").any { it.char == "🇧🇩" })
    }

    @Test
    fun handEmojisProvideSkinToneVariants() {
        val thumbs = EmojiCatalog.byCategory[EmojiCategory.PEOPLE]!!.first { it.char == "👍" }
        assertEquals(6, thumbs.skinToneVariants.size)
    }

    @Test
    fun recentCategoryPreservesUserOrder() {
        val recent = listOf("🔥", "🇧🇩", "☕")
        val resolved = EmojiCatalog.getEntriesForCategory(EmojiCategory.RECENT, recent).map { it.char }
        assertEquals(recent, resolved)
    }
}
