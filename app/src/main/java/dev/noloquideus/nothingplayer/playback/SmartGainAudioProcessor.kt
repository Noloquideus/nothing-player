package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt
import kotlin.math.log10

/** Pre-DSP gain stage: unity when bypassed; unmeasured audio never boosts but may receive opt-in protective attenuation. */
internal class SmartGainAudioProcessor : BaseAudioProcessor() {
    @Volatile private var targetGain = 1f
    private var currentGain = 1f
    @Volatile var gainProvider: ((Int) -> SmartGainCommand)? = null
    var onCommandProcessed: ((SmartGainCommand) -> Unit)? = null
    var onLiveGain: ((SmartGainLiveState) -> Unit)? = null
    private var reportedCommand: SmartGainCommand? = null
    private var reportFrames = 0

    fun setGain(value: Float) { targetGain = value.takeIf { it.isFinite() && it >= 0f } ?: 1f }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT)
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        // Keep the stage wired when bypassed so changing preferences needs no player rebuild.
        return inputAudioFormat
    }

    override fun onFlush() {
        val command = gainProvider?.invoke(inputAudioFormat.sampleRate)
        currentGain = command?.let { minOf(it.targetMultiplier, it.ceilingMultiplier) } ?: targetGain
        reportedCommand = null
        reportFrames = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // Media3 may pass its shared EMPTY_BUFFER while draining the pipeline.
        // BaseAudioProcessor can use that very instance before the first block.
        if (!inputBuffer.hasRemaining()) return
        val command = gainProvider?.invoke(inputAudioFormat.sampleRate)
        val ceiling = command?.ceilingMultiplier ?: targetGain
        val target = minOf(command?.targetMultiplier ?: targetGain, ceiling)
        // Protection is a hard ceiling, separate from ordinary target interpolation.
        if (currentGain > ceiling) currentGain = ceiling
        val output = replaceOutputBuffer(inputBuffer.remaining()).order(ByteOrder.nativeOrder())
        if (currentGain == 1f && target == 1f) {
            val frames = inputBuffer.remaining() / ((if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) 4 else 2) * inputAudioFormat.channelCount.coerceAtLeast(1))
            output.put(inputBuffer).flip()
            report(command, frames)
            return
        }
        inputBuffer.order(ByteOrder.nativeOrder())
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val floatPcm = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val bytes = if (floatPcm) 4 else 2
        val ramp = (inputAudioFormat.sampleRate * 0.02f).coerceAtLeast(1f)
        // Non-protective gain decreases and increases both glide in; hard attenuation above
        // is immediate so the user-requested ceiling is never delayed by a volume ramp.
        val frames = inputBuffer.remaining() / (bytes * channels)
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
        report(command, frames)
    }

    private fun report(command: SmartGainCommand?, frames: Int) {
        command ?: return
        if (frames <= 0) return
        onCommandProcessed?.invoke(command)
        val listener = onLiveGain ?: return
        reportFrames += frames
        if (reportedCommand === command && reportFrames < inputAudioFormat.sampleRate / 10) return
        reportedCommand = command
        reportFrames = 0
        listener(SmartGainLiveState(20f * log10(currentGain.coerceAtLeast(1e-12f)), command.ceilingDb,
            command.reserveDb, command.guarding, available = true))
    }
}
