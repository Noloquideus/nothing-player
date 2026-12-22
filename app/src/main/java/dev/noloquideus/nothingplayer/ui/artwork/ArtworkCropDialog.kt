package dev.noloquideus.nothingplayer.ui.artwork

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun ArtworkCropDialog(uri: Uri, onDismiss: () -> Unit, onApplied: (ByteArray) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var error by remember(uri) { mutableStateOf<String?>(null) }
    var scale by remember(uri) { mutableFloatStateOf(1f) }
    var offset by remember(uri) { mutableStateOf(Offset.Zero) }
    var quarterTurns by remember(uri) { mutableIntStateOf(0) }
    var viewport by remember { mutableIntStateOf(1) }
    var applying by remember { mutableStateOf(false) }

    LaunchedEffect(uri) {
        runCatching { ArtworkProcessor.loadPreview(context, uri) }
            .onSuccess { bitmap = it }
            .onFailure { error = trNow("Unable to open this image") }
    }

    fun clamp(candidate: Offset, candidateScale: Float): Offset {
        val image = bitmap ?: return Offset.Zero
        val rotatedWidth = if (quarterTurns % 2 == 0) image.width else image.height
        val rotatedHeight = if (quarterTurns % 2 == 0) image.height else image.width
        val base = maxOf(viewport.toFloat() / rotatedWidth, viewport.toFloat() / rotatedHeight)
        val maxX = ((rotatedWidth * base * candidateScale - viewport) / 2f).coerceAtLeast(0f)
        val maxY = ((rotatedHeight * base * candidateScale - viewport) / 2f).coerceAtLeast(0f)
        return Offset(candidate.x.coerceIn(-maxX, maxX), candidate.y.coerceIn(-maxY, maxY))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("EDIT ARTWORK")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(1f)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                        .onSizeChanged { viewport = it.width.coerceAtLeast(1) }
                        .pointerInput(bitmap, viewport, quarterTurns) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                scale = nextScale
                                offset = clamp(offset + pan, nextScale)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val image = bitmap
                    if (image == null && error == null) CircularProgressIndicator()
                    if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                    if (image != null) {
                        val imageBitmap = remember(image) { image.asImageBitmap() }
                        Canvas(Modifier.matchParentSize()) {
                            val rotatedWidth = if (quarterTurns % 2 == 0) image.width else image.height
                            val rotatedHeight = if (quarterTurns % 2 == 0) image.height else image.width
                            val baseScale = maxOf(size.width / rotatedWidth, size.height / rotatedHeight)
                            clipRect {
                                withTransform({
                                    translate(size.width / 2f + offset.x, size.height / 2f + offset.y)
                                    rotate(quarterTurns * 90f, pivot = Offset.Zero)
                                    scale(baseScale * scale, baseScale * scale, pivot = Offset.Zero)
                                    translate(-image.width / 2f, -image.height / 2f)
                                }) { drawImage(imageBitmap) }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    IconButton(onClick = {
                        quarterTurns = (quarterTurns + 1) % 4
                        offset = Offset.Zero
                    }) { Icon(Icons.Default.RotateRight, tr("Rotate artwork")) }
                    IconButton(onClick = { scale = 1f; offset = Offset.Zero; quarterTurns = 0 }) {
                        Icon(Icons.Default.Refresh, tr("Reset artwork"))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = bitmap != null && !applying,
                onClick = {
                    applying = true
                    scope.launch {
                        runCatching {
                            ArtworkProcessor.renderSquare(
                                context,
                                uri,
                                ArtworkTransform(scale, offset.x, offset.y, quarterTurns, viewport),
                            )
                        }.onSuccess(onApplied).onFailure { error = it.message ?: trNow("Unable to save artwork") }
                        applying = false
                    }
                },
            ) { Text(if (applying) tr("SAVING…") else tr("APPLY")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("CANCEL")) } },
    )
}
