package dev.noloquideus.nothingplayer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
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
) {
    val glyphSettings by glyphViewModel.settings.collectAsStateWithLifecycle()
    val glyphFrame by glyphViewModel.frame.collectAsStateWithLifecycle()
    val equalizer by equalizerViewModel.settings.collectAsStateWithLifecycle()
    val signalMetrics by equalizerViewModel.signalMetrics.collectAsStateWithLifecycle()
    val playback by playerViewModel.playbackState.collectAsStateWithLifecycle()
    val speedText = if (playback.speed == 1f) "Original" else "${"%.1f".format(playback.speed)}x"
    val pitchSemitones = (12f * log2(playback.pitch.coerceAtLeast(.0001f))).toInt()
    val pitchText = if (pitchSemitones == 0) "Original" else "${if (pitchSemitones > 0) "+" else ""}$pitchSemitones st"

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("SOUND STUDIO", "Make music feel different", onBack) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioGlyphTile(
                        mode = glyphSettings.customPresetId ?: glyphSettings.mode.name.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase),
                        frame = glyphFrame,
                        onClick = onOpenGlyph,
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                    )
                    StudioAudioFxTile(
                        enabled = equalizer.enabled,
                        gains = equalizer.gains,
                        onClick = onOpenEqualizer,
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioSpeedTile(speedText, pitchText, onOpenAudio, Modifier.weight(1f).aspectRatio(1f))
                    StudioAudioLabTile(signalMetrics, onOpenEqualizer, Modifier.weight(1f).aspectRatio(1f))
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StudioGlyphTile(mode: String, frame: GlyphFrame, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            MiniGlyphMatrix(frame, Modifier.fillMaxWidth().weight(1f))
            Text(mode, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun StudioAudioFxTile(enabled: Boolean, gains: List<Float>, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.Center) {
            EqualizerMiniBars(gains, enabled, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun StudioSpeedTile(speed: String, pitch: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            SpeedDial(Modifier.fillMaxWidth().weight(1f), speed)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(speed, color = Color.White, style = MaterialTheme.typography.labelSmall)
                Text(pitch, color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun StudioAudioLabTile(metrics: AudioSignalMetrics, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            SignalMiniMeter("L", metrics.leftPeakDbfs, metrics.available)
            SignalMiniMeter("R", metrics.rightPeakDbfs, metrics.available)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(metrics.shortTermLufs?.let { "%.1f".format(it) } ?: "--", color = Color.White, style = MaterialTheme.typography.labelSmall)
                Text(metrics.truePeakDbtp.formatDb(metrics.available), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SignalMiniMeter(label: String, levelDb: Float, available: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            val filled = if (available) (((levelDb + 60f) / 60f) * 14f).toInt().coerceIn(0, 14) else 0
            repeat(14) { index ->
                Box(
                    Modifier.weight(1f).height(7.dp)
                        .background(
                            when {
                                index >= filled -> Color(0xFF353535)
                                index < 10 -> Color(0xFF3FC98A)
                                index < 12 -> Color(0xFFE9B63F)
                                else -> NothingRed
                            },
                            RoundedCornerShape(2.dp),
                        ),
                )
            }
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
private fun EqualizerMiniBars(gains: List<Float>, enabled: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val count = 10
        val gap = size.width / (count * 2f)
        repeat(count) { index ->
            val normalized = ((gains.getOrElse(index) { 0f } + 1f) / 2f).coerceIn(.18f, 1f)
            val x = gap * (index * 2 + 1)
            val top = size.height * (1f - normalized)
            drawLine(if (enabled) Color.White else Color(0xFF666666), Offset(x, top), Offset(x, size.height), strokeWidth = 4.dp.toPx())
            if (enabled && (index == 0 || index == 5 || index == 9)) drawLine(NothingRed, Offset(x, top), Offset(x, minOf(size.height, top + 8.dp.toPx())), strokeWidth = 4.dp.toPx())
        }
    }
}

@Composable
private fun SpeedDial(modifier: Modifier, speed: String) {
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height * .72f)
        val radius = minOf(size.width, size.height * 2f) * .34f
        val topLeft = Offset(center.x - radius, center.y - radius)
        val diameter = Size(radius * 2f, radius * 2f)
        drawArc(Color(0xFF454545), 135f, 270f, false, topLeft, diameter, style = Stroke(4.dp.toPx()))
        drawArc(NothingRed, 135f, if (speed == "Original") 0f else 55f, false, topLeft, diameter, style = Stroke(4.dp.toPx()))
        drawLine(Color.White, center, Offset(center.x, center.y - radius * .62f), strokeWidth = 3.dp.toPx())
        drawCircle(Color.White, 4.dp.toPx(), center)
    }
}

private fun Float.formatDb(available: Boolean): String = if (available) "${"%.1f".format(this)}" else "--"
