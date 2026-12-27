package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.glyph.GlyphDeviceRenderer
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.glyph.GlyphPhoneProfile
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun MatrixPreview(frame: GlyphFrame, modifier: Modifier = Modifier, intensity: Float = 1f,
                  profile: GlyphPhoneProfile = frame.nativeProfile ?: GlyphPhoneProfile.DEFAULT) {
    Canvas(
        modifier.fillMaxWidth().height(230.dp)
            .background(NothingSurface, RoundedCornerShape(24.dp))
            .padding(22.dp)
            .semantics { contentDescription = trNow("Glyph preview") + " - " + profile.title },
    ) {
        drawGlyphProfile(frame, profile, intensity)
    }
}

/** The studio, preset editor and player all use the physical profile's preview. */
internal fun DrawScope.drawGlyphProfile(frame: GlyphFrame, profile: GlyphPhoneProfile,
                                         intensity: Float = 1f, tint: Color = Color.White) {
    if (profile.isMatrix) {
        val rendered = GlyphDeviceRenderer.matrix(frame, profile)
        val cell = minOf(size.width / rendered.width, size.height / rendered.height)
        val radius = cell * .26f
        val left = (size.width - rendered.width * cell) / 2f
        val top = (size.height - rendered.height * cell) / 2f
        rendered.brightness.forEachIndexed { index, brightness ->
            val x = index % rendered.width
            val y = index / rendered.width
            val level = (brightness * intensity).coerceIn(0f, 1f)
            drawCircle(tint.copy(alpha = .16f + level * .84f), radius * (.75f + level * .25f),
                Offset(left + (x + .5f) * cell, top + (y + .5f) * cell))
        }
    } else {
        val extent = minOf(size.width, size.height)
        val left = (size.width - extent) / 2
        val top = (size.height - extent) / 2
        val levels = GlyphDeviceRenderer.zoneLevels(frame, profile)
        val radius = extent * if (profile.zoneCount > 20) .022f else .031f
        GlyphDeviceRenderer.zones(profile).forEachIndexed { index, zone ->
            val level = (levels[index] * intensity).coerceIn(0f, 1f)
            val color = tint.copy(alpha = .14f + level * .86f)
            val center = Offset(left + zone.x * extent, top + zone.y * extent)
            if (profile.isBar) {
                val width = extent * .38f
                val height = extent * if (profile.zoneCount == 6) .085f else .12f
                drawRoundRect(color, center - Offset(width / 2, height / 2), Size(width, height), CornerRadius(height / 3))
            } else {
                drawCircle(color, if (profile.zoneCount == 1) extent * .065f else radius, center)
            }
        }
    }
}
