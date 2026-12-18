package dev.noloquideus.nothingplayer.equalizer

import android.media.audiofx.Equalizer
import kotlin.math.ln

/**
 * Owns the platform equalizer for the current ExoPlayer audio session.
 *
 * Android's Equalizer exposes a device-dependent number of fixed bands, so
 * the app's parametric curve is sampled in logarithmic frequency space and
 * mapped to those bands. Unsupported filter shapes and preamp are deliberately
 * not emulated here; the in-process DSP is bypassed while this engine is active.
 */
class AndroidAudioFxController {
    private var equalizer: Equalizer? = null
    private var sessionId: Int = 0

    @Synchronized
    fun attach(audioSessionId: Int, settings: EqualizerSettings) {
        if (audioSessionId <= 0) return
        if (sessionId != audioSessionId) {
            release()
            sessionId = audioSessionId
            equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        }
        apply(settings)
    }

    @Synchronized
    fun apply(settings: EqualizerSettings) {
        val effect = equalizer ?: return
        runCatching {
            if (!settings.enabled || !settings.androidAudioFx || !effect.hasControl()) {
                effect.enabled = false
                return
            }
            val bands = effect.numberOfBands.toInt()
            val range = effect.bandLevelRange
            for (band in 0 until bands) {
                val frequencyHz = effect.getCenterFreq(band.toShort()).toFloat() / 1_000f
                val gainDb = sampleGainDb(settings, frequencyHz)
                val millibels = (gainDb * 100f)
                    .coerceIn(range[0].toFloat(), range[1].toFloat())
                    .toInt()
                    .toShort()
                effect.setBandLevel(band.toShort(), millibels)
            }
            effect.enabled = true
        }.onFailure {
            // Some OEMs expose the class but reject control of the session.
            // Keep playback alive and leave the effect disabled in that case.
            runCatching { effect.enabled = false }
        }
    }

    @Synchronized
    fun release() {
        equalizer?.release()
        equalizer = null
        sessionId = 0
    }

    private fun sampleGainDb(settings: EqualizerSettings, frequencyHz: Float): Float {
        val frequencies = settings.frequenciesHz
        val gains = settings.gains
        if (frequencies.isEmpty() || gains.isEmpty()) return 0f
        val points = frequencies.indices
            .filter { it < gains.size && settings.bandEnabled.getOrElse(it) { true } }
            .sortedBy { frequencies[it] }
        if (points.isEmpty()) return 0f
        if (points.size == 1) return gains[points.single()] * 12f
        val target = ln(frequencyHz.coerceAtLeast(20f))
        val first = points.first()
        val last = points.last()
        if (frequencyHz <= frequencies[first]) return gains[first] * 12f
        if (frequencyHz >= frequencies[last]) return gains[last] * 12f
        for (pair in points.zipWithNext()) {
            val left = pair.first
            val right = pair.second
            if (frequencyHz <= frequencies[right]) {
                val leftX = ln(frequencies[left].coerceAtLeast(20f))
                val rightX = ln(frequencies[right].coerceAtLeast(20f))
                val t = ((target - leftX) / (rightX - leftX)).coerceIn(0f, 1f)
                return (gains[left] + (gains[right] - gains[left]) * t) * 12f
            }
        }
        return gains[last] * 12f
    }
}
