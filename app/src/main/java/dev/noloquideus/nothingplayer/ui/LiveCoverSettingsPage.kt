package dev.noloquideus.nothingplayer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.settings.*
import dev.noloquideus.nothingplayer.ui.components.LiveCoverPreview
import dev.noloquideus.nothingplayer.ui.components.RgbColorField
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import kotlinx.coroutines.launch

@Composable
internal fun LiveCoverSettingsPage() {
    val context = LocalContext.current.applicationContext
    val repo = remember(context) { LiveCoverRepository(context) }
    val config by repo.settings.collectAsStateWithLifecycle(initialValue = LiveCoverSettings())
    val scope = rememberCoroutineScope()
    var sensitivity by remember(config.sensitivity) { mutableFloatStateOf(config.sensitivity) }
    var reset by remember { mutableStateOf(false) }
    val preview = config.copy(sensitivity = sensitivity)
    SettingsIntro("Live Cover", tr("Bring album artwork to life with the same audio signal as Glyph."))
    SettingsPanel(accent = true) {
        Text(tr("LIVE PREVIEW"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            LiveCoverPreview(preview, Modifier.size(180.dp))
        }
        Text(tr("Simulated beat for preview; real playback uses the audio session."), style = MaterialTheme.typography.bodySmall)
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
        Text(tr(when (config.style) {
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
        Slider(sensitivity, { sensitivity = it }, valueRange = .25f..2f, steps = 6,
            enabled = config.style != LiveCoverStyle.OFF, onValueChangeFinished = { scope.launch { repo.setSensitivity(sensitivity) } })
        RgbColorField("Live Cover color", config.color,
            preview = { color -> LiveCoverPreview(preview.copy(color = color), Modifier.size(120.dp)) },
            onApply = { color -> scope.launch { repo.setColor(color) } })
    }
    SettingsNote(tr("Requires audio visualization permission. Glyph uses its own selected pattern; both react to the same playback. Vocal-range and percussion activity are frequency estimates, not isolated stems."))
    if (!LocalMotionSettings.current.enabled(MotionEffect.PLAYING_ARTWORK)) SettingsNote(tr("Live Cover is paused by your Motion settings."))
    SettingsAction(tr("Reset Live Cover"), onClick = { reset = true })
    if (reset) AlertDialog(
        onDismissRequest = { reset = false },
        title = { Text(tr("Reset Live Cover")) },
        text = { Text(tr("Restore the default style, sensitivity and color?")) },
        confirmButton = { TextButton(onClick = { scope.launch { repo.reset() }; reset = false }) { Text(tr("RESET")) } },
        dismissButton = { TextButton(onClick = { reset = false }) { Text(tr("CANCEL")) } },
    )
}
