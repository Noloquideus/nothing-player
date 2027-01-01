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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.glyph.GlyphDeviceRenderer
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.glyph.GlyphPhoneProfile
import dev.noloquideus.nothingplayer.glyph.GlyphPreviewGeometry
import dev.noloquideus.nothingplayer.glyph.GlyphPreviewPoint
import dev.noloquideus.nothingplayer.glyph.GlyphPreviewRect
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun MatrixPreview(frame: GlyphFrame, modifier: Modifier = Modifier, intensity: Float = 1f,
                  profile: GlyphPhoneProfile = frame.nativeProfile ?: GlyphPhoneProfile.DEFAULT) {
    Canvas(
        modifier.fillMaxWidth().height(if (profile == GlyphPhoneProfile.DEFAULT) 230.dp else 320.dp)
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
    if (profile != GlyphPhoneProfile.DEFAULT) {
        drawGlyphPhoneSchematic(frame, profile, intensity, tint)
        return
    }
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
    }
}

/** Rear-panel illustration, not a software simulation of unsupported LEDs. */
internal fun DrawScope.drawGlyphPhoneSchematic(frame: GlyphFrame, profile: GlyphPhoneProfile,
                                                intensity: Float = 1f, tint: Color = Color.White) {
    val layout = GlyphPreviewGeometry.forProfile(profile)
    val scale = minOf(size.width, size.height / GlyphPreviewGeometry.BODY_HEIGHT) * .96f
    val origin = Offset((size.width - scale) / 2f, (size.height - scale * GlyphPreviewGeometry.BODY_HEIGHT) / 2f)
    fun at(x: Float, y: Float) = origin + Offset(x * scale, y * scale)
    fun rect(r: GlyphPreviewRect, color: Color, outline: Boolean = false) {
        drawRoundRect(color, at(r.x, r.y), Size(r.width * scale, r.height * scale),
            CornerRadius(r.radius * scale), style = if (outline) Stroke(maxOf(1f, scale * .009f)) else androidx.compose.ui.graphics.drawscope.Fill)
    }
    val body = GlyphPreviewRect(0f,0f,1f,GlyphPreviewGeometry.BODY_HEIGHT,.105f)
    rect(body, Color(0xFF17191D)); rect(body, Color(0xFF797B80), true)
    rect(GlyphPreviewRect(.035f,.035f,.93f,2.03f,.085f), Color(0xFF2B2F35))
    layout.panels.forEach { panel ->
        rect(panel, Color(0xFF22262C)); rect(panel, Color(0xFF3A3E45), true)
        // Low-contrast industrial details stay behind the active lights.
        repeat(4) { i ->
            val y=panel.y+panel.height*(.25f+i*.12f)
            if(panel.width>.35f) drawLine(Color(0xFF30343B),at(panel.x+.06f,y),at(panel.x+panel.width-.06f,y),maxOf(1f,scale*.005f))
        }
    }
    for (x in listOf(.085f,.915f)) for (y in listOf(.085f,2.015f)) {
        drawCircle(Color(0xFF131519), scale*.018f, at(x,y))
        drawLine(Color(0xFF656971), at(x-.009f,y), at(x+.009f,y), maxOf(1f,scale*.003f))
    }
    rect(layout.camera, Color(0xFF121519)); rect(layout.camera, Color(0xFF666B72),true)
    layout.lenses.forEach { lens ->
        val center = at(lens.x,lens.y)
        drawCircle(Color(0xFF3B414A),lens.radius*scale,center)
        drawCircle(Color(0xFF080B0F),lens.radius*scale*.78f,center)
        drawCircle(Color(0xFF24384E),lens.radius*scale*.40f,center)
        drawCircle(Color(0xFF94B1C9),lens.radius*scale*.14f,center-Offset(scale*.008f,scale*.008f))
    }
    layout.accent?.let { accent ->
        drawRoundRect(Color(0xFF67292D),at(accent.x-.022f,accent.y-.022f),Size(scale*.044f,scale*.044f),CornerRadius(scale*.006f))
    }
    if (profile.isMatrix) {
        layout.matrix?.let { matrix ->
            rect(matrix, Color(0xFF090B0E)); rect(matrix,Color(0xFF595E66),true)
            val rendered=GlyphDeviceRenderer.matrix(frame,profile)
            val extent=minOf(matrix.width,matrix.height)*.72f
            val cell=extent*scale/rendered.width
            val topLeft=at(matrix.x+(matrix.width-extent)/2f,matrix.y+(matrix.height-extent)/2f)
            rendered.brightness.forEachIndexed { index, value ->
                val level=(value*intensity).coerceIn(0f,1f)
                drawCircle(tint.copy(alpha=.12f+.88f*level),cell*.33f,
                    topLeft+Offset((index%rendered.width+.5f)*cell,(index/rendered.width+.5f)*cell))
            }
        }
        return
    }
    val values=GlyphDeviceRenderer.zoneLevels(frame,profile)
    layout.lights.forEachIndexed { i, light ->
        val level=(values.getOrElse(i){0f}*intensity).coerceIn(0f,1f)
        val color=tint.copy(alpha=.13f+level*.87f)
        val width=light.width*scale
        if (light.points.size==1) {
            val center=at(light.points[0].x,light.points[0].y)
            if(profile.isBar) drawRoundRect(color,center-Offset(width*.52f,width*.51f),Size(width*1.04f,width*1.02f),CornerRadius(width*.08f))
            else drawCircle(color,width/2f,center)
        } else {
            val path=Path().apply {
                val first=at(light.points.first().x,light.points.first().y);moveTo(first.x,first.y)
                light.points.drop(1).forEach { val point=at(it.x,it.y);lineTo(point.x,point.y) }
            }
            drawPath(path,color,style=Stroke(width,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
    }
}
