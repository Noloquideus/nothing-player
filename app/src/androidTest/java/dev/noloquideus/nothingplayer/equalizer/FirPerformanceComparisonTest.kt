package dev.noloquideus.nothingplayer.equalizer

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

/** Same sample, same handset, warmed implementations. Timings are observations, not flaky thresholds. */
@RunWith(AndroidJUnit4::class)
class FirPerformanceComparisonTest {
    @Test fun compareLongImpulseWithLegacyFft() {
        val random = Random(19)
        val impulse = FloatArray(32_768) { i ->
            if (i == 0) .6f else ((random.nextFloat() - .5f) * .001f * exp(-i / 9_000f))
        }
        val block = FloatArray(256 * 2) { (random.nextFloat() - .5f) * .25f }
        val legacy = LegacyFirFftConvolver(impulse, 2)
        val current = FirFftConvolver(impulse, 2)
        repeat(140) { legacy.process(block); current.process(block) }
        val oldTimes = LongArray(96)
        val newTimes = LongArray(96)
        var maximumError = 0f
        repeat(oldTimes.size) { i ->
            val oldStart = System.nanoTime()
            val before = legacy.process(block)
            oldTimes[i] = System.nanoTime() - oldStart
            val newStart = System.nanoTime()
            val after = current.process(block)
            newTimes[i] = System.nanoTime() - newStart
            for (sample in block.indices) maximumError = maxOf(maximumError, abs(before[sample] - after[sample]))
        }
        fun summary(times: LongArray): String {
            val sorted = times.sorted()
            fun at(fraction: Double) = sorted[((sorted.size - 1) * fraction).toInt()] / 1e6
            return "mean_ms=${times.average()/1e6}, p50_ms=${at(.5)}, p95_ms=${at(.95)}, max_ms=${sorted.last()/1e6}"
        }
        Log.i("FIRBenchmark", "32768 taps, stereo, 256-frame block, 48k equivalent, max error=$maximumError, legacy ${summary(oldTimes)}, partitioned ${summary(newTimes)}")
        assertTrue("Partitioned result differs from the original: $maximumError", maximumError < .00002f)
        assertTrue("Bounded transform size", current.largestFftSize <= 4096)
    }
}
