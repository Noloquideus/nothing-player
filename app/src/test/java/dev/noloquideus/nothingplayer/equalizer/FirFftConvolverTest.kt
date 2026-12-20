package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Test

class FirFftConvolverTest {
    @Test fun matchesDirectConvolutionAcrossUnevenBlocks() {
        val taps = FloatArray(513) { index -> when (index) { 0 -> .75f; 1 -> .2f; 512 -> -.1f; else -> 0f } }
        val signal = FloatArray(1300) { index -> if (index % 97 == 0) .7f else (index % 11 - 5) * .03f }
        val convolver = FirFftConvolver(taps, 1)
        val actual = mutableListOf<Float>()
        var cursor = 0
        for (size in listOf(17, 200, 1, 512, 570)) {
            actual += convolver.process(signal.copyOfRange(cursor, cursor + size)).toList()
            cursor += size
        }
        for (i in signal.indices) {
            val expected = taps.indices.sumOf { tap -> if (tap <= i) taps[tap].toDouble() * signal[i - tap] else 0.0 }
            assertEquals("sample $i", expected, actual[i].toDouble(), 1e-5)
        }
    }

    @Test fun keepsChannelsSeparateAndResetsHistory() {
        val taps = FloatArray(513).also { it[0] = 1f; it[512] = .25f }
        val convolver = FirFftConvolver(taps, 2)
        val input = FloatArray(10_000)
        input[0] = 1f
        val first = convolver.process(input)
        assertEquals(1f, first[0], 1e-5f)
        assertEquals(.25f, first[512 * 2], 1e-5f)
        assertEquals(0f, first[512 * 2 + 1], 1e-5f)
        convolver.reset()
        val second = convolver.process(FloatArray(16))
        second.forEach { assertEquals(0f, it, 1e-5f) }
    }
}
