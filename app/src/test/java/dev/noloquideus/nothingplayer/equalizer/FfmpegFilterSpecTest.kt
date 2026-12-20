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
}
