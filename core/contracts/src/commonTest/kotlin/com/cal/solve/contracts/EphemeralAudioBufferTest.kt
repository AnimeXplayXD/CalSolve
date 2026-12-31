package com.cal.solve.contracts

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class EphemeralAudioBufferTest {

    @Test
    fun bufferStoresReadsAndWipesCleanly() {
        val buf = EphemeralAudioBuffer(sampleRateHz = 16_000, maxDurationSeconds = 2)
        val sample = byteArrayOf(12, 34, 56, 78)
        buf.appendPcm16(sample)
        assertEquals(4, buf.sizeBytes)

        var leakedRef: ByteArray? = null
        buf.useSnapshot { bytes ->
            assertContentEquals(sample, bytes)
            leakedRef = bytes
        }
        // Snapshot copy is zeroed immediately upon exiting useSnapshot.
        assertContentEquals(byteArrayOf(0, 0, 0, 0), leakedRef)

        buf.close()
        assertTrue(buf.isWiped)
        assertEquals(0, buf.sizeBytes)
    }

    @Test
    fun writingAfterWipeThrows() {
        assertFailsWith<IllegalStateException> {
            val buf = EphemeralAudioBuffer(sampleRateHz = 16_000, maxDurationSeconds = 1)
            buf.close()
            buf.appendPcm16(byteArrayOf(1, 2))
        }
    }

    @Test
    fun exceedingMaxDurationThrows() {
        assertFailsWith<IllegalArgumentException> {
            val buf = EphemeralAudioBuffer(sampleRateHz = 10, maxDurationSeconds = 1) // 20 bytes max
            buf.appendPcm16(ByteArray(21) { 1 })
        }
    }
}
