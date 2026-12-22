package dev.noloquideus.nothingplayer.ui.recognition

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.recognition.RecognitionButtonStyle
import dev.noloquideus.nothingplayer.recognition.RecognitionVisualSignal
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val TAU = 2f * PI.toFloat()

/** The same renderer is used by the real button, selected live preview and style thumbnails. */
@Composable
internal fun RecognitionButton(
    style: RecognitionButtonStyle,
    stage: RecognitionStage,
    modifier: Modifier = Modifier,
    levels: List<Float> = emptyList(),
    progress: Float = 0f,
    demo: Boolean = false,
    animate: Boolean = true,
    showLabels: Boolean = true,
    previewPhase: (() -> Float)? = null,
    onClick: (() -> Unit)? = null,
) {
    val motion = LocalMotionSettings.current
    val active = stage != RecognitionStage.IDLE
    val hasLabel = showLabels && !active
    val wave = MotionEffect.RECOGNITION_WAVE
    val waveDuration = motion.duration(wave, if (style == RecognitionButtonStyle.RADAR) 2300 else 3000)
    val canAnimate = animate && active && motion.enabled(wave) && waveDuration > 0
    val phase = if (canAnimate) rememberInfiniteTransition(label = "recognition-style").animateFloat(
        initialValue = 0f, targetValue = TAU,
        animationSpec = infiniteRepeatable(motion.tween(wave, if (style == RecognitionButtonStyle.RADAR) 2300 else 3000, defaultEasing = LinearEasing)),
        label = "recognition-phase",
    ) else null
    val scale by animateFloatAsState(if (active && animate) 1.035f else 1f, motion.tween(MotionEffect.RECOGNITION_BUTTON), label = "recognition-scale")
    val capture by animateFloatAsState(RecognitionVisualSignal.clean(progress), motion.tween(MotionEffect.RECOGNITION_PROGRESS), label = "recognition-progress")
    val colors = MaterialTheme.colorScheme
    val heading = tr(when (stage) {
        RecognitionStage.IDLE -> "IDENTIFY"
        RecognitionStage.LISTENING -> "LISTENING"
        RecognitionStage.MATCHING -> "MATCHING"
    })
    val instruction = tr(when (stage) {
        RecognitionStage.IDLE -> "TAP TO START"
        RecognitionStage.LISTENING -> "Listening to music"
        RecognitionStage.MATCHING -> "Checking providers"
    })
    val click = if (onClick != null) Modifier
        .semantics { contentDescription = heading; stateDescription = instruction }
        .clickable(enabled = !active, role = Role.Button, onClick = onClick) else Modifier
    val shape = if (style == RecognitionButtonStyle.SIGNAL) RoundedCornerShape(percent = 11) else CircleShape
    BoxWithConstraints(
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape).then(click),
        contentAlignment = Alignment.Center,
    ) {
        val textSize = (maxWidth.value * .059f).coerceIn(10f, 19f).sp
        val subSize = (maxWidth.value * .037f).coerceIn(8f, 12f).sp
        val labelOffset = maxHeight * .205f
        Canvas(Modifier.fillMaxSize()) {
            val t = previewPhase?.invoke() ?: phase?.value ?: if (demo) 1.2f else 0f
            val signal = if (demo && stage == RecognitionStage.LISTENING) RecognitionVisualSignal.demo(t) else levels
            val p = if (demo && stage == RecognitionStage.LISTENING) RecognitionVisualSignal.demoProgress(t) else capture
            val c = center
            val radius = size.minDimension * .5f
            val energy = if (stage == RecognitionStage.LISTENING) RecognitionVisualSignal.energy(signal) else 0f
            val palette = ButtonPalette(colors.background, colors.surface, colors.surfaceVariant, colors.onSurface, colors.outline, colors.primary)
            when (style) {
                RecognitionButtonStyle.MATRIX -> matrix(c, radius, stage, signal, t, energy, palette, centered = !hasLabel)
                RecognitionButtonStyle.RADAR -> radar(c, radius, stage, signal, t, energy, palette, centered = !hasLabel)
                RecognitionButtonStyle.ORBIT -> orbit(c, radius, stage, signal, t, energy, palette, centered = !hasLabel)
                RecognitionButtonStyle.PULSE -> pulse(c, radius, stage, signal, t, energy, palette, centered = !hasLabel)
                RecognitionButtonStyle.SIGNAL -> signalPad(c, radius, stage, signal, t, palette, centered = !hasLabel)
                RecognitionButtonStyle.PRISM -> prism(c, radius, stage, signal, t, energy, palette, centered = !hasLabel)
            }
            if (active) {
                val angle = if (stage == RecognitionStage.LISTENING) -90f else t / TAU * 360f - 90f
                val sweep = if (stage == RecognitionStage.LISTENING) p * 360f else 64f
                if (style == RecognitionButtonStyle.SIGNAL) {
                    val width = radius * 1.54f
                    val y = c.y + radius * .75f
                    drawLine(palette.outline, Offset(c.x - width / 2f, y), Offset(c.x + width / 2f, y), radius * .022f, StrokeCap.Round)
                    if (stage == RecognitionStage.LISTENING && p > 0f) drawLine(palette.accent, Offset(c.x - width / 2f, y), Offset(c.x - width / 2f + width * p, y), radius * .028f, StrokeCap.Round)
                    if (stage == RecognitionStage.MATCHING) {
                        val x = c.x - width / 2f + (width * .80f) * ((sin(t) + 1f) * .5f)
                        drawLine(palette.accent, Offset(x, y), Offset(x + width * .20f, y), radius * .028f, StrokeCap.Round)
                    }
                } else {
                    arc(palette.outline.copy(alpha = .55f), c, radius * .985f, 0f, 360f, radius * .013f)
                    if (sweep > 0f) arc(palette.accent, c, radius * .985f, angle, sweep, radius * .025f)
                }
            }
        }
        val labelPlate = if (style in listOf(RecognitionButtonStyle.RADAR, RecognitionButtonStyle.ORBIT, RecognitionButtonStyle.PULSE, RecognitionButtonStyle.PRISM)) Modifier.clip(RoundedCornerShape(14.dp)).background(colors.surface.copy(alpha = .94f)).padding(horizontal = 6.dp, vertical = 4.dp) else Modifier
        if (hasLabel) Column(
            Modifier.fillMaxWidth(.68f).offset(y = labelOffset).then(labelPlate),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(heading, color = colors.onSurface, fontSize = textSize, letterSpacing = (textSize.value * .11f).sp, textAlign = TextAlign.Center, maxLines = 1)
            Text(instruction, color = colors.onSurfaceVariant, fontSize = subSize, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

private data class ButtonPalette(val background: Color, val surface: Color, val elevated: Color, val text: Color, val outline: Color, val accent: Color)

private fun DrawScope.arc(color: Color, center: Offset, radius: Float, start: Float, sweep: Float, width: Float) {
    drawArc(color, start, sweep, false, center - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(width, cap = StrokeCap.Round))
}

private fun point(c: Offset, radius: Float, theta: Float): Offset =
    c + Offset(cos(theta) * radius, sin(theta) * radius)

private fun DrawScope.base(c: Offset, r: Float, p: ButtonPalette, core: Float = .76f) {
    drawCircle(p.background, r * .98f, c)
    drawCircle(p.surface, r * core, c)
}

private fun DrawScope.wave(c: Offset, r: Float, stage: RecognitionStage, levels: List<Float>, p: ButtonPalette, dots: Boolean) {
    val listening = stage == RecognitionStage.LISTENING
    val count = if (dots) 17 else 15
    val spacing = r * .056f
    for (i in 0 until count) {
        val x = c.x + (i - (count - 1) / 2f) * spacing
        val envelope = (1f - abs(i - (count - 1) / 2f) / (count / 2f)).coerceAtLeast(.12f)
        val amplitude = if (listening) RecognitionVisualSignal.sample(levels, i, count) else .26f + .30f * abs(sin(i * .83f))
        val h = r * (.033f + amplitude * .38f * envelope)
        val color = if (i % 5 == 0) p.accent else p.text
        if (dots) {
            val rows = (h / (r * .043f)).toInt()
            for (row in -rows..rows) {
                drawCircle(lerp(color, p.background, abs(row) / (rows + 1f) * .30f), r * .0185f, Offset(x, c.y + row * r * .043f))
            }
        } else drawLine(color, Offset(x, c.y - h), Offset(x, c.y + h), r * .035f, StrokeCap.Round)
    }
}

private fun DrawScope.matrix(c: Offset, r: Float, stage: RecognitionStage, levels: List<Float>, t: Float, energy: Float, p: ButtonPalette, centered: Boolean) {
    base(c, r, p)
    val active = stage != RecognitionStage.IDLE
    listOf(.81f to 48, .88f to 60, .95f to 72).forEachIndexed { index, (ring, count) ->
        repeat(count) { i ->
            val theta = TAU * i / count
            val highlight = if (active) (.5f + .5f * cos(theta * 3f - t * 2f)) else 0f
            val offset = if (active) energy * .025f * sin(theta * 2f + t) else 0f
            val tint = if (highlight > .85f) p.accent else p.text
            drawCircle(tint.copy(alpha = (.22f - index * .04f + highlight * .70f).coerceIn(.08f, .9f)), r * (.012f + highlight * .005f), point(c, r * (ring + offset), theta))
        }
    }
    repeat(4) { i ->
        val angle = i * TAU / 4f
        drawLine(p.text.copy(alpha = .55f), point(c, r * .77f, angle), point(c, r * .86f, angle), r * .009f, StrokeCap.Round)
    }
    wave(if (centered) c else c - Offset(0f, r * .18f), r, stage, levels, p, dots = true)
}

private fun DrawScope.radar(c: Offset, r: Float, stage: RecognitionStage, levels: List<Float>, t: Float, energy: Float, p: ButtonPalette, centered: Boolean) {
    base(c, r, p, .93f)
    val active = stage != RecognitionStage.IDLE
    val hub = if (centered) c else c - Offset(0f, r * .19f)
    val radarR = r * (if (centered) .78f else .63f)
    repeat(4) { i -> drawCircle(p.outline.copy(alpha = .58f), radarR * (i + 1) / 4f, hub, style = Stroke(r * .008f)) }
    repeat(8) { i -> drawLine(p.outline.copy(alpha = .35f), hub, point(hub, radarR, i * TAU / 8f), r * .007f) }
    val angle = if (active) t / TAU * 360f else -37f
    for (i in 0..15) {
        drawArc(p.accent.copy(alpha = (.005f + i * .018f)), angle - 64f + i * 4f, 4.4f, true, hub - Offset(radarR, radarR), Size(radarR * 2, radarR * 2))
    }
    drawLine(p.accent, hub, point(hub, radarR, angle * PI.toFloat() / 180f), r * .015f, StrokeCap.Round)
    repeat(3) { i ->
        val theta = .75f + i * 2.15f
        val distance = radarR * (.27f + i * .23f)
        val hit = point(hub, distance, theta)
        val intensity = if (active) .25f + .75f * abs(cos(theta - t)) else .38f
        drawCircle(p.accent.copy(alpha = intensity * .23f), r * (.085f + energy * .035f), hit)
        drawCircle(p.accent.copy(alpha = intensity), r * (.027f + energy * .02f), hit)
    }
    drawCircle(p.text, r * .022f, hub)
}

private fun DrawScope.orbit(c: Offset, r: Float, stage: RecognitionStage, levels: List<Float>, t: Float, energy: Float, p: ButtonPalette, centered: Boolean) {
    base(c, r, p, .91f)
    val active = stage != RecognitionStage.IDLE
    val hub = if (centered) c else c - Offset(0f, r * .16f)
    drawCircle(p.elevated, r * .39f, hub)
    repeat(3) { i ->
        val rotation = i * 60f + 15f
        rotate(rotation, pivot = hub) {
            val rx = r * (.69f + energy * .03f)
            val ry = r * (.33f + energy * .02f)
            drawOval(p.outline.copy(alpha = .63f), hub - Offset(rx, ry), Size(rx * 2f, ry * 2f), style = Stroke(r * .011f))
            val theta = i * TAU / 3f + if (active) t * (if (i == 1) -1 else 1) else .52f
            val satellite = hub + Offset(cos(theta) * rx, sin(theta) * ry)
            drawCircle(p.accent.copy(alpha = .18f), r * (.071f + energy * .018f), satellite)
            drawCircle(p.accent, r * .035f, satellite)
        }
    }
    wave(hub, r * .60f, stage, levels, p, dots = false)
}

private fun DrawScope.pulse(c: Offset, r: Float, stage: RecognitionStage, levels: List<Float>, t: Float, energy: Float, p: ButtonPalette, centered: Boolean) {
    base(c, r, p, .92f)
    val active = stage != RecognitionStage.IDLE
    val hub = if (centered) c else c - Offset(0f, r * .14f)
    repeat(4) { i ->
        val phase = if (active) (t / TAU + i / 4f) % 1f else i / 4f
        val radius = r * (.31f + phase * .43f + energy * .025f)
        drawCircle(p.accent.copy(alpha = .10f + (1f - phase) * .42f), radius, hub, style = Stroke(r * (.016f + (1f - phase) * .015f)))
    }
    val core = r * (.34f + energy * .10f)
    drawCircle(Brush.radialGradient(listOf(p.accent.copy(alpha = .78f), lerp(p.accent, p.surface, .57f), p.surface), center = hub, radius = core * 1.2f), core, hub)
    drawCircle(p.accent.copy(alpha = .75f), core, hub, style = Stroke(r * .012f))
    wave(hub, r * .64f, stage, levels, p, dots = true)
}

private fun DrawScope.signalPad(c: Offset, r: Float, stage: RecognitionStage, levels: List<Float>, t: Float, p: ButtonPalette, centered: Boolean) {
    val top = c - Offset(r * .96f, r * .96f)
    val s = Size(r * 1.92f, r * 1.92f)
    val corner = CornerRadius(r * .22f)
    drawRoundRect(p.surface, top, s, corner)
    drawRoundRect(p.outline, top, s, corner, style = Stroke(r * .012f))
    val hub = if (centered) c else c - Offset(0f, r * .20f)
    val width = r * 1.48f
    val height = r * .73f
    val frameTop = hub - Offset(width / 2f, height / 2f)
    drawRoundRect(p.background, frameTop, Size(width, height), CornerRadius(r * .11f))
    repeat(5) { i -> drawLine(p.outline.copy(alpha = .22f), frameTop + Offset(0f, height * i / 4f), frameTop + Offset(width, height * i / 4f), r * .006f) }
    val count = 15
    repeat(count) { i ->
        val v = if (stage == RecognitionStage.LISTENING) RecognitionVisualSignal.sample(levels, i, count) else .25f + .52f * abs(sin(i * .72f))
        val h = height * (.08f + v * .75f)
        val x = frameTop.x + width * (i + .5f) / count
        drawLine(if (i % 4 == 0) p.accent else p.text.copy(alpha = .78f), Offset(x, frameTop.y + height * .92f), Offset(x, frameTop.y + height * .92f - h), r * .054f, StrokeCap.Round)
    }
    val scan = if (stage != RecognitionStage.IDLE) (sin(t) + 1f) * .5f else .62f
    val scanX = frameTop.x + width * scan
    drawLine(p.accent.copy(alpha = .76f), Offset(scanX, frameTop.y), Offset(scanX, frameTop.y + height), r * .011f)
    repeat(3) { i -> drawCircle(if (i == 0) p.accent else p.outline, r * .025f, top + Offset(r * (.22f + i * .09f), r * .18f)) }
}

private fun polygon(c: Offset, r: Float, sides: Int, rotation: Float): Path = Path().apply {
    repeat(sides) { i ->
        val p = point(c, r, rotation + TAU * i / sides)
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

private fun DrawScope.prism(c: Offset, r: Float, stage: RecognitionStage, levels: List<Float>, t: Float, energy: Float, p: ButtonPalette, centered: Boolean) {
    val start = -PI.toFloat() / 2f
    drawPath(polygon(c, r * .93f, 6, start), p.surface)
    drawPath(polygon(c, r * .93f, 6, start), p.outline, style = Stroke(r * .017f))
    val hub = if (centered) c else c - Offset(0f, r * .14f)
    val active = stage != RecognitionStage.IDLE
    repeat(3) { layer ->
        val radius = r * (.28f + layer * .15f + energy * .028f)
        val rotation = start + (if (active) t * .17f * (if (layer % 2 == 0) 1f else -1f) else 0f)
        drawPath(polygon(hub, radius, 6, rotation), if (layer == 0) p.accent.copy(alpha = .32f) else p.outline.copy(alpha = .60f), style = Stroke(r * .015f))
        repeat(6) { i ->
            val theta = rotation + TAU * i / 6f
            val bright = !active && i == layer || active && cos(theta * 2f - t) > .3f
            if (bright) drawCircle(p.accent, r * (.018f + energy * .009f), point(hub, radius, theta))
        }
    }
    wave(hub, r * .63f, stage, levels, p, dots = false)
}
