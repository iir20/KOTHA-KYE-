package com.example.ime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.example.asr.DictationUiState
import com.example.data.BanglaLayoutMode
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeySettings
import com.example.data.OneHandedMode
import com.example.data.db.ClipboardItem
import com.example.text.SuggestionBarResult
import com.example.text.SuggestionItem
import com.example.ui.theme.LocalKeyboardPalette
import com.example.ui.theme.StatusReadyGreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class EnterActionType {
    NEWLINE, SEND, SEARCH, DONE, NEXT
}

enum class KeyboardPanel {
    KEYS, CLIPBOARD, EMOJI
}

private const val GBOARD_LONG_PRESS_MS = 280L

@Composable
fun KothaKeyKeyboardView(
    settings: KothaKeySettings,
    language: KeyboardLanguage,
    isShifted: Boolean,
    isSymbolsMode: Boolean,
    isPasswordField: Boolean,
    enterActionType: EnterActionType,
    activePanel: KeyboardPanel,
    suggestionBar: SuggestionBarResult,
    clipboardItems: List<ClipboardItem>,
    clipboardFeedback: String? = null,
    dictationState: DictationUiState,
    showClearConfirm: Boolean,
    onKeyPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    onCursorMove: (Int) -> Unit,
    onEnter: () -> Unit,
    onShiftToggle: () -> Unit,
    onSymbolsToggle: () -> Unit,
    onLanguageCycle: () -> Unit,
    onShowSystemImePicker: () -> Unit = {},
    onSuggestionClick: (SuggestionItem) -> Unit,
    onToggleSuggestions: () -> Unit,
    onPanelChange: (KeyboardPanel) -> Unit,
    onPasteClip: (String) -> Unit,
    onPasteImageClip: (ClipboardItem) -> Unit = {},
    onToggleClipPin: (ClipboardItem) -> Unit,
    onDeleteClip: (Int) -> Unit,
    onClearUnpinnedClips: () -> Unit,
    onClearAllClips: () -> Unit,
    onEmojiInsert: (String) -> Unit,
    onClearRecentEmojis: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onExpandOneHanded: () -> Unit,
    onSwapOneHanded: () -> Unit,
    onMicTap: () -> Unit,
    onMicHoldStart: () -> Unit,
    onMicHoldEnd: () -> Unit,
    onDismissError: () -> Unit,
    onConfirmClear: () -> Unit,
    onCancelClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    val effectivePhonetic = language == KeyboardLanguage.BANGLISH ||
        (language == KeyboardLanguage.BANGLA && settings.banglaLayoutMode == BanglaLayoutMode.PHONETIC)
    var symbolsPage2 by remember(isSymbolsMode, language) { mutableStateOf(false) }

    val keyHeight = remember(settings.keyboardHeight, settings.accessibilityLargeMode, settings.elderVoiceMode) {
        val base = settings.keyboardHeight.keyHeightDp.dp
        when {
            settings.elderVoiceMode -> base + 8.dp
            settings.accessibilityLargeMode -> base + 6.dp
            else -> base
        }
    }
    val rowSpacing = 5.dp
    // Exact row count calculation — prevents bottom row squeezing or overlapping!
    val bodyHeight = remember(keyHeight, settings.showNumberRow, language, effectivePhonetic, isSymbolsMode, settings.elderVoiceMode) {
        if (settings.elderVoiceMode) {
            248.dp
        } else {
            val charRows = when {
                isSymbolsMode -> 3
                effectivePhonetic || language == KeyboardLanguage.ENGLISH -> 3
                else -> 4 // Traditional Bangla has 4 character rows
            }
            val extraNumberRow = if (settings.showNumberRow && !isSymbolsMode) 1 else 0
            val totalRows = charRows + extraNumberRow + 1 // +1 for bottom bar
            keyHeight * totalRows + rowSpacing * (totalRows - 1) + 14.dp
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.trayBackground)
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
    ) {
        KeyboardToolbarStrip(
            language = language,
            isPhoneticBangla = effectivePhonetic,
            activePanel = activePanel,
            showSuggestions = settings.showSuggestions && !isPasswordField,
            suggestionBar = suggestionBar,
            dictationState = dictationState,
            showClearConfirm = showClearConfirm,
            onSuggestionClick = onSuggestionClick,
            onToggleSuggestions = onToggleSuggestions,
            onPanelChange = onPanelChange,
            onOpenSettings = onOpenSettings,
            onDismissError = onDismissError,
            onConfirmClear = onConfirmClear,
            onCancelClear = onCancelClear
        )

        when (activePanel) {
            KeyboardPanel.CLIPBOARD -> ClipboardPanel(
                items = clipboardItems,
                panelHeight = bodyHeight,
                isPasswordField = isPasswordField,
                clipboardEnabled = settings.clipboardEnabled,
                feedbackMessage = clipboardFeedback,
                onPasteText = onPasteClip,
                onPasteImage = onPasteImageClip,
                onTogglePin = onToggleClipPin,
                onDelete = onDeleteClip,
                onClearUnpinned = onClearUnpinnedClips,
                onClearAll = onClearAllClips,
                onBack = { onPanelChange(KeyboardPanel.KEYS) }
            )

            KeyboardPanel.EMOJI -> EmojiPanel(
                recentEmojis = settings.recentEmojis,
                panelHeight = bodyHeight,
                returnLabel = when {
                    effectivePhonetic -> "Bn"
                    language == KeyboardLanguage.BANGLA -> "কখ"
                    else -> "ABC"
                },
                onEmojiInsert = onEmojiInsert,
                onClearRecents = onClearRecentEmojis,
                onBackspace = onBackspace,
                onBack = { onPanelChange(KeyboardPanel.KEYS) }
            )

            KeyboardPanel.KEYS -> {
                if (settings.elderVoiceMode) {
                    ElderVoiceLayout(
                        height = bodyHeight,
                        dictationState = dictationState,
                        onMicTap = onMicTap,
                        onMicHoldStart = onMicHoldStart,
                        onMicHoldEnd = onMicHoldEnd,
                        onBackspace = onBackspace,
                        onSpace = { onKeyPress(" ") },
                        onEnter = onEnter,
                        onExitElder = onOpenSettings
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bodyHeight)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (settings.oneHandedMode == OneHandedMode.RIGHT) {
                            OneHandedGutter(
                                isOnLeft = true,
                                onExpand = onExpandOneHanded,
                                onSwap = onSwapOneHanded
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(rowSpacing, Alignment.CenterVertically)
                        ) {
                            KeyboardCharacterGrid(
                                language = language,
                                usePhoneticLayout = effectivePhonetic,
                                isShifted = isShifted,
                                isSymbolsMode = isSymbolsMode,
                                symbolsPage2 = symbolsPage2,
                                showNumberRow = settings.showNumberRow,
                                showKeyBorders = settings.showKeyBorders,
                                keyPreviewEnabled = settings.keyPreviewEnabled,
                                keyHeight = keyHeight,
                                rowSpacing = rowSpacing,
                                accessibilityLargeMode = settings.accessibilityLargeMode,
                                onKeyPress = onKeyPress,
                                onBackspace = onBackspace,
                                onDeleteWord = onDeleteWord,
                                onShiftToggle = {
                                    if (isSymbolsMode) symbolsPage2 = !symbolsPage2 else onShiftToggle()
                                },
                                modifier = Modifier.weight(1f)
                            )

                            KeyboardBottomBar(
                                language = language,
                                isPhoneticBangla = effectivePhonetic,
                                isSymbolsMode = isSymbolsMode,
                                showKeyBorders = settings.showKeyBorders,
                                enterActionType = enterActionType,
                                keyHeight = keyHeight,
                                accessibilityLargeMode = settings.accessibilityLargeMode,
                                dictationState = dictationState,
                                onSymbolsToggle = {
                                    symbolsPage2 = false
                                    onSymbolsToggle()
                                },
                                onLanguageCycle = onLanguageCycle,
                                onShowSystemImePicker = onShowSystemImePicker,
                                onKeyPress = onKeyPress,
                                onCursorMove = onCursorMove,
                                onEnter = onEnter,
                                onMicTap = onMicTap,
                                onMicHoldStart = onMicHoldStart,
                                onMicHoldEnd = onMicHoldEnd
                            )
                        }

                        if (settings.oneHandedMode == OneHandedMode.LEFT) {
                            OneHandedGutter(
                                isOnLeft = false,
                                onExpand = onExpandOneHanded,
                                onSwap = onSwapOneHanded
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ElderVoiceLayout(
    height: Dp,
    dictationState: DictationUiState,
    onMicTap: () -> Unit,
    onMicHoldStart: () -> Unit,
    onMicHoldEnd: () -> Unit,
    onBackspace: () -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onExitElder: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    Column(
        modifier = Modifier.fillMaxWidth().height(height).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = when {
                dictationState.isRecording -> dictationState.distanceHintBn.ifBlank { "শুনছি…" }
                dictationState.isProcessing -> "প্রক্রিয়াকরণ হচ্ছে…"
                dictationState.lastError != null -> dictationState.lastError.shortBn
                else -> "কথা বলতে বড় বোতামে চাপুন"
            },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.keyLabel
        )
        LargeMicKey(
            dictationState = dictationState,
            height = 112.dp,
            onMicTap = onMicTap,
            onMicHoldStart = onMicHoldStart,
            onMicHoldEnd = onMicHoldEnd,
            modifier = Modifier.fillMaxWidth(0.75f)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpecialActionKey(
                onClick = onSpace,
                active = false,
                showBorder = true,
                contentDescription = "স্পেস",
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Text("স্পেস", style = MaterialTheme.typography.titleSmall)
            }
            SpecialActionKey(
                onClick = onBackspace,
                active = false,
                showBorder = true,
                contentDescription = "মুছুন",
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Text("মুছুন", style = MaterialTheme.typography.titleSmall)
            }
            Surface(
                onClick = onEnter,
                shape = RoundedCornerShape(10.dp),
                color = palette.primaryActionBg,
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("পাঠান", style = MaterialTheme.typography.titleSmall, color = palette.primaryActionContent)
                }
            }
        }
        Text(
            text = "পূর্ণ কিবোর্ডের জন্য সেটিংস খুলুন",
            style = MaterialTheme.typography.labelSmall,
            color = palette.keySubLabel,
            modifier = Modifier.clickable { onExitElder() }
        )
    }
}

@Composable
private fun OneHandedGutter(
    isOnLeft: Boolean,
    onExpand: () -> Unit,
    onSwap: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    Column(
        modifier = Modifier
            .width(44.dp)
            .fillMaxHeight()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        IconButton(onClick = onExpand, modifier = Modifier.testTag("one_hand_expand_btn")) {
            Icon(
                imageVector = Icons.Default.OpenInFull,
                contentDescription = "পূর্ণ প্রস্থ",
                tint = palette.keySubLabel,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onSwap, modifier = Modifier.testTag("one_hand_swap_btn")) {
            Icon(
                imageVector = if (isOnLeft) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "দিক পরিবর্তন",
                tint = palette.keySubLabel,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun KeyboardToolbarStrip(
    language: KeyboardLanguage,
    isPhoneticBangla: Boolean,
    activePanel: KeyboardPanel,
    showSuggestions: Boolean,
    suggestionBar: SuggestionBarResult,
    dictationState: DictationUiState,
    showClearConfirm: Boolean,
    onSuggestionClick: (SuggestionItem) -> Unit,
    onToggleSuggestions: () -> Unit,
    onPanelChange: (KeyboardPanel) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
    onConfirmClear: () -> Unit,
    onCancelClear: () -> Unit
) {
    val palette = LocalKeyboardPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.stripBackground)
    ) {
        AnimatedVisibility(visible = showClearConfirm) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.micRecordingBackground.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "সব মুছে ফেলবেন?",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.keyLabel
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onCancelClear,
                        shape = RoundedCornerShape(8.dp),
                        color = palette.keyBackground
                    ) {
                        Text(
                            "না",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.keyLabel,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        onClick = onConfirmClear,
                        shape = RoundedCornerShape(8.dp),
                        color = palette.micRecordingBackground
                    ) {
                        Text(
                            "হ্যাঁ",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.micRecordingContent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        when {
            dictationState.isRecording || dictationState.isLoadingModel || dictationState.isProcessing -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (dictationState.isRecording) {
                        LiveWaveformBars(
                            bars = dictationState.waveformBars.takeLast(12),
                            barColor = if (dictationState.currentSnrDb >= 8f) StatusReadyGreen else palette.micRecordingBackground
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = palette.primaryActionBg
                        )
                    }
                    Text(
                        text = when {
                            dictationState.isLoadingModel -> "মডেল লোড হচ্ছে…"
                            dictationState.isProcessing -> "প্রক্রিয়াকরণ হচ্ছে…"
                            dictationState.partialText.isNotBlank() -> dictationState.partialText
                            dictationState.distanceHintBn.isNotBlank() -> dictationState.distanceHintBn
                            else -> dictationState.gateState.labelBn
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.keyLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (dictationState.isRecording) {
                        Text(
                            text = String.format("%.1fs", dictationState.elapsedMs / 1000f),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.keySubLabel
                        )
                    }
                }
            }

            dictationState.lastError != null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(palette.micRecordingBackground.copy(alpha = 0.12f))
                        .padding(start = 10.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = palette.micRecordingBackground,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = dictationState.lastError.shortBn,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.keyLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissError) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "বন্ধ করুন",
                            tint = palette.keySubLabel,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            dictationState.showSuccessFlash -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(StatusReadyGreen.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = StatusReadyGreen, modifier = Modifier.size(18.dp))
                    Text(
                        text = "ভয়েস টেক্সট যুক্ত হয়েছে",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.keyLabel
                    )
                }
            }

            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolbarIconButton(
                        selected = activePanel == KeyboardPanel.EMOJI,
                        contentDescription = "ইমোজি",
                        testTag = "tb_emoji_btn",
                        onClick = {
                            onPanelChange(if (activePanel == KeyboardPanel.EMOJI) KeyboardPanel.KEYS else KeyboardPanel.EMOJI)
                        }
                    ) {
                        Icon(
                            imageVector = if (activePanel == KeyboardPanel.EMOJI) Icons.Default.Keyboard else Icons.Default.EmojiEmotions,
                            contentDescription = null,
                            tint = if (activePanel == KeyboardPanel.EMOJI) palette.primaryActionBg else palette.keySubLabel,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    ToolbarIconButton(
                        selected = activePanel == KeyboardPanel.CLIPBOARD,
                        contentDescription = "ক্লিপবোর্ড",
                        testTag = "tb_clipboard_btn",
                        onClick = {
                            onPanelChange(if (activePanel == KeyboardPanel.CLIPBOARD) KeyboardPanel.KEYS else KeyboardPanel.CLIPBOARD)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPaste,
                            contentDescription = null,
                            tint = if (activePanel == KeyboardPanel.CLIPBOARD) palette.primaryActionBg else palette.keySubLabel,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Gboard-style 3-slot suggestion strip
                    if (showSuggestions && activePanel == KeyboardPanel.KEYS && suggestionBar.items.isNotEmpty()) {
                        Row(
                            modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            suggestionBar.items.take(3).forEach { item ->
                                val isAutoReady = item.text == suggestionBar.autoAcceptCandidate
                                Surface(
                                    onClick = { onSuggestionClick(item) },
                                    modifier = Modifier.weight(1f).height(34.dp),
                                    shape = RoundedCornerShape(9.dp),
                                    color = when {
                                        isAutoReady -> palette.primaryActionBg.copy(alpha = 0.16f)
                                        item.isPrimary -> palette.suggestionChipBg
                                        else -> Color.Transparent
                                    },
                                    border = if (isAutoReady) BorderStroke(1.dp, palette.primaryActionBg.copy(alpha = 0.55f))
                                    else null
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (item.isOriginal && !item.isPrimary) "\"${item.text}\"" else item.text,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = if (item.isPrimary || isAutoReady) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isAutoReady) palette.primaryActionBg else palette.suggestionChipText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onToggleSuggestions() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    language == KeyboardLanguage.BANGLISH -> "Banglish → বাংলা"
                                    isPhoneticBangla -> "বাংলা (ফোনেটিক)"
                                    language == KeyboardLanguage.BANGLA -> "বাংলা"
                                    else -> "English"
                                } + " · Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.keySubLabel
                            )
                        }
                    }

                    ToolbarIconButton(
                        selected = false,
                        contentDescription = "সেটিংস",
                        testTag = "tb_settings_btn",
                        onClick = onOpenSettings
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = palette.keySubLabel,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarIconButton(
    selected: Boolean,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .testTag(testTag)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) palette.primaryActionBg.copy(alpha = 0.16f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
    }
}

@Composable
private fun LiveWaveformBars(bars: List<Float>, barColor: Color) {
    Row(
        modifier = Modifier.height(22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        bars.forEach { level ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(level.coerceIn(0.18f, 1f))
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun KeyboardCharacterGrid(
    language: KeyboardLanguage,
    usePhoneticLayout: Boolean,
    isShifted: Boolean,
    isSymbolsMode: Boolean,
    symbolsPage2: Boolean,
    showNumberRow: Boolean,
    showKeyBorders: Boolean,
    keyPreviewEnabled: Boolean,
    keyHeight: Dp,
    rowSpacing: Dp,
    accessibilityLargeMode: Boolean,
    onKeyPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    onShiftToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember(language, usePhoneticLayout, isShifted, isSymbolsMode, symbolsPage2) {
        when {
            isSymbolsMode && symbolsPage2 && language == KeyboardLanguage.BANGLA -> KeyboardLayouts.banglaSymbolsPage2Rows
            isSymbolsMode && symbolsPage2 -> KeyboardLayouts.englishSymbolsPage2Rows
            isSymbolsMode && language == KeyboardLanguage.BANGLA -> KeyboardLayouts.banglaSymbolsRows
            isSymbolsMode -> KeyboardLayouts.englishSymbolsRows
            usePhoneticLayout && isShifted -> KeyboardLayouts.englishUpperRows
            usePhoneticLayout -> KeyboardLayouts.englishLowerRows
            language == KeyboardLanguage.BANGLA && isShifted -> KeyboardLayouts.banglaShiftedRows
            language == KeyboardLanguage.BANGLA -> KeyboardLayouts.banglaPrimaryRows
            isShifted -> KeyboardLayouts.englishUpperRows
            else -> KeyboardLayouts.englishLowerRows
        }
    }

    val fontSizeSp = remember(accessibilityLargeMode, language, usePhoneticLayout) {
        when {
            accessibilityLargeMode -> 22.sp
            language == KeyboardLanguage.BANGLA && !usePhoneticLayout -> 20.sp
            else -> 19.sp
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(rowSpacing, Alignment.CenterVertically)
    ) {
        if (showNumberRow && !isSymbolsMode) {
            val numberRow = remember(language, usePhoneticLayout) {
                if (language == KeyboardLanguage.BANGLA && !usePhoneticLayout) KeyboardLayouts.banglaNumberRow
                else KeyboardLayouts.englishNumberRow
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                numberRow.forEach { spec ->
                    CharKey(
                        spec = spec,
                        height = (keyHeight - 4.dp).coerceAtLeast(36.dp),
                        fontSizeSp = 15.sp,
                        showKeyBorders = showKeyBorders,
                        showPreview = keyPreviewEnabled,
                        onPress = onKeyPress,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        rows.forEachIndexed { rowIndex, row ->
            val isLastCharRow = rowIndex == rows.lastIndex
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLastCharRow) {
                    SpecialActionKey(
                        onClick = onShiftToggle,
                        active = if (isSymbolsMode) symbolsPage2 else isShifted,
                        showBorder = showKeyBorders,
                        contentDescription = when {
                            isSymbolsMode -> "আরও চিহ্ন"
                            language == KeyboardLanguage.BANGLA && !usePhoneticLayout -> "যুক্তাক্ষর ও স্বরবর্ণ"
                            else -> "Shift"
                        },
                        modifier = Modifier.weight(1.3f).height(keyHeight).testTag("kb_shift_btn")
                    ) {
                        when {
                            isSymbolsMode -> Text(
                                text = if (symbolsPage2) "?১২৩" else "=\\<",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            language == KeyboardLanguage.BANGLA && !usePhoneticLayout -> Text(
                                text = if (isShifted) "কখ" else "অআ",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            else -> Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else if (row.size == 9) {
                    Spacer(Modifier.weight(0.35f))
                }

                row.forEach { spec ->
                    CharKey(
                        spec = spec,
                        height = keyHeight,
                        fontSizeSp = fontSizeSp,
                        showKeyBorders = showKeyBorders,
                        showPreview = keyPreviewEnabled,
                        onPress = onKeyPress,
                        modifier = Modifier.weight(spec.weight)
                    )
                }

                if (isLastCharRow) {
                    BackspaceKey(
                        showBorder = showKeyBorders,
                        onBackspace = onBackspace,
                        onDeleteWord = onDeleteWord,
                        modifier = Modifier.weight(1.3f).height(keyHeight).testTag("kb_backspace_btn")
                    )
                } else if (row.size == 9) {
                    Spacer(Modifier.weight(0.35f))
                }
            }
        }
    }
}

@Composable
private fun KeyboardBottomBar(
    language: KeyboardLanguage,
    isPhoneticBangla: Boolean,
    isSymbolsMode: Boolean,
    showKeyBorders: Boolean,
    enterActionType: EnterActionType,
    keyHeight: Dp,
    accessibilityLargeMode: Boolean,
    dictationState: DictationUiState,
    onSymbolsToggle: () -> Unit,
    onLanguageCycle: () -> Unit,
    onShowSystemImePicker: () -> Unit,
    onKeyPress: (String) -> Unit,
    onCursorMove: (Int) -> Unit,
    onEnter: () -> Unit,
    onMicTap: () -> Unit,
    onMicHoldStart: () -> Unit,
    onMicHoldEnd: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    val bottomHeight = if (accessibilityLargeMode) keyHeight + 6.dp else keyHeight + 2.dp

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpecialActionKey(
            onClick = onSymbolsToggle,
            active = isSymbolsMode,
            showBorder = showKeyBorders,
            contentDescription = "চিহ্ন ও সংখ্যা",
            modifier = Modifier.weight(1.1f).height(bottomHeight).testTag("kb_symbols_btn")
        ) {
            Text(
                text = if (isSymbolsMode) "অ" else "?১২৩",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        // Dedicated Globe key: short press = internal cycle, long press = Android keyboard picker ONLY
        GlobeLanguageKey(
            height = bottomHeight,
            showBorder = showKeyBorders,
            onShortPress = onLanguageCycle,
            onLongPress = onShowSystemImePicker,
            modifier = Modifier.weight(0.95f)
        )

        SpacebarKey(
            label = when (language) {
                KeyboardLanguage.BANGLA -> if (isPhoneticBangla) "বাংলা (Avro)" else "বাংলা"
                KeyboardLanguage.BANGLISH -> "Banglish"
                KeyboardLanguage.ENGLISH -> "English"
            },
            height = bottomHeight,
            showBorder = showKeyBorders,
            onTapSpace = { onKeyPress(" ") },
            onCursorMove = onCursorMove,
            modifier = Modifier.weight(2.6f)
        )

        LargeMicKey(
            dictationState = dictationState,
            height = bottomHeight,
            onMicTap = onMicTap,
            onMicHoldStart = onMicHoldStart,
            onMicHoldEnd = onMicHoldEnd,
            modifier = Modifier.weight(1.25f)
        )

        Surface(
            onClick = onEnter,
            modifier = Modifier.weight(1.1f).height(bottomHeight).testTag("kb_enter_btn"),
            shape = RoundedCornerShape(10.dp),
            color = palette.primaryActionBg
        ) {
            Box(contentAlignment = Alignment.Center) {
                val icon = when (enterActionType) {
                    EnterActionType.SEND -> Icons.AutoMirrored.Filled.Send
                    EnterActionType.SEARCH -> Icons.Default.Search
                    EnterActionType.DONE -> Icons.Default.Check
                    EnterActionType.NEXT, EnterActionType.NEWLINE -> Icons.AutoMirrored.Filled.KeyboardReturn
                }
                Icon(
                    imageVector = icon,
                    contentDescription = enterActionType.name,
                    tint = palette.primaryActionContent,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun GlobeLanguageKey(
    height: Dp,
    showBorder: Boolean,
    onShortPress: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val latestShort by rememberUpdatedState(onShortPress)
    val latestLong by rememberUpdatedState(onLongPress)

    Surface(
        modifier = modifier
            .height(height)
            .testTag("kb_globe_btn")
            .semantics { contentDescription = "ভাষা পরিবর্তন (চাপুন: বাংলা/Banglish/EN, চেপে ধরুন: কিবোর্ড তালিকা)" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    var longFired = false
                    val lpJob = scope.launch {
                        delay(420L)
                        longFired = true
                        latestLong()
                    }
                    try {
                        do {
                            val event = awaitPointerEvent()
                        } while (event.changes.any { it.pressed })
                    } finally {
                        lpJob.cancel()
                        pressed = false
                    }
                    if (!longFired) latestShort()
                }
            },
        shape = RoundedCornerShape(9.dp),
        color = if (pressed) palette.keyPressedBackground else palette.specialKeyBackground,
        border = if (showBorder) BorderStroke(0.5.dp, palette.keyBorder) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = null,
                tint = palette.keyLabel,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SpacebarKey(
    label: String,
    height: Dp,
    showBorder: Boolean,
    onTapSpace: () -> Unit,
    onCursorMove: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    var dragAccum by remember { mutableFloatStateOf(0f) }
    var draggingCursor by remember { mutableStateOf(false) }
    val latestOnTap by rememberUpdatedState(onTapSpace)
    val latestOnCursorMove by rememberUpdatedState(onCursorMove)
    val stepPx = 28f

    Surface(
        modifier = modifier
            .height(height)
            .testTag("kb_space_btn")
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragAccum = 0f
                        draggingCursor = true
                    },
                    onDragEnd = { draggingCursor = false },
                    onDragCancel = { draggingCursor = false },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                        if (dragAccum >= stepPx) {
                            latestOnCursorMove(1)
                            dragAccum -= stepPx
                        } else if (dragAccum <= -stepPx) {
                            latestOnCursorMove(-1)
                            dragAccum += stepPx
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { latestOnTap() })
            },
        shape = RoundedCornerShape(10.dp),
        color = if (draggingCursor) palette.keyPressedBackground else palette.keyBackground,
        border = if (showBorder) BorderStroke(0.5.dp, palette.keyBorder) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (draggingCursor) {
                Icon(
                    imageVector = Icons.Default.SpaceBar,
                    contentDescription = "কার্সর সরান",
                    tint = palette.primaryActionBg,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.keySubLabel
                )
            }
        }
    }
}

@Composable
private fun LargeMicKey(
    dictationState: DictationUiState,
    height: Dp,
    onMicTap: () -> Unit,
    onMicHoldStart: () -> Unit,
    onMicHoldEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current

    val latestTap by rememberUpdatedState(onMicTap)
    val latestHoldStart by rememberUpdatedState(onMicHoldStart)
    val latestHoldEnd by rememberUpdatedState(onMicHoldEnd)

    val bgColor = when {
        dictationState.isRecording -> palette.micRecordingBackground
        dictationState.showSuccessFlash -> StatusReadyGreen
        dictationState.lastError != null -> palette.micRecordingBackground.copy(alpha = 0.85f)
        dictationState.isLoadingModel || dictationState.isProcessing -> palette.primaryActionBg.copy(alpha = 0.85f)
        else -> palette.micIdleBackground
    }

    val pulse = if (dictationState.isRecording) {
        val infinite = rememberInfiniteTransition(label = "mic_pulse")
        infinite.animateFloat(
            initialValue = 1f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        ).value
    } else 1f

    Surface(
        modifier = modifier
            .height(height)
            .scale(pulse)
            .testTag("kb_mic_btn")
            .semantics {
                contentDescription = if (dictationState.isRecording) "ভয়েস রেকর্ড বন্ধ করুন" else "বাংলা ভয়েস টাইপিং"
            }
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
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        shadowElevation = if (dictationState.isRecording) 4.dp else 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                dictationState.isRecording -> Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = null,
                    tint = palette.micRecordingContent,
                    modifier = Modifier.size(26.dp)
                )
                dictationState.isLoadingModel || dictationState.isProcessing -> Icon(
                    imageVector = Icons.Default.HourglassTop,
                    contentDescription = null,
                    tint = palette.micIdleContent,
                    modifier = Modifier.size(22.dp)
                )
                dictationState.showSuccessFlash -> Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                else -> Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = palette.micIdleContent,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}

@Composable
private fun CharKey(
    spec: KeySpec,
    height: Dp,
    fontSizeSp: androidx.compose.ui.unit.TextUnit,
    showKeyBorders: Boolean,
    showPreview: Boolean,
    onPress: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    val scope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }
    var showAlternates by remember { mutableStateOf(false) }
    val latestOnPress by rememberUpdatedState(onPress)

    Box(modifier = modifier.height(height)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .pointerInput(spec) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        var longPressed = false
                        val lpJob: Job? = if (spec.alternates.isNotEmpty()) {
                            scope.launch {
                                delay(GBOARD_LONG_PRESS_MS)
                                longPressed = true
                                showAlternates = true
                            }
                        } else null
                        try {
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                        } finally {
                            lpJob?.cancel()
                            isPressed = false
                        }
                        if (!longPressed) latestOnPress(spec.output)
                    }
                },
            shape = RoundedCornerShape(9.dp),
            color = when {
                isPressed -> palette.keyPressedBackground
                spec.isSpecial -> palette.specialKeyBackground
                else -> palette.keyBackground
            },
            border = if (showKeyBorders) BorderStroke(0.5.dp, palette.keyBorder) else null
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = spec.label,
                    fontSize = fontSizeSp,
                    fontWeight = FontWeight.Medium,
                    color = palette.keyLabel,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                if (spec.alternates.isNotEmpty()) {
                    Text(
                        text = spec.alternates.first(),
                        fontSize = 9.sp,
                        color = palette.keySubLabel.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 3.dp, top = 1.dp)
                    )
                }
            }
        }

        if (showPreview && isPressed && !showAlternates) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -110)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.keyBackground,
                    border = BorderStroke(1.dp, palette.keyBorder),
                    shadowElevation = 6.dp
                ) {
                    Box(
                        modifier = Modifier.size(width = 48.dp, height = 52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = spec.label,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.keyLabel
                        )
                    }
                }
            }
        }

        if (showAlternates && spec.alternates.isNotEmpty()) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -116),
                onDismissRequest = { showAlternates = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.keyBackground,
                    border = BorderStroke(1.dp, palette.primaryActionBg.copy(alpha = 0.5f)),
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        (listOf(spec.output) + spec.alternates).forEach { alt ->
                            Surface(
                                onClick = {
                                    latestOnPress(alt)
                                    showAlternates = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (alt == spec.output) palette.primaryActionBg.copy(alpha = 0.14f) else Color.Transparent
                            ) {
                                Box(
                                    modifier = Modifier.size(width = 42.dp, height = 44.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = alt,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.keyLabel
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

@Composable
private fun SpecialActionKey(
    onClick: () -> Unit,
    active: Boolean,
    showBorder: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.semantics { this.contentDescription = contentDescription },
        shape = RoundedCornerShape(9.dp),
        color = when {
            active -> palette.primaryActionBg.copy(alpha = 0.2f)
            pressed -> palette.keyPressedBackground
            else -> palette.specialKeyBackground
        },
        contentColor = if (active) palette.primaryActionBg else palette.keyLabel,
        border = if (showBorder) BorderStroke(0.5.dp, palette.keyBorder) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun BackspaceKey(
    showBorder: Boolean,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val latestBackspace by rememberUpdatedState(onBackspace)
    val latestDeleteWord by rememberUpdatedState(onDeleteWord)

    Surface(
        modifier = modifier
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {},
                    onHorizontalDrag = { change, dragAmount ->
                        if (dragAmount < -42f) {
                            change.consume()
                            latestDeleteWord()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    latestBackspace()
                    val repeatJob = scope.launch {
                        delay(360L)
                        while (true) {
                            latestBackspace()
                            delay(50L)
                        }
                    }
                    try {
                        do {
                            val event = awaitPointerEvent()
                        } while (event.changes.any { it.pressed })
                    } finally {
                        repeatJob.cancel()
                        pressed = false
                    }
                }
            },
        shape = RoundedCornerShape(9.dp),
        color = if (pressed) palette.keyPressedBackground else palette.specialKeyBackground,
        border = if (showBorder) BorderStroke(0.5.dp, palette.keyBorder) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = "মুছুন (বামে সোয়াইপ: শব্দ মুছুন)",
                tint = palette.keyLabel,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
