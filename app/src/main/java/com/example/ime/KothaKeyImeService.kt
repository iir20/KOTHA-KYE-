package com.example.ime

import android.content.Context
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
import com.example.asr.AudioCaptureController
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeyContainer
import com.example.data.KothaKeySettings
import com.example.data.ThemeMode
import com.example.data.db.DictionaryWord
import com.example.text.BanglaTextProcessor
import com.example.text.ProcessedUtterance
import com.example.ui.theme.KothaKeyTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Real Android InputMethodService for KothaKey.
 * Works across WhatsApp, Messenger, Facebook, browsers, and standard Android EditText fields.
 */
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

    private var activeLanguage by mutableStateOf(KeyboardLanguage.BANGLA)
    private var isShifted by mutableStateOf(false)
    private var isSymbolsMode by mutableStateOf(false)
    private var isPasswordField by mutableStateOf(false)
    private var enterActionType by mutableStateOf(EnterActionType.NEWLINE)
    private var currentWord by mutableStateOf("")
    private var showClearConfirm by mutableStateOf(false)
    private var latestDictatedSpanLength = 0
    private var cachedSettings by mutableStateOf(KothaKeySettings())
    private var cachedDictionary by mutableStateOf<List<DictionaryWord>>(emptyList())

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        container = KothaKeyContainer.getInstance(applicationContext)
        audioController = AudioCaptureController(applicationContext, container.tinyAsrEngine, serviceScope)

        serviceScope.launch {
            container.dictionaryRepository.seedDefaultsIfEmpty()
        }
        serviceScope.launch {
            container.settingsRepository.settingsFlow.collectLatest { settings ->
                cachedSettings = settings
            }
        }
        serviceScope.launch {
            container.dictionaryRepository.allWords.collectLatest { words ->
                cachedDictionary = words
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
                val suggestions = if (isPasswordField) {
                    emptyList()
                } else {
                    BanglaTextProcessor.getSuggestions(
                        currentWord = currentWord,
                        isBanglishMode = activeLanguage == KeyboardLanguage.BANGLISH,
                        dictionaryWords = cachedDictionary,
                        lastDictatedSentence = cachedSettings.lastDictatedSentence
                    )
                }

                KothaKeyTheme(darkTheme = darkTheme) {
                    KothaKeyKeyboardView(
                        settings = cachedSettings,
                        language = activeLanguage,
                        isShifted = isShifted,
                        isSymbolsMode = isSymbolsMode,
                        isPasswordField = isPasswordField,
                        enterActionType = enterActionType,
                        suggestions = suggestions,
                        dictationState = dictationState,
                        showClearConfirm = showClearConfirm,
                        onKeyPress = { ch -> handleCharacterInput(ch) },
                        onBackspace = { handleBackspace() },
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
                            isShifted = false
                            activeLanguage = activeLanguage.next()
                            currentWord = ""
                        },
                        onSuggestionClick = { suggestion -> handleSuggestionInsert(suggestion) },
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
            isSymbolsMode = false
            isShifted = false
        }
        isPasswordField = isPasswordInput(info)
        enterActionType = resolveEnterAction(info)
        currentWord = ""
        showClearConfirm = false
        latestDictatedSpanLength = 0
        audioController.clearError()
        container.tinyAsrEngine.refreshModelInfo()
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
        audioController.cancelDictation()
        serviceScope.launch { container.tinyAsrEngine.unloadModels() }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleCharacterInput(text: String) {
        playFeedback()
        val ic = currentInputConnection ?: return
        ic.commitText(text, 1)
        latestDictatedSpanLength = 0
        if (text == " " || text == "\n" || text == "।" || text == "," || text == "." || text == "?" || text == "!") {
            currentWord = ""
        } else {
            currentWord += text
        }
        if (isShifted && !isSymbolsMode && activeLanguage != KeyboardLanguage.BANGLA) {
            isShifted = false
        }
    }

    private fun handleSuggestionInsert(suggestion: String) {
        playFeedback()
        val ic = currentInputConnection ?: return
        if (currentWord.isNotEmpty()) {
            ic.deleteSurroundingText(currentWord.length, 0)
        }
        ic.commitText("$suggestion ", 1)
        currentWord = ""
        serviceScope.launch {
            container.dictionaryRepository.recordUsage(suggestion)
        }
    }

    private fun handleBackspace() {
        playFeedback()
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        if (currentWord.isNotEmpty()) {
            currentWord = currentWord.dropLast(1)
        }
        if (latestDictatedSpanLength > 0) latestDictatedSpanLength--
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
        currentWord = ""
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
            applyProcessedDictation(rawTranscript)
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
                currentWord = ""
                serviceScope.launch {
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
                    vibrator.vibrate(VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    vibrator.vibrate(14L)
                }
            }
        }
    }
}
