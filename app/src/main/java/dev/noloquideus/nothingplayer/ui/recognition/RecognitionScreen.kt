package dev.noloquideus.nothingplayer.ui.recognition

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.noloquideus.nothingplayer.recognition.AudioSample
import dev.noloquideus.nothingplayer.recognition.RecognitionMatch
import dev.noloquideus.nothingplayer.recognition.RecognitionRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionSource
import dev.noloquideus.nothingplayer.settings.ApiKeyStore
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class RecognitionStage { IDLE, LISTENING, MATCHING }

@Composable
fun RecognitionScreen(onBack: () -> Unit, onSaveMatch: (String, String) -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { RecognitionRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(setOf(RecognitionSource.SHAZAM)) }
    var results by remember { mutableStateOf<List<RecognitionMatch>>(emptyList()) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var keysDialog by remember { mutableStateOf(false) }
    var keysVersion by remember { mutableStateOf(0) }
    var stage by remember { mutableStateOf(RecognitionStage.IDLE) }
    var recordingProgress by remember { mutableStateOf(0f) }
    var levels by remember { mutableStateOf(List(13) { 0.06f }) }
    var recognitionJob by remember { mutableStateOf<Job?>(null) }

    fun process(file: Uri?) {
        if (busy) return
        busy = true
        results = emptyList()
        errors = emptyList()
        recordingProgress = 0f
        levels = List(13) { 0.06f }
        stage = if (file == null) RecognitionStage.LISTENING else RecognitionStage.MATCHING
        status = if (file == null) "Listening for 12 seconds…" else "Reading audio…"
        recognitionJob = scope.launch {
            var sample: AudioSample? = null
            try {
                sample = if (file == null) repository.recordMicrophone { progress, level ->
                    withContext(Dispatchers.Main.immediate) {
                        recordingProgress = progress
                        levels = levels.drop(1) + level
                    }
                } else repository.fromFile(file)
                stage = RecognitionStage.MATCHING
                status = "Searching selected providers…"
                val ordered = if (selected.size > 1) selected.toList() else {
                    selected.toList() + RecognitionSource.entries.filter { it !in selected && repository.configured(it) }
                }
                val found = if (selected.size > 1) repository.recognize(sample, ordered) else {
                    var outcome: Pair<List<RecognitionMatch>, List<String>> = emptyList<RecognitionMatch>() to emptyList()
                    for (source in ordered) {
                        val attempt = repository.recognize(sample, listOf(source))
                        outcome = attempt.first to (outcome.second + attempt.second)
                        if (attempt.first.isNotEmpty()) break
                    }
                    outcome
                }
                results = found.first.mapIndexed { index, match ->
                    if (index == 0 && match.recordingId != null) repository.enrich(match) else match
                }
                errors = found.second
                status = if (results.isEmpty()) "No match found" else "${results.size} match(es) found"
            } catch (_: CancellationException) {
                status = "Recognition cancelled"
            } catch (error: Exception) {
                status = error.message ?: "Recognition failed"
            } finally {
                sample?.file?.delete()
                busy = false
                stage = RecognitionStage.IDLE
                recognitionJob = null
            }
        }
    }

    fun cancelRecognition() {
        repository.cancelCurrentRequest()
        recognitionJob?.cancel()
        stage = RecognitionStage.IDLE
    }

    val microphonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) process(null) else status = "Microphone permission is required"
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) process(uri)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("SHAZAM", "Recognize nearby music or an audio file", onBack) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("RECOGNITION SOURCES", style = MaterialTheme.typography.titleMedium, color = NothingRed)
                RecognitionSource.entries.forEach { source ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        FilterChip(selected = source in selected, onClick = {
                            selected = if (source in selected && selected.size > 1) selected - source else selected + source
                        }, label = { Text(source.label) })
                        Text(if (repository.configured(source)) "READY" else "KEY NEEDED",
                            modifier = Modifier.padding(top = 16.dp), style = MaterialTheme.typography.labelSmall,
                            color = if (repository.configured(source)) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("One source: others run only if it finds nothing. Several sources: show all matches.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { keysDialog = true }) { Text("SOURCE KEYS / SETTINGS") }
                Button(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) process(null)
                    else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("RECOGNIZE FROM MICROPHONE") }
                OutlinedButton(onClick = { picker.launch(arrayOf("audio/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("RECOGNIZE AUDIO FILE")
                }
                Text("Shazam uses Audile/SongRec fingerprinting without a key. AcoustID works best with a full recording. AudD and ACRCloud need personal credentials and may impose limits.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (status.isNotBlank()) Text(status, color = NothingRed)
                errors.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                results.forEach { match ->
                    Surface(color = NothingSurface, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(match.title, style = MaterialTheme.typography.titleMedium)
                            Text(match.artist, style = MaterialTheme.typography.bodyMedium)
                            Text(listOfNotNull(match.source.label, match.album, match.score.takeIf { it > 0 }?.let { "%.0f%%".format(it * 100) }).joinToString(" · "),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { onSaveMatch(match.title, match.artist) }) { Text("ADD TO LIBRARY", color = NothingRed) }
                        }
                    }
                }
                Spacer(Modifier.padding(bottom = 20.dp))
            }
        }
    }
    if (stage != RecognitionStage.IDLE) {
        RecognitionListeningOverlay(
            isListening = stage == RecognitionStage.LISTENING,
            progress = recordingProgress,
            levels = levels,
            onCancel = ::cancelRecognition,
        )
    }
    if (keysDialog) RecognitionKeysDialog(repository, keysVersion, onDismiss = { keysDialog = false }, onSaved = { keysVersion++ })
}

@Composable
private fun RecognitionKeysDialog(repository: RecognitionRepository, revision: Int, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val fields = listOf(
        ApiKeyStore.Provider.AUDD to "AudD API token",
        ApiKeyStore.Provider.ACOUST_ID to "AcoustID application key",
        ApiKeyStore.Provider.ACOUST_ID_USER to "AcoustID user key (recommended)",
        ApiKeyStore.Provider.ACRCLOUD_HOST to "ACRCloud host",
        ApiKeyStore.Provider.ACRCLOUD_KEY to "ACRCloud access key",
        ApiKeyStore.Provider.ACRCLOUD_SECRET to "ACRCloud access secret",
    )
    var drafts by remember(revision) { mutableStateOf(fields.associate { it.first to "" }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("RECOGNITION KEYS") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Enter your own keys. Existing keys remain stored locally when a field is blank.",
                    style = MaterialTheme.typography.bodySmall)
                fields.forEach { (provider, label) ->
                    OutlinedTextField(drafts[provider].orEmpty(), { drafts = drafts + (provider to it) },
                        label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                drafts.forEach { (provider, value) -> if (value.isNotBlank()) repository.setKey(provider, value) }
                onSaved(); onDismiss()
            }) { Text("SAVE", color = NothingRed) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } },
    )
}
