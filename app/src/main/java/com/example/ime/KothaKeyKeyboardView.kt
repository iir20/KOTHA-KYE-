package com.example.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.asr.DictationUiState
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeySettings
import com.example.ui.theme.LocalKeyboardPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class EnterActionType {
    NEWLINE, SEND, SEARCH, DONE, NEXT
}

@Composable
fun KothaKeyKeyboardView(
    settings: KothaKeySettings,
    language: KeyboardLanguage,
    isShifted: Boolean,
    isSymbolsMode: Boolean,
    isPasswordField: Boolean,
    enterActionType: EnterActionType,
    suggestions: List<String>,
    dictationState: DictationUiState,
    showClearConfirm: Boolean,
    onKeyPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onShiftToggle: () -> Unit,
    onSymbolsToggle: () -> Unit,
    onLanguageCycle: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onMicTap: () -> Unit,
    onMicHoldStart: () -> Unit,
    onMicHoldEnd: () -> Unit,
    onDismissError: () -> Unit,
    onConfirmClear: () -> Unit,
    onCancelClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    val baseKeyHeight = settings.keyboardHeight.keyHeightDp.dp
    val keyHeight = if (settings.accessibilityLargeMode) baseKeyHeight + 6.dp else baseKeyHeight
    val textScale = if (settings.accessibilityLargeMode) 1.18f else 1.0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.trayBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 6.dp)
        ) {
            // 1. Suggestion / Voice Status / Error Strip
            KeyboardTopStrip(
                isPasswordField = isPasswordField,
                suggestions = suggestions,
                dictationState = dictationState,
                showClearConfirm = showClearConfirm,
                accessibilityLargeMode = settings.accessibilityLargeMode,
                onSuggestionClick = onSuggestionClick,
                onDismissError = onDismissError,
                onConfirmClear = onConfirmClear,
                onCancelClear = onCancelClear
            )

            // 2. Character Rows
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(if (settings.accessibilityLargeMode) 6.dp else 5.dp)
            ) {
                when {
                    isSymbolsMode -> {
                        val rows = if (language == KeyboardLanguage.BANGLA) {
                            KeyboardLayouts.banglaSymbolsRows
                        } else {
                            KeyboardLayouts.englishSymbolsRows
                        }
                        rows.forEachIndexed { idx, row ->
                            if (idx == rows.lastIndex) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    row.forEach { key ->
                                        CharKey(
                                            spec = key,
                                            height = keyHeight,
                                            textScale = textScale,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onKeyPress(key.output) }
                                        )
                                    }
                                    BackspaceKey(
                                        height = keyHeight,
                                        modifier = Modifier.weight(1.45f),
                                        onBackspace = onBackspace
                                    )
                                }
                            } else {
                                KeyRow(row, keyHeight, textScale, onKeyPress)
                            }
                        }
                    }

                    language == KeyboardLanguage.BANGLA -> {
                        val rows = if (isShifted) {
                            KeyboardLayouts.banglaShiftedRows
                        } else {
                            KeyboardLayouts.banglaPrimaryRows
                        }
                        rows.forEachIndexed { idx, row ->
                            if (idx == rows.lastIndex) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconActionKey(
                                        icon = Icons.Default.KeyboardCapslock,
                                        contentDescription = "যুক্তবর্ণ ও স্বরবর্ণ",
                                        height = keyHeight,
                                        active = isShifted,
                                        modifier = Modifier.weight(1.3f).testTag("kb_shift_btn"),
                                        onClick = onShiftToggle
                                    )
                                    row.take(8).forEach { key ->
                                        CharKey(
                                            spec = key,
                                            height = keyHeight,
                                            textScale = textScale,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onKeyPress(key.output) }
                                        )
                                    }
                                    BackspaceKey(
                                        height = keyHeight,
                                        modifier = Modifier.weight(1.35f),
                                        onBackspace = onBackspace
                                    )
                                }
                            } else {
                                KeyRow(row, keyHeight, textScale, onKeyPress)
                            }
                        }
                    }

                    else -> {
                        // English or Banglish
                        if (language == KeyboardLanguage.BANGLISH && !settings.accessibilityLargeMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                KeyboardLayouts.banglishQuickRow.forEach { key ->
                                    CharKey(
                                        spec = key,
                                        height = 38.dp,
                                        textScale = 0.95f,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onKeyPress(key.output) }
                                    )
                                }
                            }
                        }
                        val rows = if (isShifted) {
                            KeyboardLayouts.englishUpperRows
                        } else {
                            KeyboardLayouts.englishLowerRows
                        }
                        KeyRow(rows[0], keyHeight, textScale, onKeyPress)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rows[1].forEach { key ->
                                CharKey(
                                    spec = key,
                                    height = keyHeight,
                                    textScale = textScale,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onKeyPress(key.output) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconActionKey(
                                icon = Icons.Default.KeyboardCapslock,
                                contentDescription = "Shift",
                                height = keyHeight,
                                active = isShifted,
                                modifier = Modifier.weight(1.45f).testTag("kb_shift_btn"),
                                onClick = onShiftToggle
                            )
                            rows[2].forEach { key ->
                                CharKey(
                                    spec = key,
                                    height = keyHeight,
                                    textScale = textScale,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onKeyPress(key.output) }
                                )
                            }
                            BackspaceKey(
                                height = keyHeight,
                                modifier = Modifier.weight(1.45f),
                                onBackspace = onBackspace
                            )
                        }
                    }
                }

                // 3. Bottom Control Bar with LARGE Prominent Microphone Button
                val bottomHeight = if (settings.accessibilityLargeMode) keyHeight + 6.dp else keyHeight + 2.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextActionKey(
                        label = when {
                            isSymbolsMode && language == KeyboardLanguage.BANGLA -> "কখ"
                            isSymbolsMode -> "ABC"
                            language == KeyboardLanguage.BANGLA -> "১২৩"
                            else -> "123"
                        },
                        height = bottomHeight,
                        modifier = Modifier.weight(1.15f).testTag("kb_symbols_btn"),
                        onClick = onSymbolsToggle
                    )
                    LanguageSwitchKey(
                        language = language,
                        height = bottomHeight,
                        modifier = Modifier.weight(1.25f).testTag("kb_lang_btn"),
                        onClick = onLanguageCycle
                    )
                    SpaceBarKey(
                        label = language.displayBn,
                        height = bottomHeight,
                        modifier = Modifier.weight(if (settings.accessibilityLargeMode) 2.2f else 2.8f)
                            .testTag("kb_space_btn"),
                        onClick = { onKeyPress(" ") }
                    )
                    // Large obvious voice button directly in the primary thumb zone
                    KeyboardMicButton(
                        isRecording = dictationState.isRecording,
                        isPasswordField = isPasswordField,
                        height = bottomHeight,
                        largeMode = settings.accessibilityLargeMode,
                        modifier = Modifier
                            .weight(if (settings.accessibilityLargeMode) 1.9f else 1.45f)
                            .testTag("kb_mic_btn"),
                        onTap = onMicTap,
                        onHoldStart = onMicHoldStart,
                        onHoldEnd = onMicHoldEnd
                    )
                    EnterActionKey(
                        actionType = enterActionType,
                        height = bottomHeight,
                        modifier = Modifier.weight(1.25f).testTag("kb_enter_btn"),
                        onClick = onEnter
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyboardTopStrip(
    isPasswordField: Boolean,
    suggestions: List<String>,
    dictationState: DictationUiState,
    showClearConfirm: Boolean,
    accessibilityLargeMode: Boolean,
    onSuggestionClick: (String) -> Unit,
    onDismissError: () -> Unit,
    onConfirmClear: () -> Unit,
    onCancelClear: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    val stripHeight = if (accessibilityLargeMode) 52.dp else 46.dp

    Surface(
        modifier = Modifier.fillMaxWidth().height(stripHeight),
        color = palette.stripBackground,
        tonalElevation = 1.dp
    ) {
        AnimatedContent(
            targetState = when {
                showClearConfirm -> "clear_confirm"
                isPasswordField -> "password"
                dictationState.isRecording -> "recording"
                dictationState.isProcessing -> "processing"
                dictationState.lastError != null -> "error"
                else -> "suggestions"
            },
            label = "kb_top_strip"
        ) { mode ->
            when (mode) {
                "clear_confirm" -> Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "বর্তমান ভয়েস লেখা মুছবেন?",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.keyLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = onCancelClear,
                            shape = RoundedCornerShape(10.dp),
                            color = palette.specialKeyBackground,
                            modifier = Modifier.height(34.dp)
                        ) {
                            Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text("না", color = palette.keyLabel, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Surface(
                            onClick = onConfirmClear,
                            shape = RoundedCornerShape(10.dp),
                            color = palette.micRecordingBackground,
                            modifier = Modifier.height(34.dp)
                        ) {
                            Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text("মুছুন", color = palette.micRecordingContent, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                "password" -> Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = palette.keySubLabel,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "পাসওয়ার্ড ঘরে ভয়েস ও সাজেশন বন্ধ",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.keySubLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                "recording" -> Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniWaveform(bars = dictationState.waveformBars.takeLast(8), color = palette.micRecordingBackground)
                    Text(
                        text = dictationState.partialText.ifBlank { dictationState.statusTextBn.ifBlank { "শুনছি..." } },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.keyLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatElapsed(dictationState.elapsedMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.micRecordingBackground
                    )
                }

                "processing" -> Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "প্রক্রিয়াকরণ হচ্ছে...",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primaryActionBg
                    )
                }

                "error" -> Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = dictationState.lastError?.shortBn.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.micRecordingBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(onClick = onDismissError),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "বন্ধ করুন",
                            tint = palette.keySubLabel,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                else -> {
                    val scrollState = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scrollState)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (suggestions.isEmpty()) {
                            Text(
                                text = "ভয়েস ফোনেই থাকে · অফলাইন",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.keySubLabel,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        } else {
                            suggestions.forEach { suggestion ->
                                Surface(
                                    onClick = { onSuggestionClick(suggestion) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.suggestionChipBg,
                                    border = BorderStroke(0.5.dp, palette.keyBorder),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 180.dp)
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.suggestionChipText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
}

@Composable
private fun KeyRow(
    keys: List<KeySpec>,
    keyHeight: Dp,
    textScale: Float,
    onKeyPress: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        keys.forEach { spec ->
            CharKey(
                spec = spec,
                height = keyHeight,
                textScale = textScale,
                modifier = Modifier.weight(spec.weight),
                onClick = { onKeyPress(spec.output) }
            )
        }
    }
}

@Composable
private fun CharKey(
    spec: KeySpec,
    height: Dp,
    textScale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val bg = when {
        pressed -> palette.keyPressedBackground
        spec.isSpecial -> palette.specialKeyBackground
        else -> palette.keyBackground
    }

    Surface(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(0.5.dp, palette.keyBorder),
        shadowElevation = if (pressed) 0.dp else 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = spec.label,
                color = palette.keyLabel,
                fontSize = (18f * textScale).sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun IconActionKey(
    icon: ImageVector,
    contentDescription: String,
    height: Dp,
    active: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(10.dp),
        color = if (active) palette.primaryActionBg else palette.specialKeyBackground,
        border = BorderStroke(0.5.dp, palette.keyBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) palette.primaryActionContent else palette.keyLabel,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun BackspaceKey(
    height: Dp,
    modifier: Modifier = Modifier,
    onBackspace: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .height(height)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onBackspace()
                        val repeatJob = scope.launch {
                            delay(420L)
                            while (true) {
                                onBackspace()
                                delay(65L)
                            }
                        }
                        tryAwaitRelease()
                        repeatJob.cancel()
                        pressed = false
                    }
                )
            },
        shape = RoundedCornerShape(10.dp),
        color = if (pressed) palette.keyPressedBackground else palette.specialKeyBackground,
        border = BorderStroke(0.5.dp, palette.keyBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = "মুছুন",
                tint = palette.keyLabel,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TextActionKey(
    label: String,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(10.dp),
        color = palette.specialKeyBackground,
        border = BorderStroke(0.5.dp, palette.keyBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.keyLabel,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LanguageSwitchKey(
    language: KeyboardLanguage,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(10.dp),
        color = palette.specialKeyBackground,
        border = BorderStroke(0.5.dp, palette.keyBorder)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = "ভাষা বদলান",
                tint = palette.keyLabel,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = when (language) {
                    KeyboardLanguage.BANGLA -> "বাং"
                    KeyboardLanguage.BANGLISH -> "Bng"
                    KeyboardLanguage.ENGLISH -> "EN"
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.keyLabel,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SpaceBarKey(
    label: String,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Surface(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (pressed) palette.keyPressedBackground else palette.keyBackground,
        border = BorderStroke(0.5.dp, palette.keyBorder),
        shadowElevation = if (pressed) 0.dp else 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.keySubLabel,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun KeyboardMicButton(
    isRecording: Boolean,
    isPasswordField: Boolean,
    height: Dp,
    largeMode: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRecording) 1.07f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val bg = when {
        isPasswordField -> palette.specialKeyBackground
        isRecording -> palette.micRecordingBackground
        else -> palette.micIdleBackground
    }
    val fg = when {
        isPasswordField -> palette.keySubLabel
        isRecording -> palette.micRecordingContent
        else -> palette.micIdleContent
    }

    Surface(
        modifier = modifier
            .height(height)
            .scale(pulseScale)
            .pointerInput(isPasswordField, isRecording) {
                detectTapGestures(
                    onTap = { onTap() },
                    onLongPress = {
                        if (!isPasswordField && !isRecording) {
                            onHoldStart()
                        }
                    },
                    onPress = {
                        val released = tryAwaitRelease()
                        if (released && isRecording && !isPasswordField) {
                            onHoldEnd()
                        }
                    }
                )
            },
        shape = RoundedCornerShape(14.dp),
        color = bg,
        shadowElevation = if (isPasswordField) 0.dp else 2.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = when {
                    isPasswordField -> Icons.Default.Lock
                    isRecording -> Icons.Default.Stop
                    else -> Icons.Default.Mic
                },
                contentDescription = if (isRecording) "রেকর্ডিং বন্ধ করুন" else "বাংলায় বলুন",
                tint = fg,
                modifier = Modifier.size(if (largeMode) 26.dp else 22.dp)
            )
            if (largeMode && !isPasswordField) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isRecording) "থামান" else "বলুন",
                    style = MaterialTheme.typography.labelLarge,
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EnterActionKey(
    actionType: EnterActionType,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalKeyboardPalette.current
    val icon = when (actionType) {
        EnterActionType.SEND -> Icons.AutoMirrored.Filled.Send
        EnterActionType.SEARCH -> Icons.Default.Search
        EnterActionType.DONE -> Icons.Default.Check
        EnterActionType.NEXT, EnterActionType.NEWLINE -> Icons.AutoMirrored.Filled.KeyboardReturn
    }
    Surface(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(10.dp),
        color = palette.primaryActionBg
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = "এন্টার",
                tint = palette.primaryActionContent,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun MiniWaveform(bars: List<Float>, color: Color) {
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
                    .background(color)
            )
        }
    }
}

private fun formatElapsed(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format("%d:%02d", min, sec)
}
