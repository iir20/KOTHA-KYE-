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
import com.example.asr.AudioSourcePreference
import com.example.asr.DictationUiState
import com.example.asr.ModelImportResult
import com.example.asr.NoiseMode
import com.example.asr.SensitivityProfile
import com.example.asr.SpeechGate
import com.example.asr.TinyAsrModelInfo
import com.example.asr.VadStrictness
import com.example.data.AccentTheme
import com.example.data.BanglaLayoutMode
import com.example.data.EnglishWordMode
import com.example.data.KeyboardHeight
import com.example.data.KeyboardLanguage
import com.example.data.KothaKeyContainer
import com.example.data.KothaKeySettings
import com.example.data.LocalBackupManager
import com.example.data.NumberFormatMode
import com.example.data.OneHandedMode
import com.example.data.ThemeMode
import com.example.data.db.ClipboardItem
import com.example.data.db.DictionaryWord
import com.example.ime.KothaKeyImeService
import com.example.text.BanglaTextProcessor
import com.example.text.ProcessedUtterance
import com.example.ui.screens.CalibrationStep
import com.example.ui.screens.CalibrationUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    val clipboardItems: StateFlow<List<ClipboardItem>> = container.clipboardRepository.items
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val modelInfo: StateFlow<TinyAsrModelInfo> = container.tinyAsrEngine.modelInfo

    val dictationState: StateFlow<DictationUiState> = audioController.state

    private val _setupStatus = MutableStateFlow(SetupStatus())
    val setupStatus: StateFlow<SetupStatus> = _setupStatus.asStateFlow()

    private val _testInputText = MutableStateFlow("")
    val testInputText: StateFlow<String> = _testInputText.asStateFlow()

    private val _importFeedback = MutableStateFlow<String?>(null)
    val importFeedback: StateFlow<String?> = _importFeedback.asStateFlow()

    private val _backupFeedback = MutableStateFlow<String?>(null)
    val backupFeedback: StateFlow<String?> = _backupFeedback.asStateFlow()

    private val _showClearConfirm = MutableStateFlow(false)
    val showClearConfirm: StateFlow<Boolean> = _showClearConfirm.asStateFlow()

    private val _calibrationUiState = MutableStateFlow(CalibrationUiState())
    val calibrationUiState: StateFlow<CalibrationUiState> = _calibrationUiState.asStateFlow()

    private var lastDictatedText: String = ""
    private var previousTestTextBeforeLastDictation: String? = null

    init {
        viewModelScope.launch {
            container.dictionaryRepository.seedDefaultsIfEmpty()
        }
        refreshEnvironmentStatus()
    }

    fun getLastKeyCommitLatencyUs(): Long = container.lastKeyCommitLatencyUs
    fun getLastSuggestionLatencyMs(): Long = container.lastSuggestionLatencyMs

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
            val s = settings.value
            audioController.startDictation(
                sourcePreference = s.audioSourcePreference,
                vadStrictness = s.vadStrictness,
                sensitivity = s.sensitivityProfile,
                noiseMode = s.noiseMode,
                calibration = s.voiceCalibration
            ) { rawTranscript, _ ->
                applyTestDictation(rawTranscript)
            }
        }
    }

    fun startTestDictationHold() {
        if (!dictationState.value.isRecording && !dictationState.value.isLoadingModel) {
            val s = settings.value
            audioController.startDictation(
                sourcePreference = s.audioSourcePreference,
                vadStrictness = s.vadStrictness,
                sensitivity = s.sensitivityProfile,
                noiseMode = s.noiseMode,
                calibration = s.voiceCalibration
            ) { rawTranscript, _ ->
                applyTestDictation(rawTranscript)
            }
        }
    }

    fun stopTestDictationHold() {
        if (dictationState.value.isRecording) {
            audioController.stopDictation()
        }
    }

    fun buildDiagnosticReport(): String {
        val m = dictationState.value.lastMetrics.copy(
            keyCommitLatencyUs = container.lastKeyCommitLatencyUs,
            suggestionLatencyMs = container.lastSuggestionLatencyMs
        )
        return m.toDiagnosticReport(modelInfo.value, dictationState.value.lastError)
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
                previousTestTextBeforeLastDictation = _testInputText.value
                lastDictatedText = processed.text
                _testInputText.update { it + processed.text }
                viewModelScope.launch(Dispatchers.IO) {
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

            ProcessedUtterance.UndoLastDictation -> {
                previousTestTextBeforeLastDictation?.let { prev ->
                    _testInputText.value = prev
                }
            }

            ProcessedUtterance.RedoLastDictation -> {
                if (lastDictatedText.isNotEmpty()) {
                    previousTestTextBeforeLastDictation = _testInputText.value
                    _testInputText.update { it + lastDictatedText }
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

    fun clearBackupFeedback() {
        _backupFeedback.value = null
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val pinned = container.clipboardRepository.getPinnedClips().map { it.text }
                    val json = LocalBackupManager.encode(
                        settings = settings.value,
                        dictionary = dictionaryWords.value,
                        pinnedClips = pinned
                    )
                    val ctx = getApplication<Application>()
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open output file")
                }
            }
            _backupFeedback.value = if (result.isSuccess) {
                "লোকাল ব্যাকআপ সফলভাবে সংরক্ষণ হয়েছে।"
            } else {
                "ব্যাকআপ ব্যর্থ: ${result.exceptionOrNull()?.message ?: "unknown error"}"
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val ctx = getApplication<Application>()
                    val raw = ctx.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Could not read backup file")
                    val decoded = LocalBackupManager.decode(raw).getOrThrow()
                    container.settingsRepository.applySettings(decoded.settings)
                    decoded.words.forEach { (word, shortcut, category) ->
                        container.dictionaryRepository.addWord(word, shortcut, category)
                    }
                    container.clipboardRepository.restorePinnedClips(decoded.pinnedClips)
                    Triple(decoded.words.size, decoded.pinnedClips.size, true)
                }
            }
            _backupFeedback.value = if (result.isSuccess) {
                val (wordCount, pinCount, _) = result.getOrThrow()
                "রিস্টোর সম্পন্ন: $wordCount টি শব্দ ও $pinCount টি পিন করা ক্লিপ।"
            } else {
                "রিস্টোর ব্যর্থ: ${result.exceptionOrNull()?.message ?: "invalid JSON"}"
            }
        }
    }

    fun clearAllLocalData(onDone: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            container.clipboardRepository.clearAll()
            container.dictionaryRepository.clearAll()
            container.settingsRepository.clearPersonalHistory()
            _testInputText.value = ""
            _backupFeedback.value = "সব লোকাল ক্লিপ, অভিধান ও হিস্ট্রি মুছে ফেলা হয়েছে।"
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    fun unloadModel() {
        viewModelScope.launch {
            container.tinyAsrEngine.unloadModels()
        }
    }

    // Dictionary CRUD
    fun addWord(word: String, shortcut: String, category: String) {
        viewModelScope.launch(Dispatchers.IO) {
            container.dictionaryRepository.addWord(word, shortcut, category)
        }
    }

    fun updateWord(existing: DictionaryWord, word: String, shortcut: String, category: String) {
        viewModelScope.launch(Dispatchers.IO) {
            container.dictionaryRepository.updateWord(existing, word, shortcut, category)
        }
    }

    fun deleteWord(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            container.dictionaryRepository.deleteById(id)
        }
    }

    // Settings mutations
    fun setDefaultLanguage(v: KeyboardLanguage) = viewModelScope.launch { container.settingsRepository.setDefaultLanguage(v) }
    fun setBanglaLayoutMode(v: BanglaLayoutMode) = viewModelScope.launch { container.settingsRepository.setBanglaLayoutMode(v) }
    fun setThemeMode(v: ThemeMode) = viewModelScope.launch { container.settingsRepository.setThemeMode(v) }
    fun setAccentTheme(v: AccentTheme) = viewModelScope.launch { container.settingsRepository.setAccentTheme(v) }
    fun setKeyboardHeight(v: KeyboardHeight) = viewModelScope.launch { container.settingsRepository.setKeyboardHeight(v) }
    fun setOneHandedMode(v: OneHandedMode) = viewModelScope.launch { container.settingsRepository.setOneHandedMode(v) }
    fun setVibrationEnabled(v: Boolean) = viewModelScope.launch { container.settingsRepository.setVibrationEnabled(v) }
    fun setSoundEnabled(v: Boolean) = viewModelScope.launch { container.settingsRepository.setSoundEnabled(v) }
    fun setShowNumberRow(v: Boolean) = viewModelScope.launch { container.settingsRepository.setShowNumberRow(v) }
    fun setKeyPreviewEnabled(v: Boolean) = viewModelScope.launch { container.settingsRepository.setKeyPreviewEnabled(v) }
    fun setShowSuggestions(v: Boolean) = viewModelScope.launch { container.settingsRepository.setShowSuggestions(v) }
    fun setAutoConvertBanglishOnSpace(v: Boolean) = viewModelScope.launch { container.settingsRepository.setAutoConvertBanglishOnSpace(v) }
    fun setAutoCapitalizeEnglish(v: Boolean) = viewModelScope.launch { container.settingsRepository.setAutoCapitalizeEnglish(v) }
    fun setDoubleSpacePeriod(v: Boolean) = viewModelScope.launch { container.settingsRepository.setDoubleSpacePeriod(v) }
    fun setAutoSpace(v: Boolean) = viewModelScope.launch { container.settingsRepository.setAutoSpaceAfterDictation(v) }
    fun setAutoPunctuation(v: Boolean) = viewModelScope.launch { container.settingsRepository.setAutoPunctuation(v) }
    fun setHighContrastMode(v: Boolean) = viewModelScope.launch { container.settingsRepository.setHighContrastMode(v) }
    fun setNumberFormat(v: NumberFormatMode) = viewModelScope.launch { container.settingsRepository.setNumberFormatMode(v) }
    fun setEnglishWordMode(v: EnglishWordMode) = viewModelScope.launch { container.settingsRepository.setEnglishWordMode(v) }
    fun setAudioSourcePreference(v: AudioSourcePreference) = viewModelScope.launch { container.settingsRepository.setAudioSourcePreference(v) }
    fun setVadStrictness(v: VadStrictness) = viewModelScope.launch { container.settingsRepository.setVadStrictness(v) }
    fun setSensitivityProfile(v: SensitivityProfile) = viewModelScope.launch { container.settingsRepository.setSensitivityProfile(v) }
    fun setNoiseMode(v: NoiseMode) = viewModelScope.launch { container.settingsRepository.setNoiseMode(v) }
    fun setShowKeyBorders(v: Boolean) = viewModelScope.launch { container.settingsRepository.setShowKeyBorders(v) }
    fun setElderVoiceMode(v: Boolean) = viewModelScope.launch { container.settingsRepository.setElderVoiceMode(v) }
    fun setLongDictationMode(v: Boolean) = viewModelScope.launch { container.settingsRepository.setLongDictationMode(v) }
    fun setAccessibilityLargeMode(v: Boolean) = viewModelScope.launch { container.settingsRepository.setAccessibilityLargeMode(v) }
    fun setClipboardEnabled(v: Boolean) = viewModelScope.launch { container.settingsRepository.setClipboardEnabled(v) }
    fun setClipboardMaxItems(v: Int) = viewModelScope.launch { container.settingsRepository.setClipboardMaxItems(v) }
    fun setClipboardAutoClearHours(v: Int) = viewModelScope.launch { container.settingsRepository.setClipboardAutoClearHours(v) }

    fun startNoiseCalibrationStep() {
        if (!audioController.hasMicPermission()) {
            _calibrationUiState.value = CalibrationUiState(
                step = CalibrationStep.ERROR,
                messageBn = "আগে মাইক্রোফোন অনুমতি দিন।"
            )
            return
        }
        _calibrationUiState.value = CalibrationUiState(
            step = CalibrationStep.MEASURING_SILENCE,
            messageBn = "২ সেকেন্ড চুপ থাকুন — ঘরের নয়েজ মাপা হচ্ছে…"
        )
        audioController.sampleCalibrationRms(
            durationMs = 2000L,
            sourcePreference = settings.value.audioSourcePreference
        ) { meanRms, _ ->
            if (meanRms <= 0f) {
                _calibrationUiState.value = CalibrationUiState(
                    step = CalibrationStep.ERROR,
                    messageBn = "মাইক্রোফোন থেকে সিগন্যাল পাওয়া যায়নি।"
                )
            } else {
                _calibrationUiState.value = CalibrationUiState(
                    step = CalibrationStep.READY_FOR_SPEECH,
                    measuredNoiseRms = meanRms,
                    messageBn = String.format(
                        "ধাপ ১ সম্পন্ন (ফ্লোর %.1f dBFS)। এবার '২. কথা বলুন' চেপে স্বাভাবিক স্বরে বলুন: “আমি বাংলায় কথা বলছি”",
                        SpeechGate.rmsToDbfs(meanRms)
                    )
                )
            }
        }
    }

    fun startSpeechCalibrationStep() {
        if (!audioController.hasMicPermission()) {
            _calibrationUiState.value = CalibrationUiState(
                step = CalibrationStep.ERROR,
                messageBn = "আগে মাইক্রোফোন অনুমতি দিন।"
            )
            return
        }
        val noiseFloor = _calibrationUiState.value.measuredNoiseRms
            ?: settings.value.voiceCalibration.noiseFloorRms
        _calibrationUiState.value = CalibrationUiState(
            step = CalibrationStep.MEASURING_SPEECH,
            measuredNoiseRms = noiseFloor,
            messageBn = "স্বাভাবিক দূরত্বে (২৫–৪৫ সেমি) বলুন: “আমি বাংলায় কথা বলছি”"
        )
        audioController.sampleCalibrationRms(
            durationMs = 2600L,
            sourcePreference = settings.value.audioSourcePreference
        ) { meanRms, peakRms ->
            val speechSample = maxOf(meanRms, peakRms * 0.6f)
            if (speechSample <= noiseFloor * 1.4f) {
                _calibrationUiState.value = CalibrationUiState(
                    step = CalibrationStep.ERROR,
                    measuredNoiseRms = noiseFloor,
                    messageBn = "কণ্ঠ যথেষ্ট স্পষ্ট শোনা যায়নি — আরেকটু কাছে বা স্পষ্ট করে বলুন।"
                )
            } else {
                val cal = SpeechGate.buildCalibration(noiseFloorRms = noiseFloor, normalSpeechRms = speechSample)
                viewModelScope.launch {
                    container.settingsRepository.setVoiceCalibration(cal)
                }
                _calibrationUiState.value = CalibrationUiState(
                    step = CalibrationStep.DONE,
                    measuredNoiseRms = cal.noiseFloorRms,
                    messageBn = String.format(
                        "সম্পন্ন! SNR %.1f dB · প্রস্তাবিত গেন %.1fx সংরক্ষিত হয়েছে।",
                        cal.calibratedSnrDb,
                        cal.recommendedGain
                    )
                )
            }
        }
    }

    fun resetVoiceCalibration() {
        viewModelScope.launch {
            container.settingsRepository.resetVoiceCalibration()
        }
        _calibrationUiState.value = CalibrationUiState(
            step = CalibrationStep.IDLE,
            measuredNoiseRms = null,
            messageBn = "ক্যালিব্রেশন রিসেট হয়েছে।"
        )
    }

    override fun onCleared() {
        audioController.cancelDictation()
        super.onCleared()
    }
}
