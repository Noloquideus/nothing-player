package dev.noloquideus.nothingplayer.ui.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

data class ArtworkTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val quarterTurns: Int = 0,
    val viewportSizePx: Int = 1,
)

object ArtworkProcessor {
    // In-memory cache of rendered artwork so repeated edits/imports of the same image
    // do not re-decode and re-encode the bitmap on every access.
    private val renderCache = LruCache<String, ByteArray>(20)

    suspend fun loadPreview(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val largest = maxOf(info.size.width, info.size.height)
            if (largest > MAX_SOURCE_SIZE) {
                decoder.setTargetSampleSize((largest / MAX_SOURCE_SIZE).coerceAtLeast(1))
            }
        }
    }

    suspend fun renderSquare(
        context: Context,
        uri: Uri,
        transform: ArtworkTransform,
    ): ByteArray = withContext(Dispatchers.Default) {
        val key = "$uri|${transform.quarterTurns}|${transform.scale}|${transform.offsetX}|${transform.offsetY}|${transform.viewportSizePx}"
        renderCache.get(key)?.let { return@withContext it }
        val source = loadPreview(context, uri)
        try {
            val output = Bitmap.createBitmap(OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            canvas.drawColor(android.graphics.Color.BLACK)
            val rotatedWidth = if (transform.quarterTurns % 2 == 0) source.width else source.height
            val rotatedHeight = if (transform.quarterTurns % 2 == 0) source.height else source.width
            val viewport = transform.viewportSizePx.coerceAtLeast(1).toFloat()
            val baseScale = maxOf(viewport / rotatedWidth, viewport / rotatedHeight)
            val outputScale = OUTPUT_SIZE / viewport
            val matrix = Matrix().apply {
                postTranslate(-source.width / 2f, -source.height / 2f)
                postRotate((transform.quarterTurns % 4) * 90f)
                postScale(baseScale * transform.scale * outputScale, baseScale * transform.scale * outputScale)
                postTranslate(
                    OUTPUT_SIZE / 2f + transform.offsetX * outputScale,
                    OUTPUT_SIZE / 2f + transform.offsetY * outputScale,
                )
            }
            canvas.drawBitmap(source, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            val bytes = encodeBounded(output)
            renderCache.put(key, bytes)
            bytes
        } finally {
            source.recycle()
        }
    }

    private fun encodeBounded(bitmap: Bitmap): ByteArray {
        var quality = 90
        var bytes: ByteArray
        do {
            bytes = ByteArrayOutputStream().use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
                output.toByteArray()
            }
            quality -= 8
        } while (bytes.size > MAX_ARTWORK_BYTES && quality >= 50)
        bitmap.recycle()
        require(bytes.size <= MAX_ARTWORK_BYTES) { trNow("Edited artwork is too complex") }
        return bytes
    }

    private const val MAX_SOURCE_SIZE = 2048
    private const val OUTPUT_SIZE = 640
    private const val MAX_ARTWORK_BYTES = 512 * 1024
}
