package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs


class FirRealtimeDspEngineTest {
    @Test
    fun identityFirReportsZeroLatencyAndEmptyDrain() {
        val engine = FirRealtimeDspEngine()
        try {
            engine.configure(48_000, 2)
            engine.setSettings(flat())
            assertEquals(0, engine.latencySamples())
            engine.process(FloatArray(64) { if (it == 0) 1f else 0f })
            assertTrue(engine.drain().isEmpty())
            assertTrue(engine.drain().isEmpty())
        } finally {
            engine.close()
        }
    }


    @Test
    fun declaredLatencyMatchesImpulsePeakForEachFirLength() {
        listOf(1, 2, 5, 8).forEach { activeBands ->
            val engine = FirRealtimeDspEngine()
            try {
                engine.configure(48_000, 2)
                engine.setSettings(boosted(activeBands))
                val latency = engine.latencySamples()
                val input = FloatArray(8_192) { index -> if (index == 0) 1f else 0f }
                val output = engine.process(input) + engine.drain()
                val peakFrame = peakFrame(output, 2)
                assertEquals("activeBands=$activeBands latency=$latency peak=$peakFrame", latency, peakFrame)
            } finally {
                engine.close()
            }
        }
    }


    @Test
    fun limiterAddsLookaheadToFirLatency() {
        val engine = FirRealtimeDspEngine()
        try {
            engine.configure(48_000, 2)
            engine.setSettings(boosted(1))
            val dry = engine.latencySamples()
            engine.setSettings(boosted(1).copy(limiterEnabled = true))
            val wet = engine.latencySamples()
            assertTrue(dry > 0)
            assertEquals(dry + 192, wet)
        } finally {
            engine.close()
        }
    }


    @Test
    fun drainReturnsConvolutionTailAfterImpulseInLastFrame() {
        val engine = FirRealtimeDspEngine()
        try {
            engine.configure(48_000, 2)
            engine.setSettings(boosted(1))
            val input = FloatArray(64) { index -> if (index == 62) 1f else 0f }
            val processed = engine.process(input)
            val tail = engine.drain()
            assertTrue("FIR drain dropped the convolution tail", tail.isNotEmpty())
            val combined = processed + tail
            val energy = combined.sumOf { (it * it).toDouble() }
            assertTrue("FIR impulse energy disappeared", energy > 0.01)
            assertTrue(engine.drain().isEmpty())
        } finally {
            engine.close()
        }
    }


    private fun flat() = EqualizerSettings(
        enabled = true,
        selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE,
        limiterEnabled = false,
    )


    private fun boosted(activeBands: Int) = flat().copy(
        gains = List(10) { index -> if (index < activeBands) .4f else 0f },
        bandEnabled = List(10) { index -> index < activeBands },
    )


    private fun peakFrame(samples: FloatArray, channels: Int): Int {
        var best = 0
        var peak = 0f
        val frames = samples.size / channels
        for (frame in 0 until frames) {
            val value = abs(samples[frame * channels])
            if (value > peak) {
                peak = value
                best = frame
            }
        }
        return best
    }
}
