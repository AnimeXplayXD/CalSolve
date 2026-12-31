package com.cal.solve.contracts

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/**
 * Specification for a pinned, SHA-256-verified on-device AI model downloaded directly
 * from Hugging Face on first launch (keeping the GitHub Releases APK well under GitHub's 2 GiB cap).
 */
@Serializable
data class ModelPackSpec(
    val id: String,
    val displayName: String,
    val license: String,
    val huggingFaceRepo: String,
    val pinnedRevision: String,
    val fileName: String,
    val downloadUrl: String,
    val expectedSizeBytes: Long,
    val expectedSha256: String,
)

@Serializable
sealed interface ModelDownloadState {
    @Serializable
    data object NotInstalled : ModelDownloadState

    @Serializable
    data class Downloading(val bytesDownloaded: Long, val totalBytes: Long) : ModelDownloadState

    @Serializable
    data object VerifyingChecksum : ModelDownloadState

    @Serializable
    data class Ready(val localFilePath: String, val versionRevision: String) : ModelDownloadState

    @Serializable
    data class Failed(val message: String, val recoverable: Boolean) : ModelDownloadState
}

/**
 * Contract for the Milestone 4 on-device LiteRT-LM parser (e.g., Gemma 4 E2B).
 * Strictly translates images/ink/RAM-only audio into [ProblemIR] — never computes final answers.
 */
interface OnDeviceProblemParser {
    val modelState: StateFlow<ModelDownloadState>

    suspend fun parseImageToProblemIr(
        imageBytes: ByteArray,
        source: InputSource,
        mimeType: String = "image/png",
    ): ProblemIR

    suspend fun parseAudioToProblemIr(
        audioBuffer: EphemeralAudioBuffer,
    ): ProblemIR

    suspend fun parseTextToProblemIr(
        text: String,
        source: InputSource = InputSource.VOICE_WORD_PROBLEM,
    ): ProblemIR

    /**
     * Releases GPU/CPU weights to comply with Android 17 memory limits when idle.
     */
    suspend fun unloadIfIdle()
}
