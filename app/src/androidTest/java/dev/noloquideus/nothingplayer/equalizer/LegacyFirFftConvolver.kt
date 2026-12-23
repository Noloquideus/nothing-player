package dev.noloquideus.nothingplayer.equalizer

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Pre-partitioned implementation (commit e65afee), retained only as a device benchmark baseline.
internal class LegacyFirFftConvolver(private val kernels: List<FloatArray>) {
    constructor(taps: FloatArray, channels: Int) : this(List(channels) { taps })
    private val channels = kernels.size
    private val tapCount = kernels.maxOfOrNull(FloatArray::size) ?: 0
    init { require(tapCount > 0 && channels > 0 && kernels.all { it.isNotEmpty() }) }
    private val tails = Array(channels) { DoubleArray(tapCount - 1) }
    private val spectra = mutableMapOf<Pair<Int, Int>, Pair<DoubleArray, DoubleArray>>()
    private val workspaces = mutableMapOf<Int, LegacyFftWorkspace>()
    private var outputScratch = FloatArray(0)


    fun process(input: FloatArray): FloatArray {
        require(input.size % channels == 0)
        val frames = input.size / channels
        if (frames == 0) return input
        if (outputScratch.size != input.size) {
            outputScratch = FloatArray(input.size)
        }
        val output = outputScratch
        var offset = 0
        while (offset < frames) {
            val blockFrames = minOf(4096, frames - offset)
            processBlock(input, output, offset, blockFrames)
            offset += blockFrames
        }
        return output
    }


    private fun processBlock(input: FloatArray, output: FloatArray, offset: Int, frames: Int) {
        val tailSize = tapCount - 1
        var fftSize = 1
        while (fftSize < frames + tailSize) fftSize = fftSize shl 1
        val workspace = workspace(fftSize)
        for (channel in 0 until channels) {
            val taps = kernels[channel]
            val spectrumChannel = if (taps === kernels[0]) 0 else channel
            val (tapReal, tapImag) = spectra.getOrPut(spectrumChannel to fftSize) {
                val real = DoubleArray(fftSize) { if (it < taps.size) taps[it].toDouble() else 0.0 }
                val imag = DoubleArray(fftSize)
                workspace.transform(real, imag, false)
                real to imag
            }
            val real = workspace.real
            val imag = workspace.imag
            real.fill(0.0)
            imag.fill(0.0)
            tails[channel].copyInto(real)
            for (frame in 0 until frames) real[tailSize + frame] = input[(offset + frame) * channels + channel].toDouble()
            if (frames >= tailSize) {
                for (index in frames until frames + tailSize) tails[channel][index - frames] = real[index]
            } else {
                tails[channel].copyInto(tails[channel], 0, frames, tailSize)
                for (frame in 0 until frames) tails[channel][tailSize - frames + frame] = real[tailSize + frame]
            }
            workspace.transform(real, imag, false)
            for (index in real.indices) {
                val re = real[index] * tapReal[index] - imag[index] * tapImag[index]
                imag[index] = real[index] * tapImag[index] + imag[index] * tapReal[index]
                real[index] = re
            }
            workspace.transform(real, imag, true)
            for (frame in 0 until frames) output[(offset + frame) * channels + channel] = real[tailSize + frame].toFloat()
        }
    }


    fun reset() { tails.forEach { it.fill(0.0) } }


    private fun workspace(fftSize: Int): LegacyFftWorkspace = workspaces.getOrPut(fftSize) { LegacyFftWorkspace(fftSize) }
}


private class LegacyFftWorkspace(private val size: Int) {
    val real = DoubleArray(size)
    val imag = DoubleArray(size)
    private val reverse = IntArray(size)
    private val twiddleReal = HashMap<Int, DoubleArray>()
    private val twiddleImag = HashMap<Int, DoubleArray>()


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
        var length = 2
        while (length <= size) {
            val half = length / 2
            val wr = DoubleArray(half)
            val wi = DoubleArray(half)
            val angle = -2.0 * PI / length
            val wrStep = cos(angle)
            val wiStep = sin(angle)
            var currentWr = 1.0
            var currentWi = 0.0
            for (offset in 0 until half) {
                wr[offset] = currentWr
                wi[offset] = currentWi
                val nextWr = currentWr * wrStep - currentWi * wiStep
                currentWi = currentWr * wiStep + currentWi * wrStep
                currentWr = nextWr
            }
            twiddleReal[length] = wr
            twiddleImag[length] = wi
            length = length shl 1
        }
    }


    fun transform(real: DoubleArray, imag: DoubleArray, inverse: Boolean) {
        val n = real.size
        for (i in 1 until n) {
            val j = reverse[i]
            if (i < j) {
                val re = real[i]; real[i] = real[j]; real[j] = re
                val im = imag[i]; imag[i] = imag[j]; imag[j] = im
            }
        }
        var length = 2
        while (length <= n) {
            val wrTable = twiddleReal.getValue(length)
            val wiTable = twiddleImag.getValue(length)
            var start = 0
            while (start < n) {
                for (offset in 0 until length / 2) {
                    val a = start + offset
                    val b = a + length / 2
                    val wr = wrTable[offset]
                    val wi = if (inverse) -wiTable[offset] else wiTable[offset]
                    val tr = wr * real[b] - wi * imag[b]
                    val ti = wr * imag[b] + wi * real[b]
                    real[b] = real[a] - tr
                    imag[b] = imag[a] - ti
                    real[a] += tr
                    imag[a] += ti
                }
                start += length
            }
            length = length shl 1
        }
        if (inverse) for (index in real.indices) { real[index] /= n; imag[index] /= n }
    }
}
