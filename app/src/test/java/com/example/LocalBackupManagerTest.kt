package com.example

import com.example.data.AccentTheme
import com.example.data.KeyboardHeight
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeySettings
import com.example.data.LocalBackupManager
import com.example.data.OneHandedMode
import com.example.data.ThemeMode
import com.example.data.db.DictionaryWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalBackupManagerTest {

    @Test
    fun encodeAndDecodeRoundTripPreservesSettingsDictionaryAndPinnedClips() {
        val originalSettings = KothaKeySettings(
            defaultLanguage = KeyboardLanguage.BANGLISH,
            themeMode = ThemeMode.DARK,
            accentTheme = AccentTheme.CRIMSON,
            keyboardHeight = KeyboardHeight.LARGE,
            oneHandedMode = OneHandedMode.RIGHT,
            showNumberRow = true,
            keyPreviewEnabled = false,
            showSuggestions = false,
            autoCapitalizeEnglish = false,
            doubleSpacePeriod = false,
            highContrastMode = true,
            clipboardEnabled = true,
            clipboardMaxItems = 50,
            clipboardAutoClearHours = 6
        )
        val words = listOf(
            DictionaryWord(word = "রাতুল", shortcut = "ratul", category = "নাম"),
            DictionaryWord(word = "ঢাকা", shortcut = "dhaka", category = "স্থান")
        )
        val pins = listOf("গুরুত্বপূর্ণ ঠিকানা", "Important note")

        val json = LocalBackupManager.encode(originalSettings, words, pins)
        val decoded = LocalBackupManager.decode(json).getOrThrow()

        assertEquals(KeyboardLanguage.BANGLISH, decoded.settings.defaultLanguage)
        assertEquals(ThemeMode.DARK, decoded.settings.themeMode)
        assertEquals(AccentTheme.CRIMSON, decoded.settings.accentTheme)
        assertEquals(KeyboardHeight.LARGE, decoded.settings.keyboardHeight)
        assertEquals(OneHandedMode.RIGHT, decoded.settings.oneHandedMode)
        assertTrue(decoded.settings.showNumberRow)
        assertTrue(decoded.settings.highContrastMode)
        assertEquals(50, decoded.settings.clipboardMaxItems)
        assertEquals(6, decoded.settings.clipboardAutoClearHours)
        assertEquals(2, decoded.words.size)
        assertEquals("রাতুল", decoded.words[0].first)
        assertEquals(pins, decoded.pinnedClips)
    }

    @Test
    fun rejectsUnknownBackupFormat() {
        val bad = """{"format":"wrong-format","settings":{}}"""
        assertTrue(LocalBackupManager.decode(bad).isFailure)
    }
}
