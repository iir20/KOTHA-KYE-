package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.asr.VoiceCalibrationData

enum class CalibrationStep {
    IDLE,
    MEASURING_SILENCE,
    READY_FOR_SPEECH,
    MEASURING_SPEECH,
    DONE,
    ERROR
}

data class CalibrationUiState(
    val step: CalibrationStep = CalibrationStep.IDLE,
    val measuredNoiseRms: Float? = null,
    val messageBn: String = ""
)

@Composable
fun VoiceCalibrationBlock(
    calibration: VoiceCalibrationData,
    uiState: CalibrationUiState,
    onStartNoiseStep: () -> Unit,
    onStartSpeechStep: () -> Unit,
    onReset: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "মাইক্রোফোন ক্যালিব্রেশন (২ ধাপ)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "স্বাভাবিক দূরত্ব (২৫–৪৫ সেমি) থেকে কথা পরিষ্কারভাবে শুনতে একবার ক্যালিব্রেট করুন। কোনো অডিও সংরক্ষণ করা হয় না।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val summary = if (calibration.isCalibrated) {
                    String.format(
                        "ক্যালিব্রেটেড: ফ্লোর %.1f dBFS · কণ্ঠ %.1f dBFS · SNR %.1f dB · গেন %.1fx",
                        calibration.noiseFloorDbfs,
                        calibration.normalSpeechDbfs,
                        calibration.calibratedSnrDb,
                        calibration.recommendedGain
                    )
                } else {
                    "এখনো ক্যালিব্রেট করা হয়নি (স্বয়ংক্রিয় AGC চালু আছে)"
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
                if (uiState.messageBn.isNotBlank()) {
                    Text(
                        text = uiState.messageBn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (uiState.step == CalibrationStep.MEASURING_SILENCE ||
                    uiState.step == CalibrationStep.MEASURING_SPEECH
                ) {
                    Spacer(Modifier.height(2.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        val busy = uiState.step == CalibrationStep.MEASURING_SILENCE ||
            uiState.step == CalibrationStep.MEASURING_SPEECH

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onStartNoiseStep,
                enabled = !busy,
                modifier = Modifier.weight(1f).testTag("calibrate_noise_btn")
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("১. নীরবতা")
            }
            Button(
                onClick = onStartSpeechStep,
                enabled = !busy,
                modifier = Modifier.weight(1f).testTag("calibrate_speech_btn")
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("২. কথা বলুন")
            }
        }

        if (calibration.isCalibrated || uiState.measuredNoiseRms != null) {
            OutlinedButton(
                onClick = onReset,
                enabled = !busy,
                modifier = Modifier.testTag("calibrate_reset_btn")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("ক্যালিব্রেশন রিসেট")
            }
        }
    }
}
