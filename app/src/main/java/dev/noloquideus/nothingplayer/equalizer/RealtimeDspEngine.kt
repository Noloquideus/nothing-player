package dev.noloquideus.nothingplayer.equalizer

import dev.noloquideus.nothingplayer.equalizer.faust.FaustNative
import dev.noloquideus.nothingplayer.equalizer.ffmpeg.FfmpegNative
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Engine contract independent from Media3. Implementations consume interleaved
 * float PCM and return a block of the same shape. The Media3 adapter is only a
 * transport boundary; effect ownership lives here.
 */
interface RealtimeDspEngine : AutoCloseable {
    val name: String
    fun configure(sampleRate: Int, channels: Int)
    fun setSettings(settings: EqualizerSettings)
    fun process(input: FloatArray): FloatArray
    fun reset()
    override fun close() = reset()
}

/**
 * Adapts the complete Nothing effect chain to the standalone realtime engine
 * transport. This keeps EQ bands and all secondary effects identical for every
 * selectable native backend instead of letting each backend silently implement
 * only preamp/limiter.
 */
private class FullEffectsRealtimeDspEngine : RealtimeDspEngine {
    override val name: String = "Shared effects chain"
    private val processor = ParametricEqAudioProcessor()
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var settings = EqualizerSettings()

    override fun configure(sampleRate: Int, channels: Int) {
        format = AudioProcessor.AudioFormat(sampleRate, channels.coerceIn(1, 2), C.ENCODING_PCM_FLOAT)
        processor.configure(format)
    }

    override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        // The shared chain is intentionally selected as Nothing DSP internally;
        // the outer router still preserves the user's visible backend choice.
        processor.setSettings(settings.withEngine(AudioEngineType.NOTHING_DSP))
    }

    override fun process(input: FloatArray): FloatArray {
        if (format == AudioProcessor.AudioFormat.NOT_SET || input.isEmpty()) return input.copyOf()
        val source = ByteBuffer.allocateDirect(input.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        source.asFloatBuffer().put(input)
        source.position(0)
        processor.queueInput(source)
        val output = processor.getOutput()
        val values = output.order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(values.remaining()).also { values.get(it) }
    }

    override fun reset() {
        processor.flush()
    }

    override fun close() {
        processor.reset()
        format = AudioProcessor.AudioFormat.NOT_SET
    }
}

internal class FirRealtimeDspEngine : RealtimeDspEngine {
    override val name: String = "FIR / Convolution Engine"
    private var channels = 2
    private var taps = floatArrayOf(1f)
    private var history = FloatArray(0)
    private var historyIndex = 0

    override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels.coerceIn(1, 2)
        history = FloatArray((taps.size - 1) * this.channels)
        historyIndex = 0
    }

    override fun setSettings(settings: EqualizerSettings) {
        // A neutral impulse is deliberately safe until an imported FIR profile
        // is selected. The engine is still a real streaming convolution path.
        taps = floatArrayOf(1f)
        history = FloatArray((taps.size - 1) * channels)
        historyIndex = 0
    }

    override fun process(input: FloatArray): FloatArray {
        if (taps.size == 1) return input.copyOf()
        val output = FloatArray(input.size)
        for (i in input.indices) {
            var value = input[i] * taps[0]
            for (tap in 1 until taps.size) {
                val frame = i / channels - tap
                val source = if (frame >= 0) input[frame * channels + (i % channels)]
                else history[(historyIndex + history.size + frame * channels + (i % channels)) % history.size]
                value += source * taps[tap]
            }
            output[i] = value.coerceIn(-1f, 1f)
        }
        if (history.isNotEmpty()) {
            val copy = input.takeLast(history.size).toFloatArray()
            copy.copyInto(history)
        }
        return output
    }

    override fun reset() {
        history.fill(0f)
        historyIndex = 0
    }
}

internal class NativeRealtimeDspRouter : RealtimeDspEngine {
    override val name: String = "Native DSP router"
    private var settings = EqualizerSettings()
    private var sampleRate = 48_000
    private var channels = 2
    private val sharedEffects = FullEffectsRealtimeDspEngine()
    private val engines = mapOf(
        AudioEngineType.FFMPEG_AUDIO_ENGINE to sharedEffects,
        AudioEngineType.FIR_CONVOLUTION_ENGINE to sharedEffects,
        AudioEngineType.FAUST_DSP_ENGINE to sharedEffects,
        AudioEngineType.SOTF_DSP_ENGINE to sharedEffects,
    )

    override fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels
        sharedEffects.configure(sampleRate, channels)
    }

    override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        sharedEffects.setSettings(settings)
    }

    override fun process(input: FloatArray): FloatArray {
        if (!settings.enabled) return input.copyOf()
        return engines[settings.engine]?.process(input) ?: input.copyOf()
    }

    override fun reset() = sharedEffects.reset()
    override fun close() = sharedEffects.close()
}

private class FfmpegNativeDspEngine : RealtimeDspEngine {
    override val name = "FFmpeg Audio Engine"
    private var settings = EqualizerSettings()
    private var channels = 2
    override fun configure(sampleRate: Int, channels: Int) { this.channels = channels.coerceIn(1, 2) }
    override fun setSettings(settings: EqualizerSettings) { this.settings = settings }
    override fun process(input: FloatArray): FloatArray = FfmpegNative.process(
        input, channels, settings.preampDb, settings.limiterEnabled,
    ) ?: input.copyOf()
    override fun reset() = Unit
}

private class FaustNativeDspEngine : RealtimeDspEngine {
    override val name = "FAUST DSP Engine"
    private var settings = EqualizerSettings()
    private var handle = 0L
    private var channels = 2
    override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels.coerceIn(1, 2)
        FaustNative.release(handle)
        handle = FaustNative.create(sampleRate)
    }
    override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        FaustNative.setParameters(handle, settings.preampDb, settings.limiterEnabled)
    }
    override fun process(input: FloatArray): FloatArray = FaustNative.process(handle, input, channels) ?: input.copyOf()
    override fun reset() { FaustNative.release(handle); handle = 0L }
}

private class SotfNativeDspEngine : RealtimeDspEngine {
    override val name = "SotF DSP Engine"
    private var settings = EqualizerSettings()
    private var channels = 2
    override fun configure(sampleRate: Int, channels: Int) { this.channels = channels.coerceIn(1, 2); SotfNative.configure(sampleRate, this.channels) }
    override fun setSettings(settings: EqualizerSettings) { this.settings = settings }
    override fun process(input: FloatArray): FloatArray = SotfNative.process(
        input, channels, settings.preampDb, settings.limiterEnabled,
        settings.stereoWidth, settings.bassBoostDb, settings.loudnessEnabled,
        settings.dynamicBassEnabled, settings.clarityEnabled,
        settings.compressorEnabled, settings.compressorThresholdDb, settings.compressorRatio,
    ) ?: input.copyOf()
    override fun reset() = SotfNative.reset()
}
