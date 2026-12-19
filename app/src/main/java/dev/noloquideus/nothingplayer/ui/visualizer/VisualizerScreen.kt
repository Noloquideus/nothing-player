package dev.noloquideus.nothingplayer.ui.visualizer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlin.math.*

enum class VisualizerStyle(val title: String) { SPECTRUM("Spectrum"), OSCILLOSCOPE("Oscilloscope"), PULSE("Pulse"), PARTICLES("Particles"), VINYL("Vinyl"), MATRIX("Matrix") }

@Composable
fun VisualizerScreen(viewModel: GlyphViewModel, isPlaying: Boolean, onBack: () -> Unit) {
    val analysis by viewModel.analysis.collectAsStateWithLifecycle()
    var fullscreen by remember { mutableStateOf<VisualizerStyle?>(null) }
    fullscreen?.let { style ->
        BackHandler { fullscreen = null }
        Box(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
            VisualizerCanvas(style, analysis, isPlaying, Modifier.fillMaxSize().padding(24.dp))
            IconButton({ fullscreen = null }, Modifier.align(Alignment.TopStart).padding(top = 18.dp, start = 10.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
            Text(style.title.uppercase(), Modifier.align(Alignment.TopCenter).padding(top = 28.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
        return
    }
    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome("VISUALIZER", "CHOOSE A STYLE FOR THE CURRENT TRACK", onBack) {
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(VisualizerStyle.entries, key = { it.name }) { style ->
                    Surface(onClick = { viewModel.selectVisualizer(style.name); fullscreen = style }, color = Color(0xFF090909), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().aspectRatio(1f).padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            VisualizerCanvas(style, analysis, isPlaying, Modifier.fillMaxWidth().weight(1f))
                            Text(style.title, color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VisualizerMiniPreview(analysis: AudioAnalysisFrame, styleName: String, isPlaying: Boolean = false, modifier: Modifier = Modifier) {
    VisualizerCanvas(VisualizerStyle.entries.firstOrNull { it.name == styleName } ?: VisualizerStyle.SPECTRUM, analysis, isPlaying, modifier)
}

@Composable
private fun VisualizerCanvas(style: VisualizerStyle, a: AudioAnalysisFrame, isPlaying: Boolean, modifier: Modifier) {
    val hasLiveData = a.spectrum.isNotEmpty() || a.waveform.isNotEmpty()
    val live by animateFloatAsState(if (isPlaying && hasLiveData) 1f else 0f, tween(520, easing = FastOutSlowInEasing), label = "visualizer_live_transition")
    val transition = rememberInfiniteTransition(label = "visualizer_motion")
    val motion by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1800)), label = "visualizer_motion_phase")
    Canvas(modifier) {
        when (style) {
            VisualizerStyle.SPECTRUM -> spectrum(a.spectrum, live)
            VisualizerStyle.OSCILLOSCOPE -> oscilloscope(a.waveform, live)
            VisualizerStyle.PULSE -> pulse(a, live, motion)
            VisualizerStyle.PARTICLES -> particles(a, live, motion)
            VisualizerStyle.VINYL -> vinyl(a, live, motion)
            VisualizerStyle.MATRIX -> matrix(a, live, motion)
        }
    }
}

private fun DrawScope.spectrum(values: List<Float>, live: Float) {
    val count = 28
    val center = Offset(size.width / 2f, size.height * .52f)
    val step = size.width / (count * 2f)
    repeat(count) { i ->
        val source = values.getOrElse(i * values.size / count.coerceAtLeast(1)) { 0f }.coerceIn(0f, 1f)
        val energy = (.12f + source * .82f) * live + .08f
        val length = size.height * energy * .82f
        val leftX = center.x - (i + .5f) * step; val rightX = center.x + (i + .5f) * step
        val glow = NothingRed.copy(alpha = .14f + energy * .18f)
        drawLine(glow, Offset(leftX, center.y - length), Offset(leftX, center.y + length), 5.dp.toPx())
        drawLine(glow, Offset(rightX, center.y - length), Offset(rightX, center.y + length), 5.dp.toPx())
        drawLine(Color.White.copy(alpha = .72f + energy * .25f), Offset(leftX, center.y - length), Offset(leftX, center.y + length), 1.5.dp.toPx())
        drawLine(NothingRed.copy(alpha = .72f + energy * .25f), Offset(rightX, center.y - length), Offset(rightX, center.y + length), 1.5.dp.toPx())
    }
}

private fun DrawScope.oscilloscope(values: List<Float>, live: Float) {
    val path = Path(); val count = 96
    repeat(count) { i ->
        val t = i.toFloat() / (count - 1); val source = values.getOrElse(i * values.size / count.coerceAtLeast(1)) { 0f }.coerceIn(-1f, 1f); val x = t * size.width; val y = size.height / 2f - source * live * size.height * .72f
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawLine(Color(0xFF353535), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.dp.toPx()); drawPath(path, Color.White, style = Stroke(3.dp.toPx()))
}

private fun DrawScope.pulse(a: AudioAnalysisFrame, live: Float, motion: Float) {
    val beat = if (a.beatDetected) 1f else (1f - (a.beatPhase ?: 1f)).coerceIn(0f, 1f)
    val energy = (a.bass * .75f + a.rms * .25f) * live
    val c = Offset(size.width / 2f, size.height / 2f); val base = min(size.width, size.height) * .10f
    repeat(7) { i ->
        val phase = (motion * .9f + i * .145f + beat * .2f) % 1f
        val radius = base * (1.2f + phase * 4.5f) + energy * base * 1.8f
        val alpha = (.62f * (1f - phase) + .08f) * live
        drawCircle(NothingRed.copy(alpha = alpha), radius, c, style = Stroke((1.5f + (1f - phase) * 2.5f).dp.toPx()))
    }
    drawCircle(Color.White.copy(alpha = .9f), base * (.58f + energy * .45f), c)
}

private fun DrawScope.particles(a: AudioAnalysisFrame, live: Float, motion: Float) {
    val energy = (a.rms + a.bass) * .5f * live; val c = Offset(size.width / 2f, size.height / 2f); val maxRadius = min(size.width, size.height) * .46f
    repeat(180) { i ->
        val seed = (i * 37) % 1000 / 1000f; val baseAngle = i * .41f + seed * 5f
        val angle = baseAngle + motion * (.25f + a.mid * 1.8f) * if (i % 2 == 0) 1f else -1f
        val burst = if (a.beatDetected) .16f else 0f
        val radius = maxRadius * (.08f + seed * .92f) * (1f + energy * .12f + burst)
        val alpha = (.12f + (1f - seed) * .55f) * (.35f + live * .65f)
        val sizePx = (1f + (1f - seed) * 2f + a.treble * 1.8f).dp.toPx()
        drawCircle(if (i % 7 == 0) Color.White.copy(alpha = alpha) else NothingRed.copy(alpha = alpha), sizePx, Offset(c.x + cos(angle) * radius, c.y + sin(angle) * radius))
    }
    drawCircle(Color.White.copy(alpha = .18f * live), 3.dp.toPx() + energy * 8.dp.toPx(), c)
}

private fun DrawScope.vinyl(a: AudioAnalysisFrame, live: Float, motion: Float) {
    val energy = (a.bass * .7f + a.rms * .3f) * live; val c = Offset(size.width / 2f, size.height / 2f); val radius = min(size.width, size.height) * .40f
    drawCircle(Color(0xFF171717), radius, c); drawCircle(Color(0xFF4A4A4A).copy(alpha = .55f), radius, c, style = Stroke(1.dp.toPx()))
    repeat(9) { i -> drawCircle(Color(0xFF343434).copy(alpha = .55f), radius * (.22f + i * .085f) + energy * 2.dp.toPx(), c, style = Stroke(1.dp.toPx())) }
    val rotation = motion * 360f * (1f + a.rms * .35f)
    val mark = Math.toRadians(rotation.toDouble()); val markStart = Offset(c.x + cos(mark).toFloat() * radius * .15f, c.y + sin(mark).toFloat() * radius * .15f); val markEnd = Offset(c.x + cos(mark).toFloat() * radius * .88f, c.y + sin(mark).toFloat() * radius * .88f)
    drawLine(Color.White.copy(alpha = .6f + live * .4f), markStart, markEnd, 2.dp.toPx())
    drawCircle(NothingRed.copy(alpha = .75f + live * .25f), radius * .30f + energy * radius * .04f, c); drawCircle(Color.Black, radius * .07f, c)
    repeat(24) { i -> val angle = i * (Math.PI * 2 / 24); val dot = radius * .24f; drawCircle(Color.White.copy(alpha = .18f), 1.2.dp.toPx(), Offset(c.x + cos(angle).toFloat() * dot, c.y + sin(angle).toFloat() * dot)) }
}

private fun DrawScope.matrix(a: AudioAnalysisFrame, live: Float, motion: Float) {
    val width = 13; val height = 13; val cell = min(size.width / width, size.height / height); val left = (size.width - width * cell) / 2f; val top = (size.height - height * cell) / 2f
    repeat(width * height) { i -> val x = i % width; val y = i / width; val source = a.spectrum.getOrElse((x * a.spectrum.size / width).coerceAtMost(a.spectrum.lastIndex)) { 0f }; val wave = a.waveform.getOrElse((y * a.waveform.size / height).coerceAtMost(a.waveform.lastIndex)) { 0f }.absoluteValue; val shimmer = (sin(motion * Math.PI * 2 + i * .17f).toFloat() * .04f); val v = (.12f + (source * .75f + wave * .25f) * live + shimmer).coerceIn(0f, 1f); drawCircle(Color.White.copy(alpha = .12f + v * .88f), cell * (.2f + v * .16f), Offset(left + (x + .5f) * cell, top + (y + .5f) * cell)) }
}
