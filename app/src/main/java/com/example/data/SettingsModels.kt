package com.example.data

enum class KeyboardLanguage(val code: String, val displayBn: String, val displayEn: String) {
    BANGLA("bn", "বাংলা", "Bangla"),
    BANGLISH("banglish", "Banglish", "Banglish"),
    ENGLISH("en", "EN", "English");

    fun next(): KeyboardLanguage = when (this) {
        BANGLA -> BANGLISH
        BANGLISH -> ENGLISH
        ENGLISH -> BANGLA
    }
}

enum class ThemeMode(val displayBn: String, val displayEn: String) {
    SYSTEM("সিস্টেম", "System"),
    LIGHT("হালকা", "Light"),
    DARK("ডার্ক", "Dark")
}

enum class KeyboardHeight(val displayBn: String, val displayEn: String, val keyHeightDp: Int) {
    SMALL("ছোট", "Small", 46),
    MEDIUM("মাঝারি", "Medium", 52),
    LARGE("বড়", "Large", 60)
}

enum class NumberFormatMode(val displayBn: String, val displayEn: String) {
    WORDS("শব্দে রাখুন", "Keep Bangla words"),
    BANGLA_DIGITS("বাংলা সংখ্যা (১২৩)", "Bangla digits"),
    ENGLISH_DIGITS("ইংরেজি সংখ্যা (123)", "English digits")
}

enum class EnglishWordMode(val displayBn: String, val displayEn: String) {
    KEEP_ENGLISH("ইংরেজিতে রাখুন", "Keep English spelling"),
    CONVERT_BANGLA("বাংলা বানানে লিখুন", "Transliterate to Bangla")
}

data class KothaKeySettings(
    val defaultLanguage: KeyboardLanguage = KeyboardLanguage.BANGLA,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val keyboardHeight: KeyboardHeight = KeyboardHeight.MEDIUM,
    val vibrationEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val autoSpaceAfterDictation: Boolean = true,
    val autoPunctuation: Boolean = true,
    val numberFormatMode: NumberFormatMode = NumberFormatMode.BANGLA_DIGITS,
    val englishWordMode: EnglishWordMode = EnglishWordMode.KEEP_ENGLISH,
    val accessibilityLargeMode: Boolean = false,
    val lastDictatedSentence: String = ""
)
