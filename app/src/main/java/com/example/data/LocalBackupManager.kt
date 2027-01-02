package com.example.data

import com.example.asr.AudioSourcePreference
import com.example.asr.NoiseMode
import com.example.asr.SensitivityProfile
import com.example.asr.VadStrictness
import com.example.data.db.DictionaryWord
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure local JSON backup/restore serializer for settings, personal dictionary,
 * and pinned clipboard items. Uses zero network and zero storage permissions (SAF only).
 */
object LocalBackupManager {
    private const val BACKUP_FORMAT = "kothakey-local-backup-v1"

    fun encode(
        settings: KothaKeySettings,
        dictionary: List<DictionaryWord>,
        pinnedClips: List<String>
    ): String {
        val root = JSONObject()
        root.put("format", BACKUP_FORMAT)
        root.put("exportedAt", System.currentTimeMillis())

        val s = JSONObject().apply {
            put("defaultLanguage", settings.defaultLanguage.name)
            put("banglaLayoutMode", settings.banglaLayoutMode.name)
            put("themeMode", settings.themeMode.name)
            put("accentTheme", settings.accentTheme.name)
            put("keyboardHeight", settings.keyboardHeight.name)
            put("oneHandedMode", settings.oneHandedMode.name)
            put("vibrationEnabled", settings.vibrationEnabled)
            put("soundEnabled", settings.soundEnabled)
            put("showNumberRow", settings.showNumberRow)
            put("keyPreviewEnabled", settings.keyPreviewEnabled)
            put("showSuggestions", settings.showSuggestions)
            put("autoConvertBanglishOnSpace", settings.autoConvertBanglishOnSpace)
            put("autoCapitalizeEnglish", settings.autoCapitalizeEnglish)
            put("doubleSpacePeriod", settings.doubleSpacePeriod)
            put("autoSpaceAfterDictation", settings.autoSpaceAfterDictation)
            put("autoPunctuation", settings.autoPunctuation)
            put("highContrastMode", settings.highContrastMode)
            put("numberFormatMode", settings.numberFormatMode.name)
            put("englishWordMode", settings.englishWordMode.name)
            put("audioSourcePreference", settings.audioSourcePreference.name)
            put("vadStrictness", settings.vadStrictness.name)
            put("sensitivityProfile", settings.sensitivityProfile.name)
            put("noiseMode", settings.noiseMode.name)
            put("showKeyBorders", settings.showKeyBorders)
            put("elderVoiceMode", settings.elderVoiceMode)
            put("longDictationMode", settings.longDictationMode)
            put("accessibilityLargeMode", settings.accessibilityLargeMode)
            put("clipboardEnabled", settings.clipboardEnabled)
            put("clipboardMaxItems", settings.clipboardMaxItems)
            put("clipboardAutoClearHours", settings.clipboardAutoClearHours)
        }
        root.put("settings", s)

        val dictArr = JSONArray()
        dictionary.forEach { w ->
            dictArr.put(
                JSONObject().apply {
                    put("word", w.word)
                    put("shortcut", w.shortcut)
                    put("category", w.category)
                }
            )
        }
        root.put("dictionary", dictArr)

        val pinArr = JSONArray()
        pinnedClips.forEach { pinArr.put(it) }
        root.put("pinnedClips", pinArr)

        return root.toString(2)
    }

    data class DecodedBackup(
        val settings: KothaKeySettings,
        val words: List<Triple<String, String, String>>,
        val pinnedClips: List<String>
    )

    fun decode(rawJson: String): Result<DecodedBackup> = runCatching {
        val root = JSONObject(rawJson)
        require(root.optString("format") == BACKUP_FORMAT) { "Invalid backup format" }

        val s = root.optJSONObject("settings") ?: JSONObject()
        val settings = KothaKeySettings(
            defaultLanguage = enumOr(s.optString("defaultLanguage"), KeyboardLanguage.BANGLA),
            banglaLayoutMode = enumOr(s.optString("banglaLayoutMode"), BanglaLayoutMode.TRADITIONAL),
            themeMode = enumOr(s.optString("themeMode"), ThemeMode.SYSTEM),
            accentTheme = enumOr(s.optString("accentTheme"), AccentTheme.TEAL),
            keyboardHeight = enumOr(s.optString("keyboardHeight"), KeyboardHeight.MEDIUM),
            oneHandedMode = enumOr(s.optString("oneHandedMode"), OneHandedMode.OFF),
            vibrationEnabled = s.optBoolean("vibrationEnabled", true),
            soundEnabled = s.optBoolean("soundEnabled", false),
            showNumberRow = s.optBoolean("showNumberRow", false),
            keyPreviewEnabled = s.optBoolean("keyPreviewEnabled", true),
            showSuggestions = s.optBoolean("showSuggestions", true),
            autoConvertBanglishOnSpace = s.optBoolean("autoConvertBanglishOnSpace", true),
            autoCapitalizeEnglish = s.optBoolean("autoCapitalizeEnglish", true),
            doubleSpacePeriod = s.optBoolean("doubleSpacePeriod", true),
            autoSpaceAfterDictation = s.optBoolean("autoSpaceAfterDictation", true),
            autoPunctuation = s.optBoolean("autoPunctuation", true),
            highContrastMode = s.optBoolean("highContrastMode", false),
            numberFormatMode = enumOr(s.optString("numberFormatMode"), NumberFormatMode.BANGLA_DIGITS),
            englishWordMode = enumOr(s.optString("englishWordMode"), EnglishWordMode.KEEP_ENGLISH),
            audioSourcePreference = enumOr(s.optString("audioSourcePreference"), AudioSourcePreference.AUTO),
            vadStrictness = enumOr(s.optString("vadStrictness"), VadStrictness.BALANCED),
            sensitivityProfile = enumOr(s.optString("sensitivityProfile"), SensitivityProfile.NORMAL),
            noiseMode = enumOr(s.optString("noiseMode"), NoiseMode.QUIET_ROOM),
            showKeyBorders = s.optBoolean("showKeyBorders", true),
            elderVoiceMode = s.optBoolean("elderVoiceMode", false),
            longDictationMode = s.optBoolean("longDictationMode", false),
            accessibilityLargeMode = s.optBoolean("accessibilityLargeMode", false),
            clipboardEnabled = s.optBoolean("clipboardEnabled", true),
            clipboardMaxItems = s.optInt("clipboardMaxItems", 30).coerceIn(5, 100),
            clipboardAutoClearHours = s.optInt("clipboardAutoClearHours", 24).coerceAtLeast(0)
        )

        val dictArr = root.optJSONArray("dictionary") ?: JSONArray()
        val words = mutableListOf<Triple<String, String, String>>()
        for (i in 0 until dictArr.length()) {
            val o = dictArr.optJSONObject(i) ?: continue
            val word = o.optString("word").trim()
            if (word.isNotEmpty()) {
                words.add(Triple(word, o.optString("shortcut").trim(), o.optString("category", "শব্দ")))
            }
        }

        val pinArr = root.optJSONArray("pinnedClips") ?: JSONArray()
        val pins = mutableListOf<String>()
        for (i in 0 until pinArr.length()) {
            val txt = pinArr.optString(i)
            if (txt.isNotBlank()) pins.add(txt)
        }

        DecodedBackup(settings, words, pins)
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String, default: T): T {
        return enumValues<T>().firstOrNull { it.name == name } ?: default
    }
}
