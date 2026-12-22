package dev.noloquideus.nothingplayer.equalizer

import android.media.audiofx.Equalizer
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AndroidAudioFxCapabilities(
    val supported: Boolean,
    val hasControl: Boolean,
    val centerFrequenciesHz: List<Int> = emptyList(),
    val minLevelDb: Float = 0f,
    val maxLevelDb: Float = 0f,
)


open class AndroidAudioFxController {
    private var equalizer: Equalizer? = null
    private var dynamics: DynamicsProcessing? = null
    private var dynamicsAttempted = false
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
                capabilitiesState.value = AndroidAudioFxCapabilities(false, false)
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
            disableInstalledEffect()
            return false
        }
        val failed = runCatching {
            if (!effect.hasControl()) error("Android AudioFX has no control of this session")
            val bands = effect.numberOfBands.toInt().coerceAtLeast(0)
            val range = effect.bandLevelRange
            capabilitiesState.value = readCapabilities(effect)
            require(range.size >= 2 && range[0] <= range[1]) { "Invalid AudioFX band range" }
            for (band in 0 until bands) {
                val frequencyHz = effect.getCenterFreq(band.toShort()).toFloat() / 1_000f
                val gainDb = audioFxToneResponseDb(settings, frequencyHz)
                val millibels = (gainDb * 100f)
                    .coerceIn(range[0].toFloat(), range[1].toFloat())
                    .toInt()
                    .toShort()
                effect.setBandLevel(band.toShort(), millibels)
            }
            val nativeDynamics = applyDynamics(settings, activate)
            effect.enabled = activate
            if (effect.enabled != activate) error("System Equalizer activation state was rejected")
            if (activate) {
                val requestedDynamics = AudioFxDynamicsPlan.from(settings).needed
                val status = if (requestedDynamics && !nativeDynamics) DspRuntimeState.FALLBACK else DspRuntimeState.ACTIVE
                val suffix = if (nativeDynamics && requestedDynamics) " + system dynamics" else if (requestedDynamics) "; dynamics unavailable" else ""
                DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, status, "System Equalizer active (${effect.numberOfBands} bands)$suffix")
            } else {
                DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.FALLBACK, "System Equalizer prepared")
            }
        }.exceptionOrNull()
        if (failed != null) {
            disableInstalledEffect()
            release()
            DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.ERROR, failed.message ?: "System Equalizer rejected the session")
            return false
        }
        return true
    }


    /** System-only processing, attached to exactly the same non-global audio session as EQ. */
    private fun applyDynamics(settings: EqualizerSettings, activate: Boolean): Boolean {
        if (!dynamicsAttempted) {
            dynamicsAttempted = true
            dynamics = runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_TIME_RESOLUTION, 2,
                    false, 0, true, 2, false, 0, true,
                ).build()
                DynamicsProcessing(0, sessionId, config)
            }.getOrNull()
            dynamicsState.value = if (dynamics != null) AudioFxDynamicsSupport.AVAILABLE else AudioFxDynamicsSupport.UNAVAILABLE
        }
        val effect = dynamics ?: return false
        val plan = AudioFxDynamicsPlan.from(settings)
        return runCatching {
            check(effect.hasControl()) { "System dynamics has no control of this session" }
            effect.setInputGainAllChannelsTo(plan.preampDb)
            val mbc = DynamicsProcessing.Mbc(true, plan.compressionEnabled, 2)
            plan.bands.forEachIndexed { index, band ->
                mbc.setBand(index, DynamicsProcessing.MbcBand(
                    true, band.cutoffHz, 20f, 150f, band.ratio, band.thresholdDb,
                    6f, -90f, 1f, 0f, band.makeupDb,
                ))
            }
            effect.setMbcAllChannelsTo(mbc)
            effect.setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, plan.limiterEnabled, 0, 1f, 100f, 100f, -1f, 0f))
            val enabled = activate && plan.needed
            effect.enabled = enabled
            check(effect.enabled == enabled) { "System dynamics activation state was rejected" }
            dynamicsState.value = AudioFxDynamicsSupport.AVAILABLE
            true
        }.getOrElse {
            // Do not hand PCM to a software engine with an enabled system effect.
            check(disableEffect(effect)) { "System dynamics failed to disarm" }
            runCatching { effect.release() }
            dynamics = null
            dynamicsState.value = AudioFxDynamicsSupport.UNAVAILABLE
            false
        }
    }

    private fun disableEffect(effect: AudioEffect?): Boolean = effect == null || runCatching {
        effect.enabled = false
        !effect.enabled
    }.getOrDefault(false)

    @Synchronized
    protected open fun disableInstalledEffect(): Boolean {
        val eqDisabled = disableEffect(equalizer)
        val dynamicsDisabled = disableEffect(dynamics)
        return eqDisabled && dynamicsDisabled
    }


    private fun disableInstalledOrReport(): Boolean {
        val disabled = disableInstalledEffect()
        if (!disabled) {
            DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.ERROR, "System audio effect stayed enabled")
            return false
        }
        DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.UNAVAILABLE, "System Equalizer idle")
        return true
    }


    @Synchronized
    open fun release() {
        runCatching { dynamics?.release() }
        dynamics = null
        dynamicsAttempted = false
        runCatching { equalizer?.release() }
        equalizer = null
        dynamicsState.value = advertisedSupport
        capabilitiesState.value = null
        sessionId = 0
        DspRuntimeStatusRegistry.update(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.UNAVAILABLE, "System Equalizer released")
    }


    companion object {
        private val advertisedSupport = advertisedDynamicsSupport()
        private val dynamicsState = MutableStateFlow(advertisedSupport)
        val dynamicsSupport = dynamicsState.asStateFlow()
        private val capabilitiesState = MutableStateFlow<AndroidAudioFxCapabilities?>(null)
        val sessionCapabilities = capabilitiesState.asStateFlow()

        private fun advertisedDynamicsSupport(): AudioFxDynamicsSupport = runCatching {
            if (AudioEffect.queryEffects().orEmpty().any { it.type == AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING }) AudioFxDynamicsSupport.AVAILABLE else AudioFxDynamicsSupport.UNAVAILABLE
        }.getOrDefault(AudioFxDynamicsSupport.UNAVAILABLE)

        private fun readCapabilities(effect: Equalizer): AndroidAudioFxCapabilities {
            val range = effect.bandLevelRange
            val bands = effect.numberOfBands.toInt().coerceAtLeast(0)
            val frequencies = (0 until bands).mapNotNull { band ->
                runCatching { (effect.getCenterFreq(band.toShort()) / 1_000).coerceAtLeast(1) }.getOrNull()
            }
            return AndroidAudioFxCapabilities(
                supported = bands > 0 && range.size >= 2,
                hasControl = effect.hasControl(),
                centerFrequenciesHz = frequencies,
                minLevelDb = if (range.size >= 2) range[0] / 100f else 0f,
                maxLevelDb = if (range.size >= 2) range[1] / 100f else 0f,
            )
        }
    }
}
