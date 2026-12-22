package dev.noloquideus.nothingplayer.equalizer

/**
 * Independent causal mono/stereo convolution stage. EQ remains an upstream
 * stage; this one does not alter latency compensation for the designed EQ.
 */
internal class ImportedFirStage(private val taps: List<FloatArray>) {
    private val channels = taps.size
    val tailFrames: Int = taps.maxOf(FloatArray::size) - 1
    private val history = if (tailFrames <= 256) Array(channels) { FloatArray(tailFrames + 1) } else emptyArray()
    private val fft = if (history.isEmpty()) FirFftConvolver(taps) else null
    private var cursor = 0
    private var scratch = FloatArray(0)

    fun process(input: FloatArray): FloatArray {
        require(input.size % channels == 0)
        fft?.let { return it.process(input) }
        if (scratch.size != input.size) {
            scratch = FloatArray(input.size)
            DspPerformanceMonitor.recordAllocation()
        }
        for (frame in 0 until input.size / channels) {
            for (channel in 0 until channels) {
                val row = history[channel]
                val kernel = taps[channel]
                row[cursor] = input[frame * channels + channel]
                var sum = 0f
                for (i in kernel.indices) {
                    var historyIndex = cursor - i
                    if (historyIndex < 0) historyIndex += row.size
                    sum += row[historyIndex] * kernel[i]
                }
                scratch[frame * channels + channel] = sum
            }
            cursor = (cursor + 1) % (tailFrames + 1)
        }
        return scratch
    }

    fun reset() {
        fft?.reset()
        history.forEach { it.fill(0f) }
        cursor = 0
    }
}
