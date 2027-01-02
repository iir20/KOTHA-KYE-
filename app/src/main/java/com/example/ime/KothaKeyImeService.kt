package com.example.ime

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.asr.AudioCaptureController
import com.example.data.BanglaLayoutMode
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeyContainer
import com.example.data.KothaKeySettings
import com.example.data.OneHandedMode
import com.example.data.ThemeMode
import com.example.data.db.ClipboardItem
import com.example.data.db.DictionaryWord
import com.example.text.BanglaGraphemeHelper
import com.example.text.BanglaTextProcessor
import com.example.text.BanglishTransliterator
import com.example.text.ProcessedUtterance
import com.example.text.SuggestionBarResult
import com.example.text.SuggestionItem
import com.example.text.SuggestionLanguageMode
import com.example.ui.theme.KothaKeyTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Real Android InputMethodService for KothaKey.
 *
 * - Synchronous InputConnection.commitText() FIRST for near-zero typing lag.
 * - Off-main-thread debounced (25ms) 3-slot Gboard-style suggestion engine.
 * - Cluster-safe Bangla Backspace & cursor stepping via BanglaGraphemeHelper.
 * - High-confidence Banglish conversion / English contraction on Space, with instant Backspace undo!
 * - Per-app language memory & strict password field protection (no suggestions/learning/clipboard).
 * - Strict SpeechGate silence rejection with configurable audio source & strictness.
 */
@OptIn(FlowPreview::class)
class KothaKeyImeService : InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private lateinit var container: KothaKeyContainer
    private lateinit var audioController: AudioCaptureController
    private var systemClipboard: ClipboardManager? = null

    private var activeLanguage by mutableStateOf(KeyboardLanguage.BANGLA)
    private var activeAppPackage: String? = null
    private val perAppLanguageMemory = mutableMapOf<String, KeyboardLanguage>()
    private val userPreferredConversions = java.util.concurrent.ConcurrentHashMap<String, String>()

    private var isShifted by mutableStateOf(false)
    private var isSymbolsMode by mutableStateOf(false)
    private var isPasswordField by mutableStateOf(false)
    private var enterActionType by mutableStateOf(EnterActionType.NEWLINE)
    private var activePanel by mutableStateOf(KeyboardPanel.KEYS)
    private var showClearConfirm by mutableStateOf(false)
    private var activeEditorInfo: EditorInfo? = null
    private var lastDictatedText: String = ""
    private var latestDictatedSpanLength = 0
    private var lastSpaceTapMs = 0L
    private var lastGlobeTapMs = 0L
    private var lastSavedClipKey: String? = null
    private var lastCommittedChar: Char? = null
    private var clipboardFeedback by mutableStateOf<String?>(null)

    // Tracks immediate undo target after auto-conversion on Space
    private data class PendingUndo(val originalWord: String, val committedText: String)
    private var pendingUndo: PendingUndo? = null

    private var cachedSettings by mutableStateOf(KothaKeySettings())
    private var cachedDictionary by mutableStateOf<List<DictionaryWord>>(emptyList())
    private var cachedClipboardItems by mutableStateOf<List<ClipboardItem>>(emptyList())
    private var suggestionBar by mutableStateOf(SuggestionBarResult(emptyList()))

    private val currentWordFlow = MutableStateFlow("")
    private val previousWordFlow = MutableStateFlow("")
    private val languageFlow = MutableStateFlow(KeyboardLanguage.BANGLA)
    private val dictionaryFlow = MutableStateFlow<List<DictionaryWord>>(emptyList())
    private val settingsFlow = MutableStateFlow(KothaKeySettings())

    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClipboardIfAllowed()
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        container = KothaKeyContainer.getInstance(applicationContext)
        audioController = AudioCaptureController(applicationContext, container.tinyAsrEngine, serviceScope)

        systemClipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        runCatching { systemClipboard?.addPrimaryClipChangedListener(clipboardListener) }

        serviceScope.launch {
            container.dictionaryRepository.seedDefaultsIfEmpty()
        }
        serviceScope.launch {
            container.settingsRepository.settingsFlow.collectLatest { settings ->
                cachedSettings = settings
                settingsFlow.value = settings
            }
        }
        serviceScope.launch {
            container.dictionaryRepository.allWords.collectLatest { words ->
                cachedDictionary = words
                dictionaryFlow.value = words
            }
        }
        serviceScope.launch {
            container.clipboardRepository.items.collectLatest { items ->
                cachedClipboardItems = items
            }
        }
        serviceScope.launch(Dispatchers.IO) {
            container.settingsRepository.preferredConversionsFlow.collectLatest { saved ->
                userPreferredConversions.clear()
                userPreferredConversions.putAll(saved)
            }
        }

        // Fast off-main-thread 3-slot suggestion pipeline
        serviceScope.launch {
            combine(
                currentWordFlow.debounce(25L),
                previousWordFlow,
                languageFlow,
                dictionaryFlow,
                settingsFlow
            ) { word, prevWord, lang, dict, settings ->
                SuggestionInput(word, prevWord, lang, dict, settings)
            }
                .map { input ->
                    if (isPasswordField || !input.settings.showSuggestions) {
                        SuggestionBarResult(emptyList())
                    } else {
                        val t0 = System.nanoTime()
                        val mode = when {
                            input.lang == KeyboardLanguage.BANGLISH -> SuggestionLanguageMode.BANGLISH
                            input.lang == KeyboardLanguage.BANGLA && input.settings.banglaLayoutMode == BanglaLayoutMode.PHONETIC ->
                                SuggestionLanguageMode.BANGLISH
                            input.lang == KeyboardLanguage.BANGLA -> SuggestionLanguageMode.BANGLA
                            else -> SuggestionLanguageMode.ENGLISH
                        }
                        val bar = BanglishTransliterator.buildSuggestionBar(
                            currentWord = input.word,
                            previousWord = input.prevWord,
                            mode = mode,
                            dictionaryWords = input.dict,
                            userPreferredConversions = userPreferredConversions,
                            autoConvertBanglish = input.settings.autoConvertBanglishOnSpace
                        )
                        container.lastSuggestionLatencyMs = (System.nanoTime() - t0) / 1_000_000L
                        bar
                    }
                }
                .flowOn(Dispatchers.Default)
                .collectLatest { computed ->
                    suggestionBar = computed
                }
        }
    }

    override fun onCreateInputView(): View {
        val decorView = window?.window?.decorView
        decorView?.setViewTreeLifecycleOwner(this)
        decorView?.setViewTreeViewModelStoreOwner(this)
        decorView?.setViewTreeSavedStateRegistryOwner(this)

        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@KothaKeyImeService)
            setViewTreeViewModelStoreOwner(this@KothaKeyImeService)
            setViewTreeSavedStateRegistryOwner(this@KothaKeyImeService)

            setContent {
                val dictationState by audioController.state.collectAsState()
                val darkTheme = when (cachedSettings.themeMode) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }

                KothaKeyTheme(
                    darkTheme = darkTheme,
                    accentTheme = cachedSettings.accentTheme,
                    highContrast = cachedSettings.highContrastMode
                ) {
                    KothaKeyKeyboardView(
                        settings = cachedSettings,
                        language = activeLanguage,
                        isShifted = isShifted,
                        isSymbolsMode = isSymbolsMode,
                        isPasswordField = isPasswordField,
                        enterActionType = enterActionType,
                        activePanel = activePanel,
                        suggestionBar = suggestionBar,
                        clipboardItems = cachedClipboardItems,
                        clipboardFeedback = clipboardFeedback,
                        dictationState = dictationState,
                        showClearConfirm = showClearConfirm,
                        onKeyPress = { ch -> handleCharacterInput(ch) },
                        onBackspace = { handleBackspace() },
                        onDeleteWord = { handleDeleteWordGesture() },
                        onCursorMove = { dir -> handleCursorMove(dir) },
                        onEnter = { handleEnter() },
                        onShiftToggle = {
                            playFeedback()
                            isShifted = !isShifted
                        },
                        onSymbolsToggle = {
                            playFeedback()
                            isSymbolsMode = !isSymbolsMode
                        },
                        onLanguageCycle = { handleGlobeShortPress() },
                        onShowSystemImePicker = { handleGlobeLongPress() },
                        onSuggestionClick = { item -> handleSuggestionInsert(item) },
                        onToggleSuggestions = {
                            playFeedback()
                            serviceScope.launch {
                                container.settingsRepository.setShowSuggestions(!cachedSettings.showSuggestions)
                            }
                        },
                        onPanelChange = { panel ->
                            playFeedback()
                            clipboardFeedback = null
                            if (panel == KeyboardPanel.CLIPBOARD) {
                                serviceScope.launch(Dispatchers.IO) { captureCurrentClipboardIfAllowed() }
                            }
                            activePanel = panel
                        },
                        onPasteClip = { text ->
                            playFeedback()
                            val ic = currentInputConnection ?: return@KothaKeyKeyboardView
                            ic.commitText(text, 1)
                            lastCommittedChar = text.lastOrNull()
                            pendingUndo = null
                            activePanel = KeyboardPanel.KEYS
                        },
                        onPasteImageClip = { item -> handlePasteImageClip(item) },
                        onToggleClipPin = { item ->
                            serviceScope.launch(Dispatchers.IO) {
                                container.clipboardRepository.togglePin(item)
                            }
                        },
                        onDeleteClip = { id ->
                            serviceScope.launch(Dispatchers.IO) {
                                container.clipboardRepository.deleteById(id)
                            }
                        },
                        onClearUnpinnedClips = {
                            serviceScope.launch(Dispatchers.IO) {
                                container.clipboardRepository.clearUnpinned()
                            }
                        },
                        onClearAllClips = {
                            serviceScope.launch(Dispatchers.IO) {
                                container.clipboardRepository.clearAll()
                            }
                        },
                        onEmojiInsert = { emoji ->
                            playFeedback()
                            val ic = currentInputConnection ?: return@KothaKeyKeyboardView
                            ic.commitText(emoji, 1)
                            lastCommittedChar = emoji.lastOrNull()
                            pendingUndo = null
                            serviceScope.launch(Dispatchers.IO) {
                                container.settingsRepository.recordRecentEmoji(emoji)
                            }
                        },
                        onClearRecentEmojis = {
                            serviceScope.launch(Dispatchers.IO) {
                                container.settingsRepository.clearRecentEmojis()
                            }
                        },
                        onOpenSettings = {
                            playFeedback()
                            runCatching {
                                startActivity(Intent(this@KothaKeyImeService, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                })
                            }
                        },
                        onExpandOneHanded = {
                            serviceScope.launch {
                                container.settingsRepository.setOneHandedMode(OneHandedMode.OFF)
                            }
                        },
                        onSwapOneHanded = {
                            val next = if (cachedSettings.oneHandedMode == OneHandedMode.LEFT) {
                                OneHandedMode.RIGHT
                            } else OneHandedMode.LEFT
                            serviceScope.launch {
                                container.settingsRepository.setOneHandedMode(next)
                            }
                        },
                        onMicTap = { handleMicToggle() },
                        onMicHoldStart = { startDictationIfAllowed() },
                        onMicHoldEnd = { stopDictationIfRunning() },
                        onDismissError = { audioController.clearError() },
                        onConfirmClear = { handleConfirmClearDictation() },
                        onCancelClear = { showClearConfirm = false }
                    )
                }
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        activeEditorInfo = info
        isPasswordField = isPasswordInput(info)
        activeAppPackage = info?.packageName
        if (!restarting) {
            val remembered = if (!isPasswordField) activeAppPackage?.let { perAppLanguageMemory[it] } else null
            activeLanguage = remembered ?: cachedSettings.defaultLanguage
            languageFlow.value = activeLanguage
            isSymbolsMode = false
            activePanel = KeyboardPanel.KEYS
        }
        enterActionType = resolveEnterAction(info)
        pendingUndo = null
        lastCommittedChar = null
        clipboardFeedback = null
        updateWordBuffer("")
        previousWordFlow.value = ""
        showClearConfirm = false
        latestDictatedSpanLength = 0
        audioController.clearError()
        updateAutoCapitalize()
        // Move model metadata & clipboard inspection OFF the UI thread so keyboard opens instantaneously!
        serviceScope.launch(Dispatchers.IO) {
            container.tinyAsrEngine.refreshModelInfo()
            captureCurrentClipboardIfAllowed()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        if (audioController.state.value.isRecording) {
            audioController.cancelDictation()
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            serviceScope.launch { container.tinyAsrEngine.unloadModels() }
        }
    }

    override fun onDestroy() {
        runCatching { systemClipboard?.removePrimaryClipChangedListener(clipboardListener) }
        audioController.cancelDictation()
        serviceScope.launch { container.tinyAsrEngine.unloadModels() }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleCharacterInput(text: String) {
        val t0 = System.nanoTime()
        val ic = currentInputConnection ?: return

        // Handle Spacebar: double-space period OR high-confidence Banglish/contraction auto-accept
        if (text == " ") {
            pendingUndo = null
            if (cachedSettings.doubleSpacePeriod) {
                val now = System.currentTimeMillis()
                if (now - lastSpaceTapMs in 1..380) {
                    val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
                    if (before.endsWith(" ") && before.length >= 2 && before[before.length - 2].isLetterOrDigit()) {
                        val punct = if (activeLanguage == KeyboardLanguage.BANGLA) "। " else ". "
                        ic.deleteSurroundingText(1, 0)
                        ic.commitText(punct, 1)
                        lastSpaceTapMs = 0L
                        updateWordBuffer("")
                        updateAutoCapitalize()
                        container.lastKeyCommitLatencyUs = (System.nanoTime() - t0) / 1_000L
                        playFeedback()
                        return
                    }
                }
                lastSpaceTapMs = now
            }

            // High-confidence Banglish → Bangla OR English contraction auto-accept on Space
            val typed = currentWordFlow.value
            val candidate = suggestionBar.autoAcceptCandidate
            if (!isPasswordField && typed.isNotEmpty() && candidate != null && candidate != typed) {
                ic.deleteSurroundingText(typed.length, 0)
                val replacement = "$candidate "
                ic.commitText(replacement, 1)
                pendingUndo = PendingUndo(originalWord = typed, committedText = replacement)
                previousWordFlow.value = candidate
                updateWordBuffer("")
                container.lastKeyCommitLatencyUs = (System.nanoTime() - t0) / 1_000L
                playFeedback()
                updateAutoCapitalize()
                return
            }
        } else {
            lastSpaceTapMs = 0L
            pendingUndo = null
        }

        // Auto-space after sentence punctuation using local cache (avoids IPC stutter on every tap!)
        val isPunct = text == "।" || text == "," || text == "." || text == "?" || text == "!"
        if (!isPunct && text != " " && text != "\n" && !isPasswordField) {
            val prevChar = lastCommittedChar
            if (prevChar != null && (prevChar == '।' || prevChar == '?' || prevChar == '!' || prevChar == ',')) {
                ic.commitText(" $text", 1)
                lastCommittedChar = text.lastOrNull()
                previousWordFlow.value = ""
                updateWordBuffer(text)
                container.lastKeyCommitLatencyUs = (System.nanoTime() - t0) / 1_000L
                playFeedback()
                return
            }
        }

        // Synchronous commit FIRST for near-zero typing latency
        ic.commitText(text, 1)
        lastCommittedChar = text.lastOrNull()
        container.lastKeyCommitLatencyUs = (System.nanoTime() - t0) / 1_000L
        latestDictatedSpanLength = 0
        playFeedback()

        val isBoundary = text == " " || text == "\n" || isPunct
        if (isBoundary) {
            if (currentWordFlow.value.isNotEmpty()) previousWordFlow.value = currentWordFlow.value
            updateWordBuffer("")
        } else {
            updateWordBuffer(currentWordFlow.value + text)
        }

        if (activeLanguage == KeyboardLanguage.ENGLISH && !isSymbolsMode) {
            if (isShifted && !isBoundary) {
                isShifted = false
            } else if (text == "." || text == "?" || text == "!") {
                isShifted = cachedSettings.autoCapitalizeEnglish
            } else if (text == " ") {
                updateAutoCapitalize()
            }
        }
    }

    private fun updateAutoCapitalize() {
        if (activeLanguage != KeyboardLanguage.ENGLISH || !cachedSettings.autoCapitalizeEnglish || isPasswordField) {
            return
        }
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(4, 0)?.toString().orEmpty()
        isShifted = before.isEmpty() || before.endsWith("\n") ||
            before.endsWith(". ") || before.endsWith("? ") || before.endsWith("! ")
    }

    private fun updateWordBuffer(value: String) {
        if (currentWordFlow.value != value) {
            currentWordFlow.value = value
        }
    }

    private fun handleSuggestionInsert(item: SuggestionItem) {
        playFeedback()
        val ic = currentInputConnection ?: return
        val cur = currentWordFlow.value
        pendingUndo = null

        if (cur.isNotEmpty()) {
            ic.deleteSurroundingText(cur.length, 0)
            if (!isPasswordField && activeLanguage != KeyboardLanguage.ENGLISH) {
                val romanKey = cur.lowercase()
                userPreferredConversions[romanKey] = item.text
                serviceScope.launch(Dispatchers.IO) {
                    container.settingsRepository.recordPreferredConversion(romanKey, item.text)
                }
            }
        }
        ic.commitText("${item.text} ", 1)
        lastCommittedChar = ' '
        previousWordFlow.value = item.text
        updateWordBuffer("")
        if (!isPasswordField) {
            serviceScope.launch(Dispatchers.IO) {
                container.dictionaryRepository.recordUsage(item.text)
            }
        }
    }

    private fun handleBackspace() {
        val t0 = System.nanoTime()
        val ic = currentInputConnection ?: return

        // 1. Instant Undo Autocorrect if tapping backspace immediately after Space auto-conversion!
        val undo = pendingUndo
        if (undo != null) {
            val before = ic.getTextBeforeCursor(undo.committedText.length, 0)?.toString().orEmpty()
            if (before == undo.committedText) {
                ic.deleteSurroundingText(undo.committedText.length, 0)
                ic.commitText(undo.originalWord, 1)
                lastCommittedChar = undo.originalWord.lastOrNull()
                updateWordBuffer(undo.originalWord)
                // Remember user rejected auto-conversion for this word locally
                if (!isPasswordField) {
                    val romanKey = undo.originalWord.lowercase()
                    userPreferredConversions[romanKey] = undo.originalWord
                    serviceScope.launch(Dispatchers.IO) {
                        container.settingsRepository.recordPreferredConversion(romanKey, undo.originalWord)
                    }
                }
                pendingUndo = null
                container.lastKeyCommitLatencyUs = (System.nanoTime() - t0) / 1_000L
                playFeedback()
                return
            }
            pendingUndo = null
        }

        // 2. Delete selection or clean Bangla/Emoji grapheme cluster
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            val before = ic.getTextBeforeCursor(16, 0)?.toString().orEmpty()
            val dropLen = BanglaGraphemeHelper.lastClusterLength(before).coerceAtLeast(1)
            ic.deleteSurroundingText(dropLen, 0)
            val cur = currentWordFlow.value
            if (cur.isNotEmpty()) {
                val wordDrop = BanglaGraphemeHelper.lastClusterLength(cur).coerceAtMost(cur.length)
                updateWordBuffer(cur.dropLast(wordDrop))
            }
        }
        lastCommittedChar = null
        container.lastKeyCommitLatencyUs = (System.nanoTime() - t0) / 1_000L
        playFeedback()
        if (latestDictatedSpanLength > 0) latestDictatedSpanLength--
    }

    private fun handleDeleteWordGesture() {
        playFeedback()
        pendingUndo = null
        lastCommittedChar = null
        val ic = currentInputConnection ?: return
        deleteLastWord(ic)
        updateWordBuffer("")
    }

    private fun handleCursorMove(direction: Int) {
        pendingUndo = null
        lastCommittedChar = null
        val ic = currentInputConnection ?: return
        val keyCode = if (direction < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun handleEnter() {
        playFeedback()
        pendingUndo = null
        val ic = currentInputConnection ?: return
        when (enterActionType) {
            EnterActionType.SEND -> ic.performEditorAction(EditorInfo.IME_ACTION_SEND)
            EnterActionType.SEARCH -> ic.performEditorAction(EditorInfo.IME_ACTION_SEARCH)
            EnterActionType.DONE -> ic.performEditorAction(EditorInfo.IME_ACTION_DONE)
            EnterActionType.NEXT -> ic.performEditorAction(EditorInfo.IME_ACTION_NEXT)
            EnterActionType.NEWLINE -> ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        }
        previousWordFlow.value = ""
        updateWordBuffer("")
        if (enterActionType == EnterActionType.NEWLINE && activeLanguage == KeyboardLanguage.ENGLISH) {
            isShifted = cachedSettings.autoCapitalizeEnglish
        }
    }

    private fun handleMicToggle() {
        playFeedback()
        if (isPasswordField) {
            audioController.setPasswordDisabledError()
            return
        }
        if (audioController.state.value.isRecording) stopDictationIfRunning() else startDictationIfAllowed()
    }

    /** Short press Globe: debounced internal switch — NEVER reloads TinyASR or dictionaries! */
    private fun handleGlobeShortPress() {
        val now = System.currentTimeMillis()
        if (now - lastGlobeTapMs < 100L) return
        lastGlobeTapMs = now
        playFeedback()
        runCatching {
            isSymbolsMode = false
            activePanel = KeyboardPanel.KEYS
            activeLanguage = activeLanguage.next()
            activeAppPackage?.let { pkg ->
                if (!isPasswordField) perAppLanguageMemory[pkg] = activeLanguage
            }
            languageFlow.value = activeLanguage
            pendingUndo = null
            // Preserve composing word cleanly when switching between Banglish ↔ English
            updateAutoCapitalize()
        }
    }

    /** Long press Globe: safely opens Android's keyboard picker ONLY (guarded against BadTokenException). */
    private fun handleGlobeLongPress() {
        playFeedback()
        runCatching {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
    }

    private fun startDictationIfAllowed() {
        if (isPasswordField) {
            audioController.setPasswordDisabledError()
            return
        }
        audioController.startDictation(
            sourcePreference = cachedSettings.audioSourcePreference,
            vadStrictness = cachedSettings.vadStrictness,
            sensitivity = cachedSettings.sensitivityProfile,
            noiseMode = cachedSettings.noiseMode,
            calibration = cachedSettings.voiceCalibration
        ) { rawTranscript, _ ->
            serviceScope.launch(Dispatchers.Main.immediate) {
                applyProcessedDictation(rawTranscript)
            }
        }
    }

    private fun stopDictationIfRunning() {
        audioController.stopDictation()
    }

    private fun applyProcessedDictation(rawTranscript: String) {
        val ic = currentInputConnection ?: return
        val processed = BanglaTextProcessor.processDictation(
            rawTranscript = rawTranscript,
            autoPunctuation = cachedSettings.autoPunctuation,
            autoSpaceAfterDictation = cachedSettings.autoSpaceAfterDictation,
            numberFormatMode = cachedSettings.numberFormatMode,
            englishWordMode = cachedSettings.englishWordMode,
            dictionaryWords = cachedDictionary
        )
        when (processed) {
            is ProcessedUtterance.CommitText -> {
                ic.commitText(processed.text, 1)
                lastCommittedChar = processed.text.lastOrNull()
                lastDictatedText = processed.text
                latestDictatedSpanLength = processed.text.length
                updateWordBuffer("")
                serviceScope.launch(Dispatchers.IO) {
                    container.settingsRepository.setLastDictatedSentence(processed.text.trim())
                    processed.matchedDictionaryWords.forEach { w ->
                        container.dictionaryRepository.recordUsage(w)
                    }
                }
            }

            ProcessedUtterance.DeleteLastWord -> deleteLastWord(ic)
            ProcessedUtterance.DeleteLastLine -> deleteLastLine(ic)
            ProcessedUtterance.UndoLastDictation -> {
                if (latestDictatedSpanLength > 0) {
                    ic.deleteSurroundingText(latestDictatedSpanLength, 0)
                    latestDictatedSpanLength = 0
                }
            }
            ProcessedUtterance.RedoLastDictation -> {
                if (lastDictatedText.isNotEmpty()) {
                    ic.commitText(lastDictatedText, 1)
                    latestDictatedSpanLength = lastDictatedText.length
                }
            }
            ProcessedUtterance.RequestClearConfirmation -> {
                if (latestDictatedSpanLength > 0) showClearConfirm = true
            }

            ProcessedUtterance.Empty -> Unit
        }
    }

    private fun handlePasteImageClip(item: ClipboardItem) {
        playFeedback()
        val path = item.imagePath ?: return
        val mime = item.mimeType ?: "image/png"
        val file = File(path)
        if (!file.exists()) {
            clipboardFeedback = "ছবিটি আর পাওয়া যাচ্ছে না"
            return
        }
        val contentUri = runCatching {
            FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        }.getOrNull() ?: return

        val ic = currentInputConnection
        val editor = activeEditorInfo
        val supportedMimes = if (editor != null) EditorInfoCompat.getContentMimeTypes(editor) else emptyArray()
        val appAcceptsImage = supportedMimes.any { accepted ->
            accepted == "*/*" || accepted == "image/*" || accepted.equals(mime, ignoreCase = true)
        }

        if (ic != null && editor != null && appAcceptsImage) {
            val contentInfo = InputContentInfoCompat(
                contentUri,
                ClipDescription("KothaKey Image", arrayOf(mime)),
                null
            )
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
            } else 0
            val accepted = runCatching {
                InputConnectionCompat.commitContent(ic, editor, contentInfo, flags, null)
            }.getOrDefault(false)
            if (accepted) {
                clipboardFeedback = null
                activePanel = KeyboardPanel.KEYS
                return
            }
        }

        // Honest fallback for apps that do not accept rich image paste
        clipboardFeedback = "এই অ্যাপ ছবি পেস্ট সমর্থন করে না — শেয়ার মেনু খোলা হচ্ছে"
        runCatching {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(Intent.createChooser(shareIntent, "ছবি শেয়ার করুন").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    private fun captureCurrentClipboardIfAllowed() {
        if (isPasswordField || !cachedSettings.clipboardEnabled) return
        val cm = systemClipboard ?: return
        runCatching {
            val clip = cm.primaryClip ?: return
            if (clip.itemCount <= 0) return
            val firstItem = clip.getItemAt(0) ?: return
            val desc = clip.description

            // 1. Check copied screenshot / image URI first (zero broad storage permissions needed!)
            val uri: Uri? = firstItem.uri
            val imgMime = desc?.let { d ->
                (0 until d.mimeTypeCount).map { d.getMimeType(it) }.firstOrNull { it.startsWith("image/") }
            }
            if (uri != null && imgMime != null) {
                val key = "IMG:$uri"
                if (key == lastSavedClipKey) return
                lastSavedClipKey = key
                val sourceLabel = desc.label?.toString()?.takeIf { it.isNotBlank() } ?: "স্ক্রিনশট / ছবি"
                serviceScope.launch(Dispatchers.IO) {
                    container.clipboardRepository.saveImageClip(
                        uri = uri,
                        mimeType = imgMime,
                        sourceLabel = sourceLabel,
                        maxItems = cachedSettings.clipboardMaxItems,
                        autoClearHours = cachedSettings.clipboardAutoClearHours
                    )
                }
                return
            }

            // 2. Otherwise capture non-sensitive text (OTP/PIN/password/card skipped automatically!)
            val text = firstItem.coerceToText(this)?.toString().orEmpty()
            if (text.isBlank()) return
            val key = "TXT:$text"
            if (key == lastSavedClipKey) return
            lastSavedClipKey = key
            serviceScope.launch(Dispatchers.IO) {
                container.clipboardRepository.saveClip(
                    rawText = text,
                    maxItems = cachedSettings.clipboardMaxItems,
                    autoClearHours = cachedSettings.clipboardAutoClearHours
                )
            }
        }
    }

    private fun handleConfirmClearDictation() {
        showClearConfirm = false
        val ic = currentInputConnection ?: return
        if (latestDictatedSpanLength > 0) {
            ic.deleteSurroundingText(latestDictatedSpanLength, 0)
            latestDictatedSpanLength = 0
        }
    }

    private fun deleteLastWord(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        val trimmed = before.trimEnd()
        val lastSpace = trimmed.lastIndexOfAny(charArrayOf(' ', '\n'))
        val deleteCount = if (lastSpace >= 0) before.length - lastSpace - 1 else before.length
        if (deleteCount > 0) ic.deleteSurroundingText(deleteCount, 0)
    }

    private fun deleteLastLine(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(200, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        val idx = before.lastIndexOf('\n')
        val deleteCount = if (idx >= 0) before.length - idx else before.length
        if (deleteCount > 0) ic.deleteSurroundingText(deleteCount, 0)
    }

    private fun isPasswordInput(info: EditorInfo?): Boolean {
        val inputType = info?.inputType ?: return false
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val cls = inputType and InputType.TYPE_MASK_CLASS
        if (cls == InputType.TYPE_CLASS_TEXT) {
            if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            ) return true
        }
        if (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
            return true
        }
        return false
    }

    private fun resolveEnterAction(info: EditorInfo?): EnterActionType {
        val options = info?.imeOptions ?: return EnterActionType.NEWLINE
        if ((options and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return EnterActionType.NEWLINE
        return when (options and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEND -> EnterActionType.SEND
            EditorInfo.IME_ACTION_SEARCH -> EnterActionType.SEARCH
            EditorInfo.IME_ACTION_DONE -> EnterActionType.DONE
            EditorInfo.IME_ACTION_NEXT -> EnterActionType.NEXT
            else -> EnterActionType.NEWLINE
        }
    }

    private fun playFeedback() {
        if (cachedSettings.vibrationEnabled) vibrateKey()
        if (cachedSettings.soundEnabled) {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateKey() {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    vibrator.vibrate(12L)
                }
            }
        }
    }

    private data class SuggestionInput(
        val word: String,
        val prevWord: String,
        val lang: KeyboardLanguage,
        val dict: List<DictionaryWord>,
        val settings: KothaKeySettings
    )
}
