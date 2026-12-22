package dev.noloquideus.nothingplayer.ui.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlin.math.abs
import kotlin.math.exp

/** UI-only envelope. A single worker per visible chart stops ticking when settled. */
@Composable
internal fun visualEnvelope(
    target: List<Float>,
    riseMillis: Int = 75,
    fallMillis: Int = 75,
    epsilon: Float = .001f,
): State<List<Float>> {
    val motion = LocalMotionSettings.current
    val currentTarget = rememberUpdatedState(target)
    val tick = (1000L + motion.visualizationFps.coerceIn(15, 60) - 1) / motion.visualizationFps.coerceIn(15, 60)
    val rise = motion.duration(riseMillis)
    val fall = motion.duration(fallMillis)
    return produceState(target, motion.enabled, tick, rise, fall, epsilon) {
        snapshotFlow { currentTarget.value }.collect {
            do {
                val next = currentTarget.value
                if (!motion.enabled || value.size != next.size) {
                    value = next
                    delay(tick)
                    continue
                }
                value = next.mapIndexed { i, sample ->
                    val old = value[i]
                    val delta = sample - old
                    val tau = if (delta > 0) rise else fall
                    if (!delta.isFinite() || abs(delta) <= epsilon || tau <= 0) sample
                    else old + delta * (1f - exp(-tick.toFloat() / tau))
                }
                delay(tick)
            } while (value != currentTarget.value)
        }
    }
}
