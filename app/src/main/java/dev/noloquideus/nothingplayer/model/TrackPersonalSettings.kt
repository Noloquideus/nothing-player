package dev.noloquideus.nothingplayer.model

import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsCodec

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
    val equalizer = if (eqEnabled == null) null else EqualizerSettingsCodec.decode(eqGains).copy(
        enabled = eqEnabled,
        parametric = eqParametric ?: EqualizerSettingsCodec.decode(eqGains).parametric,
        preset = eqPreset?.let { runCatching { EqualizerPreset.valueOf(it) }.getOrNull() }
            ?: EqualizerSettingsCodec.decode(eqGains).preset,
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
