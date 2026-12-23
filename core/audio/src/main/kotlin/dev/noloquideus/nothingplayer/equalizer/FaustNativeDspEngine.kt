package dev.noloquideus.nothingplayer.equalizer

import dev.noloquideus.nothingplayer.equalizer.faust.FaustNative

class FaustNativeDspEngine : RealtimeDspEngine {
    override val name = "FAUST DSP Engine"
    private var settings = EqualizerSettings()
    private var handle = 0L
    private var channels = 2
    private var configurationError = false
    private var processScratch = FloatArray(0)
    private val ownedEffects = EngineOwnedEffects(applyEqBands = true)
    override fun configurationAccepted(): Boolean = !configurationError
    override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels
        FaustNative.release(handle)
        handle = FaustNative.create(sampleRate)
        ownedEffects.configure(sampleRate, this.channels)
        DspRuntimeStatusRegistry.update(
            AudioEngineType.FAUST_DSP_ENGINE,
            if (handle != 0L) DspRuntimeState.ACTIVE else DspRuntimeState.FALLBACK,
            if (handle != 0L) "Faust DSP owns EQ, effects, preamp and limiter" else "Faust native library unavailable; Faust-owned compatibility chain active",
            this,
        )
    }
    override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        ownedEffects.setSettings(settings)
        FaustNative.setParameters(handle, settings.preampDb, settings.limiterEnabled)
        configurationError = handle != 0L && !FaustNative.setChain(handle, settings)
        if (configurationError) {
            DspRuntimeStatusRegistry.update(AudioEngineType.FAUST_DSP_ENGINE, DspRuntimeState.ERROR, "Faust rejected a chain longer than 32 bands", this)
        }
    }
    override fun process(input: FloatArray): FloatArray {
        if (processScratch.size < input.size) {
            processScratch = FloatArray(input.size)
            DspPerformanceMonitor.recordAllocation()
        }
        processInto(input, processScratch)
        return processScratch.copyOf(input.size)
    }


    override fun processInto(input: FloatArray, output: FloatArray): Int {
        val jniStarted = System.nanoTime()
        val written = FaustNative.processInto(handle, input, output, channels)
        DspPerformanceMonitor.recordJni(System.nanoTime() - jniStarted)
        if (written >= 0) return written
        if (handle != 0L) {
            DspRuntimeStatusRegistry.update(AudioEngineType.FAUST_DSP_ENGINE, DspRuntimeState.FALLBACK, "Faust processing failed; Faust-owned compatibility chain active", this)
        }
        return ownedEffects.processInto(input, output)
    }
    override fun drain(): FloatArray = FaustNative.drain(handle, channels) ?: ownedEffects.drain()
    override fun latencySamples(): Int = if (handle != 0L) FaustNative.latencySamples(handle) else ownedEffects.latencySamples()
    override fun gainReductionDb(): Float = if (handle != 0L) Float.NaN else ownedEffects.gainReductionDb()
    override fun reset() { ownedEffects.reset(); FaustNative.reset(handle) }
    override fun close() {
        reset()
        FaustNative.release(handle)
        handle = 0L
        DspRuntimeStatusRegistry.update(AudioEngineType.FAUST_DSP_ENGINE, DspRuntimeState.IDLE, "Native instance released", this)
    }
}
