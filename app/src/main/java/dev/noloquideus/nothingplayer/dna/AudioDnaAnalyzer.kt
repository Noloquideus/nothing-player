package dev.noloquideus.nothingplayer.dna

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Offline, approximate music features. Loudness is RMS dBFS, not broadcast LUFS. */
class AudioDnaAnalyzer(private val context: Context) {
    suspend fun analyze(uri: Uri, sourceHash: String): AudioDnaEntity {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val audioIndex = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("Audio stream not found")
            extractor.selectTrack(audioIndex)
            val inputFormat = extractor.getTrackFormat(audioIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: error("Unknown audio format")
            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()
            val features = Accumulator()
            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            var inputEnded = false
            var outputEnded = false
            val bufferInfo = MediaCodec.BufferInfo()
            while (!outputEnded) {
                currentCoroutineContext().ensureActive()
                if (!inputEnded) {
                    val inputIndex = decoder.dequeueInputBuffer(10_000)
                    if (inputIndex >= 0) {
                        val input = decoder.getInputBuffer(inputIndex) ?: error("Decoder input unavailable")
                        input.clear()
                        val bytes = extractor.readSampleData(input, 0)
                        if (bytes < 0) {
                            decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEnded = true
                        } else {
                            decoder.queueInputBuffer(inputIndex, 0, bytes, extractor.sampleTime.coerceAtLeast(0), 0)
                            extractor.advance()
                        }
                    }
                }
                when (val outputIndex = decoder.dequeueOutputBuffer(bufferInfo, 10_000)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val format = decoder.outputFormat
                        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        encoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) format.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
                    }
                    else -> if (outputIndex >= 0) {
                        val output = decoder.getOutputBuffer(outputIndex)
                        if (output != null && bufferInfo.size > 0) {
                            output.order(ByteOrder.LITTLE_ENDIAN)
                            output.position(bufferInfo.offset)
                            output.limit(bufferInfo.offset + bufferInfo.size)
                            when (encoding) {
                                AudioFormat.ENCODING_PCM_FLOAT -> {
                                    val samples = output.asFloatBuffer()
                                    while (samples.remaining() >= channels) {
                                        var mono = 0f
                                        repeat(channels) { mono += samples.get() }
                                        features.accept((mono / channels).coerceIn(-1f, 1f), sampleRate)
                                    }
                                }
                                AudioFormat.ENCODING_PCM_16BIT -> {
                                    val samples = output.asShortBuffer()
                                    while (samples.remaining() >= channels) {
                                        var mono = 0f
                                        repeat(channels) { mono += samples.get() / 32768f }
                                        features.accept(mono / channels, sampleRate)
                                    }
                                }
                                AudioFormat.ENCODING_PCM_8BIT -> {
                                    while (output.remaining() >= channels) {
                                        var mono = 0f
                                        repeat(channels) { mono += ((output.get().toInt() and 0xff) - 128) / 128f }
                                        features.accept(mono / channels, sampleRate)
                                    }
                                }
                                AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                                    while (output.remaining() >= channels * 3) {
                                        var mono = 0f
                                        repeat(channels) {
                                            val value = (output.get().toInt() and 0xff) or
                                                ((output.get().toInt() and 0xff) shl 8) or
                                                (output.get().toInt() shl 16)
                                            mono += value / 8_388_608f
                                        }
                                        features.accept(mono / channels, sampleRate)
                                    }
                                }
                                AudioFormat.ENCODING_PCM_32BIT -> {
                                    val samples = output.asIntBuffer()
                                    while (samples.remaining() >= channels) {
                                        var mono = 0f
                                        repeat(channels) { mono += samples.get() / 2_147_483_648f }
                                        features.accept(mono / channels, sampleRate)
                                    }
                                }
                                else -> error("Unsupported PCM output: $encoding")
                            }
                        }
                        decoder.releaseOutputBuffer(outputIndex, false)
                        outputEnded = bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    }
                }
            }
            return features.finish(uri.toString(), sourceHash)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            extractor.release()
        }
    }

    private class Accumulator {
        private val envelope = ArrayList<Float>()
        private val spectrum = DoubleArray(3)
        private val chroma = DoubleArray(12)
        private val fftInput = DoubleArray(2048)
        private val fftReal = DoubleArray(2048)
        private val fftImag = DoubleArray(2048)
        private var fftCount = 0
        private var fftGap = 0
        private var downsamplePhase = 0
        private var blockSum = 0.0
        private var blockCount = 0
        private var totalSum = 0.0
        private var totalCount = 0L
        private var peak = 0f

        fun accept(sample: Float, sampleRate: Int) {
            val absValue = kotlin.math.abs(sample)
            peak = max(peak, absValue)
            val square = sample.toDouble() * sample
            totalSum += square
            totalCount++
            blockSum += square
            blockCount++
            if (blockCount >= (sampleRate / 50).coerceAtLeast(1)) {
                envelope.add(sqrt(blockSum / blockCount).toFloat())
                blockSum = 0.0
                blockCount = 0
            }
            downsamplePhase += 11_025
            if (downsamplePhase < sampleRate) return
            downsamplePhase -= sampleRate
            if (fftGap > 0) { fftGap--; return }
            fftInput[fftCount++] = sample.toDouble()
            if (fftCount == fftInput.size) {
                collectSpectrum()
                fftCount = 0
                fftGap = 8_192
            }
        }

        private fun collectSpectrum() {
            val n = fftInput.size
            for (i in 0 until n) {
                fftReal[i] = fftInput[i] * (0.5 - 0.5 * cos(2 * PI * i / (n - 1)))
                fftImag[i] = 0.0
            }
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
                j = j xor bit
                if (i < j) {
                    val re = fftReal[i]; fftReal[i] = fftReal[j]; fftReal[j] = re
                    val im = fftImag[i]; fftImag[i] = fftImag[j]; fftImag[j] = im
                }
            }
            var length = 2
            while (length <= n) {
                val angle = -2 * PI / length
                val cosStep = cos(angle)
                val sinStep = sin(angle)
                for (start in 0 until n step length) {
                    var wr = 1.0; var wi = 0.0
                    for (offset in 0 until length / 2) {
                        val a = start + offset; val b = a + length / 2
                        val tr = wr * fftReal[b] - wi * fftImag[b]
                        val ti = wr * fftImag[b] + wi * fftReal[b]
                        fftReal[b] = fftReal[a] - tr; fftImag[b] = fftImag[a] - ti
                        fftReal[a] += tr; fftImag[a] += ti
                        val nextWr = wr * cosStep - wi * sinStep
                        wi = wr * sinStep + wi * cosStep; wr = nextWr
                    }
                }
                length = length shl 1
            }
            for (bin in 6 until n / 2) {
                val hz = bin * 11_025.0 / n
                if (hz > 5_000) break
                val power = fftReal[bin] * fftReal[bin] + fftImag[bin] * fftImag[bin]
                when {
                    hz < 180 -> spectrum[0] += power
                    hz < 2_000 -> spectrum[1] += power
                    else -> spectrum[2] += power
                }
                if (hz in 65.0..2_000.0) {
                    val midi = (69 + 12 * log2(hz / 440.0)).roundToInt()
                    chroma[((midi % 12) + 12) % 12] += sqrt(power)
                }
            }
        }

        fun finish(uri: String, sourceHash: String): AudioDnaEntity {
            if (totalCount < 22_050) error("Audio is too short to analyze")
            if (blockCount > 0) envelope.add(sqrt(blockSum / blockCount).toFloat())
            val rms = sqrt(totalSum / totalCount).coerceAtLeast(1e-8)
            val loudness = (20 * log10(rms)).toFloat()
            val totalSpectrum = spectrum.sum().coerceAtLeast(1e-8)
            val bass = (sqrt(spectrum[0] / totalSpectrum) * 112).roundToInt().coerceIn(0, 100)
            val brightness = (sqrt(spectrum[2] / totalSpectrum) * 140).roundToInt().coerceIn(0, 100)
            val warmth = (sqrt((spectrum[0] + spectrum[1] * 0.28) / totalSpectrum) * 95).roundToInt().coerceIn(0, 100)
            val energy = ((loudness + 38) / 30 * 100).roundToInt().coerceIn(0, 100)
            val sorted = envelope.sorted()
            val low = sorted[(sorted.size * 0.1).toInt().coerceIn(sorted.indices)]
            val high = sorted[(sorted.size * 0.9).toInt().coerceIn(sorted.indices)]
            val rangeDb = 20 * log10((high + 1e-6f) / (low + 1e-6f))
            val dynamic = (rangeDb * 3.2).roundToInt().coerceIn(0, 100)
            val (bpm, rhythm) = estimateTempo(envelope)
            val key = estimateKey(chroma)
            val atmosphere = ((100 - rhythm) * 0.5 + (100 - energy) * 0.3 + warmth * 0.2).roundToInt().coerceIn(0, 100)
            val mood = when {
                energy >= 66 && key.endsWith("m") -> "Dark / Driving"
                energy >= 66 -> "Bright / Energetic"
                atmosphere >= 65 -> "Calm / Atmospheric"
                energy < 40 -> "Soft / Reflective"
                else -> "Balanced / Rhythmic"
            }
            val waveform = (0 until 80).joinToString(",") { bar ->
                val start = bar * envelope.size / 80
                val end = ((bar + 1) * envelope.size / 80).coerceAtLeast(start + 1).coerceAtMost(envelope.size)
                val level = (start until end).maxOfOrNull { envelope[it] } ?: 0f
                ((level / (peak.coerceAtLeast(0.01f))) * 100).roundToInt().coerceIn(4, 100).toString()
            }
            return AudioDnaEntity(uri, sourceHash, System.currentTimeMillis(), bpm, key, energy, bass, brightness, warmth, dynamic, rhythm, atmosphere, loudness, mood, waveform)
        }

        private fun estimateTempo(levels: List<Float>): Pair<Int, Int> {
            if (levels.size < 100) return 0 to 0
            val onset = DoubleArray(levels.size) { i -> if (i == 0) 0.0 else max(0.0, (levels[i] - levels[i - 1]).toDouble()) }
            val mean = onset.average()
            var bestLag = 0; var best = 0.0
            for (lag in 17..43) {
                var score = 0.0; var norm = 0.0
                for (i in lag until onset.size) {
                    val a = onset[i] - mean; val b = onset[i - lag] - mean
                    score += a * b; norm += a * a
                }
                val relative = score / norm.coerceAtLeast(1e-9)
                if (relative > best) { best = relative; bestLag = lag }
            }
            if (bestLag == 0 || best < 0.03) return 0 to 0
            return (3_000.0 / bestLag).roundToInt() to (best * 260).roundToInt().coerceIn(0, 100)
        }

        private fun estimateKey(notes: DoubleArray): String {
            if (notes.sum() < 1e-5) return "—"
            val major = doubleArrayOf(6.35,2.23,3.48,2.33,4.38,4.09,2.52,5.19,2.39,3.66,2.29,2.88)
            val minor = doubleArrayOf(6.33,2.68,3.52,5.38,2.60,3.53,2.54,4.75,3.98,2.69,3.34,3.17)
            val names = arrayOf("C","C#","D","D#","E","F","F#","G","G#","A","A#","B")
            var bestScore = Double.NEGATIVE_INFINITY; var best = "—"
            for (root in 0..11) for ((suffix, profile) in listOf("" to major, "m" to minor)) {
                var score = 0.0
                for (note in 0..11) score += notes[(root + note) % 12] * profile[note]
                if (score > bestScore) { bestScore = score; best = names[root] + suffix }
            }
            return best
        }
    }
}
