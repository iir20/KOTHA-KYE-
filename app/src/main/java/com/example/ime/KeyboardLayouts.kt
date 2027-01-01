package com.example.ime

data class KeySpec(
    val label: String,
    val output: String = label,
    val weight: Float = 1f,
    val isSpecial: Boolean = false
)

object KeyboardLayouts {

    val banglaPrimaryRows: List<List<KeySpec>> = listOf(
        listOf("া", "ি", "ী", "ু", "ূ", "ে", "ৈ", "ো", "ৌ", "্").map { KeySpec(it, it, isSpecial = false) },
        listOf("ক", "খ", "গ", "ঘ", "চ", "ছ", "জ", "ঝ", "ট", "ঠ").map { KeySpec(it) },
        listOf("ড", "ঢ", "ণ", "ত", "থ", "দ", "ধ", "ন", "প", "ফ").map { KeySpec(it) },
        listOf("ব", "ভ", "ম", "য", "র", "ল", "শ", "স", "হ", "।").map { KeySpec(it) }
    )

    val banglaShiftedRows: List<List<KeySpec>> = listOf(
        listOf("অ", "আ", "ই", "ঈ", "উ", "ঊ", "ঋ", "এ", "ঐ", "ও").map { KeySpec(it) },
        listOf("ঔ", "ঙ", "ঞ", "ষ", "ড়", "ঢ়", "য়", "ৎ", "ং", "ঃ").map { KeySpec(it) },
        listOf("ঁ", "ৃ", "্", "্য", "্র", "্র", "ক্ষ", "জ্ঞ", "ত্র", "শ্র").map { KeySpec(it) },
        listOf("০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯").map { KeySpec(it) }
    )

    val englishLowerRows: List<List<KeySpec>> = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").map { KeySpec(it) },
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").map { KeySpec(it) },
        listOf("z", "x", "c", "v", "b", "n", "m").map { KeySpec(it) }
    )

    val englishUpperRows: List<List<KeySpec>> = listOf(
        listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P").map { KeySpec(it) },
        listOf("A", "S", "D", "F", "G", "H", "J", "K", "L").map { KeySpec(it) },
        listOf("Z", "X", "C", "V", "B", "N", "M").map { KeySpec(it) }
    )

    val banglishQuickRow: List<KeySpec> = listOf(
        "া", "ে", "ো", "্", "।", "ঁ", "ং", "ৎ", ",", "?"
    ).map { KeySpec(it, it, isSpecial = true) }

    val banglaSymbolsRows: List<List<KeySpec>> = listOf(
        listOf("১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০").map { KeySpec(it) },
        listOf("৳", "@", "#", "%", "&", "-", "+", "(", ")", "/").map { KeySpec(it) },
        listOf("।", ",", "?", "!", "'", "\"", ":", ";", "=", "*").map { KeySpec(it) }
    )

    val englishSymbolsRows: List<List<KeySpec>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { KeySpec(it) },
        listOf("@", "#", "৳", "$", "%", "&", "-", "+", "(", ")").map { KeySpec(it) },
        listOf(".", ",", "?", "!", "'", "\"", ":", ";", "/", "*").map { KeySpec(it) }
    )
}
