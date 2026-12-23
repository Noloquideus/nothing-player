package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy.AudioStatus
import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy.Probe
import dev.noloquideus.nothingplayer.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest

/** Read-only scan of the active local audio; no downloads, no writes, no external URLs. */
internal class LibraryDoctorScanner(private val context: Context) {
    suspend fun scan(tracks: List<Track>, onProgress: suspend (Int, Int) -> Unit = { _, _ -> }): List<Probe> = withContext(Dispatchers.IO) {
        val cached = mutableMapOf<String, AudioProbe>()
        val result = ArrayList<Probe>(tracks.size)
        onProgress(0, tracks.size)
        tracks.forEachIndexed { index, track ->
            currentCoroutineContext().ensureActive()
            val uri = audioLocationUri(track.uri, track.localFilePath)
            val location = uri.toString()
            val audio = if (uri.scheme != "file" && uri.scheme != "content") {
                AudioProbe(AudioStatus.NO_LOCAL_AUDIO)
            } else cached[location] ?: probeAudio(uri).also { cached[location] = it }
            result += Probe(track, audio.status, audio.hash, audio.bytes, location,
                invalidArtwork = !isArtworkValid(track.artwork), embeddedTitle = audio.title, embeddedArtist = audio.artist)
            onProgress(index + 1, tracks.size)
        }
        result
    }

    private data class AudioProbe(
        val status: AudioStatus,
        val hash: String? = null,
        val bytes: Long = 0,
        val title: String? = null,
        val artist: String? = null,
    )

    private suspend fun probeAudio(uri: Uri): AudioProbe {
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        try {
            val input = if (uri.scheme == "file") File(requireNotNull(uri.path)).inputStream()
                else context.contentResolver.openInputStream(uri) ?: return AudioProbe(AudioStatus.INACCESSIBLE)
            input.use {
                val buffer = ByteArray(128 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val size = it.read(buffer)
                    if (size < 0) break
                    digest.update(buffer, 0, size)
                    total += size
                }
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { return AudioProbe(AudioStatus.INACCESSIBLE) }
        if (total == 0L) return AudioProbe(AudioStatus.UNREADABLE)
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        currentCoroutineContext().ensureActive()
        val extractor = MediaExtractor()
        val readable = try {
            extractor.setDataSource(context, uri, null)
            val audioIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            }
            if (audioIndex == null) false else {
                extractor.selectTrack(audioIndex)
                val first = readableSample(extractor)
                val format = extractor.getTrackFormat(audioIndex)
                val duration = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
                // Probe later packets when seeking is supported. A successful probe is not a full decode.
                first && (duration <= 2_000_000L || listOf(duration / 2, duration - 1_000_000L).all { position ->
                    try {
                        extractor.seekTo(position, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                        // Some streams do not provide seek points; start-of-file remains the verified check.
                        extractor.sampleTime < 0L || readableSample(extractor)
                    } catch (_: Exception) { true }
                })
            }
        } catch (_: Exception) { false }
        finally { runCatching { extractor.release() } }
        if (!readable) return AudioProbe(AudioStatus.UNREADABLE, hash, total)
        val retriever = MediaMetadataRetriever()
        val tags = try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) to
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
        } catch (_: Exception) { null to null }
        finally { runCatching { retriever.release() } }
        return AudioProbe(AudioStatus.READABLE, hash, total, tags.first, tags.second)
    }

    private fun readableSample(extractor: MediaExtractor): Boolean {
        val size = extractor.sampleSize
        if (extractor.sampleTime < 0L || size <= 0L) return false
        // Don't allocate an unbounded packet buffer from malformed container metadata.
        if (size > 8 * 1024 * 1024L) return true
        return extractor.readSampleData(ByteBuffer.allocate(size.toInt()), 0) > 0
    }

    companion object {
        fun isArtworkValid(bytes: ByteArray?): Boolean {
            if (bytes == null || bytes.isEmpty()) return false
            return try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) false else {
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 128) sample *= 2
                    val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    image?.recycle()
                    image != null
                }
            } catch (_: Exception) { false }
        }
    }
}
