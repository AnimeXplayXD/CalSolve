package com.cal.solve.ai

import com.cal.solve.contracts.EphemeralAudioBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PcmWavEncoderTest {

    @Test
    fun encodesValidRiffWaveHeaderAndWipesTempBuffer() {
        val pcm = byteArrayOf(10, 20, 30, 40, 50, 60)
        val audio = EphemeralAudioBuffer(sampleRateHz = 16_000, maxDurationSeconds = 2)
        audio.appendPcm16(pcm)

        var leakedWav: ByteArray? = null
        audio.use { buf ->
            PcmWavEncoder.useWavBytes(buf) { wav ->
                leakedWav = wav
                assertEquals(PcmWavEncoder.WAV_HEADER_BYTES + pcm.size, wav.size)
                assertEquals("RIFF", String(wav, 0, 4))
                assertEquals("WAVE", String(wav, 8, 4))
                assertEquals("fmt ", String(wav, 12, 4))
                assertEquals("data", String(wav, 36, 4))
                val sampleRate = ByteBuffer.wrap(wav, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
                val dataLen = ByteBuffer.wrap(wav, 40, 4).order(ByteOrder.LITTLE_ENDIAN).int
                assertEquals(16_000, sampleRate)
                assertEquals(pcm.size, dataLen)
            }
        }
        // Temporary WAV copy MUST be zeroed immediately upon exiting useWavBytes.
        assertArrayEquals(ByteArray(PcmWavEncoder.WAV_HEADER_BYTES + pcm.size), leakedWav)
    }
}
