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


    @Test
    fun nativeEnginesKeepEffectsAvailableWithoutNothingDspParametricFlag() {
        val ffmpeg = EqualizerSettings().withEngine(AudioEngineType.FFMPEG_AUDIO_ENGINE)
        val fir = EqualizerSettings().withEngine(AudioEngineType.FIR_CONVOLUTION_ENGINE)
        val faust = EqualizerSettings().withEngine(AudioEngineType.FAUST_DSP_ENGINE)
        val sotf = EqualizerSettings().withEngine(AudioEngineType.SOTF_DSP_ENGINE)

        assertEquals(true, ffmpeg.engineEffectsAvailable)
        assertEquals(true, fir.engineEffectsAvailable)
        assertEquals(true, faust.engineEffectsAvailable)
        assertEquals(true, sotf.engineEffectsAvailable)
        assertEquals(true, EqualizerSettings().withEngine(AudioEngineType.NOTHING_DSP).engineEffectsAvailable)
        assertEquals(false, EqualizerSettings().withEngine(AudioEngineType.ANDROID_AUDIO_FX).engineEffectsAvailable)
        assertEquals(true, AudioEngineType.FFMPEG_AUDIO_ENGINE.implemented)
        assertEquals(true, AudioEngineType.FIR_CONVOLUTION_ENGINE.implemented)
    }
}
