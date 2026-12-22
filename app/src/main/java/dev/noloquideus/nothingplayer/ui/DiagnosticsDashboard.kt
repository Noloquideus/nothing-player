package dev.noloquideus.nothingplayer.ui

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.noloquideus.nothingplayer.BuildConfig
import dev.noloquideus.nothingplayer.equalizer.AudioEngineType
import dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor
import dev.noloquideus.nothingplayer.equalizer.DspRuntimeStatusRegistry
import dev.noloquideus.nothingplayer.performance.PerformanceMonitor
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.playback.PlaybackRuntime
import dev.noloquideus.nothingplayer.settings.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

internal data class DiagnosticGroup(val title: String, val values: List<Pair<String, String>>)

private enum class DiagnosticTab(val label: String, val groups: Set<String>) {
    PERFORMANCE("UI", setOf("UI PERFORMANCE")),
    AUDIO("Audio", setOf("AUDIO & DSP", "ENGINE STATUS")),
    SYSTEM("System", setOf("DEVICE & BUILD", "PERMISSIONS")),
}

private data class DiagnosticsSample(
    val frames: PerformanceMonitor.Snapshot,
    val groups: List<DiagnosticGroup>,
)

private fun fmt(value: Float, suffix: String = "") = String.format(Locale.ROOT, "%.1f%s", value, suffix)
private fun mb(bytes: Long) = String.format(Locale.ROOT, "%.0f MiB", bytes / 1048576.0)
private fun gb(bytes: Long) = String.format(Locale.ROOT, "%.1f GiB", bytes / 1073741824.0)
private fun yes(value: Boolean) = if (value) "Yes" else "No"
private fun permission(value: Boolean) = if (value) "Granted" else "Not granted"

/** Explicit allowlist of support metrics. Never dump preferences, logcat, tracks, paths or credentials. */
internal fun diagnosticReport(groups: List<DiagnosticGroup>): String = buildString {
    appendLine("Nothing Player — diagnostics")
    for (group in groups) {
        appendLine()
        appendLine(group.title)
        for ((key, value) in group.values) appendLine("$key: $value")
    }
}

private fun readDiagnostics(
    context: Context,
    monitor: PerformanceMonitor,
    runtime: PlaybackRuntime,
    playback: PlaybackConnection,
): DiagnosticsSample {
    val frames = monitor.snapshot()
    val dsp = DspPerformanceMonitor.snapshot.value
    val settings = runtime.equalizerSettings.value
    val statuses = DspRuntimeStatusRegistry.statuses.value
    val player = playback.state.value
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
    val storage = StatFs(context.filesDir.absolutePath)
    val heap = Runtime.getRuntime()
    val power = context.getSystemService(PowerManager::class.java)
    fun frameMs(value: Float) = if (frames.recentMs.isNotEmpty()) fmt(value, " ms") else "—"
    fun dspMs(value: Float) = if (dsp.live) fmt(value, " ms") else "—"
    val groups = listOf(
        DiagnosticGroup("UI PERFORMANCE", listOf(
            "Measured frames" to frames.frames.toString(),
            "Slow frames (JankStats)" to "${frames.jankyFrames} / ${fmt(frames.jankPercent, "%")}",
            "Frame P50" to frameMs(frames.p50Ms),
            "Frame P95" to frameMs(frames.p95Ms),
            "Frame P99" to frameMs(frames.p99Ms),
            "Worst frame since reset" to if (frames.frames > 0) fmt(frames.maxFrameMs, " ms") else "—",
            "Recent sample size" to frames.recentMs.size.toString(),
        )),
        DiagnosticGroup("AUDIO & DSP", listOf(
            "Playback service connected" to yes(player.isConnected),
            "Playing" to yes(player.isPlaying),
            "Equalizer enabled" to yes(settings.enabled),
            "Configured engine" to settings.engine.displayName,
            "Engine runtime state" to (statuses[settings.engine]?.state?.name ?: "—"),
            "Playback error present" to yes(player.playbackError != null),
            "Last DSP block" to dspMs(dsp.processingMs),
            "Last DSP budget" to dspMs(dsp.budgetMs),
            "Last DSP P95" to dspMs(dsp.p95Ms),
            "Last DSP P99" to dspMs(dsp.p99Ms),
            "DSP deadline misses" to dsp.deadlineMisses.toString(),
            "Audio underruns" to dsp.underruns.toString(),
            "Last sample rate" to if (dsp.live) "${dsp.sampleRate} Hz" else "—",
        )),
        DiagnosticGroup("ENGINE STATUS", AudioEngineType.entries.map { it.displayName to (statuses[it]?.state?.name ?: "—") }),
        DiagnosticGroup("DEVICE & BUILD", listOf(
            "App version" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            "Build type" to if (BuildConfig.DEBUG) "Debug" else "Release",
            "Device model" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "ABI" to Build.SUPPORTED_ABIS.joinToString(),
            "Available RAM" to "${mb(memory.availMem)} / ${mb(memory.totalMem)}",
            "App Java heap" to "${mb(heap.totalMemory() - heap.freeMemory())} / ${mb(heap.maxMemory())}",
            "Free internal storage" to "${gb(storage.availableBytes)} / ${gb(storage.totalBytes)}",
            "Battery saver" to yes(power?.isPowerSaveMode == true),
        )),
        DiagnosticGroup("PERMISSIONS", listOf(
            "Microphone" to permission(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED),
            "Notifications" to permission(context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() == true &&
                (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)),
            "Folder access" to context.contentResolver.persistedUriPermissions.count { it.isReadPermission }.toString(),
        )),
    )
    return DiagnosticsSample(frames, groups)
}

@Composable
internal fun DiagnosticsDashboard(
    monitor: PerformanceMonitor,
    runtime: PlaybackRuntime,
    playback: PlaybackConnection,
    onOpenDspPerformance: () -> Unit,
    onOpenDoctor: () -> Unit,
    dataActions: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var tab by rememberSaveable { mutableStateOf(DiagnosticTab.PERFORMANCE) }
    var live by rememberSaveable { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    var sample by remember { mutableStateOf<DiagnosticsSample?>(null) }
    var error by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(live, refresh, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                val result = withContext(Dispatchers.IO) {
                    runCatching { readDiagnostics(context, monitor, runtime, playback) }
                }
                result.onSuccess { sample = it; error = false }.onFailure { error = true }
                if (live) delay(1500)
            } while (live)
        }
    }

    SettingsNote("Local measurements only. Nothing is uploaded.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DiagnosticTab.entries.forEach { option ->
            FilterChip(
                selected = tab == option,
                onClick = { tab = option },
                label = { Text(tr(option.label), style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
            )
        }
    }
    SettingsPanel(accent = true) {
        SettingsSwitch(tr("Live refresh"), tr("Refresh every 1.5 s"), live) { live = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton({ refresh++ }, Modifier.weight(1f)) { Text(tr("Refresh"), style = MaterialTheme.typography.labelMedium, maxLines = 1) }
            if (tab == DiagnosticTab.PERFORMANCE) OutlinedButton({ monitor.reset(); refresh++ }, Modifier.weight(1f)) { Text(tr("Reset"), style = MaterialTheme.typography.labelMedium, maxLines = 1) }
            OutlinedButton(
                onClick = { sample?.let { report = diagnosticReport(it.groups) } },
                modifier = Modifier.weight(1f),
                enabled = sample != null,
            ) { Text(tr("Report"), style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        }
        if (tab == DiagnosticTab.PERFORMANCE) SettingsNote("Reset counters, reproduce a stutter, then return here.")
    }
    if (error) SettingsNote("Could not refresh diagnostics. Try again.")
    val current = sample
    if (current == null) {
        SettingsNote("Collecting diagnostics…")
    } else {
        for (group in current.groups.filter { it.title in tab.groups }) {
            SettingsSectionLabel(tr(group.title))
            SettingsPanel {
                if (group.title == "UI PERFORMANCE") {
                    DiagnosticValue("Measured frames", current.frames.frames.toString())
                    DiagnosticValue("Slow frames (JankStats)", "${current.frames.jankyFrames} / ${fmt(current.frames.jankPercent, "%")}")
                    FrameTimingChart(current.frames.recentMs)
                    SettingsNote("Frame time (ms); dashed line = 16.7 ms at 60 Hz.")
                }
                if (group.title == "AUDIO & DSP") SettingsNote("DSP timings are the last measured blocks; play audio to collect new data.")
                val rows = if (group.title == "UI PERFORMANCE") group.values.drop(2) else group.values
                rows.forEach { (name, value) ->
                    DiagnosticValue(name, value)
                }
            }
            if (group.title == "AUDIO & DSP") {
                SettingsAction(tr("DSP performance"), tr("Detailed processing budget and charts"), onClick = onOpenDspPerformance)
            }
        }
    }
    if (tab == DiagnosticTab.SYSTEM) {
        SettingsSectionLabel(tr("CHECK & REPORT"))
        SettingsAction(tr("Library doctor"), tr("Run local checks for library and file issues"), onClick = onOpenDoctor)
        dataActions()
    }

    report?.let { text ->
        val title = tr("System diagnostic report")
        AlertDialog(
            onDismissRequest = { report = null },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsNote("Review before copying or sharing. No keys, song names, paths or accounts.")
                    SelectionContainer {
                        Text(text, Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(share, title))
                    report = null
                }) { Text(tr("Share report")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(title, text))
                    report = null
                }) { Text(tr("Copy report")) }
            },
        )
    }
}

@Composable
private fun DiagnosticValue(name: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    val valueColor = when (value) {
        "ACTIVE", "Granted" -> scheme.primary
        "ERROR", "UNAVAILABLE", "Not granted" -> scheme.error
        else -> scheme.onSurface
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(name), Modifier.weight(1f), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text(tr(value), Modifier.weight(1f), color = valueColor, textAlign = TextAlign.End, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FrameTimingChart(samples: List<Float>) {
    val scheme = MaterialTheme.colorScheme
    val shown = samples.takeLast(80)
    Canvas(Modifier.fillMaxWidth().height(100.dp).background(scheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(8.dp)) {
        val maximum = maxOf(33.4f, shown.maxOrNull() ?: 0f)
        val reference = size.height * (1f - 16.7f / maximum)
        var x = 0f
        while (x < size.width) {
            drawLine(scheme.outline, Offset(x, reference), Offset((x + 8.dp.toPx()).coerceAtMost(size.width), reference), 1.dp.toPx())
            x += 16.dp.toPx()
        }
        if (shown.size < 2) return@Canvas
        val path = Path()
        shown.forEachIndexed { index, value ->
            val px = index * size.width / (shown.size - 1)
            val py = size.height * (1f - value.coerceIn(0f, maximum) / maximum)
            if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, scheme.primary, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}
