package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Thin PCM transport adapter. DSP implementations never depend on Media3. */
class NativeRealtimeAudioProcessor(
    private val engine: RealtimeDspEngine,
) : AudioProcessor {
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var output = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false

    fun setSettings(settings: EqualizerSettings) { engine.setSettings(settings) }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        format = inputAudioFormat
        engine.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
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
        val processed = engine.process(samples)
        output = ByteBuffer.allocateDirect(input.remaining()).order(ByteOrder.LITTLE_ENDIAN)
        if (format.encoding == C.ENCODING_PCM_FLOAT) output.asFloatBuffer().put(processed)
        else output.asShortBuffer().let { target -> processed.forEach { target.put((it.coerceIn(-1f, .9999695f) * 32768f).toInt().toShort()) } }
        output.position(0)
        output.limit(input.remaining())
        input.position(input.limit())
    }

    override fun getOutput(): ByteBuffer = output.also { output = AudioProcessor.EMPTY_BUFFER }
    override fun isEnded(): Boolean = inputEnded && output === AudioProcessor.EMPTY_BUFFER
    override fun queueEndOfStream() { inputEnded = true }
    override fun flush() { output = AudioProcessor.EMPTY_BUFFER; inputEnded = false; engine.reset() }
    override fun reset() { flush(); engine.close(); format = AudioProcessor.AudioFormat.NOT_SET }
}
