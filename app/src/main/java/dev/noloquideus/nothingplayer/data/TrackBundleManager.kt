package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.util.UUID

/**
 * Owns the editable on-device representation of a track.
 *
 * A bundle keeps audio, cover, plain lyrics and LRC together.  The database still
 * keeps the original URI for identity/backwards compatibility, while playback
 * uses the managed audio path when one exists.
 */
class TrackBundleManager(private val context: Context) {
    private val root = File(context.filesDir, "music")

    fun isManaged(path: String?): Boolean = path?.let { isInsideRoot(File(it)) } == true

    fun create(
        sourceAudio: Uri,
        extension: String,
        artwork: ByteArray?,
        plain: String,
        lrc: String,
    ): String {
        val directory = File(root, UUID.randomUUID().toString()).apply { mkdirs() }
        val audio = File(directory, "audio.${extension.lowercase().takeIf { it in AUDIO_EXTENSIONS } ?: "mp3"}")
        try {
            copyFromUri(sourceAudio, audio)
            sync(audio.absolutePath, artwork, plain, lrc)
            return audio.absolutePath
        } catch (error: Exception) {
            directory.deleteRecursively()
            throw error
        }
    }

    /** Replaces sidecars atomically enough for small metadata files and removes old cover revisions. */
    fun sync(audioPath: String?, artwork: ByteArray?, plain: String, lrc: String) {
        val directory = audioPath?.let(::File)?.parentFile ?: return
        if (!isInsideRoot(directory)) return
        directory.mkdirs()
        directory.listFiles()?.filter { it.name.startsWith("cover.") }?.forEach { it.delete() }
        writeOrDelete(File(directory, "cover.jpg"), artwork)
        writeTextOrDelete(File(directory, "lyrics.txt"), plain)
        writeTextOrDelete(File(directory, "lyrics.lrc"), lrc)
    }

    fun delete(audioPath: String?) {
        val directory = audioPath?.let(::File)?.parentFile ?: return
        if (isInsideRoot(directory)) directory.deleteRecursively()
    }

    fun readBytes(uri: Uri, maxBytes: Long = 2L * 1024 * 1024): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input -> readBounded(input, maxBytes) }
    }.getOrNull()

    private fun copyFromUri(uri: Uri, destination: File) {
        val input = requireNotNull(context.contentResolver.openInputStream(uri)) { "Audio unavailable" }
        input.use { source -> destination.outputStream().use { source.copyTo(it, DEFAULT_BUFFER) } }
    }

    private fun writeOrDelete(file: File, bytes: ByteArray?) {
        if (bytes == null || bytes.isEmpty()) file.delete() else file.writeBytes(bytes)
    }

    private fun writeTextOrDelete(file: File, value: String) {
        if (value.isBlank()) file.delete() else file.writeText(value, Charsets.UTF_8)
    }

    private fun isInsideRoot(file: File): Boolean = runCatching {
        val base = root.canonicalFile
        val candidate = file.canonicalFile
        candidate.path == base.path || candidate.path.startsWith(base.path + File.separator)
    }.getOrDefault(false)

    private fun readBounded(input: InputStream, maxBytes: Long): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            require(total <= maxBytes) { "Metadata file is too large" }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    companion object {
        private const val DEFAULT_BUFFER = 64 * 1024
        private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav")
    }
}


