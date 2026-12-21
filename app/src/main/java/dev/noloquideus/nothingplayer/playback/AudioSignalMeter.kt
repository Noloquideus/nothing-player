package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.C
import dev.noloquideus.nothingplayer.dna.NativeLoudnessMeter
import dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt


class AudioSignalMeter {
    var onMetrics: ((AudioSignalMetrics) -> Unit)? = null
    var excludesSystemPostEffect = false
    var gainReductionDb = 0f
    @Volatile private var sampleRate = 48_000
    @Volatile private var channels = 2
    private var monitorFrames = 0
    private var monitorSumSquares = 0.0
    private var monitorLeftPeak = 0f
    private var monitorRightPeak = 0f
    private var monitorTruePeak = 0f
    private var previousSamples = FloatArray(0)
    private var frameScratch = FloatArray(2)
    private var loudnessMeter: NativeLoudnessMeter? = null
    private var decodeScratch = FloatArray(0)
    private val queue = ArrayBlockingQueue<MeterCommand>(16)
    private val pool = ArrayBlockingQueue<FloatArray>(8)
    private val running = AtomicBoolean(false)
    private val skippedFrames = AtomicInteger(0)
    @Volatile private var windowIncomplete = false
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "nothing-signal-monitor").apply { isDaemon = true }
    }


    fun skippedFrameCount(): Int = skippedFrames.get()


    fun configure(sampleRate: Int, channels: Int) {
        startWorker()
        offerControl(MeterCommand.Configure(sampleRate.coerceAtLeast(1), channels.coerceAtLeast(1)))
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
        offerControl(MeterCommand.Reset)
    }


    fun resetStream() {
        offerControl(MeterCommand.ResetStream)
    }


    fun release() {
        offerControl(MeterCommand.Release)
    }


    private fun observeInterleavedInternal(samples: FloatArray, sampleCount: Int) {
        if (onMetrics == null || sampleCount <= 0) return
        startWorker()
        val copy = obtain(sampleCount)
        samples.copyInto(copy, endIndex = sampleCount)
        if (!queue.offer(MeterCommand.Process(copy, sampleCount))) {
            skippedFrames.addAndGet(sampleCount / channels.coerceAtLeast(1))
            windowIncomplete = true
            recycle(copy)
        }
    }


    private fun offerControl(command: MeterCommand) {
        startWorker()
        if (queue.offer(command)) return
        val kept = ArrayList<MeterCommand>(queue.size)
        queue.drainTo(kept)
        kept.forEach { queued ->
            if (queued is MeterCommand.Process) {
                skippedFrames.addAndGet(queued.sampleCount / channels.coerceAtLeast(1))
                windowIncomplete = true
                recycle(queued.samples)
            }
        }
        queue.offer(command)
    }


    private fun startWorker() {
        if (!running.compareAndSet(false, true)) return
        worker.execute {
            while (running.get()) {
                val command = queue.poll()
                if (command == null) {
                    Thread.sleep(4)
                    continue
                }
                when (command) {
                    is MeterCommand.Configure -> applyConfigure(command.sampleRate, command.channels)
                    MeterCommand.Reset -> applyReset()
                    MeterCommand.ResetStream -> applyResetStream()
                    MeterCommand.Release -> applyRelease()
                    is MeterCommand.Process -> {
                        analyze(command.samples, command.sampleCount)
                        recycle(command.samples)
                    }
                }
            }
        }
    }


    private fun applyConfigure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels
        previousSamples = FloatArray(this.channels)
        frameScratch = FloatArray(this.channels)
        loudnessMeter?.close()
        loudnessMeter = if (this.channels <= 2) runCatching { NativeLoudnessMeter(this.sampleRate, this.channels) }.getOrNull() else null
        applyReset()
    }


    private fun applyReset() {
        monitorFrames = 0
        monitorSumSquares = 0.0
        monitorLeftPeak = 0f
        monitorRightPeak = 0f
        monitorTruePeak = 0f
        previousSamples.fill(0f)
    }


    private fun applyResetStream() {
        queue.removeIf { command ->
            if (command is MeterCommand.Process) {
                recycle(command.samples)
                true
            } else false
        }
        applyReset()
        windowIncomplete = false
        skippedFrames.set(0)
        runCatching { loudnessMeter?.reset() }
    }


    private fun applyRelease() {
        applyResetStream()
        loudnessMeter?.close()
        loudnessMeter = null
        previousSamples = FloatArray(0)
        decodeScratch = FloatArray(0)
    }


    private fun analyze(samples: FloatArray, sampleCount: Int) {
        val width = channels.coerceAtLeast(1)
        if (frameScratch.size < width) frameScratch = FloatArray(width)
        var index = 0
        while (index < sampleCount) {
            for (channel in 0 until width) {
                frameScratch[channel] = samples.getOrElse(index + channel) { 0f }
            }
            observeFrame(frameScratch)
            index += width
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
            val incomplete = windowIncomplete || skippedFrames.get() > 0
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
                    incomplete = incomplete,
                ),
            )
            applyReset()
            windowIncomplete = skippedFrames.get() > 0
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


    private sealed class MeterCommand {
        class Configure(val sampleRate: Int, val channels: Int) : MeterCommand()
        class Process(val samples: FloatArray, val sampleCount: Int) : MeterCommand()
        data object Reset : MeterCommand()
        data object ResetStream : MeterCommand()
        data object Release : MeterCommand()
    }
}
