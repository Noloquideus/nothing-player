package dev.noloquideus.nothingplayer.dna

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.PI
import kotlin.math.sin

/** References generated with FFmpeg 9.1 ebur128, 48 kHz, 997 Hz, 0.1 peak, 5 s. */
@RunWith(AndroidJUnit4::class)
class NativeLoudnessMeterTest {
    @Test fun monoSineMatchesReference() {
        val result = measure(channels = 1)
        assertEquals(-23.0f, result.integratedLufs!!, 0.3f)
        assertEquals(-20.0f, result.truePeakDbtp!!, 0.3f)
        assertEquals(0.0f, result.loudnessRangeLu!!, 0.2f)
    }

    @Test fun antiphaseStereoIsMeasuredPerChannel() {
        val result = measure(channels = 2, invertRight = true)
        assertEquals(-20.0f, result.integratedLufs!!, 0.3f)
        assertEquals(-20.0f, result.truePeakDbtp!!, 0.3f)
        assertEquals(0.0f, result.loudnessRangeLu!!, 0.2f)
    }

    @Test fun silenceDoesNotBecomeFakeMinusSeventyLufs() {
        NativeLoudnessMeter(48_000, 1).use { meter ->
            repeat(48_000 * 4) { meter.accept(floatArrayOf(0f)) }
            val result = meter.finish()
            assertNull(result.integratedLufs)
            assertNull(result.truePeakDbtp)
        }
    }

    private fun measure(channels: Int, invertRight: Boolean = false): NativeLoudnessMeter.Result =
        NativeLoudnessMeter(48_000, channels).use { meter ->
            val frame = FloatArray(channels)
            repeat(48_000 * 5) { index ->
                val value = (0.1 * sin(2 * PI * 997 * index / 48_000)).toFloat()
                frame[0] = value
                if (channels == 2) frame[1] = if (invertRight) -value else value
                meter.accept(frame)
            }
            meter.finish()
        }
}
