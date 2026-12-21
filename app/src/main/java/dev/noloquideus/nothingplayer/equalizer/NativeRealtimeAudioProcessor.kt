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
    private var settings = EqualizerSettings()
    private val outputMeter = AudioSignalMeter()

    fun setSettings(settings: EqualizerSettings) {
        val sampleRate = format.sampleRate.takeIf { it > 0 } ?: 48_000
        this.settings = settings.acceptedForRuntime(sampleRate)
        engine.setSettings(this.settings)
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        format = inputAudioFormat
        outputMeter.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount.coerceAtLeast(1))
        bypassUnsupportedChannels = inputAudioFormat.channelCount !in 1..2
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
            engine.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        }
        inputEnded = false
        return inputAudioFormat
    }

    override fun isActive(): Boolean = format != AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(input: ByteBuffer) {
        if (!input.hasRemaining()) return
        val source = input.slice().order(ByteOrder.LITTLE_ENDIAN)
        val samples = if (format.encoding == C.ENCODING_PCM_FLOAT) {
            val values = source.asFloatBuffer()
            FloatArray(values.remaining()).also { values.get(it) }
        } else {
            val values = source.asShortBuffer()
            FloatArray(values.remaining()) { values.get() / 32768f }
        }
        val processed = if (bypassUnsupportedChannels) samples else engine.process(samples)
        outputMeter.gainReductionDb = outputGainReductionDb()
        outputMeter.excludesSystemPostEffect = settings.engine == AudioEngineType.ANDROID_AUDIO_FX || PcmOwnerCoordinator.ownsAudioFx()
        outputMeter.observeInterleaved(processed)
        output = encode(processed)
        output.position(0)
        input.position(input.limit())
    }

    private fun encode(samples: FloatArray): ByteBuffer {
        if (samples.isEmpty()) return AudioProcessor.EMPTY_BUFFER
        val bytesPerSample = if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val buffer = ByteBuffer.allocateDirect(samples.size * bytesPerSample).order(ByteOrder.LITTLE_ENDIAN)
        if (format.encoding == C.ENCODING_PCM_FLOAT) buffer.asFloatBuffer().put(samples)
        else buffer.asShortBuffer().let { target -> samples.forEach { target.put((it.coerceIn(-1f, .9999695f) * 32768f).toInt().toShort()) } }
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
            outputMeter.observeInterleaved(tail)
            output = encode(tail)
        }
        inputEnded = true
    }
    override fun flush() { output = AudioProcessor.EMPTY_BUFFER; inputEnded = false; outputMeter.reset(); if (!bypassUnsupportedChannels) engine.reset() }
    override fun reset() { flush(); if (!bypassUnsupportedChannels) engine.close(); outputMeter.release(); format = AudioProcessor.AudioFormat.NOT_SET; bypassUnsupportedChannels = false }
}
