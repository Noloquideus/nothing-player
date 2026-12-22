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

/** Public music and lyric storage plus explicit exports. Never overwrite user files. */
internal class LibraryProtection(private val context: Context) {
    private val resolver = context.contentResolver
    private val preferences = context.getSharedPreferences("library_protection", Context.MODE_PRIVATE)
    private val locations = StorageLocations(context)
    private val ownership = StorageOwnership(context)

    fun chooseFolder(uri: Uri) {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        require(DocumentFile.fromTreeUri(context, uri)?.canWrite() == true) { "Folder is not writable" }
    }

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

    fun lastError(): String? = preferences.getString("last_error", null)

    private fun safe(value: String): String = value.replace(Regex("""[^\p{L}\p{N} ._()-]"""), "_")
        .trim().trim('.').take(24).ifBlank { "Unknown" }

    private fun stem(title: String, artist: String, hash: String): String =
        "${safe(artist)} - ${safe(title)} [${hash.take(16)}]"

    private fun name(track: TrackEntity, hash: String, extension: String): String =
        "${stem(track.title, track.artist, hash)}.$extension"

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

    /** Publish the validated temporary audio into the shared Downloads collection.
     * The returned content URI, not a private copy, is used for playback.
     */
    fun saveAudio(file: File, title: String, artist: String): Uri {
        val audio = Uri.fromFile(file)
        val digest = hash(audio)
        val suffix = extension(file.extension)
        val filename = "${stem(title, artist, digest)}.$suffix"
        return publish(filename, mime(suffix), digest) { source(audio) }
    }

    /** Deletes only files that this app published to its own Downloads/Nothing Player collection. */
    fun deleteManagedLocation(value: String?) {
        val uri = value?.takeIf { it.startsWith("content:") }?.let(Uri::parse) ?: return
        runCatching {
            val owned = resolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.RELATIVE_PATH),
                null,
                null,
                null,
            )?.use { cursor -> cursor.moveToFirst() && cursor.getString(0) == publicPath() } == true
            val ownedTree = locations.owns(locations.downloadsTree(), uri)
            if (ownedTree) {
                androidx.documentfile.provider.DocumentFile.fromSingleUri(context, uri)?.delete()
                return@runCatching
            }
            if (owned) resolver.delete(uri, null, null)
        }
    }

    /** Export current lyrics independently of Room. Never overwrite user files:
     * changed text gets a new revision, while identical bytes reuse the existing file.
     */
    fun saveLyrics(track: TrackEntity) {
        try {
            if (track.lyrics.isBlank() && track.lyricsLrc.isBlank()) return
            val location = audioLocationUri(track.uri, track.localFilePath)
            val sharedName = if (location.scheme == "content") {
                resolver.query(location, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            } else null
            val audioHash = track.audioHash ?: digest(track.uri.toByteArray(Charsets.UTF_8))
            val sourceStem = sharedName?.substringBeforeLast('.')
            val base = sourceStem?.takeIf { it.endsWith("[${audioHash.take(16)}]") && it.length <= 120 }
                ?: stem(track.title, track.artist, audioHash)
            fun save(text: String, ext: String) {
                if (text.isBlank()) return
                val bytes = text.toByteArray(Charsets.UTF_8)
                val sum = digest(bytes)
                synchronized(publicWriteLock) {
                    val primary = "$base.$ext"
                    val previous = findLatestLyrics(base, ext)
                    if (previous != null && matches(previous, sum)) return@synchronized
                    val target = if (previous == null) primary
                        else "$base [lyrics-${System.currentTimeMillis()}-${sum.take(12)}].$ext"
                    // MediaStore derives filename extensions from MIME types. Use the
                    // platform mapping, including unknown .lrc, instead of text/plain.
                    val type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                        ?: "application/octet-stream"
                    publish(target, type, sum) { bytes.inputStream() }
                }
            }
            save(track.lyricsLrc, "lrc")
            save(track.lyrics, "txt")
            preferences.edit().remove("last_error").apply()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            preferences.edit().putString("last_error", "Could not save lyrics to Download/Nothing Player. Your text remains in the library.").apply()
            Log.w("LibraryProtection", "Shared lyrics save failed", error)
        }
    }

    private fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    private val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private fun publicPath(): String = locations.downloadsRelativePath()

    private fun findShared(filename: String): List<Uri> =
        resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0",
            arrayOf(filename, publicPath()), null)?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(android.content.ContentUris.withAppendedId(collection, cursor.getLong(0)))
            }
        }.orEmpty()

    private fun findLatestLyrics(base: String, ext: String): Uri? {
        locations.downloadsTree()?.let { tree ->
            val root = locations.tree(tree)
            val primary = root.findFile("$base.$ext")
            if (primary != null) return primary.uri
            return root.listFiles().firstOrNull { file ->
                val name = file.name.orEmpty()
                name.startsWith("$base [lyrics-") && name.endsWith("].$ext")
            }?.uri
        }
        val columns = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
        return resolver.query(collection, columns,
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0 AND (${MediaStore.MediaColumns.DISPLAY_NAME} = ? OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?)",
            arrayOf(publicPath(), "$base.$ext", "$base [lyrics-%].$ext"),
            "${MediaStore.MediaColumns._ID} DESC")?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1)
                if (name == "$base.$ext" || (name.startsWith("$base [lyrics-") && name.endsWith("].$ext"))) {
                    return@use android.content.ContentUris.withAppendedId(collection, cursor.getLong(0))
                }
            }
            null
        }
    }

    private fun matches(uri: Uri, expected: String): Boolean = runCatching { hash(uri) == expected }.getOrDefault(false)

    private fun publish(filename: String, type: String, expected: String, input: () -> InputStream): Uri =
        synchronized(publicWriteLock) {
            locations.downloadsTree()?.let {
                val published = publishTree(it, filename, type, expected, input)
                ownership.remember(published.toString())
                return@synchronized published
            }
            findShared(filename).firstOrNull { matches(it, expected) }?.let {
                ownership.remember(it.toString())
                return@synchronized it
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, type)
                put(MediaStore.MediaColumns.RELATIVE_PATH, publicPath())
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val destination = requireNotNull(resolver.insert(collection, values)) { "Cannot create shared file" }
            try {
                input().use { source -> requireNotNull(resolver.openOutputStream(destination, "w")).use { source.copyTo(it) } }
                check(hash(destination) == expected) { "Shared file checksum mismatch" }
                check(resolver.update(destination, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1)
                val actual = resolver.query(destination, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                check(actual?.substringAfterLast('.')?.equals(filename.substringAfterLast('.'), true) == true) { "Android changed the file extension" }
                ownership.remember(destination.toString())
                destination
            } catch (error: Exception) {
                // Only discard the incomplete row created by this invocation.
                runCatching { resolver.delete(destination, null, null) }
                throw error
            }
        }


    private fun publishTree(tree: Uri, filename: String, type: String, expected: String, input: () -> InputStream): Uri {
        val root = locations.tree(tree)
        root.findFile(filename)?.takeIf { matches(it.uri, expected) }?.let { return it.uri }
        val output = requireNotNull(root.createFile(type, filename)) { "Cannot create saved file" }
        try {
            context.copyToDocument(input(), output.uri)
            check(hash(output.uri) == expected) { "Shared file checksum mismatch" }
            return output.uri
        } catch (error: Exception) {
            runCatching { output.delete() }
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
        if (track.lyrics.isNotBlank()) writeNew(directory, "$stem.txt", track.lyrics)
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

    fun readLocalText(uri: Uri): String? = runCatching { readBoundedText(uri).removePrefix("\uFEFF") }.getOrNull()

    fun readLocalLrc(uri: Uri): Pair<String, String>? = runCatching {
        val lrc = readBoundedText(uri).removePrefix("\uFEFF")
        val lines = dev.noloquideus.nothingplayer.lyrics.LrcParser.parse(lrc)
        if (lines.isEmpty()) null else lines.joinToString("\n") { it.text } to lrc
    }.getOrNull()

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
        private val publicWriteLock = Any()
        val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus")
    }
}
