package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test


class PcmFifoCapacityTest {
    @Test
    fun rejectsWritesPastTheConfiguredCapacity() {
        val fifo = PcmFifo(4, 8)
        assertTrue(fifo.write(FloatArray(6) { it.toFloat() }))
        assertFalse(fifo.write(FloatArray(4) { 9f }))
        assertEquals(6, fifo.available())
        assertEquals(0f, fifo.read(1)[0], 0f)
    }
}
