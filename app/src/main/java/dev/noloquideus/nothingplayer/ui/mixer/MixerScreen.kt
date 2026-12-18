package dev.noloquideus.nothingplayer.ui.mixer

import androidx.compose.foundation.layout.Arrangement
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
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MixerScreen(viewModel: PlayerViewModel, onBack: () -> Unit) {
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val durationSeconds = (playback.crossfadeDurationMs / 1_000f).coerceIn(1f, 12f)

    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome("MIXER", "CROSSFADE", onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Crossfade", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("${durationSeconds.toInt()} sec", color = NothingRed, fontWeight = FontWeight.SemiBold)
                        }
                        CrossfadeGraph(playback.crossfadeDurationMs, playback.crossfadeEnabled, Modifier.fillMaxWidth().height(170.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("0 sec", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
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
                            Text("1 s", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            Text("12 s", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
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
                            Text(if (playback.crossfadeEnabled) "Crossfade ON" else "Crossfade OFF", Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = Color.White)
                        }
                        Surface(
                            onClick = { /* Presets are intentionally inactive for now. */ },
                            enabled = false,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Text("Choose preset", Modifier.padding(horizontal = 16.dp, vertical = 10.dp), color = Color.White)
                        }
                    }
                }
                if (playback.crossfadeOverridden) {
                    Text(
                        "The current track uses its own crossfade setting.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
fun CrossfadeGraph(durationMs: Long, enabled: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val red = if (enabled) NothingRed else Color(0xFF686868)
        val green = if (enabled) Color(0xFF2BB47D) else Color(0xFF686868)
        val points = 40
        val redPath = Path()
        val whitePath = Path()
        repeat(points) { index ->
            val x = index.toFloat() / (points - 1) * size.width
            val progress = index.toFloat() / (points - 1)
            val angle = progress * (Math.PI.toFloat() / 2f)
            val fadeOut = cos(angle)
            val fadeIn = sin(angle)
            val redY = size.height * (.12f + (1f - fadeOut) * .76f)
            val greenY = size.height * (.88f - fadeIn * .76f)
            if (index == 0) { redPath.moveTo(x, redY); whitePath.moveTo(x, greenY) }
            else { redPath.lineTo(x, redY); whitePath.lineTo(x, greenY) }
        }
        repeat(3) { row ->
            val y = size.height * (.2f + row * .3f)
            drawLine(Color(0xFF343434), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        drawPath(redPath, red, style = Stroke(3.dp.toPx()))
        drawPath(whitePath, green, style = Stroke(3.dp.toPx()))
    }
}
