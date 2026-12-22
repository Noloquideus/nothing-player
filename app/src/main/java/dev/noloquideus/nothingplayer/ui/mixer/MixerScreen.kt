package dev.noloquideus.nothingplayer.ui.mixer

import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.visualEnvelope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.playback.CrossfadePreset
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import kotlin.math.cos
import kotlin.math.sin
import dev.noloquideus.nothingplayer.settings.tr

@Composable
fun MixerScreen(viewModel: PlayerViewModel, onBack: () -> Unit) {
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val durationSeconds = (playback.crossfadeDurationMs / 1_000f).coerceIn(1f, 12f)

    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr("MIXER"), tr("CROSSFADE"), onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Crossfade"), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            Text("${durationSeconds.toInt()} sec", color = NothingRed, fontWeight = FontWeight.SemiBold)
                        }
                        CrossfadeGraph(playback.crossfadeDurationMs, playback.crossfadeEnabled, playback.crossfadePreset, Modifier.fillMaxWidth().height(170.dp), playback.crossfadeProgress)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("0 sec"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            Text("${durationSeconds.toInt()} sec", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                        Slider(
                            value = durationSeconds,
                            onValueChange = { viewModel.setCrossfadeDuration(it.toInt()) },
                            valueRange = 1f..12f,
                            steps = 10,
                            enabled = !playback.crossfadeOverridden,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("1 s"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            Text(tr("12 s"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = { viewModel.setCrossfadeEnabled(!playback.crossfadeEnabled) },
                            enabled = !playback.crossfadeOverridden,
                            color = if (playback.crossfadeEnabled) NothingRed else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (playback.crossfadeEnabled) tr("Crossfade ON") else tr("Crossfade OFF"), Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.onSurface)
                        }
                        var presetMenu by remember { mutableStateOf(false) }
                        Box {
                            Surface(onClick = { presetMenu = true }, color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(18.dp)) {
                                Text(playback.crossfadePreset.title, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.onSurface)
                            }
                            DropdownMenu(expanded = presetMenu, onDismissRequest = { presetMenu = false }) {
                                CrossfadePreset.entries.forEach { preset ->
                                    DropdownMenuItem(
                                        text = { Text(preset.title) },
                                        onClick = { viewModel.setCrossfadePreset(preset); presetMenu = false },
                                    )
                                }
                            }
                        }
                    }
                }
                if (playback.crossfadeOverridden) {
                    Text(
                        tr("The current track uses its own crossfade setting."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
fun CrossfadeGraph(durationMs: Long, enabled: Boolean, preset: CrossfadePreset = CrossfadePreset.EQUAL_POWER, modifier: Modifier, liveProgress: Float? = null, accent: Color = NothingRed) {
    val points = 40
    val gains = remember(preset) {
        List(points * 2) { sample ->
            val progress = (sample / 2).toFloat() / (points - 1)
            val curve = when (preset) {
                CrossfadePreset.EQUAL_POWER, CrossfadePreset.LINEAR -> progress
                CrossfadePreset.SMOOTH -> progress * progress * (3f - 2f * progress)
                CrossfadePreset.LONG_BLEND -> progress * progress * progress * (progress * (progress * 6f - 15f) + 10f)
                CrossfadePreset.QUICK_CUT -> ((progress - .65f) / .35f).coerceIn(0f, 1f)
            }
            if (sample % 2 == 0) {
                if (preset == CrossfadePreset.EQUAL_POWER) cos(progress * (Math.PI.toFloat() / 2f)) else 1f - curve
            } else {
                if (preset == CrossfadePreset.EQUAL_POWER) sin(progress * (Math.PI.toFloat() / 2f)) else curve
            }
        }
    }
    val displayed = visualEnvelope(MotionEffect.STUDIO_CROSSFADE, gains)
    val phase = visualEnvelope(MotionEffect.STUDIO_CROSSFADE, listOf(liveProgress ?: 0f), riseMillis = 80, fallMillis = 35)
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier) {
        val red = if (enabled) accent else scheme.onSurfaceVariant
        val green = if (enabled) Color(0xFF2BB47D) else scheme.onSurfaceVariant
        val redPath = Path()
        val whitePath = Path()
        repeat(points) { index ->
            val x = index.toFloat() / (points - 1) * size.width
            val fadeOut = displayed.value[index * 2]
            val fadeIn = displayed.value[index * 2 + 1]
            val redY = size.height * (.12f + (1f - fadeOut) * .76f)
            val greenY = size.height * (.88f - fadeIn * .76f)
            if (index == 0) { redPath.moveTo(x, redY); whitePath.moveTo(x, greenY) }
            else { redPath.lineTo(x, redY); whitePath.lineTo(x, greenY) }
        }
        repeat(3) { row ->
            val y = size.height * (.2f + row * .3f)
            drawLine(scheme.outlineVariant, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        drawPath(redPath, red, style = Stroke(3.dp.toPx()))
        drawPath(whitePath, green, style = Stroke(3.dp.toPx()))
        if (liveProgress != null) {
            val x = phase.value[0].coerceIn(0f, 1f) * size.width
            drawLine(scheme.onSurface, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
            drawCircle(scheme.onSurface, 4.dp.toPx(), Offset(x, size.height / 2f))
        }
    }
}
