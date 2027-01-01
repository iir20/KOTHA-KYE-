package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kothaKeyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kothakey_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val KEYBOARD_HEIGHT = stringPreferencesKey("keyboard_height")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val AUTO_SPACE = booleanPreferencesKey("auto_space_after_dictation")
        val AUTO_PUNCTUATION = booleanPreferencesKey("auto_punctuation")
        val NUMBER_FORMAT = stringPreferencesKey("number_format_mode")
        val ENGLISH_WORD_MODE = stringPreferencesKey("english_word_mode")
        val ACCESSIBILITY_LARGE = booleanPreferencesKey("accessibility_large_mode")
        val LAST_DICTATED = stringPreferencesKey("last_dictated_sentence")
    }

    val settingsFlow: Flow<KothaKeySettings> = context.kothaKeyDataStore.data.map { prefs ->
        KothaKeySettings(
            defaultLanguage = prefs[Keys.DEFAULT_LANGUAGE].toEnumOrDefault(KeyboardLanguage.BANGLA),
            themeMode = prefs[Keys.THEME_MODE].toEnumOrDefault(ThemeMode.SYSTEM),
            keyboardHeight = prefs[Keys.KEYBOARD_HEIGHT].toEnumOrDefault(KeyboardHeight.MEDIUM),
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: false,
            autoSpaceAfterDictation = prefs[Keys.AUTO_SPACE] ?: true,
            autoPunctuation = prefs[Keys.AUTO_PUNCTUATION] ?: true,
            numberFormatMode = prefs[Keys.NUMBER_FORMAT].toEnumOrDefault(NumberFormatMode.BANGLA_DIGITS),
            englishWordMode = prefs[Keys.ENGLISH_WORD_MODE].toEnumOrDefault(EnglishWordMode.KEEP_ENGLISH),
            accessibilityLargeMode = prefs[Keys.ACCESSIBILITY_LARGE] ?: false,
            lastDictatedSentence = prefs[Keys.LAST_DICTATED].orEmpty()
        )
    }

    suspend fun setDefaultLanguage(value: KeyboardLanguage) = edit { it[Keys.DEFAULT_LANGUAGE] = value.name }
    suspend fun setThemeMode(value: ThemeMode) = edit { it[Keys.THEME_MODE] = value.name }
    suspend fun setKeyboardHeight(value: KeyboardHeight) = edit { it[Keys.KEYBOARD_HEIGHT] = value.name }
    suspend fun setVibrationEnabled(value: Boolean) = edit { it[Keys.VIBRATION_ENABLED] = value }
    suspend fun setSoundEnabled(value: Boolean) = edit { it[Keys.SOUND_ENABLED] = value }
    suspend fun setAutoSpaceAfterDictation(value: Boolean) = edit { it[Keys.AUTO_SPACE] = value }
    suspend fun setAutoPunctuation(value: Boolean) = edit { it[Keys.AUTO_PUNCTUATION] = value }
    suspend fun setNumberFormatMode(value: NumberFormatMode) = edit { it[Keys.NUMBER_FORMAT] = value.name }
    suspend fun setEnglishWordMode(value: EnglishWordMode) = edit { it[Keys.ENGLISH_WORD_MODE] = value.name }
    suspend fun setAccessibilityLargeMode(value: Boolean) = edit { it[Keys.ACCESSIBILITY_LARGE] = value }
    suspend fun setLastDictatedSentence(value: String) = edit { it[Keys.LAST_DICTATED] = value.take(240) }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.kothaKeyDataStore.edit(block)
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T {
        return this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
    }
}
