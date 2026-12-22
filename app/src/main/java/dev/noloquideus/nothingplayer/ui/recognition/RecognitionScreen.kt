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
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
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
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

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
        if (granted) vm.start(null) else vm.showMessage(trNow("Microphone permission is required"))
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.start(uri)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(LocalDesignState.current.active.headerTitle(DesignHeader.IDENTIFY, tr("RECOGNIZE")), tr("Recognize nearby music or an audio file"), { vm.cancel(); onBack() }) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().height(410.dp), contentAlignment = Alignment.Center) {
                    IdentifyButton(
                        enabled = !state.busy,
                        listening = state.busy,
                        levels = state.levels,
                        progress = state.progress,
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.start(null)
                            else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                        },
                    )
                }
                val motion = LocalMotionSettings.current
                val overlay = MotionEffect.RECOGNITION_OVERLAY
                val result = MotionEffect.RECOGNITION_RESULT
                val controlsBlur by animateDpAsState(if (state.busy) 16.dp else 0.dp, motion.tween(overlay, 350), label = "recognition-controls-blur")
                AnimatedVisibility(
                    visible = !state.busy,
                    enter = if (motion.enabled(overlay)) fadeIn(motion.tween(overlay, 250)) + scaleIn(motion.tween(overlay, 250), initialScale = .96f) else EnterTransition.None,
                    exit = if (motion.enabled(overlay)) fadeOut(motion.tween(overlay, 350)) + shrinkVertically(motion.tween(overlay, 350)) else ExitTransition.None,
                ) {
                    Row(
                        Modifier.fillMaxWidth().blur(controlsBlur),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                            Text(tr("SHAZAM SETTINGS"))
                        }
                        OutlinedButton(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f)) {
                            Text(tr("FROM FILE"))
                        }
                    }
                }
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
private fun IdentifyButton(enabled: Boolean, listening: Boolean, levels: List<Float>, progress: Float, onClick: () -> Unit) {
    val motion = LocalMotionSettings.current
    val scale by animateFloatAsState(
        if (listening) 1.08f else 1f,
        motion.tween(MotionEffect.RECOGNITION_BUTTON, 500),
        label = "identify-scale",
    )
    val captureProgress by animateFloatAsState(
        progress.coerceIn(0f, 1f), motion.tween(MotionEffect.RECOGNITION_PROGRESS, 120),
        label = "identify-capture-progress",
    )
    val wave = MotionEffect.RECOGNITION_WAVE
    val waveEnabled = listening && motion.enabled(wave) && motion.duration(wave, 2600) > 0 && motion.duration(wave, 900) > 0
    val (phase, pulse) = if (waveEnabled) {
        val transition = rememberInfiniteTransition(label = "identify-animation")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(motion.tween(wave, 2600, defaultEasing = LinearEasing)),
            label = "identify-phase",
        )
        val pulse by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(motion.tween(wave, 900, defaultEasing = LinearEasing), RepeatMode.Reverse),
            label = "identify-pulse",
        )
        phase to pulse
    } else 0f to 0f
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
            drawCircle(NothingBlack, radius, center)
            drawCircle(NothingSurface, radius * .76f, center)
            if (listening && captureProgress > 0f) {
                val inset = radius * .16f
                drawArc(
                    color = NothingRed.copy(alpha = .8f),
                    startAngle = -90f,
                    sweepAngle = captureProgress * 360f,
                    useCenter = false,
                    topLeft = center - androidx.compose.ui.geometry.Offset(radius - inset, radius - inset),
                    size = androidx.compose.ui.geometry.Size((radius - inset) * 2f, (radius - inset) * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
            listOf(.86f to 54, .91f to 64, .96f to 72).forEachIndexed { ringIndex, (ring, count) ->
                repeat(count) { index ->
                    val angle = (index.toFloat() / count) * (2f * Math.PI.toFloat())
                    val ringPulse = if (listening) pulse * .012f * (ringIndex + 1) else 0f
                    val animatedRing = ring + ringPulse
                    val point = androidx.compose.ui.geometry.Offset(
                        center.x + kotlin.math.cos(angle) * radius * animatedRing,
                        center.y + kotlin.math.sin(angle) * radius * animatedRing,
                    )
                    val distance = kotlin.math.abs(kotlin.math.sin((angle - phase) * 1.5f))
                    val baseAlpha = when (ring) { .86f -> .30f; .91f -> .20f; else -> .12f }
                    val highlight = if (listening) (1f - distance) * .55f else 0f
                    drawCircle(NothingWhite.copy(alpha = (baseAlpha + highlight).coerceIn(0f, .9f)), radius * .012f, point)
                }
            }
            if (listening) {
                val accentAngle = phase * .85f - Math.PI.toFloat() / 2f
                drawCircle(
                    NothingRed,
                    radius * .024f,
                    androidx.compose.ui.geometry.Offset(
                        center.x + kotlin.math.cos(accentAngle) * radius * .91f,
                        center.y + kotlin.math.sin(accentAngle) * radius * .91f,
                    ),
                )
            }
            val mark = radius * .10f
            drawLine(NothingWhite.copy(alpha = .8f), androidx.compose.ui.geometry.Offset(center.x, radius * .08f), androidx.compose.ui.geometry.Offset(center.x, radius * .08f + mark), strokeWidth = 2f)
            drawLine(NothingWhite.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(radius * .08f, center.y), androidx.compose.ui.geometry.Offset(radius * .08f + mark, center.y), strokeWidth = 2f)
            drawLine(NothingWhite.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(size.width - radius * .08f - mark, center.y), androidx.compose.ui.geometry.Offset(size.width - radius * .08f, center.y), strokeWidth = 2f)
            drawLine(NothingWhite.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(center.x, size.height - radius * .08f - mark), androidx.compose.ui.geometry.Offset(center.x, size.height - radius * .08f), strokeWidth = 2f)

            val columns = 10
            val dotSpacing = radius * .045f
            for (x in -columns..columns) {
                val envelope = (1f - kotlin.math.abs(x) / columns.toFloat()).pow(.72f)
                val live = levels.getOrNull((x + columns).coerceAtMost(levels.lastIndex)) ?: 0f
                val wave = if (waveEnabled) (kotlin.math.sin(phase * 2.2f + x * .8f) + 1f) * .8f else 0f
                val height = (envelope * (4f + live * 3f + wave) + 1f).toInt()
                for (y in -height..height) {
                    val distance = kotlin.math.abs(y) / height.coerceAtLeast(1).toFloat()
                    if (distance < .95f) {
                        drawCircle(
                            NothingWhite.copy(alpha = (.55f + (1f - distance) * .45f).coerceIn(0f, 1f)),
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
                tr("IDENTIFY"),
                modifier = Modifier.fillMaxWidth(),
                color = NothingWhite,
                fontSize = 18.sp,
                letterSpacing = 4.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                tr("TAP TO START"),
                modifier = Modifier.fillMaxWidth(),
                color = NothingGray,
                fontSize = 12.sp,
                letterSpacing = 2.5.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

