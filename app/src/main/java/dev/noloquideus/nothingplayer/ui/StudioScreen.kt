package dev.noloquideus.nothingplayer.ui

import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.visualEnvelope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Usb
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.size
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository
import dev.noloquideus.nothingplayer.progress.ProgressBarSettings
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.settings.LiveCoverRepository
import dev.noloquideus.nothingplayer.settings.LiveCoverSettings
import dev.noloquideus.nothingplayer.settings.linkedTo
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.components.LiveCoverPreview
import dev.noloquideus.nothingplayer.ui.components.StyledProgressBar
import dev.noloquideus.nothingplayer.ui.components.NothingSegmentedControl
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionButton
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionStage
import dev.noloquideus.nothingplayer.ui.recognition.rememberRecognitionAppearance
import dev.noloquideus.nothingplayer.recognition.RecognitionButtonStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphStatus
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.glyph.GlyphSettings
import dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfile
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfileRepository
import dev.noloquideus.nothingplayer.equalizer.FrequencyResponseCalculator
import dev.noloquideus.nothingplayer.equalizer.effectiveSettings
import androidx.compose.ui.graphics.PathEffect
import kotlin.math.pow
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import dev.noloquideus.nothingplayer.playback.CrossfadePreset
import dev.noloquideus.nothingplayer.playback.PlaybackState
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.style.TextOverflow
import dev.noloquideus.nothingplayer.ui.theme.DesignHeader
import dev.noloquideus.nothingplayer.ui.theme.DesignTile
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.mixer.CrossfadeGraph
import kotlinx.coroutines.flow.combine
import kotlin.math.log2
import dev.noloquideus.nothingplayer.settings.tr

/**
 * The complete, screen-facing Studio snapshot.
 *
 * Studio has several independent repositories (Glyph, EQ and playback). Keeping
 * their values together prevents each tile from observing a different partial
 * snapshot during a settings update and gives the screen a single lifecycle-aware
 * subscription.
 */
data class EffectiveStudioState(
    val glyphSettings: GlyphSettings = GlyphSettings(),
    val glyphPresets: List<CustomGlyphPreset> = emptyList(),
    val glyphFrame: GlyphFrame = GlyphFrame.blank(),
    val glyphStatus: GlyphStatus = GlyphStatus.Disabled,
    val equalizer: EqualizerSettings = EqualizerSettings(),
    val signalMetrics: AudioSignalMetrics = AudioSignalMetrics.DEFAULT,
    val inputSignalMetrics: AudioSignalMetrics = AudioSignalMetrics.DEFAULT,
    val playback: PlaybackState = PlaybackState(),
) {
    val selectedPreset: CustomGlyphPreset?
        get() = glyphPresets.firstOrNull { it.id == glyphSettings.customPresetId }

    val glyphIsLive: Boolean
        get() = glyphFrame.brightness.any { it > .02f } && glyphStatus !is GlyphStatus.SystemDisabled

    val pitchSemitones: Int
        get() = (12f * log2(playback.pitch.coerceAtLeast(.0001f))).toInt()
}

@Composable
fun StudioScreen(
    playerViewModel: PlayerViewModel,
    glyphViewModel: GlyphViewModel,
    equalizerViewModel: EqualizerViewModel,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenGlyph: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenAudioLab: () -> Unit,
    onOpenMixer: () -> Unit,
    onOpenDspPerformance: () -> Unit,
    onOpenDeviceProfiles: () -> Unit,
    onOpenLiveCover: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenRecognitionStyle: () -> Unit,
    onOpenSmartGain: () -> Unit,
    onOpenDspBattle: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenPureAudio: () -> Unit,
    progressBarSettings: ProgressBarSettingsRepository,
    audioDeviceProfiles: AudioDeviceProfileRepository,
    initialVisual: Boolean = false,
) {
    val effectiveStudioStateFlow = remember(playerViewModel, glyphViewModel, equalizerViewModel) {
        combine(
            glyphViewModel.settings,
            glyphViewModel.presets,
            glyphViewModel.frame,
            glyphViewModel.glyphStatus,
            equalizerViewModel.settings,
            equalizerViewModel.signalMetrics,
            equalizerViewModel.inputSignalMetrics,
            playerViewModel.playbackState,
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            EffectiveStudioState(
                glyphSettings = values[0] as GlyphSettings,
                glyphPresets = values[1] as List<CustomGlyphPreset>,
                glyphFrame = values[2] as GlyphFrame,
                glyphStatus = values[3] as GlyphStatus,
                equalizer = values[4] as EqualizerSettings,
                signalMetrics = values[5] as AudioSignalMetrics,
                inputSignalMetrics = values[6] as AudioSignalMetrics,
                playback = values[7] as PlaybackState,
            )
        }
    }
    val studioState by effectiveStudioStateFlow.collectAsStateWithLifecycle(
        initialValue = EffectiveStudioState(),
    )
    val staticFrame = remember(studioState.glyphSettings.mode, studioState.selectedPreset) {
        studioState.selectedPreset?.let { GlyphFrame(CustomGlyphPreset.MATRIX_SIZE, CustomGlyphPreset.MATRIX_SIZE, it.mask) }
            ?: staticGlyphFrame(studioState.glyphSettings.mode)
    }

    val theme = LocalDesignState.current.active
    val columns = theme.columns.coerceIn(1, 4)
    var visual by rememberSaveable(initialVisual) { mutableStateOf(initialVisual) }
    val tiles = theme.orderedTiles(if (visual) listOf(
        DesignTile.STUDIO_GLYPH, DesignTile.STUDIO_COVER, DesignTile.STUDIO_PROGRESS, DesignTile.STUDIO_RECOGNIZE,
    ) else listOf(
        DesignTile.STUDIO_EQ, DesignTile.STUDIO_DSP,
        DesignTile.STUDIO_AUDIO_LAB, DesignTile.STUDIO_MIXER, DesignTile.STUDIO_SPEED, DesignTile.HUB_ACOUSTIC,
        DesignTile.STUDIO_SMART_GAIN, DesignTile.STUDIO_DSP_BATTLE, DesignTile.STUDIO_SIGNAL_PATH, DesignTile.STUDIO_PURE_AUDIO,
    ))
    val progress by progressBarSettings.settings.collectAsStateWithLifecycle(initialValue = ProgressBarSettings())
    val context = LocalContext.current.applicationContext
    val coverRepo = remember(context) { LiveCoverRepository(context) }
    val cover by coverRepo.settings.collectAsStateWithLifecycle(initialValue = LiveCoverSettings())
    val coverPreview = cover.linkedTo(progress, NothingRed.toArgb())
    val gap = theme.spacing.dp

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(theme.headerTitle(DesignHeader.STUDIO, tr("STUDIO")), onBack = if (initialVisual) onBack else null, headerAtStart = true) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 180.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
                NothingSegmentedControl(listOf(tr("Sound"), tr("Visual")), if (visual) 1 else 0, { visual = it == 1 },
                    selectedColor = MaterialTheme.colorScheme.primary, selectedContentColor = MaterialTheme.colorScheme.onPrimary)
                Text(tr(if (visual) "Make music visible" else "Shape your sound"), color = theme.muted, style = MaterialTheme.typography.bodyMedium)
                tiles.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { id ->
                            key(id) {
                                val modifier = Modifier.weight(1f).aspectRatio(if (columns == 1) 1.65f else 1f)
                                when (id) {
                                    DesignTile.STUDIO_GLYPH -> StudioGlyphTile(
                                        if (studioState.glyphIsLive) studioState.glyphFrame else staticFrame,
                                        onOpenGlyph, modifier,
                                    )
                                    DesignTile.STUDIO_COVER -> StudioNamedTile(id, "Live Cover", onOpenLiveCover, modifier) {
                                        LiveCoverPreview(coverPreview, Modifier.fillMaxSize())
                                    }
                                    DesignTile.STUDIO_PROGRESS -> StudioNamedTile(id, tr("Player progress"), onOpenProgress, modifier) {
                                        StyledProgressBar("studio-progress", 55_000L, 160_000L, false, progress.barStyle, progress.segmentStyle,
                                            animatePreview = true, intensity = progress.intensity, colorArgb = progress.colorArgb, reactionMode = progress.reactionMode,
                                            height = if (progress.barStyle == ProgressBarStyle.RADIAL) 90.dp else 44.dp, onSeekFinished = {})
                                    }
                                    DesignTile.STUDIO_RECOGNIZE -> StudioNamedTile(id, tr("Recognition button"), onOpenRecognitionStyle, modifier) {
                                        val recognition = rememberRecognitionAppearance()
                                        val style by recognition.buttonStyle.collectAsStateWithLifecycle(initialValue = RecognitionButtonStyle.DEFAULT)
                                        RecognitionButton(style, RecognitionStage.LISTENING, Modifier.fillMaxSize(), demo = true, animate = false)
                                    }
                                    DesignTile.HUB_ACOUSTIC -> StudioAcousticTile(audioDeviceProfiles, onOpenDeviceProfiles, modifier)
                                    DesignTile.STUDIO_EQ -> StudioAudioFxTile(studioState.equalizer, onOpenEqualizer, modifier)
                                    DesignTile.STUDIO_DSP -> StudioDspPerformanceTile(onOpenDspPerformance, modifier)
                                    DesignTile.STUDIO_AUDIO_LAB -> StudioAudioLabTile(studioState.inputSignalMetrics, studioState.signalMetrics, onOpenAudioLab, modifier)
                                    DesignTile.STUDIO_MIXER -> StudioMixerTile(
                                        studioState.playback.crossfadeEnabled, studioState.playback.crossfadeDurationMs,
                                        studioState.playback.crossfadePreset, onOpenMixer, modifier,
                                    )
                                    DesignTile.STUDIO_SPEED -> StudioSpeedTile(studioState.playback.speed, studioState.pitchSemitones, onOpenAudio, modifier)
                                    DesignTile.STUDIO_SMART_GAIN -> StudioAudioToolTile(id, tr("SMART GAIN"), tr("Loudness and headroom"), Icons.Default.Tune, onOpenSmartGain, modifier)
                                    DesignTile.STUDIO_DSP_BATTLE -> StudioAudioToolTile(id, tr("DSP BATTLE"), tr("Compare sound profiles · A/B & ABX"), Icons.Default.CompareArrows, onOpenDspBattle, modifier)
                                    DesignTile.STUDIO_SIGNAL_PATH -> StudioAudioToolTile(id, tr("SIGNAL PATH"), tr("Source to output"), Icons.Default.AccountTree, onOpenSignalPath, modifier)
                                    DesignTile.STUDIO_PURE_AUDIO -> StudioAudioToolTile(id, tr("PURE AUDIO"), tr("Direct USB playback"), Icons.Default.Usb, onOpenPureAudio, modifier)
                                    else -> Unit
                                }
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun StudioAudioToolTile(
    id: DesignTile, title: String, subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit, modifier: Modifier,
) {
    StudioNamedTile(id, title, onClick, modifier) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = LocalStudioAccent.current, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(8.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StudioAcousticTile(repository: AudioDeviceProfileRepository, onClick: () -> Unit, modifier: Modifier) {
    val profile by repository.activeProfile.collectAsStateWithLifecycle()
    val output by repository.currentOutput.collectAsStateWithLifecycle(initialValue = null)
    val current = profile
    val enabled = current?.let { it.correctionEnabled && it.correctionStrength > 0f } == true
    val raw = remember(current) { acousticSamples(current?.settings) }
    val corrected = remember(current, enabled) { acousticSamples(if (enabled) current?.effectiveSettings else null) }
    val rawDisplay = visualEnvelope(MotionEffect.STUDIO_ACOUSTIC, raw, epsilon = .01f)
    val correctedDisplay = visualEnvelope(MotionEffect.STUDIO_ACOUSTIC, corrected, epsilon = .01f)
    StudioNamedTile(DesignTile.HUB_ACOUSTIC, tr("ACOUSTIC LAB"), onClick, modifier) {
        val accent = LocalStudioAccent.current
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.fillMaxWidth().weight(1f)) {
                val midY = size.height / 2f
                for (i in 0..4) {
                    val y = size.height * i / 4f
                    drawLine(muted.copy(alpha = if (i == 2) .45f else .14f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                for (i in 1..5) {
                    val x = size.width * i / 6f
                    drawLine(muted.copy(alpha = .14f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
                fun curve(values: List<Float>) = Path().apply {
                    values.forEachIndexed { index, db ->
                        val x = size.width * index / (values.size - 1).coerceAtLeast(1)
                        val y = midY - (db / 18f).coerceIn(-1f, 1f) * size.height * .45f
                        if (index == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                if (current != null) drawPath(curve(rawDisplay.value), muted.copy(alpha = .72f),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                drawPath(curve(correctedDisplay.value), if (enabled) accent else muted.copy(alpha = .72f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                if (enabled) {
                    val last = correctedDisplay.value.lastOrNull() ?: 0f
                    drawCircle(accent, 3.dp.toPx(), Offset(size.width - 3.dp.toPx(), midY - (last / 18f).coerceIn(-1f, 1f) * size.height * .45f))
                }
            }
            Text(current?.name ?: output?.name ?: tr("Phone speaker"), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(tr(if (enabled) "Correction on" else "Correction off"), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, color = if (enabled) accent else muted)
        }
    }
}

private fun acousticSamples(settings: EqualizerSettings?): List<Float> = List(48) { i ->
    if (settings == null) 0f else FrequencyResponseCalculator.responseDb(settings, (20.0 * 1000.0.pow(i / 47.0)).toFloat())
}

@Composable
private fun StudioGlyphTile(frame: GlyphFrame, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(DesignTile.STUDIO_GLYPH, "GLYPH", onClick, modifier) {
        MiniGlyphMatrix(frame, Modifier.fillMaxSize())
    }
}


@Composable
private fun StudioAudioFxTile(settings: EqualizerSettings, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(DesignTile.STUDIO_EQ, tr("EQUALIZER"), onClick, modifier) {
        EqualizerMiniGraph(settings.gains, settings.preampDb, settings.enabled, Modifier.fillMaxSize())
    }
}


@Composable
private fun StudioSpeedTile(speed: Float, pitchSemitones: Int, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(DesignTile.STUDIO_SPEED, tr("SPEED / PITCH"), onClick, modifier) {
        val numbers = visualEnvelope(MotionEffect.STUDIO_NUMBERS, listOf(speed, pitchSemitones.toFloat()), epsilon = .005f)
        Box(Modifier.fillMaxSize()) {
            SpeedPitchDial(speed, pitchSemitones, Modifier.fillMaxSize())
            val (shownSpeed, shownPitch) = numbers.value
            Text(
                "${"%.2f".format(shownSpeed)}× · ${"%+.0f".format(shownPitch)} st",
                Modifier.align(Alignment.BottomCenter),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}


@Composable
private fun StudioAudioLabTile(input: AudioSignalMetrics, output: AudioSignalMetrics, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(DesignTile.STUDIO_AUDIO_LAB, tr("AUDIO LAB"), onClick, modifier) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("IN"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            AudioLabMiniMonitor(input, Modifier.fillMaxWidth().weight(1f))
            Text(tr("OUT"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            AudioLabMiniMonitor(output, Modifier.fillMaxWidth().weight(1f))
            if (output.excludesSystemPostEffect) {
                Text(tr("AudioFX post-effect is outside Media3 PCM"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}


@Composable
private fun StudioMixerTile(enabled: Boolean, durationMs: Long, preset: CrossfadePreset, onClick: () -> Unit, modifier: Modifier) {
    StudioNamedTile(DesignTile.STUDIO_MIXER, tr("MIXER"), onClick, modifier) {
        CrossfadeGraph(durationMs, enabled, preset, Modifier.fillMaxSize(), accent = LocalStudioAccent.current)
    }
}


@Composable
private fun StudioDspPerformanceTile(onClick: () -> Unit, modifier: Modifier) {
    val snapshot by DspPerformanceMonitor.snapshot.collectAsStateWithLifecycle()
    StudioNamedTile(DesignTile.STUDIO_DSP, tr("DSP PERFORMANCE"), onClick, modifier) {
        val liveTint = visualEnvelope(MotionEffect.STUDIO_DSP_STATUS, listOf(if (snapshot.live) 1f else 0f))
        Box(Modifier.fillMaxSize()) {
            StudioDspLoadChart(snapshot.history, snapshot.live, Modifier.fillMaxSize())
            Text(
                if (snapshot.live) tr("LIVE") else tr("WAITING"),
                Modifier.align(Alignment.BottomEnd),
                color = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.onSurfaceVariant, Color(0xFF3FC98A), liveTint.value[0]),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}


@Composable
private fun StudioNamedTile(id: DesignTile, title: String, onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val theme = LocalDesignState.current.active
    val tile = theme.resolveTile(id, title)
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = tile.surface.copy(alpha = tile.alpha),
        contentColor = theme.text,
        shape = RoundedCornerShape(tile.radius.dp),
    ) {
        Column(Modifier.fillMaxSize().padding(tile.padding.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tile.title, color = theme.text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CompositionLocalProvider(LocalStudioAccent provides tile.accent) { content() }
            }
        }
    }
}

private val LocalStudioAccent = staticCompositionLocalOf { Color(0xFFFF3B30) }


@Composable
private fun StudioDspLoadChart(history: FloatArray, live: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val limitY = size.height * 0.2f
        drawLine(Color(0x66FF3B30), Offset(0f, limitY), Offset(size.width, limitY), strokeWidth = 2f)
        if (!live || history.size < 2) return@Canvas
        val path = Path()
        history.forEachIndexed { index, value ->
            val x = size.width * index / (history.size - 1).coerceAtLeast(1)
            val y = size.height * (1f - value.coerceIn(0f, 1.2f) / 1.2f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, Color(0xFF3FC98A), style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}


@Composable
private fun MiniGlyphMatrix(frame: GlyphFrame, modifier: Modifier) {
    val glyphTint = LocalStudioAccent.current
    val brightness = visualEnvelope(MotionEffect.STUDIO_GLYPH, frame.brightness, riseMillis = 25, fallMillis = 60)
    Canvas(modifier) {
        val cell = minOf(size.width / frame.width, size.height / frame.height)
        val left = (size.width - frame.width * cell) / 2f
        val top = (size.height - frame.height * cell) / 2f
        val displayedBrightness = brightness.value
        frame.brightness.forEachIndexed { index, brightness ->
            val x = index % frame.width
            val y = index / frame.width
            val level = displayedBrightness.getOrElse(index) { brightness }.coerceIn(0f, 1f)
            drawCircle(glyphTint.copy(alpha = .14f + level * .86f), cell * (.22f + level * .13f), Offset(left + (x + .5f) * cell, top + (y + .5f) * cell))
        }
    }
}

@Composable
private fun EqualizerMiniGraph(gains: List<Float>, preampDb: Float, enabled: Boolean, modifier: Modifier) {
    val accent = LocalStudioAccent.current
    val scheme = MaterialTheme.colorScheme
    val displayed = visualEnvelope(MotionEffect.STUDIO_EQ, gains + preampDb)
    Canvas(modifier) {
        val values = displayed.value
        val baseline = size.height * .76f
        val centerY = size.height * .53f
        val barColor = if (enabled) accent else scheme.onSurfaceVariant
        val columnWidth = size.width / gains.size.coerceAtLeast(1)
        repeat(5) { row ->
            val y = size.height * (.18f + row * .14f)
            repeat(gains.size.coerceAtLeast(1)) { column ->
                drawCircle(scheme.outlineVariant, 1.2.dp.toPx(), Offset((column + .5f) * columnWidth, y))
            }
        }
        repeat(gains.size) { index ->
            val gain = values.getOrElse(index) { gains[index] }
            val x = (index + .5f) * columnWidth
            val endY = centerY - gain.coerceIn(-1f, 1f) * size.height * .27f
            drawLine(scheme.outline, Offset(x, baseline), Offset(x, size.height * .16f), 1.dp.toPx())
            drawLine(barColor, Offset(x, baseline), Offset(x, endY), 4.dp.toPx())
            drawCircle(scheme.onSurface.copy(alpha = if (enabled) .95f else .45f), 2.5.dp.toPx(), Offset(x, endY))
        }
        val preampX = ((values.last() + 12f) / 18f).coerceIn(0f, 1f) * size.width
        drawCircle(accent, 3.dp.toPx(), Offset(preampX, size.height * .9f))
    }
}

@Composable
private fun SpeedPitchDial(speed: Float, pitchSemitones: Int, modifier: Modifier) {
    val accent = LocalStudioAccent.current
    val scheme = MaterialTheme.colorScheme
    val values = visualEnvelope(MotionEffect.STUDIO_NUMBERS, listOf(speed, pitchSemitones.toFloat()))
    Canvas(modifier) {
        val (visualSpeed, visualPitch) = values.value
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * .34f
        val topLeft = Offset(center.x - radius, center.y - radius)
        val diameter = Size(radius * 2f, radius * 2f)
        drawArc(scheme.outlineVariant, 135f, 270f, false, topLeft, diameter, style = Stroke(4.dp.toPx()))
        drawArc(accent, 135f, ((visualSpeed - .5f) / 1.5f).coerceIn(0f, 1f) * 270f, false, topLeft, diameter, style = Stroke(4.dp.toPx()))
        val pitchRadius = radius * .72f
        val pitchTopLeft = Offset(center.x - pitchRadius, center.y - pitchRadius)
        val pitchSize = Size(pitchRadius * 2f, pitchRadius * 2f)
        drawArc(scheme.outline, 135f, 270f, false, pitchTopLeft, pitchSize, style = Stroke(3.dp.toPx()))
        drawArc(scheme.onSurface, 135f, ((visualPitch + 12f) / 24f).coerceIn(0f, 1f) * 270f, false, pitchTopLeft, pitchSize, style = Stroke(3.dp.toPx()))
        drawLine(scheme.onSurface, center, Offset(center.x, center.y - radius * .62f), strokeWidth = 3.dp.toPx())
        drawCircle(scheme.onSurface, 4.dp.toPx(), center)
    }
}

@Composable
private fun AudioLabMiniMonitor(metrics: AudioSignalMetrics, modifier: Modifier) {
    val available = metrics.available
    val displayed = visualEnvelope(MotionEffect.STUDIO_METER, listOf(
            meterLevel(metrics.leftPeakDbfs, available),
            meterLevel(metrics.rightPeakDbfs, available),
            meterLevel(metrics.shortTermLoudnessDbfs, available),
            meterLevel(metrics.truePeakDbtp, available),
    ), riseMillis = 20, fallMillis = 130)
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier) {
        val rowHeight = size.height / 4.6f
        displayed.value.forEachIndexed { index, value ->
            drawDotMeter(value, rowHeight * (index + 1.1f), size.width, index == 3, scheme.outlineVariant, scheme.onSurface, scheme.error)
        }
        if (metrics.clipping && available) drawCircle(scheme.error, 4.dp.toPx(), Offset(size.width - 5.dp.toPx(), 5.dp.toPx()))
    }
}

private fun DrawScope.drawDotMeter(value: Float, y: Float, width: Float, peak: Boolean, track: Color, level: Color, warning: Color) {
    val count = 16
    val step = width / count
    val filled = (value * count).toInt().coerceIn(0, count)
    repeat(count) { index ->
        val x = (index + .5f) * step
        val color = when {
            index >= filled -> track
            peak -> if (index >= count - 3) warning else level
            index >= count - 3 -> Color(0xFFE9B63F)
            else -> Color(0xFF3FC98A)
        }
        drawCircle(color, if (index < filled) 3.dp.toPx() else 1.5.dp.toPx(), Offset(x, y))
    }
}

private fun meterLevel(value: Float, available: Boolean): Float = if (available && value.isFinite()) ((value + 60f) / 60f).coerceIn(0f, 1f) else 0f

private fun staticGlyphFrame(mode: GlyphMode): GlyphFrame = GlyphFrame(13, 13, List(169) { index ->
    val x = index % 13
    val y = index / 13
    val center = 6f
    val distance = kotlin.math.hypot(x - center, y - center)
    val lit = when (mode) {
        GlyphMode.BEAT -> distance < 4f
        GlyphMode.BASS -> y >= 7 && x in 3..9
        GlyphMode.WAVE -> kotlin.math.abs(y - center - kotlin.math.sin(x * 1.15f) * 2.6f) < 1f
        GlyphMode.SPECTRUM, GlyphMode.EQUALIZER -> y >= 11 - ((x * 7) % 11)
        GlyphMode.PULSE -> kotlin.math.abs(distance - 4.2f) < 1f
        GlyphMode.VU_METER -> kotlin.math.abs(y - center) < 1f
        GlyphMode.RIPPLE -> kotlin.math.abs(distance - 2.6f) < .75f || kotlin.math.abs(distance - 5.2f) < .75f
        GlyphMode.STARFIELD -> ((x * 17 + y * 11) % 13) < 2
        GlyphMode.DUAL_BARS -> x == 4 || x == 8
        GlyphMode.HEARTBEAT -> kotlin.math.abs(y - (center - kotlin.math.sin(x * .9f) * 2.8f)) < .8f
        GlyphMode.VINYL -> kotlin.math.abs(distance - 4.2f) < .8f || distance < 1.3f
        GlyphMode.BLACK_HOLE -> kotlin.math.abs(distance - 3.9f) < .8f && distance > 2f
        GlyphMode.RAIN -> y >= 11 - ((x * 5) % 11)
        GlyphMode.FIREWORKS -> kotlin.math.abs(distance - 4f) < .8f || x == 6 || y == 6
        GlyphMode.DNA -> kotlin.math.abs(y - center - kotlin.math.sin(x * .8f) * 3.2f) < .8f || kotlin.math.abs(y - center + kotlin.math.sin(x * .8f) * 3.2f) < .8f
        GlyphMode.PROGRESS -> kotlin.math.abs(distance - 4.2f) < .8f && x >= center
        GlyphMode.BASS_DROP -> distance < 3.2f && y >= center
    }
    if (lit) 1f else 0f
})
