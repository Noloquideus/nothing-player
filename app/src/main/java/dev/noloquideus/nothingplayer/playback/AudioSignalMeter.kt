package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.C
import dev.noloquideus.nothingplayer.dna.NativeLoudnessMeter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt


class AudioSignalMeter {
    var onMetrics: ((AudioSignalMetrics) -> Unit)? = null
    var excludesSystemPostEffect = false
    var gainReductionDb = 0f
    private var sampleRate = 48_000
    private var channels = 2
    private var monitorFrames = 0
    private var monitorSumSquares = 0.0
    private var monitorLeftPeak = 0f
    private var monitorRightPeak = 0f
    private var monitorTruePeak = 0f
    private var previousSamples = FloatArray(0)
    private var loudnessMeter: NativeLoudnessMeter? = null


    fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(1)
        this.channels = channels.coerceAtLeast(1)
        previousSamples = FloatArray(this.channels)
        loudnessMeter?.close()
        loudnessMeter = if (this.channels <= 2) runCatching { NativeLoudnessMeter(this.sampleRate, this.channels) }.getOrNull() else null
        reset()
    }


    fun observeByteBuffer(buffer: ByteBuffer, encoding: Int) {
        if (onMetrics == null || !buffer.hasRemaining()) return
        val source = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
        if (encoding == C.ENCODING_PCM_FLOAT) {
            val values = source.asFloatBuffer()
            val samples = FloatArray(values.remaining())
            values.get(samples)
            observeInterleaved(samples)
        } else {
            val values = source.asShortBuffer()
            val samples = FloatArray(values.remaining()) { values.get() / 32768f }
            observeInterleaved(samples)
        }
    }


    fun observeInterleaved(samples: FloatArray) {
        if (onMetrics == null || samples.isEmpty()) return
        val frame = FloatArray(channels)
        var index = 0
        while (index < samples.size) {
            for (channel in 0 until channels) {
                frame[channel] = samples.getOrElse(index + channel) { 0f }
            }
            observeFrame(frame)
            index += channels
        }
    }


    fun reset() {
        monitorFrames = 0
        monitorSumSquares = 0.0
        monitorLeftPeak = 0f
        monitorRightPeak = 0f
        monitorTruePeak = 0f
        previousSamples.fill(0f)
    }


    fun resetStream() {
        reset()
        runCatching { loudnessMeter?.reset() }
    }


    fun release() {
        reset()
        loudnessMeter?.close()
        loudnessMeter = null
        previousSamples = FloatArray(0)
    }


    private fun observeFrame(frame: FloatArray) {
        if (frame.isEmpty()) return
        monitorLeftPeak = maxOf(monitorLeftPeak, abs(frame[0]))
        monitorRightPeak = maxOf(monitorRightPeak, abs(frame.getOrElse(1) { frame[0] }))
        monitorSumSquares += frame.sumOf { it.toDouble() * it.toDouble() } / frame.size
        loudnessMeter?.accept(frame)
        val samplePeak = frame.maxOf { abs(it) }
        monitorTruePeak = maxOf(monitorTruePeak, samplePeak)
        frame.copyInto(previousSamples)
        monitorFrames++
        if (monitorFrames >= (sampleRate / 20).coerceAtLeast(1)) {
            fun db(value: Float) = (20f * log10(value.coerceAtLeast(1e-6f))).coerceIn(-120f, 6f)
            val rms = sqrt(monitorSumSquares / monitorFrames).toFloat()
            val loudness = runCatching { loudnessMeter?.snapshot() }.getOrNull()
            val nativeTruePeak = loudness?.truePeakDbtp
            val truePeakLinear = nativeTruePeak?.let { Math.pow(10.0, it / 20.0).toFloat() }
            onMetrics?.invoke(
                AudioSignalMetrics(
                    leftPeakDbfs = db(monitorLeftPeak),
                    rightPeakDbfs = db(monitorRightPeak),
                    shortTermLoudnessDbfs = db(rms),
                    momentaryLufs = loudness?.momentaryLufs,
                    shortTermLufs = loudness?.shortTermLufs,
                    integratedLufs = loudness?.integratedLufs,
                    truePeakDbtp = nativeTruePeak ?: Float.NaN,
                    gainReductionDb = gainReductionDb,
                    clipping = (truePeakLinear ?: monitorTruePeak) >= .999f,
                    available = true,
                    excludesSystemPostEffect = excludesSystemPostEffect,
                ),
            )
            reset()
        }
    }
}
