package dev.noloquideus.nothingplayer.equalizer

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow


internal class EngineOwnedEffects(
    private val applyEqBands: Boolean,
) {
    private var sampleRate = 48_000
    private var channels = 2
    private var settings = EqualizerSettings()
    private var filters = emptyArray<Array<OwnedBiquad>>()
    private var filterKey: Int? = null
    private var compressorEnvelope = 0f
    private var compressorGain = 1f
    private var limiterGain = 1f
    private var dynamicBassEnvelope = 0f
    private var dynamicBassState = FloatArray(0)
    private var limiterDelay = emptyArray<FloatArray>()
    private var limiterDelayPosition = 0
    private var limiterDelaySamples = 0
    private var delayedSamples = FloatArray(0)
    private var limiterPeakRing = FloatArray(0)
    private var limiterDequeIndices = IntArray(0)
    private var limiterDequeValues = FloatArray(0)
    private var limiterDequeHead = 0
    private var limiterDequeTail = 0
    private var limiterDequeCount = 0
    private var limiterAbsolutePosition = 0
    private var monitorReductionDb = 0f
    private var outputScratch = FloatArray(0)
    private var frameScratch = FloatArray(0)
    private var drainScratch = FloatArray(0)
    private var preampGain = 1f
    private var compressorAttack = .001f
    private var compressorRelease = .0001f
    private var limiterAttack = .05f
    private var limiterRelease = .0001f
    private var limiterCeiling = .8912509f
    private var activeFilterCount = 0
    private var dynamicBassAlpha = .035f
    private var dynamicBassAttack = .02f
    private var dynamicBassRelease = .004f
    private var compressorThreshold = -18f
    private var compressorRatio = 4f
    private var compressorMakeupDb = 0f


    fun activeFilters(): Int = activeFilterCount


    fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(8_000)
        this.channels = channels
        dynamicBassState = FloatArray(this.channels)
        limiterDelaySamples = (this.sampleRate * .004f).toInt().coerceAtLeast(1)
        limiterDelay = Array(this.channels) { FloatArray(limiterDelaySamples) }
        delayedSamples = FloatArray(this.channels)
        limiterPeakRing = FloatArray(limiterDelaySamples)
        val dequeCapacity = limiterDelaySamples + 1
        limiterDequeIndices = IntArray(dequeCapacity)
        limiterDequeValues = FloatArray(dequeCapacity)
        frameScratch = FloatArray(this.channels)
        filters = emptyArray()
        filterKey = null
        refreshCoefficients()
        reset()
    }


    fun setSettings(settings: EqualizerSettings) {
        val topologyChanged = this.settings.enabled != settings.enabled || this.settings.limiterEnabled != settings.limiterEnabled
        this.settings = settings
        filterKey = null
        refreshCoefficients()
        if (topologyChanged) resetLimiterState()
    }


    fun process(input: FloatArray): FloatArray {
        if (input.isEmpty()) return input
        if (outputScratch.size < input.size) {
            outputScratch = FloatArray(input.size)
            DspPerformanceMonitor.recordAllocation()
        }
        processInto(input, outputScratch)
        return outputScratch.copyOf(input.size)
    }


    fun processInto(input: FloatArray, output: FloatArray, sampleCount: Int = input.size): Int {
        require(sampleCount in 0..minOf(input.size, output.size))
        if (sampleCount == 0) return 0
        ensureFilters()
        val frame = frameScratch
        val frames = sampleCount / channels
        for (index in 0 until frames) {
            for (channel in 0 until channels) frame[channel] = input[index * channels + channel]
            processFrame(frame)
            for (channel in 0 until channels) output[index * channels + channel] = frame[channel]
        }
        return frames * channels
    }


    fun drain(): FloatArray {
        if (limiterDelaySamples <= 0 || !settings.limiterEnabled) return floatArrayOf()
        val needed = limiterDelaySamples * channels
        if (drainScratch.size < needed) drainScratch = FloatArray(needed)
        val output = drainScratch
        val frame = frameScratch
        repeat(limiterDelaySamples) { index ->
            frame.fill(0f)
            applyLimiter(frame)
            for (channel in 0 until channels) output[index * channels + channel] = frame[channel]
        }
        return if (output.size == needed) output else output.copyOf(needed)
    }


    fun latencySamples(): Int = if (settings.limiterEnabled) limiterDelaySamples else 0


    fun reset() {
        filters.forEach { channel -> channel.forEach { it.reset() } }
        compressorEnvelope = 0f
        compressorGain = 1f
        limiterGain = 1f
        dynamicBassEnvelope = 0f
        dynamicBassState.fill(0f)
        limiterDelay.forEach { it.fill(0f) }
        delayedSamples.fill(0f)
        limiterPeakRing.fill(0f)
        limiterDequeHead = 0
        limiterDequeTail = 0
        limiterDequeCount = 0
        limiterAbsolutePosition = 0
        limiterDelayPosition = 0
        monitorReductionDb = 0f
    }


    private fun resetLimiterState() {
        limiterGain = 1f
        limiterDelay.forEach { it.fill(0f) }
        delayedSamples.fill(0f)
        limiterPeakRing.fill(0f)
        limiterDequeHead = 0
        limiterDequeTail = 0
        limiterDequeCount = 0
        limiterAbsolutePosition = 0
        limiterDelayPosition = 0
        monitorReductionDb = 0f
    }


    fun gainReductionDb(): Float = monitorReductionDb.coerceAtLeast(0f)


    private fun processFrame(frame: FloatArray) {
        if (frame.size >= 2 && settings.stereoWidth != 1f) {
            val mid = (frame[0] + frame[1]) * .5f
            val side = (frame[0] - frame[1]) * .5f * settings.stereoWidth.coerceIn(0f, 2f)
            frame[0] = mid + side
            frame[1] = mid - side
        }
        for (channel in frame.indices) {
            var sample = frame[channel] * preampGain
            filters.getOrNull(channel)?.forEach { sample = it.process(sample) }
            frame[channel] = sample
        }
        if (settings.dynamicBassEnabled) applyDynamicBass(frame)
        if (settings.compressorEnabled) applyCompressor(frame)
        if (settings.limiterEnabled) applyLimiter(frame)
        if (!settings.compressorEnabled && !settings.limiterEnabled) monitorReductionDb = 0f
    }


    private fun applyDynamicBass(frame: FloatArray) {
        var low = 0f
        for (channel in frame.indices) {
            dynamicBassState[channel] += (frame[channel] - dynamicBassState[channel]) * dynamicBassAlpha
            low = maxOf(low, abs(dynamicBassState[channel]))
        }
        dynamicBassEnvelope += (low - dynamicBassEnvelope) * if (low > dynamicBassEnvelope) dynamicBassAttack else dynamicBassRelease
        val boostDb = ((.18f - dynamicBassEnvelope) * 24f).coerceIn(0f, 3.5f)
        val multiplier = 10f.pow(boostDb / 20f) - 1f
        for (channel in frame.indices) frame[channel] += dynamicBassState[channel] * multiplier
    }


    private fun applyCompressor(frame: FloatArray) {
        val linkedMagnitude = frame.maxOfOrNull { abs(it) } ?: 0f
        val attack = compressorAttack
        val release = compressorRelease
        compressorEnvelope += (linkedMagnitude - compressorEnvelope) * if (linkedMagnitude > compressorEnvelope) attack else release
        val envelopeDb = 20f * log10(compressorEnvelope.coerceAtLeast(.00001f))
        val threshold = compressorThreshold
        val ratio = compressorRatio
        val knee = 6f
        val reductionDb = when {
            envelopeDb < threshold - knee / 2f -> 0f
            envelopeDb > threshold + knee / 2f -> threshold + (envelopeDb - threshold) / ratio - envelopeDb
            else -> {
                val x = envelopeDb - threshold + knee / 2f
                (1f / ratio - 1f) * x * x / (2f * knee)
            }
        }
        val makeupDb = compressorMakeupDb
        monitorReductionDb = maxOf(monitorReductionDb * .92f, -reductionDb)
        val targetGain = 10f.pow((reductionDb + makeupDb) / 20f)
        compressorGain += (targetGain - compressorGain) * if (targetGain < compressorGain) attack else release
        for (channel in frame.indices) frame[channel] *= compressorGain
    }


    private fun applyLimiter(frame: FloatArray) {
        if (limiterDelay.isEmpty()) return
        val peak = frame.maxOfOrNull { abs(it) } ?: 0f
        for (channel in limiterDelay.indices) {
            delayedSamples[channel] = limiterDelay[channel][limiterDelayPosition]
            limiterDelay[channel][limiterDelayPosition] = frame[channel]
        }
        limiterPeakRing[limiterDelayPosition] = peak
        while (limiterDequeCount > 0 && limiterDequeIndices[limiterDequeHead] <= limiterAbsolutePosition - limiterDelaySamples) {
            limiterDequeHead = (limiterDequeHead + 1) % limiterDequeIndices.size
            limiterDequeCount--
        }
        while (limiterDequeCount > 0) {
            val last = (limiterDequeTail - 1 + limiterDequeIndices.size) % limiterDequeIndices.size
            if (limiterDequeValues[last] >= peak) break
            limiterDequeTail = last
            limiterDequeCount--
        }
        limiterDequeIndices[limiterDequeTail] = limiterAbsolutePosition
        limiterDequeValues[limiterDequeTail] = peak
        limiterDequeTail = (limiterDequeTail + 1) % limiterDequeIndices.size
        limiterDequeCount++
        val windowPeak = if (limiterDequeCount > 0) limiterDequeValues[limiterDequeHead] else peak
        val ceiling = limiterCeiling
        val targetGain = if (windowPeak > ceiling) ceiling / windowPeak else 1f
        val attack = limiterAttack
        val release = limiterRelease
        limiterGain += (targetGain - limiterGain) * if (targetGain < limiterGain) attack else release
        if (targetGain < limiterGain) limiterGain = targetGain
        val delayedPeak = delayedSamples.maxOfOrNull { abs(it) } ?: 0f
        if (delayedPeak * limiterGain > ceiling) limiterGain = ceiling / delayedPeak
        val limiterReductionDb = -20f * log10(limiterGain.coerceAtLeast(1e-6f))
        monitorReductionDb = maxOf(monitorReductionDb * .92f, limiterReductionDb)
        for (channel in frame.indices) frame[channel] = delayedSamples[channel] * limiterGain
        limiterDelayPosition = (limiterDelayPosition + 1) % limiterDelaySamples
        limiterAbsolutePosition++
    }


    private fun ensureFilters() {
        val key = settings.hashCode() * 31 + sampleRate + if (applyEqBands) 1 else 0
        if (key == filterKey && filterKey != null) return
        filterKey = key
        val rate = sampleRate.toFloat()
        val bands = if (applyEqBands) minOf(settings.gains.size, settings.frequenciesHz.size, settings.q.size) else 0
        val bassEnabled = settings.bassBoostDb > .001f
        val loudnessEnabled = settings.loudnessEnabled
        val clarityEnabled = settings.clarityEnabled
        val built = ArrayList<OwnedBiquad>()
        for (index in 0 until bands) {
            createBand(index, rate)?.let(built::add)
        }
        if (bassEnabled) built += OwnedBiquad(BiquadDesign.lowShelf(100f, settings.bassBoostDb.coerceIn(0f, 12f), .7f, rate))
        if (loudnessEnabled) {
            built += OwnedBiquad(BiquadDesign.lowShelf(90f, 2.5f, .7f, rate))
            built += OwnedBiquad(BiquadDesign.highShelf(9_000f.coerceAtMost(rate / 2f - 20f), 2f, .7f, rate))
        }
        if (clarityEnabled) built += OwnedBiquad(BiquadDesign.peaking(3_500f.coerceAtMost(rate / 2f - 20f), 2.5f, 1f, rate))
        activeFilterCount = built.size
        filters = Array(channels) { built.map { OwnedBiquad(it.coefficients()) }.toTypedArray() }
    }


    private fun refreshCoefficients() {
        preampGain = 10f.pow(settings.preampDb / 20f)
        compressorAttack = (1f - exp(-1f / (sampleRate * .020f))).coerceIn(.001f, 1f)
        compressorRelease = (1f - exp(-1f / (sampleRate * .150f))).coerceIn(.0001f, 1f)
        limiterAttack = (1f - exp(-1f / (sampleRate * .001f))).coerceIn(.05f, 1f)
        limiterRelease = (1f - exp(-1f / (sampleRate * .100f))).coerceIn(.0001f, 1f)
        limiterCeiling = 10f.pow(-1f / 20f)
        dynamicBassAlpha = .035f
        dynamicBassAttack = .02f
        dynamicBassRelease = .004f
        compressorThreshold = settings.compressorThresholdDb
        compressorRatio = settings.compressorRatio.coerceAtLeast(1f)
        compressorMakeupDb = ((-compressorThreshold) * (1f - 1f / compressorRatio) * .12f).coerceIn(0f, 3f)
    }


    private fun createBand(index: Int, sampleRate: Float): OwnedBiquad? {
        if (!settings.bandEnabled.getOrElse(index) { true }) return null
        val frequency = settings.frequenciesHz[index].coerceIn(20f, sampleRate / 2f - 20f)
        val gain = settings.gains[index].coerceIn(-1f, 1f) * 12f
        val q = settings.q[index].coerceIn(.1f, 10f)
        val type = settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL }
        if (type == ParametricFilterType.BELL && kotlin.math.abs(gain) < .001f) return null
        val coefficients = when (type) {
            ParametricFilterType.BELL -> BiquadDesign.peaking(frequency, gain, q, sampleRate)
            ParametricFilterType.LOW_SHELF -> BiquadDesign.lowShelf(frequency, gain, q.coerceIn(.1f, 2f), sampleRate)
            ParametricFilterType.HIGH_SHELF -> BiquadDesign.highShelf(frequency, gain, q.coerceIn(.1f, 2f), sampleRate)
            ParametricFilterType.LOW_PASS -> BiquadDesign.lowPass(frequency, q, sampleRate)
            ParametricFilterType.HIGH_PASS -> BiquadDesign.highPass(frequency, q, sampleRate)
            ParametricFilterType.NOTCH -> BiquadDesign.notch(frequency, q, sampleRate)
        }
        return OwnedBiquad(coefficients)
    }


    private fun createExtra(relative: Int, sampleRate: Float, loudness: Boolean, clarity: Boolean): OwnedBiquad {
        return when {
            loudness && relative == 0 -> OwnedBiquad(BiquadDesign.lowShelf(90f, 2.5f, .7f, sampleRate))
            loudness && relative == 1 -> OwnedBiquad(BiquadDesign.highShelf(9_000f.coerceAtMost(sampleRate / 2f - 20f), 2f, .7f, sampleRate))
            clarity -> OwnedBiquad(BiquadDesign.peaking(3_500f.coerceAtMost(sampleRate / 2f - 20f), 2.5f, 1f, sampleRate))
            else -> OwnedBiquad(BiquadDesign.identity())
        }
    }
}


private class OwnedBiquad(private val coeffs: BiquadCoefficients) {
    private val b0 = coeffs.b0
    private val b1 = coeffs.b1
    private val b2 = coeffs.b2
    private val a1 = coeffs.a1
    private val a2 = coeffs.a2


    fun coefficients(): BiquadCoefficients = coeffs
    private var x1 = 0f
    private var x2 = 0f
    private var y1 = 0f
    private var y2 = 0f


    fun process(input: Float): Float {
        val result = b0 * input + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1
        x1 = input
        y2 = y1
        y1 = result
        return result
    }


    fun reset() {
        x1 = 0f
        x2 = 0f
        y1 = 0f
        y2 = 0f
    }
}
