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


    @Test
    fun failedWriteKeepsEarlierSamplesInOrder() {
        val fifo = PcmFifo(4, 8)
        assertTrue(fifo.write(floatArrayOf(1f, 2f, 3f, 4f, 5f)))
        assertFalse(fifo.write(floatArrayOf(6f, 7f, 8f, 9f)))
        val leftover = fifo.drain()
        assertEquals(5, leftover.size)
        assertEquals(1f, leftover[0], 0f)
        assertEquals(5f, leftover[4], 0f)
    }


    @Test
    fun writeFromKeepsThePrefixThatFitsAndReadIntoHonorsOffset() {
        val fifo = PcmFifo(4, 8)
        assertEquals(8, fifo.writeFrom(floatArrayOf(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f), 9))
        assertEquals(0, fifo.writeFrom(floatArrayOf(9f), 1))
        val dest = FloatArray(6)
        assertEquals(3, fifo.readInto(dest, 2, 3))
        assertEquals(1f, dest[2], 0f)
        assertEquals(3f, dest[4], 0f)
        assertEquals(5, fifo.available())
    }
}
