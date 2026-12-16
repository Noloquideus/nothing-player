package dev.noloquideus.nothingplayer.ui.recognition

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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.blur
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

@Composable
fun RecognitionScreen(onBack: () -> Unit, onOpenSettings: () -> Unit, onSaveMatch: (String, String) -> Unit) {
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
                Box(Modifier.fillMaxWidth().height(410.dp), contentAlignment = Alignment.Center) {
                    IdentifyButton(
                        enabled = !state.busy,
                        listening = state.busy,
                        levels = state.levels,
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.start(null)
                            else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                        },
                    )
                }
                val controlsBlur by animateDpAsState(if (state.busy) 16.dp else 0.dp, tween(350), label = "recognition-controls-blur")
                AnimatedVisibility(
                    visible = !state.busy,
                    enter = fadeIn(tween(250)) + scaleIn(tween(250), initialScale = .96f),
                    exit = fadeOut(tween(350)) + shrinkVertically(tween(350)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().blur(controlsBlur),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                            Text("SHAZAM SETTINGS")
                        }
                        OutlinedButton(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f)) {
                            Text("FROM FILE")
                        }
                    }
                }
                if (state.status.isNotBlank()) Text(state.status, color = NothingRed)
                state.errors.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                state.results.forEachIndexed { index, match ->
                    AnimatedVisibility(
                        visible = !state.busy,
                        enter = fadeIn(tween(350, delayMillis = index * 90)) + scaleIn(tween(350, delayMillis = index * 90), initialScale = .92f),
                    ) {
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
                }
                Spacer(Modifier.height(190.dp))
            }
        }
    }
    AnimatedVisibility(
        visible = state.stage != RecognitionStage.IDLE,
        enter = fadeIn(tween(350)) + scaleIn(tween(350), initialScale = .98f),
        exit = fadeOut(tween(250)) + scaleOut(tween(250), targetScale = .98f),
    ) {
        RecognitionListeningOverlay(
            isListening = state.stage == RecognitionStage.LISTENING,
            progress = state.progress,
            levels = state.levels,
            onCancel = vm::cancel,
        )
    }
}

@Composable
private fun IdentifyButton(enabled: Boolean, listening: Boolean, levels: List<Float>, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (listening) 1.08f else 1f, tween(500), label = "identify-scale")
    Box(
        modifier = Modifier
            .size(300.dp)
            .clip(CircleShape)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f
            drawCircle(Color(0xFF080808), radius, center)
            drawCircle(Color(0xFF171717), radius * .76f, center)
            listOf(.86f to 54, .91f to 64, .96f to 72).forEach { (ring, count) ->
                repeat(count) { index ->
                    val angle = (index.toFloat() / count) * (2f * Math.PI.toFloat())
                    val point = androidx.compose.ui.geometry.Offset(
                        center.x + kotlin.math.cos(angle) * radius * ring,
                        center.y + kotlin.math.sin(angle) * radius * ring,
                    )
                    drawCircle(Color.White.copy(alpha = when (ring) { .86f -> .30f; .91f -> .20f; else -> .12f }), radius * .012f, point)
                }
            }
            val mark = radius * .10f
            drawLine(Color.White.copy(alpha = .8f), androidx.compose.ui.geometry.Offset(center.x, radius * .08f), androidx.compose.ui.geometry.Offset(center.x, radius * .08f + mark), strokeWidth = 2f)
            drawLine(Color.White.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(radius * .08f, center.y), androidx.compose.ui.geometry.Offset(radius * .08f + mark, center.y), strokeWidth = 2f)
            drawLine(Color.White.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(size.width - radius * .08f - mark, center.y), androidx.compose.ui.geometry.Offset(size.width - radius * .08f, center.y), strokeWidth = 2f)
            drawLine(Color.White.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(center.x, size.height - radius * .08f - mark), androidx.compose.ui.geometry.Offset(center.x, size.height - radius * .08f), strokeWidth = 2f)

            val columns = 10
            val dotSpacing = radius * .045f
            for (x in -columns..columns) {
                val envelope = (1f - kotlin.math.abs(x) / columns.toFloat()).pow(.72f)
                val live = levels.getOrElse((x + columns).coerceIn(0, levels.lastIndex)) { 0f }
                val height = (envelope * (4f + live * 3f) + 1f).toInt()
                for (y in -height..height) {
                    val distance = kotlin.math.abs(y) / height.coerceAtLeast(1).toFloat()
                    if (distance < .95f) {
                        drawCircle(
                            Color.White.copy(alpha = (.55f + (1f - distance) * .45f).coerceIn(0f, 1f)),
                            radius * .018f,
                            androidx.compose.ui.geometry.Offset(center.x + x * dotSpacing, center.y - radius * .18f + y * dotSpacing),
                        )
                    }
                }
            }
            drawCircle(NothingRed, radius * .024f, androidx.compose.ui.geometry.Offset(center.x, center.y - radius * .53f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(230.dp).offset(y = 50.dp)) {
            Text(
                "IDENTIFY",
                modifier = Modifier.fillMaxWidth(),
                color = NothingWhite,
                fontSize = 18.sp,
                letterSpacing = 4.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "TAP TO START",
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF3B3B3B),
                fontSize = 12.sp,
                letterSpacing = 2.5.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

