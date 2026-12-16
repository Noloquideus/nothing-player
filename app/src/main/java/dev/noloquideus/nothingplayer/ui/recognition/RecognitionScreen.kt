package dev.noloquideus.nothingplayer.ui.recognition

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.ContextCompat
import dev.noloquideus.nothingplayer.recognition.AudioSample
import dev.noloquideus.nothingplayer.recognition.RecognitionMatch
import dev.noloquideus.nothingplayer.recognition.RecognitionRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionSource
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

@Composable
fun RecognitionScreen(onBack: () -> Unit, onSaveMatch: (String, String) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as NothingPlayerApplication
    val vm: RecognitionViewModel = viewModel(factory = remember(app) { object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RecognitionViewModel(app.recognitionRepository, app.glyphCoordinator) as T
    } })
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.refreshSelection() }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && (context as? Activity)?.isChangingConfigurations != true) vm.cancel()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    BackHandler { vm.cancel(); onBack() }
    val microphonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.start(null) else vm.showMessage("Microphone permission is required")
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.start(uri)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("RECOGNIZE", "Recognize nearby music or an audio file", { vm.cancel(); onBack() }) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.start(null)
                    else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("RECOGNIZE FROM MICROPHONE") }
                OutlinedButton(onClick = { picker.launch(arrayOf("audio/*")) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text("RECOGNIZE AUDIO FILE")
                }
                Text("Shazam uses Audile/SongRec fingerprinting without a key. AcoustID works best with a full recording. AudD and ACRCloud need personal credentials and may impose limits.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.status.isNotBlank()) Text(state.status, color = NothingRed)
                state.errors.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                state.results.forEach { match ->
                    Surface(color = NothingSurface, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(match.title, style = MaterialTheme.typography.titleMedium)
                            Text(match.artist, style = MaterialTheme.typography.bodyMedium)
                            Text(listOfNotNull(match.source.label, match.album, match.score?.let { score ->
                                when (match.source) {
                                    RecognitionSource.ACRCLOUD -> "Provider score %.0f/100".format(score)
                                    RecognitionSource.ACOUSTID -> "Provider score %.2f/1".format(score)
                                    else -> null
                                }
                            }).joinToString(" · "),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { onSaveMatch(match.title, match.artist) }) { Text("ADD TO LIBRARY", color = NothingRed) }
                        }
                    }
                }
                Spacer(Modifier.height(190.dp))
            }
        }
    }
    if (state.stage != RecognitionStage.IDLE) {
        RecognitionListeningOverlay(
            isListening = state.stage == RecognitionStage.LISTENING,
            progress = state.progress,
            levels = state.levels,
            onCancel = vm::cancel,
        )
    }
}

