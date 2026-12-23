package dev.noloquideus.nothingplayer.dna

/** Streams decoded interleaved PCM to libebur128 without retaining the audio in memory. */
class NativeLoudnessMeter(
    private val sampleRate: Int,
    private val channels: Int,
) : AutoCloseable {
    data class Result(val integratedLufs: Float?, val truePeakDbtp: Float?, val loudnessRangeLu: Float?)
    data class RealtimeResult(val momentaryLufs: Float?, val shortTermLufs: Float?, val integratedLufs: Float?, val truePeakDbtp: Float?)

    private var handle = createNative(sampleRate, channels)
    private val buffer = FloatArray(4096 * channels)
    private var used = 0
    private var frames = 0L

    fun accept(frame: FloatArray) {
        check(handle != 0L && frame.size == channels)
        frame.copyInto(buffer, used)
        used += channels
        frames++
        if (used == buffer.size) flush()
    }

    /** Block API for real-time PCM: identical samples, fewer per-frame allocations. */
    fun acceptInterleaved(samples:FloatArray) {
        check(handle!=0L&&samples.size%channels==0)
        var at=0
        frames+=samples.size/channels
        while(at<samples.size){
            val count=minOf(samples.size-at,buffer.size-used)
            samples.copyInto(buffer,used,at,at+count)
            at+=count;used+=count
            if(used==buffer.size)flush()
        }
    }

    fun finish(): Result {
        check(handle != 0L)
        flush()
        val values = finishNative(handle)
        fun finite(index: Int): Float? = values.getOrNull(index)?.takeIf(Double::isFinite)?.toFloat()
        return Result(
            integratedLufs = finite(0),
            truePeakDbtp = finite(1),
            loudnessRangeLu = if (frames >= sampleRate * 3L) finite(2) else null,
        )
    }

    fun reset() {
        close()
        handle = createNative(sampleRate, channels)
        used = 0
        frames = 0L
    }


    fun snapshot(): RealtimeResult {
        check(handle != 0L)
        flush()
        val values = snapshotNative(handle)
        fun finite(index: Int): Float? = values.getOrNull(index)?.takeIf(Double::isFinite)?.toFloat()
        return RealtimeResult(finite(0), finite(1), finite(2), finite(3))
    }

    private fun flush() {
        if (used > 0) {
            addNative(handle, buffer, used / channels)
            used = 0
        }
    }

    override fun close() {
        val current = handle
        handle = 0
        if (current != 0L) closeNative(current)
    }

    private external fun createNative(sampleRate: Int, channels: Int): Long
    private external fun addNative(handle: Long, samples: FloatArray, frames: Int)
    private external fun finishNative(handle: Long): DoubleArray
    private external fun snapshotNative(handle: Long): DoubleArray
    private external fun closeNative(handle: Long)

    companion object {
        init { dev.noloquideus.nothingplayer.equalizer.NativeLibraryLoader.load("nothing_loudness") }
    }
}
