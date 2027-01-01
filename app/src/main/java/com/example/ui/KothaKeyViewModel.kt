package com.example.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.asr.AudioCaptureController
import com.example.asr.DictationUiState
import com.example.asr.ModelImportResult
import com.example.asr.TinyAsrModelInfo
import com.example.data.EnglishWordMode
import com.example.data.KeyboardHeight
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeyContainer
import com.example.data.KothaKeySettings
import com.example.data.NumberFormatMode
import com.example.data.ThemeMode
import com.example.data.db.DictionaryWord
import com.example.ime.KothaKeyImeService
import com.example.text.BanglaTextProcessor
import com.example.text.ProcessedUtterance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SetupStatus(
    val isImeEnabled: Boolean = false,
    val isImeSelected: Boolean = false,
    val hasMicPermission: Boolean = false
)

class KothaKeyViewModel(application: Application) : AndroidViewModel(application) {
    private val container = KothaKeyContainer.getInstance(application)
    val audioController = AudioCaptureController(application, container.tinyAsrEngine, viewModelScope)

    val settings: StateFlow<KothaKeySettings> = container.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), KothaKeySettings())

    val dictionaryWords: StateFlow<List<DictionaryWord>> = container.dictionaryRepository.allWords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val modelInfo: StateFlow<TinyAsrModelInfo> = container.tinyAsrEngine.modelInfo

    val dictationState: StateFlow<DictationUiState> = audioController.state

    private val _setupStatus = MutableStateFlow(SetupStatus())
    val setupStatus: StateFlow<SetupStatus> = _setupStatus.asStateFlow()

    private val _testInputText = MutableStateFlow("")
    val testInputText: StateFlow<String> = _testInputText.asStateFlow()

    private val _importFeedback = MutableStateFlow<String?>(null)
    val importFeedback: StateFlow<String?> = _importFeedback.asStateFlow()

    private val _showClearConfirm = MutableStateFlow(false)
    val showClearConfirm: StateFlow<Boolean> = _showClearConfirm.asStateFlow()

    init {
        viewModelScope.launch {
            container.dictionaryRepository.seedDefaultsIfEmpty()
        }
        refreshEnvironmentStatus()
    }

    fun refreshEnvironmentStatus() {
        val ctx = getApplication<Application>()
        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val ourComponent = ComponentName(ctx, KothaKeyImeService::class.java).flattenToShortString()
        val ourIdAlt = ComponentName(ctx, KothaKeyImeService::class.java).flattenToString()

        val enabled = imm?.enabledInputMethodList?.any {
            it.id == ourComponent || it.id == ourIdAlt || it.packageName == ctx.packageName
        } == true

        val defaultIme = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        val selected = defaultIme == ourComponent || defaultIme == ourIdAlt ||
            (defaultIme?.startsWith("${ctx.packageName}/") == true)

        val micGranted = ContextCompat.checkSelfPermission(
            ctx,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        _setupStatus.value = SetupStatus(
            isImeEnabled = enabled,
            isImeSelected = selected,
            hasMicPermission = micGranted
        )
        container.tinyAsrEngine.refreshModelInfo()
    }

    fun onTestInputChanged(newText: String) {
        _testInputText.value = newText
    }

    fun clearTestInput() {
        _testInputText.value = ""
        _showClearConfirm.value = false
    }

    fun dismissClearConfirm() {
        _showClearConfirm.value = false
    }

    fun toggleTestDictation() {
        if (dictationState.value.isRecording) {
            audioController.stopDictation()
        } else {
            audioController.startDictation { rawTranscript, _ ->
                applyTestDictation(rawTranscript)
            }
        }
    }

    fun startTestDictationHold() {
        if (!dictationState.value.isRecording) {
            audioController.startDictation { rawTranscript, _ ->
                applyTestDictation(rawTranscript)
            }
        }
    }

    fun stopTestDictationHold() {
        if (dictationState.value.isRecording) {
            audioController.stopDictation()
        }
    }

    private fun applyTestDictation(rawTranscript: String) {
        val currentSettings = settings.value
        val processed = BanglaTextProcessor.processDictation(
            rawTranscript = rawTranscript,
            autoPunctuation = currentSettings.autoPunctuation,
            autoSpaceAfterDictation = currentSettings.autoSpaceAfterDictation,
            numberFormatMode = currentSettings.numberFormatMode,
            englishWordMode = currentSettings.englishWordMode,
            dictionaryWords = dictionaryWords.value
        )
        when (processed) {
            is ProcessedUtterance.CommitText -> {
                _testInputText.update { it + processed.text }
                viewModelScope.launch {
                    container.settingsRepository.setLastDictatedSentence(processed.text.trim())
                    processed.matchedDictionaryWords.forEach { container.dictionaryRepository.recordUsage(it) }
                }
            }

            ProcessedUtterance.DeleteLastWord -> {
                _testInputText.update { current ->
                    val trimmed = current.trimEnd()
                    val idx = trimmed.lastIndexOfAny(charArrayOf(' ', '\n'))
                    if (idx >= 0) trimmed.substring(0, idx + 1) else ""
                }
            }

            ProcessedUtterance.DeleteLastLine -> {
                _testInputText.update { current ->
                    val idx = current.lastIndexOf('\n')
                    if (idx >= 0) current.substring(0, idx) else ""
                }
            }

            ProcessedUtterance.RequestClearConfirmation -> {
                _showClearConfirm.value = true
            }

            ProcessedUtterance.Empty -> Unit
        }
    }

    fun importLocalModel(uri: Uri) {
        viewModelScope.launch {
            _importFeedback.value = "মডেল যাচাই ও কপি হচ্ছে..."
            when (val result = container.tinyAsrEngine.importLocalModel(uri)) {
                is ModelImportResult.Success -> {
                    val mb = String.format("%.2f MiB", result.bytesCopied / (1024.0 * 1024.0))
                    _importFeedback.value = "ইমপোর্ট সম্পন্ন: ${result.fileName} ($mb)"
                }

                is ModelImportResult.Error -> {
                    _importFeedback.value = "${result.messageBn} (${result.detailEn})"
                }
            }
        }
    }

    fun clearImportFeedback() {
        _importFeedback.value = null
    }

    fun unloadModel() {
        viewModelScope.launch {
            container.tinyAsrEngine.unloadModels()
        }
    }

    // Dictionary CRUD
    fun addWord(word: String, shortcut: String, category: String) {
        viewModelScope.launch {
            container.dictionaryRepository.addWord(word, shortcut, category)
        }
    }

    fun updateWord(existing: DictionaryWord, word: String, shortcut: String, category: String) {
        viewModelScope.launch {
            container.dictionaryRepository.updateWord(existing, word, shortcut, category)
        }
    }

    fun deleteWord(id: Int) {
        viewModelScope.launch {
            container.dictionaryRepository.deleteById(id)
        }
    }

    // Settings mutations
    fun setDefaultLanguage(v: KeyboardLanguage) = viewModelScope.launch { container.settingsRepository.setDefaultLanguage(v) }
    fun setThemeMode(v: ThemeMode) = viewModelScope.launch { container.settingsRepository.setThemeMode(v) }
    fun setKeyboardHeight(v: KeyboardHeight) = viewModelScope.launch { container.settingsRepository.setKeyboardHeight(v) }
    fun setVibrationEnabled(v: Boolean) = viewModelScope.launch { container.settingsRepository.setVibrationEnabled(v) }
    fun setSoundEnabled(v: Boolean) = viewModelScope.launch { container.settingsRepository.setSoundEnabled(v) }
    fun setAutoSpace(v: Boolean) = viewModelScope.launch { container.settingsRepository.setAutoSpaceAfterDictation(v) }
    fun setAutoPunctuation(v: Boolean) = viewModelScope.launch { container.settingsRepository.setAutoPunctuation(v) }
    fun setNumberFormat(v: NumberFormatMode) = viewModelScope.launch { container.settingsRepository.setNumberFormatMode(v) }
    fun setEnglishWordMode(v: EnglishWordMode) = viewModelScope.launch { container.settingsRepository.setEnglishWordMode(v) }
    fun setAccessibilityLargeMode(v: Boolean) = viewModelScope.launch { container.settingsRepository.setAccessibilityLargeMode(v) }

    override fun onCleared() {
        audioController.cancelDictation()
        super.onCleared()
    }
}
