package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioEngineTypeTest {
    @Test
    fun legacyFlagsExposeTypedEngine() {
        assertEquals(AudioEngineType.ANDROID_AUDIO_FX, AudioEngineType.fromLegacy(androidAudioFx = true, parametric = false))
        assertEquals(AudioEngineType.NOTHING_DSP, AudioEngineType.fromLegacy(androidAudioFx = false, parametric = true))
    }

    @Test
    fun withEngineKeepsLegacyProcessorFlagsCompatible() {
        val settings = EqualizerSettings(androidAudioFx = true, parametric = false)

        val nothing = settings.withEngine(AudioEngineType.NOTHING_DSP)
        assertEquals(AudioEngineType.NOTHING_DSP, nothing.engine)
        assertEquals(true, nothing.parametric)

        val audioFx = nothing.withEngine(AudioEngineType.ANDROID_AUDIO_FX)
        assertEquals(AudioEngineType.ANDROID_AUDIO_FX, audioFx.engine)
        assertEquals(false, audioFx.parametric)
    }
}
