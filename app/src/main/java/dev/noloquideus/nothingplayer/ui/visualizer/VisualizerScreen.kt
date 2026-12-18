package dev.noloquideus.nothingplayer.ui.visualizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlin.math.*

enum class VisualizerStyle(val title: String) { SPECTRUM("Spectrum"), OSCILLOSCOPE("Oscilloscope"), PULSE("Pulse"), PARTICLES("Particles"), VINYL("Vinyl"), MATRIX("Matrix") }

@Composable
fun VisualizerScreen(viewModel: GlyphViewModel, isPlaying: Boolean, onBack: () -> Unit) {
    val spectrum by viewModel.spectrum.collectAsStateWithLifecycle()
    val waveform by viewModel.waveform.collectAsStateWithLifecycle()
    val frame by viewModel.frame.collectAsStateWithLifecycle()
    var fullscreen by remember { mutableStateOf<VisualizerStyle?>(null) }
    val selected = fullscreen
    if (selected != null) {
        BackHandler { fullscreen = null }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            VisualizerCanvas(selected, spectrum, waveform, frame, isPlaying, Modifier.fillMaxSize().padding(24.dp))
            IconButton({ fullscreen = null }, Modifier.align(Alignment.TopStart).padding(top = 18.dp, start = 10.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
            Text(selected.title.uppercase(), Modifier.align(Alignment.TopCenter).padding(top = 28.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
        return
    }
    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome("VISUALIZER", "CHOOSE A STYLE FOR THE CURRENT TRACK", onBack) {
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(VisualizerStyle.entries, key = { it.name }, contentType = { "visualizer_style" }) { style ->
                    Surface(onClick = { viewModel.selectVisualizer(style.name); fullscreen = style }, color = Color(0xFF090909), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().aspectRatio(1f).padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            VisualizerCanvas(style, spectrum, waveform, frame, isPlaying, Modifier.fillMaxWidth().weight(1f))
                            Text(style.title, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VisualizerMiniPreview(style: VisualizerStyle, spectrum: List<Float>, waveform: List<Float>, frame: GlyphFrame, isPlaying: Boolean = false, modifier: Modifier = Modifier) {
    VisualizerCanvas(style, spectrum, waveform, frame, isPlaying, modifier)
}

@Composable
private fun VisualizerCanvas(style: VisualizerStyle, spectrum: List<Float>, waveform: List<Float>, frame: GlyphFrame, isPlaying: Boolean, modifier: Modifier) {
    val hasLiveData = spectrum.isNotEmpty() || waveform.isNotEmpty() || frame.brightness.any { it > .02f }
    val liveAmount by animateFloatAsState(
        targetValue = if (isPlaying && hasLiveData) 1f else 0f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "visualizer_live_transition",
    )
    Canvas(modifier) {
        when (style) {
            VisualizerStyle.SPECTRUM -> spectrum(spectrum, liveAmount)
            VisualizerStyle.OSCILLOSCOPE -> oscilloscope(waveform, liveAmount)
            VisualizerStyle.PULSE -> pulse(spectrum, liveAmount)
            VisualizerStyle.PARTICLES -> particles(spectrum, liveAmount)
            VisualizerStyle.VINYL -> vinyl(spectrum, liveAmount)
            VisualizerStyle.MATRIX -> matrix(frame, liveAmount)
        }
    }
}

private fun DrawScope.spectrum(values: List<Float>, live: Float) {
    val count = 32
    val step = size.width / count
    repeat(count) { i ->
        val source = values.getOrElse(i * values.size / count.coerceAtLeast(1)) { 0f }.coerceIn(0f, 1f)
        val static = (.18f + ((i * 17) % 7) / 20f).coerceAtMost(.48f)
        val energy = static + (source - static) * live
        val x = (i + .5f) * step
        drawLine(Color(0xFF4A4A4A), Offset(x, size.height * .9f), Offset(x, size.height * (.9f - static * .78f)), 4.dp.toPx())
        drawLine(NothingRed, Offset(x, size.height * .9f), Offset(x, size.height * (.9f - energy * .78f)), 4.dp.toPx())
    }
}
private fun DrawScope.oscilloscope(values: List<Float>, live: Float) {
    val path = Path()
    val count = 64
    repeat(count) { i ->
        val t = i.toFloat() / (count - 1)
        val source = values.getOrElse(i * values.size / count.coerceAtLeast(1)) { 0f }.coerceIn(-1f, 1f)
        val static = sin(t * Math.PI * 4).toFloat() * .28f
        val y = size.height / 2f - (static + (source - static) * live) * size.height * .72f
        val x = t * size.width
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawLine(Color(0xFF353535), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.dp.toPx())
    drawPath(path, Color.White, style = Stroke(3.dp.toPx()))
}
private fun DrawScope.pulse(values: List<Float>, live: Float) {
    val energy = (if (values.isEmpty()) 0f else values.average().toFloat()).coerceIn(0f, 1f) * live
    val c = Offset(size.width / 2f, size.height / 2f)
    val base = min(size.width, size.height) * .12f
    repeat(5) { i -> drawCircle(NothingRed.copy(alpha = .9f - i * .13f), base + i * base * 1.15f + energy * base * 2f, c, style = Stroke(4.dp.toPx())) }
    drawCircle(Color.White, base * (.45f + energy), c)
}
private fun DrawScope.particles(values: List<Float>, live: Float) {
    val energy = (if (values.isEmpty()) 0f else values.average().toFloat()).coerceIn(0f, 1f) * live
    val c = Offset(size.width / 2f, size.height / 2f)
    repeat(60) { i ->
        val angle = i * .73f
        val radius = min(size.width, size.height) * (.08f + ((i * 37) % 100) / 140f) * (1f + energy * .28f)
        drawCircle(NothingRed.copy(alpha = .25f + ((i * 13) % 70) / 100f), 2.dp.toPx() + energy * 2.dp.toPx(), Offset(c.x + cos(angle) * radius, c.y + sin(angle) * radius))
    }
}
private fun DrawScope.vinyl(values: List<Float>, live: Float) {
    val energy = (if (values.isEmpty()) 0f else values.average().toFloat()).coerceIn(0f, 1f) * live
    val c = Offset(size.width / 2f, size.height / 2f)
    val base = min(size.width, size.height) * .09f
    repeat(8) { i -> drawCircle(Color(0xFF444444), base * (i + 1) + energy * base, c, style = Stroke(1.dp.toPx())) }
    drawCircle(NothingRed, base * 1.75f + energy * base, c)
    drawCircle(Color.Black, base * .35f, c)
}
private fun DrawScope.matrix(frame: GlyphFrame, live: Float) {
    val cell = min(size.width / frame.width, size.height / frame.height)
    val left = (size.width - frame.width * cell) / 2f
    val top = (size.height - frame.height * cell) / 2f
    frame.brightness.forEachIndexed { i, value ->
        val v = (0.18f + (value.coerceIn(0f, 1f) - .18f) * live).coerceIn(0f, 1f)
        drawCircle(Color.White.copy(alpha = .12f + v * .88f), cell * (.2f + v * .16f), Offset(left + (i % frame.width + .5f) * cell, top + (i / frame.width + .5f) * cell))
    }
}
