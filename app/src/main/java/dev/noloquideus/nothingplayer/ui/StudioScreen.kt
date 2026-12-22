package dev.noloquideus.nothingplayer.ui

import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.visualEnvelope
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphStatus
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.glyph.GlyphSettings
import dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import dev.noloquideus.nothingplayer.playback.CrossfadePreset
import dev.noloquideus.nothingplayer.playback.PlaybackState
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.mixer.CrossfadeGraph
import kotlinx.coroutines.flow.combine
import kotlin.math.log2
import dev.noloquideus.nothingplayer.settings.tr

/**
 * The complete, screen-facing Studio snapshot.
 *
 * Studio has several independent repositories (Glyph, EQ and playback). Keeping
 * their values together prevents each tile from observing a different partial
 * snapshot during a settings update and gives the screen a single lifecycle-aware
 * subscription.
 */
data class EffectiveStudioState(
    val glyphSettings: GlyphSettings = GlyphSettings(),
    val glyphPresets: List<CustomGlyphPreset> = emptyList(),
    val glyphFrame: GlyphFrame = GlyphFrame.blank(),
    val glyphStatus: GlyphStatus = GlyphStatus.Disabled,
    val equalizer: EqualizerSettings = EqualizerSettings(),
    val signalMetrics: AudioSignalMetrics = AudioSignalMetrics.DEFAULT,
    val inputSignalMetrics: AudioSignalMetrics = AudioSignalMetrics.DEFAULT,
    val playback: PlaybackState = PlaybackState(),
) {
    val selectedPreset: CustomGlyphPreset?
        get() = glyphPresets.firstOrNull { it.id == glyphSettings.customPresetId }

    val glyphIsLive: Boolean
        get() = glyphFrame.brightness.any { it > .02f } && glyphStatus !is GlyphStatus.SystemDisabled

    val pitchSemitones: Int
        get() = (12f * log2(playback.pitch.coerceAtLeast(.0001f))).toInt()
}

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
    onOpenDspPerformance: () -> Unit,
) {
    val effectiveStudioStateFlow = remember(playerViewModel, glyphViewModel, equalizerViewModel) {
        combine(
            glyphViewModel.settings,
            glyphViewModel.presets,
            glyphViewModel.frame,
            glyphViewModel.glyphStatus,
            equalizerViewModel.settings,
            equalizerViewModel.signalMetrics,
            equalizerViewModel.inputSignalMetrics,
            playerViewModel.playbackState,
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            EffectiveStudioState(
                glyphSettings = values[0] as GlyphSettings,
                glyphPresets = values[1] as List<CustomGlyphPreset>,
                glyphFrame = values[2] as GlyphFrame,
                glyphStatus = values[3] as GlyphStatus,
                equalizer = values[4] as EqualizerSettings,
                signalMetrics = values[5] as AudioSignalMetrics,
                inputSignalMetrics = values[6] as AudioSignalMetrics,
                playback = values[7] as PlaybackState,
            )
        }
    }
    val studioState by effectiveStudioStateFlow.collectAsStateWithLifecycle(
        initialValue = EffectiveStudioState(),
    )
    val staticFrame = remember(studioState.glyphSettings.mode, studioState.selectedPreset) {
        studioState.selectedPreset?.let { GlyphFrame(CustomGlyphPreset.MATRIX_SIZE, CustomGlyphPreset.MATRIX_SIZE, it.mask) }
            ?: staticGlyphFrame(studioState.glyphSettings.mode)
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr("STUDIO"), tr("Make music feel different"), onBack) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioGlyphTile(
                        frame = if (studioState.glyphIsLive) studioState.glyphFrame else staticFrame,
                        onClick = onOpenGlyph,
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                    )
                    StudioAudioFxTile(
                        settings = studioState.equalizer,
                        onClick = onOpenEqualizer,
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioDspPerformanceTile(
                        onOpenDspPerformance,
                        Modifier.weight(1f).aspectRatio(1f),
                    )
                    StudioAudioLabTile(studioState.inputSignalMetrics, studioState.signalMetrics, onOpenAudioLab, Modifier.weight(1f).aspectRatio(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioMixerTile(
                        studioState.playback.crossfadeEnabled,
                        studioState.playback.crossfadeDurationMs,
                        studioState.playback.crossfadePreset,
                        onOpenMixer,
                        Modifier.weight(1f).aspectRatio(1f),
                    )
                    StudioSpeedTile(studioState.playback.speed, studioState.pitchSemitones, onOpenAudio, Modifier.weight(1f).aspectRatio(1f))
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun StudioGlyphTile(frame: GlyphFrame, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile("GLYPH", onClick, modifier) {
        MiniGlyphMatrix(frame, Modifier.fillMaxSize())
    }
}


@Composable
private fun StudioAudioFxTile(settings: EqualizerSettings, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(tr("EQUALIZER"), onClick, modifier) {
        EqualizerMiniGraph(settings.gains, settings.preampDb, settings.enabled, Modifier.fillMaxSize())
    }
}


@Composable
private fun StudioSpeedTile(speed: Float, pitchSemitones: Int, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(tr("SPEED / PITCH"), onClick, modifier) {
        val numbers = visualEnvelope(MotionEffect.STUDIO_NUMBERS, listOf(speed, pitchSemitones.toFloat()), epsilon = .005f)
        Box(Modifier.fillMaxSize()) {
            SpeedPitchDial(speed, pitchSemitones, Modifier.fillMaxSize())
            val (shownSpeed, shownPitch) = numbers.value
            Text(
                "${"%.2f".format(shownSpeed)}× · ${"%+.0f".format(shownPitch)} st",
                Modifier.align(Alignment.BottomCenter),
                color = Color.LightGray,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}


@Composable
private fun StudioAudioLabTile(input: AudioSignalMetrics, output: AudioSignalMetrics, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(tr("AUDIO LAB"), onClick, modifier) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("IN"), color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
            AudioLabMiniMonitor(input, Modifier.fillMaxWidth().weight(1f))
            Text(tr("OUT"), color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
            AudioLabMiniMonitor(output, Modifier.fillMaxWidth().weight(1f))
            if (output.excludesSystemPostEffect) {
                Text(tr("AudioFX post-effect is outside Media3 PCM"), color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}


@Composable
private fun StudioMixerTile(enabled: Boolean, durationMs: Long, preset: CrossfadePreset, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(tr("MIXER"), onClick, modifier) {
        CrossfadeGraph(durationMs, enabled, preset, Modifier.fillMaxSize())
    }
}


@Composable
private fun StudioDspPerformanceTile(onClick: () -> Unit, modifier: Modifier) {
    val snapshot by DspPerformanceMonitor.snapshot.collectAsStateWithLifecycle()
    StudioNamedTile(tr("DSP PERFORMANCE"), onClick, modifier) {
        val liveTint = visualEnvelope(MotionEffect.STUDIO_DSP_STATUS, listOf(if (snapshot.live) 1f else 0f))
        Box(Modifier.fillMaxSize()) {
            StudioDspLoadChart(snapshot.history, snapshot.live, Modifier.fillMaxSize())
            Text(
                if (snapshot.live) tr("LIVE") else tr("WAITING"),
                Modifier.align(Alignment.BottomEnd),
                color = androidx.compose.ui.graphics.lerp(Color.Gray, Color(0xFF3FC98A), liveTint.value[0]),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}


@Composable
private fun StudioNamedTile(title: String, onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall)
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                content()
            }
        }
    }
}


@Composable
private fun StudioDspLoadChart(history: FloatArray, live: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val limitY = size.height * 0.2f
        drawLine(Color(0x66FF3B30), Offset(0f, limitY), Offset(size.width, limitY), strokeWidth = 2f)
        if (!live || history.size < 2) return@Canvas
        val path = Path()
        history.forEachIndexed { index, value ->
            val x = size.width * index / (history.size - 1).coerceAtLeast(1)
            val y = size.height * (1f - value.coerceIn(0f, 1.2f) / 1.2f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, Color(0xFF3FC98A), style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}


@Composable
private fun MiniGlyphMatrix(frame: GlyphFrame, modifier: Modifier) {
    val brightness = visualEnvelope(MotionEffect.STUDIO_GLYPH, frame.brightness, riseMillis = 25, fallMillis = 60)
    Canvas(modifier) {
        val cell = minOf(size.width / frame.width, size.height / frame.height)
        val left = (size.width - frame.width * cell) / 2f
        val top = (size.height - frame.height * cell) / 2f
        val displayedBrightness = brightness.value
        frame.brightness.forEachIndexed { index, brightness ->
            val x = index % frame.width
            val y = index / frame.width
            val level = displayedBrightness.getOrElse(index) { brightness }.coerceIn(0f, 1f)
            drawCircle(Color.White.copy(alpha = .14f + level * .86f), cell * (.22f + level * .13f), Offset(left + (x + .5f) * cell, top + (y + .5f) * cell))
        }
    }
}

@Composable
private fun EqualizerMiniGraph(gains: List<Float>, preampDb: Float, enabled: Boolean, modifier: Modifier) {
    val displayed = visualEnvelope(MotionEffect.STUDIO_EQ, gains + preampDb)
    Canvas(modifier) {
        val values = displayed.value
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
        repeat(gains.size) { index ->
            val gain = values.getOrElse(index) { gains[index] }
            val x = (index + .5f) * columnWidth
            val endY = centerY - gain.coerceIn(-1f, 1f) * size.height * .27f
            drawLine(Color(0xFF565656), Offset(x, baseline), Offset(x, size.height * .16f), 1.dp.toPx())
            drawLine(barColor, Offset(x, baseline), Offset(x, endY), 4.dp.toPx())
            drawCircle(Color.White.copy(alpha = if (enabled) .95f else .45f), 2.5.dp.toPx(), Offset(x, endY))
        }
        val preampX = ((values.last() + 12f) / 18f).coerceIn(0f, 1f) * size.width
        drawCircle(NothingRed, 3.dp.toPx(), Offset(preampX, size.height * .9f))
    }
}

@Composable
private fun SpeedPitchDial(speed: Float, pitchSemitones: Int, modifier: Modifier) {
    val values = visualEnvelope(MotionEffect.STUDIO_NUMBERS, listOf(speed, pitchSemitones.toFloat()))
    Canvas(modifier) {
        val (visualSpeed, visualPitch) = values.value
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * .34f
        val topLeft = Offset(center.x - radius, center.y - radius)
        val diameter = Size(radius * 2f, radius * 2f)
        drawArc(Color(0xFF454545), 135f, 270f, false, topLeft, diameter, style = Stroke(4.dp.toPx()))
        drawArc(NothingRed, 135f, ((visualSpeed - .5f) / 1.5f).coerceIn(0f, 1f) * 270f, false, topLeft, diameter, style = Stroke(4.dp.toPx()))
        val pitchRadius = radius * .72f
        val pitchTopLeft = Offset(center.x - pitchRadius, center.y - pitchRadius)
        val pitchSize = Size(pitchRadius * 2f, pitchRadius * 2f)
        drawArc(Color(0xFF555555), 135f, 270f, false, pitchTopLeft, pitchSize, style = Stroke(3.dp.toPx()))
        drawArc(Color.White, 135f, ((visualPitch + 12f) / 24f).coerceIn(0f, 1f) * 270f, false, pitchTopLeft, pitchSize, style = Stroke(3.dp.toPx()))
        drawLine(Color.White, center, Offset(center.x, center.y - radius * .62f), strokeWidth = 3.dp.toPx())
        drawCircle(Color.White, 4.dp.toPx(), center)
    }
}

@Composable
private fun AudioLabMiniMonitor(metrics: AudioSignalMetrics, modifier: Modifier) {
    val available = metrics.available
    val displayed = visualEnvelope(MotionEffect.STUDIO_METER, listOf(
            meterLevel(metrics.leftPeakDbfs, available),
            meterLevel(metrics.rightPeakDbfs, available),
            meterLevel(metrics.shortTermLoudnessDbfs, available),
            meterLevel(metrics.truePeakDbtp, available),
    ), riseMillis = 20, fallMillis = 130)
    Canvas(modifier) {
        val rowHeight = size.height / 4.6f
        displayed.value.forEachIndexed { index, value ->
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

private fun meterLevel(value: Float, available: Boolean): Float = if (available && value.isFinite()) ((value + 60f) / 60f).coerceIn(0f, 1f) else 0f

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
