package dev.noloquideus.nothingplayer.equalizer.ffmpeg

import androidx.media3.common.audio.AudioProcessor
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.FfmpegNativeDspEngine
import dev.noloquideus.nothingplayer.equalizer.NativeRealtimeAudioProcessor
import java.nio.ByteBuffer

/** Media3 transport adapter for the independent libavfilter-backed DSP engine. */
class FfmpegRealtimeAudioProcessor : AudioProcessor {
    private val delegate = NativeRealtimeAudioProcessor(FfmpegNativeDspEngine())

    fun setSettings(value: EqualizerSettings) = delegate.setSettings(value)

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        delegate.configure(inputAudioFormat)

    override fun isActive(): Boolean = delegate.isActive()

    override fun queueInput(input: ByteBuffer) = delegate.queueInput(input)

    override fun getOutput(): ByteBuffer = delegate.getOutput()
    override fun isEnded(): Boolean = delegate.isEnded()
    override fun queueEndOfStream() = delegate.queueEndOfStream()
    override fun flush() = delegate.flush()
    override fun reset() = delegate.reset()
}
