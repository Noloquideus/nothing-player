package dev.noloquideus.nothingplayer.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/** Non-destructive second copy. Never replace or delete an existing user file. */
internal class LibraryProtection(private val context: Context) {
    private val resolver = context.contentResolver
    private val preferences = context.getSharedPreferences("library_protection", Context.MODE_PRIVATE)

    fun chooseFolder(uri: Uri) {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        require(DocumentFile.fromTreeUri(context, uri)?.canWrite() == true) { "Folder is not writable" }
        preferences.edit().putString("folder", uri.toString()).apply()
    }

    fun useDefaultFolder() { preferences.edit().remove("folder").apply() }

    fun grantRead(uri: Uri) {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun root(uri: Uri): DocumentFile = requireNotNull(DocumentFile.fromTreeUri(context, uri)) { "Folder unavailable" }

    fun source(uri: Uri): InputStream = requireNotNull(resolver.openInputStream(uri)) { "Audio unavailable" }
    fun hash(uri: Uri): String = source(uri).use { input ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun backupDownloaded(file: File, track: TrackEntity) {
        try {
            val audio = Uri.fromFile(file)
            val chosen = preferences.getString("folder", null)
            if (chosen != null) exportTrack(root(Uri.parse(chosen)), audio, file.extension, track)
            else copyToPublicMusic(audio, track, file.extension)
            preferences.edit().remove("last_error").apply()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // A backup failure must not invalidate an already imported track.
            preferences.edit().putString("last_error", "Automatic backup failed. Export your library from the Library screen.").apply()
            Log.w("LibraryProtection", "Automatic backup failed", error)
        }
    }

    fun lastError(): String? = preferences.getString("last_error", null)

    private fun safe(value: String): String = value.replace(Regex("""[^\p{L}\p{N} ._()-]"""), "_")
        .trim().trim('.').take(24).ifBlank { "Unknown" }

    private fun name(track: TrackEntity, hash: String, extension: String): String =
        "${safe(track.artist)} - ${safe(track.title)} [${hash.take(16)}].$extension"

    private fun extension(value: String): String = value.lowercase().takeIf { it in AUDIO_EXTENSIONS } ?: "mp3"
    private fun mime(ext: String): String = when (ext) {
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "ogg", "opus" -> "audio/ogg"
        else -> "application/octet-stream"
    }

    private fun copyToPublicMusic(audio: Uri, track: TrackEntity, ext: String) {
        val digest = hash(audio)
        val suffix = extension(ext)
        val displayName = name(track, digest, suffix)
        val path = Environment.DIRECTORY_MUSIC + "/Nothing Player/"
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        // Existing files are verified; never overwrite a file with the same name.
        val existing = resolver.query(collection, arrayOf(MediaStore.Audio.Media._ID),
            "${MediaStore.Audio.Media.DISPLAY_NAME} = ? AND ${MediaStore.Audio.Media.RELATIVE_PATH} = ?",
            arrayOf(displayName, path), null)?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(android.content.ContentUris.withAppendedId(collection, cursor.getLong(0)))
            }
        }.orEmpty()
        if (existing.any { runCatching { hash(it) == digest }.getOrDefault(false) }) return
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, mime(suffix))
            put(MediaStore.Audio.Media.RELATIVE_PATH, path)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val destination = requireNotNull(resolver.insert(collection, values)) { "Cannot create public music copy" }
        try {
            source(audio).use { input -> requireNotNull(resolver.openOutputStream(destination, "w")).use { input.copyTo(it) } }
            check(hash(destination) == digest) { "Public music copy failed checksum verification" }
            check(resolver.update(destination, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null) == 1)
        } catch (error: Exception) {
            runCatching { resolver.delete(destination, null, null) }
            throw error
        }
    }

    fun exportTrack(directory: DocumentFile, audio: Uri, ext: String, track: TrackEntity): String {
        val digest = hash(audio)
        val suffix = extension(ext)
        val filename = name(track, digest, suffix)
        val existing = directory.findFile(filename)
        if (existing != null) {
            check(hash(existing.uri) == digest) { "Existing export differs; choose another folder" }
        } else {
            val output = requireNotNull(directory.createFile(mime(suffix), filename)) { "Cannot create audio export" }
            try {
                source(audio).use { input -> requireNotNull(resolver.openOutputStream(output.uri, "w")).use { input.copyTo(it) } }
                check(hash(output.uri) == digest) { "Export checksum mismatch" }
                if (output.name != filename) check(output.renameTo(filename) && output.name == filename) { "Provider cannot preserve audio filename" }
            } catch (error: Exception) {
                runCatching { output.delete() }
                throw error
            }
        }
        val stem = filename.substringBeforeLast('.')
        if (track.lyricsLrc.isNotBlank()) writeNew(directory, "$stem.lrc", track.lyricsLrc)
        val json = JSONObject().put("schema", 1).put("sha256", digest)
            .put("title", track.title).put("artist", track.artist)
            .put("lyrics", track.lyrics).put("lrc", track.lyricsLrc)
            .put("favorite", track.favorite)
        writeNew(directory, "$stem.json", json.toString())
        return digest
    }

    fun writeNew(directory: DocumentFile, filename: String, value: String) {
        if (directory.findFile(filename) != null) return
        val file = requireNotNull(directory.createFile("application/octet-stream", filename)) { "Cannot create metadata export" }
        try {
            requireNotNull(resolver.openOutputStream(file.uri, "w")).bufferedWriter(Charsets.UTF_8).use { it.write(value) }
            if (file.name != filename) check(file.renameTo(filename) && file.name == filename) { "Provider cannot preserve sidecar filename" }
        } catch (error: Exception) {
            runCatching { file.delete() }
            throw error
        }
    }

    fun sidecar(audio: DocumentFile, directory: DocumentFile, hash: String): JSONObject? {
        val stem = audio.name?.substringBeforeLast('.') ?: return null
        val metadata = directory.findFile("$stem.json") ?: return null
        return runCatching {
            readMetadataJson(metadata.uri).takeIf { it.optInt("schema") == 1 && it.optString("sha256") == hash }
        }.getOrNull()
    }

    fun externalLrc(audio: DocumentFile, directory: DocumentFile): JSONObject? {
        val stem = audio.name?.substringBeforeLast('.') ?: return null
        val file = directory.findFile("$stem.lrc") ?: return null
        return runCatching {
            val lrc = readBoundedText(file.uri)
            val lines = dev.noloquideus.nothingplayer.lyrics.LrcParser.parse(lrc)
            if (lines.isEmpty()) null else JSONObject().put("lrc", lrc).put("lyrics", lines.joinToString("\n") { it.text })
        }.getOrNull()
    }

    fun readMetadataJson(uri: Uri): JSONObject = JSONObject(readBoundedText(uri))

    private fun readBoundedText(uri: Uri): String = source(uri).bufferedReader(Charsets.UTF_8).use { reader ->
        val text = StringBuilder()
        val buffer = CharArray(8192)
        while (true) {
            val read = reader.read(buffer)
            if (read < 0) break
            require(text.length + read <= 4_000_000) { "Metadata file too large" }
            text.append(buffer, 0, read)
        }
        text.toString()
    }

    companion object {
        val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus")
    }
}
