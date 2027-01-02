package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.asr.DictationUiState
import com.example.asr.TinyAsrModelInfo
import com.example.ui.theme.StatusReadyGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DictationTestScreen(
    testInputText: String,
    dictationState: DictationUiState,
    modelInfo: TinyAsrModelInfo,
    showClearConfirm: Boolean,
    accessibilityLargeMode: Boolean,
    keyCommitLatencyUs: Long,
    suggestionLatencyMs: Long,
    onTextChange: (String) -> Unit,
    onClearText: () -> Unit,
    onDismissClearConfirm: () -> Unit,
    onMicTap: () -> Unit,
    onMicHoldStart: () -> Unit,
    onMicHoldEnd: () -> Unit,
    onDismissError: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onCopyDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    var copiedNotice by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current
    val latestTap by rememberUpdatedState(onMicTap)
    val latestHoldStart by rememberUpdatedState(onMicHoldStart)
    val latestHoldEnd by rememberUpdatedState(onMicHoldEnd)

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ডিকটেশন ও কিবোর্ড পরীক্ষা",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Live mic telemetry, TinyASR events & copyable diagnostics (NO raw audio).",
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
                        .height(132.dp)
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

        // Large Mic + Live Audio Level & Waveform Card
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val pulse = if (dictationState.isRecording) {
                        val infinite = rememberInfiniteTransition(label = "test_mic_pulse")
                        infinite.animateFloat(
                            initialValue = 1f,
                            targetValue = 1.09f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(550, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "test_pulse"
                        ).value
                    } else 1f

                    val micColor = when {
                        dictationState.isRecording -> MaterialTheme.colorScheme.secondary
                        dictationState.showSuccessFlash -> StatusReadyGreen
                        dictationState.isLoadingModel || dictationState.isProcessing -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                        else -> MaterialTheme.colorScheme.primary
                    }

                    val micSize = if (accessibilityLargeMode) 112.dp else 92.dp
                    Surface(
                        modifier = Modifier
                            .size(micSize)
                            .scale(pulse)
                            .testTag("test_mic_button")
                            // Safe tap-vs-hold gesture (Unit key avoids cancelling on state change)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var holdStarted = false
                                    val holdJob = scope.launch {
                                        delay(viewConfig.longPressTimeoutMillis)
                                        holdStarted = true
                                        latestHoldStart()
                                    }
                                    try {
                                        do {
                                            val event = awaitPointerEvent()
                                        } while (event.changes.any { it.pressed })
                                    } finally {
                                        holdJob.cancel()
                                    }
                                    if (holdStarted) latestHoldEnd() else latestTap()
                                }
                            },
                        shape = CircleShape,
                        color = micColor,
                        shadowElevation = 4.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                dictationState.isRecording -> Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "বন্ধ করুন",
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(if (accessibilityLargeMode) 48.dp else 40.dp)
                                )
                                dictationState.isLoadingModel || dictationState.isProcessing -> Icon(
                                    imageVector = Icons.Default.HourglassTop,
                                    contentDescription = "প্রক্রিয়াকরণ হচ্ছে",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                                dictationState.showSuccessFlash -> Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "সম্পন্ন",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                                else -> Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "রেকর্ড শুরু করুন",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(if (accessibilityLargeMode) 48.dp else 40.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = when {
                            dictationState.isLoadingModel -> "TinyASR বাংলা মডেল লোড হচ্ছে..."
                            dictationState.isRecording -> dictationState.partialText.ifBlank {
                                dictationState.distanceHintBn.ifBlank { "শুনছি…" }
                            }
                            dictationState.isProcessing -> "প্রক্রিয়াকরণ হচ্ছে..."
                            dictationState.showSuccessFlash -> "ভয়েস টেক্সট সফলভাবে যুক্ত হয়েছে"
                            else -> "বলতে ট্যাপ করুন বা চেপে ধরুন"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Waveform visualizer
                    Row(
                        modifier = Modifier.height(34.dp).fillMaxWidth(0.88f),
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

                    // Live Mic Level Bar (RMS/Peak/dBFS/VAD)
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { dictationState.level.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            color = if (dictationState.currentVadScore >= 0.5f) StatusReadyGreen else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                        Text(
                            text = String.format("Source: %s · %s · %.1fs", dictationState.audioSourceName, dictationState.gateState.labelBn, dictationState.elapsedMs / 1000f),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(
                                "%.1f dBFS · SNR %.1f dB · গেন %.1fx · VAD %.2f",
                                dictationState.currentDbfs,
                                dictationState.currentSnrDb,
                                dictationState.currentGain,
                                dictationState.currentVadScore
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    }

                    // Error banner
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

        // Honest Telemetry & Diagnostics Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "লাইভ টেলিমেট্রি ও ডায়াগনস্টিকস",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedButton(
                            onClick = {
                                onCopyDiagnostics()
                                copiedNotice = true
                                scope.launch {
                                    delay(2200L)
                                    copiedNotice = false
                                }
                            },
                            modifier = Modifier.testTag("copy_diagnostics_btn")
                        ) {
                            Icon(
                                imageVector = if (copiedNotice) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (copiedNotice) "কপি হয়েছে" else "রিপোর্ট কপি")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("রেকর্ডিং / রিকগনিশন", "${m.recordingDurationMs} / ${m.recognitionTimeMs} ms", Modifier.weight(1f))
                        MetricTile("মডেল লোড / RAM", "${m.modelLoadTimeMs}ms · ${String.format("%.1f MB", m.approxMemoryMb)}", Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(
                            "Audio Source / Effects",
                            m.audioSourceUsed + (if (m.fellBackToMicSource) " (fb)" else "") + " · ${m.audioEffectsInfo}",
                            Modifier.weight(1f)
                        )
                        MetricTile(
                            "Samples / NonZero",
                            "${m.totalSamplesRead} / ${m.nonZeroSamples}",
                            Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(
                            "Noise Floor (RMS / dBFS)",
                            String.format("%.4f / %.1f", m.noiseFloorRms, m.noiseFloorDbfs),
                            Modifier.weight(1f)
                        )
                        MetricTile(
                            "Speech (RMS / dBFS / SNR)",
                            String.format("%.4f / %.1f / %.1f dB", m.speechRms, m.speechDbfs, m.snrDb),
                            Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(
                            "Gate State / Thresh",
                            "${m.gateState} · VAD≥${String.format("%.2f", m.vadThreshold)}",
                            Modifier.weight(1f)
                        )
                        MetricTile(
                            "Valid Speech / Consec",
                            "${m.validSpeechDurationMs}ms · ${m.consecutiveSpeechFrames} fr (${String.format("%.0f%%", m.speechRatio * 100f)})",
                            Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(
                            "Reject Reason",
                            m.rejectReason.name + if (m.rejectedCandidateText.isNotBlank()) " (blocked '${m.rejectedCandidateText}')" else "",
                            Modifier.weight(1f)
                        )
                        MetricTile(
                            "Typing Latency",
                            "key ${keyCommitLatencyUs}µs · sug ${suggestionLatencyMs}ms",
                            Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(
                            "TinyASR Events",
                            "P:${m.partialEventCount} C:${m.commitEventCount} R:${m.replaceEventCount} E:${m.eouEventCount}",
                            Modifier.weight(1f)
                        )
                        MetricTile(
                            "RMS / Peak / dBFS",
                            String.format("%.4f / %.4f / %.1f", m.maxRms, m.peakAmplitude, m.lastDbfs),
                            Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(
                            "AGC Gain / Distance",
                            String.format("%.1fx · %s", m.appliedGain, m.distanceHintBn.ifBlank { "—" }),
                            Modifier.weight(1f)
                        )
                        MetricTile(
                            "Profile / Noise / Cal",
                            "${m.sensitivityProfile.name} · ${m.noiseMode.name} · ${if (m.isCalibrated) "CAL" else "AUTO"}",
                            Modifier.weight(1f)
                        )
                    }

                    if (m.lastRawEventSnippet.isNotBlank() || m.finishRawEventSnippet.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Last push JSON: ${m.lastRawEventSnippet.ifBlank { "none" }}\n" +
                                    "Finish JSON: ${m.finishRawEventSnippet.ifBlank { "none" }}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    MetricTile(
                        "সর্বশেষ ফলাফল (Final Transcript)",
                        m.finalTranscript.ifBlank { "এখনো কোনো বাস্তব ট্রান্সক্রিপ্ট নেই (${modelInfo.statusLabelBn})" },
                        Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "ডায়াগনস্টিক রিপোর্টে কোনো কাঁচা অডিও (raw audio) থাকে না।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    "কমা → ,",
                    "দাঁড়ি → ।",
                    "প্রশ্নবোধক → ?",
                    "বিস্ময়বোধক → !",
                    "কোলন → :",
                    "সেমিকোলন → ;",
                    "উদ্ধৃতি শুরু/শেষ → “ ”",
                    "নতুন লাইন → ↵",
                    "নতুন প্যারাগ্রাফ → ↵↵",
                    "শেষ শব্দটা মুছো",
                    "শেষ লাইনটা মুছো",
                    "আগেরটা ফেরত আনো",
                    "আবার লেখো",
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

        // Offline deterministic Smart Text Tools preview
        item {
            SmartToolsPreviewCard(
                inputText = testInputText,
                onApplyText = onTextChange,
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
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
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
