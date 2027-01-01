package com.example

import com.example.data.EnglishWordMode
import com.example.data.NumberFormatMode
import com.example.data.db.DictionaryWord
import com.example.text.BanglaTextProcessor
import com.example.text.ProcessedUtterance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BanglaTextProcessorTest {

    @Test
    fun punctuationCommandsAreConverted() {
        val result = BanglaTextProcessor.processDictation(
            rawTranscript = "আমি ভালো আছি কমা তুমি কেমন আছো প্রশ্নবোধক চিহ্ন নতুন লাইন ধন্যবাদ দাঁড়ি",
            autoPunctuation = true,
            autoSpaceAfterDictation = false,
            numberFormatMode = NumberFormatMode.WORDS,
            englishWordMode = EnglishWordMode.KEEP_ENGLISH
        )
        assertTrue(result is ProcessedUtterance.CommitText)
        assertEquals("আমি ভালো আছি, তুমি কেমন আছো?\nধন্যবাদ।", (result as ProcessedUtterance.CommitText).text)
    }

    @Test
    fun editingCommandsTriggerSafeActions() {
        assertEquals(
            ProcessedUtterance.DeleteLastWord,
            BanglaTextProcessor.processDictation(
                "শেষ শব্দটা মুছো", true, true, NumberFormatMode.WORDS, EnglishWordMode.KEEP_ENGLISH
            )
        )
        assertEquals(
            ProcessedUtterance.DeleteLastLine,
            BanglaTextProcessor.processDictation(
                "শেষ লাইনটা মুছো।", true, true, NumberFormatMode.WORDS, EnglishWordMode.KEEP_ENGLISH
            )
        )
        assertEquals(
            ProcessedUtterance.RequestClearConfirmation,
            BanglaTextProcessor.processDictation(
                "সব মুছে ফেলো", true, true, NumberFormatMode.WORDS, EnglishWordMode.KEEP_ENGLISH
            )
        )
    }

    @Test
    fun numberFormattingConvertsToBanglaAndEnglishDigits() {
        val bn = BanglaTextProcessor.applyNumberFormatting("আমি পাঁচ মিনিটে আসছি", NumberFormatMode.BANGLA_DIGITS)
        assertEquals("আমি ৫ মিনিটে আসছি", bn)

        val en = BanglaTextProcessor.applyNumberFormatting("আমি পাঁচ মিনিটে আসছি", NumberFormatMode.ENGLISH_DIGITS)
        assertEquals("আমি 5 মিনিটে আসছি", en)
    }

    @Test
    fun englishWordModeRespectsPreference() {
        val kept = BanglaTextProcessor.applyEnglishWordMode(
            "আজকের ফেসবুক আর meeting খুব ভালো ছিল",
            EnglishWordMode.KEEP_ENGLISH
        )
        assertEquals("আজকের Facebook আর meeting খুব ভালো ছিল", kept)

        val converted = BanglaTextProcessor.applyEnglishWordMode(
            "আজকের WhatsApp meeting আছে",
            EnglishWordMode.CONVERT_BANGLA
        )
        assertEquals("আজকের হোয়াটসঅ্যাপ মিটিং আছে", converted)
    }

    @Test
    fun dictionarySuggestionsPrioritizeShortcutsAndSeedWords() {
        val dict = listOf(
            DictionaryWord(1, "রাতুল", "ratul", "নাম", 5),
            DictionaryWord(2, "জামগড়া", "jamgora", "স্থান", 4),
            DictionaryWord(3, "আশুলিয়া", "ashulia", "স্থান", 4),
            DictionaryWord(4, "সাভার", "savar", "স্থান", 4)
        )
        val suggestions = BanglaTextProcessor.getSuggestions(
            currentWord = "rat",
            isBanglishMode = true,
            dictionaryWords = dict,
            lastDictatedSentence = ""
        )
        assertTrue(suggestions.contains("রাতুল"))

        val defaultSuggestions = BanglaTextProcessor.getSuggestions(
            currentWord = "",
            isBanglishMode = false,
            dictionaryWords = dict,
            lastDictatedSentence = "আমি সাভার যাচ্ছি।"
        )
        assertEquals("আমি সাভার যাচ্ছি।", defaultSuggestions.first())
    }
}
