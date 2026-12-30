package com.cal.solve.contracts

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EphemeralAudioBufferTest {

    @Test
    fun bufferStoresReadsAndWipesCleanly() {
        val buf = EphemeralAudioBuffer(sampleRateHz = 16_000, maxDurationSeconds = 2)
        val sample = byteArrayOf(12, 34, 56, 78)
        buf.appendPcm16(sample)
        assertEquals(4, buf.sizeBytes)

        var leakedRef: ByteArray? = null
        buf.useSnapshot { bytes ->
            assertArrayEquals(sample, bytes)
            leakedRef = bytes
        }
        // Snapshot copy is zeroed immediately upon exiting useSnapshot.
        assertArrayEquals(byteArrayOf(0, 0, 0, 0), leakedRef)

        buf.close()
        assertTrue(buf.isWiped)
        assertEquals(0, buf.sizeBytes)
    }

    @Test(expected = IllegalStateException::class)
    fun writingAfterWipeThrows() {
        val buf = EphemeralAudioBuffer(sampleRateHz = 16_000, maxDurationSeconds = 1)
        buf.close()
        buf.appendPcm16(byteArrayOf(1, 2))
    }

    @Test(expected = IllegalArgumentException::class)
    fun exceedingMaxDurationThrows() {
        val buf = EphemeralAudioBuffer(sampleRateHz = 10, maxDurationSeconds = 1) // 20 bytes max
        buf.appendPcm16(ByteArray(21) { 1 })
    }
}
