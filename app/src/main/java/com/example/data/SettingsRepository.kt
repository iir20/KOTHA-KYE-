package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.asr.AudioSourcePreference
import com.example.asr.NoiseMode
import com.example.asr.SensitivityProfile
import com.example.asr.VadStrictness
import com.example.asr.VoiceCalibrationData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kothaKeyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kothakey_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val BANGLA_LAYOUT_MODE = stringPreferencesKey("bangla_layout_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val KEYBOARD_HEIGHT = stringPreferencesKey("keyboard_height")
        val ONE_HANDED = stringPreferencesKey("one_handed_mode")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SHOW_NUMBER_ROW = booleanPreferencesKey("show_number_row")
        val KEY_PREVIEW = booleanPreferencesKey("key_preview_enabled")
        val SHOW_SUGGESTIONS = booleanPreferencesKey("show_suggestions")
        val AUTO_CONVERT_BANGLISH = booleanPreferencesKey("auto_convert_banglish")
        val AUTO_CAP_ENGLISH = booleanPreferencesKey("auto_cap_english")
        val DOUBLE_SPACE_PERIOD = booleanPreferencesKey("double_space_period")
        val AUTO_SPACE = booleanPreferencesKey("auto_space_after_dictation")
        val AUTO_PUNCTUATION = booleanPreferencesKey("auto_punctuation")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast_mode")
        val NUMBER_FORMAT = stringPreferencesKey("number_format_mode")
        val ENGLISH_WORD_MODE = stringPreferencesKey("english_word_mode")
        val AUDIO_SOURCE_PREF = stringPreferencesKey("audio_source_pref")
        val VAD_STRICTNESS = stringPreferencesKey("vad_strictness")
        val SENSITIVITY_PROFILE = stringPreferencesKey("sensitivity_profile")
        val NOISE_MODE = stringPreferencesKey("noise_mode")
        val CAL_IS_CALIBRATED = booleanPreferencesKey("cal_is_calibrated")
        val CAL_NOISE_FLOOR_RMS = floatPreferencesKey("cal_noise_floor_rms")
        val CAL_SPEECH_RMS = floatPreferencesKey("cal_speech_rms")
        val CAL_GAIN = floatPreferencesKey("cal_gain")
        val CAL_TIME_MS = longPreferencesKey("cal_time_ms")
        val SHOW_KEY_BORDERS = booleanPreferencesKey("show_key_borders")
        val ELDER_VOICE_MODE = booleanPreferencesKey("elder_voice_mode")
        val LONG_DICTATION_MODE = booleanPreferencesKey("long_dictation_mode")
        val ACCESSIBILITY_LARGE = booleanPreferencesKey("accessibility_large_mode")
        val CLIPBOARD_ENABLED = booleanPreferencesKey("clipboard_enabled")
        val CLIPBOARD_MAX_ITEMS = intPreferencesKey("clipboard_max_items")
        val CLIPBOARD_AUTO_CLEAR_HOURS = intPreferencesKey("clipboard_auto_clear_hours")
        val LAST_DICTATED = stringPreferencesKey("last_dictated_sentence")
        val RECENT_EMOJIS = stringPreferencesKey("recent_emojis")
        val PREFERRED_CONVERSIONS = stringPreferencesKey("preferred_banglish_conversions")
    }

    val settingsFlow: Flow<KothaKeySettings> = context.kothaKeyDataStore.data.map { prefs ->
        KothaKeySettings(
            defaultLanguage = prefs[Keys.DEFAULT_LANGUAGE].toEnumOrDefault(KeyboardLanguage.BANGLA),
            banglaLayoutMode = prefs[Keys.BANGLA_LAYOUT_MODE].toEnumOrDefault(BanglaLayoutMode.TRADITIONAL),
            themeMode = prefs[Keys.THEME_MODE].toEnumOrDefault(ThemeMode.SYSTEM),
            accentTheme = prefs[Keys.ACCENT_THEME].toEnumOrDefault(AccentTheme.TEAL),
            keyboardHeight = prefs[Keys.KEYBOARD_HEIGHT].toEnumOrDefault(KeyboardHeight.MEDIUM),
            oneHandedMode = prefs[Keys.ONE_HANDED].toEnumOrDefault(OneHandedMode.OFF),
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: false,
            showNumberRow = prefs[Keys.SHOW_NUMBER_ROW] ?: false,
            keyPreviewEnabled = prefs[Keys.KEY_PREVIEW] ?: true,
            showSuggestions = prefs[Keys.SHOW_SUGGESTIONS] ?: true,
            autoConvertBanglishOnSpace = prefs[Keys.AUTO_CONVERT_BANGLISH] ?: true,
            autoCapitalizeEnglish = prefs[Keys.AUTO_CAP_ENGLISH] ?: true,
            doubleSpacePeriod = prefs[Keys.DOUBLE_SPACE_PERIOD] ?: true,
            autoSpaceAfterDictation = prefs[Keys.AUTO_SPACE] ?: true,
            autoPunctuation = prefs[Keys.AUTO_PUNCTUATION] ?: true,
            highContrastMode = prefs[Keys.HIGH_CONTRAST] ?: false,
            numberFormatMode = prefs[Keys.NUMBER_FORMAT].toEnumOrDefault(NumberFormatMode.BANGLA_DIGITS),
            englishWordMode = prefs[Keys.ENGLISH_WORD_MODE].toEnumOrDefault(EnglishWordMode.KEEP_ENGLISH),
            audioSourcePreference = prefs[Keys.AUDIO_SOURCE_PREF].toEnumOrDefault(AudioSourcePreference.AUTO),
            vadStrictness = prefs[Keys.VAD_STRICTNESS].toEnumOrDefault(VadStrictness.BALANCED),
            sensitivityProfile = prefs[Keys.SENSITIVITY_PROFILE].toEnumOrDefault(SensitivityProfile.NORMAL),
            noiseMode = prefs[Keys.NOISE_MODE].toEnumOrDefault(NoiseMode.QUIET_ROOM),
            voiceCalibration = VoiceCalibrationData(
                isCalibrated = prefs[Keys.CAL_IS_CALIBRATED] ?: false,
                noiseFloorRms = prefs[Keys.CAL_NOISE_FLOOR_RMS] ?: 0.005f,
                normalSpeechRms = prefs[Keys.CAL_SPEECH_RMS] ?: 0.025f,
                recommendedGain = prefs[Keys.CAL_GAIN] ?: 3.0f,
                calibratedAtMs = prefs[Keys.CAL_TIME_MS] ?: 0L
            ),
            showKeyBorders = prefs[Keys.SHOW_KEY_BORDERS] ?: true,
            elderVoiceMode = prefs[Keys.ELDER_VOICE_MODE] ?: false,
            longDictationMode = prefs[Keys.LONG_DICTATION_MODE] ?: false,
            accessibilityLargeMode = prefs[Keys.ACCESSIBILITY_LARGE] ?: false,
            clipboardEnabled = prefs[Keys.CLIPBOARD_ENABLED] ?: true,
            clipboardMaxItems = prefs[Keys.CLIPBOARD_MAX_ITEMS] ?: 30,
            clipboardAutoClearHours = prefs[Keys.CLIPBOARD_AUTO_CLEAR_HOURS] ?: 24,
            lastDictatedSentence = prefs[Keys.LAST_DICTATED].orEmpty(),
            recentEmojis = prefs[Keys.RECENT_EMOJIS]
                ?.split('\u001F')
                ?.filter { it.isNotBlank() }
                .orEmpty()
        )
    }

    suspend fun setDefaultLanguage(value: KeyboardLanguage) = edit { it[Keys.DEFAULT_LANGUAGE] = value.name }
    suspend fun setBanglaLayoutMode(value: BanglaLayoutMode) = edit { it[Keys.BANGLA_LAYOUT_MODE] = value.name }
    suspend fun setThemeMode(value: ThemeMode) = edit { it[Keys.THEME_MODE] = value.name }
    suspend fun setAccentTheme(value: AccentTheme) = edit { it[Keys.ACCENT_THEME] = value.name }
    suspend fun setKeyboardHeight(value: KeyboardHeight) = edit { it[Keys.KEYBOARD_HEIGHT] = value.name }
    suspend fun setOneHandedMode(value: OneHandedMode) = edit { it[Keys.ONE_HANDED] = value.name }
    suspend fun setVibrationEnabled(value: Boolean) = edit { it[Keys.VIBRATION_ENABLED] = value }
    suspend fun setSoundEnabled(value: Boolean) = edit { it[Keys.SOUND_ENABLED] = value }
    suspend fun setShowNumberRow(value: Boolean) = edit { it[Keys.SHOW_NUMBER_ROW] = value }
    suspend fun setKeyPreviewEnabled(value: Boolean) = edit { it[Keys.KEY_PREVIEW] = value }
    suspend fun setShowSuggestions(value: Boolean) = edit { it[Keys.SHOW_SUGGESTIONS] = value }
    suspend fun setAutoConvertBanglishOnSpace(value: Boolean) = edit { it[Keys.AUTO_CONVERT_BANGLISH] = value }
    suspend fun setAutoCapitalizeEnglish(value: Boolean) = edit { it[Keys.AUTO_CAP_ENGLISH] = value }
    suspend fun setDoubleSpacePeriod(value: Boolean) = edit { it[Keys.DOUBLE_SPACE_PERIOD] = value }
    suspend fun setAutoSpaceAfterDictation(value: Boolean) = edit { it[Keys.AUTO_SPACE] = value }
    suspend fun setAutoPunctuation(value: Boolean) = edit { it[Keys.AUTO_PUNCTUATION] = value }
    suspend fun setHighContrastMode(value: Boolean) = edit { it[Keys.HIGH_CONTRAST] = value }
    suspend fun setNumberFormatMode(value: NumberFormatMode) = edit { it[Keys.NUMBER_FORMAT] = value.name }
    suspend fun setEnglishWordMode(value: EnglishWordMode) = edit { it[Keys.ENGLISH_WORD_MODE] = value.name }
    suspend fun setAudioSourcePreference(value: AudioSourcePreference) = edit { it[Keys.AUDIO_SOURCE_PREF] = value.name }
    suspend fun setVadStrictness(value: VadStrictness) = edit { it[Keys.VAD_STRICTNESS] = value.name }
    suspend fun setSensitivityProfile(value: SensitivityProfile) = edit { it[Keys.SENSITIVITY_PROFILE] = value.name }
    suspend fun setNoiseMode(value: NoiseMode) = edit { it[Keys.NOISE_MODE] = value.name }
    suspend fun setVoiceCalibration(data: VoiceCalibrationData) = edit { prefs ->
        prefs[Keys.CAL_IS_CALIBRATED] = data.isCalibrated
        prefs[Keys.CAL_NOISE_FLOOR_RMS] = data.noiseFloorRms
        prefs[Keys.CAL_SPEECH_RMS] = data.normalSpeechRms
        prefs[Keys.CAL_GAIN] = data.recommendedGain
        prefs[Keys.CAL_TIME_MS] = data.calibratedAtMs
    }
    suspend fun resetVoiceCalibration() = edit { prefs ->
        prefs.remove(Keys.CAL_IS_CALIBRATED)
        prefs.remove(Keys.CAL_NOISE_FLOOR_RMS)
        prefs.remove(Keys.CAL_SPEECH_RMS)
        prefs.remove(Keys.CAL_GAIN)
        prefs.remove(Keys.CAL_TIME_MS)
    }
    suspend fun setShowKeyBorders(value: Boolean) = edit { it[Keys.SHOW_KEY_BORDERS] = value }
    suspend fun setElderVoiceMode(value: Boolean) = edit { it[Keys.ELDER_VOICE_MODE] = value }
    suspend fun setLongDictationMode(value: Boolean) = edit { it[Keys.LONG_DICTATION_MODE] = value }
    suspend fun setAccessibilityLargeMode(value: Boolean) = edit { it[Keys.ACCESSIBILITY_LARGE] = value }
    suspend fun setClipboardEnabled(value: Boolean) = edit { it[Keys.CLIPBOARD_ENABLED] = value }
    suspend fun setClipboardMaxItems(value: Int) = edit { it[Keys.CLIPBOARD_MAX_ITEMS] = value.coerceIn(5, 100) }
    suspend fun setClipboardAutoClearHours(value: Int) = edit { it[Keys.CLIPBOARD_AUTO_CLEAR_HOURS] = value.coerceAtLeast(0) }
    suspend fun setLastDictatedSentence(value: String) = edit { it[Keys.LAST_DICTATED] = value.take(240) }
    suspend fun clearRecentEmojis() = edit { it.remove(Keys.RECENT_EMOJIS) }

    val preferredConversionsFlow: Flow<Map<String, String>> = context.kothaKeyDataStore.data.map { prefs ->
        val raw = prefs[Keys.PREFERRED_CONVERSIONS].orEmpty()
        if (raw.isEmpty()) emptyMap()
        else raw.split('\u001F')
            .mapNotNull { pair ->
                val parts = pair.split('\u001E', limit = 2)
                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) parts[0] to parts[1] else null
            }.toMap()
    }

    suspend fun recordPreferredConversion(romanKey: String, chosenOutput: String, maxEntries: Int = 200) = edit { prefs ->
        val key = romanKey.trim().lowercase()
        val value = chosenOutput.trim()
        if (key.isEmpty() || value.isEmpty()) return@edit
        val existing = prefs[Keys.PREFERRED_CONVERSIONS].orEmpty()
            .split('\u001F')
            .mapNotNull { pair ->
                val parts = pair.split('\u001E', limit = 2)
                if (parts.size == 2 && parts[0].isNotBlank() && parts[0] != key) parts[0] to parts[1] else null
            }
        val updated = (listOf(key to value) + existing).take(maxEntries)
        prefs[Keys.PREFERRED_CONVERSIONS] = updated.joinToString("\u001F") { "${it.first}\u001E${it.second}" }
    }

    suspend fun recordRecentEmoji(emoji: String, maxCount: Int = 24) = edit { prefs ->
        val current = prefs[Keys.RECENT_EMOJIS]
            ?.split('\u001F')
            ?.filter { it.isNotBlank() && it != emoji }
            .orEmpty()
        val updated = (listOf(emoji) + current).take(maxCount)
        prefs[Keys.RECENT_EMOJIS] = updated.joinToString("\u001F")
    }

    suspend fun applySettings(s: KothaKeySettings) = edit { prefs ->
        prefs[Keys.DEFAULT_LANGUAGE] = s.defaultLanguage.name
        prefs[Keys.BANGLA_LAYOUT_MODE] = s.banglaLayoutMode.name
        prefs[Keys.THEME_MODE] = s.themeMode.name
        prefs[Keys.ACCENT_THEME] = s.accentTheme.name
        prefs[Keys.KEYBOARD_HEIGHT] = s.keyboardHeight.name
        prefs[Keys.ONE_HANDED] = s.oneHandedMode.name
        prefs[Keys.VIBRATION_ENABLED] = s.vibrationEnabled
        prefs[Keys.SOUND_ENABLED] = s.soundEnabled
        prefs[Keys.SHOW_NUMBER_ROW] = s.showNumberRow
        prefs[Keys.KEY_PREVIEW] = s.keyPreviewEnabled
        prefs[Keys.SHOW_SUGGESTIONS] = s.showSuggestions
        prefs[Keys.AUTO_CONVERT_BANGLISH] = s.autoConvertBanglishOnSpace
        prefs[Keys.AUTO_CAP_ENGLISH] = s.autoCapitalizeEnglish
        prefs[Keys.DOUBLE_SPACE_PERIOD] = s.doubleSpacePeriod
        prefs[Keys.AUTO_SPACE] = s.autoSpaceAfterDictation
        prefs[Keys.AUTO_PUNCTUATION] = s.autoPunctuation
        prefs[Keys.HIGH_CONTRAST] = s.highContrastMode
        prefs[Keys.NUMBER_FORMAT] = s.numberFormatMode.name
        prefs[Keys.ENGLISH_WORD_MODE] = s.englishWordMode.name
        prefs[Keys.AUDIO_SOURCE_PREF] = s.audioSourcePreference.name
        prefs[Keys.VAD_STRICTNESS] = s.vadStrictness.name
        prefs[Keys.SENSITIVITY_PROFILE] = s.sensitivityProfile.name
        prefs[Keys.NOISE_MODE] = s.noiseMode.name
        prefs[Keys.SHOW_KEY_BORDERS] = s.showKeyBorders
        prefs[Keys.ELDER_VOICE_MODE] = s.elderVoiceMode
        prefs[Keys.LONG_DICTATION_MODE] = s.longDictationMode
        prefs[Keys.ACCESSIBILITY_LARGE] = s.accessibilityLargeMode
        prefs[Keys.CLIPBOARD_ENABLED] = s.clipboardEnabled
        prefs[Keys.CLIPBOARD_MAX_ITEMS] = s.clipboardMaxItems
        prefs[Keys.CLIPBOARD_AUTO_CLEAR_HOURS] = s.clipboardAutoClearHours
    }

    suspend fun clearPersonalHistory() = edit { prefs ->
        prefs.remove(Keys.LAST_DICTATED)
        prefs.remove(Keys.RECENT_EMOJIS)
        prefs.remove(Keys.PREFERRED_CONVERSIONS)
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.kothaKeyDataStore.edit(block)
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T {
        return this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
    }
}
