package dev.noloquideus.nothingplayer.equalizer

class FirRealtimeDspEngine : RealtimeDspEngine {
    override val name: String = "FIR / Convolution Engine"
    private var channels = 2
    private var taps = floatArrayOf(1f)
    @Volatile private var preparedFirReserveDb = 0f
    private var fftConvolver: FirFftConvolver? = null
    private var externalStage: ImportedFirStage? = null
    private var configuredImpulse: ConvolutionImpulseResponse? = null
    private var externalError: String? = null
    private var processScratch = FloatArray(0)
    private var settings = EqualizerSettings()
    private var sampleRate = 48_000
    private var designSignature: Int? = null
    private var drained = false
    private val ownedEffects = EngineOwnedEffects(applyEqBands = false)

    override fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels
        taps = FirDesigner.design(settings, this.sampleRate)
        updatePreparedHeadroom()
        fftConvolver = if (taps.size > 1) FirFftConvolver(taps, this.channels) else null
        designSignature = impulseSignature(settings, this.sampleRate)
        configureExternal()
        drained = false
        ownedEffects.configure(this.sampleRate, this.channels)
        publishStatus()
    }

    override fun setSettings(settings: EqualizerSettings) {
        val signature = impulseSignature(settings, sampleRate)
        this.settings = settings
        ownedEffects.setSettings(settings)
        val requestedImpulse = settings.externalImpulse.takeIf { settings.enabled }
        if (configuredImpulse !== requestedImpulse) configureExternal()
        publishStatus()
        if (signature == designSignature) return
        designSignature = signature
        taps = FirDesigner.design(settings, sampleRate)
        updatePreparedHeadroom()
        fftConvolver = if (taps.size > 1) FirFftConvolver(taps, channels) else null
        drained = false
    }

    @Synchronized override fun process(input: FloatArray): FloatArray {
        drained = false
        if (processScratch.size < input.size) {
            processScratch = FloatArray(input.size)
            DspPerformanceMonitor.recordAllocation()
        }
        processInto(input, processScratch)
        return processScratch.copyOf(input.size)
    }


    @Synchronized override fun processInto(input: FloatArray, output: FloatArray): Int {
        drained = false
        if (!settings.enabled) {
            input.copyInto(output)
            return input.size
        }
        require(input.size <= output.size && input.size % channels == 0)
        // Both convolution stages and their owned effects operate in-place in
        // the caller's PCM workspace. Its unused capacity is not audio.
        convolveInto(input, output)
        externalStage?.processInto(output, output, input.size)
        return ownedEffects.processInto(output, output, input.size)
    }


    @Synchronized override fun drain(): FloatArray {
        if (drained || !settings.enabled) return floatArrayOf()
        drained = true
        val tailFrames = (taps.size - 1).coerceAtLeast(0)
        val firTail = if (tailFrames == 0) floatArrayOf() else convolve(FloatArray(tailFrames * channels))
        val external = externalStage
        val convolvedTail = if (firTail.isEmpty()) firTail else external?.process(firTail) ?: firTail
        val firstTail = if (convolvedTail.isEmpty()) floatArrayOf() else ownedEffects.process(convolvedTail)
        val secondTail = if (external == null || external.tailFrames == 0) floatArrayOf()
            else ownedEffects.process(external.process(FloatArray(external.tailFrames * channels)))
        return firstTail + secondTail + ownedEffects.drain()
    }


    override fun latencySamples(): Int = if (!settings.enabled) 0 else ((taps.size - 1) / 2) + ownedEffects.latencySamples()
    override fun preparedFirHeadroomDb(): Float = preparedFirReserveDb
    override fun gainReductionDb(): Float = ownedEffects.gainReductionDb()
    override fun activeFilterCount(): Int = ownedEffects.activeFilters()


    override fun reset() {
        fftConvolver?.reset()
        externalStage?.reset()
        ownedEffects.reset()
        drained = false
    }


    private fun updatePreparedHeadroom() {
        // Bound for the installed, windowed EQ FIR. Imported taps from
        // ConvolutionWav.forPlayback are normalized after resampling to L1 <= 1,
        // so their attenuation cannot increase this worst-case amplitude gain.
        val bound = taps.sumOf { kotlin.math.abs(it.toDouble()) }
        preparedFirReserveDb = (20.0 * kotlin.math.log10(bound.coerceAtLeast(1.0))).toFloat()
    }

    private fun configureExternal() {
        configuredImpulse = settings.externalImpulse.takeIf { settings.enabled }
        externalError = null
        externalStage = configuredImpulse?.let { response ->
            runCatching { ImportedFirStage(ConvolutionWav.forPlayback(response, sampleRate, channels)) }
                .onFailure { externalError = it.message ?: "Impulse is incompatible with this output" }
                .getOrNull()
        }
        drained = false
    }

    private fun publishStatus() {
        val error = externalError
        val stage = externalStage
        val message = when {
            error != null -> "External impulse bypassed: $error"
            stage != null -> "External impulse active: ${sampleRate} Hz, ${stage.tailFrames + 1} taps"
            else -> "FIR convolution engine ready"
        }
        DspRuntimeStatusRegistry.update(
            AudioEngineType.FIR_CONVOLUTION_ENGINE,
            if (error == null) DspRuntimeState.ACTIVE else DspRuntimeState.FALLBACK, message, this,
        )
    }

    private fun convolve(input: FloatArray): FloatArray {
        if (taps.size == 1) return input
        val output = FloatArray(input.size)
        convolveInto(input, output)
        return output
    }

    private fun convolveInto(input: FloatArray, output: FloatArray) {
        val fft = fftConvolver
        if (fft == null) input.copyInto(output)
        else fft.processInto(input, output)
    }

    override fun close() {
        reset()
        DspRuntimeStatusRegistry.update(AudioEngineType.FIR_CONVOLUTION_ENGINE, DspRuntimeState.IDLE, "FIR engine released", this)
    }


    private fun impulseSignature(settings: EqualizerSettings, sampleRate: Int): Int {
        var hash = sampleRate
        hash = 31 * hash + settings.gains.hashCode()
        hash = 31 * hash + settings.frequenciesHz.hashCode()
        hash = 31 * hash + settings.q.hashCode()
        hash = 31 * hash + settings.filterTypes.hashCode()
        hash = 31 * hash + settings.bandEnabled.hashCode()
        return hash
    }
}
