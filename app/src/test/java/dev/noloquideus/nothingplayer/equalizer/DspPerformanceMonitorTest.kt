package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test


class DspPerformanceMonitorTest {
    @Before
    fun resetMonitor() {
        DspPerformanceMonitor.resetPeaks()
    }


    @Test
    fun processSnapshotReportsBudgetAndPercentiles() {
        repeat(32) { index ->
            DspPerformanceMonitor.recordProcess(
                sampleRate = 48_000,
                frames = 256,
                elapsedNs = (index + 1) * 100_000L,
                activeFilters = 3,
                fifoOccupancy = 12,
            )
            Thread.sleep(2)
        }
        val snapshot = DspPerformanceMonitor.snapshot.value
        assertTrue(snapshot.live)
        assertEquals(48_000, snapshot.sampleRate)
        assertEquals(256, snapshot.framesPerBlock)
        assertEquals(3, snapshot.activeFilters)
        assertEquals(12, snapshot.fifoOccupancy)
        assertTrue(snapshot.p50Ms > 0f)
        assertTrue(snapshot.p95Ms >= snapshot.p50Ms)
        assertTrue(snapshot.p99Ms >= snapshot.p95Ms)
        assertTrue(snapshot.maxProcessingMs >= snapshot.p99Ms)
    }
}
