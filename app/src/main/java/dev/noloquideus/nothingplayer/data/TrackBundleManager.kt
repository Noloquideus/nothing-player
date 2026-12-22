package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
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
    private val locations = StorageLocations(context)
    private val ownership = StorageOwnership(context)

    fun isManaged(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        if (path.startsWith("content:")) return locations.owns(locations.libraryTree(), Uri.parse(path))
        return isInsideRoot(File(path))
    }

    fun create(
        sourceAudio: Uri,
        extension: String,
        artwork: ByteArray?,
        plain: String,
        lrc: String,
    ): String {
        val tree = locations.libraryTree()
        if (tree != null) return createInTree(tree, sourceAudio, extension, artwork, plain, lrc)
        val directory = File(locations.privateLibrary(), UUID.randomUUID().toString()).apply { mkdirs() }
        val audio = File(directory, "audio.${extension.lowercase().takeIf { it in AUDIO_EXTENSIONS } ?: "mp3"}")
        try {
            copyFromUri(sourceAudio, audio)
            sync(audio.absolutePath, artwork, plain, lrc)
            ownership.remember(audio.absolutePath)
            return audio.absolutePath
        } catch (error: Exception) {
            directory.deleteRecursively()
            throw error
        }
    }

    /** Replaces sidecars atomically enough for small metadata files and removes old cover revisions. */
    fun sync(audioPath: String?, artwork: ByteArray?, plain: String, lrc: String) {
        val tree = locations.libraryTree()
        if (tree != null && audioPath?.startsWith("content:") == true) {
            syncTree(tree, Uri.parse(audioPath), artwork, plain, lrc)
            return
        }
        val directory = audioPath?.let(::File)?.parentFile ?: return
        if (!isInsideRoot(directory)) return
        directory.mkdirs()
        directory.listFiles()?.filter { it.name.startsWith("cover.") }?.forEach { it.delete() }
        writeOrDelete(File(directory, "cover.jpg"), artwork)
        writeTextOrDelete(File(directory, "lyrics.txt"), plain)
        writeTextOrDelete(File(directory, "lyrics.lrc"), lrc)
        rememberSidecar(File(directory, "cover.jpg"))
        rememberSidecar(File(directory, "lyrics.txt"))
        rememberSidecar(File(directory, "lyrics.lrc"))
    }


    private fun rememberSidecar(file: File) {
        if (file.isFile) ownership.remember(file.absolutePath)
    }

    fun delete(audioPath: String?) {
        if (audioPath?.startsWith("content:") == true) {
            val uri = Uri.parse(audioPath)
            val tree = locations.libraryTree() ?: return
            val parent = locations.parent(tree, uri) ?: return
            DocumentFile.fromSingleUri(context, parent)?.delete()
            return
        }
        val directory = audioPath?.let(::File)?.parentFile ?: return
        if (isInsideRoot(directory)) directory.deleteRecursively()
    }


    private fun createInTree(tree: Uri, sourceAudio: Uri, extension: String, artwork: ByteArray?, plain: String, lrc: String): String {
        val root = locations.tree(tree)
        val folder = requireNotNull(root.createDirectory(UUID.randomUUID().toString())) { "Cannot create library folder" }
        val suffix = extension.lowercase().takeIf { it in AUDIO_EXTENSIONS } ?: "mp3"
        val audio = requireNotNull(folder.createFile(audioMime(suffix), "audio.$suffix")) { "Cannot create library audio" }
        try {
            context.contentResolver.openInputStream(sourceAudio).use { source ->
                requireNotNull(source) { "Audio unavailable" }
                context.copyToDocument(source, audio.uri)
            }
            syncTree(tree, audio.uri, artwork, plain, lrc)
            ownership.remember(audio.uri.toString())
            return audio.uri.toString()
        } catch (error: Exception) {
            folder.delete()
            throw error
        }
    }


    private fun syncTree(tree: Uri, audio: Uri, artwork: ByteArray?, plain: String, lrc: String) {
        val parent = locations.parent(tree, audio) ?: return
        removeNamed(tree, parent, "cover.")
        removeNamed(tree, parent, "lyrics.txt")
        removeNamed(tree, parent, "lyrics.lrc")
        writeDocument(parent, "image/jpeg", "cover.jpg", artwork)
        writeText(parent, "lyrics.txt", plain)
        writeText(parent, "lyrics.lrc", lrc)
    }


    private fun writeDocument(parent: Uri, mime: String, name: String, bytes: ByteArray?) {
        if (bytes == null || bytes.isEmpty()) return
        val file = DocumentsContract.createDocument(context.contentResolver, parent, mime, name) ?: return
        context.copyToDocument(bytes.inputStream(), file)
        ownership.remember(file.toString())
    }


    private fun writeText(parent: Uri, name: String, value: String) {
        if (value.isBlank()) return
        writeDocument(parent, "text/plain", name, value.toByteArray(Charsets.UTF_8))
    }


    private fun removeNamed(tree: Uri, parent: Uri, prefix: String) {
        val parentId = DocumentsContract.getDocumentId(parent)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val names = context.contentResolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(1).orEmpty()
                        if (name.startsWith(prefix)) add(cursor.getString(0))
                    }
                }
            }.orEmpty()
        names.forEach { id ->
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        }
    }


    private fun audioMime(extension: String): String = when (extension) {
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "ogg", "opus" -> "audio/ogg"
        else -> "application/octet-stream"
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
        val base = locations.privateLibrary().canonicalFile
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


