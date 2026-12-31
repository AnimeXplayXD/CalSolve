package com.cal.solve.contracts

import kotlin.concurrent.Volatile

/**
 * Strict RAM-only container for one-time microphone PCM audio capture.
 *
 * Privacy contract:
 * 1. Audio bytes are NEVER written to disk, temp files, cache dirs, MediaStore, or logs.
 * 2. Capacity is bounded (default max ~60 s of 16 kHz mono 16-bit PCM = 1,920,000 bytes).
 * 3. Calling [close] (or [wipe]) zeroes the underlying backing array immediately.
 *    Always wrap capture + on-device inference inside `.use { ... }`.
 */
class EphemeralAudioBuffer(
    val sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ,
    val maxDurationSeconds: Int = DEFAULT_MAX_DURATION_SECONDS,
) : AutoCloseable {

    private val lock = PlatformLock()
    private val maxBytes: Int = sampleRateHz * BYTES_PER_SAMPLE_PCM16 * maxDurationSeconds
    private var buffer: ByteArray = ByteArray(0)
    private var length: Int = 0
    @Volatile
    private var wiped: Boolean = false

    val sizeBytes: Int
        get() = length

    val isWiped: Boolean
        get() = wiped

    fun appendPcm16(chunk: ByteArray, count: Int = chunk.size) = withPlatformLock(lock) {
        check(!wiped) { "Cannot write to a wiped EphemeralAudioBuffer" }
        require(count in 0..chunk.size) { "Invalid chunk count: $count" }
        if (count == 0) return@withPlatformLock

        val remaining = maxBytes - length
        require(count <= remaining) {
            "Audio recording exceeds maximum in-memory limit (${maxDurationSeconds}s)"
        }

        val needed = length + count
        if (needed > buffer.size) {
            val grown = ByteArray(maxOf(needed, minOf(maxBytes, maxOf(4096, buffer.size * 2))))
            buffer.copyInto(grown, destinationOffset = 0, startIndex = 0, endIndex = length)
            // Zero old buffer before releasing reference.
            buffer.fill(0)
            buffer = grown
        }
        chunk.copyInto(buffer, destinationOffset = length, startIndex = 0, endIndex = count)
        length = needed
    }

    /**
     * Grants temporary read-only slice access strictly inside [block], then caller should wipe/close.
     * Note: do NOT retain the passed array reference outside [block].
     */
    fun <T> useSnapshot(block: (pcmBytes: ByteArray) -> T): T = withPlatformLock(lock) {
        check(!wiped) { "Cannot read from a wiped EphemeralAudioBuffer" }
        val snapshot = buffer.copyOf(length)
        return@withPlatformLock try {
            block(snapshot)
        } finally {
            snapshot.fill(0)
        }
    }

    fun wipe() = withPlatformLock(lock) {
        buffer.fill(0)
        buffer = ByteArray(0)
        length = 0
        wiped = true
    }

    override fun close() {
        wipe()
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE_HZ = 16_000
        const val DEFAULT_MAX_DURATION_SECONDS = 60
        private const val BYTES_PER_SAMPLE_PCM16 = 2
    }
}
