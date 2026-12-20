package dev.noloquideus.nothingplayer.equalizer

import android.media.audiofx.Equalizer
data class AndroidAudioFxCapabilities(
    val supported: Boolean,
    val hasControl: Boolean,
    val centerFrequenciesHz: List<Int> = emptyList(),
    val minLevelDb: Float = 0f,
    val maxLevelDb: Float = 0f,
)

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
        if (audioSessionId <= 0) {
            release()
            DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.UNAVAILABLE, "No audio session")
            return
        }
        if (sessionId != audioSessionId || equalizer == null) {
            release()
            sessionId = audioSessionId
            equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
            if (equalizer == null) {
                sessionId = 0
                DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.ERROR, "Android Equalizer unavailable")
            }
        }
        apply(settings)
    }

    @Synchronized
    fun apply(settings: EqualizerSettings) {
        val effect = equalizer ?: return
        if (!settings.enabled || !settings.androidAudioFx) {
            runCatching { effect.enabled = false }
            release()
            return
        }
        val failed = runCatching {
            if (!effect.hasControl()) error("Android AudioFX has no control of this session")
            val bands = effect.numberOfBands.toInt().coerceAtLeast(0)
            val range = effect.bandLevelRange
            require(range.size >= 2 && range[0] <= range[1]) { "Invalid AudioFX band range" }
            for (band in 0 until bands) {
                val frequencyHz = effect.getCenterFreq(band.toShort()).toFloat() / 1_000f
                // Android AudioFX cannot represent preamp or filter shapes. Feed it
                // the same summed EQ curve, sampled at the device's actual bands.
                val gainDb = FrequencyResponseCalculator.responseDb(settings.copy(preampDb = 0f), frequencyHz)
                val millibels = (gainDb * 100f)
                    .coerceIn(range[0].toFloat(), range[1].toFloat())
                    .toInt()
                    .toShort()
                effect.setBandLevel(band.toShort(), millibels)
            }
            effect.enabled = true
            DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.ACTIVE, "System Equalizer active (${effect.numberOfBands} bands)")
        }.exceptionOrNull()
        if (failed != null) {
            // Some OEMs expose the class but reject control of the session.
            // Keep playback alive and leave the effect disabled in that case.
            runCatching { effect.enabled = false }
            release()
            DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.ERROR, failed.message ?: "System Equalizer rejected the session")
        }
    }

    @Synchronized
    fun release() {
        equalizer?.release()
        equalizer = null
        sessionId = 0
        DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.UNAVAILABLE, "System Equalizer released")
    }

    companion object {
        /** Queries the fixed-band capabilities exposed by this device. */
        fun queryCapabilities(audioSessionId: Int = 0): AndroidAudioFxCapabilities =
            runCatching {
                val effect = Equalizer(0, audioSessionId)
                try {
                    val range = effect.bandLevelRange
                    val bands = effect.numberOfBands.toInt().coerceAtLeast(0)
                    val frequencies = (0 until bands).mapNotNull { band ->
                        runCatching { (effect.getCenterFreq(band.toShort()) / 1_000).coerceAtLeast(1) }.getOrNull()
                    }
                    AndroidAudioFxCapabilities(
                        supported = bands > 0 && range.size >= 2,
                        hasControl = effect.hasControl(),
                        centerFrequenciesHz = frequencies,
                        minLevelDb = if (range.size >= 2) range[0] / 100f else 0f,
                        maxLevelDb = if (range.size >= 2) range[1] / 100f else 0f,
                    )
                } finally {
                    effect.release()
                }
            }.getOrElse {
                AndroidAudioFxCapabilities(supported = false, hasControl = false)
            }
    }
}
