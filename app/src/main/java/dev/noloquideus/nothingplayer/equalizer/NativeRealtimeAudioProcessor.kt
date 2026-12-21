package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import dev.noloquideus.nothingplayer.playback.AudioSignalMeter
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Thin PCM transport adapter. DSP implementations never depend on Media3. */
class NativeRealtimeAudioProcessor(
    private val engine: RealtimeDspEngine,
) : AudioProcessor {
    var onOutputMetrics: ((AudioSignalMetrics) -> Unit)? = null
        set(value) {
            field = value
            outputMeter.onMetrics = value
        }
    var outputGainReductionDb: () -> Float = { 0f }
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var output = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false
    private var bypassUnsupportedChannels = false
    private var engineConfigured = false
    private var settings = EqualizerSettings()
    private val outputMeter = AudioSignalMeter()
    private var sampleScratch = FloatArray(0)
    private var processedScratch = FloatArray(0)
    private var drainScratch = FloatArray(0)
    private var encodeScratch: ByteBuffer? = null
    var signalMonitoringEnabled = true

    fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        if (format == AudioProcessor.AudioFormat.NOT_SET) {
            engine.setSettings(this.settings)
            return
        }
        val shouldBypass = format.channelCount !in 1..2 && settings.engine != AudioEngineType.NOTHING_DSP
        if (shouldBypass != bypassUnsupportedChannels || (!shouldBypass && !engineConfigured)) configureEngineForFormat()
        else if (engineConfigured) engine.setSettings(this.settings)
    }


    fun engineGainReductionDb(): Float = engine.gainReductionDb()

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        format = inputAudioFormat
        outputMeter.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount.coerceAtLeast(1))
        configureEngineForFormat()
        inputEnded = false
        return inputAudioFormat
    }


    private fun configureEngineForFormat() {
        if (engineConfigured) {
            engine.close()
            engineConfigured = false
        }
        val channels = format.channelCount
        val nothingDsp = settings.engine == AudioEngineType.NOTHING_DSP
        bypassUnsupportedChannels = channels !in 1..2 && !nothingDsp
        if (bypassUnsupportedChannels) {
            DspRuntimeStatusRegistry.update(
                AudioEngineType.FIR_CONVOLUTION_ENGINE,
                DspRuntimeState.UNAVAILABLE,
                "Unsupported channel layout; native DSP bypassed",
            )
            DspRuntimeStatusRegistry.update(
                AudioEngineType.FFMPEG_AUDIO_ENGINE,
                DspRuntimeState.UNAVAILABLE,
                "Unsupported channel layout; native DSP bypassed",
            )
            DspRuntimeStatusRegistry.update(
                AudioEngineType.FAUST_DSP_ENGINE,
                DspRuntimeState.UNAVAILABLE,
                "Unsupported channel layout; native DSP bypassed",
            )
            DspRuntimeStatusRegistry.update(
                AudioEngineType.SOTF_DSP_ENGINE,
                DspRuntimeState.UNAVAILABLE,
                "Unsupported channel layout; native DSP bypassed",
            )
        } else {
            engine.configure(format.sampleRate, channels)
            engine.setSettings(settings)
            engineConfigured = true
        }
    }

    override fun isActive(): Boolean = format != AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(input: ByteBuffer) {
        if (!input.hasRemaining()) return
        val source = input.slice().order(ByteOrder.LITTLE_ENDIAN)
        val sampleCount = if (format.encoding == C.ENCODING_PCM_FLOAT) source.remaining() / 4 else source.remaining() / 2
        if (sampleScratch.size < sampleCount) {
            sampleScratch = FloatArray(sampleCount)
            DspPerformanceMonitor.recordAllocation()
        }
        val samples = sampleScratch
        if (format.encoding == C.ENCODING_PCM_FLOAT) {
            source.asFloatBuffer().get(samples, 0, sampleCount)
        } else {
            val values = source.asShortBuffer()
            for (index in 0 until sampleCount) samples[index] = values.get() / 32768f
        }
        val frame = if (sampleCount == samples.size) samples else samples.copyOf(sampleCount)
        val needed = sampleCount + engine.pendingOutputSamples() + 8_192
        if (processedScratch.size < needed) {
            processedScratch = FloatArray(needed)
            DspPerformanceMonitor.recordAllocation()
        }
        val started = System.nanoTime()
        var processedCount = if (bypassUnsupportedChannels) {
            frame.copyInto(processedScratch)
            sampleCount
        } else engine.processInto(frame, processedScratch)
        while (!bypassUnsupportedChannels && engine.pendingOutputSamples() > 0 && processedCount < processedScratch.size) {
            val room = processedScratch.size - processedCount
            if (drainScratch.size < room) {
                drainScratch = FloatArray(room)
                DspPerformanceMonitor.recordAllocation()
            }
            val extra = engine.drainPendingInto(drainScratch, room)
            if (extra <= 0) break
            drainScratch.copyInto(processedScratch, processedCount, 0, extra)
            processedCount += extra
        }
        DspPerformanceMonitor.recordProcess(
            sampleRate = format.sampleRate,
            frames = sampleCount / format.channelCount.coerceAtLeast(1),
            elapsedNs = System.nanoTime() - started,
            activeFilters = engine.activeFilterCount(),
            fifoOccupancy = engine.fifoOccupancy(),
            latencySamples = engine.latencySamples(),
        )
        outputMeter.gainReductionDb = outputGainReductionDb()
        outputMeter.excludesSystemPostEffect = settings.engine == AudioEngineType.ANDROID_AUDIO_FX || PcmOwnerCoordinator.ownsAudioFx()
        if (signalMonitoringEnabled) outputMeter.observeInterleaved(processedScratch, processedCount)
        output = encode(processedScratch, processedCount)
        output.position(0)
        input.position(input.limit())
    }

    private fun encode(samples: FloatArray, sampleCount: Int = samples.size): ByteBuffer {
        if (sampleCount <= 0) return AudioProcessor.EMPTY_BUFFER
        val bytesPerSample = if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val bytes = sampleCount * bytesPerSample
        val existing = encodeScratch
        val buffer = if (existing != null && existing.capacity() >= bytes) existing else ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN).also {
            encodeScratch = it
            DspPerformanceMonitor.recordAllocation()
        }
        buffer.clear()
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        if (format.encoding == C.ENCODING_PCM_FLOAT) buffer.asFloatBuffer().put(samples, 0, sampleCount)
        else buffer.asShortBuffer().let { target ->
            for (index in 0 until sampleCount) target.put((samples[index].coerceIn(-1f, .9999695f) * 32768f).toInt().toShort())
        }
        buffer.limit(bytes)
        buffer.position(0)
        return buffer
    }

    override fun getOutput(): ByteBuffer = output.also { output = AudioProcessor.EMPTY_BUFFER }
    override fun isEnded(): Boolean = inputEnded && !output.hasRemaining()
    override fun queueEndOfStream() {
        val tail = if (bypassUnsupportedChannels) floatArrayOf() else engine.drain()
        if (tail.isNotEmpty()) {
            outputMeter.gainReductionDb = outputGainReductionDb()
            outputMeter.excludesSystemPostEffect = settings.engine == AudioEngineType.ANDROID_AUDIO_FX || PcmOwnerCoordinator.ownsAudioFx()
            if (signalMonitoringEnabled) outputMeter.observeInterleaved(tail)
            output = encode(tail)
        }
        inputEnded = true
    }
    override fun flush() { output = AudioProcessor.EMPTY_BUFFER; inputEnded = false; outputMeter.resetStream(); if (engineConfigured) engine.reset() }
    override fun reset() { flush(); if (engineConfigured) engine.close(); engineConfigured = false; outputMeter.release(); format = AudioProcessor.AudioFormat.NOT_SET; bypassUnsupportedChannels = false }
}
