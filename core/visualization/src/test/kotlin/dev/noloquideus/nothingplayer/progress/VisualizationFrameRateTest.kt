package dev.noloquideus.nothingplayer.progress

import org.junit.Assert.*
import org.junit.Test

class VisualizationFrameRateTest {
    @Test fun supportsAndNormalizesRates() {
        assertEquals(listOf(15,30,60,120), VisualizationFrameRate.options)
        assertEquals(120, VisualizationFrameRate.normalize(120))
        assertEquals(30, VisualizationFrameRate.normalize(0))
        assertEquals(8_333_333L, VisualizationFrameRate.periodNanos(120))
    }

    @Test fun framePacingRespectsTargetAndDisplayRefresh() {
        fun sample(target: Int, display: Int): Int {
            val pacer = VisualizationFramePacer(target)
            return (0 until display * 2).count { pacer.accepts(it * 1_000_000_000L / display) }
        }
        assertEquals(240, sample(120,120))
        assertEquals(120, sample(120,60))
        assertEquals(120, sample(60,120))
        assertEquals(60, sample(30,120))
        assertEquals(30, sample(15,120))
        assertTrue(sample(120,144) in 240..241)
    }

    @Test fun skipsMissedFramesWithoutBursts() {
        val pacer = VisualizationFramePacer(120)
        assertTrue(pacer.accepts(0))
        assertFalse(pacer.accepts(1_000_000))
        assertTrue(pacer.accepts(500_000_000))
        assertFalse(pacer.accepts(500_000_001))
        assertTrue(pacer.accepts(508_333_333))
    }
}
