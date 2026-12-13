package dev.noloquideus.nothingplayer.equalizer

import android.media.audiofx.Equalizer
import android.media.audiofx.DynamicsProcessing

class EqualizerController {
    private var equalizer: Equalizer? = null
    private var dynamics: DynamicsProcessing? = null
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
        runCatching {
            if (settings.parametric) {
                equalizer?.enabled = false
                applyParametric(settings)
            } else {
                dynamics?.enabled = false
                val eq = equalizer ?: return@runCatching
                eq.enabled = settings.enabled
                val bands = eq.numberOfBands.toInt().coerceAtLeast(1)
                val sliderCount = settings.gains.size.coerceAtLeast(2)
                settings.gains.forEachIndexed { index, gain ->
                    val band = ((index.toFloat() / (sliderCount - 1)) * (bands - 1)).toInt().coerceIn(0, bands - 1).toShort()
                    val range = eq.bandLevelRange
                    val level = (range[0] + (gain + settings.preampDb / 12f + 1f) / 2f * (range[1] - range[0])).toInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                    eq.setBandLevel(band, level)
                }
            }
        }
    }

    private fun applyParametric(settings: EqualizerSettings) {
        val dp = dynamics ?: run {
            val bands = settings.gains.size.coerceIn(3, 10)
            // Keep the limiter stage allocated so it can be toggled without
            // recreating the audio effect while a track is playing.
            val config = DynamicsProcessing.Config.Builder(2, 0, false, 0, false, 0, true, bands, true).build()
            DynamicsProcessing(0, sessionId, config).also { dynamics = it }
        }
        dp.enabled = settings.enabled
        val frequencies = settings.frequenciesHz.take(10)
        for (channel in 0 until dp.channelCount) {
            settings.gains.take(frequencies.size).forEachIndexed { index, gain ->
                val band = dp.getPostEqBandByChannelIndex(channel, index)
                band.setEnabled(settings.enabled)
                band.setCutoffFrequency(frequencies[index])
                // Android's DynamicsProcessing EqBand exposes cutoff/gain but
                // not Q on all API 33+ devices; the Q value is retained in the
                // settings and used by custom backends when available.
                band.setGain(gain * 12f + settings.preampDb)
            }
            val limiter = dp.getLimiterByChannelIndex(channel)
            limiter.setEnabled(settings.limiterEnabled)
            limiter.setThreshold(-1f)
            limiter.setRatio(20f)
            limiter.setAttackTime(5f)
            limiter.setReleaseTime(100f)
        }
    }

    @Synchronized fun release() {
        equalizer?.release()
        dynamics?.release()
        equalizer = null
        dynamics = null
        sessionId = 0
    }
}
