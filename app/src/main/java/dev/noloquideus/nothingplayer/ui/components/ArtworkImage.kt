package dev.noloquideus.nothingplayer.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ArtworkImage(
    bytes: ByteArray?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp? = null,
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = bytes) {
        value = bytes?.let { raw ->
            withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(raw, 0, raw.size) }
        }
    }
    val target = if (size != null) modifier.size(size) else modifier
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = target.clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Box(
            target.background(NothingSurfaceHigh, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) { }
    }
}
