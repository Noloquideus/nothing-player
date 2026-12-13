package dev.noloquideus.nothingplayer.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

/** Artwork boundary. UI and track persistence never need to know how images are resized. */
interface ArtworkRepository {
    suspend fun find(artist: String, title: String): ByteArray?
    fun normalize(raw: ByteArray?): ByteArray?
}

class DefaultArtworkRepository(
    private val lookup: ArtworkLookup = ArtworkLookup(),
) : ArtworkRepository {
    override suspend fun find(artist: String, title: String): ByteArray? = normalize(lookup.find(artist, title))
    override fun normalize(raw: ByteArray?): ByteArray? = createThumbnail(raw)

    private fun createThumbnail(raw: ByteArray?): ByteArray? {
        if (raw == null || raw.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > ARTWORK_SIZE * 2 || bounds.outHeight / sample > ARTWORK_SIZE * 2) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val scale = minOf(1f, ARTWORK_SIZE.toFloat() / maxOf(decoded.width, decoded.height))
        val thumbnail = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true)
                .also { if (it !== decoded) decoded.recycle() }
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
