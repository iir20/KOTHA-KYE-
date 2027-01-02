package com.example.text

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ToneRewriteStyle(val displayBn: String) {
    POLITE("ভদ্র / মার্জিত"),
    FORMAL("ফর্মাল / অফিসিয়াল"),
    CASUAL("সাধারণ / বন্ধুত্বপূর্ণ"),
    SHORT("সংক্ষিপ্ত")
}

data class HisabEntry(
    val personName: String,
    val amount: String,
    val status: String, // "বাকি" or "পরিশোধিত"
    val dateStr: String
) {
    fun toFormattedText(): String =
        "হিসাব [$dateStr]\nনাম: $personName\nপরিমাণ: ৳$amount\nঅবস্থা: $status"
}

/**
 * 100% offline, deterministic, rule-based smart text tools for KothaKey.
 * NO cloud AI, NO fake LLM replies — every transformation is transparent and previewable.
 */
object SmartTextTools {

    // Sensitive OTP / password / credit-card patterns never saved to clipboard history
    private val otpAsciiKeywordRegex = Regex(
        "\\b(otp|code|verification|verify|pin|passcode|password|cvv|secret)\\b",
        RegexOption.IGNORE_CASE
    )
    private val otpBanglaKeywords = listOf("ওটিপি", "কোড", "পিন", "পাসওয়ার্ড", "পাসওয়ার্ড")
    private val otpDigitsRegex = Regex("(?<!\\d)\\d{4,8}(?!\\d)")
    private val cardNumberRegex = Regex("(?:\\d[ -]*?){13,16}")

    /** Returns true if clipboard text looks like an OTP, PIN, password, or bank card number. */
    fun isSensitiveClipboardText(raw: String): Boolean {
        val text = raw.trim()
        if (text.isEmpty()) return false
        val hasKeyword = otpAsciiKeywordRegex.containsMatchIn(text) ||
            otpBanglaKeywords.any { text.contains(it) }
        if (hasKeyword && (otpDigitsRegex.containsMatchIn(text) || text.length < 80)) {
            return true
        }
        if (cardNumberRegex.containsMatchIn(text)) {
            val digitsOnly = text.filter { it.isDigit() }
            if (digitsOnly.length in 13..19 && luhnCheck(digitsOnly)) return true
        }
        return false
    }

    private fun luhnCheck(digits: String): Boolean {
        var sum = 0
        var alt = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (alt) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alt = !alt
        }
        return sum % 10 == 0
    }

    /** Formats Bangla/English money strings like "500 taka" or "৫০০ টাকা" into "৳৫০০". */
    fun formatTakaAmounts(input: String, useBanglaDigits: Boolean = true): String {
        val regex = Regex("([0-9০-৯]+(?:\\.[0-9০-৯]+)?)\\s*(?:টাকা|taka|tk|bdt)", RegexOption.IGNORE_CASE)
        return regex.replace(input) { match ->
            val rawNum = match.groupValues[1]
            val normalizedNum = if (useBanglaDigits) {
                BanglaTextProcessor.toBanglaDigits(rawNum)
            } else {
                BanglaTextProcessor.toEnglishDigits(rawNum)
            }
            "৳$normalizedNum"
        }
    }

    /**
     * Parses Bangladeshi shopkeeper hisab entries such as:
     * "রহিম ৫০০ টাকা বাকি" or "Karim 1200 tk paid"
     */
    fun parseHisabEntry(input: String, dateMs: Long = System.currentTimeMillis()): HisabEntry? {
        val clean = input.trim()
        if (clean.isEmpty()) return null
        val amountRegex = Regex("([0-9০-৯]+(?:\\.[0-9০-৯]+)?)\\s*(?:টাকা|taka|tk|bdt|৳)?", RegexOption.IGNORE_CASE)
        val match = amountRegex.find(clean) ?: return null
        val amount = BanglaTextProcessor.toBanglaDigits(match.groupValues[1])

        val isPaid = clean.contains("জমা") || clean.contains("পরিশোধ") ||
            clean.contains("paid", ignoreCase = true) || clean.contains("দিয়েছে")
        val status = if (isPaid) "পরিশোধিত" else "বাকি"

        val beforeAmount = clean.substring(0, match.range.first)
            .replace("৳", "")
            .trim()
            .trimEnd('-', ':', ',')
        val name = if (beforeAmount.isNotBlank()) beforeAmount else "ক্রেতা"
        val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(dateMs))
        return HisabEntry(personName = name, amount = amount, status = status, dateStr = dateStr)
    }

    /** Formats dictated sentences into clean student notes with title + bullet points. */
    fun formatStudentNote(input: String): String {
        val segments = input
            .split(Regex("[\\n।]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (segments.isEmpty()) return ""
        if (segments.size == 1) return "• ${segments[0]}"
        val title = segments.first()
        val bullets = segments.drop(1).joinToString("\n") { "• $it" }
        return "$title\n\n$bullets"
    }

    /** Rule-based Bangla → Banglish reverse transliteration for quick sharing. */
    fun banglaToBanglish(input: String): String {
        val normalized = input
            .replace("\u09A1\u09BC", "\u09DC") // ড + nukta → ড়
            .replace("\u09A2\u09BC", "\u09DD") // ঢ + nukta → ঢ়
            .replace("\u09AF\u09BC", "\u09DF") // য + nukta → য়
        val sb = StringBuilder(normalized.length * 2)
        for (i in normalized.indices) {
            val ch = normalized[i]
            val mapped = when (ch) {
                'অ' -> "o"
                'আ', 'া' -> "a"
                'ই', 'ি' -> "i"
                'ঈ', 'ী' -> "ee"
                'উ', 'ু' -> "u"
                'ঊ', 'ূ' -> "oo"
                'ঋ', 'ৃ' -> "ri"
                'এ', 'ে' -> "e"
                'ঐ', 'ৈ' -> "oi"
                'ও', 'ো' -> "o"
                'ঔ', 'ৌ' -> "ou"
                'ক' -> "k"
                'খ' -> "kh"
                'গ' -> "g"
                'ঘ' -> "gh"
                'ঙ', 'ং' -> "ng"
                'চ' -> "ch"
                'ছ' -> "chh"
                'জ' -> "j"
                'ঝ' -> "jh"
                'ঞ' -> "n"
                'ট', 'ত', 'ৎ' -> "t"
                'ঠ', 'থ' -> "th"
                'ড', 'দ' -> "d"
                'ঢ', 'ধ' -> "dh"
                'ণ', 'ন' -> "n"
                'প' -> "p"
                'ফ' -> "ph"
                'ব' -> "b"
                'ভ' -> "bh"
                'ম' -> "m"
                'য', '\u09DF' -> "y"
                'র' -> "r"
                'ল' -> "l"
                'শ' -> "sh"
                'ষ', 'স' -> "s"
                'হ' -> "h"
                '\u09DC', '\u09DD' -> "r"
                'ঁ' -> "n"
                'ঃ' -> "h"
                '্', '\u09BC' -> "" // virama/nukta suppresses vowel
                '।' -> "."
                '০' -> "0"
                '১' -> "1"
                '২' -> "2"
                '৩' -> "3"
                '৪' -> "4"
                '৫' -> "5"
                '৬' -> "6"
                '৭' -> "7"
                '৮' -> "8"
                '৯' -> "9"
                else -> ch.toString()
            }
            sb.append(mapped)
        }
        return sb.toString().replace(Regex("\\s{2,}"), " ").trim()
    }

    /** Deterministic rule-based tone rewrite (preview before replacing user text). */
    fun rewriteTone(input: String, style: ToneRewriteStyle): String {
        var text = input.trim()
        if (text.isEmpty()) return ""
        return when (style) {
            ToneRewriteStyle.POLITE -> {
                text = text
                    .replace("তুমি", "আপনি")
                    .replace("তোমার", "আপনার")
                    .replace("তোমাকে", "আপনাকে")
                    .replace("করো", "করুন")
                    .replace("দাও", "দিন")
                    .replace("বলো", "বলুন")
                    .replace("আসো", "আসুন")
                if (!text.contains("অনুগ্রহ") && !text.contains("দয়া করে")) "দয়া করে, $text" else text
            }
            ToneRewriteStyle.FORMAL -> {
                text = text
                    .replace("তুমি", "আপনি")
                    .replace("তোমার", "আপনার")
                    .replace("কিন্তু", "তবে")
                    .replace("হ্যালো", "সম্মানিত,")
                    .replace("দাও", "প্রদান করুন")
                    .replace("বলো", "অবহিত করুন")
                if (!text.endsWith("।") && !text.endsWith("?") && !text.endsWith("!")) "$text।" else text
            }
            ToneRewriteStyle.CASUAL -> {
                text
                    .replace("আপনি", "তুমি")
                    .replace("আপনার", "তোমার")
                    .replace("আপনাকে", "তোমাকে")
                    .replace("করুন", "করো")
                    .replace("দিন", "দাও")
                    .replace("দয়া করে, ", "")
            }
            ToneRewriteStyle.SHORT -> {
                text
                    .replace("দয়া করে", "")
                    .replace("আমি মনে করি যে ", "")
                    .replace("আসলে ", "")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim()
            }
        }
    }
}
