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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.asr.TinyAsrModelInfo

@Composable
fun PrivacyScreen(
    modelInfo: TinyAsrModelInfo,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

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
                body = "Speech recognition is designed exclusively for on-device execution via Telegram TinyASR. No Google SpeechRecognizer, Gemini, OpenAI, analytics, ads, or accounts.",
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
        }
        item {
            PrivacyHighlightCard(
                icon = Icons.Default.MicOff,
                titleBn = "পাসওয়ার্ড ঘরে সুরক্ষা",
                body = "When the cursor is inside a password field, microphone dictation and word suggestions are automatically disabled.",
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
        }
        item {
            PrivacyHighlightCard(
                icon = Icons.Default.Lock,
                titleBn = "লোকাল স্টোরেজ",
                body = "Your personal dictionary (Room SQLite) and settings (DataStore Preferences) remain strictly inside app-private local storage.",
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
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
