package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun MatrixPreview(frame: GlyphFrame, modifier: Modifier = Modifier, intensity: Float = 1f) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(230.dp)
            .background(NothingSurface, RoundedCornerShape(24.dp))
            .padding(22.dp)
            .semantics { contentDescription = trNow("Live 13 by 13 Glyph Matrix preview") },
    ) {
        val cell = minOf(size.width / frame.width, size.height / frame.height)
        val radius = cell * 0.26f
        val left = (size.width - frame.width * cell) / 2f
        val top = (size.height - frame.height * cell) / 2f
        frame.brightness.forEachIndexed { index, brightness ->
            val x = index % frame.width
            val y = index / frame.width
            drawCircle(
                color = Color.White.copy(alpha = 0.16f + (brightness * intensity).coerceIn(0f, 1f) * 0.84f),
                radius = radius * (0.75f + (brightness * intensity).coerceIn(0f, 1f) * 0.25f),
                center = Offset(left + (x + 0.5f) * cell, top + (y + 0.5f) * cell),
            )
        }
    }
}
