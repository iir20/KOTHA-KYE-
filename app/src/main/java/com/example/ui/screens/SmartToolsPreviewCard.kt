package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.text.SmartTextTools
import com.example.text.ToneRewriteStyle

private enum class SmartToolMode(val labelBn: String) {
    HISAB("হিসাব"),
    TAKA("৳ ফরম্যাট"),
    NOTE("নোট"),
    BANGLISH("Banglish"),
    POLITE("ভদ্র টোন"),
    FORMAL("ফর্মাল")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartToolsPreviewCard(
    inputText: String,
    onApplyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf<SmartToolMode?>(null) }
    val preview = remember(inputText, selectedMode) {
        if (inputText.isBlank() || selectedMode == null) {
            null
        } else {
            when (selectedMode) {
                SmartToolMode.HISAB -> SmartTextTools.parseHisabEntry(inputText)?.toFormattedText()
                    ?: "উদাহরণ লিখুন: রহিম ৫০০ টাকা বাকি"
                SmartToolMode.TAKA -> SmartTextTools.formatTakaAmounts(inputText)
                SmartToolMode.NOTE -> SmartTextTools.formatStudentNote(inputText)
                SmartToolMode.BANGLISH -> SmartTextTools.banglaToBanglish(inputText)
                SmartToolMode.POLITE -> SmartTextTools.rewriteTone(inputText, ToneRewriteStyle.POLITE)
                SmartToolMode.FORMAL -> SmartTextTools.rewriteTone(inputText, ToneRewriteStyle.FORMAL)
                null -> null
            }
        }
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "অফলাইন স্মার্ট টুলস (প্রিভিউ)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "১০০% লোকাল নিয়ম-ভিত্তিক রূপান্তর — কোনো ক্লাউড AI নেই।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SmartToolMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = if (selectedMode == mode) null else mode },
                        label = { Text(mode.labelBn) },
                        modifier = Modifier.testTag("smart_tool_${mode.name.lowercase()}")
                    )
                }
            }
            if (preview != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                OutlinedButton(
                    onClick = { onApplyText(preview) },
                    modifier = Modifier.testTag("apply_smart_tool_btn")
                ) {
                    Text("টেক্সটে প্রয়োগ করুন")
                }
            }
        }
    }
}
