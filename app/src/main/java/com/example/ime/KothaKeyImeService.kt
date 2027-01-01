package com.example.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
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
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeyContainer
import com.example.data.KothaKeySettings
import com.example.data.OneHandedMode
import com.example.data.ThemeMode
import com.example.data.db.ClipboardItem
import com.example.data.db.DictionaryWord
import com.example.text.BanglaTextProcessor
import com.example.text.ProcessedUtterance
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
 * Performance & reliability design:
 * - InputConnection.commitText() runs synchronously FIRST before any async/DB work.
 * - Suggestions are debounced (35ms) and computed off-main-thread on Dispatchers.Default.
 * - Real local ClipboardManager listener + onStartInputView snapshot (password-safe).
 * - Shares the exact same AudioCaptureController pipeline as DictationTestScreen.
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
    private var isShifted by mutableStateOf(false)
    private var isSymbolsMode by mutableStateOf(false)
    private var isPasswordField by mutableStateOf(false)
    private var enterActionType by mutableStateOf(EnterActionType.NEWLINE)
    private var activePanel by mutableStateOf(KeyboardPanel.KEYS)
    private var showClearConfirm by mutableStateOf(false)
    private var latestDictatedSpanLength = 0
    private var lastSpaceTapMs = 0L
    private var lastSavedClipText: String? = null

    private var cachedSettings by mutableStateOf(KothaKeySettings())
    private var cachedDictionary by mutableStateOf<List<DictionaryWord>>(emptyList())
    private var cachedClipboardItems by mutableStateOf<List<ClipboardItem>>(emptyList())
    private var suggestions by mutableStateOf<List<String>>(emptyList())

    private val currentWordFlow = MutableStateFlow("")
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

        // Debounced off-main-thread suggestion pipeline (cancels stale jobs automatically)
        serviceScope.launch {
            combine(
                currentWordFlow.debounce(35L),
                languageFlow,
                dictionaryFlow,
                settingsFlow
            ) { word, lang, dict, settings ->
                Quad(word, lang, dict, settings)
            }
                .map { (word, lang, dict, settings) ->
                    if (isPasswordField || !settings.showSuggestions) {
                        emptyList()
                    } else {
                        val t0 = System.nanoTime()
                        val list = BanglaTextProcessor.getSuggestions(
                            currentWord = word,
                            isBanglishMode = lang == KeyboardLanguage.BANGLISH,
                            dictionaryWords = dict,
                            lastDictatedSentence = settings.lastDictatedSentence
                        )
                        container.lastSuggestionLatencyMs = (System.nanoTime() - t0) / 1_000_000L
                        list
                    }
                }
                .flowOn(Dispatchers.Default)
                .collectLatest { computed ->
                    suggestions = computed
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
                        suggestions = suggestions,
                        clipboardItems = cachedClipboardItems,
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
                        onLanguageCycle = {
                            playFeedback()
                            isSymbolsMode = false
                            activePanel = KeyboardPanel.KEYS
                            activeLanguage = activeLanguage.next()
                            languageFlow.value = activeLanguage
                            updateWordBuffer("")
                            updateAutoCapitalize()
                        },
                        onSuggestionClick = { suggestion -> handleSuggestionInsert(suggestion) },
                        onToggleSuggestions = {
                            playFeedback()
                            serviceScope.launch {
                                container.settingsRepository.setShowSuggestions(!cachedSettings.showSuggestions)
                            }
                        },
                        onPanelChange = { panel ->
                            playFeedback()
                            if (panel == KeyboardPanel.CLIPBOARD) {
                                captureCurrentClipboardIfAllowed()
                            }
                            activePanel = panel
                        },
                        onPasteClip = { text ->
                            playFeedback()
                            val ic = currentInputConnection ?: return@KothaKeyKeyboardView
                            ic.commitText(text, 1)
                            activePanel = KeyboardPanel.KEYS
                        },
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
                            serviceScope.launch(Dispatchers.IO) {
                                container.settingsRepository.recordRecentEmoji(emoji)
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
                            } else {
                                OneHandedMode.LEFT
                            }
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

        if (!restarting) {
            activeLanguage = cachedSettings.defaultLanguage
            languageFlow.value = activeLanguage
            isSymbolsMode = false
            activePanel = KeyboardPanel.KEYS
        }
        isPasswordField = isPasswordInput(info)
        enterActionType = resolveEnterAction(info)
        updateWordBuffer("")
        showClearConfirm = false
        latestDictatedSpanLength = 0
        audioController.clearError()
        container.tinyAsrEngine.refreshModelInfo()
        updateAutoCapitalize()
        captureCurrentClipboardIfAllowed()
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

        // Double-space -> sentence period (. or ।) when enabled
        if (text == " " && cachedSettings.doubleSpacePeriod) {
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
        } else {
            lastSpaceTapMs = 0L
        }

        // 1. Commit text IMMEDIATELY before any secondary state/haptic work
        ic.commitText(text, 1)
        container.lastKeyCommitLatencyUs = (System.nanoTime() - t0) / 1_000L
        latestDictatedSpanLength = 0

        // 2. Non-blocking feedback & lightweight word buffer update
        playFeedback()
        val isBoundary = text == " " || text == "\n" || text == "।" || text == "," ||
            text == "." || text == "?" || text == "!"
        if (isBoundary) {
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
            if (activeLanguage != KeyboardLanguage.BANGLA && !isShifted) return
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

    private fun handleSuggestionInsert(suggestion: String) {
        playFeedback()
        val ic = currentInputConnection ?: return
        val cur = currentWordFlow.value
        if (cur.isNotEmpty()) {
            ic.deleteSurroundingText(cur.length, 0)
        }
        ic.commitText("$suggestion ", 1)
        updateWordBuffer("")
        serviceScope.launch(Dispatchers.IO) {
            container.dictionaryRepository.recordUsage(suggestion)
        }
    }

    private fun handleBackspace() {
        val t0 = System.nanoTime()
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        container.lastKeyCommitLatencyUs = (System.nanoTime() - t0) / 1_000L
        playFeedback()
        val cur = currentWordFlow.value
        if (cur.isNotEmpty()) updateWordBuffer(cur.dropLast(1))
        if (latestDictatedSpanLength > 0) latestDictatedSpanLength--
    }

    private fun handleDeleteWordGesture() {
        playFeedback()
        val ic = currentInputConnection ?: return
        deleteLastWord(ic)
        updateWordBuffer("")
    }

    private fun handleCursorMove(direction: Int) {
        val ic = currentInputConnection ?: return
        val keyCode = if (direction < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun handleEnter() {
        playFeedback()
        val ic = currentInputConnection ?: return
        when (enterActionType) {
            EnterActionType.SEND -> ic.performEditorAction(EditorInfo.IME_ACTION_SEND)
            EnterActionType.SEARCH -> ic.performEditorAction(EditorInfo.IME_ACTION_SEARCH)
            EnterActionType.DONE -> ic.performEditorAction(EditorInfo.IME_ACTION_DONE)
            EnterActionType.NEXT -> ic.performEditorAction(EditorInfo.IME_ACTION_NEXT)
            EnterActionType.NEWLINE -> ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        }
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
        if (audioController.state.value.isRecording) {
            stopDictationIfRunning()
        } else {
            startDictationIfAllowed()
        }
    }

    private fun startDictationIfAllowed() {
        if (isPasswordField) {
            audioController.setPasswordDisabledError()
            return
        }
        audioController.startDictation { rawTranscript, _ ->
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
            ProcessedUtterance.RequestClearConfirmation -> {
                if (latestDictatedSpanLength > 0) {
                    showClearConfirm = true
                }
            }

            ProcessedUtterance.Empty -> Unit
        }
    }

    private fun captureCurrentClipboardIfAllowed() {
        if (isPasswordField || !cachedSettings.clipboardEnabled) return
        val cm = systemClipboard ?: return
        runCatching {
            val clip = cm.primaryClip ?: return
            if (clip.itemCount <= 0) return
            val text = clip.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            if (text.isBlank() || text == lastSavedClipText) return
            lastSavedClipText = text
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
        if (cachedSettings.vibrationEnabled) {
            vibrateKey()
        }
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

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
