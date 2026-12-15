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
        return inputAudioFormat
    }

    override fun isActive(): Boolean = format != AudioProcessor.AudioFormat.NOT_SET &&
        settings.enabled && settings.parametric && settings.gains.any { abs(it) > 0.0001f }

    override fun queueInput(input: ByteBuffer) {
        if (!input.hasRemaining()) return
        val current = settings
        ensureFilters(current)
        val bytes = input.remaining()
        output = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val channels = format.channelCount.coerceAtLeast(1)
        if (format.encoding == C.ENCODING_PCM_FLOAT) {
            val source = input.slice().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val target = output.asFloatBuffer()
            var channel = 0
            while (source.hasRemaining()) {
                var sample = source.get()
                sample = process(sample, channel, current)
                target.put(sample)
                channel = (channel + 1) % channels
            }
        } else {
            val source = input.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val target = output.asShortBuffer()
            var channel = 0
            while (source.hasRemaining()) {
                val sample = source.get() / 32768f
                target.put((process(sample, channel, current).coerceIn(-1f, 0.9999695f) * 32768f).toInt().toShort())
                channel = (channel + 1) % channels
            }
        }
        output.limit(bytes)
        input.position(input.limit())
    }

    private fun process(value: Float, channel: Int, current: EqualizerSettings): Float {
        var sample = value * 10f.pow(current.preampDb / 20f)
        filters.getOrNull(channel)?.forEach { sample = it.process(sample) }
        // The limiter stage is deliberately conservative; it prevents the
        // processor from creating clipped PCM while preserving dynamics.
        return if (current.limiterEnabled) sample.coerceIn(-1f, 1f) else sample
    }

    private fun ensureFilters(current: EqualizerSettings) {
        val signature = 31 * current.gains.hashCode() + 17 * current.q.hashCode() + current.frequenciesHz.hashCode() + format.sampleRate * 7 + format.channelCount
        if (signature == appliedSignature && filters.isNotEmpty()) return
        val count = minOf(current.gains.size, current.frequenciesHz.size, current.q.size)
        filters = Array(format.channelCount.coerceAtLeast(1)) {
            Array(count) { index ->
                Biquad(
                    current.frequenciesHz[index].coerceIn(10f, format.sampleRate / 2f - 10f),
                    current.gains[index] * 12f,
                    current.q[index].coerceIn(0.1f, 10f),
                    format.sampleRate.toFloat(),
                )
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
