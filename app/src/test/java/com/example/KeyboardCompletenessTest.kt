package com.example

import com.example.ime.KeySpec
import com.example.ime.KeyboardLayouts
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardCompletenessTest {

    private fun collectOutputs(vararg rows: List<KeySpec>): Set<String> {
        val out = mutableSetOf<String>()
        for (row in rows) {
            for (spec in row) {
                out.add(spec.output)
                out.addAll(spec.alternates)
            }
        }
        return out
    }

    @Test
    fun allBanglaVowelsConsonantsMatrasAndSignsAreReachable() {
        val reachable = collectOutputs(
            KeyboardLayouts.banglaNumberRow,
            KeyboardLayouts.banglaContextualRow,
            *KeyboardLayouts.banglaPrimaryRows.toTypedArray(),
            *KeyboardLayouts.banglaShiftedRows.toTypedArray(),
            *KeyboardLayouts.banglaSymbolsRows.toTypedArray(),
            *KeyboardLayouts.banglaSymbolsPage2Rows.toTypedArray(),
            KeyboardLayouts.extraSignsRow
        )

        val vowels = listOf("অ", "আ", "ই", "ঈ", "উ", "ঊ", "ঋ", "এ", "ঐ", "ও", "ঔ")
        val consonants = listOf(
            "ক", "খ", "গ", "ঘ", "ঙ", "চ", "ছ", "জ", "ঝ", "ঞ",
            "ট", "ঠ", "ড", "ঢ", "ণ", "ত", "থ", "দ", "ধ", "ন",
            "প", "ফ", "ব", "ভ", "ম", "য", "র", "ল", "শ", "ষ", "স", "হ",
            "ড়", "ঢ়", "য়", "ৎ"
        )
        val matrasAndSigns = listOf("া", "ি", "ী", "ু", "ূ", "ৃ", "ে", "ৈ", "ো", "ৌ", "ং", "ঃ", "ঁ", "্", "়")
        val requiredConjuncts = listOf("ক্ষ", "জ্ঞ", "ঞ্চ", "ঞ্জ", "ট্ট", "ড্ড", "ণ্ট", "স্ত্র", "শ্র", "হ্ম", "হ্ন", "হ্ল")
        val banglaDigits = listOf("০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯")

        val missing = (vowels + consonants + matrasAndSigns + requiredConjuncts + banglaDigits)
            .filterNot { it in reachable }
        assertTrue("Missing Bangla characters/conjuncts: $missing", missing.isEmpty())
    }

    @Test
    fun allEnglishDigitsCurrencyMathArrowsAndLegalSignsAreReachable() {
        val reachable = collectOutputs(
            KeyboardLayouts.englishNumberRow,
            *KeyboardLayouts.englishLowerRows.toTypedArray(),
            *KeyboardLayouts.englishUpperRows.toTypedArray(),
            *KeyboardLayouts.englishSymbolsRows.toTypedArray(),
            *KeyboardLayouts.englishSymbolsPage2Rows.toTypedArray(),
            KeyboardLayouts.extraSignsRow
        )

        val digits = ('0'..'9').map { it.toString() }
        val currency = listOf("৳", "$", "€", "£", "¥", "₹")
        val math = listOf("+", "-", "*", "×", "÷", "=", "≠", "≤", "≥", "±", "%", "°")
        val arrows = listOf("←", "→", "↑", "↓", "↔")
        val bracketsAndLegal = listOf("(", ")", "[", "]", "{", "}", "<", ">", "©", "®", "™")

        val missing = (digits + currency + math + arrows + bracketsAndLegal)
            .filterNot { it in reachable }
        assertTrue("Missing English/symbol elements: $missing", missing.isEmpty())
    }
}
