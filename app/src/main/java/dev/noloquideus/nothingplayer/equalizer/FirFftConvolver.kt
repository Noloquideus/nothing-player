package dev.noloquideus.nothingplayer.equalizer

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Causal, non-uniform partitioned convolution with no extra block delay.
 *
 * The short direct head emits each input sample immediately. Tail tier B owns
 * taps starting at B, so the FFT of completed input block n is ready before
 * that tier's output block n+1 is due. Larger tails use progressively larger
 * fixed partitions, bounded by MAX_PARTITION_FRAMES; the last tier uses a
 * frequency-domain delay line when more than one partition is necessary.
 *
 * All FFT plans, IR spectra, input spectra, overlap and work arrays are built
 * here, not on the PCM path. processInto uses caller-owned storage, including
 * in-place operation. process is an exact-length compatibility wrapper.
 */
internal class FirFftConvolver(kernels: List<FloatArray>) {
    constructor(taps: FloatArray, channels: Int) : this(List(channels) { taps })

    private val channels = kernels.size
    private val tapCount = kernels.maxOfOrNull(FloatArray::size) ?: 0
    init { require(tapCount > 0 && channels > 0 && kernels.all { it.isNotEmpty() }) }

    private val headLength = minOf(DIRECT_HEAD_FRAMES, tapCount)
    private val head = Array(channels) { kernels[it].copyOf(minOf(headLength, kernels[it].size)) }
    private val history = Array(channels) { FloatArray(headLength) }
    private var headCursor = 0
    private val tiers = buildList {
        var block = DIRECT_HEAD_FRAMES
        while (block < tapCount) {
            val count = if (block == MAX_PARTITION_FRAMES) (tapCount - block + block - 1) / block else 1
            add(FftTailTier(kernels, block, count))
            if (block == MAX_PARTITION_FRAMES) break
            block *= 2
        }
    }.toTypedArray()
    private var outputScratch = FloatArray(0)

    /** Test/diagnostic bound; independent of callback size. */
    internal val largestFftSize: Int get() = tiers.lastOrNull()?.fftSize ?: 0

    fun process(input: FloatArray): FloatArray {
        if (input.isEmpty()) return input
        if (outputScratch.size != input.size) {
            outputScratch = FloatArray(input.size)
            DspPerformanceMonitor.recordAllocation()
        }
        processInto(input, outputScratch)
        return outputScratch
    }

    fun processInto(input: FloatArray, output: FloatArray, sampleCount: Int = input.size): Int {
        require(sampleCount in 0..minOf(input.size, output.size) && sampleCount % channels == 0)
        var offset = 0
        while (offset < sampleCount) {
            for (channel in 0 until channels) {
                val sample = input[offset + channel]
                val row = history[channel]
                val taps = head[channel]
                row[headCursor] = sample
                var index = headCursor
                var sum = 0.0
                for (tap in taps.indices) {
                    sum += row[index].toDouble() * taps[tap]
                    if (--index < 0) index = headLength - 1
                }
                for (tierIndex in tiers.indices) sum += tiers[tierIndex].takeAndQueue(channel, sample)
                output[offset + channel] = sum.toFloat()
            }
            // All channels consumed this time index, including when input === output.
            for (tierIndex in tiers.indices) tiers[tierIndex].advance()
            if (++headCursor == headLength) headCursor = 0
            offset += channels
        }
        return sampleCount
    }

    fun reset() {
        for (row in history) row.fill(0f)
        headCursor = 0
        for (tier in tiers) tier.reset()
    }

    internal companion object {
        const val DIRECT_HEAD_FRAMES = 64
        const val MAX_PARTITION_FRAMES = 2048
    }
}

/** A frequency-domain delay line for a tier of B-frame impulse partitions. */
private class FftTailTier(kernels: List<FloatArray>, private val block: Int, private val count: Int) {
    val fftSize = 2 * block
    private val plan = FftWorkspace(fftSize)
    private val channels = Array(kernels.size) { Channel(kernels[it]) }
    private var position = 0
    private var slot = 0
    private var validHistory = 0

    private inner class Channel(taps: FloatArray) {
        val irReal = Array(count) { partition ->
            DoubleArray(fftSize) { i ->
                // Partition 0 starts at B, giving the computation a full block of lead time.
                if (i < block) taps.getOrElse((partition + 1) * block + i) { 0f }.toDouble() else 0.0
            }
        }
        val irImag = Array(count) { DoubleArray(fftSize) }
        val xReal = Array(count) { DoubleArray(fftSize) }
        val xImag = Array(count) { DoubleArray(fftSize) }
        val accReal = DoubleArray(fftSize)
        val accImag = DoubleArray(fftSize)
        val ready = DoubleArray(block)
        val overlap = DoubleArray(block)

        init {
            for (partition in 0 until count) plan.transform(irReal[partition], irImag[partition], inverse = false)
        }
    }

    /** Return the already-computed output at this time index, queue the new input. */
    fun takeAndQueue(channel: Int, sample: Float): Double {
        val state = channels[channel]
        state.xReal[slot][position] = sample.toDouble()
        return state.ready[position]
    }

    fun advance() {
        if (++position != block) return
        position = 0
        validHistory = minOf(validHistory + 1, count)
        for (state in channels) {
            val inputReal = state.xReal[slot]
            val inputImag = state.xImag[slot]
            inputReal.fill(0.0, block, fftSize)
            inputImag.fill(0.0)
            plan.transform(inputReal, inputImag, inverse = false)

            val real = state.accReal
            val imag = state.accImag
            real.fill(0.0)
            imag.fill(0.0)
            var historySlot = slot
            for (partition in 0 until validHistory) {
                val xr = state.xReal[historySlot]
                val xi = state.xImag[historySlot]
                val hr = state.irReal[partition]
                val hi = state.irImag[partition]
                // For real signals the negative-frequency bins are conjugates.
                // Multiply just the independent half, then rebuild the symmetry.
                for (bin in 0..block) {
                    real[bin] += xr[bin] * hr[bin] - xi[bin] * hi[bin]
                    imag[bin] += xr[bin] * hi[bin] + xi[bin] * hr[bin]
                }
                if (--historySlot < 0) historySlot = count - 1
            }
            imag[0] = 0.0
            imag[block] = 0.0
            for (bin in 1 until block) {
                real[fftSize - bin] = real[bin]
                imag[fftSize - bin] = -imag[bin]
            }
            plan.transform(real, imag, inverse = true)
            for (frame in 0 until block) {
                state.ready[frame] = real[frame] + state.overlap[frame]
                state.overlap[frame] = real[block + frame]
            }
        }
        if (++slot == count) slot = 0
    }

    fun reset() {
        position = 0
        slot = 0
        validHistory = 0
        for (state in channels) {
            // Old input spectra are never read until replaced (validHistory = 0).
            state.ready.fill(0.0)
            state.overlap.fill(0.0)
        }
    }
}

/** Fixed-size radix-2 FFT plan; transforms use only the caller's existing arrays. */
private class FftWorkspace(private val size: Int) {
    private val reverse = IntArray(size)
    private val twiddleReal = DoubleArray(size / 2) { cos(-2.0 * PI * it / size) }
    private val twiddleImag = DoubleArray(size / 2) { sin(-2.0 * PI * it / size) }

    init {
        var j = 0
        for (i in 1 until size) {
            var bit = size shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            reverse[i] = j
        }
    }

    fun transform(real: DoubleArray, imag: DoubleArray, inverse: Boolean) {
        for (i in 1 until size) {
            val j = reverse[i]
            if (i < j) {
                val re = real[i]; real[i] = real[j]; real[j] = re
                val im = imag[i]; imag[i] = imag[j]; imag[j] = im
            }
        }
        var length = 2
        while (length <= size) {
            val half = length / 2
            val stride = size / length
            var start = 0
            while (start < size) {
                var twiddle = 0
                for (offset in 0 until half) {
                    val a = start + offset
                    val b = a + half
                    val wr = twiddleReal[twiddle]
                    val wi = if (inverse) -twiddleImag[twiddle] else twiddleImag[twiddle]
                    val tr = wr * real[b] - wi * imag[b]
                    val ti = wr * imag[b] + wi * real[b]
                    real[b] = real[a] - tr
                    imag[b] = imag[a] - ti
                    real[a] += tr
                    imag[a] += ti
                    twiddle += stride
                }
                start += length
            }
            length = length shl 1
        }
        if (inverse) {
            val factor = 1.0 / size
            for (index in real.indices) {
                real[index] *= factor
                imag[index] *= factor
            }
        }
    }
}
