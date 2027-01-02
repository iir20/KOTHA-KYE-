package com.example.ime

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.example.emoji.EmojiCatalog
import com.example.emoji.EmojiCategory
import com.example.emoji.EmojiEntry
import com.example.ui.theme.LocalKeyboardPalette

@Composable
fun EmojiPanel(
    recentEmojis: List<String>,
    panelHeight: Dp,
    returnLabel: String,
    onEmojiInsert: (String) -> Unit,
    onClearRecents: () -> Unit = {},
    onBackspace: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    var activeCategory by remember { mutableStateOf(EmojiCategory.RECENT) }
    var searchQuery by remember { mutableStateOf("") }
    var skinPickerFor by remember { mutableStateOf<EmojiEntry?>(null) }
    val glyphPaint = remember { android.graphics.Paint() }

    val displayed = remember(activeCategory, searchQuery, recentEmojis) {
        val raw = if (searchQuery.isNotBlank()) EmojiCatalog.search(searchQuery)
        else EmojiCatalog.getEntriesForCategory(activeCategory, recentEmojis)
        // Skip unsupported tofu glyphs on older system emoji fonts
        raw.filter { entry ->
            runCatching { glyphPaint.hasGlyph(entry.char) }.getOrDefault(true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(panelHeight)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        // Search bar row
        Surface(
            modifier = Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 4.dp),
            shape = RoundedCornerShape(10.dp),
            color = palette.keyBackground,
            border = BorderStroke(0.5.dp, palette.keyBorder)
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = palette.keySubLabel, modifier = Modifier.size(16.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            "ইমোজি খুঁজুন (love, hashi, হাসি, চা, bd)...",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.keySubLabel
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.keyLabel),
                        cursorBrush = SolidColor(palette.primaryActionBg),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier.size(32.dp).clickable { searchQuery = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "মুছুন", tint = palette.keySubLabel, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Category strip
        if (searchQuery.isBlank()) {
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .padding(vertical = 3.dp, horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                EmojiCategory.entries.forEach { cat ->
                    val selected = cat == activeCategory
                    Surface(
                        onClick = { activeCategory = cat },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) palette.primaryActionBg.copy(alpha = 0.2f) else palette.stripBackground
                    ) {
                        Text(
                            text = cat.iconEmoji,
                            fontSize = 18.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Emoji grid
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (displayed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("কোনো ইমোজি পাওয়া যায়নি", style = MaterialTheme.typography.bodySmall, color = palette.keySubLabel)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 44.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(displayed, key = { it.char + it.keywords }) { entry ->
                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .pointerInput(entry) {
                                    detectTapGestures(
                                        onTap = { onEmojiInsert(entry.char) },
                                        onLongPress = {
                                            if (entry.skinToneVariants.isNotEmpty()) {
                                                skinPickerFor = entry
                                            } else {
                                                onEmojiInsert(entry.char)
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = entry.char, fontSize = 26.sp)
                        }
                    }
                }
            }

            // Skin-tone popup selector
            skinPickerFor?.let { activeEntry ->
                Popup(
                    alignment = Alignment.Center,
                    onDismissRequest = { skinPickerFor = null }
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.keyBackground,
                        border = BorderStroke(1.dp, palette.keyBorder),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            activeEntry.skinToneVariants.forEach { variant ->
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clickable {
                                            onEmojiInsert(variant)
                                            skinPickerFor = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = variant, fontSize = 26.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom reachable return + backspace bar
        Row(
            modifier = Modifier.fillMaxWidth().height(42.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                onClick = onBack,
                shape = RoundedCornerShape(10.dp),
                color = palette.specialKeyBackground,
                border = BorderStroke(0.5.dp, palette.keyBorder),
                modifier = Modifier.height(36.dp)
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(returnLabel, style = MaterialTheme.typography.labelLarge, color = palette.keyLabel)
                }
            }
            if (activeCategory == EmojiCategory.RECENT && recentEmojis.isNotEmpty() && searchQuery.isBlank()) {
                Surface(
                    onClick = onClearRecents,
                    shape = RoundedCornerShape(8.dp),
                    color = palette.specialKeyBackground
                ) {
                    Text(
                        text = "সাম্প্রতিক মুছুন",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.keySubLabel,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            } else {
                Text(
                    text = "স্কিন টোনের জন্য চেপে ধরুন",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.keySubLabel
                )
            }
            IconButton(onClick = onBackspace) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "মুছুন",
                    tint = palette.keyLabel,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
