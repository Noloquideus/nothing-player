package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test


class DspAppliedLatencyTest {
    @Test
    fun firLatencyIsZeroWhenDisabled() {
        val engine = FirRealtimeDspEngine()
        try {
            engine.configure(48_000, 2)
            engine.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = true, gains = List(10) { if (it == 5) .5f else 0f }))
            assertTrue(engine.latencySamples() > 0)
            engine.setSettings(EqualizerSettings(enabled = false, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = true, gains = List(10) { if (it == 5) .5f else 0f }))
            assertEquals(0, engine.latencySamples())
        } finally {
            engine.close()
        }
    }


    @Test
    fun ffmpegLatencyFollowsAppliedLimiterAndBypass() {
        val engine = FfmpegNativeDspEngine()
        try {
            engine.configure(48_000, 2)
            engine.setSettings(EqualizerSettings(enabled = false, selectedEngine = AudioEngineType.FFMPEG_AUDIO_ENGINE, limiterEnabled = true))
            assertEquals(0, engine.latencySamples())
            engine.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FFMPEG_AUDIO_ENGINE, limiterEnabled = true, preampDb = 3f))
            val applied = engine.appliedSettingsSnapshot()
            assertEquals(applied.enabled && applied.limiterEnabled, engine.latencySamples() > 0)
            engine.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FFMPEG_AUDIO_ENGINE, limiterEnabled = false, preampDb = 3f))
            val afterToggle = engine.appliedSettingsSnapshot()
            assertEquals(afterToggle.enabled && afterToggle.limiterEnabled, engine.latencySamples() > 0)
        } finally {
            engine.close()
        }
    }


    @Test
    fun ffmpegRollbackKeepsAppliedFallbackUntilRebuildConfirms() {
        val engine = FfmpegNativeDspEngine()
        try {
            engine.configure(48_000, 2)
            val initial = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FFMPEG_AUDIO_ENGINE, limiterEnabled = false, preampDb = 0f)
            engine.setSettings(initial)
            val appliedBefore = engine.appliedSettingsSnapshot()
            val requested = initial.copy(limiterEnabled = true, preampDb = 6f, gains = List(10) { if (it == 2) .4f else 0f })
            engine.setSettings(requested)
            val processed = engine.process(FloatArray(64) { 0.25f })
            assertTrue(processed.isNotEmpty())
            val appliedAfter = engine.appliedSettingsSnapshot()
            if (!engine.configurationAccepted()) {
                assertEquals(appliedBefore.preampDb, appliedAfter.preampDb, 0f)
                assertEquals(appliedBefore.limiterEnabled, appliedAfter.limiterEnabled)
                assertEquals(appliedAfter.enabled && appliedAfter.limiterEnabled, engine.latencySamples() > 0)
            } else {
                assertEquals(requested.limiterEnabled, appliedAfter.limiterEnabled)
                assertEquals(requested.preampDb, appliedAfter.preampDb, 0f)
            }
            engine.setSettings(requested.copy(enabled = false))
            assertEquals(0, engine.latencySamples())
            assertFalse(engine.appliedSettingsSnapshot().enabled)
        } finally {
            engine.close()
        }
    }
}
