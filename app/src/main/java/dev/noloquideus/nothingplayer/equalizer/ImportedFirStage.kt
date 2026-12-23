package dev.noloquideus.nothingplayer.equalizer

/**
 * Independent causal mono/stereo convolution stage. EQ remains upstream;
 * partitioned processing adds no block latency or changes to its compensation.
 */
internal class ImportedFirStage(taps: List<FloatArray>) {
    val tailFrames: Int = taps.maxOf(FloatArray::size) - 1
    private val convolver = FirFftConvolver(taps)

    fun process(input: FloatArray): FloatArray = convolver.process(input)

    fun processInto(input: FloatArray, output: FloatArray, sampleCount: Int = input.size): Int =
        convolver.processInto(input, output, sampleCount)

    fun reset() = convolver.reset()
}
