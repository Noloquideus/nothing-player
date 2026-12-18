package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Real-time RBJ peaking filters for the parametric EQ path.
 * Android's DynamicsProcessing API has no Q control, so it cannot be used for
 * this mode without silently ignoring a user setting.
 */
class ParametricEqAudioProcessor : AudioProcessor {
    @Volatile private var settings = EqualizerSettings()
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var output = AudioProcessor.EMPTY_BUFFER
    private var filters = emptyArray<Array<Biquad>>()
    private var appliedSignature = 0
    private var compressorEnvelope = FloatArray(2)
    private var compressorGain = FloatArray(2) { 1f }
    private var limiterGain = FloatArray(2) { 1f }

    fun setSettings(value: EqualizerSettings) {
        settings = value
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        format = inputAudioFormat
        filters = emptyArray()
        appliedSignature = 0
        compressorEnvelope = FloatArray(inputAudioFormat.channelCount.coerceAtLeast(1))
        compressorGain = FloatArray(inputAudioFormat.channelCount.coerceAtLeast(1)) { 1f }
        limiterGain = FloatArray(inputAudioFormat.channelCount.coerceAtLeast(1)) { 1f }
        return inputAudioFormat
    }

    override fun isActive(): Boolean = format != AudioProcessor.AudioFormat.NOT_SET &&
        settings.enabled &&
        (settings.gains.any { abs(it) > 0.0001f } || abs(settings.preampDb) > 0.0001f ||
            (settings.parametric && (settings.bassBoostDb > 0.0001f || settings.loudnessEnabled || settings.dynamicBassEnabled || settings.clarityEnabled || settings.compressorEnabled || settings.stereoWidth != 1f || settings.limiterEnabled)))

    override fun queueInput(input: ByteBuffer) {
        if (!input.hasRemaining()) return
        val current = settings
        ensureFilters(current)
        val bytes = input.remaining()
        output = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN)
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
                for (channel in 0 until channels) target.put((frame[channel].coerceIn(-1f, 0.9999695f) * 32768f).toInt().toShort())
            }
        }
        output.limit(bytes)
        input.position(input.limit())
    }

    private fun processFrame(frame: FloatArray, current: EqualizerSettings) {
        if (current.parametric && frame.size >= 2 && current.stereoWidth != 1f) {
            val mid = (frame[0] + frame[1]) * .5f
            val side = (frame[0] - frame[1]) * .5f * current.stereoWidth
            frame[0] = mid + side
            frame[1] = mid - side
        }
        frame.indices.forEach { channel -> frame[channel] = process(frame[channel], channel, current) }
    }

    private fun process(value: Float, channel: Int, current: EqualizerSettings): Float {
        var sample = value * 10f.pow(current.preampDb / 20f)
        filters.getOrNull(channel)?.forEach { sample = it.process(sample) }
        if (current.parametric && current.compressorEnabled) sample = compress(sample, channel, current)
        return if (current.parametric && current.limiterEnabled) limit(sample, channel) else sample
    }

    private fun compress(value: Float, channel: Int, current: EqualizerSettings): Float {
        val index = channel.coerceIn(compressorEnvelope.indices)
        val magnitude = kotlin.math.abs(value)
        val attack = (1f - kotlin.math.exp(-1f / (format.sampleRate * .020f))).coerceIn(0.001f, 1f)
        val release = (1f - kotlin.math.exp(-1f / (format.sampleRate * .150f))).coerceIn(0.0001f, 1f)
        compressorEnvelope[index] += ((magnitude - compressorEnvelope[index]) * if (magnitude > compressorEnvelope[index]) attack else release)
        val envelopeDb = 20f * kotlin.math.log10(compressorEnvelope[index].coerceAtLeast(0.00001f))
        val reductionDb = if (envelopeDb > current.compressorThresholdDb) {
            (current.compressorThresholdDb + (envelopeDb - current.compressorThresholdDb) / current.compressorRatio - envelopeDb)
        } else 0f
        val targetGain = 10f.pow(reductionDb / 20f)
        compressorGain[index] += (targetGain - compressorGain[index]) * if (targetGain < compressorGain[index]) attack else release
        return value * compressorGain[index]
    }

    private fun limit(value: Float, channel: Int): Float {
        val index = channel.coerceIn(limiterGain.indices)
        val ceiling = 10f.pow(-1f / 20f)
        val targetGain = if (kotlin.math.abs(value) > ceiling) ceiling / kotlin.math.abs(value) else 1f
        val attack = (1f - kotlin.math.exp(-1f / (format.sampleRate * .005f))).coerceIn(0.001f, 1f)
        val release = (1f - kotlin.math.exp(-1f / (format.sampleRate * .100f))).coerceIn(0.0001f, 1f)
        limiterGain[index] += (targetGain - limiterGain[index]) * if (targetGain < limiterGain[index]) attack else release
        return (value * limiterGain[index]).coerceIn(-ceiling, ceiling)
    }

    private fun ensureFilters(current: EqualizerSettings) {
        val signature = 31 * current.gains.hashCode() + 17 * current.q.hashCode() + current.frequenciesHz.hashCode() + current.bassBoostDb.hashCode() + current.loudnessEnabled.hashCode() + current.dynamicBassEnabled.hashCode() + current.clarityEnabled.hashCode() + format.sampleRate * 7 + format.channelCount
        if (signature == appliedSignature && filters.isNotEmpty()) return
        val base = minOf(current.gains.size, current.frequenciesHz.size, current.q.size)
        val bassEnabled = current.parametric && (current.bassBoostDb > 0.001f || current.dynamicBassEnabled)
        val count = base + (if (bassEnabled) 1 else 0) + (if (current.parametric && current.loudnessEnabled) 2 else 0) + (if (current.parametric && current.clarityEnabled) 1 else 0)
        filters = Array(format.channelCount.coerceAtLeast(1)) {
            Array(count) { index ->
                val bass = if (bassEnabled) current.bassBoostDb + if (current.dynamicBassEnabled) 3f else 0f else 0f
                when {
                    index == base && bassEnabled -> Biquad(120f, bass, .7f, format.sampleRate.toFloat())
                    current.loudnessEnabled && index == base + if (bass > 0.001f) 1 else 0 -> Biquad(100f, 2.5f, .8f, format.sampleRate.toFloat())
                    current.loudnessEnabled && index == base + if (bass > 0.001f) 2 else 1 -> Biquad(8_000f, 2f, .8f, format.sampleRate.toFloat())
                    current.clarityEnabled && index == base + (if (bass > 0.001f) 1 else 0) + (if (current.loudnessEnabled) 2 else 0) -> Biquad(4_000f, 2.5f, 1f, format.sampleRate.toFloat())
                    else -> Biquad(
                        current.frequenciesHz[index].coerceIn(10f, format.sampleRate / 2f - 10f),
                        current.gains[index] * 12f,
                        current.q[index].coerceIn(0.1f, 10f),
                        format.sampleRate.toFloat(),
                    )
                }
            }
        }
        appliedSignature = signature
    }

    override fun getOutput(): ByteBuffer = output.also { output = AudioProcessor.EMPTY_BUFFER }
    override fun queueEndOfStream() {}
    override fun isEnded(): Boolean = output === AudioProcessor.EMPTY_BUFFER
    override fun flush() {
        output = AudioProcessor.EMPTY_BUFFER
        filters.forEach { channel -> channel.forEach { it.reset() } }
        compressorEnvelope.fill(0f)
        compressorGain.fill(1f)
        limiterGain.fill(1f)
    }
    override fun reset() {
        flush()
        format = AudioProcessor.AudioFormat.NOT_SET
        filters = emptyArray()
        appliedSignature = 0
    }

    private class Biquad(frequency: Float, gainDb: Float, q: Float, sampleRate: Float) {
        private val b0: Float
        private val b1: Float
        private val b2: Float
        private val a1: Float
        private val a2: Float
        private var x1 = 0f
        private var x2 = 0f
        private var y1 = 0f
        private var y2 = 0f

        init {
            val a = 10f.pow(gainDb / 40f)
            val omega = (2f * PI.toFloat() * frequency / sampleRate).coerceIn(0.0001f, PI.toFloat() - 0.0001f)
            val alpha = sin(omega) / (2f * q)
            val cosOmega = cos(omega)
            val a0 = 1f + alpha / a
            b0 = (1f + alpha * a) / a0
            b1 = (-2f * cosOmega) / a0
            b2 = (1f - alpha * a) / a0
            a1 = (-2f * cosOmega) / a0
            a2 = (1f - alpha / a) / a0
        }

        fun process(input: Float): Float {
            val result = b0 * input + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = input; y2 = y1; y1 = result
            return result
        }

        fun reset() { x1 = 0f; x2 = 0f; y1 = 0f; y2 = 0f }
    }
}
