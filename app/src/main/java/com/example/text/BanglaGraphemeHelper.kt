package com.example.text

/**
 * Bangla Unicode grapheme/akshar cluster helper so Backspace and cursor movement
 * never leave broken half-characters or orphan hasanta/virama marks.
 *
 * Handles:
 * - Matras / vowel signs (া ি ী ু ূ ৃ ে ৈ ো ৌ ৗ)
 * - Hasanta / virama conjuncts (ক্ষ, জ্ঞ, ঞ্চ, স্ত্র, র্ক, র্য)
 * - Reph (র্ + C)
 * - Nukta forms (ড় ঢ় য় and decomposed ড+়, ঢ+়, য+়)
 * - Modifiers (ঁ ং ঃ)
 * - Emoji surrogate pairs (e.g. 😀, 🇧🇩)
 */
object BanglaGraphemeHelper {
    private const val HASANTA = '\u09CD'
    private const val NUKTA = '\u09BC'
    private const val ZWJ = '\u200D'
    private const val ZWNJ = '\u200C'

    private fun isBanglaCombiningMark(ch: Char): Boolean {
        val code = ch.code
        return code == 0x0981 || // ঁ chandrabindu
            code == 0x0982 ||    // ং anusvara
            code == 0x0983 ||    // ঃ visarga
            code == 0x09BC ||    // ় nukta
            code in 0x09BE..0x09C4 || // া ি ী ু ূ ৃ ৄ
            code in 0x09C7..0x09C8 || // ে ৈ
            code in 0x09CB..0x09CD || // ো ৌ ্
            code == 0x09D7 ||    // ৗ au length mark
            code in 0x09E2..0x09E3 ||
            ch == ZWJ || ch == ZWNJ
    }

    private fun isBanglaLetterOrMark(ch: Char): Boolean {
        return ch.code in 0x0980..0x09FF || ch == ZWJ || ch == ZWNJ
    }

    private fun isRegionalIndicator(cp: Int): Boolean = cp in 0x1F1E6..0x1F1FF

    /**
     * Returns the number of UTF-16 chars to delete from the end of [text]
     * to cleanly remove the last visual grapheme cluster.
     */
    fun lastClusterLength(text: String): Int {
        if (text.isEmpty()) return 0
        val len = text.length

        // Handle UTF-16 surrogate pairs (emojis & flag pairs)
        val lastCp = Character.codePointBefore(text, len)
        val lastCpLen = Character.charCount(lastCp)
        if (lastCpLen == 2) {
            var idx = len - lastCpLen
            // Flag pair (two regional indicators)
            if (isRegionalIndicator(lastCp) && idx >= 2) {
                val prevCp = Character.codePointBefore(text, idx)
                if (isRegionalIndicator(prevCp)) return lastCpLen + Character.charCount(prevCp)
            }
            // Emoji skin tone modifier attached to base emoji
            if (lastCp in 0x1F3FB..0x1F3FF && idx > 0) {
                val prevCp = Character.codePointBefore(text, idx)
                idx -= Character.charCount(prevCp)
                return len - idx
            }
            // ZWJ sequence fallback
            if (idx > 0 && text[idx - 1] == ZWJ) {
                idx--
                if (idx > 0) idx -= Character.charCount(Character.codePointBefore(text, idx))
                return len - idx
            }
            return lastCpLen
        }

        // Handle Bangla grapheme/akshar cluster ending at len
        var idx = len - 1
        val lastCh = text[idx]
        if (!isBanglaLetterOrMark(lastCh)) return 1

        // 1. Walk backwards over any trailing combining marks (matra, chandrabindu, anusvara, visarga, nukta)
        while (idx > 0 && isBanglaCombiningMark(text[idx])) {
            idx--
        }

        // 2. If preceded by nukta, step before its base letter
        if (idx > 0 && text[idx] == NUKTA) {
            idx--
        }

        // 3. Walk backwards across connected hasanta/conjunct chains (e.g. ক+্+ষ, স+্+ত+্+র, র+্+ক)
        while (idx >= 2 && text[idx - 1] == HASANTA && isBanglaLetterOrMark(text[idx - 2])) {
            // Stop before deleting a completely separate preceding consonant+hasanta ONLY when
            // it forms an explicit standalone virama? No, in Bangla typing "ক্ষ" / "স্ত্র" / "র্ক"
            // should delete cleanly as one akshar cluster (user can also long-press or swipe-word!).
            idx -= 2
            // If that consonant itself had a nukta, include it
            if (idx > 0 && text[idx] == NUKTA) idx--
        }

        // If the trailing char was a single combining mark right after a base, include the base
        val count = len - idx
        return count.coerceIn(1, len)
    }

    /**
     * Returns the number of UTF-16 chars to step forward cleanly over one grapheme cluster.
     */
    fun nextClusterLength(text: String): Int {
        if (text.isEmpty()) return 0
        val len = text.length
        val firstCp = Character.codePointAt(text, 0)
        val firstLen = Character.charCount(firstCp)
        if (firstLen == 2) return firstLen

        var idx = 1
        // Consume nukta / hasanta chains
        while (idx < len) {
            val ch = text[idx]
            if (ch == HASANTA && idx + 1 < len && isBanglaLetterOrMark(text[idx + 1])) {
                idx += 2
            } else if (isBanglaCombiningMark(ch)) {
                idx++
            } else {
                break
            }
        }
        return idx.coerceIn(1, len)
    }

    fun deleteLastCluster(text: String): String {
        val drop = lastClusterLength(text)
        return if (drop >= text.length) "" else text.substring(0, text.length - drop)
    }
}
