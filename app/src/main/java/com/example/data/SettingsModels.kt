package com.example.data

import com.example.asr.AudioSourcePreference
import com.example.asr.VadStrictness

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

enum class BanglaLayoutMode(val displayBn: String, val displayEn: String) {
    TRADITIONAL("প্রচলিত বাংলা", "Traditional Bangla"),
    PHONETIC("ফোনেটিক (Avro)", "Phonetic (Roman→বাংলা)")
}

enum class ThemeMode(val displayBn: String, val displayEn: String) {
    SYSTEM("সিস্টেম", "System"),
    LIGHT("হালকা", "Light"),
    DARK("ডার্ক", "Dark")
}

enum class AccentTheme(val displayBn: String, val displayEn: String) {
    TEAL("টিল", "River Teal"),
    CRIMSON("লালচে", "Jamdani Crimson"),
    AMBER("সোনালি", "Warm Amber")
}

enum class KeyboardHeight(val displayBn: String, val displayEn: String, val keyHeightDp: Int) {
    SMALL("ছোট", "Small", 44),
    MEDIUM("মাঝারি", "Medium", 50),
    LARGE("বড়", "Large", 58)
}

enum class OneHandedMode(val displayBn: String, val displayEn: String) {
    OFF("বন্ধ", "Off"),
    LEFT("বাম", "Left"),
    RIGHT("ডান", "Right")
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
    val banglaLayoutMode: BanglaLayoutMode = BanglaLayoutMode.TRADITIONAL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentTheme: AccentTheme = AccentTheme.TEAL,
    val keyboardHeight: KeyboardHeight = KeyboardHeight.MEDIUM,
    val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
    val vibrationEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val showNumberRow: Boolean = false,
    val keyPreviewEnabled: Boolean = true,
    val showSuggestions: Boolean = true,
    val autoConvertBanglishOnSpace: Boolean = true,
    val autoCapitalizeEnglish: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    val autoSpaceAfterDictation: Boolean = true,
    val autoPunctuation: Boolean = true,
    val highContrastMode: Boolean = false,
    val numberFormatMode: NumberFormatMode = NumberFormatMode.BANGLA_DIGITS,
    val englishWordMode: EnglishWordMode = EnglishWordMode.KEEP_ENGLISH,
    val audioSourcePreference: AudioSourcePreference = AudioSourcePreference.AUTO,
    val vadStrictness: VadStrictness = VadStrictness.BALANCED,
    val sensitivityProfile: com.example.asr.SensitivityProfile = com.example.asr.SensitivityProfile.NORMAL,
    val noiseMode: com.example.asr.NoiseMode = com.example.asr.NoiseMode.QUIET_ROOM,
    val voiceCalibration: com.example.asr.VoiceCalibrationData = com.example.asr.VoiceCalibrationData(),
    val showKeyBorders: Boolean = true,
    val elderVoiceMode: Boolean = false,
    val longDictationMode: Boolean = false,
    val accessibilityLargeMode: Boolean = false,
    val clipboardEnabled: Boolean = true,
    val clipboardMaxItems: Int = 30,
    val clipboardAutoClearHours: Int = 24,
    val lastDictatedSentence: String = "",
    val recentEmojis: List<String> = emptyList()
)
