package com.example.ime

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.db.ClipboardItem
import com.example.ui.theme.LocalKeyboardPalette

@Composable
fun ClipboardPanel(
    items: List<ClipboardItem>,
    panelHeight: Dp,
    isPasswordField: Boolean,
    clipboardEnabled: Boolean,
    onPaste: (String) -> Unit,
    onTogglePin: (ClipboardItem) -> Unit,
    onDelete: (Int) -> Unit,
    onClearUnpinned: () -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    var search by remember { mutableStateOf("") }
    val filtered = remember(items, search) {
        if (search.isBlank()) items else items.filter { it.text.contains(search, ignoreCase = true) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(panelHeight)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth().height(42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "কিবোর্ডে ফিরুন",
                        tint = palette.keyLabel,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "ক্লিপবোর্ড · Clipboard",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.keyLabel
                )
            }
            if (!isPasswordField && clipboardEnabled && items.isNotEmpty()) {
                Row {
                    IconButton(onClick = onClearUnpinned) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "আনপিন করা মুছুন",
                            tint = palette.keySubLabel,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Surface(
                        onClick = onClearAll,
                        shape = RoundedCornerShape(8.dp),
                        color = palette.specialKeyBackground,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Text(
                            text = "সব মুছুন",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.micRecordingBackground,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        when {
            isPasswordField -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = palette.keySubLabel, modifier = Modifier.size(28.dp))
                        Text("পাসওয়ার্ড ঘরে ক্লিপবোর্ড বন্ধ", style = MaterialTheme.typography.titleSmall, color = palette.keyLabel)
                        Text("Sensitive text is never saved or shown.", style = MaterialTheme.typography.bodySmall, color = palette.keySubLabel)
                    }
                }
            }

            !clipboardEnabled -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("সেটিংস থেকে ক্লিপবোর্ড হিস্ট্রি চালু করুন", style = MaterialTheme.typography.bodyMedium, color = palette.keySubLabel)
                }
            }

            items.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, tint = palette.keySubLabel, modifier = Modifier.size(28.dp))
                        Text("এখনো কিছু কপি করা হয়নি", style = MaterialTheme.typography.titleSmall, color = palette.keyLabel)
                        Text(
                            "Copy text while KothaKey is active. Android limits background reads; clips stay local.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.keySubLabel
                        )
                    }
                }
            }

            else -> {
                if (items.size > 4) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = palette.keyBackground,
                        border = BorderStroke(0.5.dp, palette.keyBorder)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            if (search.isEmpty()) {
                                Text("ক্লিপ খুঁজুন...", style = MaterialTheme.typography.bodySmall, color = palette.keySubLabel)
                            }
                            BasicTextField(
                                value = search,
                                onValueChange = { search = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.keyLabel),
                                cursorBrush = SolidColor(palette.primaryActionBg),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPaste(item.text) },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.keyBackground,
                            border = BorderStroke(
                                if (item.isPinned) 1.dp else 0.5.dp,
                                if (item.isPinned) palette.primaryActionBg.copy(alpha = 0.6f) else palette.keyBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.text.replace('\n', ' '),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.keyLabel,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatRelativeTime(item.createdAt) + if (item.isPinned) " · পিন করা" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.isPinned) palette.primaryActionBg else palette.keySubLabel
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                IconButton(onClick = { onTogglePin(item) }) {
                                    Icon(
                                        imageVector = if (item.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = if (item.isPinned) "আনপিন" else "পিন করুন",
                                        tint = if (item.isPinned) palette.primaryActionBg else palette.keySubLabel,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { onDelete(item.id) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "মুছে ফেলুন",
                                        tint = palette.keySubLabel,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "এইমাত্র"
        diffSec < 3600 -> "${diffSec / 60} মি. আগে"
        diffSec < 86_400 -> "${diffSec / 3600} ঘ. আগে"
        else -> "${diffSec / 86_400} দিন আগে"
    }
}
