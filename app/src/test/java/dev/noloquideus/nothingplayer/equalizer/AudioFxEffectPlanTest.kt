package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.*
import org.junit.Test

class AudioFxEffectPlanTest {
    private val flat = EqualizerSettings(limiterEnabled = false).withEngine(AudioEngineType.ANDROID_AUDIO_FX)

    @Test fun toneEffectsReachSystemBandsWithoutPreamp() {
        val bass = audioFxToneResponseDb(flat.copy(bassBoostDb = 6f, preampDb = 6f), 40f)
        assertTrue(bass > 4f)
        assertEquals(0f, audioFxToneResponseDb(flat.copy(preampDb = 6f), 40f), .02f)
        assertTrue(audioFxToneResponseDb(flat.copy(loudnessEnabled = true), 40f) > 1f)
        assertTrue(audioFxToneResponseDb(flat.copy(clarityEnabled = true), 3500f) > 2f)
    }

    @Test fun adaptiveBassOnlyChangesLowBand() {
        val plan = AudioFxDynamicsPlan.from(flat.copy(dynamicBassEnabled = true))
        assertTrue(plan.needed)
        assertEquals(3f, plan.bands[0].makeupDb, .001f)
        assertEquals(1.5f, plan.bands[0].ratio, .001f)
        assertEquals(1f, plan.bands[1].ratio, .001f)
        assertEquals(0f, plan.bands[1].makeupDb, .001f)
    }

    @Test fun compressorAndLimiterUseNativeSettings() {
        val settings = flat.copy(preampDb = -5f, compressorEnabled = true, compressorThresholdDb = -21f, compressorRatio = 4f, limiterEnabled = true)
        val plan = AudioFxDynamicsPlan.from(settings)
        assertTrue(plan.compressionEnabled)
        assertTrue(plan.limiterEnabled)
        assertEquals(-5f, plan.preampDb, .001f)
        assertTrue(plan.bands.all { it.thresholdDb == -21f && it.ratio == 4f })
        assertFalse(AudioFxDynamicsPlan.from(flat).needed)
    }
}
