package dev.noloquideus.nothingplayer.model

import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings

data class TrackPersonalSettings(
    val glyphMode: String? = null,
    val glyphCustomPresetId: String? = null,
    val glyphIntensity: Float? = null,
    val equalizer: EqualizerSettings? = null,
    val crossfadeEnabled: Boolean? = null,
    val crossfadeDurationMs: Long? = null,
    val progressSegmentStyle: String? = null,
    val progressBarStyle: String? = null,
)

fun Track.personalSettings(): TrackPersonalSettings {
    val equalizer = if (eqEnabled == null) null else EqualizerSettings(
        enabled = eqEnabled,
        parametric = eqParametric ?: false,
        preset = eqPreset?.let { runCatching { EqualizerPreset.valueOf(it) }.getOrNull() } ?: EqualizerPreset.CUSTOM,
        gains = eqGains?.split(',')?.mapNotNull { it.toFloatOrNull()?.coerceIn(-1f, 1f) }
            ?.takeIf { it.size == 10 } ?: List(10) { 0f },
    )
    return TrackPersonalSettings(
        glyphMode = glyphMode,
        glyphCustomPresetId = glyphCustomPresetId,
        glyphIntensity = glyphIntensity,
        equalizer = equalizer,
        crossfadeEnabled = crossfadeEnabled,
        crossfadeDurationMs = crossfadeDurationMs,
        progressSegmentStyle = progressSegmentStyle,
        progressBarStyle = progressBarStyle,
    )
}
