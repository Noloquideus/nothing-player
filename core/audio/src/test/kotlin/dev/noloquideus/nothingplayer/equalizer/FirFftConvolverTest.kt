package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertArrayEquals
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

    @Test fun fullRuntimeLengthStereoMatchesDirectConvolutionAndExactTail() {
        val taps = List(2) { channel -> FloatArray(ConvolutionWav.MAX_RUNTIME_TAPS) { index ->
            // Dense, deterministic, distinct filters including every boundary.
            ((index * 37 + channel * 11) % 101 - 50) * .000002f
        } }
        val frames = 273
        val signal = FloatArray(frames * 2) { i -> ((i * 13 + 19) % 57 - 28) * .015f }
        val totalFrames = frames + taps[0].size - 1
        val convolver = FirFftConvolver(taps)
        assertEquals(FirFftConvolver.MAX_PARTITION_FRAMES * 2, convolver.largestFftSize)
        val result = FloatArray(totalFrames * 2)
        val work = FloatArray(4097 * 2)
        val sizes = intArrayOf(1, 63, 64, 65, 17, 256, 511, 4097, 3, 1024)
        var cursor = 0
        var chunk = 0
        while (cursor < totalFrames) {
            val count = minOf(sizes[chunk++ % sizes.size], totalFrames - cursor)
            work.fill(999f)
            for (i in 0 until count * 2) work[i] = signal.getOrElse(cursor * 2 + i) { 0f }
            // No intermediate exact-shaped buffers, including in-place partial callbacks.
            assertEquals(count * 2, convolver.processInto(work, work, count * 2))
            work.copyInto(result, cursor * 2, 0, count * 2)
            if (count * 2 < work.size) assertEquals(999f, work[count * 2], 0f)
            cursor += count
        }
        var maximumError = 0.0
        for (frame in 0 until totalFrames) for (channel in 0..1) {
            var expected = 0.0
            val first = maxOf(0, frame - taps[channel].lastIndex)
            val last = minOf(frame, frames - 1)
            for (i in first..last) expected += signal[i * 2 + channel].toDouble() * taps[channel][frame - i]
            maximumError = maxOf(maximumError, kotlin.math.abs(expected - result[frame * 2 + channel]))
        }
        assertTrue("maximum direct reference error: $maximumError", maximumError < 1e-6)
        assertEquals(FirFftConvolver.MAX_PARTITION_FRAMES * 2, convolver.largestFftSize)
    }

    @Test fun splitAndContinuousInputAgreeAndFlushDiscardsEveryPendingTier() {
        val taps = FloatArray(8197) { i -> ((i * 23) % 47 - 23) * .00005f }
        val signal = FloatArray(1539) { i -> ((i * 13) % 31 - 15) * .01f }
        val one = FirFftConvolver(taps, 1)
        val split = FirFftConvolver(taps, 1)
        val expected = one.process(signal).copyOf()
        val actual = FloatArray(signal.size)
        var cursor = 0
        while (cursor < signal.size) {
            val count = minOf(1 + cursor % 127, signal.size - cursor)
            val piece = signal.copyOfRange(cursor, cursor + count)
            split.processInto(piece, piece)
            piece.copyInto(actual, cursor)
            cursor += count
        }
        assertArrayEquals(expected, actual, 1e-6f)
        // Both whole and partial FFT tiers contain history at this point.
        split.reset()
        val zeros = FloatArray(taps.size + 1024)
        assertTrue(split.process(zeros).all { kotlin.math.abs(it) < 1e-10f })
        // Reset back to a clean time origin, impulse response has no block delay.
        split.reset()
        val impulse = FloatArray(taps.size) { if (it == 0) 1f else 0f }
        assertArrayEquals(taps, split.process(impulse), 1e-6f)
    }

    @Test fun processIntoAcceptsEmptyAndShortUnequalChannelKernels() {
        val convolver = FirFftConvolver(listOf(floatArrayOf(.5f), floatArrayOf(.25f, -.125f)))
        assertEquals(0, convolver.processInto(floatArrayOf(), floatArrayOf()))
        val samples = floatArrayOf(1f, 1f, 0f, 0f, 0f, 0f)
        assertEquals(samples.size, convolver.processInto(samples, samples))
        assertArrayEquals(floatArrayOf(.5f, .25f, 0f, -.125f, 0f, 0f), samples, 1e-6f)
        assertEquals(0, convolver.largestFftSize)
    }

}
