package dev.noloquideus.nothingplayer.equalizer

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.abs

/** Actual processor on arm64, not a simulator or an assertion on wall-clock speed. */
@RunWith(AndroidJUnit4::class)
class ImportedFirRealtimeIntegrationTest {
    @Test fun maxResampledStereoIrStreamsAndDrainsAt48k() = DspRuntimeStatusRegistry.offlineDiagnostics({}) {
        val rate = 48_000
        val block = 256
        val warmupBlocks = 128
        val measuredBlocks = 256
        val frames = (warmupBlocks + measuredBlocks) * block
        val impulse = ConvolutionImpulseResponse.perChannel(24_000, List(2) { channel ->
            FloatArray(ConvolutionWav.MAX_SOURCE_TAPS) { index ->
                ((index * 13 + channel * 7) % 103 - 51) * .000002f
            }
        })
        val prepared = ConvolutionWav.forPlayback(impulse, rate, 2)
        assertEquals(ConvolutionWav.MAX_RUNTIME_TAPS, prepared[0].size)
        val input = FloatArray(frames * 2) { i -> ((i * 17 + 3) % 91 - 45) * .006f }
        val blockInput = FloatArray(block * 2)
        val blockOutput = FloatArray(block * 2 + 128)
        val output = FloatArray(input.size)
        val times = LongArray(measuredBlocks)
        val engine = FirRealtimeDspEngine()
        try {
            val settings = EqualizerSettings(enabled = true, limiterEnabled = false,
                selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, externalImpulse = impulse)
            val prepStart = System.nanoTime()
            engine.configure(rate, 2)
            engine.setSettings(settings)
            val prepareMs = (System.nanoTime() - prepStart) / 1e6
            assertEquals(0, engine.latencySamples())
            assertEquals(0f, engine.preparedFirHeadroomDb(), 1e-6f)
            for (i in 0 until warmupBlocks + measuredBlocks) {
                val offset = i * block * 2
                input.copyInto(blockInput, 0, offset, offset + block * 2)
                blockOutput.fill(444f)
                val start = System.nanoTime()
                val written = engine.processInto(blockInput, blockOutput)
                val elapsed = System.nanoTime() - start
                if (i >= warmupBlocks) times[i - warmupBlocks] = elapsed
                assertEquals(block * 2, written)
                assertEquals(444f, blockOutput[written], 0f)
                blockOutput.copyInto(output, offset, 0, written)
            }
            // Include the complete finite tail; sample at the beginning, tier edges,
            // steady-state delayed input and the final output frame.
            val tail = engine.drain()
            val totalFrames = frames + prepared[0].size - 1
            assertEquals((totalFrames - frames) * 2, tail.size)
            assertTrue(engine.drain().isEmpty())
            val checks = intArrayOf(0, 1, 63, 64, 127, 128, 255, 256, 511, 2047, 2048,
                32767, 32768, 32769, frames / 2, frames - 1, frames, frames + 1,
                frames + 2048, totalFrames - 1)
            var maxError = 0.0
            for (frame in checks) for (channel in 0..1) {
                var expected = 0.0
                val first = maxOf(0, frame - prepared[channel].lastIndex)
                val last = minOf(frame, frames - 1)
                for (i in first..last) expected += input[i * 2 + channel].toDouble() * prepared[channel][frame - i]
                val actual = if (frame < frames) output[frame * 2 + channel] else tail[(frame - frames) * 2 + channel]
                maxError = maxOf(maxError, abs(expected - actual))
            }
            assertTrue("Direct-reference maximum error=$maxError", maxError < 1e-6)
            times.sort()
            fun at(fraction: Double) = times[((times.size - 1) * fraction).toInt()] / 1e6
            Log.i("ImportedFirBenchmark", String.format(Locale.US,
                "FIR 32768-tap stereo @48000Hz block=256 budget=5.333ms blocks=%d prepare=%.3fms p50=%.3fms p95=%.3fms max=%.3fms directError=%.9f",
                measuredBlocks, prepareMs, at(.50), at(.95), times.last() / 1e6, maxError))
            Unit
        } finally {
            engine.close()
        }
    }
}
