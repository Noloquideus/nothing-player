package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import dev.noloquideus.nothingplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class TrackRepository(
    private val context: Context,
    private val dao: TrackDao = AppDatabase.get(context).trackDao(),
) {
    val tracks: Flow<List<Track>> = dao.observeAll().map { rows -> rows.map(TrackEntity::asExternalModel) }

    suspend fun importUris(uris: List<Uri>): ImportResult = withContext(Dispatchers.IO) {
        var imported = 0
        val errors = mutableListOf<String>()
        uris.distinct().forEachIndexed { index, uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
                val metadata = readMetadata(uri)
                dao.upsert(
                    TrackEntity(
                        uri = uri.toString(),
                        title = metadata.title,
                        artist = metadata.artist,
                        durationMs = metadata.durationMs,
                        artwork = metadata.artwork,
                        isAvailable = true,
                        importedAt = System.currentTimeMillis() + index,
                    ),
                )
                imported++
            }.onFailure { error -> errors += (error.message ?: uri.toString()) }
        }
        ImportResult(imported, errors)
    }

    suspend fun refreshAvailability() = withContext(Dispatchers.IO) {
        dao.getAll().forEach { row ->
            val available = runCatching {
                context.contentResolver.openFileDescriptor(Uri.parse(row.uri), "r")?.use { true } ?: false
            }.getOrDefault(false)
            if (available != row.isAvailable) dao.setAvailable(row.uri, available)
        }
    }

    suspend fun remove(uri: String) = withContext(Dispatchers.IO) {
        dao.deleteByUri(uri)
        runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    private fun readMetadata(uri: Uri): ImportedMetadata {
        val fallbackTitle = DocumentFile.fromSingleUri(context, uri)?.name
            ?.substringBeforeLast('.')?.takeIf(String::isNotBlank) ?: "Unknown track"
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            ImportedMetadata(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf(String::isNotBlank) ?: fallbackTitle,
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf(String::isNotBlank) ?: "Unknown artist",
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                artwork = createArtworkThumbnail(retriever.embeddedPicture),
            )
        } finally {
            retriever.release()
        }
    }

    private fun createArtworkThumbnail(raw: ByteArray?): ByteArray? {
        if (raw == null || raw.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > ARTWORK_SIZE * 2 || bounds.outHeight / sample > ARTWORK_SIZE * 2) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(
            raw,
            0,
            raw.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
        val scale = minOf(1f, ARTWORK_SIZE.toFloat() / maxOf(decoded.width, decoded.height))
        val thumbnail = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true,
            ).also { if (it !== decoded) decoded.recycle() }
        } else decoded
        return ByteArrayOutputStream().use { output ->
            thumbnail.compress(Bitmap.CompressFormat.JPEG, 82, output)
            thumbnail.recycle()
            output.toByteArray().takeIf { it.size <= MAX_ARTWORK_BYTES }
        }
    }

    private companion object {
        const val ARTWORK_SIZE = 320
        const val MAX_ARTWORK_BYTES = 512 * 1024
    }
}

data class ImportResult(val imported: Int, val errors: List<String>)
private data class ImportedMetadata(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artwork: ByteArray?,
)
