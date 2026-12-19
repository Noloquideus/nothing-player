package dev.noloquideus.nothingplayer.equalizer.faust

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import dev.noloquideus.nothingplayer.equalizer.AudioEngineType
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Media3 realtime processor backed by code generated from NothingFaust.dsp. */
class FaustRealtimeAudioProcessor : AudioProcessor {
    @Volatile private var settings = EqualizerSettings()
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var output = AudioProcessor.EMPTY_BUFFER
    private var handle = 0L
    private var inputEnded = false

    fun setSettings(value: EqualizerSettings) {
        settings = value
        FaustNative.setParameters(handle, value.preampDb, value.limiterEnabled)
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        FaustNative.release(handle)
        handle = FaustNative.create(inputAudioFormat.sampleRate)
        format = inputAudioFormat
        inputEnded = false
        FaustNative.setParameters(handle, settings.preampDb, settings.limiterEnabled)
        return inputAudioFormat
    }

    override fun isActive(): Boolean = format != AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(input: ByteBuffer) {
        if (!input.hasRemaining()) return
        val bytes = input.remaining()
        output = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val current = settings
        val source = input.slice().order(ByteOrder.LITTLE_ENDIAN)
        if (!current.enabled || current.engine != AudioEngineType.FAUST_DSP_ENGINE || handle == 0L) output.put(source)
        else {
            val channels = format.channelCount.coerceIn(1, 2)
            val pcm = if (format.encoding == C.ENCODING_PCM_FLOAT) {
                val values = source.asFloatBuffer(); FloatArray(values.remaining()).also { values.get(it) }
            } else {
                val values = source.asShortBuffer(); FloatArray(values.remaining()) { values.get() / 32768f }
            }
            val processed = FaustNative.process(handle, pcm, channels)
            if (processed == null) output.put(input.slice())
            else if (format.encoding == C.ENCODING_PCM_FLOAT) output.asFloatBuffer().put(processed)
            else {
                val shorts = output.asShortBuffer()
                processed.forEach { shorts.put((it.coerceIn(-1f, .9999695f) * 32768f).toInt().toShort()) }
            }
        }
        output.flip(); input.position(input.limit())
    }

    override fun getOutput(): ByteBuffer = output.also { output = AudioProcessor.EMPTY_BUFFER }
    override fun isEnded(): Boolean = inputEnded && output === AudioProcessor.EMPTY_BUFFER
    override fun queueEndOfStream() { inputEnded = true }
    override fun flush() { output = AudioProcessor.EMPTY_BUFFER; inputEnded = false }
    override fun reset() { flush(); FaustNative.release(handle); handle = 0L; format = AudioProcessor.AudioFormat.NOT_SET; settings = EqualizerSettings() }
}
