package com.cal.solve.ai

import android.content.Context
import android.os.StatFs
import com.cal.solve.contracts.ModelDownloadState
import com.cal.solve.contracts.ModelPackSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

/**
 * Resumable, SHA-256-verified Hugging Face model downloader writing strictly into
 * app-private internal storage (`context.filesDir/models/`).
 *
 * Keeps the GitHub Releases APK tiny (well below GitHub's 2 GiB per-file limit)
 * with zero custom backend server required.
 */
class ModelPackDownloader(
    private val context: Context,
    private val scope: CoroutineScope,
    val spec: ModelPackSpec = GemmaModelSpecs.GEMMA_4_E2B_IT,
) {
    private val modelsDir = File(context.filesDir, "models")
    private val finalFile = File(modelsDir, spec.fileName)
    private val partFile = File(modelsDir, "${spec.fileName}.part")

    private val _state = MutableStateFlow<ModelDownloadState>(ModelDownloadState.NotInstalled)
    val state: StateFlow<ModelDownloadState> = _state.asStateFlow()

    @Volatile
    private var downloadJob: Job? = null

    init {
        refreshInstalledState()
    }

    fun installedModelFile(): File? =
        if (finalFile.exists() && finalFile.length() == spec.expectedSizeBytes) finalFile else null

    fun partialBytesOnDisk(): Long = if (partFile.exists()) partFile.length() else 0L

    fun cacheDirForRuntime(): File = File(context.filesDir, "models_cache").apply { mkdirs() }

    fun refreshInstalledState() {
        val current = downloadJob
        if (current != null && current.isActive) return
        _state.value = if (finalFile.exists() && finalFile.length() == spec.expectedSizeBytes) {
            ModelDownloadState.Ready(finalFile.absolutePath, spec.pinnedRevision)
        } else {
            ModelDownloadState.NotInstalled
        }
    }

    fun startDownload() {
        if (downloadJob?.isActive == true) return
        if (installedModelFile() != null) {
            _state.value = ModelDownloadState.Ready(finalFile.absolutePath, spec.pinnedRevision)
            return
        }

        downloadJob = scope.launch(Dispatchers.IO) {
            runCatching {
                modelsDir.mkdirs()
                val existing = if (partFile.exists()) partFile.length() else 0L
                val neededBytes = (spec.expectedSizeBytes - existing).coerceAtLeast(0L) + EXTRA_HEADROOM_BYTES
                val available = StatFs(modelsDir.absolutePath).availableBytes
                if (available < neededBytes) {
                    val needGb = "%.2f".format(neededBytes / (1024.0 * 1024.0 * 1024.0))
                    val availGb = "%.2f".format(available / (1024.0 * 1024.0 * 1024.0))
                    throw IllegalStateException("Need at least $needGb GB free (found $availGb GB).")
                }

                // Follow up to 5 redirects cleanly (HF resolves via signed CDN URL)
                val conn = openConnectionWithRedirects(spec.downloadUrl, existing)
                try {
                    val code = conn.responseCode
                    val resuming = code == HttpURLConnection.HTTP_PARTIAL && existing > 0L
                    if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                        throw IllegalStateException("Download failed (HTTP $code). Check connection and retry.")
                    }

                    var downloaded = if (resuming) existing else 0L
                    _state.value = ModelDownloadState.Downloading(downloaded, spec.expectedSizeBytes)

                    conn.inputStream.use { input ->
                        FileOutputStream(partFile, resuming).use { output ->
                            val buf = ByteArray(64 * 1024)
                            var lastEmitMs = 0L
                            while (isActive) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 150L || downloaded >= spec.expectedSizeBytes) {
                                    lastEmitMs = now
                                    _state.value = ModelDownloadState.Downloading(downloaded, spec.expectedSizeBytes)
                                }
                            }
                            output.fd.sync()
                        }
                    }

                    if (!isActive) throw CancellationException("Paused by user")
                } finally {
                    conn.disconnect()
                }

                if (partFile.length() != spec.expectedSizeBytes) {
                    throw IllegalStateException(
                        "Incomplete download (${partFile.length()} / ${spec.expectedSizeBytes} bytes). Tap Resume to continue.",
                    )
                }

                _state.value = ModelDownloadState.VerifyingChecksum
                val actualSha = computeSha256(partFile)
                if (!actualSha.equals(spec.expectedSha256, ignoreCase = true)) {
                    partFile.delete()
                    throw IllegalStateException("SHA-256 verification failed. Partial file removed — please retry.")
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    throw IllegalStateException("Could not finalize verified model file in app storage.")
                }
                _state.value = ModelDownloadState.Ready(finalFile.absolutePath, spec.pinnedRevision)
            }.onFailure { err ->
                if (err is CancellationException) {
                    _state.value = ModelDownloadState.NotInstalled
                } else {
                    _state.value = ModelDownloadState.Failed(
                        message = err.message ?: "Download failed.",
                        recoverable = true,
                    )
                }
            }
        }
    }

    fun pauseDownload() {
        downloadJob?.cancel()
        downloadJob = null
        refreshInstalledState()
    }

    fun deletePack() {
        downloadJob?.cancel()
        downloadJob = null
        partFile.delete()
        finalFile.delete()
        File(context.filesDir, "models_cache").deleteRecursively()
        _state.value = ModelDownloadState.NotInstalled
    }

    private fun openConnectionWithRedirects(startUrl: String, resumeOffset: Long): HttpURLConnection {
        var currentUrl = startUrl
        repeat(6) {
            val conn = (URI(currentUrl).toURL().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                if (resumeOffset > 0L) {
                    setRequestProperty("Range", "bytes=$resumeOffset-")
                }
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect missing Location header.")
                currentUrl = URI(currentUrl).resolve(loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading model pack.")
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(128 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val EXTRA_HEADROOM_BYTES = 256L * 1024L * 1024L
    }
}
