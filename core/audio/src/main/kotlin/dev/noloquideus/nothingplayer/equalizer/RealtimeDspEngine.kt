package dev.noloquideus.nothingplayer.equalizer

/**
 * Engine contract independent from Media3. Implementations consume interleaved
 * float PCM and return a block of the same shape. The Media3 adapter is only a
 * transport boundary; effect ownership lives here.
 */
interface RealtimeDspEngine : AutoCloseable {
    val name: String
    fun configure(sampleRate: Int, channels: Int)
    fun setSettings(settings: EqualizerSettings)
    fun configurationAccepted(): Boolean = true
    fun process(input: FloatArray): FloatArray
    fun processInto(input: FloatArray, output: FloatArray): Int {
        val processed = process(input)
        val count = minOf(processed.size, output.size)
        processed.copyInto(output, endIndex = count)
        return count
    }
    fun pendingOutputSamples(): Int = 0
    fun drainPendingInto(output: FloatArray): Int = drainPendingInto(output, output.size)
    fun drainPendingInto(output: FloatArray, maxSamples: Int): Int = 0
    /** Flushes delayed samples after the input stream has reached EOS. */
    fun drain(): FloatArray = floatArrayOf()
    fun latencySamples(): Int = 0
    /** Conservative amplitude reserve of the actual prepared FIR kernel, excluding later DSP effects. */
    fun preparedFirHeadroomDb(): Float? = null
    fun gainReductionDb(): Float = Float.NaN
    fun activeFilterCount(): Int = 0
    fun fifoOccupancy(): Int = 0
    fun reset()
    override fun close() = reset()
}
