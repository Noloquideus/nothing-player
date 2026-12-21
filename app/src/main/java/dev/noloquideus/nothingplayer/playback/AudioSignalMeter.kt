package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.C
import dev.noloquideus.nothingplayer.dna.NativeLoudnessMeter
import dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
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
    private val loudnessMeters = ConcurrentHashMap<Int, NativeLoudnessMeter>()
    private var decodeScratch = FloatArray(0)
    private val control = ConcurrentLinkedQueue<MeterCommand>()
    private val audio = ArrayBlockingQueue<MeterCommand.Process>(16)
    private val wake = ArrayBlockingQueue<Boolean>(1)
    private val pool = ArrayBlockingQueue<FloatArray>(8)
    private val running = AtomicBoolean(false)
    private val released = AtomicBoolean(false)
    private val skippedFrames = AtomicInteger(0)
    private val streamEpoch = AtomicInteger(0)
    private val workerGeneration = AtomicInteger(0)
    @Volatile private var activeEpoch = 0
    @Volatile private var windowIncomplete = false
    @Volatile private var worker: ExecutorService = newWorker()


    fun skippedFrameCount(): Int = skippedFrames.get()


    fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(1)
        this.channels = channels.coerceAtLeast(1)
        released.set(false)
        startWorker()
        val epoch = streamEpoch.incrementAndGet()
        offerControl(MeterCommand.Configure(epoch, this.sampleRate, this.channels))
    }


    fun observeByteBuffer(buffer: ByteBuffer, encoding: Int) {
        if (onMetrics == null || !buffer.hasRemaining()) return
        val source = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
        val sampleCount = if (encoding == C.ENCODING_PCM_FLOAT) source.remaining() / 4 else source.remaining() / 2
        var scratch = decodeScratch
        if (scratch.size < sampleCount) {
            scratch = FloatArray(sampleCount)
            decodeScratch = scratch
            DspPerformanceMonitor.recordAllocation()
        }
        if (encoding == C.ENCODING_PCM_FLOAT) {
            source.asFloatBuffer().get(scratch, 0, sampleCount)
        } else {
            val values = source.asShortBuffer()
            for (index in 0 until sampleCount) scratch[index] = values.get() / 32768f
        }
        observeInterleavedInternal(scratch, sampleCount)
    }


    fun observeInterleaved(samples: FloatArray) {
        observeInterleaved(samples, samples.size)
    }


    fun observeInterleaved(samples: FloatArray, sampleCount: Int) {
        observeInterleavedInternal(samples, sampleCount)
    }


    fun reset() {
        offerControl(MeterCommand.Reset(streamEpoch.get()))
    }


    fun resetStream() {
        val epoch = streamEpoch.incrementAndGet()
        offerControl(MeterCommand.ResetStream(epoch, sampleRate, channels))
    }


    fun release() {
        released.set(true)
        offerControl(MeterCommand.Release)
    }


    private fun observeInterleavedInternal(samples: FloatArray, sampleCount: Int) {
        if (onMetrics == null || sampleCount <= 0 || released.get()) return
        startWorker()
        val copy = obtain(sampleCount)
        samples.copyInto(copy, endIndex = sampleCount)
        val command = MeterCommand.Process(copy, sampleCount, streamEpoch.get())
        if (!audio.offer(command)) {
            skippedFrames.addAndGet(sampleCount / channels.coerceAtLeast(1))
            windowIncomplete = true
            recycle(copy)
        } else signalWorker()
    }


    private fun offerControl(command: MeterCommand) {
        startWorker()
        control.offer(command)
        signalWorker()
    }


    private fun signalWorker() {
        wake.offer(true)
    }


    private fun startWorker() {
        if (released.get() && control.peek() !is MeterCommand.Release) return
        if (worker.isShutdown || worker.isTerminated) {
            worker = newWorker()
            workerGeneration.incrementAndGet()
        }
        if (!running.compareAndSet(false, true)) return
        val generation = workerGeneration.get()
        try {
            worker.execute {
                runWorker(generation)
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            running.set(false)
            worker = newWorker()
            workerGeneration.incrementAndGet()
            val retryGeneration = workerGeneration.get()
            if (running.compareAndSet(false, true)) worker.execute { runWorker(retryGeneration) }
        }
    }


    private fun runWorker(generation: Int) {
            try {
                while (running.get() && workerGeneration.get() == generation) {
                    if (control.isEmpty() && audio.isEmpty()) wake.take()
                    drainControl(generation)
                    if (!running.get() || workerGeneration.get() != generation) break
                    while (true) {
                        val command = audio.poll() ?: break
                        try {
                            if (command.epoch != activeEpoch) continue
                            analyze(command.samples, command.sampleCount, generation)
                        } finally {
                            recycle(command.samples)
                        }
                    }
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (_: Throwable) {
            } finally {
                closeLoudnessMeter(generation)
                if (workerGeneration.get() == generation) running.set(false)
            }
    }


    private fun drainControl(generation: Int): Boolean {
        var handled = false
        while (true) {
            val command = control.poll() ?: return handled
            handled = true
            try {
                when (command) {
                    is MeterCommand.Configure -> applyConfigure(command, generation)
                    is MeterCommand.Reset -> if (command.epoch == activeEpoch) applyReset()
                    is MeterCommand.ResetStream -> applyResetStream(command, generation)
                    MeterCommand.Release -> applyRelease(generation)
                    is MeterCommand.Process -> recycle(command.samples)
                }
            } catch (_: Throwable) {
                if (command is MeterCommand.Process) recycle(command.samples)
            }
            if (!running.get()) return true
        }
    }


    private fun applyConfigure(command: MeterCommand.Configure, generation: Int) {
        dropAudioBefore(command.epoch)
        activeEpoch = command.epoch
        sampleRate = command.sampleRate
        channels = command.channels
        previousSamples = FloatArray(channels)
        frameScratch = FloatArray(channels)
        closeLoudnessMeter(generation)
        if (channels <= 2) runCatching { NativeLoudnessMeter(sampleRate, channels) }.getOrNull()?.let { loudnessMeters[generation] = it }
        applyReset()
        windowIncomplete = false
        skippedFrames.set(0)
    }


    private fun applyReset() {
        monitorFrames = 0
        monitorSumSquares = 0.0
        monitorLeftPeak = 0f
        monitorRightPeak = 0f
        monitorTruePeak = 0f
        previousSamples.fill(0f)
    }


    private fun applyResetStream(command: MeterCommand.ResetStream, generation: Int) {
        dropAudioBefore(command.epoch)
        activeEpoch = command.epoch
        sampleRate = command.sampleRate
        channels = command.channels
        applyReset()
        windowIncomplete = false
        skippedFrames.set(0)
        runCatching { loudnessMeters[generation]?.reset() }
    }


    private fun dropAudioBefore(epoch: Int) {
        val kept = ArrayList<MeterCommand.Process>(audio.size)
        audio.drainTo(kept)
        kept.forEach { queued ->
            if (queued.epoch < epoch) recycle(queued.samples)
            else audio.offer(queued)
        }
    }


    private fun applyRelease(generation: Int) {
        if (!released.get()) return
        dropAudioBefore(Int.MAX_VALUE)
        closeLoudnessMeter(generation)
        previousSamples = FloatArray(0)
        applyReset()
        workerGeneration.incrementAndGet()
        running.set(false)
        wake.offer(true)
        worker.shutdownNow()
    }


    private fun closeLoudnessMeter(generation: Int) {
        runCatching { loudnessMeters.remove(generation)?.close() }
    }


    private fun analyze(samples: FloatArray, sampleCount: Int, generation: Int) {
        val width = channels.coerceAtLeast(1)
        if (frameScratch.size < width) frameScratch = FloatArray(width)
        var index = 0
        while (index < sampleCount) {
            for (channel in 0 until width) {
                frameScratch[channel] = samples.getOrElse(index + channel) { 0f }
            }
            observeFrame(frameScratch, generation)
            index += width
        }
    }


    private fun observeFrame(frame: FloatArray, generation: Int) {
        if (frame.isEmpty()) return
        monitorLeftPeak = maxOf(monitorLeftPeak, abs(frame[0]))
        monitorRightPeak = maxOf(monitorRightPeak, abs(frame.getOrElse(1) { frame[0] }))
        monitorSumSquares += frame.sumOf { it.toDouble() * it.toDouble() } / frame.size
        loudnessMeters[generation]?.accept(frame)
        val samplePeak = frame.maxOf { abs(it) }
        monitorTruePeak = maxOf(monitorTruePeak, samplePeak)
        frame.copyInto(previousSamples)
        monitorFrames++
        if (monitorFrames >= (sampleRate / 20).coerceAtLeast(1)) {
            fun db(value: Float) = (20f * log10(value.coerceAtLeast(1e-6f))).coerceIn(-120f, 6f)
            val rms = sqrt(monitorSumSquares / monitorFrames).toFloat()
            val loudness = runCatching { loudnessMeters[generation]?.snapshot() }.getOrNull()
            val nativeTruePeak = loudness?.truePeakDbtp
            val truePeakLinear = nativeTruePeak?.let { Math.pow(10.0, it / 20.0).toFloat() }
            val incomplete = windowIncomplete || skippedFrames.get() > 0
            val publishedEpoch = activeEpoch
            if (publishedEpoch == streamEpoch.get()) {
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
            }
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


    private fun newWorker(): ExecutorService = Executors.newSingleThreadExecutor { task ->
        Thread(task, "nothing-signal-monitor").apply { isDaemon = true }
    }


    private sealed class MeterCommand {
        class Configure(val epoch: Int, val sampleRate: Int, val channels: Int) : MeterCommand()
        class Process(val samples: FloatArray, val sampleCount: Int, val epoch: Int) : MeterCommand()
        class Reset(val epoch: Int) : MeterCommand()
        class ResetStream(val epoch: Int, val sampleRate: Int, val channels: Int) : MeterCommand()
        data object Release : MeterCommand()
    }
}
