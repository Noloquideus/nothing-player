package dev.noloquideus.nothingplayer.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ArtworkImage(
    bytes: ByteArray?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp? = null,
) {
    val density = LocalDensity.current.density
    val targetPx = (size?.value?.times(density)?.toInt() ?: 512).coerceAtLeast(128)
    val decoded = key(bytes, targetPx) {
        val bitmap by produceState<Bitmap?>(initialValue = null) {
            value = bytes?.let { raw ->
                withContext(Dispatchers.Default) { decodeArtwork(raw, targetPx) }
            }
        }
        bitmap
    }
    val target = (if (size != null) modifier.size(size) else modifier).clip(RoundedCornerShape(10.dp))
    val motion = LocalMotionSettings.current
    if (motion.enabled(MotionEffect.ARTWORK)) {
        Crossfade(decoded, modifier = target, animationSpec = motion.tween(MotionEffect.ARTWORK, 180), label = "artwork") {
            ArtworkFrame(it, contentDescription, Modifier.fillMaxSize())
        }
    } else {
        ArtworkFrame(decoded, contentDescription, target)
    }
}

@Composable
private fun ArtworkFrame(bitmap: Bitmap?, description: String?, modifier: Modifier = Modifier) {
    if (bitmap == null) {
        Image(painterResource(R.drawable.artwork_placeholder), description, modifier, contentScale = ContentScale.Crop)
    } else {
        val image = remember(bitmap) { bitmap.asImageBitmap() }
        Image(image, description, modifier, contentScale = ContentScale.Crop)
    }
}

private fun decodeArtwork(raw: ByteArray, targetPx: Int): Bitmap? {
    val key = "${raw.contentHashCode()}:$targetPx"
    artworkCache.get(key)?.let { bitmap -> if (!bitmap.isRecycled) return bitmap }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val largest = maxOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (largest / sample > targetPx * 2) sample *= 2
    return BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample })?.also { bitmap ->
        artworkCache.put(key, bitmap)
    }
}

private val artworkCache = object : LruCache<String, Bitmap>(4 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
}
