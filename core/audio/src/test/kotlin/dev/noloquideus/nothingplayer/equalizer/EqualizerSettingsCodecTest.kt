package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EqualizerSettingsCodecTest {
    @Test
    fun roundTripPreservesAdvancedTrackSettings() {
        val source = EqualizerSettings(
            enabled = true, androidAudioFx = true, parametric = true,
            preset = EqualizerPreset.CUSTOM,
            gains = List(10) { (it - 4) / 10f },
            frequenciesHz = List(10) { 40f * (it + 1) },
            q = List(10) { .5f + it },
            filterTypes = List(10) { if (it % 2 == 0) ParametricFilterType.BELL else ParametricFilterType.LOW_SHELF },
            bandEnabled = List(10) { it % 2 == 0 },
            preampDb = 4f, bassBoostDb = 3f, loudnessEnabled = true, dynamicBassEnabled = true,
            clarityEnabled = true, compressorEnabled = true, compressorThresholdDb = -22f,
            compressorRatio = 4f, stereoWidth = 1.15f, limiterEnabled = false,
        )
        val decoded = EqualizerSettingsCodec.decode(EqualizerSettingsCodec.encode(source))
        assertEquals(source.enabled, decoded.enabled)
        assertEquals(source.androidAudioFx, decoded.androidAudioFx)
        assertEquals(source.filterTypes, decoded.filterTypes)
        assertEquals(source.bandEnabled, decoded.bandEnabled)
        assertEquals(source.preampDb, decoded.preampDb, 0.0001f)
        assertEquals(source.compressorThresholdDb, decoded.compressorThresholdDb, 0.0001f)
        assertTrue(source.gains.zip(decoded.gains).all { (a, b) -> kotlin.math.abs(a - b) < 0.0001f })
        assertTrue(source.frequenciesHz.zip(decoded.frequenciesHz).all { (a, b) -> kotlin.math.abs(a - b) < 0.0001f })
    }

    @Test
    fun legacyGainStringRemainsReadable() {
        val decoded = EqualizerSettingsCodec.decode("0,0.1,-0.2,0.3,0,0,0,0,0,1")
        assertEquals(.3f, decoded.gains[3])
        assertEquals(EqualizerSettings().preampDb, decoded.preampDb)
    }
}
