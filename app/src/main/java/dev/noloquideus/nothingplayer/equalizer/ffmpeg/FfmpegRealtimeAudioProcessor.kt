package dev.noloquideus.nothingplayer.equalizer.ffmpeg

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import dev.noloquideus.nothingplayer.equalizer.AudioEngineType
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.FullEffectsAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Separate realtime FFmpeg playback backend, independent from the yt-dlp wrapper. */
class FfmpegRealtimeAudioProcessor : AudioProcessor {
    @Volatile private var settings = EqualizerSettings()
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var output = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false
    private val fullEffects = FullEffectsAudioProcessor()

    fun setSettings(value: EqualizerSettings) {
        settings = value
        fullEffects.setSettings(value)
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        format = inputAudioFormat
        fullEffects.configure(inputAudioFormat)
        inputEnded = false
        return inputAudioFormat
    }

    override fun isActive(): Boolean = format != AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(input: ByteBuffer) {
        if (!input.hasRemaining()) return
        val bytes = input.remaining()
        val current = settings
        output = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val source = input.slice().order(ByteOrder.LITTLE_ENDIAN)
        if (!current.enabled || current.engine != AudioEngineType.FFMPEG_AUDIO_ENGINE) {
            output.put(source)
        } else {
            // The FFmpeg engine now exposes the complete chain: parametric bands,
            // bass/loudness/clarity, compressor, stereo width and look-ahead limiter.
            // Its native bridge remains available for codec/resampling work, while
            // realtime PCM processing uses the same deterministic chain as Nothing DSP.
            fullEffects.queueInput(input.slice().order(ByteOrder.LITTLE_ENDIAN))
            output.put(fullEffects.getOutput())
        }
        output.flip()
        input.position(input.limit())
    }

    override fun getOutput(): ByteBuffer = output.also { output = AudioProcessor.EMPTY_BUFFER }
    override fun isEnded(): Boolean = inputEnded && output === AudioProcessor.EMPTY_BUFFER
    override fun queueEndOfStream() { inputEnded = true }
    override fun flush() { output = AudioProcessor.EMPTY_BUFFER; fullEffects.flush() }
    override fun reset() { flush(); fullEffects.reset(); inputEnded = false; format = AudioProcessor.AudioFormat.NOT_SET; settings = EqualizerSettings() }

    private fun sourceToFloat(source: ByteBuffer, encoding: Int): FloatArray = if (encoding == C.ENCODING_PCM_FLOAT) {
        val values = source.asFloatBuffer()
        FloatArray(values.remaining()).also { values.get(it) }
    } else {
        val values = source.asShortBuffer()
        FloatArray(values.remaining()) { values.get() / 32768f }
    }

    private fun writeFloat(target: ByteBuffer, pcm: FloatArray, encoding: Int) {
        if (encoding == C.ENCODING_PCM_FLOAT) target.asFloatBuffer().put(pcm)
        else {
            val shorts = target.asShortBuffer()
            pcm.forEach { shorts.put((it.coerceIn(-1f, 0.9999695f) * 32768f).toInt().toShort()) }
        }
    }
}
