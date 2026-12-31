package com.cal.solve.ui.state

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cal.solve.ai.LiteRtLmProblemParser
import com.cal.solve.ai.ModelPackDownloader
import com.cal.solve.ai.RamOnlyVoiceRecorder
import com.cal.solve.contracts.AngleMode
import com.cal.solve.contracts.CalculatorMode
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ModelDownloadState
import com.cal.solve.contracts.NotebookEntry
import com.cal.solve.contracts.ProblemIR
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.contracts.TogglePreferences
import com.cal.solve.data.AiBackendMode
import com.cal.solve.data.CalSolveDatabase
import com.cal.solve.data.PreferencesStore
import com.cal.solve.data.RoomCurrencyRateCache
import com.cal.solve.data.RoomNotebookRepository
import com.cal.solve.math.engine.CalSolveEngine
import com.cal.solve.math.model.SolveResult
import com.cal.solve.math.model.freeVariables
import com.cal.solve.math.parser.MathParser
import com.cal.solve.media.PrivateImageStore
import com.cal.solve.ui.components.PendingProblemCapture
import com.cal.solve.units.ConversionResult
import com.cal.solve.units.CurrencyRepository
import com.cal.solve.units.UnitCategory
import com.cal.solve.units.UnitConverter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * The exact 3 modes inside the custom math switcher button.
 */
enum class KeypadMode(val label: String) {
    CLASSIC("Classic"),
    SCIENTIFIC("Scientific"),
    CANVAS("Canvas"),
}

/**
 * Pencil / stylus brush variations selectable from the top-right tool picker on Canvas.
 * Both finger and stylus draw natively with every variation.
 */
enum class InkTool(val label: String, val defaultSize: Float) {
    PEN("Smooth Pen", 6f),
    PENCIL("Fine Pencil", 3.5f),
    MARKER("Bold Marker", 13f),
    HIGHLIGHTER("Highlighter", 26f),
    DASHED("Dashed Guide", 4.5f),
    ERASER("Eraser", 24f),
}

enum class CanvasPaper(val label: String) {
    BLANK("Blank"),
    DOT("Dots"),
    GRID("Grid"),
}

enum class CanvasEntryStatus {
    PARSING,
    SOLVED,
    ERROR,
}

/**
 * Inline solution rendered directly on the Canvas sheet (for both handwritten ink and voice input)
 * without opening a confirmation modal or switching back to Classic keypad mode.
 */
data class CanvasSolutionEntry(
    val id: String = UUID.randomUUID().toString(),
    val source: InputSource,
    val status: CanvasEntryStatus,
    val anchorLeftPx: Float = 0f,
    val anchorTopPx: Float = 0f,
    val anchorRightPx: Float = 0f,
    val anchorBottomPx: Float = 0f,
    val rawTranscriptOrText: String? = null,
    val normalizedExpression: String = "",
    val result: SolveResult? = null,
    val ir: ProblemIR? = null,
    val errorMessage: String? = null,
    val needsAiPack: Boolean = false,
    val pngBytesForRetry: ByteArray? = null,
    val webpBytesForHistory: ByteArray? = null,
    val showStepsOverride: Boolean? = null,
    val isVoiceGenerated: Boolean = false,
)

data class CalSolveUiState(
    val keypadMode: KeypadMode = KeypadMode.CLASSIC,
    val expression: String = "",
    val previewResult: String? = null,
    val lastResult: SolveResult? = null,
    val errorMessage: String? = null,
    val secondFnActive: Boolean = false,
    val converterOpen: Boolean = false,
    val modeSwitcherOpen: Boolean = false,
    val converterCategory: UnitCategory = UnitCategory.LENGTH,
    val converterFrom: String = "km",
    val converterTo: String = "m",
    val converterInput: String = "1",
    val converterOutput: ConversionResult? = null,
    val currencyRefreshing: Boolean = false,
    val currencyStatus: String? = null,
    // Canvas tool state
    val activeInkTool: InkTool = InkTool.PEN,
    val activeInkColor: Color = Color(0xFFF5F5F7),
    val activeStrokeSize: Float = InkTool.PEN.defaultSize,
    val canvasPaper: CanvasPaper = CanvasPaper.BLANK,
    val canvasEntries: List<CanvasSolutionEntry> = emptyList(),
    val editingCanvasEntryId: String? = null,
    // Milestone 3: CameraX / Photo Picker + shared editable confirmation preview
    val scannerOpen: Boolean = false,
    val scannerStartWithPicker: Boolean = false,
    val pendingCapture: PendingProblemCapture? = null,
    val confirmationError: String? = null,
    // Milestone 4: Offline Gemma 4 E2B pack + LiteRT-LM parser + RAM-only mic
    val aiPackSheetOpen: Boolean = false,
    val voiceSheetOpen: Boolean = false,
    val isAiParsing: Boolean = false,
    val voiceError: String? = null,
)

class CalSolveViewModel(application: Application) : AndroidViewModel(application) {

    private val json = Json { ignoreUnknownKeys = true }
    private val engine = CalSolveEngine()
    private val db = CalSolveDatabase.getInstance(application)
    private val notebookRepo = RoomNotebookRepository(application, db.dao())
    private val prefsStore = PreferencesStore(application)
    private val currencyRepo = CurrencyRepository(cache = RoomCurrencyRateCache(db.dao(), json))
    private val modelDownloader = ModelPackDownloader(application, viewModelScope)
    private val aiParser = LiteRtLmProblemParser(
        context = application,
        downloader = modelDownloader,
        scope = viewModelScope,
        onAutoFallbackToCpu = {
            viewModelScope.launch { prefsStore.setAiBackendMode(AiBackendMode.CPU_SAFE) }
        },
    )
    private val voiceRecorder = RamOnlyVoiceRecorder(viewModelScope)

    val preferences: StateFlow<TogglePreferences> = prefsStore.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, TogglePreferences())

    val aiBackendMode: StateFlow<AiBackendMode> = prefsStore.aiBackendMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiBackendMode.CPU_SAFE)

    val historyEntries: StateFlow<List<NotebookEntry>> = notebookRepo.observeAllEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val modelState: StateFlow<ModelDownloadState> = modelDownloader.state
    val engineLoaded: StateFlow<Boolean> = aiParser.engineLoaded
    val activeBackendLabel: StateFlow<String> = aiParser.activeBackendLabel
    val lastInferenceMs: StateFlow<Long?> = aiParser.lastInferenceMs
    val backendNotice: StateFlow<String?> = aiParser.backendNotice
    val voiceRecording: StateFlow<Boolean> = voiceRecorder.isRecording
    val voiceAmplitude: StateFlow<Float> = voiceRecorder.amplitude
    val voiceElapsedSeconds: StateFlow<Int> = voiceRecorder.elapsedSeconds

    private val _uiState = MutableStateFlow(CalSolveUiState())
    val uiState: StateFlow<CalSolveUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prefsStore.aiBackendMode.collect { mode ->
                aiParser.setPreferredBackendMode(mode)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            notebookRepo.ensureDefaultNotebook()
            currencyRepo.loadInitial()
            recomputeConversion()
        }
    }

    fun selectKeypadMode(mode: KeypadMode) {
        _uiState.update { it.copy(keypadMode = mode, modeSwitcherOpen = false, errorMessage = null) }
        viewModelScope.launch {
            prefsStore.update { prefs ->
                prefs.copy(scientificEnabled = mode == KeypadMode.SCIENTIFIC)
            }
        }
    }

    fun setModeSwitcherOpen(open: Boolean) {
        _uiState.update { it.copy(modeSwitcherOpen = open) }
    }

    fun setConverterOpen(open: Boolean) {
        _uiState.update { it.copy(converterOpen = open) }
        if (open) recomputeConversion()
    }

    /**
     * Apple Math Notes-style Step-by-Step toggle:
     * - Default `false` (answer only).
     * - Flipping ON immediately expands steps for the **current answer** AND **every future answer**.
     */
    fun toggleStepByStep() {
        viewModelScope.launch {
            prefsStore.update { it.copy(stepByStepEnabled = !it.stepByStepEnabled) }
        }
    }

    fun toggleAngleMode() {
        viewModelScope.launch {
            prefsStore.update {
                it.copy(angleMode = if (it.angleMode == AngleMode.DEG) AngleMode.RAD else AngleMode.DEG)
            }
            recomputeLivePreview()
        }
    }

    fun toggleExactFractions() {
        viewModelScope.launch {
            prefsStore.update { it.copy(preferExactFractions = !it.preferExactFractions) }
            recomputeLivePreview()
        }
    }

    fun toggleSecondFn() {
        _uiState.update { it.copy(secondFnActive = !it.secondFnActive) }
    }

    fun appendToken(token: String) {
        if (token == "=") {
            val current = _uiState.value.expression.trim()
            if (current.isEmpty()) return
            if (!current.contains("=") && !hasFreeVariable(current)) {
                evaluate()
                return
            }
            if (current.contains("=")) {
                evaluate()
                return
            }
        }
        _uiState.update { state ->
            val updated = state.expression + token
            state.copy(expression = updated, errorMessage = null)
        }
        recomputeLivePreview()
    }

    fun toggleSign() {
        _uiState.update { state ->
            val expr = state.expression.trim()
            val toggled = when {
                expr.isEmpty() -> "-"
                expr.startsWith("-(") && expr.endsWith(")") -> expr.removePrefix("-(").removeSuffix(")")
                expr.startsWith("-") -> expr.removePrefix("-")
                else -> "-($expr)"
            }
            state.copy(expression = toggled, errorMessage = null)
        }
        recomputeLivePreview()
    }

    fun backspace() {
        _uiState.update { state ->
            val next = if (state.expression.isNotEmpty()) state.expression.dropLast(1) else ""
            state.copy(expression = next, errorMessage = null)
        }
        recomputeLivePreview()
    }

    fun clearExpression() {
        _uiState.update {
            it.copy(
                expression = "",
                previewResult = null,
                lastResult = null,
                errorMessage = null,
            )
        }
    }

    fun evaluate() {
        val rawInput = _uiState.value.expression.trim()
        if (rawInput.isEmpty()) return
        val raw = if (rawInput.endsWith("=") && rawInput.count { it == '=' } == 1) {
            rawInput.dropLast(1).trim()
        } else {
            rawInput
        }
        if (raw.isEmpty()) return
        val prefs = preferences.value
        val mode = when (_uiState.value.keypadMode) {
            KeypadMode.CLASSIC -> CalculatorMode.SIMPLE
            KeypadMode.SCIENTIFIC -> CalculatorMode.SCIENTIFIC
            KeypadMode.CANVAS -> CalculatorMode.MATH_NOTES
        }
        val effectivePrefs = prefs.copy(
            scientificEnabled = prefs.scientificEnabled || mode == CalculatorMode.SCIENTIFIC || raw.contains("="),
        )
        runCatching {
            engine.solve(raw, effectivePrefs, mode = mode, inputSource = InputSource.KEYPAD)
        }.onSuccess { result ->
            _uiState.update {
                it.copy(
                    lastResult = result,
                    previewResult = result.finalAnswerPlain,
                    errorMessage = null,
                )
            }
            saveEntryAsync(result)
        }.onFailure { err ->
            _uiState.update {
                it.copy(errorMessage = err.message ?: "Unable to evaluate expression.")
            }
        }
    }

    fun openHistoryEntry(entry: NotebookEntry) {
        val mode = when (entry.mode) {
            CalculatorMode.SCIENTIFIC -> KeypadMode.SCIENTIFIC
            CalculatorMode.MATH_NOTES -> if (entry.inputSource == InputSource.HANDWRITING_INK) KeypadMode.CANVAS else KeypadMode.SCIENTIFIC
            else -> KeypadMode.CLASSIC
        }
        _uiState.update {
            it.copy(
                keypadMode = mode,
                expression = entry.rawInputText,
                previewResult = entry.finalAnswerPlain,
                errorMessage = null,
            )
        }
        if (mode != KeypadMode.CANVAS) {
            evaluate()
        }
    }

    fun deleteHistoryEntry(entryId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            notebookRepo.deleteEntry(entryId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            notebookRepo.clearHistory()
        }
    }

    // ---- Converter actions ----

    fun selectConverterCategory(category: UnitCategory) {
        val (from, to) = when (category) {
            UnitCategory.LENGTH -> "km" to "m"
            UnitCategory.AREA -> "m2" to "ft2"
            UnitCategory.VOLUME -> "L" to "mL"
            UnitCategory.TIME -> "h" to "min"
            UnitCategory.MASS -> "kg" to "lb"
            UnitCategory.SPEED -> "km/h" to "m/s"
            UnitCategory.TEMPERATURE -> "C" to "F"
            UnitCategory.DATA -> "GiB" to "MiB"
            UnitCategory.CURRENCY -> "USD" to "INR"
        }
        _uiState.update {
            it.copy(converterCategory = category, converterFrom = from, converterTo = to, currencyStatus = null)
        }
        recomputeConversion()
    }

    fun setConverterInput(raw: String) {
        _uiState.update { it.copy(converterInput = raw) }
        recomputeConversion()
    }

    fun setConverterUnits(from: String, to: String) {
        _uiState.update { it.copy(converterFrom = from, converterTo = to) }
        recomputeConversion()
    }

    fun swapConverterUnits() {
        _uiState.update { it.copy(converterFrom = it.converterTo, converterTo = it.converterFrom) }
        recomputeConversion()
    }

    fun refreshCurrencyRates() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(currencyRefreshing = true, currencyStatus = "Updating rates…") }
            val res = currencyRepo.refresh()
            _uiState.update { state ->
                if (res.isSuccess) {
                    val t = res.getOrThrow()
                    state.copy(currencyRefreshing = false, currencyStatus = "Updated (${t.source}, ${t.asOfDate})")
                } else {
                    state.copy(currencyRefreshing = false, currencyStatus = "Offline — using cached rates")
                }
            }
            recomputeConversion()
        }
    }

    private fun recomputeConversion() {
        val st = _uiState.value
        val raw = st.converterInput.trim()
        if (raw.isEmpty() || raw.toBigDecimalOrNull() == null) return
        val result = runCatching {
            if (st.converterCategory == UnitCategory.CURRENCY) {
                currencyRepo.convert(raw, st.converterFrom, st.converterTo)
            } else {
                UnitConverter.convert(raw, st.converterFrom, st.converterTo)
            }
        }.getOrNull()
        _uiState.update { it.copy(converterOutput = result) }
    }

    // ---- Canvas ink tool controls ----

    fun selectInkTool(tool: InkTool) {
        _uiState.update {
            it.copy(
                activeInkTool = tool,
                activeStrokeSize = tool.defaultSize,
                activeInkColor = if (tool == InkTool.HIGHLIGHTER && it.activeInkColor == Color(0xFFF5F5F7)) {
                    Color(0xFFFFD60A)
                } else {
                    it.activeInkColor
                },
            )
        }
    }

    fun selectInkColor(color: Color) {
        _uiState.update { it.copy(activeInkColor = color) }
    }

    fun selectStrokeSize(size: Float) {
        _uiState.update { it.copy(activeStrokeSize = size.coerceIn(1.5f, 44f)) }
    }

    fun selectCanvasPaper(paper: CanvasPaper) {
        _uiState.update { it.copy(canvasPaper = paper) }
    }

    // ---- Milestone 3: CameraX / Photo Picker & editable confirmation preview ----

    fun openScanner(pickOnly: Boolean = false) {
        _uiState.update { it.copy(scannerOpen = true, scannerStartWithPicker = pickOnly, confirmationError = null) }
    }

    fun closeScanner() {
        _uiState.update { it.copy(scannerOpen = false, scannerStartWithPicker = false) }
    }

    fun onCroppedImageReady(bitmap: Bitmap, webpBytes: ByteArray) {
        _uiState.update {
            it.copy(
                scannerOpen = false,
                scannerStartWithPicker = false,
                pendingCapture = PendingProblemCapture(
                    source = InputSource.CAMERA_IMAGE,
                    previewBitmap = bitmap,
                    webpBytes = webpBytes,
                ),
                confirmationError = null,
            )
        }
        if (modelState.value is ModelDownloadState.Ready) {
            autoReadPendingCaptureWithAi()
        }
    }

    /**
     * Directly detects and solves handwritten Canvas strokes inline on the Canvas sheet
     * (no confirmation modal, no mode switch back to Classic).
     */
    fun onCanvasInkSolveRequested(
        entryId: String,
        bitmap: Bitmap?,
        anchorLeftPx: Float,
        anchorTopPx: Float,
        anchorRightPx: Float,
        anchorBottomPx: Float,
    ) {
        if (bitmap == null) return
        val modelReady = modelState.value is ModelDownloadState.Ready
        val placeholder = CanvasSolutionEntry(
            id = entryId,
            source = InputSource.HANDWRITING_INK,
            status = if (modelReady) CanvasEntryStatus.PARSING else CanvasEntryStatus.ERROR,
            anchorLeftPx = anchorLeftPx,
            anchorTopPx = anchorTopPx,
            anchorRightPx = anchorRightPx,
            anchorBottomPx = anchorBottomPx,
            errorMessage = if (modelReady) null else "Offline AI Pack needed to read ink automatically.",
            needsAiPack = !modelReady,
        )
        _uiState.update { it.copy(canvasEntries = it.canvasEntries + placeholder) }

        viewModelScope.launch {
            val (pngBytes, webpBytes) = withContext(Dispatchers.IO) {
                val png = PrivateImageStore.encodeBitmapToAiPng(bitmap, maxLongEdgePx = 512)
                val webp = PrivateImageStore.compressToWebpBytes(bitmap)
                png to webp
            }
            updateCanvasEntry(entryId) {
                it.copy(pngBytesForRetry = pngBytes, webpBytesForHistory = webpBytes)
            }
            if (!modelReady) return@launch
            parseAndSolveCanvasInk(entryId, pngBytes, webpBytes)
        }
    }

    private fun parseAndSolveCanvasInk(
        entryId: String,
        pngBytes: ByteArray,
        webpBytes: ByteArray?,
    ) {
        updateCanvasEntry(entryId) {
            it.copy(status = CanvasEntryStatus.PARSING, errorMessage = null, needsAiPack = false)
        }
        viewModelScope.launch {
            val parsedIr = runCatching {
                aiParser.parseImageToProblemIr(pngBytes, InputSource.HANDWRITING_INK, mimeType = "image/png")
            }
            if (parsedIr.isFailure) {
                updateCanvasEntry(entryId) {
                    it.copy(
                        status = CanvasEntryStatus.ERROR,
                        errorMessage = parsedIr.exceptionOrNull()?.message ?: "Could not read handwriting.",
                    )
                }
                return@launch
            }

            val ir = parsedIr.getOrThrow()
            val prefs = preferences.value.copy(scientificEnabled = true)
            val solved = runCatching { engine.solveFromIr(ir, prefs) }
            if (solved.isSuccess) {
                val result = solved.getOrThrow()
                updateCanvasEntry(entryId) {
                    it.copy(
                        status = CanvasEntryStatus.SOLVED,
                        ir = ir,
                        normalizedExpression = result.inputText,
                        rawTranscriptOrText = ir.rawTranscriptOrText,
                        result = result,
                        errorMessage = null,
                        needsAiPack = false,
                    )
                }
                saveEntryAsync(result, privateImageBytes = webpBytes)
            } else {
                updateCanvasEntry(entryId) {
                    it.copy(
                        status = CanvasEntryStatus.ERROR,
                        ir = ir,
                        normalizedExpression = ir.normalizedExpression,
                        rawTranscriptOrText = ir.rawTranscriptOrText,
                        result = null,
                        errorMessage = solved.exceptionOrNull()?.message ?: "Unable to solve detected expression.",
                        needsAiPack = false,
                    )
                }
            }
        }
    }

    fun editCanvasEntry(entryId: String) {
        val entry = _uiState.value.canvasEntries.firstOrNull { it.id == entryId } ?: return
        _uiState.update {
            it.copy(
                editingCanvasEntryId = entryId,
                confirmationError = null,
                pendingCapture = PendingProblemCapture(
                    source = entry.source,
                    previewBitmap = null,
                    webpBytes = entry.webpBytesForHistory,
                    suggestedExpression = entry.normalizedExpression.ifBlank { entry.ir?.normalizedExpression.orEmpty() },
                    suggestedKind = entry.ir?.problemType ?: ProblemKind.UNKNOWN,
                    rawTranscriptOrText = entry.rawTranscriptOrText ?: entry.ir?.rawTranscriptOrText,
                    targetVariable = entry.ir?.targetVariable,
                    givenQuantities = entry.ir?.givenQuantities.orEmpty(),
                    assumptions = entry.ir?.assumptions.orEmpty(),
                    confidence = entry.ir?.confidence,
                ),
            )
        }
    }

    fun retryCanvasEntry(entryId: String) {
        val entry = _uiState.value.canvasEntries.firstOrNull { it.id == entryId } ?: return
        if (entry.source == InputSource.HANDWRITING_INK && entry.pngBytesForRetry != null) {
            if (modelState.value !is ModelDownloadState.Ready) {
                setAiPackSheetOpen(true)
                return
            }
            parseAndSolveCanvasInk(entryId, entry.pngBytesForRetry, entry.webpBytesForHistory)
            return
        }
        val ir = entry.ir ?: run {
            editCanvasEntry(entryId)
            return
        }
        val prefs = preferences.value.copy(scientificEnabled = true)
        runCatching { engine.solveFromIr(ir, prefs) }
            .onSuccess { result ->
                updateCanvasEntry(entryId) {
                    it.copy(
                        status = CanvasEntryStatus.SOLVED,
                        normalizedExpression = result.inputText,
                        result = result,
                        errorMessage = null,
                    )
                }
                saveEntryAsync(result, privateImageBytes = entry.webpBytesForHistory)
            }
            .onFailure { err ->
                updateCanvasEntry(entryId) {
                    it.copy(
                        status = CanvasEntryStatus.ERROR,
                        errorMessage = err.message ?: "Unable to solve expression.",
                    )
                }
            }
    }

    fun toggleCanvasEntrySteps(entryId: String) {
        val globalSteps = preferences.value.stepByStepEnabled
        updateCanvasEntry(entryId) { entry ->
            val current = entry.showStepsOverride ?: globalSteps
            entry.copy(showStepsOverride = !current)
        }
    }

    fun removeCanvasEntry(entryId: String) {
        _uiState.update { state ->
            state.copy(canvasEntries = state.canvasEntries.filterNot { it.id == entryId })
        }
    }

    fun removeCanvasEntriesByIds(ids: Set<String>) {
        if (ids.isEmpty()) return
        _uiState.update { state ->
            state.copy(canvasEntries = state.canvasEntries.filterNot { it.id in ids })
        }
    }

    fun clearCanvasEntries() {
        _uiState.update { it.copy(canvasEntries = emptyList(), editingCanvasEntryId = null) }
    }

    private fun updateCanvasEntry(
        entryId: String,
        transform: (CanvasSolutionEntry) -> CanvasSolutionEntry,
    ) {
        _uiState.update { state ->
            state.copy(
                canvasEntries = state.canvasEntries.map { entry ->
                    if (entry.id == entryId) transform(entry) else entry
                },
            )
        }
    }

    fun dismissPendingCapture() {
        _uiState.update {
            it.copy(
                pendingCapture = null,
                editingCanvasEntryId = null,
                confirmationError = null,
                isAiParsing = false,
            )
        }
    }

    fun confirmAndSolvePending(ir: ProblemIR, webpBytes: ByteArray?) {
        val prefs = preferences.value.copy(scientificEnabled = true)
        val editingId = _uiState.value.editingCanvasEntryId
        val stayOnCanvas = editingId != null ||
            _uiState.value.keypadMode == KeypadMode.CANVAS ||
            ir.source == InputSource.HANDWRITING_INK

        runCatching {
            engine.solveFromIr(ir, prefs)
        }.onSuccess { result ->
            if (stayOnCanvas) {
                _uiState.update { state ->
                    val updatedEntries = if (editingId != null && state.canvasEntries.any { it.id == editingId }) {
                        state.canvasEntries.map { entry ->
                            if (entry.id == editingId) {
                                entry.copy(
                                    status = CanvasEntryStatus.SOLVED,
                                    ir = ir,
                                    normalizedExpression = result.inputText,
                                    rawTranscriptOrText = ir.rawTranscriptOrText,
                                    result = result,
                                    errorMessage = null,
                                    needsAiPack = false,
                                )
                            } else {
                                entry
                            }
                        }
                    } else {
                        state.canvasEntries + CanvasSolutionEntry(
                            source = ir.source,
                            status = CanvasEntryStatus.SOLVED,
                            ir = ir,
                            normalizedExpression = result.inputText,
                            rawTranscriptOrText = ir.rawTranscriptOrText,
                            result = result,
                            webpBytesForHistory = webpBytes,
                            isVoiceGenerated = ir.source == InputSource.VOICE_WORD_PROBLEM,
                        )
                    }
                    state.copy(
                        pendingCapture = null,
                        editingCanvasEntryId = null,
                        confirmationError = null,
                        keypadMode = KeypadMode.CANVAS,
                        canvasEntries = updatedEntries,
                        lastResult = result,
                        previewResult = result.finalAnswerPlain,
                        errorMessage = null,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        pendingCapture = null,
                        editingCanvasEntryId = null,
                        confirmationError = null,
                        keypadMode = if (result.requiresScientificToggle) KeypadMode.SCIENTIFIC else KeypadMode.CLASSIC,
                        expression = result.inputText,
                        lastResult = result,
                        previewResult = result.finalAnswerPlain,
                        errorMessage = null,
                    )
                }
            }
            saveEntryAsync(result, privateImageBytes = webpBytes)
        }.onFailure { err ->
            _uiState.update {
                it.copy(confirmationError = err.message ?: "Unable to solve expression.")
            }
        }
    }

    // ---- Milestone 4: Offline Gemma 4 E2B pack, LiteRT-LM parsing & RAM-only mic ----

    fun setAiBackendMode(mode: AiBackendMode) {
        viewModelScope.launch {
            prefsStore.setAiBackendMode(mode)
            aiParser.setPreferredBackendMode(mode)
        }
    }

    fun setAiPackSheetOpen(open: Boolean) {
        if (open) modelDownloader.refreshInstalledState()
        _uiState.update { it.copy(aiPackSheetOpen = open) }
    }

    fun partialModelBytes(): Long = modelDownloader.partialBytesOnDisk()

    fun startModelDownload() {
        modelDownloader.startDownload()
    }

    fun pauseModelDownload() {
        modelDownloader.pauseDownload()
    }

    fun unloadAiMemory() {
        viewModelScope.launch { aiParser.unloadIfIdle() }
    }

    fun deleteModelPack() {
        viewModelScope.launch {
            aiParser.unloadIfIdle()
            modelDownloader.deletePack()
        }
    }

    fun autoReadPendingCaptureWithAi() {
        val current = _uiState.value.pendingCapture ?: return
        val bytes = current.webpBytes ?: return
        if (_uiState.value.isAiParsing) return
        if (modelState.value !is ModelDownloadState.Ready) {
            _uiState.update { it.copy(aiPackSheetOpen = true) }
            return
        }

        _uiState.update { it.copy(isAiParsing = true, confirmationError = null) }
        viewModelScope.launch {
            runCatching {
                aiParser.parseImageToProblemIr(bytes, current.source, mimeType = "image/webp")
            }.onSuccess { ir ->
                _uiState.update { state ->
                    val latest = state.pendingCapture
                    if (latest != null && latest.webpBytes === bytes) {
                        state.copy(
                            isAiParsing = false,
                            pendingCapture = latest.copy(
                                suggestedExpression = ir.normalizedExpression,
                                suggestedKind = ir.problemType,
                                rawTranscriptOrText = ir.rawTranscriptOrText,
                                targetVariable = ir.targetVariable,
                                givenQuantities = ir.givenQuantities,
                                assumptions = ir.assumptions,
                                confidence = ir.confidence,
                            ),
                            confirmationError = null,
                        )
                    } else {
                        state.copy(isAiParsing = false)
                    }
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        isAiParsing = false,
                        confirmationError = err.message ?: "Offline AI could not read this image. You can still enter it manually.",
                    )
                }
            }
        }
    }

    fun openVoiceSheet() {
        _uiState.update {
            it.copy(
                scannerOpen = false,
                voiceSheetOpen = true,
                voiceError = null,
                isAiParsing = false,
            )
        }
    }

    fun startVoiceRecording() {
        _uiState.update { it.copy(voiceError = null) }
        val result = voiceRecorder.startRecording {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                stopVoiceAndParse()
            }
        }
        result.onFailure { err ->
            _uiState.update { it.copy(voiceError = err.message ?: "Could not start microphone.") }
        }
    }

    fun stopVoiceAndParse() {
        if (_uiState.value.isAiParsing) return
        val buffer = voiceRecorder.stopAndTakeBuffer() ?: return
        val stayOnCanvas = _uiState.value.keypadMode == KeypadMode.CANVAS
        _uiState.update { it.copy(isAiParsing = true, voiceError = null) }
        viewModelScope.launch {
            runCatching {
                // Always zeroes PCM bytes inside parseAudioToProblemIr's .use {} block.
                aiParser.parseAudioToProblemIr(buffer)
            }.onSuccess { ir ->
                if (stayOnCanvas) {
                    val prefs = preferences.value.copy(scientificEnabled = true)
                    val solved = runCatching { engine.solveFromIr(ir, prefs) }
                    val entry = if (solved.isSuccess) {
                        val result = solved.getOrThrow()
                        saveEntryAsync(result)
                        CanvasSolutionEntry(
                            source = InputSource.VOICE_WORD_PROBLEM,
                            status = CanvasEntryStatus.SOLVED,
                            ir = ir,
                            normalizedExpression = result.inputText,
                            rawTranscriptOrText = ir.rawTranscriptOrText,
                            result = result,
                            isVoiceGenerated = true,
                        )
                    } else {
                        CanvasSolutionEntry(
                            source = InputSource.VOICE_WORD_PROBLEM,
                            status = CanvasEntryStatus.ERROR,
                            ir = ir,
                            normalizedExpression = ir.normalizedExpression,
                            rawTranscriptOrText = ir.rawTranscriptOrText,
                            errorMessage = solved.exceptionOrNull()?.message ?: "Could not verify spoken equation.",
                            isVoiceGenerated = true,
                        )
                    }
                    _uiState.update {
                        it.copy(
                            voiceSheetOpen = false,
                            isAiParsing = false,
                            voiceError = null,
                            confirmationError = null,
                            keypadMode = KeypadMode.CANVAS,
                            canvasEntries = it.canvasEntries + entry,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            voiceSheetOpen = false,
                            isAiParsing = false,
                            voiceError = null,
                            confirmationError = null,
                            pendingCapture = PendingProblemCapture(
                                source = InputSource.VOICE_WORD_PROBLEM,
                                previewBitmap = null,
                                webpBytes = null,
                                suggestedExpression = ir.normalizedExpression,
                                suggestedKind = ir.problemType,
                                rawTranscriptOrText = ir.rawTranscriptOrText,
                                targetVariable = ir.targetVariable,
                                givenQuantities = ir.givenQuantities,
                                assumptions = ir.assumptions,
                                confidence = ir.confidence,
                            ),
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAiParsing = false,
                        voiceError = err.message ?: "Could not parse spoken problem. Audio was wiped.",
                    )
                }
            }
        }
    }

    fun cancelVoiceAndWipe() {
        voiceRecorder.cancelAndWipe()
        _uiState.update {
            it.copy(
                voiceSheetOpen = false,
                isAiParsing = false,
                voiceError = null,
            )
        }
    }

    fun onAppBackgrounded() {
        voiceRecorder.cancelAndWipe()
        viewModelScope.launch {
            aiParser.unloadIfIdle()
        }
    }

    override fun onCleared() {
        voiceRecorder.cancelAndWipe()
        CoroutineScope(Dispatchers.IO).launch {
            aiParser.unloadIfIdle()
        }
        super.onCleared()
    }

    fun currentShareText(): String {
        val st = _uiState.value
        val res = st.lastResult ?: return st.expression.ifBlank { "CalSolve workspace" }
        val prefs = preferences.value
        return buildString {
            if (prefs.stepByStepEnabled && res.steps.isNotEmpty()) {
                val mathOnly = res.steps.filter { it.category != com.cal.solve.math.model.StepCategory.VERIFY }
                    .ifEmpty { res.steps }
                mathOnly.forEach { step ->
                    appendLine(step.expressionPlain)
                }
                if (mathOnly.last().expressionPlain.replace(" ", "") != res.finalAnswerPlain.replace(" ", "")) {
                    appendLine(res.finalAnswerPlain)
                }
            } else {
                appendLine("${res.inputText} = ${res.finalAnswerPlain}")
            }
        }.trim()
    }

    private fun recomputeLivePreview() {
        val raw = _uiState.value.expression.trim()
        if (raw.isEmpty()) {
            _uiState.update { it.copy(previewResult = null, lastResult = null, errorMessage = null) }
            return
        }
        val prefs = preferences.value
        val mode = if (_uiState.value.keypadMode == KeypadMode.SCIENTIFIC) CalculatorMode.SCIENTIFIC else CalculatorMode.SIMPLE
        val effectivePrefs = prefs.copy(scientificEnabled = prefs.scientificEnabled || mode == CalculatorMode.SCIENTIFIC)

        if (raw.contains("=")) {
            if (raw.count { it == '=' } != 1) {
                _uiState.update { it.copy(previewResult = null, lastResult = null) }
                return
            }
            val eqIdx = raw.indexOf('=')
            val lhs = raw.substring(0, eqIdx).trim()
            val rhs = raw.substring(eqIdx + 1).trim()
            val candidate = when {
                lhs.isNotEmpty() && rhs.isNotEmpty() -> raw
                lhs.isNotEmpty() && rhs.isEmpty() && !hasFreeVariable(lhs) -> lhs
                else -> {
                    _uiState.update { it.copy(previewResult = null, lastResult = null, errorMessage = null) }
                    return
                }
            }
            val solved = runCatching {
                engine.solve(candidate, effectivePrefs.copy(scientificEnabled = true), mode = CalculatorMode.SCIENTIFIC)
            }.getOrNull()
            _uiState.update {
                it.copy(
                    lastResult = solved,
                    previewResult = solved?.finalAnswerPlain,
                    errorMessage = null,
                )
            }
            return
        }

        val preview = runCatching {
            engine.solve(raw, effectivePrefs, mode = mode).finalAnswerPlain
        }.getOrNull()
        _uiState.update { state ->
            val staleSteps = state.lastResult != null && state.lastResult.inputText != raw
            state.copy(
                previewResult = preview,
                lastResult = if (staleSteps) null else state.lastResult,
            )
        }
    }

    private fun hasFreeVariable(raw: String): Boolean {
        val parsed = runCatching { MathParser.parse(raw) }.getOrNull()
        if (parsed != null) return parsed.freeVariables().isNotEmpty()
        val stripped = raw
            .replace(Regex("""(?<=\d)[eE](?=[+-]?\d)"""), "")
            .replace(
                Regex("""(?i)\b(arcsin|arccos|arctan|integrate|log10|asin|acos|atan|sqrt|cbrt|diff|sin|cos|tan|sec|csc|cot|abs|exp|int|log|ln|pi|of|e)\b"""),
                "",
            )
            .replace(Regex("""(?i)(arcsin|arccos|arctan|integrate|log10|asin|acos|atan|sqrt|cbrt|diff|sin|cos|tan|sec|csc|cot|abs|exp|int|log|ln|pi)"""), "")
        return stripped.any { it.isLetter() }
    }

    private fun saveEntryAsync(result: SolveResult, privateImageBytes: ByteArray? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val entryId = UUID.randomUUID().toString()
            val relImagePath = privateImageBytes?.let { bytes ->
                PrivateImageStore.savePrivateImageBytes(
                    context = getApplication(),
                    notebookId = notebookRepo.defaultNotebookId,
                    entryId = entryId,
                    webpBytes = bytes,
                )
            }
            val stepsJson = runCatching { json.encodeToString(result.steps) }.getOrDefault("[]")
            notebookRepo.saveEntry(
                NotebookEntry(
                    id = entryId,
                    notebookId = notebookRepo.defaultNotebookId,
                    mode = result.modeUsed,
                    inputSource = result.inputSource,
                    rawInputText = result.inputText,
                    canonicalLatex = result.canonicalLatex,
                    finalAnswerPlain = result.finalAnswerPlain,
                    finalAnswerLatex = result.finalAnswerLatex,
                    decimalApprox = result.decimalApprox,
                    serializedStepsJson = stepsJson,
                    requiresScientificToggle = result.requiresScientificToggle,
                    privateImageRelativePath = relImagePath,
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }
}
