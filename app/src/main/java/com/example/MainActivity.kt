package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ThemeMode
import com.example.ui.KothaKeyViewModel
import com.example.ui.screens.DictationTestScreen
import com.example.ui.screens.DictionaryScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.theme.KothaKeyTheme

private enum class AppTab(
    val labelBn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    SETUP("সেটআপ", Icons.Filled.Home, Icons.Outlined.Home, "nav_setup"),
    TEST("পরীক্ষা", Icons.Filled.Mic, Icons.Outlined.Mic, "nav_test"),
    DICTIONARY("অভিধান", Icons.Filled.Book, Icons.Outlined.Book, "nav_dictionary"),
    SETTINGS("সেটিংস", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: KothaKeyViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            KothaKeyTheme(
                darkTheme = darkTheme,
                accentTheme = settings.accentTheme,
                highContrast = settings.highContrastMode
            ) {
                KothaKeyApp(viewModel = vm)
            }
        }
    }
}

@Composable
private fun KothaKeyApp(viewModel: KothaKeyViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val setupStatus by viewModel.setupStatus.collectAsStateWithLifecycle()
    val modelInfo by viewModel.modelInfo.collectAsStateWithLifecycle()
    val dictationState by viewModel.dictationState.collectAsStateWithLifecycle()
    val dictionaryWords by viewModel.dictionaryWords.collectAsStateWithLifecycle()
    val testInputText by viewModel.testInputText.collectAsStateWithLifecycle()
    val importFeedback by viewModel.importFeedback.collectAsStateWithLifecycle()
    val backupFeedback by viewModel.backupFeedback.collectAsStateWithLifecycle()
    val showClearConfirm by viewModel.showClearConfirm.collectAsStateWithLifecycle()
    val calibrationUiState by viewModel.calibrationUiState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.SETUP) }
    var showPrivacyScreen by rememberSaveable { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshEnvironmentStatus()
    }

    val modelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importLocalModel(uri)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshEnvironmentStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openImeSettings = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
        Unit
    }
    val openImePicker = {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
        Unit
    }
    val requestMic = {
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    val launchModelPicker = {
        modelImportLauncher.launch(arrayOf("application/octet-stream", "application/gzip", "*/*"))
    }
    val copyDiagnostics = {
        val report = viewModel.buildDiagnosticReport()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("KothaKey Diagnostics", report))
        Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail && !showPrivacyScreen) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelBn
                                    )
                                },
                                label = { Text(tab.labelBn) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && !showPrivacyScreen) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelBn
                                    )
                                },
                                label = { Text(tab.labelBn) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (showPrivacyScreen) {
                        PrivacyScreen(
                            modelInfo = modelInfo,
                            onClearAllLocalData = { viewModel.clearAllLocalData() },
                            onBack = { showPrivacyScreen = false }
                        )
                    } else {
                        when (currentTab) {
                            AppTab.SETUP -> SetupScreen(
                                setupStatus = setupStatus,
                                modelInfo = modelInfo,
                                settings = settings,
                                importFeedback = importFeedback,
                                onOpenImeSettings = openImeSettings,
                                onOpenImePicker = openImePicker,
                                onRequestMicPermission = requestMic,
                                onImportModelFile = launchModelPicker,
                                onGoToTestDictation = { currentTab = AppTab.TEST },
                                onGoToPrivacy = { showPrivacyScreen = true }
                            )

                            AppTab.TEST -> DictationTestScreen(
                                testInputText = testInputText,
                                dictationState = dictationState,
                                modelInfo = modelInfo,
                                showClearConfirm = showClearConfirm,
                                accessibilityLargeMode = settings.accessibilityLargeMode,
                                keyCommitLatencyUs = viewModel.getLastKeyCommitLatencyUs(),
                                suggestionLatencyMs = viewModel.getLastSuggestionLatencyMs(),
                                onTextChange = viewModel::onTestInputChanged,
                                onClearText = viewModel::clearTestInput,
                                onDismissClearConfirm = viewModel::dismissClearConfirm,
                                onMicTap = viewModel::toggleTestDictation,
                                onMicHoldStart = viewModel::startTestDictationHold,
                                onMicHoldEnd = viewModel::stopTestDictationHold,
                                onDismissError = viewModel.audioController::clearError,
                                onRequestMicPermission = requestMic,
                                onCopyDiagnostics = copyDiagnostics
                            )

                            AppTab.DICTIONARY -> DictionaryScreen(
                                words = dictionaryWords,
                                onAddWord = viewModel::addWord,
                                onUpdateWord = viewModel::updateWord,
                                onDeleteWord = viewModel::deleteWord
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                modelInfo = modelInfo,
                                backupFeedback = backupFeedback,
                                onLanguageChange = viewModel::setDefaultLanguage,
                                onBanglaLayoutChange = viewModel::setBanglaLayoutMode,
                                onThemeChange = viewModel::setThemeMode,
                                onAccentChange = viewModel::setAccentTheme,
                                onHighContrastChange = viewModel::setHighContrastMode,
                                onHeightChange = viewModel::setKeyboardHeight,
                                onOneHandedChange = viewModel::setOneHandedMode,
                                onShowNumberRowChange = viewModel::setShowNumberRow,
                                onKeyPreviewChange = viewModel::setKeyPreviewEnabled,
                                onShowSuggestionsChange = viewModel::setShowSuggestions,
                                onAutoConvertBanglishChange = viewModel::setAutoConvertBanglishOnSpace,
                                onAutoCapEnglishChange = viewModel::setAutoCapitalizeEnglish,
                                onDoubleSpacePeriodChange = viewModel::setDoubleSpacePeriod,
                                onVibrationChange = viewModel::setVibrationEnabled,
                                onSoundChange = viewModel::setSoundEnabled,
                                onAutoSpaceChange = viewModel::setAutoSpace,
                                onAutoPunctuationChange = viewModel::setAutoPunctuation,
                                onNumberFormatChange = viewModel::setNumberFormat,
                                onEnglishWordModeChange = viewModel::setEnglishWordMode,
                                onAudioSourceChange = viewModel::setAudioSourcePreference,
                                onVadStrictnessChange = viewModel::setVadStrictness,
                                onSensitivityProfileChange = viewModel::setSensitivityProfile,
                                onNoiseModeChange = viewModel::setNoiseMode,
                                onShowKeyBordersChange = viewModel::setShowKeyBorders,
                                onElderVoiceModeChange = viewModel::setElderVoiceMode,
                                onLongDictationModeChange = viewModel::setLongDictationMode,
                                calibrationUiState = calibrationUiState,
                                onStartNoiseCalibration = viewModel::startNoiseCalibrationStep,
                                onStartSpeechCalibration = viewModel::startSpeechCalibrationStep,
                                onResetCalibration = viewModel::resetVoiceCalibration,
                                onAccessibilityModeChange = viewModel::setAccessibilityLargeMode,
                                onClipboardEnabledChange = viewModel::setClipboardEnabled,
                                onClipboardMaxItemsChange = viewModel::setClipboardMaxItems,
                                onClipboardAutoClearChange = viewModel::setClipboardAutoClearHours,
                                onExportBackup = { exportBackupLauncher.launch("kothakey-backup.json") },
                                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                                onImportModel = launchModelPicker,
                                onUnloadModel = viewModel::unloadModel,
                                onOpenPrivacy = { showPrivacyScreen = true }
                            )
                        }
                    }
                }
            }
        }
    }
}
