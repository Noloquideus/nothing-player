package dev.noloquideus.nothingplayer.equalizer

import android.media.audiofx.Equalizer
data class AndroidAudioFxCapabilities(
    val supported: Boolean,
    val hasControl: Boolean,
    val centerFrequenciesHz: List<Int> = emptyList(),
    val minLevelDb: Float = 0f,
    val maxLevelDb: Float = 0f,
)


open class AndroidAudioFxController {
    private var equalizer: Equalizer? = null
    private var sessionId: Int = 0


    @Synchronized
    open fun attach(audioSessionId: Int, settings: EqualizerSettings, activate: Boolean = true): Boolean {
        if (!settings.enabled) return disableInstalledOrReport()
        if (audioSessionId <= 0) {
            release()
            DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.UNAVAILABLE, "No audio session")
            return false
        }
        if (sessionId != audioSessionId || equalizer == null) {
            release()
            sessionId = audioSessionId
            equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
            if (equalizer == null) {
                sessionId = 0
                DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.ERROR, "Android Equalizer unavailable")
                return false
            }
        }
        return apply(settings, activate)
    }


    @Synchronized
    open fun apply(settings: EqualizerSettings, activate: Boolean = true): Boolean {
        if (!settings.enabled) return disableInstalledOrReport()
        val effect = equalizer ?: return false
        if (!settings.androidAudioFx) {
            runCatching { effect.enabled = false }
            return false
        }
        val failed = runCatching {
            if (!effect.hasControl()) error("Android AudioFX has no control of this session")
            val bands = effect.numberOfBands.toInt().coerceAtLeast(0)
            val range = effect.bandLevelRange
            require(range.size >= 2 && range[0] <= range[1]) { "Invalid AudioFX band range" }
            for (band in 0 until bands) {
                val frequencyHz = effect.getCenterFreq(band.toShort()).toFloat() / 1_000f
                val gainDb = FrequencyResponseCalculator.responseDb(settings.copy(preampDb = 0f), frequencyHz)
                val millibels = (gainDb * 100f)
                    .coerceIn(range[0].toFloat(), range[1].toFloat())
                    .toInt()
                    .toShort()
                effect.setBandLevel(band.toShort(), millibels)
            }
            effect.enabled = activate
            if (activate && !effect.enabled) error("System Equalizer did not activate")
            if (activate) {
                DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.ACTIVE, "System Equalizer active (${effect.numberOfBands} bands)")
            } else {
                DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.FALLBACK, "System Equalizer prepared")
            }
        }.exceptionOrNull()
        if (failed != null) {
            runCatching { effect.enabled = false }
            release()
            DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.ERROR, failed.message ?: "System Equalizer rejected the session")
            return false
        }
        return true
    }


    @Synchronized
    protected open fun disableInstalledEffect(): Boolean {
        val effect = equalizer ?: return true
        return runCatching {
            effect.enabled = false
            !effect.enabled
        }.getOrDefault(false)
    }


    private fun disableInstalledOrReport(): Boolean {
        val disabled = disableInstalledEffect()
        if (!disabled) {
            DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.ERROR, "System Equalizer stayed enabled")
            return false
        }
        DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.UNAVAILABLE, "System Equalizer idle")
        return true
    }


    @Synchronized
    open fun release() {
        equalizer?.release()
        equalizer = null
        sessionId = 0
        DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.UNAVAILABLE, "System Equalizer released")
    }


    companion object {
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
