package com.cal.solve.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cal.solve.ui.components.AiModelPackSheet
import com.cal.solve.ui.components.CanvasScreen
import com.cal.solve.ui.components.ConverterSheet
import com.cal.solve.ui.components.HistorySidebar
import com.cal.solve.ui.components.KeypadCalculatorContent
import com.cal.solve.ui.components.ModeSwitcherSheet
import com.cal.solve.ui.components.ProblemConfirmationSheet
import com.cal.solve.ui.components.ScannerScreen
import com.cal.solve.ui.components.TopActionBar
import com.cal.solve.ui.components.VoiceCaptureSheet
import com.cal.solve.ui.state.CalSolveViewModel
import com.cal.solve.ui.state.CanvasPaper
import com.cal.solve.ui.state.KeypadMode
import com.cal.solve.ui.theme.LocalCalSolvePalette
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@Composable
fun CalSolveApp(
    vm: CalSolveViewModel = viewModel(),
) {
    val palette = LocalCalSolvePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val state by vm.uiState.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val history by vm.historyEntries.collectAsStateWithLifecycle()
    val modelState by vm.modelState.collectAsStateWithLifecycle()
    val engineLoaded by vm.engineLoaded.collectAsStateWithLifecycle()
    val voiceRecording by vm.voiceRecording.collectAsStateWithLifecycle()
    val voiceAmplitude by vm.voiceAmplitude.collectAsStateWithLifecycle()
    val voiceElapsedSeconds by vm.voiceElapsedSeconds.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var brushPickerVisible by remember { mutableStateOf(false) }
    var canvasClearCounter by remember { mutableIntStateOf(0) }
    var canvasExportProvider by remember { mutableStateOf<(() -> Bitmap?)?>(null) }

    val openHistory: () -> Unit = { scope.launch { drawerState.open() } }
    val closeHistory: () -> Unit = { scope.launch { drawerState.close() } }

    val handleShare: () -> Unit = {
        if (state.keypadMode == KeypadMode.CANVAS) {
            shareCanvasBitmap(context, canvasExportProvider?.invoke())
        } else {
            shareText(context, vm.currentShareText())
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        // Sliding gesture to OPEN the sidebar is completely disabled so scrolling/drawing never triggers it.
        // Only tapping the top-left menu button opens the drawer (swipe/scrim can still close once open).
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            HistorySidebar(
                entries = history,
                onSelectEntry = vm::openHistoryEntry,
                onDeleteEntry = vm::deleteHistoryEntry,
                onClearAll = vm::clearAllHistory,
                onClose = closeHistory,
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            AnimatedContent(
                targetState = state.keypadMode == KeypadMode.CANVAS,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "workspaceMode",
            ) { isCanvas ->
                if (isCanvas) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CanvasScreen(
                            activeTool = state.activeInkTool,
                            activeColor = state.activeInkColor,
                            strokeSize = state.activeStrokeSize,
                            paper = state.canvasPaper,
                            brushPickerVisible = brushPickerVisible,
                            clearSignal = canvasClearCounter,
                            onSelectTool = vm::selectInkTool,
                            onSelectColor = vm::selectInkColor,
                            onSelectSize = vm::selectStrokeSize,
                            onDismissBrushPicker = { brushPickerVisible = false },
                            onRegisterExportBitmap = { canvasExportProvider = it },
                            onSolveInk = { bmp ->
                                brushPickerVisible = false
                                vm.onCanvasSolveRequested(bmp)
                            },
                        )

                        // Floating top chrome over the completely blank full-display canvas
                        TopActionBar(
                            mode = state.keypadMode,
                            preferences = prefs,
                            canvasPaper = state.canvasPaper,
                            onOpenHistory = openHistory,
                            onShare = handleShare,
                            onToggleBrushPicker = { brushPickerVisible = !brushPickerVisible },
                            onToggleStepByStep = vm::toggleStepByStep,
                            onOpenConverter = { vm.setConverterOpen(true) },
                            onToggleAngleMode = vm::toggleAngleMode,
                            onToggleExactFractions = vm::toggleExactFractions,
                            onOpenCameraScan = {
                                brushPickerVisible = false
                                vm.openScanner(pickOnly = false)
                            },
                            onOpenPhotoPicker = {
                                brushPickerVisible = false
                                vm.openScanner(pickOnly = true)
                            },
                            onOpenVoiceInput = {
                                brushPickerVisible = false
                                vm.openVoiceSheet()
                            },
                            onOpenAiPack = {
                                brushPickerVisible = false
                                vm.setAiPackSheetOpen(true)
                            },
                            onCycleCanvasPaper = {
                                val next = CanvasPaper.entries[(state.canvasPaper.ordinal + 1) % CanvasPaper.entries.size]
                                vm.selectCanvasPaper(next)
                            },
                            onClearCanvas = { canvasClearCounter++ },
                            onSwitchMode = {
                                brushPickerVisible = false
                                vm.selectKeypadMode(it)
                            },
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        TopActionBar(
                            mode = state.keypadMode,
                            preferences = prefs,
                            canvasPaper = state.canvasPaper,
                            onOpenHistory = openHistory,
                            onShare = handleShare,
                            onToggleBrushPicker = null,
                            onToggleStepByStep = vm::toggleStepByStep,
                            onOpenConverter = { vm.setConverterOpen(true) },
                            onToggleAngleMode = vm::toggleAngleMode,
                            onToggleExactFractions = vm::toggleExactFractions,
                            onOpenCameraScan = { vm.openScanner(pickOnly = false) },
                            onOpenPhotoPicker = { vm.openScanner(pickOnly = true) },
                            onOpenVoiceInput = vm::openVoiceSheet,
                            onOpenAiPack = { vm.setAiPackSheetOpen(true) },
                            onSwitchMode = vm::selectKeypadMode,
                        )

                        KeypadCalculatorContent(
                            state = state,
                            preferences = prefs,
                            onToken = vm::appendToken,
                            onBackspace = vm::backspace,
                            onClear = vm::clearExpression,
                            onToggleSign = vm::toggleSign,
                            onEvaluate = vm::evaluate,
                            onOpenModeSwitcher = { vm.setModeSwitcherOpen(true) },
                            onToggleStepByStep = vm::toggleStepByStep,
                            onToggleAngleMode = vm::toggleAngleMode,
                            onToggleSecondFn = vm::toggleSecondFn,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (state.scannerOpen) {
                ScannerScreen(
                    startWithPicker = state.scannerStartWithPicker,
                    onCroppedImageReady = vm::onCroppedImageReady,
                    onDismiss = vm::closeScanner,
                )
            }
        }
    }

    if (state.modeSwitcherOpen) {
        ModeSwitcherSheet(
            currentMode = state.keypadMode,
            onSelect = {
                brushPickerVisible = false
                vm.selectKeypadMode(it)
            },
            onDismiss = { vm.setModeSwitcherOpen(false) },
        )
    }

    if (state.converterOpen) {
        ConverterSheet(
            state = state,
            showSteps = prefs.stepByStepEnabled,
            onSelectCategory = vm::selectConverterCategory,
            onInputChange = vm::setConverterInput,
            onSelectUnits = vm::setConverterUnits,
            onSwap = vm::swapConverterUnits,
            onRefreshRates = vm::refreshCurrencyRates,
            onDismiss = { vm.setConverterOpen(false) },
        )
    }

    if (state.aiPackSheetOpen) {
        AiModelPackSheet(
            modelState = modelState,
            engineLoaded = engineLoaded,
            partialBytes = vm.partialModelBytes(),
            onStartOrResume = vm::startModelDownload,
            onPause = vm::pauseModelDownload,
            onUnloadMemory = vm::unloadAiMemory,
            onDeletePack = vm::deleteModelPack,
            onDismiss = { vm.setAiPackSheetOpen(false) },
        )
    }

    if (state.voiceSheetOpen) {
        VoiceCaptureSheet(
            modelState = modelState,
            isRecording = voiceRecording,
            isParsing = state.isAiParsing,
            amplitude = voiceAmplitude,
            elapsedSeconds = voiceElapsedSeconds,
            errorMessage = state.voiceError,
            onStartRecording = vm::startVoiceRecording,
            onStopAndParse = vm::stopVoiceAndParse,
            onCancelAndWipe = vm::cancelVoiceAndWipe,
            onOpenAiPack = {
                vm.cancelVoiceAndWipe()
                vm.setAiPackSheetOpen(true)
            },
        )
    }

    state.pendingCapture?.let { pending ->
        ProblemConfirmationSheet(
            pending = pending,
            modelState = modelState,
            isAiParsing = state.isAiParsing,
            errorText = state.confirmationError,
            onAutoReadWithAi = vm::autoReadPendingCaptureWithAi,
            onOpenAiPack = {
                vm.setAiPackSheetOpen(true)
            },
            onConfirmSolve = vm::confirmAndSolvePending,
            onDismiss = vm::dismissPendingCapture,
        )
    }
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share calculation"))
}

private fun shareCanvasBitmap(context: Context, bitmap: Bitmap?) {
    if (bitmap == null) {
        shareText(context, "CalSolve Canvas")
        return
    }
    val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
    val outFile = File(dir, "calsolve_canvas.png")
    FileOutputStream(outFile).use { stream ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Canvas"))
}
