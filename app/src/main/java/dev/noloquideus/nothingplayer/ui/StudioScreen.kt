package dev.noloquideus.nothingplayer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphStatus
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.visualizer.VisualizerMiniPreview
import dev.noloquideus.nothingplayer.ui.visualizer.VisualizerStyle
import kotlin.math.log2

@Composable
fun StudioScreen(
    playerViewModel: PlayerViewModel,
    glyphViewModel: GlyphViewModel,
    equalizerViewModel: EqualizerViewModel,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenGlyph: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenAudioLab: () -> Unit,
    onOpenMixer: () -> Unit,
    onOpenVisualizer: () -> Unit,
) {
    val glyphSettings by glyphViewModel.settings.collectAsStateWithLifecycle()
    val glyphPresets by glyphViewModel.presets.collectAsStateWithLifecycle()
    val glyphFrame by glyphViewModel.frame.collectAsStateWithLifecycle()
    val glyphStatus by glyphViewModel.glyphStatus.collectAsStateWithLifecycle()
    val equalizer by equalizerViewModel.settings.collectAsStateWithLifecycle()
    val signalMetrics by equalizerViewModel.signalMetrics.collectAsStateWithLifecycle()
    val spectrum by glyphViewModel.spectrum.collectAsStateWithLifecycle()
    val waveform by glyphViewModel.waveform.collectAsStateWithLifecycle()
    val selectedVisualizer by glyphViewModel.selectedVisualizer.collectAsStateWithLifecycle()
    val playback by playerViewModel.playbackState.collectAsStateWithLifecycle()
    val pitchSemitones = (12f * log2(playback.pitch.coerceAtLeast(.0001f))).toInt()
    val selectedPreset = glyphPresets.firstOrNull { it.id == glyphSettings.customPresetId }
    val staticFrame = remember(glyphSettings.mode, selectedPreset) {
        selectedPreset?.let { GlyphFrame(CustomGlyphPreset.MATRIX_SIZE, CustomGlyphPreset.MATRIX_SIZE, it.mask) }
            ?: staticGlyphFrame(glyphSettings.mode)
    }

    val glyphIsLive = glyphFrame.brightness.any { it > .02f } && glyphStatus !is GlyphStatus.SystemDisabled
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("SOUND STUDIO", "Make music feel different", onBack) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioGlyphTile(
                        frame = if (glyphIsLive) glyphFrame else staticFrame,
                        onClick = onOpenGlyph,
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                    )
                    StudioAudioFxTile(
                        settings = equalizer,
                        onClick = onOpenEqualizer,
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioSpeedTile(playback.speed, pitchSemitones, onOpenAudio, Modifier.weight(1f).aspectRatio(1f))
                    StudioAudioLabTile(signalMetrics, onOpenAudioLab, Modifier.weight(1f).aspectRatio(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioMixerTile(playback.crossfadeEnabled, playback.crossfadeDurationMs, onOpenMixer, Modifier.weight(1f).aspectRatio(1f))
                    StudioVisualizerTile(selectedVisualizer, spectrum, waveform, staticFrame, playback.isPlaying, onOpenVisualizer, Modifier.weight(1f).aspectRatio(1f))
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun StudioGlyphTile(frame: GlyphFrame, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
            MiniGlyphMatrix(frame, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun StudioAudioFxTile(settings: EqualizerSettings, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
            EqualizerMiniGraph(settings.gains, settings.preampDb, settings.enabled, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun StudioSpeedTile(speed: Float, pitchSemitones: Int, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
            SpeedPitchDial(speed, pitchSemitones, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun StudioAudioLabTile(metrics: AudioSignalMetrics, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
            AudioLabMiniMonitor(metrics, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun StudioMixerTile(enabled: Boolean, durationMs: Long, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
            CrossfadeGraph(durationMs, enabled, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun CrossfadeGraph(durationMs: Long, enabled: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val duration = (durationMs / 12_000f).coerceIn(.08f, 1f)
        val red = if (enabled) NothingRed else Color(0xFF686868)
        val white = if (enabled) Color.White else Color(0xFF686868)
        val points = 32
        val redPath = androidx.compose.ui.graphics.Path()
        val whitePath = androidx.compose.ui.graphics.Path()
        repeat(points) { index ->
            val x = index.toFloat() / (points - 1) * size.width
            val progress = index.toFloat() / (points - 1)
            val curve = progress * progress * (.72f + duration * .28f)
            val redY = size.height * (.12f + curve * .76f)
            val whiteY = size.height * (.88f - curve * .76f)
            if (index == 0) { redPath.moveTo(x, redY); whitePath.moveTo(x, whiteY) }
            else { redPath.lineTo(x, redY); whitePath.lineTo(x, whiteY) }
        }
        repeat(3) { row ->
            val y = size.height * (.2f + row * .3f)
            drawLine(Color(0xFF343434), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        drawPath(redPath, red, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
        drawPath(whitePath, white, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
    }
}

@Composable
private fun StudioVisualizerTile(styleName: String, spectrum: List<Float>, waveform: List<Float>, frame: GlyphFrame, isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
            VisualizerMiniPreview(
                VisualizerStyle.entries.firstOrNull { it.name == styleName } ?: VisualizerStyle.SPECTRUM,
                spectrum,
                waveform,
                frame,
                isPlaying,
                Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun MiniGlyphMatrix(frame: GlyphFrame, modifier: Modifier) {
    Canvas(modifier) {
        val cell = minOf(size.width / frame.width, size.height / frame.height)
        val left = (size.width - frame.width * cell) / 2f
        val top = (size.height - frame.height * cell) / 2f
        frame.brightness.forEachIndexed { index, brightness ->
            val x = index % frame.width
            val y = index / frame.width
            val level = brightness.coerceIn(0f, 1f)
            drawCircle(Color.White.copy(alpha = .14f + level * .86f), cell * (.22f + level * .13f), Offset(left + (x + .5f) * cell, top + (y + .5f) * cell))
        }
    }
}

@Composable
private fun EqualizerMiniGraph(gains: List<Float>, preampDb: Float, enabled: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val baseline = size.height * .76f
        val centerY = size.height * .53f
        val barColor = if (enabled) NothingRed else Color(0xFF777777)
        val columnWidth = size.width / gains.size.coerceAtLeast(1)
        repeat(5) { row ->
            val y = size.height * (.18f + row * .14f)
            repeat(gains.size.coerceAtLeast(1)) { column ->
                drawCircle(Color(0xFF343434), 1.2.dp.toPx(), Offset((column + .5f) * columnWidth, y))
            }
        }
        gains.forEachIndexed { index, gain ->
            val x = (index + .5f) * columnWidth
            val endY = centerY - gain.coerceIn(-1f, 1f) * size.height * .27f
            drawLine(Color(0xFF565656), Offset(x, baseline), Offset(x, size.height * .16f), 1.dp.toPx())
            drawLine(barColor, Offset(x, baseline), Offset(x, endY), 4.dp.toPx())
            drawCircle(Color.White.copy(alpha = if (enabled) .95f else .45f), 2.5.dp.toPx(), Offset(x, endY))
        }
        val preampX = ((preampDb + 12f) / 18f).coerceIn(0f, 1f) * size.width
        drawCircle(NothingRed, 3.dp.toPx(), Offset(preampX, size.height * .9f))
    }
}

@Composable
private fun SpeedPitchDial(speed: Float, pitchSemitones: Int, modifier: Modifier) {
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * .34f
        val topLeft = Offset(center.x - radius, center.y - radius)
        val diameter = Size(radius * 2f, radius * 2f)
        drawArc(Color(0xFF454545), 135f, 270f, false, topLeft, diameter, style = Stroke(4.dp.toPx()))
        drawArc(NothingRed, 135f, ((speed - .5f) / 1.5f).coerceIn(0f, 1f) * 270f, false, topLeft, diameter, style = Stroke(4.dp.toPx()))
        val pitchRadius = radius * .72f
        val pitchTopLeft = Offset(center.x - pitchRadius, center.y - pitchRadius)
        val pitchSize = Size(pitchRadius * 2f, pitchRadius * 2f)
        drawArc(Color(0xFF555555), 135f, 270f, false, pitchTopLeft, pitchSize, style = Stroke(3.dp.toPx()))
        drawArc(Color.White, 135f, ((pitchSemitones + 12f) / 24f).coerceIn(0f, 1f) * 270f, false, pitchTopLeft, pitchSize, style = Stroke(3.dp.toPx()))
        drawLine(Color.White, center, Offset(center.x, center.y - radius * .62f), strokeWidth = 3.dp.toPx())
        drawCircle(Color.White, 4.dp.toPx(), center)
    }
}

@Composable
private fun AudioLabMiniMonitor(metrics: AudioSignalMetrics, modifier: Modifier) {
    Canvas(modifier) {
        val available = metrics.available
        val levels = listOf(
            meterLevel(metrics.leftPeakDbfs, available),
            meterLevel(metrics.rightPeakDbfs, available),
            meterLevel(metrics.shortTermLoudnessDbfs, available),
            meterLevel(metrics.truePeakDbtp, available),
        )
        val rowHeight = size.height / 5.5f
        levels.forEachIndexed { index, value ->
            drawDotMeter(value, rowHeight * (index + 1.1f), size.width, index == 3)
        }
        if (metrics.clipping && available) drawCircle(NothingRed, 4.dp.toPx(), Offset(size.width - 5.dp.toPx(), 5.dp.toPx()))
    }
}

private fun DrawScope.drawDotMeter(value: Float, y: Float, width: Float, peak: Boolean) {
    val count = 16
    val step = width / count
    val filled = (value * count).toInt().coerceIn(0, count)
    repeat(count) { index ->
        val x = (index + .5f) * step
        val color = when {
            index >= filled -> Color(0xFF2D2D2D)
            peak -> if (index >= count - 3) NothingRed else Color.White
            index >= count - 3 -> Color(0xFFE9B63F)
            else -> Color(0xFF3FC98A)
        }
        drawCircle(color, if (index < filled) 3.dp.toPx() else 1.5.dp.toPx(), Offset(x, y))
    }
}

private fun meterLevel(value: Float, available: Boolean): Float = if (available) ((value + 60f) / 60f).coerceIn(0f, 1f) else 0f

private fun staticGlyphFrame(mode: GlyphMode): GlyphFrame = GlyphFrame(13, 13, List(169) { index ->
    val x = index % 13
    val y = index / 13
    val center = 6f
    val distance = kotlin.math.hypot(x - center, y - center)
    val lit = when (mode) {
        GlyphMode.BEAT -> distance < 4f
        GlyphMode.BASS -> y >= 7 && x in 3..9
        GlyphMode.WAVE -> kotlin.math.abs(y - center - kotlin.math.sin(x * 1.15f) * 2.6f) < 1f
        GlyphMode.SPECTRUM, GlyphMode.EQUALIZER -> y >= 11 - ((x * 7) % 11)
        GlyphMode.PULSE -> kotlin.math.abs(distance - 4.2f) < 1f
        GlyphMode.VU_METER -> kotlin.math.abs(y - center) < 1f
        GlyphMode.RIPPLE -> kotlin.math.abs(distance - 2.6f) < .75f || kotlin.math.abs(distance - 5.2f) < .75f
        GlyphMode.STARFIELD -> ((x * 17 + y * 11) % 13) < 2
        GlyphMode.DUAL_BARS -> x == 4 || x == 8
        GlyphMode.HEARTBEAT -> kotlin.math.abs(y - (center - kotlin.math.sin(x * .9f) * 2.8f)) < .8f
        GlyphMode.VINYL -> kotlin.math.abs(distance - 4.2f) < .8f || distance < 1.3f
        GlyphMode.BLACK_HOLE -> kotlin.math.abs(distance - 3.9f) < .8f && distance > 2f
        GlyphMode.RAIN -> y >= 11 - ((x * 5) % 11)
        GlyphMode.FIREWORKS -> kotlin.math.abs(distance - 4f) < .8f || x == 6 || y == 6
        GlyphMode.DNA -> kotlin.math.abs(y - center - kotlin.math.sin(x * .8f) * 3.2f) < .8f || kotlin.math.abs(y - center + kotlin.math.sin(x * .8f) * 3.2f) < .8f
        GlyphMode.PROGRESS -> kotlin.math.abs(distance - 4.2f) < .8f && x >= center
        GlyphMode.BASS_DROP -> distance < 3.2f && y >= center
    }
    if (lit) 1f else 0f
})
