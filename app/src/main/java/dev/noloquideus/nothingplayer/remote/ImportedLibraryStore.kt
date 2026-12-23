package dev.noloquideus.nothingplayer.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.io.File
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

/** Durable online metadata, kept locally. No tokens or streaming URLs in this file. */
class ImportedLibraryStore(context: Context) {
    private val app = context.applicationContext
    private val file = AtomicFile(File(app.noBackupFilesDir, "online-library.json"))
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun read(): List<ImportedPlaylist> = withContext(Dispatchers.IO) { mutex.withLock { readLocked() } }
    suspend fun parse(provider: ImportProvider, uri: Uri): List<ImportedPlaylist> = withContext(Dispatchers.IO) {
        val name = app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "playlist"
        app.contentResolver.openInputStream(uri)?.use { ImportedLibraryParser.parse(provider, name, it) } ?: error("Could not read the file.")
    }
    suspend fun add(incoming: List<ImportedPlaylist>): List<ImportedPlaylist> = mutate { current ->
        val combined = (current + incoming).distinctBy { it.id }
        require(combined.size <= MAX_PLAYLISTS && combined.sumOf { it.songs.size } <= MAX_TRACKS) { "Imported library limit reached." }
        combined
    }
    suspend fun remove(id: String): List<ImportedPlaylist> = mutate { it.filterNot { playlist -> playlist.id == id } }
    suspend fun setMatch(playlistId: String, index: Int, match: ImportedMatch?): List<ImportedPlaylist> = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId || index !in playlist.songs.indices) playlist
            else playlist.copy(songs = playlist.songs.toMutableList().apply { set(index, get(index).copy(match = match)) })
        }
    }
    suspend fun setMatches(playlistId: String, matches: Map<Int, ImportedMatch>): List<ImportedPlaylist> = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId) playlist else playlist.copy(songs = playlist.songs.mapIndexed { index, song ->
                matches[index]?.let { song.copy(match = it) } ?: song
            })
        }
    }
    suspend fun setEnriched(playlistId: String, updates: Map<Int, ImportedSong>): List<ImportedPlaylist> = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId) playlist else playlist.copy(songs = playlist.songs.mapIndexed { index, song ->
                updates[index] ?: song
            })
        }
    }
    private suspend fun mutate(change: (List<ImportedPlaylist>) -> List<ImportedPlaylist>): List<ImportedPlaylist> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = change(readLocked())
            val stream = file.startWrite()
            try { stream.write(json.encodeToString(current).toByteArray(Charsets.UTF_8)); file.finishWrite(stream) }
            catch (e: Exception) { file.failWrite(stream); throw e }
            current
        }
    }
    private fun readLocked(): List<ImportedPlaylist> =
        if (!file.baseFile.exists()) emptyList() else json.decodeFromString<List<ImportedPlaylist>>(file.readFully().toString(Charsets.UTF_8))
}

/** Some servers use URLs as IDs (including WebDAV); persist only a stable digest. */
