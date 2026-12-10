package dev.noloquideus.nothingplayer.equalizer

import android.media.audiofx.Equalizer

class EqualizerController {
    private var equalizer: Equalizer? = null
    private var sessionId = 0
    private var current = EqualizerSettings()

    @Synchronized fun attach(audioSessionId: Int, settings: EqualizerSettings) {
        if (audioSessionId <= 0) return
        if (sessionId != audioSessionId) {
            release()
            equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
            sessionId = audioSessionId
        }
        current = settings
        apply(settings)
    }

    @Synchronized fun apply(settings: EqualizerSettings) {
        current = settings
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = settings.enabled
            val bands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val sliderCount = settings.gains.size.coerceAtLeast(2)
            settings.gains.forEachIndexed { index, gain ->
                val band = ((index.toFloat() / (sliderCount - 1)) * (bands - 1)).toInt().coerceIn(0, bands - 1).toShort()
                val range = eq.bandLevelRange
                val level = (range[0] + (gain + 1f) / 2f * (range[1] - range[0])).toInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                eq.setBandLevel(band, level)
            }
        }
    }

    @Synchronized fun release() {
        equalizer?.release()
        equalizer = null
        sessionId = 0
    }
}
