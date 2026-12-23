package dev.noloquideus.nothingplayer.equalizer

class SotfNativeDspEngine : RealtimeDspEngine {
    override val name = "SotF DSP Engine"
    private var settings = EqualizerSettings()
    private var channels = 2
    private var rustHandle = 0L
    private var reportedFallback = false
    private var configurationError = false
    private var appliedSettings = EqualizerSettings()
    private val ownedEffects = EngineOwnedEffects(applyEqBands = true)
    override fun configurationAccepted(): Boolean = !configurationError
    @Synchronized override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels
        SotfRustNative.release(rustHandle)
        rustHandle = SotfRustNative.create(sampleRate, this.channels)
        reportedFallback = false
        ownedEffects.configure(sampleRate, this.channels)
        DspRuntimeStatusRegistry.update(
            AudioEngineType.SOTF_DSP_ENGINE,
            if (rustHandle != 0L) DspRuntimeState.ACTIVE else if (SotfRustNative.isLoaded()) DspRuntimeState.ERROR else DspRuntimeState.UNAVAILABLE,
            if (rustHandle != 0L) "Original SotF Rust plugins" else if (SotfRustNative.isLoaded()) "Rust engine initialization failed" else "Rust native library unavailable",
            this,
        )
        applySotfSettings(settings)
    }
    @Synchronized override fun setSettings(settings: EqualizerSettings) {
        applySotfSettings(settings)
        ownedEffects.setSettings(if (configurationError) appliedSettings else settings)
    }


    private fun applySotfSettings(next: EqualizerSettings) {
        this.settings = next
        if (rustHandle == 0L) return
        val gainOk = SotfRustNative.setGain(rustHandle, next.preampDb)
        val optionsOk = SotfRustNative.setOptions(rustHandle, next.limiterEnabled, next.stereoWidth, next.loudnessEnabled, next.compressorEnabled, next.compressorThresholdDb, next.compressorRatio, next.dynamicBassEnabled)
        val eqOk = configureRustEq(next)
        if (gainOk && optionsOk && eqOk) {
            appliedSettings = next
            configurationError = false
            reportedFallback = false
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ACTIVE, "Original SotF Rust plugins", this)
            return
        }
        configurationError = true
        reportedFallback = true
        this.settings = appliedSettings
        val gainRestored = SotfRustNative.setGain(rustHandle, appliedSettings.preampDb)
        val optionsRestored = SotfRustNative.setOptions(rustHandle, appliedSettings.limiterEnabled, appliedSettings.stereoWidth, appliedSettings.loudnessEnabled, appliedSettings.compressorEnabled, appliedSettings.compressorThresholdDb, appliedSettings.compressorRatio, appliedSettings.dynamicBassEnabled)
        val eqRestored = configureRustEq(appliedSettings)
        if (!gainRestored || !optionsRestored || !eqRestored) {
            SotfRustNative.release(rustHandle)
            rustHandle = 0L
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rollback failed; compatibility chain active", this)
            return
        }
        DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rejected the requested configuration", this)
    }


    private fun configureRustEq(source: EqualizerSettings): Boolean {
        if (rustHandle == 0L) return false
        val bands = FloatArray(source.gains.size * 5)
        for (index in source.gains.indices) {
            val base = index * 5
            bands[base] = source.frequenciesHz.getOrElse(index) { DEFAULT_FREQUENCIES_HZ.getOrElse(index) { 1_000f } }.coerceIn(20f, 20_000f)
            bands[base + 1] = source.gains[index] * 12f
            bands[base + 2] = source.q.getOrElse(index) { 1f }
            bands[base + 3] = source.filterTypes.getOrElse(index) { ParametricFilterType.BELL }.ordinal.toFloat()
            bands[base + 4] = if (source.bandEnabled.getOrElse(index) { true } && (source.gains[index] != 0f || source.filterTypes.getOrElse(index) { ParametricFilterType.BELL } != ParametricFilterType.BELL)) 1f else 0f
        }
        return SotfRustNative.setEq(rustHandle, bands, source.bassBoostDb, source.clarityEnabled)
    }
    @Synchronized override fun processInto(input: FloatArray, output: FloatArray): Int {
        if (rustHandle != 0L) {
            val written = SotfRustNative.processInto(rustHandle, input, output)
            if (written >= 0) {
                if (configurationError) {
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rejected the requested configuration", this)
                } else if (reportedFallback) {
                    reportedFallback = false
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ACTIVE, "Original SotF Rust plugins", this)
                }
                return written
            }
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.FALLBACK, "SotF-owned compatibility chain after Rust processing error", this)
        }
        if (rustHandle == 0L && !reportedFallback) {
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.FALLBACK, "SotF-owned compatibility chain; SotF Rust unavailable", this)
        }
        return ownedEffects.processInto(input, output)
    }


    @Synchronized override fun process(input: FloatArray): FloatArray {
        if (rustHandle != 0L) {
            SotfRustNative.process(rustHandle, input)?.let {
                if (configurationError) {
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rejected the requested configuration", this)
                    return it
                }
                if (reportedFallback) {
                    reportedFallback = false
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ACTIVE, "Original SotF Rust plugins", this)
                }
                return it
            }
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.FALLBACK, "SotF-owned compatibility chain after Rust processing error", this)
        }
        if (rustHandle == 0L && !reportedFallback) {
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.FALLBACK, "SotF-owned compatibility chain; SotF Rust unavailable", this)
        }
        return ownedEffects.process(input)
    }
    @Synchronized override fun drain(): FloatArray = if (rustHandle != 0L) floatArrayOf() else ownedEffects.drain()
    @Synchronized override fun latencySamples(): Int = if (rustHandle != 0L) 0 else ownedEffects.latencySamples()
    @Synchronized override fun gainReductionDb(): Float = if (rustHandle != 0L) Float.NaN else ownedEffects.gainReductionDb()
    @Synchronized override fun reset() { SotfRustNative.reset(rustHandle); ownedEffects.reset() }
    @Synchronized override fun close() {
        SotfRustNative.release(rustHandle)
        rustHandle = 0L
        reportedFallback = false
        configurationError = false
        DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.IDLE, "SotF engine released", this)
    }
}
