package dev.noloquideus.nothingplayer.download

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

class AndroidAudioTranscoder {
    suspend fun transcode(input: File, output: File, onProgress: (Float?) -> Unit) = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: LameEncoder? = null
        try {
            extractor.setDataSource(input.absolutePath)
            val trackIndex = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw DownloadFailure.Conversion()
            extractor.selectTrack(trackIndex)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: throw DownloadFailure.Conversion()
            val durationUs = inputFormat.getLongOrNull(MediaFormat.KEY_DURATION)
            inputFormat.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()
            val bufferInfo = MediaCodec.BufferInfo()
            val mp3Buffer = ByteArray(64 * 1024)
            var outputSampleRate = 0
            var outputChannels = 0
            var inputEnded = false
            var outputEnded = false
            FileOutputStream(output).use { stream ->
                while (!outputEnded) {
                    coroutineContext.ensureActive()
                    if (!inputEnded) {
                        val index = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (index >= 0) {
                            val buffer = decoder.getInputBuffer(index) ?: throw DownloadFailure.Conversion()
                            val size = extractor.readSampleData(buffer, 0)
                            if (size < 0) {
                                decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputEnded = true
                            } else {
                                decoder.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    when (val index = decoder.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val format = decoder.outputFormat
                            val encoding = format.getIntegerOrDefault(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                            if (encoding != AudioFormat.ENCODING_PCM_16BIT) throw DownloadFailure.UnsupportedAudio()
                            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            if (channels !in 1..2) throw DownloadFailure.UnsupportedAudio()
                            if (encoder == null) {
                                encoder = LameEncoder(sampleRate, channels, quality = 0)
                                outputSampleRate = sampleRate
                                outputChannels = channels
                            } else if (sampleRate != outputSampleRate || channels != outputChannels) {
                                throw DownloadFailure.UnsupportedAudio()
                            }
                        }
                        MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                        else -> if (index >= 0) {
                            val buffer = decoder.getOutputBuffer(index) ?: throw DownloadFailure.Conversion()
                            if (bufferInfo.size > 0) {
                                buffer.position(bufferInfo.offset)
                                buffer.limit(bufferInfo.offset + bufferInfo.size)
                                val shorts = ShortArray(buffer.remaining() / 2)
                                buffer.order(ByteOrder.nativeOrder()).asShortBuffer().get(shorts)
                                val activeEncoder = encoder ?: throw DownloadFailure.Conversion()
                                val written = activeEncoder.encode(shorts, shorts.size / activeEncoder.channels, mp3Buffer)
                                if (written > 0) stream.write(mp3Buffer, 0, written)
                                onProgress(durationUs?.takeIf { it > 0 }?.let {
                                    (bufferInfo.presentationTimeUs.toFloat() / it).coerceIn(0f, 1f)
                                })
                            }
                            outputEnded = bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                            decoder.releaseOutputBuffer(index, false)
                        }
                    }
                }
                val activeEncoder = encoder ?: throw DownloadFailure.Conversion()
                val written = activeEncoder.flush(mp3Buffer)
                if (written > 0) stream.write(mp3Buffer, 0, written)
                stream.fd.sync()
            }
            if (!output.isFile || output.length() == 0L) throw DownloadFailure.Conversion()
            onProgress(1f)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            output.delete()
            throw cancelled
        } catch (failure: DownloadFailure) {
            output.delete()
            throw failure
        } catch (error: Exception) {
            output.delete()
            throw DownloadFailure.Conversion(error)
        } finally {
            encoder?.close()
            runCatching { decoder?.stop() }
            decoder?.release()
            extractor.release()
        }
    }

    private companion object {
        const val CODEC_TIMEOUT_US = 10_000L
    }
}

private fun MediaFormat.getLongOrNull(key: String) = if (containsKey(key)) getLong(key) else null
private fun MediaFormat.getIntegerOrDefault(key: String, default: Int) = if (containsKey(key)) getInteger(key) else default
