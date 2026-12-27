package dev.noloquideus.nothingplayer.connect

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.connect.ConnectPlayback
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import kotlin.math.*

@Composable
internal fun ConnectCard(number: String, title: String, subtitle: String = "", modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(22.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = .55f))) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(number, color = colors.primary, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelLarge)
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            content()
        }
    }
}

@Composable
internal fun ConnectPill(text: String, active: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(50), color = if (active) colors.primary.copy(alpha = .12f) else colors.onSurface.copy(alpha = .06f),
        border = BorderStroke(1.dp, (if (active) colors.primary else colors.outline).copy(alpha = .45f))) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Canvas(Modifier.size(7.dp)) { drawCircle(if (active) colors.primary else colors.onSurfaceVariant) }
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun ConnectHero(title: String, subtitle: String, status: String, active: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = .6f))) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("NOTHING / CONNECT", color = colors.primary, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelMedium)
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                ConnectPill(status, active)
            }
            val motion = LocalMotionSettings.current
            val animated = active && !motion.powerSaving && motion.enabled(MotionEffect.PLAYING_ARTWORK)
            val pulse = if (animated) rememberInfiniteTransition(label = "Connect pulse").animateFloat(
                initialValue = 0f, targetValue = 1f, animationSpec = infiniteRepeatable(
                    tween((motion.duration(MotionEffect.PLAYING_ARTWORK) * 4).coerceAtLeast(400), easing = LinearEasing),
                    RepeatMode.Restart), label = "Room signal") else null
            Canvas(Modifier.size(92.dp)) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2, size.height / 2)
                for (ring in 1..3) {
                    val radius = r * ring / 3.2f
                    val count = ring * 14
                    repeat(count) { i ->
                        val angle = 2 * PI * i / count
                        val pos = center + Offset((cos(angle)*radius).toFloat(), (sin(angle)*radius).toFloat())
                        drawCircle(colors.onSurface.copy(alpha = if (ring == 3) .15f else .30f), 1.4.dp.toPx(), pos)
                    }
                }
                val nodes = listOf(Offset(-.72f,-.48f), Offset(.76f,-.38f), Offset(.24f,.83f))
                nodes.forEach { node ->
                    val point = center + node*r
                    drawLine(colors.primary.copy(alpha = .55f), center, point, 1.4.dp.toPx(), StrokeCap.Round)
                    drawCircle(colors.primary.copy(alpha = .16f), 8.dp.toPx(), point)
                    drawCircle(colors.primary, 4.dp.toPx(), point)
                }
                pulse?.value?.let { phase ->
                    drawCircle(colors.primary.copy(alpha = .4f * (1f - phase)), (10.dp + 13.dp * phase).toPx(), center, style = Stroke(1.5.dp.toPx()))
                }
                drawCircle(colors.primary, 10.dp.toPx(), center, style = Stroke(1.7.dp.toPx()))
                drawCircle(colors.primary, 4.dp.toPx(), center)
            }
        }
    }
}

@Composable
internal fun ConnectMetric(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, color = colors.onSurface.copy(alpha = .045f), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Text(value, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun ConnectNowPlaying(playback: ConnectPlayback, idleLabel: String, playingLabel: String, pausedLabel: String) {
    val colors = MaterialTheme.colorScheme
    val track = playback.track
    Surface(Modifier.fillMaxWidth(), color = colors.onSurface.copy(alpha = .05f), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 390.dp
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Canvas(Modifier.size(46.dp).background(colors.primary.copy(alpha = .10f), RoundedCornerShape(12.dp))) {
                        val heights = listOf(.34f,.65f,.85f,.48f,.65f,.28f)
                        heights.forEachIndexed { index, height ->
                            val x = size.width * (.22f + index * .112f)
                            val h = size.height * height * .64f
                            drawLine(colors.primary, Offset(x,size.height/2-h/2), Offset(x,size.height/2+h/2), 3.dp.toPx(), StrokeCap.Round)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(track?.title ?: idleLabel, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (track != null) Text(track.artist, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (track != null && compact) ConnectPill(if(playback.playing) playingLabel else pausedLabel, playback.playing)
                    }
                    if (track != null && !compact) ConnectPill(if(playback.playing) playingLabel else pausedLabel, playback.playing)
                }
            }
            if (track != null && track.durationMs > 0) {
                val progress = (playback.positionMs.toFloat() / track.durationMs).coerceIn(0f,1f)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(connectTime(playback.positionMs), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    Text(connectTime(track.durationMs), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

internal fun connectTime(ms: Long): String {
    val sec = (ms.coerceAtLeast(0) / 1000)
    return "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"
}

@Composable
internal fun ConnectTrackTile(title: String, artist: String, format: String, duration: Long, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), color = if (checked) colors.primary.copy(alpha=.08f) else colors.surface,
        shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, if(checked) colors.primary.copy(alpha=.65f) else colors.outline.copy(alpha=.28f))) {
        Row(Modifier.padding(end=12.dp), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Checkbox(checked, onChecked)
            Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(title, maxLines=2, overflow=TextOverflow.Ellipsis, style=MaterialTheme.typography.bodyLarge)
                Text(artist, maxLines=1, overflow=TextOverflow.Ellipsis, color=colors.onSurfaceVariant, style=MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment=Alignment.End) {
                Text(format.uppercase(), color=colors.primary, fontFamily=FontFamily.Monospace, style=MaterialTheme.typography.labelMedium)
                Text(connectTime(duration), color=colors.onSurfaceVariant, style=MaterialTheme.typography.labelSmall)
            }
        }
    }
}
