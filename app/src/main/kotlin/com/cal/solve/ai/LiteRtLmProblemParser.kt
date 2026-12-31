package com.cal.solve.ai

import com.cal.solve.contracts.EphemeralAudioBuffer
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ModelDownloadState
import com.cal.solve.contracts.OnDeviceProblemParser
import com.cal.solve.contracts.ProblemIR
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
 * On-device multimodal parser backed by **LiteRT-LM 0.16.1 + Gemma 4 E2B** (`Apache-2.0`).
 *
 * Key engineering & privacy invariants:
 * - **Zero LLM arithmetic:** emits strictly [ProblemIR]; `:core:math-engine` solves deterministically.
 * - **Lazy RAM management (Android 17 safe):** initializes on demand, falls back GPU -> CPU if
 *   a driver fails, closes `Conversation` before `Engine`, and auto-unloads after 90 s idle.
 * - **Zero-retention audio:** wraps PCM -> WAV strictly in RAM and zeroes all arrays in `finally`.
 * - **Media order rule:** places `Content.ImageBytes` / `Content.AudioBytes` BEFORE `Content.Text`.
 */
class LiteRtLmProblemParser(
    private val downloader: ModelPackDownloader,
    private val scope: CoroutineScope,
    private val idleTimeoutMs: Long = 90_000L,
) : OnDeviceProblemParser {

    override val modelState: StateFlow<ModelDownloadState> = downloader.state

    private val mutex = Mutex()
    private var engine: Engine? = null
    private var idleJob: Job? = null

    private val _engineLoaded = MutableStateFlow(false)
    val engineLoaded: StateFlow<Boolean> = _engineLoaded.asStateFlow()

    override suspend fun parseImageToProblemIr(
        imageBytes: ByteArray,
        source: InputSource,
        mimeType: String,
    ): ProblemIR = withContext(Dispatchers.IO) {
        val raw = runSingleTurn(
            contents = Contents.of(
                listOf(
                    Content.ImageBytes(imageBytes),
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
        val eng = ensureEngineLocked()
        val conversationConfig = ConversationConfig(
            samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
            systemInstruction = Contents.of(listOf(Content.Text(ProblemIrJsonExtractor.SYSTEM_INSTRUCTION))),
        )
        // Always close conversation BEFORE engine to avoid native leaks.
        val reply = eng.createConversation(conversationConfig).use { conversation ->
            val response: Message = conversation.sendMessage(contents)
            response.toString()
        }
        scheduleIdleUnloadLocked()
        reply
    }

    private fun ensureEngineLocked(): Engine {
        engine?.let { return it }
        val modelFile = downloader.installedModelFile()
            ?: throw IllegalStateException("Offline AI model pack is not installed yet.")
        val cachePath = downloader.cacheDirForRuntime().absolutePath

        // Try GPU vision first for speed; gracefully fall back to pure CPU if GPU driver rejects it.
        val created = runCatching {
            val cfg = EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = Backend.CPU(),
                visionBackend = Backend.GPU(),
                audioBackend = Backend.CPU(),
                cacheDir = cachePath,
                maxNumTokens = 2048,
            )
            Engine(cfg).also { it.initialize() }
        }.getOrElse {
            val cpuCfg = EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = Backend.CPU(),
                visionBackend = Backend.CPU(),
                audioBackend = Backend.CPU(),
                cacheDir = cachePath,
                maxNumTokens = 2048,
            )
            Engine(cpuCfg).also { it.initialize() }
        }

        engine = created
        _engineLoaded.value = true
        return created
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
        _engineLoaded.value = false
    }
}
