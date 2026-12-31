package com.cal.solve.ai

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.cal.solve.contracts.EphemeralAudioBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Strict RAM-only microphone capture using `AudioRecord` feeding directly into
 * [EphemeralAudioBuffer] (max 45 s of 16 kHz mono 16-bit PCM ≈ 1.44 MB).
 *
 * Privacy invariants:
 * - Never creates `.wav`, `.pcm`, `.m4a`, or temp cache files anywhere on storage.
 * - Zeroes read chunk arrays immediately on stop/cancel/error.
 * - Ownership of the returned buffer transfers to the parser, which wipes it in `finally`.
 */
class RamOnlyVoiceRecorder(
    private val scope: CoroutineScope,
    private val maxSeconds: Int = 45,
) {
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private var recordJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var activeBuffer: EphemeralAudioBuffer? = null

    @SuppressLint("MissingPermission")
    fun startRecording(onMaxDurationReached: () -> Unit): Result<Unit> {
        if (_isRecording.value) return Result.success(Unit)
        val sampleRate = EphemeralAudioBuffer.DEFAULT_SAMPLE_RATE_HZ
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            return Result.failure(IllegalStateException("Device microphone buffer unavailable."))
        }

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf * 2, 4096),
            )
        }.getOrElse { return Result.failure(it) }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return Result.failure(IllegalStateException("Could not initialize microphone."))
        }

        val buffer = EphemeralAudioBuffer(sampleRateHz = sampleRate, maxDurationSeconds = maxSeconds)
        audioRecord = recorder
        activeBuffer = buffer
        _elapsedSeconds.value = 0
        _amplitude.value = 0f
        _isRecording.value = true

        recorder.startRecording()
        val startMs = System.currentTimeMillis()
        recordJob = scope.launch(Dispatchers.IO) {
            val chunk = ByteArray(maxOf(minBuf, 2048))
            try {
                while (isActive && _isRecording.value) {
                    val read = recorder.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).toInt()
                        _elapsedSeconds.value = elapsedSec
                        _amplitude.value = computeNormalizedRms(chunk, read)
                        val appended = runCatching { buffer.appendPcm16(chunk, read) }
                        if (appended.isFailure || elapsedSec >= maxSeconds) {
                            _isRecording.value = false
                            onMaxDurationReached()
                            break
                        }
                    }
                }
            } finally {
                chunk.fill(0)
            }
        }
        return Result.success(Unit)
    }

    /**
     * Stops hardware recording and transfers ownership of the RAM-only buffer to caller.
     * Caller MUST wrap it in `.use { ... }` so it is wiped right after recognition.
     */
    fun stopAndTakeBuffer(): EphemeralAudioBuffer? {
        _isRecording.value = false
        recordJob?.cancel()
        recordJob = null
        releaseHardwareOnly()
        _amplitude.value = 0f
        val buf = activeBuffer
        activeBuffer = null
        return buf
    }

    /**
     * Immediately halts recording and zeroes all captured audio in memory.
     */
    fun cancelAndWipe() {
        _isRecording.value = false
        recordJob?.cancel()
        recordJob = null
        releaseHardwareOnly()
        activeBuffer?.wipe()
        activeBuffer = null
        _amplitude.value = 0f
        _elapsedSeconds.value = 0
    }

    private fun releaseHardwareOnly() {
        audioRecord?.let { rec ->
            runCatching {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) rec.stop()
            }
            runCatching { rec.release() }
        }
        audioRecord = null
    }

    private fun computeNormalizedRms(pcm16: ByteArray, length: Int): Float {
        var sumSq = 0.0
        var count = 0
        var i = 0
        while (i + 1 < length) {
            val lo = pcm16[i].toInt() and 0xFF
            val hi = pcm16[i + 1].toInt() shl 8
            val sample = (hi or lo).toShort().toDouble() / 32768.0
            sumSq += sample * sample
            count++
            i += 2
        }
        if (count == 0) return 0f
        return (sqrt(sumSq / count) * 3.5).toFloat().coerceIn(0f, 1f)
    }
}
