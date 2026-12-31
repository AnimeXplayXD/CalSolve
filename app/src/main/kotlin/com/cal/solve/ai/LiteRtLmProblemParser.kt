package com.cal.solve.ai

import android.content.Context
import android.os.SystemClock
import com.cal.solve.contracts.EphemeralAudioBuffer
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ModelDownloadState
import com.cal.solve.contracts.OnDeviceProblemParser
import com.cal.solve.contracts.ProblemIR
import com.cal.solve.data.AiBackendMode
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * On-device multimodal parser backed by **LiteRT-LM 0.21.0 + Gemma 4 E2B** (`Apache-2.0`).
 *
 * Key engineering & privacy invariants:
 * - **Zero LLM arithmetic:** emits strictly [ProblemIR]; `:core:math-engine` solves deterministically.
 * - **Crash-guarded GPU opt-in:** defaults to safe CPU; experimental GPU-text mode (keeping vision
 *   and audio on CPU to avoid MediaTek GPU vision crashes) writes a synchronous crash-guard flag
 *   before native init so any SIGSEGV/SIGABRT auto-recovers to CPU on next launch.
 * - **Session warmth:** stays loaded for 5 min in foreground and unloads on backgrounding.
 * - **Zero-retention audio:** wraps PCM -> WAV strictly in RAM and zeroes all arrays in `finally`.
 * - **Media order rule:** places `Content.ImageBytes` / `Content.AudioBytes` BEFORE `Content.Text`.
 */
class LiteRtLmProblemParser(
    context: Context,
    private val downloader: ModelPackDownloader,
    private val scope: CoroutineScope,
    private val idleTimeoutMs: Long = 300_000L,
    private val onAutoFallbackToCpu: (String) -> Unit = {},
) : OnDeviceProblemParser {

    private val guardPrefs = context.applicationContext.getSharedPreferences(CRASH_GUARD_PREFS, Context.MODE_PRIVATE)

    override val modelState: StateFlow<ModelDownloadState> = downloader.state

    private val mutex = Mutex()
    private var engine: Engine? = null
    private var loadedMode: AiBackendMode? = null
    private var preferredMode: AiBackendMode = AiBackendMode.CPU_SAFE
    private var idleJob: Job? = null

    private val _engineLoaded = MutableStateFlow(false)
    val engineLoaded: StateFlow<Boolean> = _engineLoaded.asStateFlow()

    private val _activeBackendLabel = MutableStateFlow("CPU")
    val activeBackendLabel: StateFlow<String> = _activeBackendLabel.asStateFlow()

    private val _lastInferenceMs = MutableStateFlow<Long?>(null)
    val lastInferenceMs: StateFlow<Long?> = _lastInferenceMs.asStateFlow()

    private val _backendNotice = MutableStateFlow<String?>(null)
    val backendNotice: StateFlow<String?> = _backendNotice.asStateFlow()

    init {
        if (guardPrefs.getBoolean(KEY_GPU_ATTEMPT_IN_PROGRESS, false)) {
            guardPrefs.edit().putBoolean(KEY_GPU_ATTEMPT_IN_PROGRESS, false).commit()
            preferredMode = AiBackendMode.CPU_SAFE
            _backendNotice.value = "Experimental GPU backend stopped unexpectedly last run; reverted to CPU."
            onAutoFallbackToCpu(_backendNotice.value!!)
        }
    }

    fun setPreferredBackendMode(mode: AiBackendMode) {
        scope.launch {
            mutex.withLock {
                if (preferredMode == mode) return@withLock
                preferredMode = mode
                if (loadedMode != null && loadedMode != mode) {
                    closeEngineLocked()
                }
                _backendNotice.value = null
            }
        }
    }

    override suspend fun parseImageToProblemIr(
        imageBytes: ByteArray,
        source: InputSource,
        mimeType: String,
    ): ProblemIR = withContext(Dispatchers.IO) {
        val maxEdge = if (source == InputSource.HANDWRITING_INK) 512 else 832
        val pngBytes = if (mimeType == "image/png" && source == InputSource.HANDWRITING_INK) {
            imageBytes
        } else {
            com.cal.solve.media.PrivateImageStore.encodeForAiPng(imageBytes, maxLongEdgePx = maxEdge)
        }
        val raw = runSingleTurn(
            contents = Contents.of(
                listOf(
                    Content.ImageBytes(pngBytes),
                    Content.Text("Read this math problem or handwritten equation and output only the ProblemIR JSON."),
                ),
            ),
        )
        ProblemIrJsonExtractor.extract(raw, source)
    }

    override suspend fun parseAudioToProblemIr(
        audioBuffer: EphemeralAudioBuffer,
    ): ProblemIR = withContext(Dispatchers.IO) {
        // Always wipe the PCM buffer upon exiting this call, even if inference throws.
        audioBuffer.use { pcmBuf ->
            val raw = PcmWavEncoder.useWavBytes(pcmBuf) { wavBytes ->
                runSingleTurn(
                    contents = Contents.of(
                        listOf(
                            Content.AudioBytes(wavBytes),
                            Content.Text("Transcribe this spoken math or word problem and output only the ProblemIR JSON."),
                        ),
                    ),
                )
            }
            ProblemIrJsonExtractor.extract(raw, InputSource.VOICE_WORD_PROBLEM)
        }
    }

    override suspend fun parseTextToProblemIr(
        text: String,
        source: InputSource,
    ): ProblemIR = withContext(Dispatchers.IO) {
        val raw = runSingleTurn(
            contents = Contents.of(
                listOf(
                    Content.Text("Parse this math problem into ProblemIR JSON:\n$text"),
                ),
            ),
        )
        ProblemIrJsonExtractor.extract(raw, source)
    }

    override suspend fun unloadIfIdle() {
        mutex.withLock {
            closeEngineLocked()
        }
    }

    private suspend fun runSingleTurn(contents: Contents): String = mutex.withLock {
        idleJob?.cancel()
        val startMs = SystemClock.elapsedRealtime()
        val eng = ensureEngineLocked()
        val attemptingGpu = loadedMode == AiBackendMode.GPU_TEXT
        val conversationConfig = ConversationConfig(
            samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
            systemInstruction = Contents.of(listOf(Content.Text(ProblemIrJsonExtractor.SYSTEM_INSTRUCTION))),
        )
        // Always close conversation BEFORE engine to avoid native leaks.
        val reply = eng.createConversation(conversationConfig).use { conversation ->
            val response: Message = conversation.sendMessage(contents)
            response.toString()
        }
        if (attemptingGpu) {
            guardPrefs.edit().putBoolean(KEY_GPU_ATTEMPT_IN_PROGRESS, false).commit()
        }
        _lastInferenceMs.value = SystemClock.elapsedRealtime() - startMs
        scheduleIdleUnloadLocked()
        reply
    }

    private fun ensureEngineLocked(): Engine {
        engine?.let { return it }
        val modelFile = downloader.installedModelFile()
            ?: throw IllegalStateException("Offline AI model pack is not installed yet.")
        val cacheDir = downloader.cacheDirForRuntime()
        val cachePath = cacheDir.absolutePath

        val attempts = mutableListOf<Triple<String, AiBackendMode, EngineConfig>>()
        if (preferredMode == AiBackendMode.GPU_TEXT) {
            attempts += Triple(
                "GPU-Text+CPU-Vision",
                AiBackendMode.GPU_TEXT,
                EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = Backend.GPU(),
                    visionBackend = Backend.CPU(),
                    audioBackend = Backend.CPU(),
                    cacheDir = cachePath,
                    maxNumTokens = 2048,
                ),
            )
        }
        attempts += Triple(
            "CPU+Cache",
            AiBackendMode.CPU_SAFE,
            EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = Backend.CPU(),
                visionBackend = Backend.CPU(),
                audioBackend = Backend.CPU(),
                cacheDir = cachePath,
                maxNumTokens = 2048,
            ),
        )
        attempts += Triple(
            "CPU-NoCache",
            AiBackendMode.CPU_SAFE,
            EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = Backend.CPU(),
                visionBackend = Backend.CPU(),
                audioBackend = Backend.CPU(),
                cacheDir = null,
                maxNumTokens = 2048,
            ),
        )

        val failures = mutableListOf<String>()
        var created: Engine? = null
        var chosenLabel = "CPU"
        var chosenMode = AiBackendMode.CPU_SAFE
        for ((label, mode, cfg) in attempts) {
            if (failures.isNotEmpty()) {
                // Wipe any partial/corrupt delegate cache left by the previous failed attempt.
                runCatching {
                    cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                }
            }
            if (mode == AiBackendMode.GPU_TEXT) {
                guardPrefs.edit().putBoolean(KEY_GPU_ATTEMPT_IN_PROGRESS, true).commit()
            }
            val attempt = runCatching {
                Engine(cfg).also { it.initialize() }
            }
            if (attempt.isSuccess) {
                created = attempt.getOrThrow()
                chosenLabel = if (mode == AiBackendMode.GPU_TEXT) "GPU Text · CPU Vision" else "CPU"
                chosenMode = mode
                break
            } else {
                if (mode == AiBackendMode.GPU_TEXT) {
                    guardPrefs.edit().putBoolean(KEY_GPU_ATTEMPT_IN_PROGRESS, false).commit()
                    val reason = "GPU init failed on this device; fell back to CPU."
                    _backendNotice.value = reason
                }
                val lines = attempt.exceptionOrNull()?.message
                    ?.lineSequence()
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?.toList()
                    .orEmpty()
                val msg = when {
                    lines.isEmpty() -> "unknown error"
                    lines.size == 1 -> lines.first()
                    else -> "${lines.first()} -> ${lines.last()}"
                }
                failures += "$label: $msg"
            }
        }

        val ready = created ?: throw IllegalStateException(
            "Could not initialize Gemma 4 E2B (${failures.joinToString(" | ")}). If you downloaded an older pack, delete and re-download it in Offline AI Pack.",
        )

        engine = ready
        loadedMode = chosenMode
        _activeBackendLabel.value = chosenLabel
        _engineLoaded.value = true
        return ready
    }

    private fun scheduleIdleUnloadLocked() {
        idleJob?.cancel()
        idleJob = scope.launch(Dispatchers.IO) {
            delay(idleTimeoutMs)
            unloadIfIdle()
        }
    }

    private fun closeEngineLocked() {
        idleJob?.cancel()
        idleJob = null
        engine?.let { runCatching { it.close() } }
        engine = null
        loadedMode = null
        _engineLoaded.value = false
    }

    companion object {
        private const val CRASH_GUARD_PREFS = "calsolve_ai_guard"
        private const val KEY_GPU_ATTEMPT_IN_PROGRESS = "gpu_init_in_progress"
    }
}
