package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.security.MessageDigest

/** Android/file-system boundary for importing audio and reading media metadata. */
interface TrackFileManager {
    fun readMetadata(uri: Uri): ImportedMetadata
    fun hashUri(uri: Uri): String?
    fun hashFile(file: File): String?
    fun isAvailable(uri: String, localFilePath: String?): Boolean
    fun deleteManaged(path: String)
}

/** Metadata and identity are separate contracts even though Android currently shares one implementation. */
interface TrackMetadataRepository {
    fun read(uri: Uri): ImportedMetadata
}

interface TrackIdentityResolver {
    fun hashUri(uri: Uri): String?
    fun hashFile(file: File): String?
    fun hashText(value: String): String
}

class AndroidTrackFileManager(
    private val context: Context,
    private val artwork: ArtworkRepository,
) : TrackFileManager, TrackMetadataRepository, TrackIdentityResolver {
    override fun read(uri: Uri): ImportedMetadata = readMetadata(uri)
    override fun readMetadata(uri: Uri): ImportedMetadata {
        val fallbackTitle = DocumentFile.fromSingleUri(context, uri)?.name?.substringBeforeLast('.')?.takeIf(String::isNotBlank) ?: "Unknown track"
        val filenameParts = parseFilename(fallbackTitle)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val embeddedLyrics = runCatching {
                context.contentResolver.openInputStream(uri)?.use(EmbeddedLyricsReader::read)
            }.getOrNull() ?: EmbeddedLyricsReader.Result()
            val taggedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
            val taggedArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
            val title = taggedTitle.takeUnless { it.isBlank() || (filenameParts != null && it.startsWith("${filenameParts.first} -", true)) }
                ?: filenameParts?.second ?: taggedTitle
            val artist = taggedArtist.takeUnless { it.isBlank() || it.equals("Unknown artist", true) || it.equals("New Rap Music", true) }
                ?: filenameParts?.first ?: taggedArtist
            ImportedMetadata(
                title = title.ifBlank { fallbackTitle },
                artist = artist.ifBlank { "Unknown artist" },
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                artwork = retriever.embeddedPicture?.let(artwork::normalize),
                embeddedLyrics = embeddedLyrics.plain,
                embeddedLyricsLrc = embeddedLyrics.lrc,
            )
        } finally { retriever.release() }
    }

    private fun parseFilename(stem: String): Pair<String, String>? {
        val separator = Regex("\\s+[-–—]\\s+").find(stem) ?: return null
        val artist = stem.substring(0, separator.range.first).trim()
        val title = stem.substring(separator.range.last + 1).replace(Regex("\\s*\\[[^]]+]\\s*$"), "").trim()
        return artist.takeIf(String::isNotBlank)?.let { it to title.takeIf(String::isNotBlank).orEmpty() }
    }

    override fun hashUri(uri: Uri): String? = runCatching { context.contentResolver.openInputStream(uri)?.use(::hashStream) }.getOrNull()
    override fun hashFile(file: File): String? = runCatching { file.inputStream().use(::hashStream) }.getOrNull()
    override fun hashText(value: String): String = hashStream(value.byteInputStream())
    override fun isAvailable(uri: String, localFilePath: String?): Boolean = runCatching {
        val audio = audioLocationUri(uri, localFilePath)
        when (audio.scheme) {
            "file" -> audio.path?.let { File(it).isFile } == true
            "content" -> context.contentResolver.openFileDescriptor(audio, "r")?.use { true } ?: false
            else -> false
        }
    }.getOrDefault(false)
    override fun deleteManaged(path: String) {
        val file = File(path)
        if (file.absolutePath.startsWith(context.filesDir.absolutePath + File.separator)) file.delete()
    }

    private fun hashStream(input: java.io.InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) { val read = input.read(buffer); if (read < 0) break; digest.update(buffer, 0, read) }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

data class ImportedMetadata(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artwork: ByteArray?,
    val embeddedLyrics: String = "",
    val embeddedLyricsLrc: String = "",
)
