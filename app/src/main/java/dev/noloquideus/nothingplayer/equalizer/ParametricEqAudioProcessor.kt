package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import dev.noloquideus.nothingplayer.dna.NativeLoudnessMeter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Real-time PCM processor shared by the Media3 EQ and Nothing-style effect modes. */
class ParametricEqAudioProcessor : AudioProcessor {
    var onMetrics: ((AudioSignalMetrics) -> Unit)? = null
    @Volatile private var settings = EqualizerSettings()
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var output = AudioProcessor.EMPTY_BUFFER
    private var filters = emptyArray<Array<Biquad>>()
    private var filterConfig: FilterConfig? = null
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
    private var monitorFrames = 0
    private var monitorSumSquares = 0.0
    private var monitorLeftPeak = 0f
    private var monitorRightPeak = 0f
    private var monitorTruePeak = 0f
    private var monitorReductionDb = 0f
    private var previousSamples = FloatArray(0)
    private var loudnessMeter: NativeLoudnessMeter? = null
    private var inputEnded = false
    private var processingKey: ProcessingKey? = null

    fun setSettings(value: EqualizerSettings) { settings = value }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        format = inputAudioFormat
        filters = emptyArray()
        filterConfig = null
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        loudnessMeter?.close()
        loudnessMeter = if (channels <= 2) runCatching { NativeLoudnessMeter(inputAudioFormat.sampleRate, channels) }.getOrNull() else null
        dynamicBassState = FloatArray(channels)
        // Four milliseconds provides look-ahead for transients without excessive playback latency.
        limiterDelaySamples = (inputAudioFormat.sampleRate * .004f).toInt().coerceAtLeast(1)
        limiterDelay = Array(channels) { FloatArray(limiterDelaySamples) }
        delayedSamples = FloatArray(channels)
        val dequeCapacity = limiterDelaySamples + 1
        limiterPeakRing = FloatArray(limiterDelaySamples)
        limiterDequeIndices = IntArray(dequeCapacity)
        limiterDequeValues = FloatArray(dequeCapacity)
        limiterDequeHead = 0; limiterDequeTail = 0; limiterDequeCount = 0; limiterAbsolutePosition = 0
        limiterDelayPosition = 0
        previousSamples = FloatArray(channels)
        resetMonitor()
        inputEnded = false
        processingKey = null
        return inputAudioFormat
    }

    // Media3 caches the processor chain. Bypass is therefore done in queueInput, not here.
    override fun isActive(): Boolean = format != AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(input: ByteBuffer) {
        if (!input.hasRemaining()) return
        val current = settings
        ensureProcessingState(current)
        val bytes = input.remaining()
        output = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (!current.enabled || current.androidAudioFx) {
            observeBypassedInput(input)
            output.put(input.slice())
            output.flip()
            input.position(input.limit())
            return
        }
        ensureFilters(current)
        val channels = format.channelCount.coerceAtLeast(1)
        val frame = FloatArray(channels)
        if (format.encoding == C.ENCODING_PCM_FLOAT) {
            val source = input.slice().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val target = output.asFloatBuffer()
            while (source.hasRemaining()) {
                for (channel in 0 until channels) frame[channel] = if (source.hasRemaining()) source.get() else 0f
                processFrame(frame, current)
                for (channel in 0 until channels) target.put(frame[channel])
            }
        } else {
            val source = input.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val target = output.asShortBuffer()
            while (source.hasRemaining()) {
                for (channel in 0 until channels) frame[channel] = if (source.hasRemaining()) source.get() / 32768f else 0f
                processFrame(frame, current)
                for (channel in 0 until channels) target.put((frame[channel].coerceIn(-1f, .9999695f) * 32768f).toInt().toShort())
            }
        }
        output.limit(bytes)
        output.position(0)
        input.position(input.limit())
    }

    private fun observeBypassedInput(input: ByteBuffer) {
        if (onMetrics == null) return
        val channels = format.channelCount.coerceAtLeast(1)
        val frame = FloatArray(channels)
        if (format.encoding == C.ENCODING_PCM_FLOAT) {
            val source = input.slice().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            while (source.hasRemaining()) {
                for (channel in 0 until channels) frame[channel] = if (source.hasRemaining()) source.get() else 0f
                observeFrame(frame)
            }
        } else {
            val source = input.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            while (source.hasRemaining()) {
                for (channel in 0 until channels) frame[channel] = if (source.hasRemaining()) source.get() / 32768f else 0f
                observeFrame(frame)
            }
        }
    }

    /**
     * A Media3 processor instance survives settings changes. Clear all time
     * dependent state when the processing topology changes, otherwise samples
     * captured before bypass/mode/limiter changes could leak into the output.
     */
    private fun ensureProcessingState(current: EqualizerSettings) {
        val key = ProcessingKey(current.enabled, current.androidAudioFx, current.parametric, current.limiterEnabled)
        if (key == processingKey) return
        processingKey = key
        limiterDelay.forEach { it.fill(0f) }
        delayedSamples.fill(0f)
        limiterPeakRing.fill(0f)
        limiterDequeHead = 0
        limiterDequeTail = 0
        limiterDequeCount = 0
        limiterAbsolutePosition = 0
        limiterDelayPosition = 0
        limiterGain = 1f
        compressorEnvelope = 0f
        compressorGain = 1f
        dynamicBassEnvelope = 0f
        dynamicBassState.fill(0f)
        filters.forEach { channel -> channel.forEach { it.reset() } }
        loudnessMeter?.close()
        loudnessMeter = if (format != AudioProcessor.AudioFormat.NOT_SET && format.channelCount <= 2) {
            runCatching { NativeLoudnessMeter(format.sampleRate, format.channelCount) }.getOrNull()
        } else null
        resetMonitor()
    }

    private fun processFrame(frame: FloatArray, current: EqualizerSettings) {
        // Mono is left untouched; stereo width is bounded to prevent phase inversion explosions.
        if (current.parametric && frame.size >= 2 && current.stereoWidth != 1f) {
            val mid = (frame[0] + frame[1]) * .5f
            val side = (frame[0] - frame[1]) * .5f * current.stereoWidth.coerceIn(0f, 2f)
            frame[0] = mid + side
            frame[1] = mid - side
        }
        for (channel in frame.indices) {
            var sample = frame[channel] * 10f.pow(current.preampDb / 20f)
            filters.getOrNull(channel)?.forEach { sample = it.process(sample) }
            frame[channel] = sample
        }
        if (current.parametric && current.dynamicBassEnabled) applyDynamicBass(frame)
        if (current.parametric && current.compressorEnabled) applyLinkedCompressor(frame, current)
        if (current.parametric && current.limiterEnabled) applyLookAheadLimiter(frame)
        observeFrame(frame)
    }

    /** Adaptive low-band lift: quiet bass is restored, already-loud bass is left alone. */
    private fun applyDynamicBass(frame: FloatArray) {
        var low = 0f
        for (channel in frame.indices) {
            dynamicBassState[channel] += (frame[channel] - dynamicBassState[channel]) * .035f
            low = maxOf(low, abs(dynamicBassState[channel]))
        }
        dynamicBassEnvelope += (low - dynamicBassEnvelope) * if (low > dynamicBassEnvelope) .02f else .004f
        val boostDb = ((.18f - dynamicBassEnvelope) * 24f).coerceIn(0f, 3.5f)
        val multiplier = 10f.pow(boostDb / 20f) - 1f
        for (channel in frame.indices) frame[channel] += dynamicBassState[channel] * multiplier
    }

    /** Stereo-linked soft-knee compressor with automatic makeup gain. */
    private fun applyLinkedCompressor(frame: FloatArray, current: EqualizerSettings) {
        val linkedMagnitude = frame.maxOfOrNull { abs(it) } ?: 0f
        val attack = (1f - exp(-1f / (format.sampleRate * .020f))).coerceIn(.001f, 1f)
        val release = (1f - exp(-1f / (format.sampleRate * .150f))).coerceIn(.0001f, 1f)
        compressorEnvelope += (linkedMagnitude - compressorEnvelope) * if (linkedMagnitude > compressorEnvelope) attack else release
        val envelopeDb = 20f * log10(compressorEnvelope.coerceAtLeast(.00001f))
        val threshold = current.compressorThresholdDb
        val ratio = current.compressorRatio.coerceAtLeast(1f)
        val knee = 6f
        val reductionDb = when {
            envelopeDb < threshold - knee / 2f -> 0f
            envelopeDb > threshold + knee / 2f -> threshold + (envelopeDb - threshold) / ratio - envelopeDb
            else -> {
                val x = envelopeDb - threshold + knee / 2f
                (1f / ratio - 1f) * x * x / (2f * knee)
            }
        }
        monitorReductionDb = maxOf(monitorReductionDb, -reductionDb)
        val makeupDb = ((-threshold) * (1f - 1f / ratio) * .12f).coerceIn(0f, 3f)
        val targetGain = 10f.pow((reductionDb + makeupDb) / 20f)
        compressorGain += (targetGain - compressorGain) * if (targetGain < compressorGain) attack else release
        for (channel in frame.indices) frame[channel] *= compressorGain
    }

    /** Look-ahead limiter. Gain reduction controls peaks; there is no hard ceiling clamp. */
    private fun applyLookAheadLimiter(frame: FloatArray) {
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
        val ceiling = 10f.pow(-1f / 20f)
        val targetGain = if (peak > ceiling) ceiling / peak else 1f
        val attack = (1f - exp(-1f / (format.sampleRate * .001f))).coerceIn(.05f, 1f)
        val release = (1f - exp(-1f / (format.sampleRate * .100f))).coerceIn(.0001f, 1f)
        limiterGain += (targetGain - limiterGain) * if (targetGain < limiterGain) attack else release
        monitorReductionDb = maxOf(monitorReductionDb, -20f * log10(limiterGain.coerceAtLeast(1e-6f)))
        for (channel in frame.indices) frame[channel] = delayedSamples[channel] * limiterGain
        limiterDelayPosition = (limiterDelayPosition + 1) % limiterDelaySamples
        limiterAbsolutePosition++
    }

    private fun observeFrame(frame: FloatArray) {
        if (frame.isEmpty()) return
        monitorLeftPeak = maxOf(monitorLeftPeak, abs(frame[0]))
        monitorRightPeak = maxOf(monitorRightPeak, abs(frame.getOrElse(1) { frame[0] }))
        monitorSumSquares += frame.sumOf { it.toDouble() * it.toDouble() } / frame.size
        loudnessMeter?.accept(frame)
        val interpolatedPeak = frame.indices.maxOf { channel ->
            val previous = previousSamples.getOrElse(channel) { 0f }
            (1..4).maxOf { step -> abs(previous + (frame[channel] - previous) * step / 4f) }
        }
        monitorTruePeak = maxOf(monitorTruePeak, interpolatedPeak)
        frame.copyInto(previousSamples)
        monitorFrames++
        if (monitorFrames >= (format.sampleRate / 20).coerceAtLeast(1)) {
            fun db(value: Float) = (20f * log10(value.coerceAtLeast(1e-6f))).coerceIn(-120f, 6f)
            val rms = sqrt(monitorSumSquares / monitorFrames).toFloat()
            val loudness = runCatching { loudnessMeter?.snapshot() }.getOrNull()
            onMetrics?.invoke(AudioSignalMetrics(
                leftPeakDbfs = db(monitorLeftPeak),
                rightPeakDbfs = db(monitorRightPeak),
                shortTermLoudnessDbfs = db(rms),
                momentaryLufs = loudness?.momentaryLufs,
                shortTermLufs = loudness?.shortTermLufs,
                integratedLufs = loudness?.integratedLufs,
                truePeakDbtp = loudness?.truePeakDbtp ?: db(monitorTruePeak),
                gainReductionDb = monitorReductionDb.coerceAtLeast(0f),
                clipping = monitorTruePeak >= .999f,
                available = true,
            ))
            resetMonitor()
        }
    }

    private fun resetMonitor() {
        monitorFrames = 0
        monitorSumSquares = 0.0
        monitorLeftPeak = 0f
        monitorRightPeak = 0f
        monitorTruePeak = 0f
        monitorReductionDb = 0f
        previousSamples.fill(0f)
    }

    private fun ensureFilters(current: EqualizerSettings) {
        // A data key avoids collisions and explicitly includes mode plus every filter input.
        val config = FilterConfig(
            format.sampleRate, format.channelCount, current.parametric,
            current.gains.toList(), current.frequenciesHz.toList(), current.q.toList(), current.filterTypes.toList(), current.bandEnabled.toList(),
            current.bassBoostDb, current.loudnessEnabled, current.dynamicBassEnabled, current.clarityEnabled,
        )
        if (config == filterConfig && filters.isNotEmpty()) return
        filterConfig = config
        val base = minOf(current.gains.size, current.frequenciesHz.size, current.q.size)
        val bassEnabled = current.parametric && current.bassBoostDb > .001f
        val loudnessEnabled = current.parametric && current.loudnessEnabled
        val clarityEnabled = current.parametric && current.clarityEnabled
        val count = base + (if (bassEnabled) 1 else 0) + (if (loudnessEnabled) 2 else 0) + (if (clarityEnabled) 1 else 0)
        val sampleRate = format.sampleRate.toFloat()
        filters = Array(format.channelCount.coerceAtLeast(1)) {
            Array(count) { index ->
                when {
                    index < base -> createParametricFilter(index, current, sampleRate)
                    bassEnabled && index == base -> Biquad.lowShelf(100f, current.bassBoostDb.coerceIn(0f, 12f), .7f, sampleRate)
                    else -> createExtraFilter(index - base - if (bassEnabled) 1 else 0, current, sampleRate, loudnessEnabled, clarityEnabled)
                }
            }
        }
    }

    private fun createParametricFilter(index: Int, current: EqualizerSettings, sampleRate: Float): Biquad {
        if (current.bandEnabled.getOrElse(index) { true }.not()) return Biquad.identity()
        val frequency = current.frequenciesHz[index].coerceIn(20f, sampleRate / 2f - 20f)
        val gain = current.gains[index] * 12f
        val q = current.q[index].coerceIn(.1f, 10f)
        return when (current.filterTypes.getOrElse(index) { ParametricFilterType.BELL }) {
            ParametricFilterType.BELL -> Biquad.peaking(frequency, gain, q, sampleRate)
            ParametricFilterType.LOW_SHELF -> Biquad.lowShelf(frequency, gain, q.coerceIn(.1f, 2f), sampleRate)
            ParametricFilterType.HIGH_SHELF -> Biquad.highShelf(frequency, gain, q.coerceIn(.1f, 2f), sampleRate)
            ParametricFilterType.LOW_PASS -> Biquad.lowPass(frequency, q, sampleRate)
            ParametricFilterType.HIGH_PASS -> Biquad.highPass(frequency, q, sampleRate)
            ParametricFilterType.NOTCH -> Biquad.notch(frequency, q, sampleRate)
        }
    }

    private fun createExtraFilter(relative: Int, current: EqualizerSettings, sampleRate: Float, loudness: Boolean, clarity: Boolean): Biquad {
        return when {
            loudness && relative == 0 -> Biquad.lowShelf(90f, 2.5f, .7f, sampleRate)
            loudness && relative == 1 -> Biquad.highShelf(9_000f.coerceAtMost(sampleRate / 2f - 20f), 2f, .7f, sampleRate)
            clarity -> Biquad.peaking(3_500f.coerceAtMost(sampleRate / 2f - 20f), 2.5f, 1f, sampleRate)
            else -> Biquad.peaking(1_000f, 0f, 1f, sampleRate)
        }
    }

    override fun getOutput(): ByteBuffer = output.also { output = AudioProcessor.EMPTY_BUFFER }
    override fun queueEndOfStream() {
        if (inputEnded) return
        inputEnded = true
        val current = settings
        if (!current.enabled || current.androidAudioFx || !current.parametric || !current.limiterEnabled || limiterDelaySamples <= 0) return
        val channels = format.channelCount.coerceAtLeast(1)
        val bytesPerSample = if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val bytes = limiterDelaySamples * channels * bytesPerSample
        val drained = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val frame = FloatArray(channels)
        if (format.encoding == C.ENCODING_PCM_FLOAT) {
            val target = drained.asFloatBuffer()
            repeat(limiterDelaySamples) {
                frame.fill(0f); applyLookAheadLimiter(frame)
                frame.forEach(target::put)
            }
        } else {
            val target = drained.asShortBuffer()
            repeat(limiterDelaySamples) {
                frame.fill(0f); applyLookAheadLimiter(frame)
                frame.forEach { target.put((it.coerceIn(-1f, .9999695f) * 32768f).toInt().toShort()) }
            }
        }
        drained.limit(bytes); drained.position(0); output = drained
    }
    override fun isEnded(): Boolean = inputEnded && output === AudioProcessor.EMPTY_BUFFER

    override fun flush() {
        output = AudioProcessor.EMPTY_BUFFER
        filters.forEach { channel -> channel.forEach { it.reset() } }
        compressorEnvelope = 0f; compressorGain = 1f; limiterGain = 1f
        dynamicBassEnvelope = 0f; dynamicBassState.fill(0f)
        limiterDelay.forEach { it.fill(0f) }; delayedSamples.fill(0f); limiterDelayPosition = 0
        limiterPeakRing.fill(0f); limiterDequeHead = 0; limiterDequeTail = 0; limiterDequeCount = 0; limiterAbsolutePosition = 0
        loudnessMeter?.close()
        loudnessMeter = if (format != AudioProcessor.AudioFormat.NOT_SET && format.channelCount <= 2) {
            runCatching { NativeLoudnessMeter(format.sampleRate, format.channelCount) }.getOrNull()
        } else null
        resetMonitor()
        processingKey = null
        inputEnded = false
    }

    override fun reset() {
        flush(); format = AudioProcessor.AudioFormat.NOT_SET; filters = emptyArray(); filterConfig = null
        limiterDelay = emptyArray(); dynamicBassState = FloatArray(0)
        delayedSamples = FloatArray(0)
        limiterPeakRing = FloatArray(0); limiterDequeIndices = IntArray(0); limiterDequeValues = FloatArray(0)
        processingKey = null
        loudnessMeter?.close(); loudnessMeter = null
    }

    private data class FilterConfig(
        val sampleRate: Int, val channelCount: Int, val parametric: Boolean,
        val gains: List<Float>, val frequenciesHz: List<Float>, val q: List<Float>, val filterTypes: List<ParametricFilterType>, val bandEnabled: List<Boolean>,
        val bassBoostDb: Float, val loudnessEnabled: Boolean, val dynamicBassEnabled: Boolean, val clarityEnabled: Boolean,
    )

    private data class ProcessingKey(
        val enabled: Boolean,
        val androidAudioFx: Boolean,
        val parametric: Boolean,
        val limiterEnabled: Boolean,
    )

    private class Biquad private constructor(private val b0: Float, private val b1: Float, private val b2: Float, private val a1: Float, private val a2: Float) {
        private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f
        fun process(input: Float): Float {
            val result = b0 * input + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = input; y2 = y1; y1 = result; return result
        }
        fun reset() { x1 = 0f; x2 = 0f; y1 = 0f; y2 = 0f }

        companion object {
            fun identity(): Biquad = Biquad(1f, 0f, 0f, 0f, 0f)
            fun peaking(frequency: Float, gainDb: Float, q: Float, sampleRate: Float): Biquad {
                val a = 10f.pow(gainDb / 40f); val omega = (2f * PI.toFloat() * frequency / sampleRate).coerceIn(.0001f, PI.toFloat() - .0001f)
                val alpha = sin(omega) / (2f * q); val c = cos(omega); val a0 = 1f + alpha / a
                return Biquad((1f + alpha * a) / a0, -2f * c / a0, (1f - alpha * a) / a0, -2f * c / a0, (1f - alpha / a) / a0)
            }
            fun lowShelf(f: Float, g: Float, s: Float, r: Float): Biquad = shelf(f, g, s, r, true)
            fun highShelf(f: Float, g: Float, s: Float, r: Float): Biquad = shelf(f, g, s, r, false)
            fun lowPass(f: Float, q: Float, rate: Float): Biquad = pass(f, q, rate, false)
            fun highPass(f: Float, q: Float, rate: Float): Biquad = pass(f, q, rate, true)
            fun notch(f: Float, q: Float, rate: Float): Biquad {
                val w = (2f * PI.toFloat() * f / rate).coerceIn(.0001f, PI.toFloat() - .0001f); val c = cos(w); val s = sin(w); val alpha = s / (2f * q.coerceAtLeast(.1f)); val a0 = 1f + alpha
                return Biquad(1f / a0, -2f * c / a0, 1f / a0, -2f * c / a0, (1f - alpha) / a0)
            }
            private fun pass(f: Float, q: Float, rate: Float, high: Boolean): Biquad {
                val w = (2f * PI.toFloat() * f / rate).coerceIn(.0001f, PI.toFloat() - .0001f); val c = cos(w); val s = sin(w); val alpha = s / (2f * q.coerceAtLeast(.1f)); val a0 = 1f + alpha
                val b0 = if (high) (1f + c) / 2f else (1f - c) / 2f; val b1 = if (high) -(1f + c) else 1f - c; val b2 = b0
                return Biquad(b0 / a0, b1 / a0, b2 / a0, -2f * c / a0, (1f - alpha) / a0)
            }
            private fun shelf(f: Float, g: Float, slope: Float, rate: Float, low: Boolean): Biquad {
                val a = 10f.pow(g / 40f); val w = (2f * PI.toFloat() * f / rate).coerceIn(.0001f, PI.toFloat() - .0001f); val c = cos(w); val s = sin(w)
                val alpha = s / 2f * sqrt((a + 1f / a) * (1f / slope - 1f) + 2f); val k = 2f * sqrt(a) * alpha
                val v = if (low) floatArrayOf(a * ((a + 1f) - (a - 1f) * c + k), 2f * a * ((a - 1f) - (a + 1f) * c), a * ((a + 1f) - (a - 1f) * c - k), (a + 1f) + (a - 1f) * c + k, -2f * ((a - 1f) + (a + 1f) * c), (a + 1f) + (a - 1f) * c - k) else floatArrayOf(a * ((a + 1f) + (a - 1f) * c + k), -2f * a * ((a - 1f) + (a + 1f) * c), a * ((a + 1f) + (a - 1f) * c - k), (a + 1f) - (a - 1f) * c + k, 2f * ((a - 1f) - (a + 1f) * c), (a + 1f) - (a - 1f) * c - k)
                return Biquad(v[0] / v[3], v[1] / v[3], v[2] / v[3], v[4] / v[3], v[5] / v[3])
            }
        }
    }
}
