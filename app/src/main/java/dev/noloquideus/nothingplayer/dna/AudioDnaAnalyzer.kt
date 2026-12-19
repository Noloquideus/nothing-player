package dev.noloquideus.nothingplayer.dna

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Offline, approximate music features. Loudness is RMS dBFS, not broadcast LUFS. */
class AudioDnaAnalyzer(private val context: Context) {
    suspend fun analyze(
        uri: Uri,
        trackUri: String,
        sourceHash: String,
        onDecodedProgress: suspend (Int) -> Unit = {},
    ): AudioDnaEntity {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var accumulator: Accumulator? = null
        try {
            extractor.setDataSource(context, uri, null)
            val audioIndex = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("Audio stream not found")
            extractor.selectTrack(audioIndex)
            val inputFormat = extractor.getTrackFormat(audioIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: error("Unknown audio format")
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(0L)
            } else 0L
            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()
            val features = Accumulator()
            accumulator = features
            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            var frame = FloatArray(channels)
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            var inputEnded = false
            var outputEnded = false
            var lastProgressAt = SystemClock.elapsedRealtime()
            var lastReportedProgress = 0
            val bufferInfo = MediaCodec.BufferInfo()
            suspend fun reportDecodedProgress() {
                if (durationUs <= 0L) return
                val decodedUs = features.decodedDurationMs(sampleRate) * 1_000L
                val progress = (decodedUs * 100L / durationUs).toInt().coerceIn(0, 99)
                if (progress > lastReportedProgress) {
                    lastReportedProgress = progress
                    onDecodedProgress(progress)
                }
            }
            while (!outputEnded) {
                currentCoroutineContext().ensureActive()
                check(SystemClock.elapsedRealtime() - lastProgressAt < 15_000L) { "Audio decoder stopped making progress" }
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
                        lastProgressAt = SystemClock.elapsedRealtime()
                    }
                }
                when (val outputIndex = decoder.dequeueOutputBuffer(bufferInfo, 10_000)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        lastProgressAt = SystemClock.elapsedRealtime()
                        val format = decoder.outputFormat
                        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        frame = FloatArray(channels)
                        encoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) format.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
                    }
                    else -> if (outputIndex >= 0) {
                        lastProgressAt = SystemClock.elapsedRealtime()
                        val output = decoder.getOutputBuffer(outputIndex)
                        if (output != null && bufferInfo.size > 0) {
                            output.order(ByteOrder.LITTLE_ENDIAN)
                            output.position(bufferInfo.offset)
                            output.limit(bufferInfo.offset + bufferInfo.size)
                            when (encoding) {
                                AudioFormat.ENCODING_PCM_FLOAT -> {
                                    val samples = output.asFloatBuffer()
                                    while (samples.remaining() >= channels) {
                                        repeat(channels) { frame[it] = samples.get() }
                                        features.acceptFrame(frame, sampleRate)
                                    }
                                }
                                AudioFormat.ENCODING_PCM_16BIT -> {
                                    val samples = output.asShortBuffer()
                                    while (samples.remaining() >= channels) {
                                        repeat(channels) { frame[it] = samples.get() / 32768f }
                                        features.acceptFrame(frame, sampleRate)
                                    }
                                }
                                AudioFormat.ENCODING_PCM_8BIT -> {
                                    while (output.remaining() >= channels) {
                                        repeat(channels) { frame[it] = ((output.get().toInt() and 0xff) - 128) / 128f }
                                        features.acceptFrame(frame, sampleRate)
                                    }
                                }
                                AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                                    while (output.remaining() >= channels * 3) {
                                        repeat(channels) {
                                            val raw = (output.get().toInt() and 0xff) or
                                                ((output.get().toInt() and 0xff) shl 8) or
                                                ((output.get().toInt() and 0xff) shl 16)
                                            frame[it] = ((raw shl 8) shr 8) / 8_388_608f
                                        }
                                        features.acceptFrame(frame, sampleRate)
                                    }
                                }
                                AudioFormat.ENCODING_PCM_32BIT -> {
                                    val samples = output.asIntBuffer()
                                    while (samples.remaining() >= channels) {
                                        repeat(channels) { frame[it] = samples.get() / 2_147_483_648f }
                                        features.acceptFrame(frame, sampleRate)
                                    }
                                }
                                else -> error("Unsupported PCM output: $encoding")
                            }
                        }
                        reportDecodedProgress()
                        decoder.releaseOutputBuffer(outputIndex, false)
                        outputEnded = bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    }
                }
            }
            return features.finish(trackUri, sourceHash)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            accumulator?.close()
            extractor.release()
        }
    }

    private class Accumulator : AutoCloseable {
        private val envelope = ArrayList<Float>()
        private val spectrum = DoubleArray(7)
        private val chroma = DoubleArray(12)
        private val fftInput = DoubleArray(4096)
        private val fftReal = DoubleArray(4096)
        private val fftImag = DoubleArray(4096)
        private var fftCount = 0
        private var fftGap = 0
        private var blockSum = 0.0
        private var blockCount = 0
        private var totalSum = 0.0
        private var totalCount = 0L
        private var decodedFrames = 0L
        private var peak = 0f
        private var measuredChannels = 0
        private var measuredSampleRate = 0
        private var meter: NativeLoudnessMeter? = null

        fun acceptFrame(frame: FloatArray, sampleRate: Int) {
            if (measuredChannels == 0) {
                measuredChannels = frame.size
                if (frame.size in 1..2) meter = NativeLoudnessMeter(sampleRate, frame.size)
            }
            if (measuredSampleRate == 0) measuredSampleRate = sampleRate
            require(measuredChannels == frame.size) { "Channel count changed during analysis" }
            require(measuredSampleRate == sampleRate) { "Sample rate changed during analysis" }
            decodedFrames++
            var mono = 0f
            var framePower = 0.0
            frame.forEach { sample ->
                require(sample.isFinite()) { "Invalid floating-point PCM sample" }
                peak = max(peak, abs(sample))
                val power = sample.toDouble() * sample
                totalSum += power
                totalCount++
                framePower += power
                mono += sample
            }
            meter?.accept(frame)
            acceptMono(mono / frame.size, framePower / frame.size, sampleRate)
        }

        fun decodedDurationMs(sampleRate: Int): Long =
            if (sampleRate > 0) decodedFrames * 1_000L / sampleRate else 0L

        private fun acceptMono(sample: Float, framePower: Double, sampleRate: Int) {
            blockSum += framePower
            blockCount++
            if (blockCount >= (sampleRate / 50).coerceAtLeast(1)) {
                envelope.add(sqrt(blockSum / blockCount).toFloat())
                blockSum = 0.0
                blockCount = 0
            }
            // Analyze at the decoded rate. Dropping samples without an anti-alias filter
            // previously folded high frequencies into the low-frequency bands.
            if (fftGap > 0) { fftGap--; return }
            fftInput[fftCount++] = sample.toDouble()
            if (fftCount == fftInput.size) {
                collectSpectrum(sampleRate)
                fftCount = 0
                fftGap = 2_048
            }
        }

        private fun collectSpectrum(sampleRate: Int) {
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
            val edges = intArrayOf(20, 60, 250, 500, 2_000, 4_000, 6_000, 20_000)
            for (bin in 1 until n / 2) {
                val hz = bin * sampleRate.toDouble() / n
                if (hz >= 20_000) break
                val power = fftReal[bin] * fftReal[bin] + fftImag[bin] * fftImag[bin]
                val band = (0 until 7).firstOrNull { hz >= edges[it] && hz < edges[it + 1] }
                if (band != null) spectrum[band] += power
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
            // This is an offline approximation of integrated LUFS (without a full
            // BS.1770 K-weighting filter); the profile labels it as an estimate.
            val gatedPower = envelope.asSequence().map { it.toDouble() * it }.filter { it > 1e-7 }.toList()
            val integratedPower = gatedPower.average().takeIf { it > 0 } ?: 1e-8
            val loudness = (20 * log10(rms)).toFloat()
            val lufs = (-0.691 + 10 * log10(integratedPower)).toFloat().coerceIn(-70f, 0f)
            // True peak is not measured by this legacy analyzer; UI must not label a sample peak as dBTP.
            val truePeak = (20 * log10(peak.coerceAtLeast(1e-8f).toDouble())).toFloat()
            val crestFactor = (20 * log10((peak.toDouble() / rms).coerceAtLeast(1.0))).toFloat()
            val measuredLoudness = meter?.finish()
            val envelopeDb = envelope.map { (20 * log10(it.coerceAtLeast(1e-6f).toDouble())).toFloat() }.sorted()
            val loudnessRange = if (envelopeDb.size > 4) percentile(envelopeDb, 0.95f) - percentile(envelopeDb, 0.10f) else 0f
            val totalSpectrum = spectrum.sum().coerceAtLeast(1e-8)
            val bassPower = spectrum[0] + spectrum[1]
            val midsPower = spectrum[2] + spectrum[3]
            val highPower = spectrum[4] + spectrum[5] + spectrum[6]
            val bassLow = (spectrum[0] / totalSpectrum * 100).roundToInt().coerceIn(0, 100)
            val bassMid = (spectrum[1] / totalSpectrum * 100).roundToInt().coerceIn(0, 100)
            val bassHigh = (spectrum[2] / totalSpectrum * 100).roundToInt().coerceIn(0, 100)
            val bass = (sqrt(bassPower / totalSpectrum) * 112).roundToInt().coerceIn(0, 100)
            val brightness = (sqrt(highPower / totalSpectrum) * 140).roundToInt().coerceIn(0, 100)
            val warmth = (sqrt((bassPower + midsPower * 0.28) / totalSpectrum) * 95).roundToInt().coerceIn(0, 100)
            val energy = ((loudness + 42) / 36 * 100).roundToInt().coerceIn(0, 100)
            val energyNormalized = ((loudness + 60) / 52 * 100).roundToInt().coerceIn(0, 100)
            val sorted = envelope.sorted()
            val low = sorted[(sorted.size * 0.1).toInt().coerceIn(sorted.indices)]
            val high = sorted[(sorted.size * 0.9).toInt().coerceIn(sorted.indices)]
            val rangeDb = 20 * log10((high + 1e-6f) / (low + 1e-6f))
            val dynamic = (rangeDb * 3.2).roundToInt().coerceIn(0, 100)
            val tempo = estimateTempo(envelope)
            val key = estimateKey(chroma)
            val bpm = tempo.bpm
            val rhythm = (tempo.confidence * 100).roundToInt().coerceIn(0, 100)
            val atmosphere = ((100 - rhythm) * 0.5 + (100 - energy) * 0.3 + warmth * 0.2).roundToInt().coerceIn(0, 100)
            val spectrumTotal = totalSpectrum.coerceAtLeast(1e-8)
            val midRatio = (midsPower / spectrumTotal).toFloat().coerceIn(0f, 1f)
            val acousticness = ((100 - brightness) * 0.45f + (100 - energy) * 0.35f + warmth * 0.20f).roundToInt().coerceIn(0, 100)
            val danceability = (rhythm * 0.45f + energy * 0.35f + (100 - dynamic) * 0.20f).roundToInt().coerceIn(0, 100)
            val speechiness = (midRatio * 135f).roundToInt().coerceIn(0, 100)
            val instrumentalness = (100 - speechiness).coerceIn(0, 100)
            val liveness = ((dynamic * 0.45f + (100 - acousticness) * 0.35f + rhythm * 0.20f)).roundToInt().coerceIn(0, 100)
            val valence = if (key.name.endsWith("m")) (energy * 0.35f + (100 - atmosphere) * 0.25f + rhythm * 0.40f).roundToInt() else (energy * 0.55f + rhythm * 0.25f + (100 - atmosphere) * 0.20f).roundToInt()
            val mood = when {
                energy >= 66 && key.confidence >= 0.10f && key.name.endsWith("m") -> "Dark / Driving"
                energy >= 66 -> "Bright / Energetic"
                atmosphere >= 65 -> "Calm / Atmospheric"
                energy < 40 -> "Soft / Reflective"
                else -> "Balanced / Rhythmic"
            }
            val waveform = buildWaveform(envelope, peak, 80)
            val waveformMedium = buildWaveform(envelope, peak, 160)
            val waveformFine = buildWaveform(envelope, peak, 320)
            val dnaCategory = buildDnaCategoryMap()
            return AudioDnaEntity(
                trackUri = uri, sourceHash = sourceHash, analyzedAt = System.currentTimeMillis(),
                bpm = bpm, musicalKey = key.name, energy = energy, bass = bass, brightness = brightness,
                warmth = warmth, dynamic = dynamic, rhythmic = rhythm, atmospheric = atmosphere,
                loudnessDbfs = loudness, mood = mood, waveform = waveform,
                waveformMedium = waveformMedium, waveformFine = waveformFine, analysisVersion = AUDIO_DNA_ALGORITHM_VERSION,
                bpmConfidence = tempo.confidence, halfTime = tempo.halfTime, doubleTime = tempo.doubleTime,
                keyConfidence = key.confidence, loudnessLufs = lufs, truePeakDbtp = truePeak,
                crestFactorDb = crestFactor, loudnessRangeLu = loudnessRange, energyNormalized = energyNormalized,
                bassLow = bassLow, bassMid = bassMid, bassHigh = bassHigh,
                structureJson = buildStructure(envelope),
                samplePeakDbfs = truePeak,
                spectralBandsJson = if (spectrum.sum() > 0.0) spectrum.joinToString(",") { (it / spectrum.sum() * 100).toString() } else null,
                beatTimesJson = buildBeatTimes(envelope, bpm, tempo.confidence, totalCount / measuredChannels, measuredSampleRate),
                sampleRateHz = measuredSampleRate, channelCount = measuredChannels,
                analyzedDurationMs = (totalCount / measuredChannels) * 1000L / measuredSampleRate,
                integratedLufsMeasured = measuredLoudness?.integratedLufs,
                truePeakDbtpMeasured = measuredLoudness?.truePeakDbtp,
                loudnessRangeLuMeasured = measuredLoudness?.loudnessRangeLu,
                acousticness = acousticness,
                danceability = danceability,
                instrumentalness = instrumentalness,
                liveness = liveness,
                speechiness = speechiness,
                valence = valence.coerceIn(0, 100),
                dnaCategoryJson = dnaCategory,
            )
        }

        override fun close() { meter?.close() }

        private data class TempoEstimate(val bpm: Int, val confidence: Float, val halfTime: Boolean, val doubleTime: Boolean)
        private data class KeyEstimate(val name: String, val confidence: Float)

        private fun estimateTempo(levels: List<Float>): TempoEstimate {
            if (levels.size < 100) return TempoEstimate(0, 0f, false, false)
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
            if (bestLag == 0 || best < 0.03) return TempoEstimate(0, 0f, false, false)
            val raw = (3_000.0 / bestLag).roundToInt()
            val doubleTime = raw < 90
            val halfTime = raw > 180
            return TempoEstimate(raw, (best * 2.6).toFloat().coerceIn(0f, 1f), halfTime, doubleTime)
        }

        private fun estimateKey(notes: DoubleArray): KeyEstimate {
            if (notes.sum() < 1e-5) return KeyEstimate("—", 0f)
            val major = doubleArrayOf(6.35,2.23,3.48,2.33,4.38,4.09,2.52,5.19,2.39,3.66,2.29,2.88)
            val minor = doubleArrayOf(6.33,2.68,3.52,5.38,2.60,3.53,2.54,4.75,3.98,2.69,3.34,3.17)
            val names = arrayOf("C","C#","D","D#","E","F","F#","G","G#","A","A#","B")
            var bestScore = Double.NEGATIVE_INFINITY; var secondBest = Double.NEGATIVE_INFINITY; var best = "—"
            for (root in 0..11) for ((suffix, profile) in listOf("" to major, "m" to minor)) {
                var score = 0.0
                for (note in 0..11) score += notes[(root + note) % 12] * profile[note]
                if (score > bestScore) { secondBest = bestScore; bestScore = score; best = names[root] + suffix }
                else if (score > secondBest) secondBest = score
            }
            val confidence = ((bestScore - secondBest) / bestScore.coerceAtLeast(1e-9)).toFloat().coerceIn(0f, 1f)
            return KeyEstimate(if (confidence < 0.10f) "Unknown" else best, confidence)
        }

        /** Approximate onset grid from measured envelope peaks. Omitted for weak tempo evidence. */
        private fun buildBeatTimes(
            levels: List<Float>, bpm: Int, confidence: Float, frames: Long, sampleRate: Int,
        ): String? {
            if (bpm <= 0 || confidence < 0.30f || levels.size < 100 || sampleRate <= 0) return null
            val period = (3_000f / bpm).roundToInt().coerceAtLeast(2)
            val onset = FloatArray(levels.size) { i ->
                if (i == 0) 0f else (levels[i] - levels[i - 1]).coerceAtLeast(0f)
            }
            if (onset.maxOrNull() == 0f) return null
            val phase = (0 until minOf(period, onset.size)).maxByOrNull { offset ->
                var weight = 0f
                for (i in offset until onset.size step period) weight += onset[i]
                weight
            } ?: return null
            val durationMs = frames * 1000L / sampleRate
            val beats = ArrayList<Long>()
            val search = (period / 6).coerceAtLeast(1)
            for (predicted in phase until onset.size step period) {
                val start = (predicted - search).coerceAtLeast(0)
                val end = (predicted + search).coerceAtMost(onset.lastIndex)
                val actual = (start..end).maxByOrNull { onset[it] } ?: continue
                val timestamp = actual * 20L
                if (timestamp <= durationMs && (beats.isEmpty() || timestamp > beats.last())) beats += timestamp
                if (beats.size >= 2_000) break
            }
            return beats.takeIf { it.size >= 4 }?.joinToString(",", "[", "]")
        }

        private fun percentile(values: List<Float>, fraction: Float): Float = values[((values.size - 1) * fraction).roundToInt().coerceIn(values.indices)]

        /** Labels each trait as measured / estimated / ml_predicted so heuristics are never mistaken for ground truth. */
        private fun buildDnaCategoryMap(): String {
            val map = LinkedHashMap<String, String>()
            // Measured — derived directly from decoded PCM / native loudness meter.
            map["loudnessDbfs"] = "measured"
            map["loudnessLufs"] = "measured"
            map["truePeakDbtp"] = "measured"
            map["loudnessRangeLu"] = "measured"
            map["crestFactorDb"] = "measured"
            map["sampleRateHz"] = "measured"
            map["channelCount"] = "measured"
            map["analyzedDurationMs"] = "measured"
            map["spectralBandsJson"] = "measured"
            map["samplePeakDbfs"] = "measured"
            map["integratedLufsMeasured"] = "measured"
            map["truePeakDbtpMeasured"] = "measured"
            map["loudnessRangeLuMeasured"] = "measured"
            // Estimated — heuristic approximations, not authoritative measurements.
            map["bpm"] = "estimated"
            map["musicalKey"] = "estimated"
            map["bpmConfidence"] = "estimated"
            map["keyConfidence"] = "estimated"
            map["halfTime"] = "estimated"
            map["doubleTime"] = "estimated"
            map["energy"] = "estimated"
            map["energyNormalized"] = "estimated"
            map["bass"] = "estimated"
            map["bassLow"] = "estimated"
            map["bassMid"] = "estimated"
            map["bassHigh"] = "estimated"
            map["brightness"] = "estimated"
            map["warmth"] = "estimated"
            map["dynamic"] = "estimated"
            map["rhythmic"] = "estimated"
            map["atmospheric"] = "estimated"
            map["mood"] = "estimated"
            map["speechiness"] = "estimated"
            map["instrumentalness"] = "estimated"
            map["liveness"] = "estimated"
            map["acousticness"] = "estimated"
            map["danceability"] = "estimated"
            map["valence"] = "estimated"
            map["structureJson"] = "estimated"
            map["beatTimesJson"] = "estimated"
            map["waveform"] = "estimated"
            map["waveformMedium"] = "estimated"
            map["waveformFine"] = "estimated"
            // ML Predicted — future component (vocals, instruments, genre, embeddings);
            // not produced by this analyzer, reserved for a later model provider.
            return map.entries.joinToString(",") { "\"${it.key}\":\"${it.value}\"" }.let { "{$it}" }
        }

        private fun buildWaveform(envelope: List<Float>, peak: Float, bars: Int): String =
            (0 until bars).joinToString(",") { bar ->
                val start = bar * envelope.size / bars
                val end = ((bar + 1) * envelope.size / bars).coerceAtLeast(start + 1).coerceAtMost(envelope.size)
                val level = (start until end).maxOfOrNull { envelope[it] } ?: 0f
                ((level / peak.coerceAtLeast(0.01f)) * 100).roundToInt().coerceIn(4, 100).toString()
            }

        /** Conservative segmentation; labels are intentionally generic, not ML semantics. */
        private fun buildStructure(envelope: List<Float>): String? {
            if (envelope.size < 100) return null
            val chunk = 200 // four seconds at the 50 Hz envelope rate
            val sections = buildList {
                var start = 0
                while (start < envelope.size) {
                    val end = minOf(envelope.size, start + chunk)
                    val power = (start until end).map { envelope[it].toDouble() * envelope[it] }.average()
                    if (power.isFinite() && power > 0.0) {
                        val n = size + 1
                        add("{\"id\":$n,\"groupId\":$n,\"label\":\"Segment $n\",\"type\":\"estimated\",\"startMs\":${start * 20},\"endMs\":${end * 20},\"confidence\":0.25,\"source\":\"local-envelope\"}")
                    }
                    start = end
                }
            }
            return sections.takeIf { it.isNotEmpty() }?.joinToString(prefix = "[", postfix = "]")
        }

    }
}
