package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.glyph.LiveCoverBands
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressReactionMode
import dev.noloquideus.nothingplayer.progress.ProgressSignal
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest

/** Both renderers read this exact interpolated frame, including the same accent envelope. */
class ProgressVisualFrame(
    val levels: FloatArray = FloatArray(ProgressSignal.COUNT),
    val bands: LiveCoverBands = LiveCoverBands(),
) {
    internal fun coverLevels(intensity: Float): LiveCoverBands {
        val energy = if (levels.isEmpty()) 0f else levels.sumOf {
            ProgressSignal.adjustIntensity(it, intensity).toDouble()
        }.toFloat() / levels.size
        // Preserve the character of each frequency range while locking the
        // overall visual envelope to the same amplitudes as the progress bar.
        fun mix(band: Float) = (energy * (.55f + band.coerceIn(0f, 1f) * .75f)).coerceIn(0f, 1f)
        return LiveCoverBands(mix(bands.bass), mix(bands.presence), mix(bands.percussion))
    }
}

internal fun isReactiveProgress(style: ProgressBarStyle, mode: ProgressReactionMode) =
    mode != ProgressReactionMode.OFF && style in listOf(ProgressBarStyle.WAVEFORM, ProgressBarStyle.EQUALIZER, ProgressBarStyle.RADIAL)

@Composable
internal fun rememberProgressVisual(
    trackKey: String?,
    style: ProgressBarStyle,
    reaction: ProgressReactionMode,
    playing: Boolean,
    analysis: StateFlow<AudioAnalysisFrame>?,
): State<ProgressVisualFrame> {
    val reactive = isReactiveProgress(style, reaction)
    val live = remember(trackKey, style, playing, reactive, analysis) { mutableStateOf(ProgressVisualFrame()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (reactive && playing && analysis != null) {
        LaunchedEffect(live, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    analysis.collectLatest { frame ->
                        val levels = ProgressSignal.levels(style, frame)
                        val from = live.value
                        val to = frame.coverBands
                        if (!from.levels.contentEquals(levels) || from.bands != to) {
                            animate(0f, 1f, animationSpec = tween(85, easing = LinearEasing)) { f, _ ->
                                fun lerp(a: Float, b: Float) = a + (b - a) * f
                                live.value = ProgressVisualFrame(
                                    FloatArray(levels.size) { i -> lerp(from.levels[i], levels[i]) },
                                    LiveCoverBands(lerp(from.bands.bass, to.bass), lerp(from.bands.presence, to.presence), lerp(from.bands.percussion, to.percussion)),
                                )
                            }
                        }
                    }
                } finally {
                    live.value = ProgressVisualFrame()
                }
            }
        }
    }
    return live
}
