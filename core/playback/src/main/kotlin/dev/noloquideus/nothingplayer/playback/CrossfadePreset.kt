package dev.noloquideus.nothingplayer.playback

import kotlin.math.cos
import kotlin.math.sin

enum class CrossfadePreset(val title: String) {
    EQUAL_POWER("Equal power"),
    LINEAR("Linear"),
    SMOOTH("Smooth"),
    LONG_BLEND("Long blend"),
    QUICK_CUT("Quick cut"),
}

fun crossfadeGains(preset: CrossfadePreset, progress: Float): Triple<Float, Float, Float> {
        val p = progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
        if(p<=0f)return Triple(1f,0f,1f)
        if(p>=1f)return Triple(0f,1f,1f)
        return when (preset) {
            CrossfadePreset.EQUAL_POWER -> {
                val angle = p * (Math.PI.toFloat() / 2f)
                val outgoing = cos(angle).coerceIn(0f,1f)
                val incoming = sin(angle).coerceIn(0f,1f)
                Triple(outgoing, incoming, 1f / (outgoing + incoming).coerceAtLeast(1f))
            }
            CrossfadePreset.LINEAR -> Triple(1f - p, p, 1f)
            CrossfadePreset.SMOOTH -> {
                val smooth = p * p * (3f - 2f * p)
                Triple(1f - smooth, smooth, 1f)
            }
            CrossfadePreset.LONG_BLEND -> {
                val smooth = p * p * p * (p * (p * 6f - 15f) + 10f)
                Triple(1f - smooth, smooth, 1f - .08f * 4f * p * (1f - p))
            }
            CrossfadePreset.QUICK_CUT -> {
                val cut = ((p - .65f) / .35f).coerceIn(0f, 1f)
                Triple(1f - cut, if (p < .65f) 0f else (p - .65f) / .35f, 1f)
            }
        }
    }
