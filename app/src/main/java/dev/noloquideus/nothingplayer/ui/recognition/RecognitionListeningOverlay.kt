package dev.noloquideus.nothingplayer.ui.recognition

import androidx.compose.animation.core.animateFloatAsState
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt
import dev.noloquideus.nothingplayer.settings.tr

@Composable
fun RecognitionListeningOverlay(
    isListening: Boolean,
    progress: Float,
    levels: List<Float>,
    onCancel: () -> Unit,
) {
    val motion = LocalMotionSettings.current
    val progressEffect = MotionEffect.RECOGNITION_PROGRESS
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = motion.tween(progressEffect, 120),
        label = "recognition-progress",
    )
    FullScreenOverlay(
        title = if (isListening) tr("LISTENING") else tr("MATCHING"),
        subtitle = "SHAZAM / NOTHING PLAYER",
        onDismiss = onCancel,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(9.dp)) { drawCircle(NothingRed) }
            Text(
                if (isListening) "  MICROPHONE LIVE" else "  ANALYZING FINGERPRINT",
                color = NothingRed,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (isListening) tr("%02d SEC").format(ceil((1f - progress) * 12f).toInt().coerceIn(0, 12)) else tr("ONLINE"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
            )
        }

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight).coerceAtMost(350.dp)
                RecognitionMatrix(Modifier.size(side), levels, smoothProgress, isListening)
            }
        }

        Column(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (isListening) tr("LISTENING TO MUSIC") else tr("LOOKING FOR A MATCH"),
                color = NothingWhite,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                if (isListening) tr("Hold the phone closer to the sound source") else tr("Comparing the fingerprint with the selected sources"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            if (isListening) {
                LinearProgressIndicator(
                    progress = { smoothProgress },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = NothingRed,
                    trackColor = NothingSurfaceHigh,
                    strokeCap = StrokeCap.Round,
                )
            } else if (motion.enabled(progressEffect)) {
                CircularProgressIndicator(color = NothingRed, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
            }
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(tr("CANCEL")) }
        }
    }
}

@Composable
private fun RecognitionMatrix(modifier: Modifier, levels: List<Float>, progress: Float, isListening: Boolean) {
    Canvas(modifier) {
        val side = minOf(size.width, size.height)
        val step = side / 16f
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = step * 6.85f
        drawCircle(NothingSurfaceHigh, radius + step * 0.6f, center, style = Stroke(step * 0.14f))
        drawArc(
            color = NothingRed,
            startAngle = -90f,
            sweepAngle = if (isListening) progress * 360f else 360f,
            useCenter = false,
            topLeft = Offset(center.x - radius - step * 0.6f, center.y - radius - step * 0.6f),
            size = Size((radius + step * 0.6f) * 2f, (radius + step * 0.6f) * 2f),
            style = Stroke(width = step * 0.14f, cap = StrokeCap.Round),
        )
        for (column in 0 until 13) {
            val signal = levels.getOrElse(column) { 0.06f }.coerceIn(0f, 1f)
            val waveHeight = 0.75f + signal * 5.3f
            for (row in 0 until 13) {
                val dx = column - 6f
                val dy = row - 6f
                if (sqrt(dx * dx + dy * dy) > 6.1f) continue
                val lit = abs(dy) <= waveHeight && isListening
                val dotColor = when {
                    lit && column in 5..7 -> NothingRed
                    lit -> NothingWhite
                    !isListening && abs(dx) <= 1f && abs(dy) <= 1f -> NothingRed
                    else -> Color(0xFF393939)
                }
                drawCircle(
                    color = dotColor,
                    radius = step * if (lit) 0.27f else 0.22f,
                    center = Offset(center.x + dx * step, center.y + dy * step),
                )
            }
        }
    }
}
