package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.asr.ModelState
import com.example.asr.TinyAsrModelInfo
import com.example.data.KothaKeySettings
import com.example.ui.SetupStatus
import com.example.ui.components.KothaKeyHeroVector
import com.example.ui.theme.JamdaniCrimson
import com.example.ui.theme.RiverTealDeep
import com.example.ui.theme.RiverTealPrimary
import com.example.ui.theme.StatusReadyGreen
import com.example.ui.theme.StatusWarningAmber
import com.example.ui.theme.TerracottaGoldDark

@Composable
fun SetupScreen(
    setupStatus: SetupStatus,
    modelInfo: TinyAsrModelInfo,
    settings: KothaKeySettings,
    importFeedback: String?,
    onOpenImeSettings: () -> Unit,
    onOpenImePicker: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onImportModelFile: () -> Unit,
    onGoToTestDictation: () -> Unit,
    onGoToPrivacy: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                HeroBannerCard(onGoToPrivacy = onGoToPrivacy)
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "শুরু করার ধাপ",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                SetupStepCard(
                    stepNumber = "১",
                    titleBn = "কিবোর্ড চালু করুন",
                    subtitleEn = "Enable KothaKey in Android keyboard settings",
                    done = setupStatus.isImeEnabled,
                    buttonLabel = if (setupStatus.isImeEnabled) "চালু আছে" else "সেটিংস খুলুন",
                    icon = Icons.Default.Keyboard,
                    testTag = "enable_keyboard_btn",
                    onClick = onOpenImeSettings
                )
                SetupStepCard(
                    stepNumber = "২",
                    titleBn = "KothaKey নির্বাচন করুন",
                    subtitleEn = "Select KothaKey as your active input method",
                    done = setupStatus.isImeSelected,
                    buttonLabel = if (setupStatus.isImeSelected) "নির্বাচিত" else "কিবোর্ড বেছে নিন",
                    icon = Icons.Default.CheckCircle,
                    testTag = "select_keyboard_btn",
                    onClick = onOpenImePicker
                )
                SetupStepCard(
                    stepNumber = "৩",
                    titleBn = "মাইক্রোফোন অনুমতি",
                    subtitleEn = "Required only for offline on-device dictation",
                    done = setupStatus.hasMicPermission,
                    buttonLabel = if (setupStatus.hasMicPermission) "অনুমোদিত" else "অনুমতি দিন",
                    icon = Icons.Default.Mic,
                    testTag = "mic_permission_btn",
                    onClick = onRequestMicPermission
                )
            }
        }

        item {
            Box(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                ModelStatusCard(
                    modelInfo = modelInfo,
                    importFeedback = importFeedback,
                    onImportModelFile = onImportModelFile
                )
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ভয়েস টাইপিং পরীক্ষা করুন",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Default: ${settings.defaultLanguage.displayEn} · Height: ${settings.keyboardHeight.displayEn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = onGoToTestDictation,
                        modifier = Modifier.testTag("go_to_test_btn")
                    ) {
                        Text("পরীক্ষা")
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun HeroBannerCard(onGoToPrivacy: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(RiverTealPrimary, RiverTealDeep)
                    )
                )
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onGoToPrivacy,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = TerracottaGoldDark,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "ভয়েস ফোনেই থাকে",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                    Text(
                        text = "KothaKey",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                    Text(
                        text = "সম্পূর্ণ অফলাইন বাংলা, Banglish ও English ভয়েস কিবোর্ড (Telegram TinyASR)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
                Spacer(Modifier.width(12.dp))
                KothaKeyHeroVector(
                    primaryColor = Color.White,
                    accentColor = JamdaniCrimson,
                    highlightColor = TerracottaGoldDark,
                    modifier = Modifier.size(96.dp)
                )
            }
        }
    }
}

@Composable
private fun SetupStepCard(
    stepNumber: String,
    titleBn: String,
    subtitleEn: String,
    done: Boolean,
    buttonLabel: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (done) StatusReadyGreen.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (done) StatusReadyGreen.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (done) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "সম্পন্ন",
                        tint = StatusReadyGreen,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        text = stepNumber,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleBn,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitleEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onClick,
                modifier = Modifier.testTag(testTag),
                colors = if (done) {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = StatusReadyGreen.copy(alpha = 0.15f),
                        contentColor = StatusReadyGreen
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                }
            ) {
                Text(text = buttonLabel, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ModelStatusCard(
    modelInfo: TinyAsrModelInfo,
    importFeedback: String?,
    onImportModelFile: () -> Unit
) {
    val isHealthy = modelInfo.state == ModelState.READY_LOADED || modelInfo.state == ModelState.BUNDLED_NOT_LOADED
    val statusColor = if (isHealthy) StatusReadyGreen else StatusWarningAmber

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isHealthy) Icons.Default.Memory else Icons.Default.Warning,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TinyASR বাংলা মডেল অবস্থা",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = modelInfo.statusLabelBn,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = statusColor
                    )
                }
            }

            Text(
                text = modelInfo.statusLabelEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatPill("File", modelInfo.expectedModelFileName, Modifier.weight(1f))
                StatPill("Size", modelInfo.sizeDisplayMb, Modifier.weight(1f))
                StatPill("Lang", modelInfo.languageCode.uppercase(), Modifier.weight(0.7f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatPill(
                    "Native (.so)",
                    if (modelInfo.nativeLibraryLoaded) "Loaded" else "Missing",
                    Modifier.weight(1f)
                )
                StatPill(
                    "License",
                    "Apache 2.0",
                    Modifier.weight(1f)
                )
            }

            if (!importFeedback.isNullOrBlank()) {
                Text(
                    text = importFeedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedButton(
                onClick = onImportModelFile,
                modifier = Modifier.fillMaxWidth().testTag("import_model_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.FileUpload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("লোকাল মডেল ইমপোর্ট (bn.tzf.gz / silero_vad.onnx)")
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
