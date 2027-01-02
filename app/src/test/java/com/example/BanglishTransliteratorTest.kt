package com.example

import com.example.text.BanglishTransliterator
import com.example.text.SuggestionLanguageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BanglishTransliteratorTest {

    @Test
    fun lexiconWordsAndSpellings_transliterateAccurately() {
        assertEquals("আমি", BanglishTransliterator.transliterate("ami"))
        assertEquals("তুমি", BanglishTransliterator.transliterate("tumi"))
        assertEquals("কেমন", BanglishTransliterator.transliterate("kemon"))
        assertEquals("আছো", BanglishTransliterator.transliterate("acho"))
        assertEquals("ভালো", BanglishTransliterator.transliterate("valo"))
        assertEquals("ভালো", BanglishTransliterator.transliterate("bhalo"))
        assertEquals("ধন্যবাদ", BanglishTransliterator.transliterate("dhonnobad"))
        assertEquals("যাচ্ছি", BanglishTransliterator.transliterate("jacchi"))
        assertEquals("হচ্ছে", BanglishTransliterator.transliterate("hocche"))
        assertEquals("বাংলা", BanglishTransliterator.transliterate("bangla"))
        assertEquals("খুব", BanglishTransliterator.transliterate("khub"))
        assertEquals("শুনছি", BanglishTransliterator.transliterate("sunchi"))
    }

    @Test
    fun unseenPhoneticWords_handleDigraphsAndConjuncts() {
        val kh = BanglishTransliterator.transliterate("khoti")
        assertTrue("Expected খ in 'khoti' -> $kh", kh.startsWith("খ"))

        val ksh = BanglishTransliterator.transliterate("kshoti")
        assertTrue("Expected ক্ষ in 'kshoti' -> $ksh", ksh.startsWith("ক্ষ"))

        val bh = BanglishTransliterator.transliterate("bhat")
        assertEquals("ভাত", bh)

        val dh = BanglishTransliterator.transliterate("dhan")
        assertEquals("ধান", dh)
    }

    @Test
    fun mixedSentence_preservesIntentionalEnglishWords() {
        val converted = BanglishTransliterator.transliterateMixedSentence("ami kal office jabo")
        assertTrue("Must contain আমি: $converted", converted.contains("আমি"))
        assertTrue("Must contain কাল: $converted", converted.contains("কাল"))
        assertTrue("Must preserve 'office' untouched: $converted", converted.contains("office"))
        assertTrue("Must contain যাবো: $converted", converted.contains("যাবো"))
    }

    @Test
    fun rawTokens_urlsEmailsMentionsHashtagsCodeNumbers_arePreserved() {
        val preserved = listOf(
            "https://example.com",
            "www.kothakey.org",
            "user@example.com",
            "@kothakey",
            "#bangla",
            "camelCaseVar",
            "12345",
            "item_v2"
        )
        preserved.forEach { token ->
            assertTrue("Expected shouldPreserveRaw($token) == true", BanglishTransliterator.shouldPreserveRaw(token))
            assertEquals("Token must not be mutated: $token", token, BanglishTransliterator.transliterate(token))
        }
    }

    @Test
    fun suggestionBar_banglishOffersOriginalAndAutoAcceptsConfidentLexicon() {
        val bar = BanglishTransliterator.buildSuggestionBar(
            currentWord = "ami",
            previousWord = "",
            mode = SuggestionLanguageMode.BANGLISH,
            dictionaryWords = emptyList(),
            autoConvertBanglish = true
        )
        assertTrue(bar.items.size in 2..3)
        assertEquals("ami", bar.items[0].text)
        assertTrue(bar.items[0].isOriginal)
        assertEquals("আমি", bar.items[1].text)
        assertEquals("আমি", bar.autoAcceptCandidate)
    }

    @Test
    fun suggestionBar_intentionalEnglishWord_neverAutoConverts() {
        val bar = BanglishTransliterator.buildSuggestionBar(
            currentWord = "office",
            previousWord = "আমি",
            mode = SuggestionLanguageMode.BANGLISH,
            dictionaryWords = emptyList(),
            autoConvertBanglish = true
        )
        assertNull("Intentional English word 'office' must NOT auto-convert", bar.autoAcceptCandidate)
        assertEquals("office", bar.items[0].text)
    }

    @Test
    fun suggestionBar_englishContraction_suggestsAndAutoAccepts() {
        val bar = BanglishTransliterator.buildSuggestionBar(
            currentWord = "dont",
            previousWord = "I",
            mode = SuggestionLanguageMode.ENGLISH,
            dictionaryWords = emptyList()
        )
        assertEquals("don't", bar.autoAcceptCandidate)
        assertTrue(bar.plainTexts.contains("don't"))
    }

    @Test
    fun suggestionBar_banglaNextWordBigram_afterAmi() {
        val bar = BanglishTransliterator.buildSuggestionBar(
            currentWord = "",
            previousWord = "আমি",
            mode = SuggestionLanguageMode.BANGLA,
            dictionaryWords = emptyList()
        )
        assertEquals(3, bar.items.size)
        assertTrue("Expected bigram like ভালো after আমি: ${bar.plainTexts}", bar.plainTexts.contains("ভালো"))
    }

    @Test
    fun suggestionBar_respectsUserPreferredConversion() {
        val bar = BanglishTransliterator.buildSuggestionBar(
            currentWord = "ki",
            previousWord = "",
            mode = SuggestionLanguageMode.BANGLISH,
            dictionaryWords = emptyList(),
            userPreferredConversions = mapOf("ki" to "কী"),
            autoConvertBanglish = true
        )
        assertEquals("কী", bar.autoAcceptCandidate)
        assertEquals("কী", bar.items[1].text)
    }

    @Test
    fun allRequiredFluentBanglishPhrases_convertNaturally() {
        assertEquals("বুঝলাম", BanglishTransliterator.transliterate("bujhlam"))
        assertEquals("পারবো না", BanglishTransliterator.transliterate("parbona"))
        assertEquals("বাসায়", BanglishTransliterator.transliterate("bashay"))
        assertEquals("বাসায়", BanglishTransliterator.transliterate("basay"))
        assertEquals("ভালো", BanglishTransliterator.transliterate("falo"))
        assertEquals("যাবো", BanglishTransliterator.transliterate("zabo"))

        assertEquals(
            "আমি তুমি কেমন আছো",
            BanglishTransliterator.transliterateMixedSentence("ami tumi kemon acho")
        )
        assertEquals(
            "পারবো না",
            BanglishTransliterator.transliterateMixedSentence("parbo na")
        )
        assertEquals(
            "এখন যাবো",
            BanglishTransliterator.transliterateMixedSentence("ekhon jabo")
        )
        assertEquals(
            "বাসায় আছি",
            BanglishTransliterator.transliterateMixedSentence("bashay achi")
        )
        assertEquals(
            "অফিসে মিটিং আছে",
            BanglishTransliterator.transliterateMixedSentence("office e meeting ache")
        )
    }

    @Test
    fun contextualNextWordBigrams_coverEverydayFollowUps() {
        val afterKemon = BanglishTransliterator.buildSuggestionBar("", "কেমন", SuggestionLanguageMode.BANGLISH, emptyList())
        assertEquals("আছো", afterKemon.items.first().text)

        val afterParbo = BanglishTransliterator.buildSuggestionBar("", "পারবো", SuggestionLanguageMode.BANGLISH, emptyList())
        assertEquals("না", afterParbo.items.first().text)

        val afterEkhon = BanglishTransliterator.buildSuggestionBar("", "এখন", SuggestionLanguageMode.BANGLISH, emptyList())
        assertEquals("যাবো", afterEkhon.items.first().text)

        val afterBashay = BanglishTransliterator.buildSuggestionBar("", "বাসায়", SuggestionLanguageMode.BANGLISH, emptyList())
        assertEquals("আছি", afterBashay.items.first().text)
    }
}
