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
        val snapshot = awaitSnapshot { it.live && it.p50Ms > 0f && it.framesPerBlock == 256 }
        assertTrue(snapshot.live)
        assertEquals(48_000, snapshot.sampleRate)
        assertEquals(256, snapshot.framesPerBlock)
        assertEquals(3, snapshot.activeFilters)
        assertEquals(12, snapshot.fifoOccupancy)
        assertTrue(snapshot.p50Ms > 0f)
        assertTrue(snapshot.p95Ms >= snapshot.p50Ms)
        assertTrue(snapshot.p99Ms >= snapshot.p95Ms)
        assertTrue(snapshot.maxProcessingMs >= snapshot.p99Ms)
        assertEquals(0, snapshot.underruns)
    }


    @Test
    fun budgetOverrunIncreasesDeadlineMissesWithoutCountingUnderruns() {
        val budgetNs = 256L * 1_000_000_000L / 48_000L
        DspPerformanceMonitor.recordProcess(48_000, 256, budgetNs + 1_000_000L, 1, 0)
        val snapshot = awaitSnapshot { it.live && it.deadlineMisses >= 1 }
        assertTrue(snapshot.deadlineMisses >= 1)
        assertEquals(0, snapshot.underruns)
        DspPerformanceMonitor.recordUnderrun()
        val published = awaitSnapshot { it.live && it.underruns >= 1 && it.deadlineMisses >= 1 }
        assertTrue(published.underruns >= 1)
        assertTrue(published.deadlineMisses >= 1)
    }


    @Test
    fun stableStaysOffAfterASeriesOfDeadlineMissesEvenIfTheLastBlockIsShort() {
        val budgetNs = 256L * 1_000_000_000L / 48_000L
        repeat(16) {
            DspPerformanceMonitor.recordProcess(48_000, 256, budgetNs + 2_000_000L, 1, 0)
        }
        DspPerformanceMonitor.recordProcess(48_000, 256, 20_000L, 1, 0)
        val snapshot = awaitSnapshot { it.live && it.deadlineMisses >= 16 }
        assertTrue(snapshot.deadlineMisses >= 16)
        assertTrue(!snapshot.stable)
    }


    private fun awaitSnapshot(predicate: (DspPerformanceSnapshot) -> Boolean): DspPerformanceSnapshot {
        val deadline = System.currentTimeMillis() + 1_000
        var snapshot = DspPerformanceMonitor.snapshot.value
        while (System.currentTimeMillis() < deadline) {
            snapshot = DspPerformanceMonitor.snapshot.value
            if (predicate(snapshot)) return snapshot
            Thread.sleep(10)
        }
        return snapshot
    }
}
