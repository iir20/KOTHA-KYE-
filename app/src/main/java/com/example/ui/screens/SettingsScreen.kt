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
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Shield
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
import com.example.asr.TinyAsrModelInfo
import com.example.data.EnglishWordMode
import com.example.data.KeyboardHeight
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeySettings
import com.example.data.NumberFormatMode
import com.example.data.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: KothaKeySettings,
    modelInfo: TinyAsrModelInfo,
    onLanguageChange: (KeyboardLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onHeightChange: (KeyboardHeight) -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onAutoSpaceChange: (Boolean) -> Unit,
    onAutoPunctuationChange: (Boolean) -> Unit,
    onNumberFormatChange: (NumberFormatMode) -> Unit,
    onEnglishWordModeChange: (EnglishWordMode) -> Unit,
    onAccessibilityModeChange: (Boolean) -> Unit,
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
                    text = "Everything is stored locally on your phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // General Layout & Appearance
        item {
            SettingsSectionCard("কিবোর্ড ও থিম · Appearance", Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                ChipSettingRow(
                    titleBn = "ডিফল্ট ভাষা",
                    subtitleEn = "Default keyboard language"
                ) {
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
                ChipSettingRow(
                    titleBn = "থিম",
                    subtitleEn = "System / Light / Dark"
                ) {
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
                ChipSettingRow(
                    titleBn = "কিবোর্ড উচ্চতা",
                    subtitleEn = "Key height for comfortable typing"
                ) {
                    KeyboardHeight.entries.forEach { height ->
                        FilterChip(
                            selected = settings.keyboardHeight == height,
                            onClick = { onHeightChange(height) },
                            label = { Text(height.displayBn) }
                        )
                    }
                }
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

        // Tactile Feedback
        item {
            SettingsSectionCard("স্পর্শ ও শব্দ · Feedback", Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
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

        // Voice & Rule-based Bangla Text Intelligence
        item {
            SettingsSectionCard("বাংলা ভয়েস ও টেক্সট · Intelligence", Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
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
                ChipSettingRow(
                    titleBn = "সংখ্যা ফরম্যাট",
                    subtitleEn = "How spoken Bangla numbers are written"
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NumberFormatMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.numberFormatMode == mode,
                                onClick = { onNumberFormatChange(mode) },
                                label = { Text(mode.displayBn) }
                            )
                        }
                    }
                }
                SectionDivider()
                ChipSettingRow(
                    titleBn = "ইংরেজি শব্দের ব্যবহার",
                    subtitleEn = "Facebook, WhatsApp, office, meeting, class..."
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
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
                            "ভয়েস ফোনেই থাকে · Apache 2.0 attribution",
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            chips()
        }
    }
}
