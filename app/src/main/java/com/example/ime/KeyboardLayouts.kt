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
 * Precomputed immutable keyboard layouts so zero allocations occur during key press/draw.
 * Includes rich long-press alternates for Bangla matras, conjuncts (ক্ষ, জ্ঞ, ঞ্চ, স্ত্র, র্ক, র্য),
 * nukta letters (ড়, ঢ়, য়), chandrabindu/anusvara/visarga/khanda ta, and numerals.
 */
object KeyboardLayouts {

    val banglaNumberRow: List<KeySpec> = listOf("১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০")
        .map { KeySpec(it, it, isSpecial = true) }

    val englishNumberRow: List<KeySpec> = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        .map { KeySpec(it, it, isSpecial = true) }

    val banglaPrimaryRows: List<List<KeySpec>> = listOf(
        listOf(
            KeySpec("া", alternates = listOf("আ", "অ")),
            KeySpec("ি", alternates = listOf("ই")),
            KeySpec("ী", alternates = listOf("ঈ")),
            KeySpec("ু", alternates = listOf("উ")),
            KeySpec("ূ", alternates = listOf("ঊ")),
            KeySpec("ে", alternates = listOf("এ")),
            KeySpec("ৈ", alternates = listOf("ঐ")),
            KeySpec("ো", alternates = listOf("ও")),
            KeySpec("ৌ", alternates = listOf("ঔ")),
            KeySpec("্", alternates = listOf("ঁ", "ং", "ঃ", "ৃ"))
        ),
        listOf(
            KeySpec("ক", alternates = listOf("ক্ষ", "ক্ট", "ক্র", "র্ক")),
            KeySpec("খ"),
            KeySpec("গ", alternates = listOf("গ্র", "জ্ঞ", "গ্ন")),
            KeySpec("ঘ"),
            KeySpec("চ", alternates = listOf("চ্ছ", "চ্চ", "ঞ্চ")),
            KeySpec("ছ"),
            KeySpec("জ", alternates = listOf("জ্ঞ", "জ্জ")),
            KeySpec("ঝ"),
            KeySpec("ট", alternates = listOf("ট্ট", "ট্র")),
            KeySpec("ঠ")
        ),
        listOf(
            KeySpec("ড", alternates = listOf("ড়", "ড্ড")),
            KeySpec("ঢ", alternates = listOf("ঢ়")),
            KeySpec("ণ", alternates = listOf("ণ্ট", "ণ্ড", "ঞ্চ")),
            KeySpec("ত", alternates = listOf("ৎ", "ত্র", "ত্ত", "স্ত")),
            KeySpec("থ"),
            KeySpec("দ", alternates = listOf("দ্ধ", "দ্র", "ন্দ")),
            KeySpec("ধ"),
            KeySpec("ন", alternates = listOf("ন্ত", "ন্ধ", "ন্ন", "ঞ্চ")),
            KeySpec("প", alternates = listOf("প্র", "প্ত", "প্ল")),
            KeySpec("ফ")
        ),
        listOf(
            KeySpec("ব", alternates = listOf("ব্র", "ব্ব", "ব্দ")),
            KeySpec("ভ"),
            KeySpec("ম", alternates = listOf("ম্ব", "ম্ম", "ম্প")),
            KeySpec("য", alternates = listOf("য়", "্য", "র্য")),
            KeySpec("র", alternates = listOf("্র", "র্", "র্ক", "র্য")),
            KeySpec("ল", alternates = listOf("ল্ল", "ল্প")),
            KeySpec("শ", alternates = listOf("ষ", "শ্র", "শ্ব")),
            KeySpec("স", alternates = listOf("স্ত", "স্ত্র", "স্প", "স্ব"))
        )
    )

    val banglaShiftedRows: List<List<KeySpec>> = listOf(
        listOf("অ", "আ", "ই", "ঈ", "উ", "ঊ", "ঋ", "এ", "ঐ", "ও").map { KeySpec(it) },
        listOf("ঔ", "ঙ", "ঞ", "ষ", "ড়", "ঢ়", "য়", "ৎ", "ং", "ঃ").map { KeySpec(it) },
        listOf("ঁ", "ৃ", "্", "্য", "্র", "র্", "ক্ষ", "জ্ঞ", "ঞ্চ", "স্ত্র").map { KeySpec(it) },
        listOf("হ", "র্ক", "র্য", "।", ",", "?", "!", "৳").map { KeySpec(it) }
    )

    val englishLowerRows: List<List<KeySpec>> = listOf(
        listOf(
            KeySpec("q", alternates = listOf("1")),
            KeySpec("w", alternates = listOf("2")),
            KeySpec("e", alternates = listOf("3")),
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
        listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P").map { KeySpec(it) },
        listOf("A", "S", "D", "F", "G", "H", "J", "K", "L").map { KeySpec(it) },
        listOf("Z", "X", "C", "V", "B", "N", "M").map { KeySpec(it) }
    )

    val banglishQuickRow: List<KeySpec> = listOf(
        KeySpec("া", isSpecial = true),
        KeySpec("ে", isSpecial = true),
        KeySpec("ো", isSpecial = true),
        KeySpec("্", isSpecial = true),
        KeySpec("।", isSpecial = true, alternates = listOf(".", "?", "!")),
        KeySpec("ঁ", isSpecial = true),
        KeySpec("ং", isSpecial = true),
        KeySpec("ৎ", isSpecial = true),
        KeySpec("য়", isSpecial = true, alternates = listOf("ড়", "ঢ়")),
        KeySpec("?", isSpecial = true, alternates = listOf(",", "!", "৳"))
    )

    val banglaSymbolsRows: List<List<KeySpec>> = listOf(
        listOf("১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০").map { KeySpec(it) },
        listOf("৳", "@", "#", "%", "&", "-", "+", "(", ")", "/").map { KeySpec(it) },
        listOf("।", ",", "?", "!", "'", "\"", ":", ";", "=").map { KeySpec(it) }
    )

    val englishSymbolsRows: List<List<KeySpec>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { KeySpec(it) },
        listOf("@", "#", "৳", "$", "%", "&", "-", "+", "(", ")").map { KeySpec(it) },
        listOf(".", ",", "?", "!", "'", "\"", ":", ";", "/").map { KeySpec(it) }
    )
}
