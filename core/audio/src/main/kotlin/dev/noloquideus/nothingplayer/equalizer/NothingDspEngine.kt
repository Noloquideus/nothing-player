package dev.noloquideus.nothingplayer.equalizer

class NothingDspEngine : RealtimeDspEngine {
    override val name: String = "Nothing DSP"
    private val ownedEffects = EngineOwnedEffects(applyEqBands = true)
    private var settings = EqualizerSettings()
    private var processScratch = FloatArray(0)


    override fun configure(sampleRate: Int, channels: Int) {
        ownedEffects.configure(sampleRate, channels)
        DspRuntimeStatusRegistry.update(AudioEngineType.NOTHING_DSP, DspRuntimeState.ACTIVE, "Nothing DSP ready", this)
    }


    override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        ownedEffects.setSettings(settings)
        DspRuntimeStatusRegistry.update(AudioEngineType.NOTHING_DSP, DspRuntimeState.ACTIVE, "Nothing DSP ready", this)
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
        if (!settings.enabled) {
            input.copyInto(output)
            return input.size
        }
        return ownedEffects.processInto(input, output)
    }


    override fun drain(): FloatArray = if (!settings.enabled) floatArrayOf() else ownedEffects.drain()


    override fun latencySamples(): Int = if (!settings.enabled) 0 else ownedEffects.latencySamples()


    override fun gainReductionDb(): Float = if (!settings.enabled) Float.NaN else ownedEffects.gainReductionDb()
    override fun activeFilterCount(): Int = if (!settings.enabled) 0 else ownedEffects.activeFilters()


    override fun reset() {
        ownedEffects.reset()
    }


    override fun close() {
        reset()
        DspRuntimeStatusRegistry.update(AudioEngineType.NOTHING_DSP, DspRuntimeState.IDLE, "Nothing DSP released", this)
    }
}
