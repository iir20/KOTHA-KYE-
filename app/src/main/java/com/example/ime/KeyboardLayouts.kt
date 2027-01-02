package com.example.ime

import androidx.compose.runtime.Immutable

@Immutable
data class KeySpec(
    val label: String,
    val output: String = label,
    val weight: Float = 1f,
    val isSpecial: Boolean = false,
    val alternates: List<String> = emptyList()
)

/**
 * Precomputed immutable keyboard layouts — zero allocations during key press or draw.
 *
 * Completeness audit:
 * - Every Bangla vowel (অ–ঔ), consonant (ক–হ, ড়, ঢ়, য়), matra/sign (া–ৌ ং ঃ ঁ ্ ় ৃ)
 * - Common & complex conjuncts (ক্ষ জ্ঞ ঞ্চ ঞ্জ ট্ট ড্ড ণ্ট স্ত স্থ স্প স্ফ স্ক শ্র ত্র ক্র প্র ব্র দ্র
 *   র্ক র্গ র্ত র্দ র্প র্ম র্য র্ল র্শ র্ষ র্স হ্ম হ্ন হ্ল)
 * - Bangla digits (০–৯) & English digits (0–9) via optional row, long-press top row, and symbols pages
 * - Full 2-page Symbols for Bangla & English: currency (৳ $ € £ ¥ ₹), math (+ - × ÷ = ≠ ≤ ≥ ± % °),
 *   arrows (← → ↑ ↓ ↔), brackets, smart quotes, slashes, copyright/trademark, ellipsis
 */
object KeyboardLayouts {

    val banglaNumberRow: List<KeySpec> = listOf("১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০")
        .map { KeySpec(it, it, isSpecial = true) }

    val englishNumberRow: List<KeySpec> = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        .map { KeySpec(it, it, isSpecial = true) }

    val banglaPrimaryRows: List<List<KeySpec>> = listOf(
        listOf(
            KeySpec("া", alternates = listOf("১", "আ", "অ")),
            KeySpec("ি", alternates = listOf("২", "ই")),
            KeySpec("ী", alternates = listOf("৩", "ঈ")),
            KeySpec("ু", alternates = listOf("৪", "উ")),
            KeySpec("ূ", alternates = listOf("৫", "ঊ")),
            KeySpec("ে", alternates = listOf("৬", "এ")),
            KeySpec("ৈ", alternates = listOf("৭", "ঐ")),
            KeySpec("ো", alternates = listOf("৮", "ও")),
            KeySpec("ৌ", alternates = listOf("৯", "ঔ")),
            KeySpec("্", alternates = listOf("০", "ঁ", "ং", "ঃ", "ৃ", "়"))
        ),
        listOf(
            KeySpec("ক", alternates = listOf("ক্ষ", "ক্ট", "ক্র", "স্ক", "র্ক")),
            KeySpec("খ"),
            KeySpec("গ", alternates = listOf("গ্র", "জ্ঞ", "গ্ন", "র্গ")),
            KeySpec("ঘ"),
            KeySpec("চ", alternates = listOf("চ্ছ", "চ্চ", "ঞ্চ")),
            KeySpec("ছ"),
            KeySpec("জ", alternates = listOf("জ্ঞ", "জ্জ", "ঞ্জ")),
            KeySpec("ঝ"),
            KeySpec("ট", alternates = listOf("ট্ট", "ট্র")),
            KeySpec("ঠ")
        ),
        listOf(
            KeySpec("ড", alternates = listOf("ড়", "ড্ড")),
            KeySpec("ঢ", alternates = listOf("ঢ়")),
            KeySpec("ণ", alternates = listOf("ণ্ট", "ণ্ড", "ঞ্চ", "ঞ্জ")),
            KeySpec("ত", alternates = listOf("ৎ", "ত্র", "ত্ত", "স্ত", "র্ত")),
            KeySpec("থ", alternates = listOf("স্থ")),
            KeySpec("দ", alternates = listOf("দ্ধ", "দ্র", "ন্দ", "র্দ")),
            KeySpec("ধ", alternates = listOf("দ্ধ")),
            KeySpec("ন", alternates = listOf("ন্ত", "ন্ধ", "ন্ন", "ঞ্চ", "ঞ্জ")),
            KeySpec("প", alternates = listOf("প্র", "প্ত", "প্ল", "স্প", "র্প")),
            KeySpec("ফ", alternates = listOf("স্ফ"))
        ),
        listOf(
            KeySpec("ব", alternates = listOf("ব্র", "ব্ব", "ব্দ")),
            KeySpec("ভ"),
            KeySpec("ম", alternates = listOf("ম্ব", "ম্ম", "ম্প", "র্ম")),
            KeySpec("য", alternates = listOf("য়", "্য", "র্য")),
            KeySpec("র", alternates = listOf("্র", "র্", "র্ক", "র্গ", "র্ত", "র্দ", "র্প", "র্ম", "র্য", "র্ল", "র্শ", "র্ষ", "র্স")),
            KeySpec("ল", alternates = listOf("ল্ল", "ল্প", "র্ল")),
            KeySpec("শ", alternates = listOf("ষ", "শ্র", "শ্ব", "র্শ", "র্ষ")),
            KeySpec("স", alternates = listOf("স্ত", "স্ত্র", "স্থ", "স্প", "স্ফ", "স্ক", "র্স"))
        )
    )

    val banglaShiftedRows: List<List<KeySpec>> = listOf(
        listOf("অ", "আ", "ই", "ঈ", "উ", "ঊ", "ঋ", "এ", "ঐ", "ও").map { KeySpec(it) },
        listOf("ঔ", "ঙ", "ঞ", "ষ", "ড়", "ঢ়", "য়", "ৎ", "ং", "ঃ").map { KeySpec(it) },
        listOf("ঁ", "ৃ", "়", "্", "্য", "্র", "র্", "ক্ষ", "জ্ঞ", "ঞ্চ").map { KeySpec(it) },
        listOf(
            KeySpec("হ", alternates = listOf("হ্ম", "হ্ন", "হ্ল")),
            KeySpec("ঞ্জ"),
            KeySpec("ট্ট"),
            KeySpec("ড্ড"),
            KeySpec("ণ্ট"),
            KeySpec("স্ত্র"),
            KeySpec("শ্র"),
            KeySpec("।", alternates = listOf(",", "?", "!", "৳"))
        )
    )

    // Clean Gboard QWERTY with long-press digit hints on top row (no crowded extra diacritic row!)
    val englishLowerRows: List<List<KeySpec>> = listOf(
        listOf(
            KeySpec("q", alternates = listOf("1")),
            KeySpec("w", alternates = listOf("2")),
            KeySpec("e", alternates = listOf("3", "é")),
            KeySpec("r", alternates = listOf("4")),
            KeySpec("t", alternates = listOf("5")),
            KeySpec("y", alternates = listOf("6")),
            KeySpec("u", alternates = listOf("7")),
            KeySpec("i", alternates = listOf("8")),
            KeySpec("o", alternates = listOf("9")),
            KeySpec("p", alternates = listOf("0"))
        ),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").map { KeySpec(it) },
        listOf("z", "x", "c", "v", "b", "n", "m").map { KeySpec(it) }
    )

    val englishUpperRows: List<List<KeySpec>> = listOf(
        listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P").mapIndexed { idx, ch ->
            KeySpec(ch, alternates = listOf(((idx + 1) % 10).toString()))
        },
        listOf("A", "S", "D", "F", "G", "H", "J", "K", "L").map { KeySpec(it) },
        listOf("Z", "X", "C", "V", "B", "N", "M").map { KeySpec(it) }
    )

    // Contextual helper row ONLY shown when user chooses Traditional Bangla or toggles helper
    val banglaContextualRow: List<KeySpec> = listOf(
        KeySpec("হ", isSpecial = true, alternates = listOf("হ্ম", "হ্ন", "হ্ল")),
        KeySpec("ড়", isSpecial = true),
        KeySpec("ঢ়", isSpecial = true),
        KeySpec("য়", isSpecial = true),
        KeySpec("ৎ", isSpecial = true),
        KeySpec("ং", isSpecial = true),
        KeySpec("ঃ", isSpecial = true),
        KeySpec("ঁ", isSpecial = true),
        KeySpec("।", isSpecial = true, alternates = listOf(",", "?", "!", "…")),
        KeySpec("৳", isSpecial = true, alternates = listOf("$", "€", "£", "¥", "₹"))
    )

    // Symbols Page 1 — Bangla
    val banglaSymbolsRows: List<List<KeySpec>> = listOf(
        listOf("১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০").map { KeySpec(it) },
        listOf(
            KeySpec("৳", alternates = listOf("$", "€", "£", "¥", "₹")),
            KeySpec("@"),
            KeySpec("#"),
            KeySpec("%", alternates = listOf("‰")),
            KeySpec("&"),
            KeySpec("-", alternates = listOf("—", "–", "_")),
            KeySpec("+", alternates = listOf("±")),
            KeySpec("(", alternates = listOf("[", "{", "<")),
            KeySpec(")", alternates = listOf("]", "}", ">")),
            KeySpec("/", alternates = listOf("\\", "|"))
        ),
        listOf("।", ",", "?", "!", "’", "”", ":", ";", "=").map { KeySpec(it) }
    )

    // Symbols Page 2 — Bangla (currency, math, arrows, brackets, quotes, copyright/tm)
    val banglaSymbolsPage2Rows: List<List<KeySpec>> = listOf(
        listOf("৳", "$", "€", "£", "¥", "₹", "~", "`", "^", "|").map { KeySpec(it) },
        listOf("*", "×", "÷", "≠", "≤", "≥", "±", "°", "_", "\\").map { KeySpec(it) },
        listOf("←", "→", "↑", "↓", "↔", "[", "]", "{", "}").map { KeySpec(it) }
    )

    // Symbols Page 1 — English
    val englishSymbolsRows: List<List<KeySpec>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { KeySpec(it) },
        listOf(
            KeySpec("@"),
            KeySpec("#"),
            KeySpec("৳", alternates = listOf("$", "€", "£", "¥", "₹")),
            KeySpec("$"),
            KeySpec("%", alternates = listOf("‰")),
            KeySpec("&"),
            KeySpec("-", alternates = listOf("—", "–", "_")),
            KeySpec("+", alternates = listOf("±")),
            KeySpec("(", alternates = listOf("[", "{", "<")),
            KeySpec(")", alternates = listOf("]", "}", ">"))
        ),
        listOf(".", ",", "?", "!", "'", "\"", ":", ";", "/").map { KeySpec(it) }
    )

    // Symbols Page 2 — English (full currency, math, arrows, brackets, quotes, legal signs)
    val englishSymbolsPage2Rows: List<List<KeySpec>> = listOf(
        listOf("€", "£", "¥", "₹", "~", "`", "^", "|", "•", "…").map { KeySpec(it) },
        listOf("*", "×", "÷", "=", "≠", "≤", "≥", "±", "°", "\\").map { KeySpec(it) },
        listOf("←", "→", "↑", "↓", "↔", "‘", "’", "“", "”").map { KeySpec(it) }
    )

    // Page 2 extra legal/bracket signs accessible as bottom-row extras
    val extraSignsRow: List<KeySpec> = listOf(
        KeySpec("©"), KeySpec("®"), KeySpec("™"), KeySpec("<"), KeySpec(">"),
        KeySpec("["), KeySpec("]"), KeySpec("{"), KeySpec("}"), KeySpec("—")
    )
}
