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
        var accumulator: AudioDnaAccumulator? = null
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
            val features = AudioDnaAccumulator()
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
            return features.finish(trackUri, sourceHash).toEntity()
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            accumulator?.close()
            extractor.release()
        }
    }

}
