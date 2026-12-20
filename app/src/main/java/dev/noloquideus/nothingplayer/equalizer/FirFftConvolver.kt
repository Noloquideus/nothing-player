package dev.noloquideus.nothingplayer.equalizer

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Overlap-save FFT convolution. The output has the same length as the input
 * and contains the full FIR history, so it adds no extra block of latency. */
internal class FirFftConvolver(private val taps: FloatArray, private val channels: Int) {
    init { require(taps.isNotEmpty() && channels > 0) }
    private val tails = Array(channels) { DoubleArray((taps.size - 1).coerceAtLeast(0)) }
    private val spectra = mutableMapOf<Int, Pair<DoubleArray, DoubleArray>>()

    fun process(input: FloatArray): FloatArray {
        require(input.size % channels == 0)
        val frames = input.size / channels
        if (frames == 0) return input.copyOf()
        val output = FloatArray(input.size)
        var offset = 0
        while (offset < frames) {
            val blockFrames = minOf(4096, frames - offset)
            processBlock(input, output, offset, blockFrames)
            offset += blockFrames
        }
        return output
    }

    private fun processBlock(input: FloatArray, output: FloatArray, offset: Int, frames: Int) {
        val tailSize = taps.size - 1
        var fftSize = 1
        while (fftSize < frames + tailSize) fftSize = fftSize shl 1
        val (tapReal, tapImag) = spectra.getOrPut(fftSize) {
            val real = DoubleArray(fftSize) { if (it < taps.size) taps[it].toDouble() else 0.0 }
            val imag = DoubleArray(fftSize)
            transform(real, imag, false)
            real to imag
        }
        for (channel in 0 until channels) {
            val real = DoubleArray(fftSize)
            val imag = DoubleArray(fftSize)
            tails[channel].copyInto(real)
            for (frame in 0 until frames) real[tailSize + frame] = input[(offset + frame) * channels + channel].toDouble()
            if (frames >= tailSize) {
                for (index in frames until frames + tailSize) tails[channel][index - frames] = real[index]
            } else {
                tails[channel].copyInto(tails[channel], 0, frames, tailSize)
                for (frame in 0 until frames) tails[channel][tailSize - frames + frame] = real[tailSize + frame]
            }
            transform(real, imag, false)
            for (index in real.indices) {
                val re = real[index] * tapReal[index] - imag[index] * tapImag[index]
                imag[index] = real[index] * tapImag[index] + imag[index] * tapReal[index]
                real[index] = re
            }
            transform(real, imag, true)
            for (frame in 0 until frames) output[(offset + frame) * channels + channel] = real[tailSize + frame].toFloat()
        }
    }

    fun reset() { tails.forEach { it.fill(0.0) } }

    private fun transform(real: DoubleArray, imag: DoubleArray, inverse: Boolean) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val re = real[i]; real[i] = real[j]; real[j] = re
                val im = imag[i]; imag[i] = imag[j]; imag[j] = im
            }
        }
        var length = 2
        while (length <= n) {
            val angle = (if (inverse) 2.0 else -2.0) * PI / length
            val wrStep = cos(angle)
            val wiStep = sin(angle)
            var start = 0
            while (start < n) {
                var wr = 1.0
                var wi = 0.0
                for (offset in 0 until length / 2) {
                    val a = start + offset
                    val b = a + length / 2
                    val tr = wr * real[b] - wi * imag[b]
                    val ti = wr * imag[b] + wi * real[b]
                    real[b] = real[a] - tr
                    imag[b] = imag[a] - ti
                    real[a] += tr
                    imag[a] += ti
                    val nextWr = wr * wrStep - wi * wiStep
                    wi = wr * wiStep + wi * wrStep
                    wr = nextWr
                }
                start += length
            }
            length = length shl 1
        }
        if (inverse) for (index in real.indices) { real[index] /= n; imag[index] /= n }
    }
}
