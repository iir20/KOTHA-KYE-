package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.asr.AudioSourcePreference
import com.example.asr.NoiseMode
import com.example.asr.SensitivityProfile
import com.example.asr.TinyAsrModelInfo
import com.example.asr.VadStrictness
import com.example.data.AccentTheme
import com.example.data.BanglaLayoutMode
import com.example.data.EnglishWordMode
import com.example.data.KeyboardHeight
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeySettings
import com.example.data.NumberFormatMode
import com.example.data.OneHandedMode
import com.example.data.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: KothaKeySettings,
    modelInfo: TinyAsrModelInfo,
    backupFeedback: String?,
    onLanguageChange: (KeyboardLanguage) -> Unit,
    onBanglaLayoutChange: (BanglaLayoutMode) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentTheme) -> Unit,
    onHighContrastChange: (Boolean) -> Unit,
    onHeightChange: (KeyboardHeight) -> Unit,
    onOneHandedChange: (OneHandedMode) -> Unit,
    onShowNumberRowChange: (Boolean) -> Unit,
    onKeyPreviewChange: (Boolean) -> Unit,
    onShowSuggestionsChange: (Boolean) -> Unit,
    onAutoConvertBanglishChange: (Boolean) -> Unit,
    onAutoCapEnglishChange: (Boolean) -> Unit,
    onDoubleSpacePeriodChange: (Boolean) -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onAutoSpaceChange: (Boolean) -> Unit,
    onAutoPunctuationChange: (Boolean) -> Unit,
    onNumberFormatChange: (NumberFormatMode) -> Unit,
    onEnglishWordModeChange: (EnglishWordMode) -> Unit,
    onAudioSourceChange: (AudioSourcePreference) -> Unit,
    onVadStrictnessChange: (VadStrictness) -> Unit,
    onSensitivityProfileChange: (SensitivityProfile) -> Unit,
    onNoiseModeChange: (NoiseMode) -> Unit,
    onShowKeyBordersChange: (Boolean) -> Unit,
    onElderVoiceModeChange: (Boolean) -> Unit,
    onLongDictationModeChange: (Boolean) -> Unit,
    calibrationUiState: CalibrationUiState,
    onStartNoiseCalibration: () -> Unit,
    onStartSpeechCalibration: () -> Unit,
    onResetCalibration: () -> Unit,
    onAccessibilityModeChange: (Boolean) -> Unit,
    onClipboardEnabledChange: (Boolean) -> Unit,
    onClipboardMaxItemsChange: (Int) -> Unit,
    onClipboardAutoClearChange: (Int) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onImportModel: () -> Unit,
    onUnloadModel: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                Text(
                    text = "সেটিংস",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "সব সেটিংস সাথে সাথে ফোনের ভেতরেই সংরক্ষিত হয়।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Appearance & Layout
        item {
            SettingsSectionCard("কিবোর্ড ও থিম · Appearance", Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                ChipSettingRow("ডিফল্ট ভাষা", "Default keyboard language") {
                    KeyboardLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.defaultLanguage == lang,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(lang.displayBn) },
                            modifier = Modifier.testTag("lang_chip_${lang.code}")
                        )
                    }
                }
                SectionDivider()
                ChipSettingRow("বাংলা লেআউট", "Traditional Bangla or Avro-style Phonetic") {
                    BanglaLayoutMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.banglaLayoutMode == mode,
                            onClick = { onBanglaLayoutChange(mode) },
                            label = { Text(mode.displayBn) }
                        )
                    }
                }
                SectionDivider()
                ChipSettingRow("থিম মোড", "System / Light / Dark") {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            label = { Text(mode.displayBn) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
                SectionDivider()
                ChipSettingRow("অ্যাকসেন্ট রঙ", "Keyboard & mic accent theme") {
                    AccentTheme.entries.forEach { accent ->
                        FilterChip(
                            selected = settings.accentTheme == accent,
                            onClick = { onAccentChange(accent) },
                            label = { Text(accent.displayBn) }
                        )
                    }
                }
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "হাই কনট্রাস্ট মোড",
                    subtitleEn = "Crisper key borders and pure black/white surfaces",
                    checked = settings.highContrastMode,
                    testTag = "high_contrast_switch",
                    onCheckedChange = onHighContrastChange
                )
                SectionDivider()
                ChipSettingRow("কিবোর্ড উচ্চতা", "Key height for comfortable typing") {
                    KeyboardHeight.entries.forEach { height ->
                        FilterChip(
                            selected = settings.keyboardHeight == height,
                            onClick = { onHeightChange(height) },
                            label = { Text(height.displayBn) }
                        )
                    }
                }
                SectionDivider()
                ChipSettingRow("এক-হাতে টাইপিং মোড", "One-handed keyboard layout") {
                    OneHandedMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.oneHandedMode == mode,
                            onClick = { onOneHandedChange(mode) },
                            label = { Text(mode.displayBn) }
                        )
                    }
                }
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "কী বর্ডার দেখান",
                    subtitleEn = "Show subtle border around each key for sharper separation",
                    checked = settings.showKeyBorders,
                    testTag = "key_borders_switch",
                    onCheckedChange = onShowKeyBordersChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "বয়স্ক ও সহজ ভয়েস মোড",
                    subtitleEn = "Elder Voice Mode: huge mic button & simple layout",
                    checked = settings.elderVoiceMode,
                    testTag = "elder_voice_switch",
                    onCheckedChange = onElderVoiceModeChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "বড় টেক্সট ও সহজ মোড",
                    subtitleEn = "Accessibility mode: larger keys & bigger mic button",
                    checked = settings.accessibilityLargeMode,
                    testTag = "accessibility_switch",
                    onCheckedChange = onAccessibilityModeChange
                )
            }
        }

        // Fast Typing Controls
        item {
            SettingsSectionCard("টাইপিং ও স্পর্শ · Typing", Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                SwitchSettingRow(
                    titleBn = "উপরে সংখ্যা সারি",
                    subtitleEn = "Show dedicated number row above letters",
                    checked = settings.showNumberRow,
                    testTag = "number_row_switch",
                    onCheckedChange = onShowNumberRowChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "কী প্রিভিউ পপআপ",
                    subtitleEn = "Show magnified letter bubble while pressing keys",
                    checked = settings.keyPreviewEnabled,
                    testTag = "key_preview_switch",
                    onCheckedChange = onKeyPreviewChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "শব্দ সাজেশন বার",
                    subtitleEn = "Show 3-slot Gboard-style Bangla/Banglish suggestions",
                    checked = settings.showSuggestions,
                    testTag = "suggestions_switch",
                    onCheckedChange = onShowSuggestionsChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "স্পেসে অটো বাংলা রূপান্তর",
                    subtitleEn = "Auto-convert high-confidence Banglish words (undo with Backspace)",
                    checked = settings.autoConvertBanglishOnSpace,
                    testTag = "autoconvert_banglish_switch",
                    onCheckedChange = onAutoConvertBanglishChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "ইংরেজি অটো-ক্যাপিটাল",
                    subtitleEn = "Capitalize first letter of English sentences",
                    checked = settings.autoCapitalizeEnglish,
                    testTag = "autocap_switch",
                    onCheckedChange = onAutoCapEnglishChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "ডাবল স্পেসে দাঁড়ি/ডট",
                    subtitleEn = "Tap space twice for । (Bangla) or . (English)",
                    checked = settings.doubleSpacePeriod,
                    testTag = "doublespace_switch",
                    onCheckedChange = onDoubleSpacePeriodChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "কী ভাইব্রেশন",
                    subtitleEn = "Haptic feedback on key tap",
                    checked = settings.vibrationEnabled,
                    testTag = "vibration_switch",
                    onCheckedChange = onVibrationChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "কী শব্দ",
                    subtitleEn = "Play subtle click sound on tap",
                    checked = settings.soundEnabled,
                    testTag = "sound_switch",
                    onCheckedChange = onSoundChange
                )
            }
        }

        // Clipboard Settings
        item {
            SettingsSectionCard("ক্লিপবোর্ড · Clipboard", Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                SwitchSettingRow(
                    titleBn = "ক্লিপবোর্ড হিস্ট্রি চালু রাখুন",
                    subtitleEn = "Local only; password fields are never captured",
                    checked = settings.clipboardEnabled,
                    testTag = "clipboard_enabled_switch",
                    onCheckedChange = onClipboardEnabledChange
                )
                SectionDivider()
                ChipSettingRow("সর্বোচ্চ ক্লিপ সংখ্যা", "Maximum unpinned items kept") {
                    listOf(15, 30, 50, 100).forEach { count ->
                        FilterChip(
                            selected = settings.clipboardMaxItems == count,
                            onClick = { onClipboardMaxItemsChange(count) },
                            label = { Text("$count") }
                        )
                    }
                }
                SectionDivider()
                ChipSettingRow("স্বয়ংক্রিয় মুছে ফেলা", "Auto-clear unpinned clips (pinned stay saved)") {
                    listOf(1 to "১ ঘণ্টা", 6 to "৬ ঘণ্টা", 24 to "২৪ ঘণ্টা", 0 to "কখনো নয়").forEach { (hours, label) ->
                        FilterChip(
                            selected = settings.clipboardAutoClearHours == hours,
                            onClick = { onClipboardAutoClearChange(hours) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Voice & Rule-based Bangla Text Intelligence
        item {
            SettingsSectionCard("বাংলা ভয়েস ও টেক্সট · Voice", Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                SwitchSettingRow(
                    titleBn = "ডিকটেশনের পর অটো স্পেস",
                    subtitleEn = "Automatically append a space after dictated text",
                    checked = settings.autoSpaceAfterDictation,
                    testTag = "autospace_switch",
                    onCheckedChange = onAutoSpaceChange
                )
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "অটো যতিচিহ্ন কমান্ড",
                    subtitleEn = "Rule-based: কমা, দাঁড়ি, প্রশ্নবোধক চিহ্ন, নতুন লাইন",
                    checked = settings.autoPunctuation,
                    testTag = "autopunct_switch",
                    onCheckedChange = onAutoPunctuationChange
                )
                SectionDivider()
                ChipSettingRow("মাইক্রোফোন সোর্স", "Test VOICE_RECOGNITION vs MIC on Nothing Phone") {
                    AudioSourcePreference.entries.forEach { src ->
                        FilterChip(
                            selected = settings.audioSourcePreference == src,
                            onClick = { onAudioSourceChange(src) },
                            label = { Text(src.displayBn) }
                        )
                    }
                }
                SectionDivider()
                ChipSettingRow("নীরবতা ফিল্টার (Speech Gate)", "Stricter ignores room/fan/breath noise") {
                    VadStrictness.entries.forEach { strict ->
                        FilterChip(
                            selected = settings.vadStrictness == strict,
                            onClick = { onVadStrictnessChange(strict) },
                            label = { Text(strict.displayBn) }
                        )
                    }
                }
                SectionDivider()
                ChipSettingRow("মাইক সংবেদনশীলতা (দূরত্ব)", "Normal works at 25–45 cm with adaptive AGC") {
                    SensitivityProfile.entries.forEach { prof ->
                        FilterChip(
                            selected = settings.sensitivityProfile == prof,
                            onClick = { onSensitivityProfileChange(prof) },
                            label = { Text(prof.displayBn) },
                            modifier = Modifier.testTag("sensitivity_chip_${prof.name.lowercase()}")
                        )
                    }
                }
                SectionDivider()
                ChipSettingRow("পরিবেশের নয়েজ মোড", "Adjusts SNR gate & hardware NS/AEC for your surroundings") {
                    NoiseMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.noiseMode == mode,
                            onClick = { onNoiseModeChange(mode) },
                            label = { Text(mode.displayBn) },
                            modifier = Modifier.testTag("noise_mode_chip_${mode.name.lowercase()}")
                        )
                    }
                }
                SectionDivider()
                SwitchSettingRow(
                    titleBn = "দীর্ঘ ডিকটেশন মোড",
                    subtitleEn = "Prefer sustained listening for longer paragraphs",
                    checked = settings.longDictationMode,
                    testTag = "long_dictation_switch",
                    onCheckedChange = onLongDictationModeChange
                )
                SectionDivider()
                VoiceCalibrationBlock(
                    calibration = settings.voiceCalibration,
                    uiState = calibrationUiState,
                    onStartNoiseStep = onStartNoiseCalibration,
                    onStartSpeechStep = onStartSpeechCalibration,
                    onReset = onResetCalibration
                )
                SectionDivider()
                ChipSettingRow("সংখ্যা ফরম্যাট", "How spoken Bangla numbers are written") {
                    NumberFormatMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.numberFormatMode == mode,
                            onClick = { onNumberFormatChange(mode) },
                            label = { Text(mode.displayBn) }
                        )
                    }
                }
                SectionDivider()
                ChipSettingRow("ইংরেজি শব্দের ব্যবহার", "Facebook, WhatsApp, office, meeting, class...") {
                    EnglishWordMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.englishWordMode == mode,
                            onClick = { onEnglishWordModeChange(mode) },
                            label = { Text(mode.displayBn) }
                        )
                    }
                }
            }
        }

        // Local Backup & Restore (SAF JSON, zero network/storage permissions)
        item {
            SettingsSectionCard("লোকাল ব্যাকআপ ও রিস্টোর · Backup", Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                Text(
                    text = "Export or import your settings, personal dictionary, and pinned clipboard items as a local JSON file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f).testTag("export_backup_btn")
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("এক্সপোর্ট")
                    }
                    OutlinedButton(
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f).testTag("import_backup_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ইমপোর্ট")
                    }
                }
                if (!backupFeedback.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = backupFeedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // TinyASR Model Info
        item {
            SettingsSectionCard("TinyASR মডেল ও স্টোরেজ · Model", Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${modelInfo.expectedModelFileName} (${modelInfo.sizeDisplayMb})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${modelInfo.statusLabelBn} · ${modelInfo.license}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "FLEURS bn: ${modelInfo.benchmarkFleursWer}  |  CV17 bn: ${modelInfo.benchmarkCv17Wer}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onImportModel, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("মডেল ইমপোর্ট")
                    }
                    if (modelInfo.isModelLoadedInMemory) {
                        OutlinedButton(onClick = onUnloadModel, modifier = Modifier.weight(1f)) {
                            Text("RAM খালি করুন")
                        }
                    }
                }
            }
        }

        // Privacy & Attribution Link
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .clickable(onClick = onOpenPrivacy)
                    .testTag("open_privacy_btn"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("গোপনীয়তা ও লাইসেন্স", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "ভয়েস ও ক্লিপবোর্ড ফোনেই থাকে · Clear All Local Data",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 10.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun SwitchSettingRow(
    titleBn: String,
    subtitleEn: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(titleBn, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitleEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipSettingRow(
    titleBn: String,
    subtitleEn: String,
    chips: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column {
            Text(titleBn, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitleEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            chips()
        }
    }
}
