package dev.noloquideus.nothingplayer.performance

import org.junit.Assert.*
import org.junit.Test

class FrameTimingAccumulatorTest {
    @Test fun rollingPercentilesAndTotalPeaksAreDistinct() {
        val timing = FrameTimingAccumulator(4)
        listOf(100L, 10L, 20L, 30L, 40L).forEach {
            timing.record(it * 1_000_000, it >= 30)
        }
        val snapshot = timing.snapshot()
        assertEquals(5L, snapshot.frames)
        assertEquals(3L, snapshot.jankyFrames)
        assertEquals(60f, snapshot.jankPercent, .001f)
        assertEquals(100f, snapshot.maxFrameMs, .001f)
        assertEquals(20f, snapshot.p50Ms, .001f)
        assertEquals(40f, snapshot.p95Ms, .001f)
        assertEquals(listOf(10f, 20f, 30f, 40f), snapshot.recentMs)
    }

    @Test fun resetClearsCountersAndOldWindow() {
        val timing = FrameTimingAccumulator(3)
        timing.record(30_000_000, true)
        timing.reset()
        assertEquals(PerformanceMonitor.Snapshot(), timing.snapshot())
        timing.record(8_000_000, false)
        assertEquals(listOf(8f), timing.snapshot().recentMs)
        assertEquals(0f, timing.snapshot().jankPercent, .001f)
    }
}
