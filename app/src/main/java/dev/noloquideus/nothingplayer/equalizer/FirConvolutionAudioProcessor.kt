package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Bounded, streaming direct-FIR convolution for Media3 PCM audio.
 *
 * The processor keeps only [ConvolutionImpulseResponse.MAX_TAP_COUNT] samples
 * per channel and carries that history across input buffers. The final
 * [tapCount - 1] zero-input frames are emitted at end of stream so a finite IR
 * is not cut off. It supports PCM 16-bit and PCM float input without changing
 * the channel layout.
 */
class FirConvolutionAudioProcessor(
    impulseResponse: ConvolutionImpulseResponse = ConvolutionImpulseResponse.identity(),
) : AudioProcessor {
    @Volatile
    private var selectedImpulseResponse: ConvolutionImpulseResponse = impulseResponse

    @Volatile
    private var kernelRevision: Int = 0

    private var configuredRevision = -1
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var taps = emptyArray<FloatArray>()
    private var history = emptyArray<FloatArray>()
    private var historyPosition = 0
    private var output = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false
    @Volatile private var enabled = true

    fun setEnabled(value: Boolean) { enabled = value }

    /** Returns the immutable IR currently selected for the next processing pass. */
    fun impulseResponse(): ConvolutionImpulseResponse = selectedImpulseResponse

    /**
     * Replaces the IR. The streaming history is reset before the new kernel is
     * used, preventing samples processed with two different kernels from being
     * mixed together.
     */
    fun setImpulseResponse(value: ConvolutionImpulseResponse) {
        selectedImpulseResponse = value
        kernelRevision += 1
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        require(inputAudioFormat.channelCount > 0) { "PCM must contain at least one channel" }
        val response = selectedImpulseResponse
        validateResponse(response, inputAudioFormat)
        format = inputAudioFormat
        configuredRevision = kernelRevision
        taps = Array(inputAudioFormat.channelCount) { response.tapsForChannel(it, inputAudioFormat.channelCount) }
        resetHistory()
        output = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
        return inputAudioFormat
    }

    override fun isActive(): Boolean = format != AudioProcessor.AudioFormat.NOT_SET && taps.isNotEmpty()

    override fun queueInput(input: ByteBuffer) {
        check(format != AudioProcessor.AudioFormat.NOT_SET) { "configure must be called first" }
        check(!inputEnded) { "Cannot queue input after end of stream" }
        ensureCurrentKernel()

        val frameBytes = format.bytesPerFrame
        val completeBytes = input.remaining() - (input.remaining() % frameBytes)
        if (completeBytes == 0) return

        val source = input.slice().order(ByteOrder.LITTLE_ENDIAN)
        source.limit(completeBytes)
        output = ByteBuffer.allocateDirect(completeBytes).order(ByteOrder.LITTLE_ENDIAN)
        if (!enabled) {
            output.put(source)
            output.flip()
            input.position(input.position() + completeBytes)
            return
        }
        if (format.encoding == C.ENCODING_PCM_FLOAT) {
            processFloat(source, output)
        } else {
            processPcm16(source, output)
        }
        output.limit(completeBytes)
        output.position(0)
        input.position(input.position() + completeBytes)
    }

    @Deprecated("Required by the Media3 AudioProcessor contract", level = DeprecationLevel.WARNING)
    override fun queueEndOfStream() {
        if (inputEnded) return
        inputEnded = true
        if (format == AudioProcessor.AudioFormat.NOT_SET || taps.isEmpty()) return

        val tailFrames = taps.maxOf(FloatArray::size) - 1
        if (tailFrames <= 0) return
        ensureCurrentKernel()
        val bytesPerSample = if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val bytes = tailFrames * format.channelCount * bytesPerSample
        output = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val frame = FloatArray(format.channelCount)
        repeat(tailFrames) {
            frame.fill(0f)
            processFrame(frame)
            if (format.encoding == C.ENCODING_PCM_FLOAT) {
                frame.forEach { output.putFloat(it) }
            } else {
                frame.forEach { output.putShort(toPcm16(it)) }
            }
        }
        output.limit(bytes)
        output.position(0)
    }

    override fun getOutput(): ByteBuffer = output.also { output = AudioProcessor.EMPTY_BUFFER }

    override fun isEnded(): Boolean = inputEnded && output === AudioProcessor.EMPTY_BUFFER

    override fun flush() {
        output = AudioProcessor.EMPTY_BUFFER
        if (format != AudioProcessor.AudioFormat.NOT_SET) resetHistory()
        inputEnded = false
    }

    override fun reset() {
        flush()
        format = AudioProcessor.AudioFormat.NOT_SET
        taps = emptyArray()
        history = emptyArray()
        configuredRevision = -1
        historyPosition = 0
    }

    private fun processFloat(source: ByteBuffer, target: ByteBuffer) {
        val sourceBuffer = source.asFloatBuffer()
        while (sourceBuffer.hasRemaining()) {
            val frame = FloatArray(format.channelCount)
            for (channel in frame.indices) frame[channel] = sourceBuffer.get()
            processFrame(frame)
            frame.forEach { target.putFloat(it) }
        }
    }

    private fun processPcm16(source: ByteBuffer, target: ByteBuffer) {
        val sourceBuffer = source.asShortBuffer()
        while (sourceBuffer.hasRemaining()) {
            val frame = FloatArray(format.channelCount)
            for (channel in frame.indices) frame[channel] = sourceBuffer.get() / 32768f
            processFrame(frame)
            frame.forEach { target.putShort(toPcm16(it)) }
        }
    }

    private fun processFrame(frame: FloatArray) {
        for (channel in frame.indices) {
            val channelTaps = taps[channel]
            val channelHistory = history[channel]
            channelHistory[historyPosition] = frame[channel]
            var sum = 0f
            for (tapIndex in channelTaps.indices) {
                var index = historyPosition - tapIndex
                if (index < 0) index += channelHistory.size
                sum += channelTaps[tapIndex] * channelHistory[index]
            }
            frame[channel] = sum
        }
        historyPosition += 1
        if (historyPosition == history[0].size) historyPosition = 0
    }

    private fun ensureCurrentKernel() {
        if (configuredRevision == kernelRevision) return
        val response = selectedImpulseResponse
        validateResponse(response, format)
        taps = Array(format.channelCount) { response.tapsForChannel(it, format.channelCount) }
        configuredRevision = kernelRevision
        resetHistory()
    }

    private fun resetHistory() {
        val historySize = taps.maxOfOrNull(FloatArray::size) ?: 0
        history = Array(format.channelCount.coerceAtLeast(0)) { FloatArray(historySize.coerceAtLeast(1)) }
        historyPosition = 0
    }

    private fun validateResponse(response: ConvolutionImpulseResponse, pcmFormat: AudioProcessor.AudioFormat) {
        if (response.sampleRate != 0 && response.sampleRate != pcmFormat.sampleRate) {
            throw IllegalArgumentException(
                "IR sample rate ${response.sampleRate} does not match PCM sample rate ${pcmFormat.sampleRate}",
            )
        }
        require(response.channels.size == 1 || response.channels.size == pcmFormat.channelCount) {
            "IR has ${response.channels.size} channels, PCM has ${pcmFormat.channelCount}"
        }
    }

    private fun toPcm16(value: Float): Short =
        (value.coerceIn(-1f, 0.9999695f) * 32768f).roundToInt().toShort()
}
