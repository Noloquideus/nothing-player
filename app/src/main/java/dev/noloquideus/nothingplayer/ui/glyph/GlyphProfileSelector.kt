package dev.noloquideus.nothingplayer.ui.glyph

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.GlyphPhoneProfile
import dev.noloquideus.nothingplayer.settings.tr

@Composable
internal fun GlyphProfileSelector(viewModel: GlyphViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val profile = settings.phoneProfile
    val detected = viewModel.detectedProfile
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(tr("Glyph phone model"), style = MaterialTheme.typography.titleMedium)
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text((if (settings.autoPhoneProfile) tr("Auto detect") + " · " else "") + "${profile.title} / ${profile.description()}")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text(tr("Auto detect") + " · " + (detected?.title ?: tr("No supported Glyph phone"))) }, onClick = {
                    expanded = false
                    viewModel.setPhoneProfile(null)
                })
                GlyphPhoneProfile.entries.forEach { model ->
                    DropdownMenuItem(text = { Text("${model.title} / ${model.description()}") }, onClick = {
                        expanded = false
                        viewModel.setPhoneProfile(model)
                    })
                }
            }
        }
        Text(tr("Detected phone") + ": " + (detected?.title ?: viewModel.noGlyphModel ?: tr("Unknown device")), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tr("Changes Glyph only; playback and other settings are unchanged."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!profile.hasHardwareSdk) {
            Text(tr("Preview only: this model has no supported public Glyph SDK."), color = MaterialTheme.colorScheme.error)
        } else if (!profile.matchesDevice(viewModel.hardwareProfile)) {
            Text(tr("Preview only on this device. Choose the detected phone to control its lights."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            detected?.let { TextButton(onClick = { viewModel.setPhoneProfile(null) }) { Text(tr("Use detected phone") + ": " + it.title) } }
        }
    }
}

@Composable
private fun GlyphPhoneProfile.description(): String = when {
    isMatrix -> "${matrixSide}×${matrixSide} Matrix"
    !hasHardwareSdk -> tr("Preview only")
    else -> "${zoneCount} " + tr("Glyph zones")
}
