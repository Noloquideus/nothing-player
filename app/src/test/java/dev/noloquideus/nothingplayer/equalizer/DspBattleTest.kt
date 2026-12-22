package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class DspBattleTest {
    @Test fun matchingAttenuatesBothToSameMeasuredLoudness() {
        val a = BattleMeasurement(-14f, -1f)
        val b = BattleMeasurement(-19f, -2f)
        val gain = matchBattleLevels(a, b)
        assertEquals(-9f, gain.aDb, .0001f)
        assertEquals(-4f, gain.bDb, .0001f)
        assertEquals(a.lufs + gain.aDb, b.lufs + gain.bDb, .0001f)
    }

    @Test fun matchingRespectsPeakCeilingAndNeverBoostsQuietExcerpt() {
        val a = BattleMeasurement(-29f, -1f)
        val b = BattleMeasurement(-35f, -8f)
        val gain = matchBattleLevels(a, b)
        assertEquals(-6f, gain.aDb, .0001f)
        assertEquals(0f, gain.bDb, .0001f)
        assertTrue(a.truePeak + gain.aDb <= -3f)
        assertTrue(b.truePeak + gain.bDb <= -3f)

        val highPeak = BattleMeasurement(-30f, 4f)
        val other = BattleMeasurement(-20f, -1f)
        val limited = matchBattleLevels(highPeak, other)
        assertEquals(-7f, limited.aDb, .0001f)
        assertEquals(-17f, limited.bDb, .0001f)
        assertEquals(-3f, highPeak.truePeak + limited.aDb, .0001f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidMeasurementIsNotCompared() {
        matchBattleLevels(BattleMeasurement(Float.NaN, -1f), BattleMeasurement(-14f, -2f))
    }

    @Test fun blindScoreUsesHiddenAnswerAndNewRandomAssignment() {
        val session = BattleAbx(Random(17))
        val seen = mutableSetOf<BattleSide>()
        repeat(30) {
            val answer = session.unknown()
            seen += answer
            val choice = if (it % 2 == 0) answer else if (answer == BattleSide.A) BattleSide.B else BattleSide.A
            assertEquals(it % 2 == 0, session.guess(choice))
        }
        assertEquals(setOf(BattleSide.A, BattleSide.B), seen)
        assertEquals(30, session.total)
        assertEquals(15, session.correct)
    }

    @Test fun diagnosticEngineDoesNotReplacePlaybackState() {
        val type = AudioEngineType.NOTHING_DSP
        val before = DspRuntimeStatusRegistry.statuses.value
        val observed = mutableListOf<DspRuntimeStatus>()
        DspRuntimeStatusRegistry.offlineDiagnostics({ observed.add(it) }) {
            assertTrue(DspRuntimeStatusRegistry.isOfflineDiagnostic())
            DspRuntimeStatusRegistry.update(type, DspRuntimeState.FALLBACK, "preview error", Any())
        }
        assertFalse(DspRuntimeStatusRegistry.isOfflineDiagnostic())
        assertEquals(before, DspRuntimeStatusRegistry.statuses.value)
        assertEquals(DspRuntimeStatus(DspRuntimeState.FALLBACK, "preview error"), observed.single())
    }
}
