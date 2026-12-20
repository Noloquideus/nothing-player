package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer

/**
 * Complete realtime effects chain shared by the selectable non-platform engines.
 * Keeping the signal path in one tested processor prevents FFmpeg and FAUST from
 * silently dropping EQ bands, compressor, stereo width, bass and limiter settings.
 */
class FullEffectsAudioProcessor : AudioProcessor {
    private val delegate = ParametricEqAudioProcessor()
    private var active = false

    init { delegate.setStandaloneMode(true) }

    fun setSettings(value: EqualizerSettings) {
        // ParametricEqAudioProcessor owns the complete chain; the outer engine
        // determines whether this processor is fed or bypassed.
        delegate.setSettings(value)
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        active = true
        return delegate.configure(inputAudioFormat)
    }

    override fun isActive(): Boolean = active
    override fun queueInput(input: ByteBuffer) = delegate.queueInput(input)
    override fun getOutput(): ByteBuffer = delegate.getOutput()
    override fun isEnded(): Boolean = delegate.isEnded()
    override fun queueEndOfStream() = delegate.queueEndOfStream()
    override fun flush() = delegate.flush()
    override fun reset() {
        delegate.reset()
        active = false
    }
}
