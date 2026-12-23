package dev.noloquideus.nothingplayer.ui.recognition

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
private fun mix(from: Float, to: Float, fraction: Float) = from + (to - from) * fraction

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
    previewPhase: (() -> Float)? = null,
    onClick: (() -> Unit)? = null,
) {
    val motion = LocalMotionSettings.current
    val active = stage != RecognitionStage.IDLE
    // Keep the outgoing animation alive until the stage transition has finished.
    val transition = updateTransition(stage, label = "recognition-stage")
    val buttonMotion = MotionEffect.RECOGNITION_BUTTON
    val wave = MotionEffect.RECOGNITION_WAVE
    val waveDuration = motion.duration(wave, if (style == RecognitionButtonStyle.RADAR) 2300 else 3000)
    val canAnimate = animate && (active || transition.currentState != RecognitionStage.IDLE) && motion.enabled(wave) && waveDuration > 0
    val phase = if (canAnimate) rememberInfiniteTransition(label = "recognition-style").animateFloat(
        initialValue = 0f, targetValue = TAU,
        animationSpec = infiniteRepeatable(motion.tween(wave, if (style == RecognitionButtonStyle.RADAR) 2300 else 3000, defaultEasing = LinearEasing)),
        label = "recognition-phase",
    ) else null
    val activation by transition.animateFloat(
        transitionSpec = { if (animate) motion.tween(buttonMotion) else snap() },
        label = "recognition-activation",
    ) { if (it == RecognitionStage.IDLE) 0f else 1f }
    val listening by transition.animateFloat(
        transitionSpec = { if (animate) motion.tween(buttonMotion) else snap() },
        label = "recognition-listening",
    ) { if (it == RecognitionStage.LISTENING) 1f else 0f }
    val matching by transition.animateFloat(
        transitionSpec = { if (animate) motion.tween(buttonMotion) else snap() },
        label = "recognition-matching",
    ) { if (it == RecognitionStage.MATCHING) 1f else 0f }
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
    Box(
        modifier = modifier.graphicsLayer { val scale = if (animate) 1f + .035f * activation else 1f; scaleX = scale; scaleY = scale }.clip(shape).then(click),
        contentAlignment = Alignment.Center,
    ) {
        // A single canvas interpolates geometry and color. No full-size offscreen
        // crossfade layers are allocated when listening starts or stops.
        Canvas(Modifier.fillMaxSize()) {
            val a = activation.coerceIn(0f, 1f)
            val l = listening.coerceIn(0f, 1f)
            val m = matching.coerceIn(0f, 1f)
            val t = previewPhase?.invoke() ?: phase?.value ?: if (demo) 1.2f else 0f
            val signal = if (demo && l > 0f) RecognitionVisualSignal.demo(t) else levels
            val p = if (demo) RecognitionVisualSignal.demoProgress(t) else capture
            val palette = ButtonPalette(colors.background, colors.surface, colors.surfaceVariant, colors.onSurface, colors.outline, colors.primary)
            drawRecognitionDesign(style, a, l, m, signal, p, t, palette)
        }
    }
}

internal data class ButtonPalette(val background: Color, val surface: Color, val elevated: Color, val text: Color, val outline: Color, val accent: Color)

/** Shared by Compose and the launcher widget artwork; no composition or microphone required. */
internal fun DrawScope.drawRecognitionDesign(
    style: RecognitionButtonStyle,
    a: Float,
    l: Float,
    m: Float,
    signal: List<Float>,
    p: Float,
    t: Float,
    palette: ButtonPalette,
) {
    val c = center
    val radius = size.minDimension * .5f
    val energy = if (l > 0f) RecognitionVisualSignal.energy(signal) * l else 0f
    when (style) {
        RecognitionButtonStyle.MATRIX -> matrix(c, radius, a, l, signal, t, energy, palette)
        RecognitionButtonStyle.RADAR -> radar(c, radius, a, t, energy, palette)
        RecognitionButtonStyle.ORBIT -> orbit(c, radius, a, l, signal, t, energy, palette)
        RecognitionButtonStyle.PULSE -> pulse(c, radius, a, l, signal, t, energy, palette)
        RecognitionButtonStyle.SIGNAL -> signalPad(c, radius, a, l, signal, t, palette)
        RecognitionButtonStyle.PRISM -> prism(c, radius, a, l, signal, t, energy, palette)
    }
    if (a > 0f) {
        if (style == RecognitionButtonStyle.SIGNAL) {
            val width = radius * 1.54f
            val y = c.y + radius * .75f
            drawLine(palette.outline.copy(alpha = a), Offset(c.x - width / 2f, y), Offset(c.x + width / 2f, y), radius * .022f, StrokeCap.Round)
            if (l > 0f && p > 0f) drawLine(palette.accent.copy(alpha = l), Offset(c.x - width / 2f, y), Offset(c.x - width / 2f + width * p, y), radius * .028f, StrokeCap.Round)
            if (m > 0f) {
                val x = c.x - width / 2f + (width * .80f) * ((sin(t) + 1f) * .5f)
                drawLine(palette.accent.copy(alpha = m), Offset(x, y), Offset(x + width * .20f, y), radius * .028f, StrokeCap.Round)
            }
        } else {
            arc(palette.outline.copy(alpha = .55f * a), c, radius * .985f, 0f, 360f, radius * .013f)
            if (l > 0f && p > 0f) arc(palette.accent.copy(alpha = l), c, radius * .985f, -90f, p * 360f, radius * .025f)
            if (m > 0f) arc(palette.accent.copy(alpha = m), c, radius * .985f, t / TAU * 360f - 90f, 64f, radius * .025f)
        }
    }
}

private fun DrawScope.arc(color: Color, center: Offset, radius: Float, start: Float, sweep: Float, width: Float) {
    drawArc(color, start, sweep, false, center - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(width, cap = StrokeCap.Round))
}

private fun point(c: Offset, radius: Float, theta: Float): Offset =
    c + Offset(cos(theta) * radius, sin(theta) * radius)

private fun DrawScope.base(c: Offset, r: Float, p: ButtonPalette, core: Float = .76f) {
    drawCircle(p.background, r * .98f, c)
    drawCircle(p.surface, r * core, c)
}

private fun DrawScope.wave(c: Offset, r: Float, listening: Float, levels: List<Float>, p: ButtonPalette, dots: Boolean) {
    val count = if (dots) 17 else 15
    val spacing = r * .056f
    for (i in 0 until count) {
        val x = c.x + (i - (count - 1) / 2f) * spacing
        val envelope = (1f - abs(i - (count - 1) / 2f) / (count / 2f)).coerceAtLeast(.12f)
        val amplitude = mix(.26f + .30f * abs(sin(i * .83f)), RecognitionVisualSignal.sample(levels, i, count), listening)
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

private fun DrawScope.matrix(c: Offset, r: Float, activation: Float, listening: Float, levels: List<Float>, t: Float, energy: Float, p: ButtonPalette) {
    base(c, r, p)
    listOf(.81f to 48, .88f to 60, .95f to 72).forEachIndexed { index, (ring, count) ->
        repeat(count) { i ->
            val theta = TAU * i / count
            val highlight = activation * (.5f + .5f * cos(theta * 3f - t * 2f))
            val offset = energy * .025f * sin(theta * 2f + t)
            val tint = lerp(p.text, p.accent, ((highlight - .75f) / .20f).coerceIn(0f, 1f))
            drawCircle(tint.copy(alpha = (.22f - index * .04f + highlight * .70f).coerceIn(.08f, .9f)), r * (.012f + highlight * .005f), point(c, r * (ring + offset), theta))
        }
    }
    repeat(4) { i ->
        val angle = i * TAU / 4f
        drawLine(p.text.copy(alpha = .55f), point(c, r * .77f, angle), point(c, r * .86f, angle), r * .009f, StrokeCap.Round)
    }
    wave(c, r, listening, levels, p, dots = true)
}

private fun DrawScope.radar(c: Offset, r: Float, activation: Float, t: Float, energy: Float, p: ButtonPalette) {
    base(c, r, p, .93f)
    val hub = c
    val radarR = r * .78f
    repeat(4) { i -> drawCircle(p.outline.copy(alpha = .58f), radarR * (i + 1) / 4f, hub, style = Stroke(r * .008f)) }
    repeat(8) { i -> drawLine(p.outline.copy(alpha = .35f), hub, point(hub, radarR, i * TAU / 8f), r * .007f) }
    fun sweep(angle: Float, alpha: Float) {
        if (alpha <= 0f) return
        for (i in 0..15) {
            drawArc(p.accent.copy(alpha = (.005f + i * .018f) * alpha), angle - 64f + i * 4f, 4.4f, true, hub - Offset(radarR, radarR), Size(radarR * 2, radarR * 2))
        }
        drawLine(p.accent.copy(alpha = alpha), hub, point(hub, radarR, angle * PI.toFloat() / 180f), r * .015f, StrokeCap.Round)
    }
    sweep(-37f, 1f - activation)
    sweep(-37f + t / TAU * 360f, activation)
    repeat(3) { i ->
        val theta = .75f + i * 2.15f
        val distance = radarR * (.27f + i * .23f)
        val hit = point(hub, distance, theta)
        val intensity = mix(.38f, .25f + .75f * abs(cos(theta - t)), activation)
        drawCircle(p.accent.copy(alpha = intensity * .23f), r * (.085f + energy * .035f), hit)
        drawCircle(p.accent.copy(alpha = intensity), r * (.027f + energy * .02f), hit)
    }
    drawCircle(p.text, r * .022f, hub)
}

private fun DrawScope.orbit(c: Offset, r: Float, activation: Float, listening: Float, levels: List<Float>, t: Float, energy: Float, p: ButtonPalette) {
    base(c, r, p, .91f)
    val hub = c
    drawCircle(p.elevated, r * .39f, hub)
    repeat(3) { i ->
        val rotation = i * 60f + 15f
        rotate(rotation, pivot = hub) {
            val rx = r * (.69f + energy * .03f)
            val ry = r * (.33f + energy * .02f)
            drawOval(p.outline.copy(alpha = .63f), hub - Offset(rx, ry), Size(rx * 2f, ry * 2f), style = Stroke(r * .011f))
            val rest = i * TAU / 3f + .52f
            fun satellite(theta: Float, alpha: Float) {
                if (alpha <= 0f) return
                val point = hub + Offset(cos(theta) * rx, sin(theta) * ry)
                drawCircle(p.accent.copy(alpha = .18f * alpha), r * (.071f + energy * .018f), point)
                drawCircle(p.accent.copy(alpha = alpha), r * .035f, point)
            }
            satellite(rest, 1f - activation)
            satellite(rest + t * (if (i == 1) -1 else 1), activation)
        }
    }
    wave(hub, r * .60f, listening, levels, p, dots = false)
}

private fun DrawScope.pulse(c: Offset, r: Float, activation: Float, listening: Float, levels: List<Float>, t: Float, energy: Float, p: ButtonPalette) {
    base(c, r, p, .92f)
    val hub = c
    repeat(4) { i ->
        fun ring(phase: Float, alpha: Float) {
            if (alpha <= 0f) return
            val radius = r * (.31f + phase * .43f + energy * .025f)
            drawCircle(p.accent.copy(alpha = (.10f + (1f - phase) * .42f) * alpha), radius, hub, style = Stroke(r * (.016f + (1f - phase) * .015f)))
        }
        ring(i / 4f, 1f - activation)
        ring((t / TAU + i / 4f) % 1f, activation)
    }
    val core = r * (.34f + energy * .10f)
    drawCircle(Brush.radialGradient(listOf(p.accent.copy(alpha = .78f), lerp(p.accent, p.surface, .57f), p.surface), center = hub, radius = core * 1.2f), core, hub)
    drawCircle(p.accent.copy(alpha = .75f), core, hub, style = Stroke(r * .012f))
    wave(hub, r * .64f, listening, levels, p, dots = true)
}

private fun DrawScope.signalPad(c: Offset, r: Float, activation: Float, listening: Float, levels: List<Float>, t: Float, p: ButtonPalette) {
    val top = c - Offset(r * .96f, r * .96f)
    val s = Size(r * 1.92f, r * 1.92f)
    val corner = CornerRadius(r * .22f)
    drawRoundRect(p.surface, top, s, corner)
    drawRoundRect(p.outline, top, s, corner, style = Stroke(r * .012f))
    val hub = c
    val width = r * 1.48f
    val height = r * .73f
    val frameTop = hub - Offset(width / 2f, height / 2f)
    drawRoundRect(p.background, frameTop, Size(width, height), CornerRadius(r * .11f))
    repeat(5) { i -> drawLine(p.outline.copy(alpha = .22f), frameTop + Offset(0f, height * i / 4f), frameTop + Offset(width, height * i / 4f), r * .006f) }
    val count = 15
    repeat(count) { i ->
        val v = mix(.25f + .52f * abs(sin(i * .72f)), RecognitionVisualSignal.sample(levels, i, count), listening)
        val h = height * (.08f + v * .75f)
        val x = frameTop.x + width * (i + .5f) / count
        drawLine(if (i % 4 == 0) p.accent else p.text.copy(alpha = .78f), Offset(x, frameTop.y + height * .92f), Offset(x, frameTop.y + height * .92f - h), r * .054f, StrokeCap.Round)
    }
    val scan = mix(.62f, (sin(t) + 1f) * .5f, activation)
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

private fun DrawScope.prism(c: Offset, r: Float, activation: Float, listening: Float, levels: List<Float>, t: Float, energy: Float, p: ButtonPalette) {
    val start = -PI.toFloat() / 2f
    drawPath(polygon(c, r * .93f, 6, start), p.surface)
    drawPath(polygon(c, r * .93f, 6, start), p.outline, style = Stroke(r * .017f))
    val hub = c
    repeat(3) { layer ->
        val radius = r * (.28f + layer * .15f + energy * .028f)
        fun layerPose(rotation: Float, alpha: Float, moving: Boolean) {
            if (alpha <= 0f) return
            drawPath(polygon(hub, radius, 6, rotation), (if (layer == 0) p.accent else p.outline).copy(alpha = (if (layer == 0) .32f else .60f) * alpha), style = Stroke(r * .015f))
            repeat(6) { i ->
                val theta = rotation + TAU * i / 6f
                val light = if (moving) ((cos(theta * 2f - t) - .3f) / .7f).coerceIn(0f, 1f) else if (i == layer) 1f else 0f
                if (light > 0f) drawCircle(p.accent.copy(alpha = alpha * light), r * (.018f + energy * .009f), point(hub, radius, theta))
            }
        }
        layerPose(start, 1f - activation, false)
        layerPose(start + t / 6f * (if (layer % 2 == 0) 1f else -1f), activation, true)
    }
    wave(hub, r * .63f, listening, levels, p, dots = false)
}
