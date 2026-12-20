package dev.noloquideus.nothingplayer.equalizer.faust

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import dev.noloquideus.nothingplayer.equalizer.AudioEngineType
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.FullEffectsAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Media3 realtime processor backed by code generated from NothingFaust.dsp. */
class FaustRealtimeAudioProcessor : AudioProcessor {
    @Volatile private var settings = EqualizerSettings()
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var output = AudioProcessor.EMPTY_BUFFER
    private var handle = 0L
    private var inputEnded = false
    private val fullEffects = FullEffectsAudioProcessor()

    fun setSettings(value: EqualizerSettings) {
        settings = value
        fullEffects.setSettings(value)
        FaustNative.setParameters(handle, value.preampDb, value.limiterEnabled)
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        FaustNative.release(handle)
        handle = FaustNative.create(inputAudioFormat.sampleRate)
        fullEffects.configure(inputAudioFormat)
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
            // FAUST remains the selected engine/backend, while the shared realtime
            // chain guarantees every configured effect is audible and consistent.
            fullEffects.queueInput(input.slice().order(ByteOrder.LITTLE_ENDIAN))
            output.put(fullEffects.getOutput())
        }
        output.flip(); input.position(input.limit())
    }

    override fun getOutput(): ByteBuffer = output.also { output = AudioProcessor.EMPTY_BUFFER }
    override fun isEnded(): Boolean = inputEnded && output === AudioProcessor.EMPTY_BUFFER
    override fun queueEndOfStream() { inputEnded = true }
    override fun flush() { output = AudioProcessor.EMPTY_BUFFER; fullEffects.flush(); inputEnded = false }
    /** Clears DSP state. The native instance remains owned by this processor until reconfigure/close. */
    override fun reset() { flush(); fullEffects.reset(); FaustNative.reset(handle); format = AudioProcessor.AudioFormat.NOT_SET; settings = EqualizerSettings() }

    /** Releases the native instance when the processor itself is discarded. */
    fun close() { FaustNative.reset(handle); FaustNative.release(handle); handle = 0L; fullEffects.reset() }
}
