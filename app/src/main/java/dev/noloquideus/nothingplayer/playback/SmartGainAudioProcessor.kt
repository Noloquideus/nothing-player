package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** Single shared pre-DSP gain stage, with unity passthrough when disabled or unmeasured. */
internal class SmartGainAudioProcessor : BaseAudioProcessor() {
    @Volatile private var targetGain = 1f
    private var currentGain = 1f

    fun setGain(value: Float) { targetGain = value.takeIf { it.isFinite() && it >= 0f } ?: 1f }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT)
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        // Keep the stage wired when bypassed so changing preferences needs no player rebuild.
        return inputAudioFormat
    }

    override fun onFlush() { currentGain = targetGain }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // Media3 may pass its shared EMPTY_BUFFER while draining the pipeline.
        // BaseAudioProcessor can use that very instance before the first block.
        if (!inputBuffer.hasRemaining()) return
        val target = targetGain
        val output = replaceOutputBuffer(inputBuffer.remaining()).order(ByteOrder.nativeOrder())
        if (currentGain == 1f && target == 1f) {
            output.put(inputBuffer).flip()
            return
        }
        inputBuffer.order(ByteOrder.nativeOrder())
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val floatPcm = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val bytes = if (floatPcm) 4 else 2
        val ramp = (inputAudioFormat.sampleRate * 0.02f).coerceAtLeast(1f)
        // Apply protective attenuation immediately; increases glide in over ~20 ms.
        if (target < currentGain) currentGain = target
        while (inputBuffer.remaining() >= bytes * channels) {
            val delta = target - currentGain
            currentGain = if (kotlin.math.abs(delta) < .00001f) target else currentGain + delta / ramp
            repeat(channels) {
                if (floatPcm) {
                    output.putFloat((inputBuffer.float * currentGain).coerceIn(-1f, 1f))
                } else {
                    val sample = (inputBuffer.short * currentGain).roundToInt().coerceIn(-32768, 32767)
                    output.putShort(sample.toShort())
                }
            }
        }
        if (inputBuffer.hasRemaining()) output.put(inputBuffer)
        output.flip()
    }
}
