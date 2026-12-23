package dev.noloquideus.nothingplayer.ui.recognition

import dev.noloquideus.nothingplayer.ui.theme.DesignHeader
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.recognition.RecognitionButtonStyle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.ContextCompat
import dev.noloquideus.nothingplayer.recognition.AudioSample
import dev.noloquideus.nothingplayer.recognition.RecognitionMatch
import dev.noloquideus.nothingplayer.recognition.RecognitionRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionSource
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun RecognitionScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveMatch: (String, String) -> Unit,
    autoStartRequest: Int? = null,
    onAutoStartConsumed: (Int) -> Boolean = { false },
) {
    val context = LocalContext.current
    val app = context.applicationContext as NothingPlayerApplication
    val vm: RecognitionViewModel = viewModel(factory = remember(app) { object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RecognitionViewModel(app.recognitionRepository, app.glyphCoordinator) as T
    } })
    val state by vm.state.collectAsState()
    val appearance = rememberRecognitionAppearance()
    val buttonStyle by appearance.buttonStyle.collectAsStateWithLifecycle(initialValue = RecognitionButtonStyle.DEFAULT)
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
        app.glyphCoordinator.setAudioPermissionGranted(granted)
        if (granted) vm.start(null) else vm.showMessage(trNow("Microphone permission is required"))
    }
    LaunchedEffect(autoStartRequest) {
        if (autoStartRequest != null) {
            // Wait until the activity is genuinely foreground before requesting or using the mic.
            lifecycleOwner.lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            if (!onAutoStartConsumed(autoStartRequest)) return@LaunchedEffect
            if (!vm.state.value.busy) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.start(null)
                else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.start(uri)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(LocalDesignState.current.active.headerTitle(DesignHeader.IDENTIFY, tr("RECOGNIZE")), tr("Recognize nearby music or an audio file"), { vm.cancel(); onBack() }) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().height(410.dp), contentAlignment = Alignment.Center) {
                    RecognitionButton(
                        style = buttonStyle,
                        stage = state.stage,
                        modifier = Modifier.size(300.dp),
                        levels = state.levels,
                        progress = state.progress,
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.start(null)
                            else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                        },
                    )
                }
                val motion = LocalMotionSettings.current
                val result = MotionEffect.RECOGNITION_RESULT
                RecognitionControls(state.busy, state.status, onOpenSettings, { picker.launch(arrayOf("audio/*")) }, vm::cancel)
                if (!state.busy && state.status.isNotBlank()) Text(state.status, color = NothingRed)
                state.errors.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                state.results.forEachIndexed { index, match ->
                    val visibility = remember(match) { MutableTransitionState(!motion.enabled(result) && !state.busy) }
                    visibility.targetState = !state.busy
                    val delay = index.coerceAtMost(5) * 90
                    AnimatedVisibility(
                        visibleState = visibility,
                        enter = if (motion.enabled(result)) {
                            fadeIn(motion.tween(result, 350, delayMillis = delay)) +
                                scaleIn(motion.tween(result, 350, delayMillis = delay), initialScale = .92f)
                        } else EnterTransition.None,
                        exit = if (motion.enabled(result)) fadeOut(motion.tween(result, 180)) else ExitTransition.None,
                    ) {
                        Surface(color = NothingSurface, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(match.title, style = MaterialTheme.typography.titleMedium)
                                Text(match.artist, style = MaterialTheme.typography.bodyMedium)
                                Text(listOfNotNull(match.source.label, match.album, match.score?.let { score ->
                                    when (match.source) {
                                        RecognitionSource.ACRCLOUD -> tr("Provider score %.0f/100").format(score)
                                        RecognitionSource.ACOUSTID -> tr("Provider score %.2f/1").format(score)
                                        else -> null
                                    }
                                }).joinToString(" · "),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { onSaveMatch(match.title, match.artist) }) { Text(tr("ADD TO LIBRARY"), color = NothingRed) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(190.dp))
            }
        }
    }
    // The legacy full-screen listening overlay remains available in
    // RecognitionListeningOverlay.kt, but the Shazam flow now stays on the
    // animated Nothing button screen.
}

@Composable
private fun RecognitionControls(
    busy: Boolean,
    status: String,
    onOpenSettings: () -> Unit,
    onFile: () -> Unit,
    onCancel: () -> Unit,
) {
    val motion = LocalMotionSettings.current
    val overlay = MotionEffect.RECOGNITION_OVERLAY
    // Keep controls and listening status in the same slot. A fade/scale
    // is handled by the compositor instead of applying an animated blur
    // and remeasuring the scrolling column on every frame.
    Box(Modifier.fillMaxWidth().heightIn(min = 88.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = !busy,
            enter = if (motion.enabled(overlay)) fadeIn(motion.tween(overlay, 250)) + scaleIn(motion.tween(overlay, 250), initialScale = .96f) else EnterTransition.None,
            exit = if (motion.enabled(overlay)) fadeOut(motion.tween(overlay, 250)) + scaleOut(motion.tween(overlay, 250), targetScale = .96f) else ExitTransition.None,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onOpenSettings, enabled = !busy, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text(tr("SHAZAM SETTINGS"), textAlign = TextAlign.Center)
                }
                OutlinedButton(onClick = onFile, enabled = !busy, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text(tr("FROM FILE"))
                }
            }
        }
        AnimatedVisibility(
            visible = busy,
            enter = if (motion.enabled(overlay)) fadeIn(motion.tween(overlay, 250)) else EnterTransition.None,
            exit = if (motion.enabled(overlay)) fadeOut(motion.tween(overlay, 180)) else ExitTransition.None,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (status.isNotBlank()) Text(tr(status), color = NothingGray, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                TextButton(onClick = onCancel, enabled = busy, modifier = Modifier.fillMaxWidth()) { Text(tr("CANCEL")) }
            }
        }
    }
}
