package dev.noloquideus.nothingplayer.lyrics

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

object WhisperAudioConverter {
    fun toWav16kMono(source: File, target: File, maxDurationSeconds: Int? = null) {
        require(source.isFile) { "Audio file is unavailable" }
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(source.absolutePath)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("Audio track is unavailable")
            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: error("Audio codec is unavailable")
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val pcm = decode(extractor, codec, maxDurationSeconds?.toLong()?.times(1_000_000L))
            val mono = downmixPcm16(pcm, channels)
            val resampled = resample(mono, sampleRate, TARGET_SAMPLE_RATE)
            target.parentFile?.mkdirs()
            writeWave(target, resampled, TARGET_SAMPLE_RATE, 1)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }

    private fun decode(extractor: MediaExtractor, codec: MediaCodec, maxDurationUs: Long?): ByteArray {
        val output = ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        while (!outputDone) {
            if (!inputDone) {
                val inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                if (inputIndex >= 0) {
                    val input = codec.getInputBuffer(inputIndex) ?: error("Decoder input unavailable")
                    input.clear()
                    val size = extractor.readSampleData(input, 0)
                    if (size < 0 || (maxDurationUs != null && extractor.sampleTime >= maxDurationUs)) {
                        codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val outputIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)
            when {
                outputIndex >= 0 -> {
                    val buffer = codec.getOutputBuffer(outputIndex)
                    if (buffer != null && info.size > 0) {
                        val bytes = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
                        bytes.position(info.offset)
                        bytes.limit(info.offset + info.size)
                        val chunk = ByteArray(bytes.remaining())
                        bytes.get(chunk)
                        output.write(chunk)
                    }
                    codec.releaseOutputBuffer(outputIndex, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                }
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
            }
        }
        return output.toByteArray()
    }

    private fun downmixPcm16(input: ByteArray, channels: Int): ShortArray {
        val samples = ShortArray(input.size / 2)
        ByteBuffer.wrap(input).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
        if (channels <= 1) return samples
        val frames = samples.size / channels
        return ShortArray(frames) { frame ->
            var sum = 0
            repeat(channels) { channel -> sum += samples[frame * channels + channel].toInt() }
            (sum / channels).toShort()
        }
    }

    private fun resample(input: ShortArray, sourceRate: Int, targetRate: Int): ShortArray {
        if (input.isEmpty() || sourceRate == targetRate) return input
        val outputSize = (input.size.toDouble() * targetRate / sourceRate).roundToInt().coerceAtLeast(1)
        return ShortArray(outputSize) { index ->
            val sourcePosition = index.toDouble() * sourceRate / targetRate
            val left = sourcePosition.toInt().coerceIn(0, input.lastIndex)
            val right = (left + 1).coerceAtMost(input.lastIndex)
            val fraction = sourcePosition - left
            (input[left] * (1.0 - fraction) + input[right] * fraction).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun writeWave(target: File, samples: ShortArray, sampleRate: Int, channels: Int) {
        val dataSize = samples.size * 2
        FileOutputStream(target).use { output ->
            output.write("RIFF".toByteArray())
            output.writeIntLe(36 + dataSize)
            output.write("WAVEfmt ".toByteArray())
            output.writeIntLe(16)
            output.writeShortLe(1)
            output.writeShortLe(channels)
            output.writeIntLe(sampleRate)
            output.writeIntLe(sampleRate * channels * 2)
            output.writeShortLe(channels * 2)
            output.writeShortLe(16)
            output.write("data".toByteArray())
            output.writeIntLe(dataSize)
            val buffer = ByteBuffer.allocate(16_384).order(ByteOrder.LITTLE_ENDIAN)
            samples.forEach { sample ->
                if (buffer.remaining() < 2) { output.write(buffer.array(), 0, buffer.position()); buffer.clear() }
                buffer.putShort(sample)
            }
            if (buffer.position() > 0) output.write(buffer.array(), 0, buffer.position())
        }
    }

    private fun FileOutputStream.writeIntLe(value: Int) {
        write(byteArrayOf(value.toByte(), (value shr 8).toByte(), (value shr 16).toByte(), (value shr 24).toByte()))
    }

    private fun FileOutputStream.writeShortLe(value: Int) {
        write(byteArrayOf(value.toByte(), (value shr 8).toByte()))
    }

    private const val TARGET_SAMPLE_RATE = 16_000
    private const val TIMEOUT_US = 10_000L
}
