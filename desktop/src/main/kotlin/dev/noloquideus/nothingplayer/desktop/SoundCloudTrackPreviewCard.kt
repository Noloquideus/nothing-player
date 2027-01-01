package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.download.SoundCloudPreviewClient
import dev.noloquideus.nothingplayer.download.SoundCloudTrackPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import javax.imageio.ImageIO

@Composable
internal fun SoundCloudTrackPreviewCard(page: String) = key(page) {
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<SoundCloudTrackPreview?>(null) }
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(attempt) {
        if (attempt > 0) {
            loading = true
            failed = false
            try {
                val track = SoundCloudPreviewClient().load(page)
                artwork = withContext(Dispatchers.IO) { track.artwork?.let(::decodePreviewArtwork) }
                preview = track
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                loading = false
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        preview?.let { track ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                artwork?.let { Image(it, null, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop) }
                Column(Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 3)
                    track.author?.let { Text(it, color = Muted, fontSize = 12.sp, maxLines = 2) }
                    Label("SoundCloud")
                }
            }
        }
        if (preview == null) Action(if (loading) "Reading SoundCloud details..." else "LOAD TRACK DETAILS", enabled = !loading) { attempt++ }
        if (failed) Text(t("Track details unavailable. You can still open SoundCloud or choose a file."), color = Muted, fontSize = 12.sp)
    }
}

private fun decodePreviewArtwork(bytes: ByteArray): ImageBitmap? = runCatching {
    // Limit dimensions before asking Skia to decode the image.
    val safe = ImageIO.createImageInputStream(bytes.inputStream()).use { input ->
        val readers = ImageIO.getImageReaders(input)
        if (!readers.hasNext()) return@use false
        val reader = readers.next()
        try {
            reader.input = input
            reader.getWidth(0) in 1..2048 && reader.getHeight(0) in 1..2048
        } finally {
            reader.dispose()
        }
    }
    if (safe) SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap() else null
}.getOrNull()
