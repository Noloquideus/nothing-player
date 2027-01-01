package dev.noloquideus.nothingplayer.ui.motion

import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import dev.noloquideus.nothingplayer.progress.VisualizationFrameRate
import dev.noloquideus.nothingplayer.progress.VisualizationFramePacer
import kotlinx.coroutines.flow.collect
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/** UI-only frame sampler; stops ticking when settled and caps updates even with easing disabled. */
@Composable
internal fun visualEnvelope(
    effect: MotionEffect,
    target: List<Float>,
    riseMillis: Int? = null,
    fallMillis: Int? = null,
    epsilon: Float = .001f,
): State<List<Float>> {
    val motion = LocalMotionSettings.current
    val currentTarget = rememberUpdatedState(target)
    val fps = VisualizationFrameRate.normalize(motion.visualizationFps)
    val period = VisualizationFrameRate.periodNanos(fps)
    val enabled = motion.enabled(effect)
    val duration = motion.duration(effect)
    val easing = motion.tween<Float>(effect).easing
    val streamingEasing = motion.easing(effect, LinearEasing)
    val scale = duration.toFloat() / effect.defaultMillis.coerceAtLeast(1)
    val rise = riseMillis?.let { (it * scale).roundToInt() }
    val fall = fallMillis?.let { (it * scale).roundToInt() }
    return produceState(target, enabled, fps, duration, easing, streamingEasing, rise, fall, epsilon) {
        val pacer = VisualizationFramePacer(fps)
        snapshotFlow { currentTarget.value }.collect {
            var destination: List<Float>? = null
            var start = value
            var since = 0L
            var previous: Long? = null
            do {
                var now: Long
                do { now = withFrameNanos { it } } while (!pacer.accepts(now))
                val deltaNanos = previous?.let { (now - it).coerceAtLeast(1L) } ?: period
                previous = now
                val next = currentTarget.value
                if (next != destination) {
                    start = value
                    since = if (destination == null) now else now - deltaNanos
                    destination = next
                }
                value = if (!enabled || duration <= 0 || value.size != next.size) {
                    next
                } else if (rise != null && fall != null) {
                    // Streaming meters need asymmetric, non-overshooting attack/release
                    // rather than a tween that restarts on every incoming audio sample.
                    next.mapIndexed { i, sample ->
                        val old = value[i]
                        val delta = sample - old
                        val tau = if (delta > 0) rise else fall
                        if (!delta.isFinite() || abs(delta) <= epsilon || tau <= 0) sample
                        else {
                            val baseBlend = 1f - exp(-(deltaNanos / 1_000_000f) / tau)
                            val blend = streamingEasing.transform(baseBlend).coerceIn(.005f, 1f)
                            old + delta * blend
                        }
                    }
                } else {
                    val fraction = ((now - since) / 1_000_000f / duration).coerceIn(0f, 1f)
                    if (fraction >= 1f) next else {
                        val blend = easing.transform(fraction).coerceIn(0f, 1f)
                        next.mapIndexed { i, sample ->
                            val old = start[i]
                            val delta = sample - old
                            if (!delta.isFinite() || abs(delta) <= epsilon) sample else old + delta * blend
                        }
                    }
                }
            } while (value != currentTarget.value)
        }
    }
}
