package dev.noloquideus.nothingplayer.ui.glyph

import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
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
import dev.noloquideus.nothingplayer.ui.motion.MotionSwitch as Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisStatus
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphPhoneProfile
import dev.noloquideus.nothingplayer.glyph.GlyphBuiltInPresets
import dev.noloquideus.nothingplayer.glyph.GlyphStatus
import dev.noloquideus.nothingplayer.ui.components.MatrixPreview
import dev.noloquideus.nothingplayer.ui.components.drawGlyphProfile
import dev.noloquideus.nothingplayer.ui.components.rememberGlyphDemoFrame
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.components.SectionCard
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun GlyphStudioScreen(viewModel: GlyphViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val frame by viewModel.frame.collectAsStateWithLifecycle()
    val glyphStatus by viewModel.glyphStatus.collectAsStateWithLifecycle()
    val analysisStatus by viewModel.analysisStatus.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    var editingPreset by remember { mutableStateOf<CustomGlyphPreset?>(null) }
    var creatingPreset by remember { mutableStateOf(false) }

    editingPreset?.let { preset ->
        CustomGlyphPresetEditor(
            initial = preset,
            isSaved = !creatingPreset,
            onSave = {
                viewModel.saveCustomPreset(it)
                editingPreset = null
                creatingPreset = false
            },
            onDelete = if (creatingPreset) null else {
                {
                    viewModel.deleteCustomPreset(preset.id)
                    editingPreset = null
                }
            },
            onBack = {
                editingPreset = null
                creatingPreset = false
            },
        )
        return
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setAudioPermissionGranted(granted)
    }
    val hasAudioPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val scrollState = rememberScrollState()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    ScreenChrome("GLYPH.", "LIGHT ENGINE / ${statusLabel(glyphStatus)}", onBack) {
    Column(Modifier.fillMaxWidth().verticalScroll(scrollState), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // An actual captured silent frame is still live; only use the synthetic example without capture.
        val hasLiveFrame = analysisStatus is AudioAnalysisStatus.Active
        val selectedPreset = presets.firstOrNull { it.id == settings.customPresetId }
        val displayFrame = if (hasLiveFrame) frame else rememberGlyphDemoFrame(settings.mode, selectedPreset)
        Text(if (hasLiveFrame) tr("LIVE PREVIEW") else tr("PATTERN PREVIEW"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SectionCard { GlyphProfileSelector(viewModel) }
        MatrixPreview(displayFrame, Modifier.fillMaxWidth(), settings.intensity, settings.phoneProfile)
        Text(tr("GLYPH PRESETS"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (presets.isEmpty()) {
            Text(
                tr("Create a pattern for the selected phone and choose how it reacts to music."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            presets.chunked(2).forEach { rowPresets ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowPresets.forEach { preset ->
                        CustomPresetTile(
                            preset = preset,
                            profile = settings.phoneProfile,
                            selected = settings.customPresetId == preset.id,
                            onClick = { viewModel.selectCustomPreset(preset.id) },
                            onEdit = {
                                creatingPreset = GlyphBuiltInPresets.isBuiltIn(preset.id)
                                editingPreset = if (creatingPreset) viewModel.copyPreset(preset) else preset
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(2 - rowPresets.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Button(
            onClick = {
                editingPreset = viewModel.newPreset()
                creatingPreset = true
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
        ) { Text(tr("CREATE PRESET")) }
        Text(tr("VISUALIZATION MODE"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GlyphMode.entries.chunked(3).forEach { rowModes ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowModes.forEach { mode ->
                    ModeTile(mode, selected = settings.mode == mode, onClick = { viewModel.setMode(mode) }, modifier = Modifier.weight(1f))
                }
            }
        }
        SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(tr("INTENSITY"), style = MaterialTheme.typography.labelLarge)
            Text("${(settings.intensity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
        }
        Slider(value = settings.intensity, onValueChange = viewModel::setIntensity, valueRange = 0f..1f)
        MatrixPreview(displayFrame, Modifier.fillMaxWidth().height(116.dp), settings.intensity, settings.phoneProfile)
        }
        SectionCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Battery saver"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Reduce Glyph brightness in Android power-save mode"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.batterySaver, onCheckedChange = viewModel::setBatterySaver)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Night brightness"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Automatically dim Glyph from 23:00 to 07:00"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.nightMode, onCheckedChange = viewModel::setNightMode)
        }
        Text(
            "Glyph follows the system switch on your phone. ${analysisLabel(analysisStatus, hasAudioPermission)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (glyphStatus is GlyphStatus.SystemDisabled) {
            Text(tr("Turn on Glyph in your phone settings to resume the light effects."), color = NothingRed)
        }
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
            tr("System Glyph Toys have higher display priority and may temporarily override this app."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (!hasAudioPermission) {
            Button(
                onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
            ) { Text(tr("ALLOW AUDIO REACTION")) }
        }
    }
    }
    }
}

@Composable
private fun ModeTile(mode: GlyphMode, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(94.dp),
        color = NothingSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) NothingRed else Color(0xFF353535)),
    ) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.weight(1f).fillMaxWidth()) {
                val count = 7
                val cell = minOf(size.width, size.height) / count
                val startX = (size.width - count * cell) / 2f
                val startY = (size.height - count * cell) / 2f
                for (y in 0 until count) for (x in 0 until count) {
                    val lit = patternBrightness(mode, x, y, count) > 0.5f
                    drawCircle(
                        color = if (lit) { if (selected) NothingRed else Color.White } else Color(0xFF4A4A4A),
                        radius = cell * 0.18f,
                        center = Offset(startX + (x + .5f) * cell, startY + (y + .5f) * cell),
                    )
                }
            }
            Text(mode.name.replace('_', ' '), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (selected) NothingRed else NothingWhite)
        }
    }
}

@Composable
private fun CustomPresetTile(
    preset: CustomGlyphPreset,
    profile: GlyphPhoneProfile,
    selected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().height(104.dp),
            color = NothingSurface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (selected) NothingRed else Color(0xFF353535)),
        ) {
            Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.weight(1f).fillMaxWidth()) {
                    drawGlyphProfile(preset.previewFrame(), profile, tint = if (selected) NothingRed else Color.White)
                }
                Text(if (GlyphBuiltInPresets.isBuiltIn(preset.id)) tr(preset.name) else preset.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (selected) NothingRed else NothingWhite, fontSize = 10.sp)
            }
        }
        Button(
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 34.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NothingSurface),
        ) { Text(tr(if (GlyphBuiltInPresets.isBuiltIn(preset.id)) "COPY PRESET" else "EDIT"), fontSize = 10.sp) }
    }
}

private fun patternBrightness(mode: GlyphMode, x: Int, y: Int, count: Int): Float {
    val center = (count - 1) / 2f
    val distance = kotlin.math.hypot(x - center, y - center)
    val lit = when (mode) {
        GlyphMode.BEAT -> distance < count * .31f
        GlyphMode.BASS -> y >= count * .57f && x in (count / 4)..(count * 3 / 4)
        GlyphMode.WAVE -> kotlin.math.abs(y - center - kotlin.math.sin(x * 1.15f) * count * .2f) < 1f
        GlyphMode.SPECTRUM -> y >= count - 2 - ((x * 7) % (count - 2))
        GlyphMode.PULSE -> kotlin.math.abs(distance - count * .32f) < 1f
        GlyphMode.VU_METER -> kotlin.math.abs(y - center) < 1f
        GlyphMode.RIPPLE -> kotlin.math.abs(distance - count * .2f) < .75f || kotlin.math.abs(distance - count * .43f) < .75f
        GlyphMode.STARFIELD -> ((x * 17 + y * 11) % 13) < 2
        GlyphMode.DUAL_BARS -> x == count / 3 || x == count * 2 / 3
        GlyphMode.HEARTBEAT -> kotlin.math.abs(y - (center - kotlin.math.sin(x * 0.9f) * count * .22f)) < 0.8f
        GlyphMode.VINYL -> kotlin.math.abs(distance - count * .32f) < 0.8f || distance < count * .1f
        GlyphMode.BLACK_HOLE -> kotlin.math.abs(distance - count * .3f) < 0.8f && distance > count * .15f
        GlyphMode.RAIN -> y >= count - 2 - ((x * 5) % (count - 2))
        GlyphMode.FIREWORKS -> kotlin.math.abs(distance - count * .3f) < 0.8f || x == count / 2 || y == count / 2
        GlyphMode.DNA -> kotlin.math.abs(y - center - kotlin.math.sin(x * .8f) * count * .25f) < .8f || kotlin.math.abs(y - center + kotlin.math.sin(x * .8f) * count * .25f) < .8f
        GlyphMode.EQUALIZER -> y >= count - 2 - ((x * 5) % (count - 2))
        GlyphMode.PROGRESS -> kotlin.math.abs(distance - count * .32f) < .8f && x >= center
        GlyphMode.BASS_DROP -> distance < count * .25f && y >= center
    }
    return if (lit) 1f else 0f
}

private fun statusLabel(status: GlyphStatus): String = when (status) {
    GlyphStatus.Disabled -> trNow("STANDBY")
    GlyphStatus.Connecting -> trNow("CONNECTING")
    GlyphStatus.Ready -> trNow("READY")
    GlyphStatus.Active -> trNow("ACTIVE")
    GlyphStatus.Background -> trNow("FOREGROUND ONLY")
    GlyphStatus.SystemDisabled -> trNow("SYSTEM GLYPHS OFF")
    GlyphStatus.UnsupportedDevice -> trNow("UNSUPPORTED DEVICE")
    GlyphStatus.DeviceMismatch -> trNow("SELECT THIS PHONE")
    GlyphStatus.UpdateRequired -> trNow("SYSTEM UPDATE REQUIRED")
    is GlyphStatus.Error -> trNow("ERROR")
}

private fun analysisLabel(status: AudioAnalysisStatus, hasPermission: Boolean): String = when {
    !hasPermission -> trNow("Audio permission is required for music reaction")
    status is AudioAnalysisStatus.Active -> trNow("Reacting to the current track")
    status is AudioAnalysisStatus.Error -> status.message
    status is AudioAnalysisStatus.PermissionRequired -> trNow("Audio permission is required")
    else -> trNow("Starts while music is playing and the app is visible")
}
