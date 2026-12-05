package dev.noloquideus.nothingplayer.ui.glyph

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisStatus
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphStatus
import dev.noloquideus.nothingplayer.ui.components.MatrixPreview
import dev.noloquideus.nothingplayer.ui.theme.NothingRed

@Composable
fun GlyphStudioScreen(viewModel: GlyphViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val frame by viewModel.frame.collectAsStateWithLifecycle()
    val glyphStatus by viewModel.glyphStatus.collectAsStateWithLifecycle()
    val analysisStatus by viewModel.analysisStatus.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setAudioPermissionGranted(granted)
        viewModel.setEnabled(granted)
    }
    val hasAudioPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val scrollState = rememberScrollState()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(scrollState)
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text("GLYPH.", style = MaterialTheme.typography.displayLarge)
                Text("LIGHT ENGINE / ${statusLabel(glyphStatus)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(24.dp))
        MatrixPreview(frame, Modifier.fillMaxWidth().heightIn(max = 360.dp), settings.intensity)
        Spacer(Modifier.height(16.dp))
        GlyphMode.entries.chunked(2).forEach { rowModes ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowModes.forEach { mode ->
                    Button(
                        onClick = { viewModel.setMode(mode) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.mode == mode) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface,
                            contentColor = if (settings.mode == mode) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                        ),
                    ) { Text(mode.name) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("INTENSITY", style = MaterialTheme.typography.labelLarge)
            Text("${(settings.intensity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
        }
        Slider(value = settings.intensity, onValueChange = viewModel::setIntensity, valueRange = 0f..1f)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Battery saver", style = MaterialTheme.typography.titleMedium)
                Text("Reduce Glyph brightness in Android power-save mode", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.batterySaver, onCheckedChange = viewModel::setBatterySaver)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Night brightness", style = MaterialTheme.typography.titleMedium)
                Text("Automatically dim Glyph from 23:00 to 07:00", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.nightMode, onCheckedChange = viewModel::setNightMode)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Glyph enabled", style = MaterialTheme.typography.titleLarge)
                Text(
                    analysisLabel(analysisStatus, hasAudioPermission),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = settings.enabled,
                onCheckedChange = { enabled ->
                    if (enabled && !hasAudioPermission) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        viewModel.setEnabled(enabled)
                    }
                },
            )
        }
        if (glyphStatus is GlyphStatus.Error) {
            Text(
                (glyphStatus as GlyphStatus.Error).message,
                color = NothingRed,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Text(
            "System Glyph Toys have higher display priority and may temporarily override this app.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (!hasAudioPermission) {
            Button(
                onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
            ) { Text("ALLOW AUDIO REACTION") }
        }
        Spacer(Modifier.height(18.dp))
    }
    }
}

private fun statusLabel(status: GlyphStatus): String = when (status) {
    GlyphStatus.Disabled -> "OFF"
    GlyphStatus.Connecting -> "CONNECTING"
    GlyphStatus.Ready -> "READY"
    GlyphStatus.Active -> "ACTIVE"
    GlyphStatus.Background -> "FOREGROUND ONLY"
    GlyphStatus.UnsupportedDevice -> "PHONE 4A PRO REQUIRED"
    GlyphStatus.UpdateRequired -> "SYSTEM UPDATE REQUIRED"
    is GlyphStatus.Error -> "ERROR"
}

private fun analysisLabel(status: AudioAnalysisStatus, hasPermission: Boolean): String = when {
    !hasPermission -> "Audio permission is required for music reaction"
    status is AudioAnalysisStatus.Active -> "Reacting to the current track"
    status is AudioAnalysisStatus.Error -> status.message
    status is AudioAnalysisStatus.PermissionRequired -> "Audio permission is required"
    else -> "Starts while music is playing and the app is visible"
}
