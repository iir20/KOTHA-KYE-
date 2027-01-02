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
    data object UndoLastDictation : ProcessedUtterance()
    data object RedoLastDictation : ProcessedUtterance()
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
        "প্রশ্নবোধক" to "?",
        "বিস্ময়বোধক চিহ্ন" to "!",
        "বিস্ময়বোধক" to "!",
        "বিস্ময় চিহ্ন" to "!",
        "বিস্ময় চিহ্ন" to "!",
        "নতুন প্যারাগ্রাফ" to "\n\n",
        "নতুন অনুচ্ছেদ" to "\n\n",
        "নতুন লাইন" to "\n",
        "উদ্ধৃতি শুরু" to "“",
        "উদ্ধৃতি শেষ" to "”",
        "সেমিকোলন" to ";",
        "কোলন" to ":",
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

    private val undoCommands = setOf(
        "আগেরটা ফেরত আনো",
        "পূর্বেরটা ফেরত আনো",
        "আনডু"
    )

    private val redoCommands = setOf(
        "আবার লেখো",
        "পুনরায় লেখো"
    )

    // Spoken common Bangla number words (0..20, tens, hundred)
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
        if (normalizedCmd in undoCommands) return ProcessedUtterance.UndoLastDictation
        if (normalizedCmd in redoCommands) return ProcessedUtterance.RedoLastDictation

        var text = trimmed

        if (autoPunctuation) {
            for ((phrase, symbol) in punctuationCommands) {
                text = text.replace(phrase, symbol)
            }
            text = text.replace(Regex("\\s+([,।?!:;”])"), "$1")
            text = text.replace(Regex("“\\s+"), "“")
            text = text.replace(Regex(" *\\n *"), "\n")
        }

        text = applyNumberFormatting(text, numberFormatMode)
        text = applyEnglishWordMode(text, englishWordMode)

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

    /** Backwards-compatible wrapper used by existing unit tests. */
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
            if (lastDictatedSentence.isNotBlank()) defaults.add(lastDictatedSentence.trim())
            defaults.addAll(dictionaryWords.take(4).map { it.word })
            return defaults.distinct().take(limit)
        }
        val mode = if (isBanglishMode) SuggestionLanguageMode.BANGLISH else SuggestionLanguageMode.BANGLA
        val bar = BanglishTransliterator.buildSuggestionBar(
            currentWord = query,
            previousWord = "",
            mode = mode,
            dictionaryWords = dictionaryWords
        )
        return bar.plainTexts.take(limit)
    }
}

/** Backwards-compatible delegate wrapping [BanglishTransliterator]. */
object BanglishHelper {
    fun suggest(prefix: String): List<String> {
        val lower = prefix.trim().lowercase()
        if (lower.isEmpty()) return emptyList()
        val exact = BanglishTransliterator.lexicon[lower].orEmpty()
        val startsWith = BanglishTransliterator.lexicon
            .filterKeys { it != lower && it.startsWith(lower) }
            .values
            .flatten()
        val phonetic = BanglishTransliterator.transliterate(lower)
        return (exact + listOfNotNull(phonetic.takeIf { it != lower }) + startsWith)
            .distinct()
            .take(4)
    }
}
