package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.asr.DictationUiState
import com.example.asr.TinyAsrModelInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DictationTestScreen(
    testInputText: String,
    dictationState: DictationUiState,
    modelInfo: TinyAsrModelInfo,
    showClearConfirm: Boolean,
    accessibilityLargeMode: Boolean,
    onTextChange: (String) -> Unit,
    onClearText: () -> Unit,
    onDismissClearConfirm: () -> Unit,
    onMicTap: () -> Unit,
    onMicHoldStart: () -> Unit,
    onMicHoldEnd: () -> Unit,
    onDismissError: () -> Unit,
    onRequestMicPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ডিকটেশন ও কিবোর্ড পরীক্ষা",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Tap here to test typing with KothaKey, or use the offline mic below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (testInputText.isNotEmpty()) {
                        IconButton(
                            onClick = onClearText,
                            modifier = Modifier.testTag("clear_test_text_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "লেখা মুছুন"
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = testInputText,
                    onValueChange = onTextChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .testTag("test_dictation_input"),
                    placeholder = {
                        Text("এখানে বাংলা, Banglish বা English লিখে বা বলে পরীক্ষা করুন...")
                    },
                    shape = MaterialTheme.shapes.medium
                )
            }
        }

        if (showClearConfirm) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "সব লেখা মুছে ফেলতে চান?",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onDismissClearConfirm) { Text("না") }
                            Button(
                                onClick = onClearText,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                )
                            ) { Text("হ্যাঁ, মুছুন") }
                        }
                    }
                }
            }
        }

        // Large Mic + Live Waveform Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val infinite = rememberInfiniteTransition(label = "test_mic_pulse")
                    val pulse by infinite.animateFloat(
                        initialValue = 1f,
                        targetValue = if (dictationState.isRecording) 1.09f else 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(550, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "test_pulse"
                    )

                    val micSize = if (accessibilityLargeMode) 112.dp else 92.dp
                    Surface(
                        modifier = Modifier
                            .size(micSize)
                            .scale(pulse)
                            .testTag("test_mic_button")
                            .pointerInput(dictationState.isRecording) {
                                detectTapGestures(
                                    onTap = { onMicTap() },
                                    onLongPress = { onMicHoldStart() },
                                    onPress = {
                                        val released = tryAwaitRelease()
                                        if (released && dictationState.isRecording) onMicHoldEnd()
                                    }
                                )
                            },
                        shape = CircleShape,
                        color = if (dictationState.isRecording) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.primary,
                        shadowElevation = 4.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (dictationState.isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = if (dictationState.isRecording) "বন্ধ করুন" else "রেকর্ড শুরু করুন",
                                tint = if (dictationState.isRecording) MaterialTheme.colorScheme.onSecondary
                                else MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(if (accessibilityLargeMode) 48.dp else 40.dp)
                            )
                        }
                    }

                    Text(
                        text = when {
                            dictationState.isRecording -> dictationState.partialText.ifBlank { "শুনছি..." }
                            dictationState.isProcessing -> "প্রক্রিয়াকরণ হচ্ছে..."
                            else -> "বলতে ট্যাপ করুন বা চেপে ধরুন"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Waveform visualizer
                    Row(
                        modifier = Modifier.height(36.dp).fillMaxWidth(0.85f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                    ) {
                        dictationState.waveformBars.forEach { level ->
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .fillMaxHeight(level.coerceIn(0.12f, 1f))
                                    .clip(CircleShape)
                                    .background(
                                        if (dictationState.isRecording) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    )
                            )
                        }
                    }

                    Text(
                        text = String.format("Duration: %.1f s  ·  16 kHz Mono PCM  ·  Offline", dictationState.elapsedMs / 1000f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (dictationState.lastError != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dictationState.lastError.shortBn,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = dictationState.lastError.detailEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                                IconButton(onClick = onDismissError) {
                                    Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন")
                                }
                            }
                        }
                        if (dictationState.lastError.shortBn.contains("অনুমতি")) {
                            Button(onClick = onRequestMicPermission) {
                                Text("মাইক্রোফোন অনুমতি দিন")
                            }
                        }
                    }
                }
            }
        }

        // Honest Telemetry Metrics Panel
        item {
            val m = dictationState.lastMetrics
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "পারফরম্যান্স মেট্রিক্স",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile("রেকর্ডিং সময়", "${m.recordingDurationMs} ms", Modifier.weight(1f))
                        MetricTile("রিকগনিশন সময়", "${m.recognitionTimeMs} ms", Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile("মডেল লোড সময়", "${m.modelLoadTimeMs} ms", Modifier.weight(1f))
                        MetricTile("মেমোরি (আনুমানিক)", String.format("%.1f MB", m.approxMemoryMb), Modifier.weight(1f))
                    }
                    MetricTile(
                        "সর্বশেষ ফলাফল (Final Transcript)",
                        m.finalTranscript.ifBlank { "এখনো কোনো বাস্তব ট্রান্সক্রিপ্ট নেই (${modelInfo.statusLabelBn})" },
                        Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Bangla Voice Commands Reference
        item {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ভয়েস কমান্ড রেফারেন্স (Rule-based)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                val commands = listOf(
                    "কমা → ," ,
                    "দাঁড়ি → ।",
                    "প্রশ্নবোধক চিহ্ন → ?",
                    "বিস্ময় চিহ্ন → !",
                    "নতুন লাইন → ↵",
                    "নতুন অনুচ্ছেদ → ↵↵",
                    "শেষ শব্দটা মুছো",
                    "শেষ লাইনটা মুছো",
                    "সব মুছে ফেলো"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    commands.forEach { cmd ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = cmd,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
