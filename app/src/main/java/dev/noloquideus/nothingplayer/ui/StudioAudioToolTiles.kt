package dev.noloquideus.nothingplayer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.playback.PlaybackRuntime
import dev.noloquideus.nothingplayer.playback.PureAudioPhase
import dev.noloquideus.nothingplayer.playback.PureAudioState
import dev.noloquideus.nothingplayer.playback.SignalPathTracker
import dev.noloquideus.nothingplayer.playback.SmartGainMode
import dev.noloquideus.nothingplayer.playback.SmartGainSource
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.theme.DesignTile
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

/** Same instrument-panel layout as EQ, Audio Lab and Acoustic Lab. */
@Composable
internal fun StudioSmartGainTile(playback: PlaybackConnection, runtime: PlaybackRuntime, playing: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val settings by playback.smartGainPreferences.settings.collectAsStateWithLifecycle()
    val result by playback.smartGainResult.collectAsStateWithLifecycle()
    val live by runtime.smartGainLive.collectAsStateWithLifecycle()
    val enabled = settings.mode != SmartGainMode.OFF
    val measured = result.measuredLufs?.takeIf { enabled && it.isFinite() }
    val active = enabled && playing && live.available
    val gain = if (active) live.currentGainDb else result.appliedDb
    StudioNamedTile(DesignTile.STUDIO_SMART_GAIN, tr("SMART GAIN"), onClick, modifier) {
        val accent = LocalStudioAccent.current
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.fillMaxWidth().weight(1f)) {
                val w = size.width
                val h = size.height
                val left = w * .07f
                val right = w * .93f
                fun x(lufs: Float) = left + (right - left) * ((lufs + 40f) / 40f).coerceIn(0f, 1f)
                val target = x(settings.targetLufs)
                val railH = (h * .16f).coerceAtMost(12.dp.toPx()).coerceAtLeast(1f)
                listOf(.34f, .68f).forEach { row ->
                    drawRoundRect(muted.copy(alpha = .14f), Offset(left, h * row - railH / 2f), Size(right-left, railH), CornerRadius(railH/2f))
                }
                measured?.let { lufs ->
                    val original = x(lufs)
                    val adjusted = x(lufs + gain)
                    drawRoundRect(muted.copy(alpha = .78f), Offset(left, h * .34f - railH / 2f), Size((original-left).coerceAtLeast(0f), railH), CornerRadius(railH/2f))
                    drawRoundRect(accent, Offset(left, h * .68f - railH / 2f), Size((adjusted-left).coerceAtLeast(0f), railH), CornerRadius(railH/2f))
                }
                drawLine(if (enabled) accent else muted.copy(alpha = .65f), Offset(target, h*.14f), Offset(target, h*.86f), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                for (i in 0..8) {
                    val tick = left + (right-left)*i/8f
                    drawLine(muted.copy(alpha=.36f), Offset(tick,h*.91f), Offset(tick,h*.97f), 1.dp.toPx())
                }
            }
            StudioInstrumentFooter(
                tr(when {
                    !enabled -> "OFF"
                    active && live.guarding -> "GUARD"
                    active -> "LIVE"
                    measured == null || result.source == SmartGainSource.UNMEASURED -> "WAITING"
                    else -> "PLAN"
                }),
                if (measured == null && !active) "${settings.targetLufs.toInt()} LUFS" else String.format(Locale.US, "%+.1f dB", gain),
                if (enabled && (measured != null || active)) accent else muted,
            )
        }
    }
}

@Composable
internal fun StudioBattleTile(onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(DesignTile.STUDIO_DSP_BATTLE, tr("DSP BATTLE"), onClick, modifier) {
        val accent = LocalStudioAccent.current
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Symbolic A/B comparison, not a purported measurement of any unprepared excerpt.
            listOf("A" to muted, "B" to accent).forEachIndexed { index, (label, color) ->
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label, color = color, style = MaterialTheme.typography.labelSmall)
                    Canvas(Modifier.weight(1f).fillMaxSize()) {
                        val base = size.height / 2f
                        drawLine(muted.copy(alpha = .18f), Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
                        val bars = if (index == 0) listOf(.28f,.47f,.72f,.41f,.59f,.86f,.52f,.35f,.48f) else listOf(.42f,.67f,.90f,.53f,.45f,.68f,.36f,.25f,.40f)
                        val step = size.width / bars.size
                        bars.forEachIndexed { i, level ->
                            val x = step * (i + .5f)
                            val half = base * .84f * level
                            drawLine(color.copy(alpha = .88f), Offset(x, base-half), Offset(x, base+half), (step * .42f).coerceAtLeast(1f), StrokeCap.Round)
                        }
                    }
                }
            }
            StudioInstrumentFooter("A/B", "ABX", accent)
        }
    }
}

@Composable
internal fun StudioSignalPathTile(runtime: PlaybackRuntime, onClick: () -> Unit, modifier: Modifier) {
    var snapshot by remember(runtime) { mutableStateOf(SignalPathTracker.snapshot(runtime)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(runtime, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                snapshot = SignalPathTracker.snapshot(runtime)
                delay(1_000L)
            }
        }
    }
    StudioNamedTile(DesignTile.STUDIO_SIGNAL_PATH, tr("SIGNAL PATH"), onClick, modifier) {
        val accent = LocalStudioAccent.current
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val observed = listOf(snapshot.source != null, snapshot.sinkInput != null, snapshot.activeEngine != null || snapshot.pureAudioBypassed, snapshot.output != null && snapshot.outputRoutes.isNotEmpty())
        val active = observed.map { it && snapshot.playing }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.fillMaxWidth().weight(1f)) {
                val distance = size.width * .76f / 3f
                val startX = size.width * .12f
                val y = size.height * .5f
                val radius = minOf(distance * .27f, size.height * .17f).coerceAtLeast(1f)
                repeat(3) { i ->
                    val x1 = startX + i * distance + radius
                    val x2 = startX + (i+1) * distance - radius
                    drawLine(if (active[i] && active[i+1]) accent else muted.copy(alpha=.30f), Offset(x1,y), Offset(x2,y), 1.5.dp.toPx(), StrokeCap.Round)
                }
                repeat(4) { i ->
                    val center = Offset(startX + i*distance, y)
                    val color = if (active[i]) accent else muted.copy(alpha = .44f)
                    drawCircle(color.copy(alpha = if (active[i]) .18f else .08f), radius, center)
                    drawCircle(color, radius, center, style = Stroke(1.5.dp.toPx()))
                    if (observed[i]) drawCircle(color, radius*.32f, center)
                }
            }
            val rate = snapshot.output?.rate?.takeIf { it > 0 && snapshot.playing }?.let { studioRate(it) }.orEmpty()
            StudioInstrumentFooter(tr(if (snapshot.playing) "LIVE" else if (snapshot.playerReady) "PAUSED" else "WAITING"), rate.ifBlank { "PCM" }, if (snapshot.playing) accent else muted)
        }
    }
}

@Composable
internal fun StudioPureAudioTile(onClick: () -> Unit, modifier: Modifier) {
    val state by PureAudioState.status.collectAsStateWithLifecycle()
    val configured = state.phase == PureAudioPhase.TRACK_CONFIGURED
    val accepted = state.phase == PureAudioPhase.REQUEST_ACCEPTED || configured
    StudioNamedTile(DesignTile.STUDIO_PURE_AUDIO, tr("PURE AUDIO"), onClick, modifier) {
        val accent = LocalStudioAccent.current
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.fillMaxWidth().weight(1f)) {
                val w = size.width
                val h = size.height
                val y = h*.39f
                val centerBottom = h*.78f
                val start = Offset(w*.13f,y)
                val end = Offset(w*.87f,y)
                val radius = minOf(w*.09f,h*.12f).coerceAtLeast(1f)
                val direct = if (accepted) accent else muted.copy(alpha=.38f)
                val processed = if (accepted) muted.copy(alpha=.26f) else muted.copy(alpha=.72f)
                drawLine(direct, Offset(start.x+radius,start.y), Offset(end.x-radius,end.y), 2.dp.toPx(), StrokeCap.Round)
                val branch = Path().apply { moveTo(start.x,y+radius); lineTo(start.x,centerBottom); lineTo(end.x,centerBottom); lineTo(end.x,y+radius) }
                drawPath(branch, processed, style=Stroke(1.4.dp.toPx(), cap=StrokeCap.Round, pathEffect=PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(),3.dp.toPx()))))
                val processor = Offset(w*.5f,centerBottom)
                drawRoundRect(processed.copy(alpha=.2f), Offset(processor.x-radius,processor.y-radius), Size(radius*2,radius*2), CornerRadius(radius*.3f))
                drawRoundRect(processed, Offset(processor.x-radius,processor.y-radius), Size(radius*2,radius*2), CornerRadius(radius*.3f), style=Stroke(1.dp.toPx()))
                drawCircle(direct, radius, start, style=Stroke(1.5.dp.toPx()))
                drawCircle(direct, radius*.38f, start)
                // Configured does not prove a USB route; fill output only when Android reports it.
                drawCircle(if (configured && state.routeName != null) accent else direct, radius, end, style=Stroke(1.5.dp.toPx()))
                if (configured && state.routeName != null) drawCircle(accent, radius*.38f, end)
            }
            val label = when (state.phase) {
                PureAudioPhase.OFF -> tr("OFF")
                PureAudioPhase.WAITING -> tr("WAITING")
                PureAudioPhase.UNSUPPORTED -> tr("UNSUPPORTED")
                PureAudioPhase.REQUEST_ACCEPTED -> tr("ACCEPTED")
                PureAudioPhase.TRACK_CONFIGURED -> tr("CONFIGURED")
            }
            StudioInstrumentFooter(label, if (configured && state.sampleRate > 0) studioRate(state.sampleRate) else "USB", if (configured) accent else muted)
        }
    }
}

@Composable
private fun StudioInstrumentFooter(left: String, right: String, tint: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(left, Modifier.weight(1f), color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(right, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun studioRate(rate: Int): String = if (rate % 1000 == 0) "${rate / 1000} kHz" else String.format(Locale.US, "%.1f kHz", rate / 1000f)
