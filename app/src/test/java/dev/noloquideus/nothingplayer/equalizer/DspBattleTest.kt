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

    @Test fun capturedSoundIsIndependentAndPreservesCustomSettings() {
        val mutableGains = MutableList(10) { 0f }
        val mutableEnabled = MutableList(10) { true }
        mutableGains[0] = .8f
        val source = EqualizerSettings(
            enabled = true, preset = EqualizerPreset.CUSTOM, gains = mutableGains,
            bandEnabled = mutableEnabled, preampDb = -3f, bassBoostDb = 4f,
            dynamicBassEnabled = true, compressorEnabled = true, limiterEnabled = true,
            stereoWidth = .9f,
        )
        val capture = BattleChoice.captured(source, "Saved sound")
        mutableGains[0] = -.5f
        mutableEnabled[0] = false
        val preserved = capture.settings(48_000)
        assertEquals(.8f, preserved.gains[0], .0001f)
        assertTrue(preserved.bandEnabled[0])
        assertEquals(-3f, preserved.preampDb, .0001f)
        assertEquals(4f, preserved.bassBoostDb, .0001f)
        assertTrue(preserved.dynamicBassEnabled && preserved.compressorEnabled && preserved.limiterEnabled)
        assertEquals(.9f, preserved.stereoWidth, .0001f)
    }

    @Test fun sameEngineEditAndBypassNeverMutateOriginalCapture() {
        val global = EqualizerSettings(enabled = true, gains = EqualizerPreset.BASS.defaultGains(), bassBoostDb = 3f)
        val a = BattleChoice.captured(global, "A")
        val b = a.edit { it.copy(bassBoostDb = 0f, clarityEnabled = true, limiterEnabled = false) }
        assertEquals(a.engine, b.engine)
        assertEquals(3f, a.settings(48_000).bassBoostDb, .0001f)
        assertEquals(0f, b.settings(48_000).bassBoostDb, .0001f)
        assertTrue(b.settings(48_000).clarityEnabled)
        assertFalse(a.settings(48_000).clarityEnabled)
        assertTrue(a.settings(48_000).limiterEnabled)
        assertFalse(b.settings(48_000).limiterEnabled)
        val dry = a.copy(enabled = false)
        assertFalse(dry.settings(48_000).enabled)
        assertEquals(a.settings(48_000), dry.copy(enabled = true).settings(48_000))
        assertEquals(3f, global.bassBoostDb, .0001f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun capturedSettingsCannotSilentlyDisableForUnsupportedBackendCapacity() {
        val snapshot = BattleChoice.captured(EqualizerSettings(enabled = true,
            gains = List(33) { .2f }, frequenciesHz = List(33) { 100f + it }, q = List(33) { 1f },
            filterTypes = List(33) { ParametricFilterType.BELL }, bandEnabled = List(33) { true }), "Large chain")
        snapshot.copy(engine = AudioEngineType.FAUST_DSP_ENGINE).settings(48_000)
    }

    @Test fun savedProfileCorrectionIsAppliedAtItsStoredStrength() {
        val source = AudioDeviceProfile("id", "Example", "wired", settings = EqualizerSettings(
            enabled = true, gains = EqualizerPreset.BASS.defaultGains(), preampDb = -4f,
        ), correctionStrength = .5f)
        val half = BattleChoice.deviceCorrection(source, AudioEngineType.FIR_CONVOLUTION_ENGINE).settings(48_000)
        assertEquals(AudioEngineType.FIR_CONVOLUTION_ENGINE, half.engine)
        assertEquals(.45f, half.gains[0], .0001f)
        assertEquals(-2f, half.preampDb, .0001f)
        assertFalse(half.limiterEnabled)
        assertFalse(BattleChoice.deviceCorrection(source.copy(correctionEnabled = false), half.engine).enabled)
    }

    @Test(expected = IllegalArgumentException::class)
    fun cannotCaptureSystemAudioFx() {
        BattleChoice.captured(EqualizerSettings(enabled = true).withEngine(AudioEngineType.ANDROID_AUDIO_FX), "Unsupported")
    }
}
