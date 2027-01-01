package com.example.text

import com.example.data.EnglishWordMode
import com.example.data.NumberFormatMode
import com.example.data.db.DictionaryWord

sealed class ProcessedUtterance {
    data class CommitText(
        val text: String,
        val matchedDictionaryWords: List<String> = emptyList()
    ) : ProcessedUtterance()

    data object DeleteLastWord : ProcessedUtterance()
    data object DeleteLastLine : ProcessedUtterance()
    data object RequestClearConfirmation : ProcessedUtterance()
    data object Empty : ProcessedUtterance()
}

/**
 * Pure local, deterministic rule-based Bangla text intelligence.
 * Contains NO LLM, NO cloud API, and never invents words that were not spoken.
 */
object BanglaTextProcessor {

    private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val punctuationCommands: List<Pair<String, String>> = listOf(
        "প্রশ্নবোধক চিহ্ন" to "?",
        "বিস্ময় চিহ্ন" to "!",
        "বিস্ময় চিহ্ন" to "!",
        "নতুন অনুচ্ছেদ" to "\n\n",
        "নতুন লাইন" to "\n",
        "দাঁড়ি" to "।",
        "দাড়ি" to "।",
        "কমা" to ","
    )

    private val deleteLastWordCommands = setOf(
        "শেষ শব্দটা মুছো",
        "শেষ শব্দ মুছো",
        "শেষ শব্দটা মুছে দাও"
    )

    private val deleteLastLineCommands = setOf(
        "শেষ লাইনটা মুছো",
        "শেষ লাইন মুছো",
        "শেষ লাইনটা মুছে দাও"
    )

    private val clearAllCommands = setOf(
        "সব মুছে ফেলো",
        "সব মুছো",
        "পুরোটা মুছে ফেলো"
    )

    // Spoken common Bangla number words (0..20, tens, hundred, thousand)
    private val numberWordMap: List<Pair<String, Int>> = listOf(
        "শূন্য" to 0, "এক" to 1, "দুই" to 2, "তিন" to 3, "চার" to 4,
        "পাঁচ" to 5, "পাঁচটা" to 5, "ছয়" to 6, "ছয়" to 6, "সাত" to 7,
        "আট" to 8, "নয়" to 9, "নয়" to 9, "দশ" to 10, "এগারো" to 11,
        "বারো" to 12, "তেরো" to 13, "চৌদ্দ" to 14, "পনেরো" to 15,
        "ষোলো" to 16, "সতেরো" to 17, "আঠারো" to 18, "উনিশ" to 19,
        "বিশ" to 20, "পঁচিশ" to 25, "ত্রিশ" to 30, "চল্লিশ" to 40,
        "পঞ্চাশ" to 50, "ষাট" to 60, "সত্তর" to 70, "আশি" to 80,
        "নব্বই" to 90, "একশো" to 100, "একশ" to 100
    ).sortedByDescending { it.first.length }

    // Common English words ↔ Bangla spellings
    val englishToBanglaMap: Map<String, String> = linkedMapOf(
        "facebook" to "ফেসবুক",
        "whatsapp" to "হোয়াটসঅ্যাপ",
        "messenger" to "মেসেঞ্জার",
        "meeting" to "মিটিং",
        "office" to "অফিস",
        "online" to "অনলাইন",
        "class" to "ক্লাস",
        "mobile" to "মোবাইল",
        "internet" to "ইন্টারনেট",
        "email" to "ইমেইল",
        "phone" to "ফোন",
        "video" to "ভিডিও",
        "call" to "কল",
        "message" to "মেসেজ",
        "youtube" to "ইউটিউব",
        "google" to "গুগল",
        "browser" to "ব্রাউজার"
    )

    private val banglaToEnglishCanonical: Map<String, String> = linkedMapOf(
        "ফেসবুক" to "Facebook",
        "হোয়াটসঅ্যাপ" to "WhatsApp",
        "হোয়াটসঅ্যাপ" to "WhatsApp",
        "মেসেঞ্জার" to "Messenger",
        "মিটিং" to "meeting",
        "অফিস" to "office",
        "অনলাইন" to "online",
        "ক্লাস" to "class",
        "মোবাইল" to "mobile",
        "ইন্টারনেট" to "internet"
    )

    private val englishCanonicalMap: Map<String, String> = mapOf(
        "facebook" to "Facebook",
        "whatsapp" to "WhatsApp",
        "messenger" to "Messenger",
        "youtube" to "YouTube",
        "google" to "Google",
        "meeting" to "meeting",
        "office" to "office",
        "online" to "online",
        "class" to "class",
        "mobile" to "mobile",
        "internet" to "internet"
    )

    fun processDictation(
        rawTranscript: String,
        autoPunctuation: Boolean,
        autoSpaceAfterDictation: Boolean,
        numberFormatMode: NumberFormatMode,
        englishWordMode: EnglishWordMode,
        dictionaryWords: List<DictionaryWord> = emptyList()
    ): ProcessedUtterance {
        val trimmed = rawTranscript.trim()
        if (trimmed.isEmpty()) return ProcessedUtterance.Empty

        val normalizedCmd = normalizeCommandText(trimmed)
        if (normalizedCmd in deleteLastWordCommands) return ProcessedUtterance.DeleteLastWord
        if (normalizedCmd in deleteLastLineCommands) return ProcessedUtterance.DeleteLastLine
        if (normalizedCmd in clearAllCommands) return ProcessedUtterance.RequestClearConfirmation

        var text = trimmed

        // 1. Replace inline punctuation commands if enabled
        if (autoPunctuation) {
            for ((phrase, symbol) in punctuationCommands) {
                text = text.replace(phrase, symbol)
            }
            // Tidy spacing before punctuation marks
            text = text.replace(Regex("\\s+([,।?!])"), "$1")
            text = text.replace(Regex(" *\\n *"), "\n")
        }

        // 2. Number formatting
        text = applyNumberFormatting(text, numberFormatMode)

        // 3. Mixed Bangla-English handling
        text = applyEnglishWordMode(text, englishWordMode)

        // 4. Dictionary canonicalization (exact shortcut or case-insensitive match)
        val matched = mutableListOf<String>()
        if (dictionaryWords.isNotEmpty()) {
            for (entry in dictionaryWords) {
                if (entry.shortcut.isNotBlank()) {
                    val regex = Regex("\\b${Regex.escape(entry.shortcut)}\\b", RegexOption.IGNORE_CASE)
                    if (regex.containsMatchIn(text)) {
                        text = regex.replace(text, entry.word)
                        matched.add(entry.word)
                    }
                } else if (text.contains(entry.word)) {
                    matched.add(entry.word)
                }
            }
        }

        // 5. Collapse accidental double spaces (preserving newlines)
        text = text.replace(Regex("[^\\S\\r\\n]{2,}"), " ").trim()
        if (text.isEmpty()) return ProcessedUtterance.Empty

        val shouldAppendSpace = autoSpaceAfterDictation && !text.endsWith("\n")
        val finalOutput = if (shouldAppendSpace) "$text " else text
        return ProcessedUtterance.CommitText(
            text = finalOutput,
            matchedDictionaryWords = matched.distinct()
        )
    }

    fun applyNumberFormatting(input: String, mode: NumberFormatMode): String {
        if (mode == NumberFormatMode.WORDS) return input

        var text = input
        for ((word, value) in numberWordMap) {
            val pattern = Regex("(?<=^|\\s|[.,।?!\\n])${Regex.escape(word)}(?=$|\\s|[.,।?!\\n])")
            val replacement = when (mode) {
                NumberFormatMode.BANGLA_DIGITS -> toBanglaDigits(value.toString())
                NumberFormatMode.ENGLISH_DIGITS -> value.toString()
                NumberFormatMode.WORDS -> word
            }
            text = pattern.replace(text, replacement)
        }

        return when (mode) {
            NumberFormatMode.BANGLA_DIGITS -> toBanglaDigits(text)
            NumberFormatMode.ENGLISH_DIGITS -> toEnglishDigits(text)
            NumberFormatMode.WORDS -> text
        }
    }

    fun applyEnglishWordMode(input: String, mode: EnglishWordMode): String {
        var text = input
        return when (mode) {
            EnglishWordMode.KEEP_ENGLISH -> {
                for ((bn, en) in banglaToEnglishCanonical) {
                    text = text.replace(bn, en)
                }
                for ((lower, canonical) in englishCanonicalMap) {
                    val regex = Regex("\\b${Regex.escape(lower)}\\b", RegexOption.IGNORE_CASE)
                    text = regex.replace(text, canonical)
                }
                text
            }

            EnglishWordMode.CONVERT_BANGLA -> {
                for ((en, bn) in englishToBanglaMap) {
                    val regex = Regex("\\b${Regex.escape(en)}\\b", RegexOption.IGNORE_CASE)
                    text = regex.replace(text, bn)
                }
                text
            }
        }
    }

    fun toBanglaDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            if (ch in '0'..'9') append(banglaDigits[ch - '0']) else append(ch)
        }
    }

    fun toEnglishDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            val idx = banglaDigits.indexOf(ch)
            if (idx >= 0) append(('0' + idx)) else append(ch)
        }
    }

    private fun normalizeCommandText(text: String): String {
        return text
            .trim()
            .trimEnd('.', '।', ',', '?', '!')
            .replace(Regex("\\s+"), " ")
    }

    /**
     * Computes deterministic suggestions for the strip above the keyboard:
     * 1) Dictionary matches by prefix or Banglish shortcut
     * 2) Common Banglish -> Bangla conversions when typing in Banglish mode
     */
    fun getSuggestions(
        currentWord: String,
        isBanglishMode: Boolean,
        dictionaryWords: List<DictionaryWord>,
        lastDictatedSentence: String,
        limit: Int = 5
    ): List<String> {
        val query = currentWord.trim()
        if (query.isEmpty()) {
            val defaults = mutableListOf<String>()
            if (lastDictatedSentence.isNotBlank()) {
                defaults.add(lastDictatedSentence.trim())
            }
            defaults.addAll(dictionaryWords.take(4).map { it.word })
            return defaults.distinct().take(limit)
        }

        val lower = query.lowercase()
        val results = mutableListOf<String>()

        // Exact shortcut match first
        dictionaryWords
            .filter { it.shortcut.isNotBlank() && it.shortcut.startsWith(lower) }
            .forEach { results.add(it.word) }

        // Direct word prefix match
        dictionaryWords
            .filter { it.word.startsWith(query, ignoreCase = true) }
            .forEach { results.add(it.word) }

        if (isBanglishMode) {
            BanglishHelper.suggest(lower).forEach { results.add(it) }
        }

        return results.distinct().take(limit)
    }
}

/**
 * Small deterministic Banglish lookup table for instant offline suggestions.
 */
object BanglishHelper {
    private val lexicons: Map<String, List<String>> = mapOf(
        "ami" to listOf("আমি", "আমিও"),
        "amra" to listOf("আমরা"),
        "amar" to listOf("আমার"),
        "tumi" to listOf("তুমি"),
        "tomar" to listOf("তোমার"),
        "apni" to listOf("আপনি"),
        "apnar" to listOf("আপনার"),
        "kemon" to listOf("কেমন"),
        "achen" to listOf("আছেন"),
        "acho" to listOf("আছো"),
        "bhalo" to listOf("ভালো"),
        "valo" to listOf("ভালো"),
        "ashi" to listOf("আসি"),
        "achi" to listOf("আছি"),
        "dhonnobad" to listOf("ধন্যবাদ"),
        "assalamu" to listOf("আসসালামু"),
        "alaikum" to listOf("আলাইকুম"),
        "salam" to listOf("সালাম"),
        "kotha" to listOf("কথা"),
        "kothay" to listOf("কোথায়"),
        "bangla" to listOf("বাংলা"),
        "bangladesh" to listOf("বাংলাদেশ"),
        "ekhon" to listOf("এখন"),
        "ajke" to listOf("আজকে"),
        "kalke" to listOf("কালকে"),
        "sokale" to listOf("সকালে"),
        "rate" to listOf("রাতে"),
        "ki" to listOf("কি", "কী"),
        "keno" to listOf("কেন"),
        "kobe" to listOf("কবে"),
        "thik" to listOf("ঠিক"),
        "ache" to listOf("আছে"),
        "nei" to listOf("নেই"),
        "na" to listOf("না"),
        "ha" to listOf("হ্যাঁ"),
        "haan" to listOf("হ্যাঁ"),
        "chai" to listOf("চাই"),
        "koro" to listOf("করো"),
        "korbo" to listOf("করবো"),
        "jabo" to listOf("যাবো"),
        "aso" to listOf("আসো"),
        "bondhu" to listOf("বন্ধু"),
        "bhai" to listOf("ভাই"),
        "apu" to listOf("আপু"),
        "baba" to listOf("বাবা"),
        "ma" to listOf("মা"),
        "shuva" to listOf("শুভ"),
        "ratul" to listOf("রাতুল"),
        "jamgora" to listOf("জামগড়া"),
        "ashulia" to listOf("আশুলিয়া"),
        "savar" to listOf("সাভার"),
        "dhaka" to listOf("ঢাকা"),
        "office" to listOf("office", "অফিস"),
        "meeting" to listOf("meeting", "মিটিং"),
        "whatsapp" to listOf("WhatsApp", "হোয়াটসঅ্যাপ"),
        "facebook" to listOf("Facebook", "ফেসবুক")
    )

    fun suggest(prefix: String): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val exact = lexicons[prefix].orEmpty()
        val startsWith = lexicons
            .filterKeys { it != prefix && it.startsWith(prefix) }
            .values
            .flatten()
        return (exact + startsWith).distinct().take(4)
    }
}
