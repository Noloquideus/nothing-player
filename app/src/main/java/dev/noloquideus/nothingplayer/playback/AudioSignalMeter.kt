package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.C
import dev.noloquideus.nothingplayer.dna.NativeLoudnessMeter
import dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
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
    private var decodeScratch = FloatArray(0)
    private val queue = ArrayBlockingQueue<FloatArray>(8)
    private val pool = ArrayBlockingQueue<FloatArray>(8)
    private val running = AtomicBoolean(false)
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "nothing-signal-monitor").apply { isDaemon = true }
    }


    fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(1)
        this.channels = channels.coerceAtLeast(1)
        previousSamples = FloatArray(this.channels)
        loudnessMeter?.close()
        loudnessMeter = if (this.channels <= 2) runCatching { NativeLoudnessMeter(this.sampleRate, this.channels) }.getOrNull() else null
        reset()
        startWorker()
    }


    fun observeByteBuffer(buffer: ByteBuffer, encoding: Int) {
        if (onMetrics == null || !buffer.hasRemaining()) return
        val source = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
        val sampleCount = if (encoding == C.ENCODING_PCM_FLOAT) source.remaining() / 4 else source.remaining() / 2
        if (decodeScratch.size < sampleCount) {
            decodeScratch = FloatArray(sampleCount)
            DspPerformanceMonitor.recordAllocation()
        }
        if (encoding == C.ENCODING_PCM_FLOAT) {
            source.asFloatBuffer().get(decodeScratch, 0, sampleCount)
        } else {
            val values = source.asShortBuffer()
            for (index in 0 until sampleCount) decodeScratch[index] = values.get() / 32768f
        }
        observeInterleavedInternal(decodeScratch, sampleCount)
    }


    fun observeInterleaved(samples: FloatArray) {
        observeInterleaved(samples, samples.size)
    }


    fun observeInterleaved(samples: FloatArray, sampleCount: Int) {
        observeInterleavedInternal(samples, sampleCount)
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
        queue.clear()
        reset()
        runCatching { loudnessMeter?.reset() }
    }


    fun release() {
        running.set(false)
        queue.clear()
        pool.clear()
        reset()
        loudnessMeter?.close()
        loudnessMeter = null
        previousSamples = FloatArray(0)
        decodeScratch = FloatArray(0)
    }


    private fun observeInterleavedInternal(samples: FloatArray, sampleCount: Int) {
        if (onMetrics == null || sampleCount <= 0) return
        startWorker()
        val copy = obtain(sampleCount)
        samples.copyInto(copy, endIndex = sampleCount)
        if (!queue.offer(copy)) {
            queue.poll()?.let(::recycle)
            if (!queue.offer(copy)) recycle(copy)
        }
    }


    private fun startWorker() {
        if (!running.compareAndSet(false, true)) return
        worker.execute {
            while (running.get()) {
                val samples = queue.poll()
                if (samples == null) {
                    Thread.sleep(4)
                    continue
                }
                analyze(samples)
                recycle(samples)
            }
        }
    }


    private fun analyze(samples: FloatArray) {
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


    private fun obtain(size: Int): FloatArray {
        val recycled = pool.poll()
        if (recycled != null && recycled.size == size) return recycled
        DspPerformanceMonitor.recordAllocation()
        return FloatArray(size)
    }


    private fun recycle(samples: FloatArray) {
        pool.offer(samples)
    }
}
