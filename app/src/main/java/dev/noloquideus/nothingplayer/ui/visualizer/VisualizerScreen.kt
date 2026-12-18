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
        Box(Modifier.fillMaxSize().background(Color.Black)) {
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
            VisualizerStyle.PULSE -> pulse(a, live)
            VisualizerStyle.PARTICLES -> particles(a, live, motion)
            VisualizerStyle.VINYL -> vinyl(a, live)
            VisualizerStyle.MATRIX -> matrix(a, live)
        }
    }
}

private fun DrawScope.spectrum(values: List<Float>, live: Float) {
    val count = 32; val step = size.width / count
    repeat(count) { i ->
        val source = values.getOrElse(i * values.size / count.coerceAtLeast(1)) { 0f }.coerceIn(0f, 1f)
        val static = (.16f + ((i * 17) % 7) / 22f).coerceAtMost(.45f); val energy = static + (source - static) * live; val x = (i + .5f) * step
        drawLine(Color(0xFF4A4A4A), Offset(x, size.height * .9f), Offset(x, size.height * (.9f - static * .78f)), 4.dp.toPx())
        drawLine(NothingRed, Offset(x, size.height * .9f), Offset(x, size.height * (.9f - energy * .78f)), 4.dp.toPx())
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

private fun DrawScope.pulse(a: AudioAnalysisFrame, live: Float) {
    val beat = if (a.beatDetected) 1f else (1f - (a.beatPhase ?: 1f)).coerceIn(0f, 1f); val energy = (a.bass * .75f + a.rms * .25f) * live; val c = Offset(size.width / 2f, size.height / 2f); val base = min(size.width, size.height) * .12f
    repeat(5) { i -> drawCircle(NothingRed.copy(alpha = (.8f - i * .12f) * live), base + i * base * 1.15f + energy * base * 2f + beat * base * (1f + i * .2f), c, style = Stroke(4.dp.toPx())) }
    drawCircle(Color.White, base * (.45f + energy), c)
}

private fun DrawScope.particles(a: AudioAnalysisFrame, live: Float, motion: Float) {
    val energy = (a.rms + a.bass) * .5f * live; val c = Offset(size.width / 2f, size.height / 2f)
    repeat(72) { i -> val angle = i * .73f + motion * (a.mid * 2f + .15f); val radius = min(size.width, size.height) * (.05f + ((i * 37) % 100) / 150f) * (1f + energy * .32f); val alpha = (.12f + ((i * 13) % 55) / 100f) * (.35f + live * .65f); drawCircle(if (i % 5 == 0) Color.White.copy(alpha = alpha) else NothingRed.copy(alpha = alpha), 1.5.dp.toPx() + a.treble * 2.dp.toPx(), Offset(c.x + cos(angle) * radius, c.y + sin(angle) * radius)) }
}

private fun DrawScope.vinyl(a: AudioAnalysisFrame, live: Float) {
    val energy = (a.bass * .7f + a.rms * .3f) * live; val c = Offset(size.width / 2f, size.height / 2f); val base = min(size.width, size.height) * .09f
    repeat(8) { i -> drawCircle(Color(0xFF444444).copy(alpha = .65f), base * (i + 1) + energy * base, c, style = Stroke(1.dp.toPx())) }; drawCircle(NothingRed.copy(alpha = .35f + live * .65f), base * 1.75f + energy * base, c); drawCircle(Color.Black, base * .35f, c); drawLine(Color.White.copy(alpha = .35f + live * .65f), Offset(c.x, c.y - base * 2f), Offset(c.x, c.y - base * 5.2f), 2.dp.toPx())
}

private fun DrawScope.matrix(a: AudioAnalysisFrame, live: Float) {
    val width = 13; val height = 13; val cell = min(size.width / width, size.height / height); val left = (size.width - width * cell) / 2f; val top = (size.height - height * cell) / 2f
    repeat(width * height) { i -> val x = i % width; val y = i / width; val source = a.spectrum.getOrElse((x * a.spectrum.size / width).coerceAtMost(a.spectrum.lastIndex)) { 0f }; val wave = a.waveform.getOrElse((y * a.waveform.size / height).coerceAtMost(a.waveform.lastIndex)) { 0f }.absoluteValue; val v = (.12f + (source * .75f + wave * .25f) * live).coerceIn(0f, 1f); drawCircle(Color.White.copy(alpha = .12f + v * .88f), cell * (.2f + v * .16f), Offset(left + (x + .5f) * cell, top + (y + .5f) * cell)) }
}
