package dev.noloquideus.nothingplayer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.settings.*
import dev.noloquideus.nothingplayer.ui.components.LiveCoverPreview
import dev.noloquideus.nothingplayer.ui.components.StyledProgressBar
import dev.noloquideus.nothingplayer.ui.components.rememberProgressVisual
import dev.noloquideus.nothingplayer.progress.*
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.glyph.LiveCoverBands
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.PI
import dev.noloquideus.nothingplayer.ui.components.RgbColorField
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import kotlinx.coroutines.launch

@Composable
internal fun LiveCoverSettingsPage(progressRepo: ProgressBarSettingsRepository, progress: ProgressBarSettings) {
    val context = LocalContext.current.applicationContext
    val repo = remember(context) { LiveCoverRepository(context) }
    val config by repo.settings.collectAsStateWithLifecycle(initialValue = LiveCoverSettings())
    val scope = rememberCoroutineScope()
    val effective = config.linkedTo(progress, NothingRed.toArgb())
    var sensitivity by remember(effective.sensitivity, config.syncProgress) { mutableFloatStateOf(effective.sensitivity) }
    var reset by remember { mutableStateOf(false) }
    val preview = effective.copy(sensitivity = sensitivity)
    val previewProgress = if (config.syncProgress) progress.copy(intensity = sensitivity) else progress
    val demo = remember { MutableStateFlow(AudioAnalysisFrame()) }
    val motion = LocalMotionSettings.current
    LaunchedEffect(motion.enabled, motion.powerSaving) {
        if (!motion.enabled) { demo.value = AudioAnalysisFrame(); return@LaunchedEffect }
        var t = 0f
        val interval = if (motion.powerSaving) 130L else 60L
        while (true) {
            val beat = ((cos(t * 2 * PI / .58).toFloat() + 1f) / 2f)
            val energy = .12f + beat * beat * .68f
            demo.value = AudioAnalysisFrame(
                waveform = List(96) { i -> sin(i * .49f + t * 9f) * energy },
                spectrum = List(48) { i -> (energy * (.18f + .82f / (1f + i * .12f))) },
                rms = energy * .7f,
                coverBands = LiveCoverBands(beat * beat * .8f, .34f + sin(t * 3f) * .23f, beat * beat * beat * .75f),
            )
            delay(interval)
            t = (t + interval / 1000f) % 120f
        }
    }
    val shared = rememberProgressVisual("cover-preview", previewProgress.barStyle, previewProgress.reactionMode, motion.enabled, demo)
    SettingsIntro("Live Cover", tr("Bring album artwork to life with the same audio signal as Glyph."))
    SettingsPanel(accent = true) {
        Text(tr("LIVE PREVIEW"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            LiveCoverPreview(preview, Modifier.size(156.dp), if (config.syncProgress) shared else null)
        }
        StyledProgressBar(
            "cover-preview", 78_000L, 160_000L, false, previewProgress.barStyle, previewProgress.segmentStyle,
            playing = motion.enabled, intensity = previewProgress.intensity, colorArgb = previewProgress.colorArgb,
            reactionMode = previewProgress.reactionMode, visualFrame = shared,
            height = if (previewProgress.barStyle == ProgressBarStyle.RADIAL) 108.dp else 48.dp, onSeekFinished = {},
        )
        Text(tr("Simulated beat for preview; real playback uses the audio session."), style = MaterialTheme.typography.bodySmall)
    }
    SettingsSwitch(tr("Sync with progress bar"), tr("Share color, sensitivity and the same musical pulse."), config.syncProgress) {
        scope.launch { repo.setSyncProgress(it) }
    }
    if (config.syncProgress && effective.style == LiveCoverStyle.OFF && config.style != LiveCoverStyle.OFF) {
        SettingsNote(tr("Select a reactive progress style and enable music reaction to animate both."))
    }
    SettingsSwitch(tr("Cover RGB lighting"), tr("Turn off colored glow, lines and dots while keeping the artwork pulse."), config.lightingEnabled) {
        scope.launch { repo.setLightingEnabled(it) }
    }
    SettingsSectionLabel(tr("STYLE"))
    SettingsPanel {
        LiveCoverStyle.entries.chunked(2).forEach { styles ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                styles.forEach { style ->
                    FilterChip(
                        selected = config.style == style,
                        onClick = { scope.launch { repo.setStyle(style) } },
                        label = { Text(tr(when (style) {
                            LiveCoverStyle.OFF -> "Off"
                            LiveCoverStyle.PULSE -> "Cover pulse"
                            LiveCoverStyle.HALO -> "Cover halo"
                            LiveCoverStyle.MATRIX -> "Cover matrix"
                        })) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = .18f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Text(tr(if (!config.lightingEnabled && config.style != LiveCoverStyle.OFF) "Artwork pulse without lighting." else when (config.style) {
            LiveCoverStyle.OFF -> "Keep the original static artwork."
            LiveCoverStyle.PULSE -> "Bass zoom, vocal-range side lights, percussion flashes."
            LiveCoverStyle.HALO -> "A reactive ring and luminous radial strokes."
            LiveCoverStyle.MATRIX -> "Glyph-inspired dots illuminate around the artwork."
        }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SettingsSectionLabel(tr("REACTION & COLOR"))
    SettingsPanel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(tr("Music sensitivity"), style = MaterialTheme.typography.titleMedium)
            Text((sensitivity * 100).toInt().toString() + "%", color = MaterialTheme.colorScheme.primary)
        }
        Slider(sensitivity, { sensitivity = it }, valueRange = if (config.syncProgress) .5f..2f else .25f..2f, steps = if (config.syncProgress) 14 else 6,
            enabled = config.style != LiveCoverStyle.OFF, onValueChangeFinished = { scope.launch {
                if (config.syncProgress) progressRepo.setIntensity(sensitivity) else repo.setSensitivity(sensitivity)
            } })
        RgbColorField(if (config.syncProgress) "Shared visual color" else "Live Cover color", effective.color,
            preview = { color -> LiveCoverPreview(preview.copy(color = color), Modifier.size(120.dp), if (config.syncProgress) shared else null) },
            onApply = { color -> scope.launch { if (config.syncProgress) progressRepo.setColor(color) else repo.setColor(color) } })
        if (config.syncProgress) SettingsNote(tr("Changes here also update player progress. Turn sync off for independent settings."))
        if (!config.lightingEnabled) SettingsNote(tr("Cover lighting is off. Your color choice is saved for when you turn it back on."))
    }
    SettingsNote(tr("Requires audio visualization permission. Glyph uses its own selected pattern; both react to the same playback. Vocal-range and percussion activity are frequency estimates, not isolated stems."))
    if (!LocalMotionSettings.current.enabled(MotionEffect.PLAYING_ARTWORK)) SettingsNote(tr("Live Cover is paused by your Motion settings."))
    SettingsAction(tr("Reset Live Cover"), onClick = { reset = true })
    if (reset) AlertDialog(
        onDismissRequest = { reset = false },
        title = { Text(tr("Reset Live Cover")) },
        text = { Text(tr("Restore Live Cover defaults and sync? Progress settings stay unchanged.")) },
        confirmButton = { TextButton(onClick = { scope.launch { repo.reset() }; reset = false }) { Text(tr("RESET")) } },
        dismissButton = { TextButton(onClick = { reset = false }) { Text(tr("CANCEL")) } },
    )
}
