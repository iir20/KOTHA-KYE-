package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.asr.TinyAsrModelInfo

@Composable
fun PrivacyScreen(
    modelInfo: TinyAsrModelInfo,
    onClearAllLocalData: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var showConfirmDialog by remember { mutableStateOf(false) }
    var clearedNotice by remember { mutableStateOf(false) }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("সব লোকাল ডেটা মুছে ফেলবেন?") },
            text = {
                Text("This will permanently delete all saved clipboard items (including pinned clips), your personal dictionary words, recent emojis, and last dictated sentence.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onClearAllLocalData()
                        clearedNotice = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("হ্যাঁ, সব মুছুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("বাতিল") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরে যান")
                }
                Column {
                    Text("গোপনীয়তা ও লাইসেন্স", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Privacy & Open-Source Attribution",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            PrivacyHighlightCard(
                icon = Icons.Default.WifiOff,
                titleBn = "কোনো ইন্টারনেট অনুমতি নেই",
                body = "This app explicitly removes android.permission.INTERNET from its merged manifest. Zero audio or typed text can ever leave your phone.",
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
        }
        item {
            PrivacyHighlightCard(
                icon = Icons.Default.Shield,
                titleBn = "ভয়েস ফোনেই থাকে",
                body = "Speech recognition runs exclusively on-device via Telegram TinyASR. No Google SpeechRecognizer, Gemini, OpenAI, analytics, ads, or accounts. Diagnostic reports contain zero raw audio.",
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
        }
        item {
            PrivacyHighlightCard(
                icon = Icons.Default.ContentPaste,
                titleBn = "ক্লিপবোর্ড লোকাল ও নিরাপদ",
                body = "Copied text is stored only in app-private Room SQLite storage while KothaKey is active (respecting Android 10+ background clipboard limits). Unpinned clips auto-expire per your settings.",
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
        }
        item {
            PrivacyHighlightCard(
                icon = Icons.Default.MicOff,
                titleBn = "পাসওয়ার্ড ঘরে সুরক্ষা",
                body = "When the cursor is inside a password field, microphone dictation, word suggestions, and clipboard capture/display are automatically disabled.",
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
        }
        item {
            PrivacyHighlightCard(
                icon = Icons.Default.Lock,
                titleBn = "লোকাল স্টোরেজ ও ব্যাকআপ",
                body = "Personal dictionary (Room SQLite) and settings (DataStore Preferences) stay strictly on this device. Optional JSON backup/restore uses Android's Storage Access Framework (no broad storage permission).",
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("ডেটা মুছে ফেলুন · Clear All Local Data", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Deletes all clipboard items, personal dictionary words, recent emojis, and dictation history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showConfirmDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("clear_all_local_data_btn"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("সব লোকাল ডেটা মুছুন")
                    }
                    if (clearedNotice) {
                        Text(
                            text = "সব লোকাল ডেটা সফলভাবে মুছে ফেলা হয়েছে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("TinyASR অ্যাট্রিবিউশন", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "• Engine: ${modelInfo.sourceRepo}\n" +
                            "• Model Pack: ${modelInfo.modelRepo} (models/${modelInfo.expectedModelFileName}, ~34.17 MiB INT4 Zipformer)\n" +
                            "• License: ${modelInfo.license}\n" +
                            "• Training Data: ${modelInfo.trainingDataAttribution}\n" +
                            "• Note: Text intelligence (punctuation, numbers, Banglish suggestions) is 100% deterministic local rules — no LLM is included.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PrivacyHighlightCard(
    icon: ImageVector,
    titleBn: String,
    body: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(titleBn, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
