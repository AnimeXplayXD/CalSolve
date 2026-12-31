package com.cal.solve.ai

import com.cal.solve.contracts.EphemeralAudioBuffer
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin in-memory RIFF/WAVE encoder wrapping 16-bit mono PCM bytes from
 * [EphemeralAudioBuffer] so LiteRT-LM `Content.AudioBytes` receives a valid WAV container
 * with ZERO temporary files written to disk.
 *
 * Privacy invariant: the temporary WAV array is deterministically zeroed in `finally`.
 */
object PcmWavEncoder {

    const val WAV_HEADER_BYTES = 44

    inline fun <T> useWavBytes(
        audioBuffer: EphemeralAudioBuffer,
        block: (wavBytes: ByteArray) -> T,
    ): T {
        val wav = encodeSnapshot(audioBuffer)
        return try {
            block(wav)
        } finally {
            wav.fill(0)
        }
    }

    @PublishedApi
    internal fun encodeSnapshot(audioBuffer: EphemeralAudioBuffer): ByteArray =
        audioBuffer.useSnapshot { pcmBytes ->
            wrapPcm16Mono(pcmBytes, audioBuffer.sampleRateHz)
        }

    internal fun wrapPcm16Mono(pcmBytes: ByteArray, sampleRateHz: Int): ByteArray {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRateHz * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val dataSize = pcmBytes.size
        val chunkSize = 36 + dataSize

        val out = ByteArray(WAV_HEADER_BYTES + dataSize)
        val header = ByteBuffer.wrap(out, 0, WAV_HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        header.put('R'.code.toByte())
        header.put('I'.code.toByte())
        header.put('F'.code.toByte())
        header.put('F'.code.toByte())
        header.putInt(chunkSize)
        header.put('W'.code.toByte())
        header.put('A'.code.toByte())
        header.put('V'.code.toByte())
        header.put('E'.code.toByte())
        header.put('f'.code.toByte())
        header.put('m'.code.toByte())
        header.put('t'.code.toByte())
        header.put(' '.code.toByte())
        header.putInt(16) // PCM fmt chunk size
        header.putShort(1) // PCM linear quantization
        header.putShort(channels.toShort())
        header.putInt(sampleRateHz)
        header.putInt(byteRate)
        header.putShort(blockAlign.toShort())
        header.putShort(bitsPerSample.toShort())
        header.put('d'.code.toByte())
        header.put('a'.code.toByte())
        header.put('t'.code.toByte())
        header.put('a'.code.toByte())
        header.putInt(dataSize)
        pcmBytes.copyInto(out, destinationOffset = WAV_HEADER_BYTES)
        return out
    }
}
