package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.glyph.LiveCoverBands
import dev.noloquideus.nothingplayer.settings.LiveCoverRepository
import dev.noloquideus.nothingplayer.settings.LiveCoverSettings
import dev.noloquideus.nothingplayer.settings.LiveCoverStyle
import dev.noloquideus.nothingplayer.settings.linkedTo
import dev.noloquideus.nothingplayer.progress.ProgressBarSettings
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** No second microphone or visualizer. The player and Glyph observe the same audio session. */
@Composable
internal fun LiveCover(
    analysis: StateFlow<AudioAnalysisFrame>,
    playing: Boolean,
    modifier: Modifier = Modifier,
    progress: ProgressBarSettings,
    visualFrame: State<ProgressVisualFrame>,
    artwork: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val repo = remember(context) { LiveCoverRepository(context) }
    val config by repo.settings.collectAsStateWithLifecycle(initialValue = LiveCoverSettings())
    val resolved = config.linkedTo(progress, NothingRed.toArgb())
    val shared = if (resolved.syncProgress) visualFrame else null
    val motion = LocalMotionSettings.current
    val active = playing && resolved.style != LiveCoverStyle.OFF && motion.enabled(MotionEffect.PLAYING_ARTWORK)
    val bands = if (active && shared == null) {
        val frame by analysis.collectAsStateWithLifecycle()
        frame.coverBands
    } else LiveCoverBands()
    LiveCoverSurface(resolved, bands, modifier, shared, artwork)
}

@Composable
private fun LiveCoverSurface(
    config: LiveCoverSettings,
    bands: LiveCoverBands,
    modifier: Modifier,
    shared: State<ProgressVisualFrame>?,
    artwork: @Composable BoxScope.() -> Unit,
) {
    val motion = LocalMotionSettings.current
    val active = motion.enabled(MotionEffect.PLAYING_ARTWORK) && config.style != LiveCoverStyle.OFF
    fun level(value: Float) = if (active && value.isFinite()) (value * config.sensitivity * 1.65f).coerceIn(0f, 1f) else 0f
    val duration = if (motion.powerSaving) 130 else (1000 / dev.noloquideus.nothingplayer.progress.VisualizationFrameRate.normalize(motion.visualizationFps)) * 2
    val bass = animateFloatAsState(level(bands.bass), tween(duration), label = "cover bass")
    val presence = animateFloatAsState(level(bands.presence), tween(duration + 20), label = "cover presence")
    val drums = animateFloatAsState(level(bands.percussion), tween(duration), label = "cover percussion")
    val accent = Color(config.color)
    fun levels(): LiveCoverBands = if (!active) LiveCoverBands() else
        shared?.value?.coverLevels(config.sensitivity) ?: LiveCoverBands(bass.value, presence.value, drums.value)
    Box(modifier.clip(RoundedCornerShape(18.dp))) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val b = levels().bass
            val zoom = if (config.style == LiveCoverStyle.PULSE || !config.lightingEnabled) b * .065f else b * .025f
            scaleX = 1f + zoom
            scaleY = 1f + zoom
        }, content = artwork)
        if (!active || !config.lightingEnabled) return@Box
        Canvas(Modifier.fillMaxSize()) {
            val (b, v, d) = levels()
            val energy = maxOf(b, v, d)
            if (energy <= .003f) return@Canvas
            val side = size.minDimension
            val radius = side * .5f
            // Darken only the outer edge, leaving the artwork recognizable.
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = energy * .42f)), center, radius * 1.3f))
            when (config.style) {
                LiveCoverStyle.PULSE -> {
                    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, accent.copy(alpha = b * .58f)), center, radius * 1.15f))
                    val inset = side * .012f
                    drawRoundRect(accent.copy(alpha = d * .8f), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * .075f), style = Stroke(side * (.007f + b * .013f)))
                    // Presence lights up the left and right rails separately from the kick.
                    for (i in 0 until 14) {
                        val y = side * (.14f + i * .055f)
                        val length = side * (.012f + v * .06f * (1f - kotlin.math.abs(i - 6.5f) / 8f))
                        for (x in listOf(side * .035f, size.width - side * .035f)) {
                            val end = if (x < center.x) x + length else x - length
                            drawLine(accent.copy(alpha = v * .85f), Offset(x, y), Offset(end, y), side * .006f, StrokeCap.Round)
                        }
                    }
                }
                LiveCoverStyle.HALO -> {
                    val r = radius * (.79f + b * .11f)
                    drawCircle(accent.copy(alpha = b * .16f), r, style = Stroke(side * .055f))
                    drawCircle(accent.copy(alpha = b * .85f), r, style = Stroke(side * .008f))
                    for (i in 0 until 48) {
                        val angle = (i * 2 * PI / 48).toFloat()
                        val unit = Offset(cos(angle), sin(angle))
                        val wave = .45f + .55f * kotlin.math.abs(sin(angle * 3f + v * 3f))
                        val length = side * (.012f + v * .045f * wave + d * .025f)
                        drawLine(accent.copy(alpha = (v * .65f + d * .35f).coerceIn(0f, 1f)), center + unit * r, center + unit * (r + length),
                            side * .006f, StrokeCap.Round)
                    }
                }
                LiveCoverStyle.MATRIX -> {
                    // Dot matrix follows the Glyph visual language; perimeter only.
                    val count = 19
                    val spacing = side * .047f
                    val start = center - Offset(spacing * (count - 1) / 2f, spacing * (count - 1) / 2f)
                    for (row in 0 until count) for (col in 0 until count) {
                        val edge = minOf(row, col, count - 1 - row, count - 1 - col)
                        if (edge > 2) continue
                        val corner = minOf(row, count - 1 - row) < 4 && minOf(col, count - 1 - col) < 4
                        val intensity = if (corner) d else if (row < 3 || row > count - 4) b else v
                        val alpha = intensity * (1f - edge * .28f)
                        if (alpha > .01f) drawCircle(accent.copy(alpha = alpha), spacing * (.12f + intensity * .23f),
                            start + Offset(col * spacing, row * spacing))
                    }
                }
                LiveCoverStyle.OFF -> Unit
            }
        }
    }
}

@Composable
internal fun LiveCoverPreview(config: LiveCoverSettings, modifier: Modifier = Modifier, shared: State<ProgressVisualFrame>? = null) {
    val motion = LocalMotionSettings.current
    val active = shared == null && motion.enabled(MotionEffect.PLAYING_ARTWORK) && config.style != LiveCoverStyle.OFF
    val bands by produceState(LiveCoverBands(), active, motion.powerSaving) {
        if (!active) { value = LiveCoverBands(); return@produceState }
        var t = 0f
        val interval = if (motion.powerSaving) 130L else 60L
        while (true) {
            val beat = ((cos(t * 2 * PI / .58).toFloat() + 1f) / 2f)
            value = LiveCoverBands(beat * beat * .8f, .34f + sin(t * 3f) * .23f, beat * beat * beat * .75f)
            delay(interval)
            t = (t + interval / 1000f) % 120f
        }
    }
    LiveCoverSurface(config, bands, modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF15151A)), shared) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension * .34f
            drawRect(Brush.linearGradient(listOf(Color(0xFF111116), Color(0xFF36303D), Color(0xFF101118))))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFD8B6A6), Color(0xFF8F4553), Color(0xFF21151E)), center, r), r)
            for (i in 0..8) {
                drawCircle(Color(0xFF1E141A).copy(alpha = .46f), radius = r * (.22f + i * .08f), style = Stroke(size.minDimension * .008f))
            }
            drawCircle(Color(0xFFF4D8C1), r * .105f)
            drawCircle(Color(0xFF1B1517), r * .035f)
        }
    }
}
