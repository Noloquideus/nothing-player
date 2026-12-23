package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertTrue
import org.junit.Test

class FfmpegFilterSpecTest {
    @Test
    fun serializesFilterGraphUsingLibavfilterArgumentSyntax() {
        val spec = EqualizerSettings(
            enabled = true,
            gains = listOf(.25f),
            frequenciesHz = listOf(1_000f),
            q = listOf(1f),
            filterTypes = listOf(ParametricFilterType.BELL),
            bandEnabled = listOf(true),
        ).toFfmpegFilterSpec(2)

        assertTrue(spec.contains("equalizer(f=1000.0:width_type=q:width=1.0:g=3.0)"))
        assertTrue(spec.split(';').all { it.matches(Regex("[a-z0-9_]+\\(.*\\)")) })
    }


    @Test
    fun includesEngineEffectsWhenParametricFlagIsOff() {
        val spec = EqualizerSettings(
            enabled = true,
            parametric = false,
            selectedEngine = AudioEngineType.FFMPEG_AUDIO_ENGINE,
            bassBoostDb = 3f,
            dynamicBassEnabled = true,
            clarityEnabled = true,
            compressorEnabled = true,
            compressorThresholdDb = -18f,
            compressorRatio = 2f,
            stereoWidth = 1.2f,
            limiterEnabled = true,
            gains = listOf(.25f),
            frequenciesHz = listOf(1_000f),
            q = listOf(1f),
            filterTypes = listOf(ParametricFilterType.BELL),
            bandEnabled = listOf(true),
        ).toFfmpegFilterSpec(2)

        assertTrue(spec.contains("bass(g=3.0:f=120:p=1)"))
        assertTrue(spec.contains("adynamicequalizer("))
        assertTrue(spec.contains("treble(g=2.5:f=4000:p=1)"))
        assertTrue(spec.contains("acompressor("))
        assertTrue(spec.contains("extrastereo("))
        assertTrue(spec.contains("alimiter("))
    }


    @Test
    fun keepsGraphAliveWhenLoudnessOrNotchAreRequested() {
        val spec = EqualizerSettings(
            enabled = true,
            parametric = false,
            selectedEngine = AudioEngineType.FFMPEG_AUDIO_ENGINE,
            loudnessEnabled = true,
            gains = listOf(0f),
            frequenciesHz = listOf(1_000f),
            q = listOf(1f),
            filterTypes = listOf(ParametricFilterType.NOTCH),
            bandEnabled = listOf(true),
        ).toFfmpegFilterSpec(2)

        assertTrue(spec.contains("bandreject(f=1000.0:width_type=q:w=1.0)"))
        assertTrue(spec.contains("bass(g=3:f=100:p=1)"))
        assertTrue(spec.contains("treble(g=2:f=6000:p=1)"))
        assertTrue(spec.contains("aformat(sample_fmts=flt)"))
        assertTrue(spec.split(';').all { it.matches(Regex("[a-z0-9_]+\\(.*\\)")) })
    }


    @Test
    fun serializesQForPassShelfAndNotchFilters() {
        val spec = EqualizerSettings(
            enabled = true,
            gains = listOf(0f, 0f, .25f, .25f),
            frequenciesHz = listOf(80f, 12_000f, 120f, 8_000f),
            q = listOf(1.4f, 2.2f, .7f, 1.1f),
            filterTypes = listOf(
                ParametricFilterType.LOW_PASS,
                ParametricFilterType.HIGH_PASS,
                ParametricFilterType.LOW_SHELF,
                ParametricFilterType.HIGH_SHELF,
            ),
            bandEnabled = listOf(true, true, true, true),
        ).toFfmpegFilterSpec(2)

        assertTrue(spec.contains("lowpass(f=80.0:width_type=q:width=1.4)"))
        assertTrue(spec.contains("highpass(f=12000.0:width_type=q:width=2.2)"))
        assertTrue(spec.contains("bass(g=3.0:f=120.0:width_type=q:w=0.7)"))
        assertTrue(spec.contains("treble(g=3.0:f=8000.0:width_type=q:w=1.1)"))
    }
}
