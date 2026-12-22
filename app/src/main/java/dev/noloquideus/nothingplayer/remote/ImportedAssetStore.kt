package dev.noloquideus.nothingplayer.remote

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.data.TrackRepositoryDependencies
import dev.noloquideus.nothingplayer.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
internal data class ImportedTrackContent(val cover: String? = null, val plain: String = "", val lrc: String = "") {
    fun artwork(): ByteArray? = cover?.let { Base64.decode(it, Base64.NO_WRAP) }
}

/** Per-song metadata is kept outside the playlist index; no streaming URLs or credentials. */
class ImportedAssetStore(context: Context, private val dependencies: TrackRepositoryDependencies, private val tracks: TrackRepository) {
    private val directory = File(context.noBackupFilesDir, "online-track-assets")
    private fun entry(playlist: String, index: Int): File {
        require(playlist.matches(Regex("[a-f0-9]{64}")) && index in 0..15000)
        return File(File(directory, playlist), index.toString() + ".json")
    }

    suspend fun findLocal(song: ImportedSong): Track? {
        val matches = dependencies.trackDao.exactAvailable(song.title, song.artist)
            .filter { song.durationMs <= 0 || it.durationMs <= 0 || kotlin.math.abs(song.durationMs - it.durationMs) <= 10_000 }
        val single = matches.singleOrNull()?.asExternalModel() ?: return null
        return single.takeIf { tracks.isTrackAudioAvailable(it) }
    }

    internal suspend fun read(playlist: String, index: Int): ImportedTrackContent? = withContext(Dispatchers.IO) {
        val file = entry(playlist, index)
        if (!file.exists()) null else runCatching { Json.decodeFromString<ImportedTrackContent>(AtomicFile(file).readFully().toString(Charsets.UTF_8)) }.getOrNull()
    }

    internal suspend fun enrich(playlist: String, index: Int, song: ImportedSong, local: Track?, publicArtworkUrl: String?): ImportedAssets = withContext(Dispatchers.IO) {
        val old = read(playlist, index)
        val cover = local?.artwork ?: old?.artwork() ?: attempt { dependencies.artwork.normalize(dev.noloquideus.nothingplayer.download.AuthorizedAudioDownloader().artwork(publicArtworkUrl)) } ?: attempt { dependencies.artwork.find(song.artist, song.title) }
        val lyrics = if ((!local?.lyrics.isNullOrBlank() || !local?.lyricsLrc.isNullOrBlank())) {
            local?.lyrics.orEmpty() to local?.lyricsLrc.orEmpty()
        } else if (old != null && (old.plain.isNotBlank() || old.lrc.isNotBlank())) old.plain to old.lrc
        else attempt { dependencies.lyrics.lookup(song.artist, song.title, song.durationMs) } ?: ("" to "")
        val content = ImportedTrackContent(cover?.takeIf { it.size <= 256 * 1024 }?.let { Base64.encodeToString(it, Base64.NO_WRAP) },
            lyrics.first.take(100_000), lyrics.second.take(100_000))
        val file = entry(playlist, index)
        file.parentFile?.mkdirs()
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try {
            stream.write(Json.encodeToString(content).toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (e: Exception) { atomic.failWrite(stream); throw e }
        ImportedAssets(local?.uri, content.cover != null, content.plain.isNotBlank() || content.lrc.isNotBlank())
    }

    internal suspend fun remove(playlist: String) = withContext(Dispatchers.IO) { entry(playlist, 0).parentFile?.deleteRecursively() }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try { block() }
    catch (e: CancellationException) { throw e }
    catch (_: Exception) { null }
}
