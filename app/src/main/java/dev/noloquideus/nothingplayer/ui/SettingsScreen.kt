package dev.noloquideus.nothingplayer.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.update.AppUpdateController
import dev.noloquideus.nothingplayer.update.parseChangelog
import dev.noloquideus.nothingplayer.update.UpdateScanSweepMs
import dev.noloquideus.nothingplayer.update.UpdateTilePhase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.BuildConfig
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressSegmentStyle
import dev.noloquideus.nothingplayer.progress.ProgressReactionMode
import dev.noloquideus.nothingplayer.progress.DEFAULT_PROGRESS_COLOR
import dev.noloquideus.nothingplayer.progress.PROGRESS_THEME_ACCENT
import dev.noloquideus.nothingplayer.ui.components.RgbColorField
import androidx.compose.ui.graphics.toArgb
import dev.noloquideus.nothingplayer.recognition.RecognitionRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionSource
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionStyleLink
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionStyleSettings
import dev.noloquideus.nothingplayer.settings.ApiKeyStore
import dev.noloquideus.nothingplayer.settings.AppLanguage
import dev.noloquideus.nothingplayer.settings.AppLanguageStore
import dev.noloquideus.nothingplayer.settings.LocalAppLanguage
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.components.StyledProgressBar
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.settings.PlaybackPreferences
import dev.noloquideus.nothingplayer.ui.library.LibraryViewModel
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicViewModel
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.LocalUpdateMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.MotionLabPage
import dev.noloquideus.nothingplayer.ui.motion.MotionSettingsExample
import dev.noloquideus.nothingplayer.ui.motion.VisualizationFpsExample
import dev.noloquideus.nothingplayer.ui.motion.MotionResetAllButton
import dev.noloquideus.nothingplayer.ui.motion.MotionStyle
import dev.noloquideus.nothingplayer.ui.motion.MotionSwitch
import dev.noloquideus.nothingplayer.ui.motion.motionPress
import dev.noloquideus.nothingplayer.ui.theme.DesignFont
import dev.noloquideus.nothingplayer.ui.theme.DesignHeader
import dev.noloquideus.nothingplayer.ui.theme.DesignTile
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.theme.ThemeStudioScreen
import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import dev.noloquideus.nothingplayer.ui.theme.NothingDarkGray
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.media3.common.Player
import dev.noloquideus.nothingplayer.settings.trNow

private enum class SettingsPage { HUB, LANGUAGE, APPEARANCE, PROGRESS_STYLE, RECOGNITION_STYLE, THEME_STUDIO, MOTION, MOTION_LAB, PLAYBACK, STORAGE, PERFORMANCE, PRIVACY, PERMISSIONS, ABOUT, EXPERIMENTAL }

private enum class AboutSection { MAIN, PROJECT, CHANGELOG, BUILD, ROADMAP }

private enum class SettingsGlyph { APPEARANCE, LANGUAGE, INTEGRATIONS, PLAYBACK, STORAGE, PERFORMANCE, PRIVACY, ABOUT, EXPERIMENTAL }

private val tileShape = RoundedCornerShape(18.dp)

@Composable
fun SettingsScreen(
    libraryViewModel: LibraryViewModel,
    onBack: () -> Unit,
    onOpenWrapped: () -> Unit,
    onOpenBackup: () -> Unit,
    progressBarSettings: ProgressBarSettingsRepository,
    playback: PlaybackConnection,
    recognitionRepository: RecognitionRepository,
    remoteMusicViewModel: RemoteMusicViewModel,
    connectedServices: Int,
    onOpenIntegrations: () -> Unit,
    onOpenRemote: () -> Unit,
) {
    var pageName by rememberSaveable { mutableStateOf(SettingsPage.HUB.name) }
    var aboutName by rememberSaveable { mutableStateOf(AboutSection.MAIN.name) }
    val motion = LocalMotionSettings.current
    val theme = LocalDesignState.current.active
    val pageStates = rememberSaveableStateHolder()
    val page = SettingsPage.valueOf(pageName)
    val aboutSection = AboutSection.valueOf(aboutName)
    fun openPage(next: SettingsPage) { pageName = next.name }
    fun openAbout(next: AboutSection) { aboutName = next.name }
    var protectionOpen by remember { mutableStateOf(false) }
    val protectionBusy by libraryViewModel.libraryProtectionBusy.collectAsStateWithLifecycle()
    val progress by progressBarSettings.settings.collectAsStateWithLifecycle(initialValue = dev.noloquideus.nothingplayer.progress.ProgressBarSettings())
    var storageUsed by remember { mutableStateOf(deviceStorageUsed()) }
    LaunchedEffect(page) { storageUsed = deviceStorageUsed() }
    val language = LocalAppLanguage.current
    val languageName = if (language == AppLanguage.RUSSIAN) "Русский" else "English"
    val exportFolder = rememberLauncherForActivityResult(PersistableTree()) { uri ->
        if (uri != null) libraryViewModel.exportLibrary(uri)
    }
    val libraryFolder = rememberLauncherForActivityResult(PersistableTree()) { uri ->
        if (uri != null) libraryViewModel.prepareLibraryMove(uri)
    }
    val savedFilesFolder = rememberLauncherForActivityResult(PersistableTree()) { uri ->
        if (uri != null) libraryViewModel.prepareSavedFilesMove(uri)
    }
    val backupFolder = rememberLauncherForActivityResult(PersistableTree()) { uri ->
        if (uri != null) libraryViewModel.prepareBackupMove(uri)
    }
    val storageMovePrompt by libraryViewModel.storageMovePrompt.collectAsStateWithLifecycle()
    BackHandler {
        when {
            page == SettingsPage.ABOUT && aboutSection != AboutSection.MAIN -> openAbout(AboutSection.MAIN)
            page == SettingsPage.PERMISSIONS -> openPage(SettingsPage.PRIVACY)
            page == SettingsPage.MOTION_LAB -> openPage(SettingsPage.MOTION)
            page == SettingsPage.THEME_STUDIO || page == SettingsPage.PROGRESS_STYLE || page == SettingsPage.RECOGNITION_STYLE -> openPage(SettingsPage.APPEARANCE)
            page == SettingsPage.MOTION -> openPage(SettingsPage.APPEARANCE)
            page == SettingsPage.HUB -> onBack()
            else -> {
                openPage(SettingsPage.HUB)
                openAbout(AboutSection.MAIN)
            }
        }
    }
    Surface(Modifier.fillMaxSize(), color = NothingBlack) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp)) {
            SettingsHeader(
                title = when {
                    page == SettingsPage.ABOUT && aboutSection == AboutSection.PROJECT -> "NOTHING PLAYER"
                    page == SettingsPage.ABOUT && aboutSection == AboutSection.CHANGELOG -> "CHANGELOG"
                    page == SettingsPage.ABOUT && aboutSection == AboutSection.BUILD -> "BUILD"
                    page == SettingsPage.ABOUT && aboutSection == AboutSection.ROADMAP -> "ROADMAP"
                    page == SettingsPage.ABOUT -> "ABOUT"
                    page == SettingsPage.LANGUAGE -> "LANGUAGE"
                    page == SettingsPage.APPEARANCE -> "APPEARANCE"
                    page == SettingsPage.PROGRESS_STYLE -> tr("PLAYER PROGRESS")
                    page == SettingsPage.RECOGNITION_STYLE -> tr("RECOGNITION BUTTON")
                    page == SettingsPage.THEME_STUDIO -> motionLabel("THEME STUDIO", "СТУДИЯ ТЕМ")
                    page == SettingsPage.MOTION_LAB -> motionLabel("MOTION LAB", "ЛАБОРАТОРИЯ АНИМАЦИЙ")
                    page == SettingsPage.MOTION -> motionLabel("MOTION", "АНИМАЦИИ")
                    page == SettingsPage.PLAYBACK -> "PLAYBACK"
                    page == SettingsPage.STORAGE -> "STORAGE"
                    page == SettingsPage.PERFORMANCE -> "DIAGNOSTICS"
                    page == SettingsPage.PRIVACY -> "PRIVACY"
                    page == SettingsPage.PERMISSIONS -> "PERMISSIONS"
                    page == SettingsPage.EXPERIMENTAL -> "EXPERIMENTAL"
                    else -> theme.headerTitle(DesignHeader.SETTINGS, tr("SETTINGS"))
                },
                alignStart = page == SettingsPage.ABOUT,
                showDots = page == SettingsPage.ABOUT && aboutSection == AboutSection.MAIN,
                onBack = {
                    when {
                        page == SettingsPage.ABOUT && aboutSection != AboutSection.MAIN -> openAbout(AboutSection.MAIN)
                        page == SettingsPage.PERMISSIONS -> openPage(SettingsPage.PRIVACY)
                        page == SettingsPage.MOTION_LAB -> openPage(SettingsPage.MOTION)
                        page == SettingsPage.THEME_STUDIO || page == SettingsPage.PROGRESS_STYLE || page == SettingsPage.RECOGNITION_STYLE -> openPage(SettingsPage.APPEARANCE)
                        page == SettingsPage.MOTION -> openPage(SettingsPage.APPEARANCE)
                        page == SettingsPage.HUB -> onBack()
                        else -> {
                            openPage(SettingsPage.HUB)
                            openAbout(AboutSection.MAIN)
                        }
                    }
                },
            )
            AnimatedContent(
                targetState = page to aboutSection,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    fadeIn(motion.tween(MotionEffect.SETTINGS_PAGE)) togetherWith fadeOut(motion.tween(MotionEffect.SETTINGS_PAGE, 140))
                },
                label = "settings-page",
            ) { (shownPage, shownAbout) ->
                pageStates.SaveableStateProvider(shownPage.name + ":" + shownAbout.name) {
                    if (shownPage == SettingsPage.HUB) {
                        Column(Modifier.fillMaxSize()) {
                            SettingsHub(progress.barStyle, languageName, connectedServices, storageUsed, onOpenIntegrations) { openPage(it) }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 168.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            when (shownPage) {
                                SettingsPage.LANGUAGE -> LanguagePage()
                                SettingsPage.APPEARANCE -> AppearancePage(
                                    progress,
                                    onOpenProgress = { openPage(SettingsPage.PROGRESS_STYLE) },
                                    onOpenRecognitionStyle = { openPage(SettingsPage.RECOGNITION_STYLE) },
                                    onOpenMotion = { openPage(SettingsPage.MOTION) },
                                    onOpenThemeStudio = { openPage(SettingsPage.THEME_STUDIO) },
                                )
                                SettingsPage.PROGRESS_STYLE -> ProgressStylePage(progressBarSettings, progress)
                                SettingsPage.RECOGNITION_STYLE -> RecognitionStyleSettings()
                                SettingsPage.MOTION -> MotionPage { openPage(SettingsPage.MOTION_LAB) }
                                SettingsPage.MOTION_LAB -> MotionLabPage()
                                SettingsPage.PLAYBACK -> PlaybackPage(playback)
                                SettingsPage.STORAGE -> StoragePage(storageUsed, protectionBusy, libraryViewModel, { libraryFolder.launch(null) }, { savedFilesFolder.launch(null) }, { backupFolder.launch(null) }, onOpenBackup) { protectionOpen = true }
                                SettingsPage.PERFORMANCE -> PerformancePage()
                                SettingsPage.PRIVACY -> PrivacyPage(onOpenWrapped, recognitionRepository, remoteMusicViewModel) { openPage(SettingsPage.PERMISSIONS) }
                                SettingsPage.PERMISSIONS -> PermissionsPage()
                                SettingsPage.ABOUT -> AboutPage(shownAbout) { openAbout(it) }
                                SettingsPage.EXPERIMENTAL -> ExperimentalPage(onOpenRemote)
                                SettingsPage.THEME_STUDIO -> ThemeStudioScreen()
                                SettingsPage.HUB -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
    if (protectionOpen) {
        AlertDialog(
            onDismissRequest = { protectionOpen = false },
            title = { Text(tr("LIBRARY PROTECTION")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Downloaded MP3 and lyrics are stored in Download/Nothing Player. Imported audio stays in its original folder. Export creates a separate copy."))
                    libraryViewModel.musicBackupWarning()?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(onClick = { protectionOpen = false; exportFolder.launch(null) }, enabled = !protectionBusy) {
                    Text(tr("EXPORT LIBRARY"))
                }
            },
            dismissButton = { Button(onClick = { protectionOpen = false }) { Text(tr("CLOSE")) } },
        )
    }
    storageMovePrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { libraryViewModel.cancelStorageMove() },
            title = { Text(tr("MOVE FILES")) },
            text = { Text(tr("Move %d files (%s)?").format(prompt.files, formatMoveSize(prompt.bytes)) + "\n" + prompt.uri.toString()) },
            confirmButton = {
                Button(onClick = { libraryViewModel.confirmStorageMove() }, enabled = !protectionBusy) {
                    Text(tr("MOVE"))
                }
            },
            dismissButton = { Button(onClick = { libraryViewModel.cancelStorageMove() }) { Text(tr("CANCEL")) } },
        )
    }
}


@Composable
private fun SettingsHeader(title: String, onBack: () -> Unit, alignStart: Boolean = false, showDots: Boolean = false) {
    val motion = LocalMotionSettings.current
    val theme = LocalDesignState.current.active
    val scale = theme.headingScale
    val headingFont = theme.headingFont.settingsFont()
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = if (alignStart) NothingWhite else NothingRed)
        }
        if (alignStart) {
            Text(tr(title), color = NothingWhite, fontFamily = headingFont, fontWeight = FontWeight.Black, fontSize = ((if (showDots) 34f else 22f) * scale).sp, letterSpacing = 0.4.sp)
            if (showDots) {
                Spacer(Modifier.width(12.dp))
                Canvas(Modifier.weight(1f).height(8.dp)) { drawDotRow() }
            }
        } else {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = title,
                    transitionSpec = { fadeIn(motion.tween(MotionEffect.SETTINGS_TITLE)) togetherWith fadeOut(motion.tween(MotionEffect.SETTINGS_TITLE, 120)) },
                    label = "settings-title",
                ) { shownTitle ->
                    Text(tr(shownTitle), color = NothingWhite, fontFamily = headingFont, fontWeight = FontWeight.Black, fontSize = (28f * scale).sp, letterSpacing = 1.sp)
                }
            }
            Spacer(Modifier.size(48.dp))
        }
    }
}


@Composable
private fun ColumnScope.SettingsHub(
    barStyle: ProgressBarStyle,
    languageName: String,
    connectedServices: Int,
    storageUsed: String,
    onOpenIntegrations: () -> Unit,
    onOpen: (SettingsPage) -> Unit,
) {
    val theme = LocalDesignState.current.active
    val tiles = listOf(
        SettingsTileEntry(DesignTile.SET_APPEARANCE, "APPEARANCE", SettingsGlyph.APPEARANCE, "Themes & motion") { onOpen(SettingsPage.APPEARANCE) },
        SettingsTileEntry(DesignTile.SET_LANGUAGE, "LANGUAGE", SettingsGlyph.LANGUAGE, languageName) { onOpen(SettingsPage.LANGUAGE) },
        SettingsTileEntry(DesignTile.SET_INTEGRATIONS, "INTEGRATIONS", SettingsGlyph.INTEGRATIONS, serviceCountLabel(connectedServices), onOpenIntegrations),
        SettingsTileEntry(DesignTile.SET_PLAYBACK, "PLAYBACK", SettingsGlyph.PLAYBACK, "Resume & queue") { onOpen(SettingsPage.PLAYBACK) },
        SettingsTileEntry(DesignTile.SET_STORAGE, "STORAGE", SettingsGlyph.STORAGE, storageUsed) { onOpen(SettingsPage.STORAGE) },
        SettingsTileEntry(DesignTile.SET_DIAGNOSTICS, "DIAGNOSTICS", SettingsGlyph.PERFORMANCE, "System report") { onOpen(SettingsPage.PERFORMANCE) },
        SettingsTileEntry(DesignTile.SET_PRIVACY, "PRIVACY", SettingsGlyph.PRIVACY, "Data & permissions") { onOpen(SettingsPage.PRIVACY) },
        SettingsTileEntry(DesignTile.SET_ABOUT, "ABOUT", SettingsGlyph.ABOUT, BuildConfig.VERSION_NAME.substringBefore('-')) { onOpen(SettingsPage.ABOUT) },
        SettingsTileEntry(DesignTile.SET_EXPERIMENTAL, "EXPERIMENTAL", SettingsGlyph.EXPERIMENTAL, "Experimental functions") { onOpen(SettingsPage.EXPERIMENTAL) },
    ).associateBy { it.id }
    val ordered = theme.orderedTiles(tiles.keys.toList())
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val columns = theme.columns.coerceIn(1, 3)
        val gap = theme.spacing.dp
        val tileWidth = ((maxWidth - gap * (columns - 1)) / columns).coerceAtLeast(1.dp)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 168.dp),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            ordered.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { id ->
                        val entry = tiles.getValue(id)
                        SettingsTile(
                            id = id,
                            title = tr(entry.title),
                            glyph = entry.glyph,
                            modifier = Modifier.width(tileWidth).height(tileWidth.coerceIn(94.dp, 210.dp)),
                            subtitle = entry.subtitle,
                            barStyle = barStyle,
                            links = connectedServices,
                            onClick = entry.onClick,
                        )
                    }
                }
            }
        }
    }
}

private fun DesignFont.settingsFont(): FontFamily = when (this) {
    DesignFont.NOTHING, DesignFont.SANS -> FontFamily.SansSerif
    DesignFont.MONO -> FontFamily.Monospace
    DesignFont.SERIF -> FontFamily.Serif
}

private data class SettingsTileEntry(
    val id: DesignTile,
    val title: String,
    val glyph: SettingsGlyph,
    val subtitle: String? = null,
    val onClick: () -> Unit,
)

@Composable
private fun SettingsTile(
    id: DesignTile,
    title: String,
    glyph: SettingsGlyph,
    modifier: Modifier,
    subtitle: String? = null,
    barStyle: ProgressBarStyle = ProgressBarStyle.WAVEFORM,
    links: Int = 0,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val tileMotion = LocalMotionSettings.current
    val theme = LocalDesignState.current.active
    val tile = theme.resolveTile(id, title)
    val shape = RoundedCornerShape(tile.radius.dp)
    val rest = tile.surface.copy(alpha = tile.alpha)
    val pressedSurface = androidx.compose.ui.graphics.lerp(tile.surface, tile.accent, .10f).copy(alpha = tile.alpha)
    val color by animateColorAsState(if (pressed) pressedSurface else rest, tileMotion.tween(MotionEffect.TILE_COLOR), label = "settings-tile-surface")
    val border by animateColorAsState(if (pressed) tile.accent.copy(alpha = .30f) else theme.border.copy(alpha = .48f), tileMotion.tween(MotionEffect.TILE_COLOR), label = "settings-tile-border")
    Column(
        modifier.motionPress(source).clip(shape).background(color).border(1.dp, border, shape)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(tile.padding.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tile.title, color = theme.text, fontFamily = theme.headingFont.settingsFont(), fontWeight = FontWeight.Bold, fontSize = (12f * theme.headingScale).sp, letterSpacing = 0.2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = tile.accent, modifier = Modifier.size(16.dp))
        }
        if (subtitle != null) {
            Text(tr(subtitle), color = tile.accent, fontSize = (11f * theme.bodyScale).sp, modifier = Modifier.padding(top = 2.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        SettingsGlyphArt(glyph, Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp), barStyle, links, tile.accent)
    }
}

@Composable
private fun SettingsGlyphArt(glyph: SettingsGlyph, modifier: Modifier, barStyle: ProgressBarStyle, links: Int, accent: Color) {
    Canvas(modifier) {
        when (glyph) {
            SettingsGlyph.APPEARANCE -> drawAppearancePreview(barStyle, accent)
            SettingsGlyph.LANGUAGE -> drawLanguageMark()
            SettingsGlyph.INTEGRATIONS -> drawIntegrationGraph(links, accent)
            SettingsGlyph.PLAYBACK -> drawPlaybackMark(accent)
            SettingsGlyph.STORAGE -> drawStorageStack(accent)
            SettingsGlyph.PERFORMANCE -> drawPerformanceChip(accent)
            SettingsGlyph.PRIVACY -> drawPrivacyLock(accent)
            SettingsGlyph.ABOUT -> drawVinyl()
            SettingsGlyph.EXPERIMENTAL -> drawExperimentalMark(accent)
        }
    }
}


private fun DrawScope.drawAppearancePreview(style: ProgressBarStyle, accent: Color = NothingRed) {
    when (style) {
        ProgressBarStyle.EQUALIZER -> {
            val levels = listOf(0.35f, 0.62f, 0.48f, 0.8f, 0.55f, 0.92f)
            val gap = 5.dp.toPx()
            val width = (size.width - gap * (levels.size - 1)) / levels.size
            val bottom = size.height * 0.92f
            levels.forEachIndexed { index, level ->
                val barHeight = size.height * 0.7f * level
                drawRoundRect(
                    if (index >= levels.lastIndex - 1) accent else NothingWhite,
                    Offset(index * (width + gap), bottom - barHeight),
                    Size(width, barHeight),
                    CornerRadius(2.dp.toPx()),
                )
            }
        }
        ProgressBarStyle.WAVEFORM -> {
            val path = Path()
            val steps = 28
            val mid = size.height * 0.62f
            val amplitude = size.height * 0.28f
            path.moveTo(0f, mid)
            for (step in 0..steps) {
                val x = size.width * step / steps
                val wave = kotlin.math.sin(step / 3.2) * amplitude * (0.45f + (step.toFloat() / steps) * 0.55f)
                path.lineTo(x, mid - wave.toFloat())
            }
            drawPath(path, NothingWhite, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(accent, 4.dp.toPx(), Offset(size.width * 0.72f, mid))
        }
        ProgressBarStyle.RADIAL -> {
            val diameter = size.minDimension * 0.72f
            val topLeft = Offset((size.width - diameter) / 2f, size.height * 0.18f)
            drawArc(Color(0xFF3A3A3A), 150f, 240f, false, topLeft, Size(diameter, diameter), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
            drawArc(accent, 150f, 150f, false, topLeft, Size(diameter, diameter), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
        }
        ProgressBarStyle.LINE -> {
            val y = size.height * 0.62f
            drawLine(Color(0xFF3A3A3A), Offset(0f, y), Offset(size.width, y), 4.dp.toPx(), StrokeCap.Round)
            drawLine(accent, Offset(0f, y), Offset(size.width * 0.62f, y), 4.dp.toPx(), StrokeCap.Round)
            drawCircle(NothingWhite, 5.dp.toPx(), Offset(size.width * 0.62f, y))
        }
        ProgressBarStyle.RECTANGLE -> {
            val colors = listOf(Color.White, Color.White, Color(0xFFD5D5D5), Color(0xFF8A8A8A), accent, accent, accent)
            val gap = 4.dp.toPx()
            val height = 16.dp.toPx()
            val width = (size.width - gap * (colors.size - 1)) / colors.size
            val top = size.height * 0.62f
            colors.forEachIndexed { index, color ->
                drawRoundRect(color, Offset(index * (width + gap), top), Size(width, height), CornerRadius(3.dp.toPx()))
            }
        }
    }
}


private fun DrawScope.drawLanguageMark() {
    val russian = dev.noloquideus.nothingplayer.settings.AppLanguageStore.current == AppLanguage.RUSSIAN
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        textSize = size.height.coerceAtMost(42.dp.toPx()) * 0.72f
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
    }
    val slash = android.graphics.Paint(paint).apply { color = android.graphics.Color.parseColor("#E51D2A") }
    val baseline = size.height * 0.78f
    paint.color = if (russian) android.graphics.Color.parseColor("#8A8A8A") else android.graphics.Color.WHITE
    drawContext.canvas.nativeCanvas.drawText("A", size.width * 0.02f, baseline, paint)
    drawContext.canvas.nativeCanvas.drawText("/", size.width * 0.34f, baseline, slash)
    paint.color = if (russian) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#8A8A8A")
    drawContext.canvas.nativeCanvas.drawText("Я", size.width * 0.52f, baseline, paint)
}


private fun DrawScope.drawIntegrationGraph(links: Int, accent: Color = NothingRed) {
    val center = Offset(size.width * 0.5f, size.height * 0.55f)
    val nodes = listOf(
        Offset(size.width * 0.18f, size.height * 0.28f),
        Offset(size.width * 0.82f, size.height * 0.22f),
        Offset(size.width * 0.16f, size.height * 0.78f),
        Offset(size.width * 0.78f, size.height * 0.8f),
    )
    nodes.forEachIndexed { index, node ->
        val live = index < links
        drawLine(if (live) accent else NothingWhite, center, node, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        if (live) drawCircle(accent, 5.dp.toPx(), node) else drawCircle(NothingWhite, 7.dp.toPx(), node, style = Stroke(2.dp.toPx()))
    }
    drawCircle(accent, 8.dp.toPx(), center)
}


private fun DrawScope.drawPlaybackMark(accent: Color = NothingRed) {
    val top = size.height * 0.22f
    val triangle = Path().apply {
        moveTo(size.width * 0.08f, top)
        lineTo(size.width * 0.34f, size.height * 0.55f)
        lineTo(size.width * 0.08f, size.height * 0.88f)
        close()
    }
    drawPath(triangle, NothingWhite, style = Stroke(2.dp.toPx()))
    drawLine(accent, Offset(size.width * 0.46f, top), Offset(size.width * 0.46f, size.height * 0.9f), 2.dp.toPx())
    val bars = listOf(0.28f, 0.42f, 0.34f, 0.62f, 0.78f)
    bars.forEachIndexed { index, fraction ->
        val x = size.width * (0.58f + index * 0.09f)
        val barHeight = size.height * fraction
        drawRoundRect(
            if (index >= 3) accent else Color(0xFFBDBDBD),
            Offset(x, size.height * 0.9f - barHeight),
            Size(6.dp.toPx(), barHeight),
            CornerRadius(2.dp.toPx()),
        )
    }
}


private fun DrawScope.drawStorageStack(accent: Color = NothingRed) {
    val layers = listOf(NothingWhite to false, Color(0xFF8A8A8A) to true, accent to true)
    layers.forEachIndexed { index, (color, filled) ->
        val top = size.height * (0.08f + index * 0.28f)
        val path = Path().apply {
            moveTo(size.width * 0.5f, top)
            lineTo(size.width * 0.92f, top + 16.dp.toPx())
            lineTo(size.width * 0.5f, top + 32.dp.toPx())
            lineTo(size.width * 0.08f, top + 16.dp.toPx())
            close()
        }
        if (filled) drawPath(path, color) else drawPath(path, color, style = Stroke(2.dp.toPx()))
    }
}


private fun DrawScope.drawPerformanceChip(accent: Color = NothingRed) {
    val left = size.width * 0.22f
    val top = size.height * 0.18f
    val chip = Size(size.width * 0.56f, size.height * 0.64f)
    drawRoundRect(NothingWhite, Offset(left, top), chip, CornerRadius(10.dp.toPx()), style = Stroke(2.dp.toPx()))
    repeat(4) { column ->
        repeat(3) { row ->
            val point = Offset(left + chip.width * (0.22f + column * 0.18f), top + chip.height * (0.28f + row * 0.22f))
            drawCircle(if ((column + row) % 2 == 0) accent else Color(0xFF3A3A3A), 3.dp.toPx(), point)
        }
    }
    val ticks = listOf(0.18f, 0.4f, 0.62f, 0.84f)
    ticks.forEach { fraction ->
        drawLine(NothingWhite, Offset(left + chip.width * fraction, top - 8.dp.toPx()), Offset(left + chip.width * fraction, top - 2.dp.toPx()), 1.5.dp.toPx())
        drawLine(NothingWhite, Offset(left + chip.width * fraction, top + chip.height + 2.dp.toPx()), Offset(left + chip.width * fraction, top + chip.height + 8.dp.toPx()), 1.5.dp.toPx())
    }
}


private fun DrawScope.drawPrivacyLock(accent: Color = NothingRed) {
    val bodyTop = size.height * 0.42f
    drawRoundRect(NothingWhite, Offset(size.width * 0.22f, bodyTop), Size(size.width * 0.56f, size.height * 0.5f), CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx()))
    drawArc(NothingWhite, 200f, 140f, false, Offset(size.width * 0.32f, size.height * 0.08f), Size(size.width * 0.36f, size.height * 0.48f), style = Stroke(2.dp.toPx()))
    drawCircle(accent, 4.dp.toPx(), Offset(size.width * 0.5f, bodyTop + size.height * 0.22f))
}


private fun DrawScope.drawVinyl() {
    drawGroovedVinyl(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.38f)
}


private fun DrawScope.drawExperimentalMark(accent: Color = NothingRed) {
    val stroke = 2.dp.toPx()
    val left = size.width * 0.28f
    val right = size.width * 0.72f
    val top = size.height * 0.16f
    val neck = size.height * 0.42f
    val bottom = size.height * 0.84f
    val path = Path().apply {
        moveTo(left + size.width * 0.08f, top)
        lineTo(right - size.width * 0.08f, top)
        lineTo(right - size.width * 0.08f, neck)
        lineTo(right, bottom)
        lineTo(left, bottom)
        lineTo(left + size.width * 0.08f, neck)
        close()
    }
    drawPath(path, NothingWhite, style = Stroke(stroke, cap = StrokeCap.Round))
    drawLine(accent, Offset(left + size.width * 0.1f, size.height * 0.62f), Offset(right - size.width * 0.1f, size.height * 0.62f), stroke, StrokeCap.Round)
    drawCircle(accent, 3.dp.toPx(), Offset(size.width * 0.5f, size.height * 0.72f))
}


private fun DrawScope.drawGroovedVinyl(center: Offset, radius: Float, accent: Color = NothingRed) {
    drawCircle(NothingBlack, radius, center)
    drawCircle(NothingWhite, radius, center, style = Stroke(1.5.dp.toPx()))
    listOf(0.82f, 0.68f, 0.54f, 0.4f).forEach { scale ->
        drawCircle(Color(0xFFBDBDBD), radius * scale, center, style = Stroke(1.dp.toPx()))
    }
    drawCircle(accent, radius * 0.22f, center)
    drawCircle(Color(0xFF2A2A2A), radius * 0.05f, center)
}


private fun DrawScope.drawDotRow() {
    val count = 8
    val radius = 1.6.dp.toPx()
    val gap = if (count == 1) 0f else (size.width - radius * 2f) / (count - 1)
    repeat(count) { index ->
        drawCircle(NothingWhite.copy(alpha = 0.35f + (index.toFloat() / count) * 0.45f), radius, Offset(radius + gap * index, size.height / 2f))
    }
}


private fun DrawScope.drawUpdateArrows() {
    drawArc(NothingRed, 30f, 250f, false, Offset(size.width * 0.12f, size.height * 0.12f), Size(size.width * 0.76f, size.height * 0.76f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    drawCircle(NothingRed, 2.dp.toPx(), Offset(size.width * 0.78f, size.height * 0.28f))
}


private enum class UpdateMatrixKind { SCAN, ARROW, CHECK, RING, OFFLINE, ALERT }


private fun DrawScope.drawUpdateMatrix(kind: UpdateMatrixKind, scan: Float, color: Color) {
    val count = 13
    val gap = size.minDimension * 0.035f
    val cell = (size.minDimension - gap * (count - 1)) / count
    val span = cell * count + gap * (count - 1)
    val left = (size.width - span) / 2f
    val top = (size.height - span) / 2f
    for (row in 0 until count) {
        for (column in 0 until count) {
            drawCircle(
                if (matrixDot(kind, row, column, scan)) color else Color(0xFF303030),
                cell / 2f,
                Offset(left + column * (cell + gap) + cell / 2f, top + row * (cell + gap) + cell / 2f),
            )
        }
    }
}


private fun matrixDot(kind: UpdateMatrixKind, row: Int, column: Int, scan: Float): Boolean {
    val x = column - 6f
    val y = row - 6f
    val distance = hypot(x, y)
    return when (kind) {
        UpdateMatrixKind.SCAN -> abs(row - scan) <= 1.15f
        UpdateMatrixKind.ARROW -> (column in 5..7 && row in 2..8) || (row in 7..10 && abs(column - 6) <= 10 - row) || (row == 11 && column in 2..10)
        UpdateMatrixKind.CHECK -> (row in 5..9 && abs(column - (row - 3)) <= 1) || (column in 6..11 && abs(row - (12 - column)) <= 1)
        UpdateMatrixKind.RING -> {
            val angle = atan2(y, x)
            val needle = (scan / 12f) * (PI.toFloat() * 2f) - PI.toFloat()
            val delta = atan2(sin(angle - needle), cos(angle - needle))
            distance in 4.2f..5.8f && abs(delta) < 1.05f
        }
        UpdateMatrixKind.OFFLINE -> distance in 4.2f..5.7f || (abs(x - y) < 0.85f && distance < 5.6f)
        UpdateMatrixKind.ALERT -> (column == 6 && row in 2..8) || (column == 6 && row == 11)
    }
}


private fun DrawScope.drawSheet(accent: Color = NothingRed) {
    drawRoundRect(accent, Offset(size.width * 0.22f, size.height * 0.12f), Size(size.width * 0.56f, size.height * 0.76f), CornerRadius(3.dp.toPx()), style = Stroke(2.dp.toPx()))
    repeat(3) { index ->
        val y = size.height * (0.32f + index * 0.16f)
        drawLine(accent, Offset(size.width * 0.34f, y), Offset(size.width * 0.66f, y), 1.5.dp.toPx())
    }
}


private fun DrawScope.drawRoadmap(accent: Color = NothingRed) {
    val stroke = 2.dp.toPx()
    val node = 3.4.dp.toPx()
    val left = size.width * 0.28f
    val right = size.width * 0.74f
    val top = size.height * 0.16f
    val mid = size.height * 0.5f
    val bottom = size.height * 0.84f
    drawLine(accent, Offset(left, top + node), Offset(left, mid), stroke, StrokeCap.Round)
    drawLine(accent, Offset(left, mid), Offset(right - node, mid), stroke, StrokeCap.Round)
    drawLine(accent, Offset(left, mid), Offset(left, bottom - node), stroke, StrokeCap.Round)
    drawCircle(accent, node, Offset(left, top))
    drawCircle(accent, node, Offset(right, mid), style = Stroke(stroke))
    drawCircle(accent, node, Offset(left, bottom), style = Stroke(stroke))
}


private fun DrawScope.drawCodeMark(accent: Color = NothingRed) {
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.parseColor("#E51D2A")
        textSize = size.minDimension * 0.55f
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.MONOSPACE
    }
    drawContext.canvas.nativeCanvas.drawText("</>", size.width / 2f, size.height * 0.72f, paint)
}


private fun DrawScope.drawGear() {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = size.minDimension * 0.28f
    drawCircle(NothingRed, radius, center, style = Stroke(1.6.dp.toPx()))
    drawCircle(NothingRed, radius * 0.34f, center)
    repeat(8) { index ->
        val angle = index * PI / 4.0
        val inner = radius * 0.82f
        val outer = radius * 1.48f
        drawLine(
            NothingRed,
            Offset(center.x + cos(angle).toFloat() * inner, center.y + sin(angle).toFloat() * inner),
            Offset(center.x + cos(angle).toFloat() * outer, center.y + sin(angle).toFloat() * outer),
            1.7.dp.toPx(),
            StrokeCap.Round,
        )
    }
}


private fun DrawScope.drawCopyMark() {
    drawRoundRect(NothingWhite, Offset(size.width * 0.28f, size.height * 0.08f), Size(size.width * 0.58f, size.height * 0.58f), CornerRadius(2.dp.toPx()), style = Stroke(1.6.dp.toPx()))
    drawRoundRect(NothingWhite, Offset(size.width * 0.08f, size.height * 0.32f), Size(size.width * 0.58f, size.height * 0.58f), CornerRadius(2.dp.toPx()), style = Stroke(1.6.dp.toPx()))
}


private fun DrawScope.drawLocalDevice() {
    drawRoundRect(NothingRed, Offset(size.width * 0.22f, size.height * 0.18f), Size(size.width * 0.56f, size.height * 0.64f), CornerRadius(4.dp.toPx()), style = Stroke(2.dp.toPx()))
    drawCircle(NothingRed, 2.dp.toPx(), Offset(size.width * 0.5f, size.height * 0.7f))
}


private fun DrawScope.drawShield() {
    val path = Path().apply {
        moveTo(size.width * 0.5f, size.height * 0.12f)
        lineTo(size.width * 0.82f, size.height * 0.28f)
        lineTo(size.width * 0.74f, size.height * 0.68f)
        lineTo(size.width * 0.5f, size.height * 0.88f)
        lineTo(size.width * 0.26f, size.height * 0.68f)
        lineTo(size.width * 0.18f, size.height * 0.28f)
        close()
    }
    drawPath(path, NothingRed, style = Stroke(2.dp.toPx()))
}


@Composable
private fun LanguagePage() {
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsIntro(tr("App language"), tr("Choose the language used by the interface."))
        SettingsPanel(accent = true) {
            Text(tr("CURRENT LANGUAGE"), color = NothingGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(if (language == AppLanguage.RUSSIAN) "Русский / RU" else "English / EN", color = NothingWhite, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text(tr("Settings · Playback · Library"), color = NothingGray, fontSize = 13.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LanguageChoice("EN", "English", "Settings · Library · Now playing", language == AppLanguage.ENGLISH, Modifier.weight(1f)) { AppLanguageStore.set(context, AppLanguage.ENGLISH) }
            LanguageChoice("RU", "Русский", "Настройки · Библиотека · Сейчас играет", language == AppLanguage.RUSSIAN, Modifier.weight(1f)) { AppLanguageStore.set(context, AppLanguage.RUSSIAN) }
        }
    }
}


@Composable
private fun LanguageChoice(code: String, label: String, preview: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(tileShape).background(if (selected) NothingRed.copy(alpha = .12f) else NothingSurface).border(if (selected) 2.dp else 1.dp, if (selected) NothingRed else LocalDesignState.current.active.border, tileShape).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(code, color = if (selected) NothingRed else NothingWhite, fontWeight = FontWeight.Bold)
            Text(if (selected) "●" else "○", color = if (selected) NothingRed else NothingGray, fontSize = 18.sp)
        }
        Text(label, color = NothingWhite, fontWeight = FontWeight.Bold)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NothingBlack).padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            preview.split(" · ").forEachIndexed { index, text -> Text(text, color = if (index == 0) NothingRed else NothingWhite, fontSize = 12.sp) }
        }
    }
}


@Composable
private fun AppearancePage(
    progress: dev.noloquideus.nothingplayer.progress.ProgressBarSettings,
    onOpenProgress: () -> Unit,
    onOpenRecognitionStyle: () -> Unit,
    onOpenMotion: () -> Unit,
    onOpenThemeStudio: () -> Unit,
) {
    val design = LocalDesignState.current
    val theme = design.active
    val selectedName = design.presets.firstOrNull { it.id == design.selectedPresetId }?.name ?: tr("Custom theme")
    SettingsIntro(tr("Make it yours"), tr("Choose how the player looks, moves and displays playback progress."))
    SettingsSectionLabel(tr("THEME"))
    SettingsPanel(accent = true) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("CURRENT THEME"), color = NothingRed, style = MaterialTheme.typography.labelSmall)
                Text(selectedName, color = NothingWhite, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(tr("Colors, tiles, layout and typography"), color = NothingGray, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(theme.background, theme.surface, theme.accent).forEach { color ->
                    Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(color).border(1.dp, theme.border, RoundedCornerShape(6.dp)))
                }
            }
        }
        Button(onClick = onOpenThemeStudio, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Palette, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(motionLabel("Theme Studio", "Студия тем"))
        }
    }
    SettingsSectionLabel(tr("MOTION"))
    SettingsAction(motionLabel("Motion", "Анимации"), tr("Transitions, artwork and haptics"), icon = Icons.Default.Tune, onClick = onOpenMotion)
    SettingsSectionLabel(tr("PLAYER"))
    SettingsPanel(onClick = onOpenProgress) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(tr("Player progress"), color = NothingWhite, style = MaterialTheme.typography.titleMedium)
                Text(progress.barStyle.panelName() + " · " + tr(progress.segmentStyle.name), color = NothingRed, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = NothingRed)
        }
        StyledProgressBar("appearance-preview", 42_000L, 198_000L, false, progress.barStyle, progress.segmentStyle,
            height = if (progress.barStyle == ProgressBarStyle.RADIAL) 108.dp else 44.dp, intensity = progress.intensity, colorArgb = progress.colorArgb, reactionMode = progress.reactionMode, onSeekFinished = {})
    }
    SettingsSectionLabel(tr("RECOGNIZE"))
    RecognitionStyleLink(onOpenRecognitionStyle)
}

@Composable
private fun ProgressStylePage(progressBarSettings: ProgressBarSettingsRepository, progress: dev.noloquideus.nothingplayer.progress.ProgressBarSettings) {
    val scope = rememberCoroutineScope()
    var resetOpen by remember { mutableStateOf(false) }
    var intensityDraft by remember(progress.intensity) { mutableFloatStateOf(progress.intensity) }
    val supportsSegments = progress.barStyle in listOf(ProgressBarStyle.EQUALIZER, ProgressBarStyle.WAVEFORM, ProgressBarStyle.RADIAL)
    SettingsIntro(tr("Playback progress"), tr("Choose the default progress bar. Individual tracks and playlists can still override it."))
    SettingsPanel(accent = true) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("LIVE PREVIEW"), color = NothingRed, style = MaterialTheme.typography.labelSmall)
            Text(progress.barStyle.panelName(), color = NothingWhite, style = MaterialTheme.typography.labelLarge)
        }
        Text(tr("Example track"), color = NothingWhite, style = MaterialTheme.typography.titleMedium)
        StyledProgressBar("appearance-preview", 42_000L, 198_000L, false, progress.barStyle, progress.segmentStyle,
            height = if (progress.barStyle == ProgressBarStyle.RADIAL) 156.dp else 68.dp, animatePreview = true, intensity = intensityDraft, colorArgb = progress.colorArgb, reactionMode = progress.reactionMode, onSeekFinished = {})
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0:42", color = NothingGray, style = MaterialTheme.typography.bodySmall)
            Text("3:18", color = NothingGray, style = MaterialTheme.typography.bodySmall)
        }
    }
    SettingsSectionLabel(tr("REACTION & COLOR"))
    SettingsPanel {
        Text(tr("Music reaction"), style = MaterialTheme.typography.titleMedium, color = NothingWhite)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(ProgressReactionMode.OFF to "Off", ProgressReactionMode.PLAYED to "Played", ProgressReactionMode.ALL to "Full track").forEach { (mode, label) ->
                SettingsChoice(tr(label), progress.reactionMode == mode, Modifier.weight(1f)) {
                    scope.launch { progressBarSettings.setReactionMode(mode) }
                }
            }
        }
        Text(tr(when (progress.reactionMode) {
            ProgressReactionMode.OFF -> "The progress indicator does not react to music."
            ProgressReactionMode.PLAYED -> "Only the played section reacts to music."
            ProgressReactionMode.ALL -> "The entire indicator reacts; color still shows playback position."
        }), style = MaterialTheme.typography.bodySmall, color = NothingGray)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Music sensitivity"), style = MaterialTheme.typography.titleMedium, color = NothingWhite)
            Text("${(intensityDraft * 100).toInt()}%", color = NothingRed, style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("Controls how strongly the indicator reacts to music."), style = MaterialTheme.typography.bodySmall, color = NothingGray)
        Slider(value = intensityDraft, onValueChange = { intensityDraft = it }, valueRange = .5f..2f, steps = 14,
            enabled = supportsSegments && progress.reactionMode != ProgressReactionMode.OFF, onValueChangeFinished = { scope.launch { progressBarSettings.setIntensity(intensityDraft) } },
            modifier = Modifier.semantics { contentDescription = trNow("Music sensitivity") })
        if (!supportsSegments) Text(tr("Select a reactive style to adjust sensitivity."), color = NothingGray, style = MaterialTheme.typography.bodySmall)
        HorizontalDivider(color = NothingDarkGray)
        ProgressColorControl(progress.colorArgb, progress, intensityDraft) { scope.launch { progressBarSettings.setColor(it) } }
    }
    SettingsSectionLabel(tr("PROGRESS BAR STYLE"))
    ProgressBarStyle.entries.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { style ->
                val selected = progress.barStyle == style
                val theme = LocalDesignState.current.active
                val shape = RoundedCornerShape(16.dp)
                Column(Modifier.weight(1f).clip(shape).background(if (selected) theme.accent.copy(alpha = .12f) else theme.surface)
                    .border(if (selected) 2.dp else 1.dp, if (selected) theme.accent else theme.border.copy(alpha = .65f), shape)
                    .selectable(selected, role = Role.RadioButton, onClick = { scope.launch { progressBarSettings.setBarStyle(style) } })
                    .padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(style.panelName(), color = NothingWhite, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        if (selected) Icon(Icons.Default.Check, null, tint = NothingRed, modifier = Modifier.size(18.dp))
                    }
                    StyledProgressBar("style-" + style.name, 42_000L, 198_000L, false, style, progress.segmentStyle,
                        height = 50.dp, intensity = intensityDraft, colorArgb = progress.colorArgb, reactionMode = progress.reactionMode, onSeekFinished = {})
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    SettingsSectionLabel(tr("SEGMENTS"))
    if (supportsSegments) {
        SettingsPanel {
            Text(tr("Choose how the bars or dots are drawn."), color = NothingGray, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressSegmentStyle.entries.forEach { item ->
                    SettingsChoice(tr(item.name), progress.segmentStyle == item, Modifier.weight(1f)) { scope.launch { progressBarSettings.setSegmentStyle(item) } }
                }
            }
        }
    } else {
        SettingsNote(tr("Segment shapes are available for Equalizer, Waveform and Radial."))
    }
    SettingsSectionLabel(tr("RESET"))
    SettingsAction(tr("Reset progress style"), tr("Restore the progress bar defaults"), icon = Icons.Default.Refresh, onClick = { resetOpen = true })
    if (resetOpen) {
        AlertDialog(onDismissRequest = { resetOpen = false }, title = { Text(tr("Reset progress style?")) },
            text = { Text(tr("This restores the progress bar style. Language, sound and library stay unchanged.")) },
            confirmButton = { Button(onClick = { scope.launch { progressBarSettings.reset() }; resetOpen = false }) { Text(tr("RESET")) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { resetOpen = false }) { Text(tr("CANCEL")) } })
    }
}

@Composable
private fun ProgressColorControl(colorArgb: Int, progress: dev.noloquideus.nothingplayer.progress.ProgressBarSettings, intensity: Float, onColor: (Int) -> Unit) {
    val theme = LocalDesignState.current.active
    val current = if (colorArgb == PROGRESS_THEME_ACCENT) theme.accent else Color(colorArgb)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Progress color"), color = NothingWhite, style = MaterialTheme.typography.titleMedium)
        Box(Modifier.size(28.dp).clip(CircleShape).background(current).border(1.dp, NothingGray, CircleShape))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf(DEFAULT_PROGRESS_COLOR, 0xFFF4F3EFL.toInt(), 0xFFFFA52FL.toInt(), 0xFF34D99AL.toInt(), 0xFF3998FFL.toInt(), 0xFFB974FFL.toInt()).forEach { argb ->
            val selected = argb == colorArgb
            val label = String.format(java.util.Locale.ROOT, "#%06X", argb and 0xFFFFFF)
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Color(argb))
                    .border(if (selected) 2.dp else 1.dp, if (selected) NothingWhite else NothingDarkGray, CircleShape)
                    .semantics { contentDescription = label }
                    .selectable(selected, role = Role.RadioButton, onClick = { onColor(argb) }),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp), tint = if (argb == 0xFFF4F3EFL.toInt()) Color.Black else Color.White)
            }
        }
    }
    SettingsChoice(tr("Use theme accent"), colorArgb == PROGRESS_THEME_ACCENT, Modifier.fillMaxWidth()) { onColor(PROGRESS_THEME_ACCENT) }
    RgbColorField("Custom RGB color", current.toArgb(), preview = { draft ->
        StyledProgressBar("rgb-preview", 42_000L, 198_000L, false, progress.barStyle, progress.segmentStyle,
            height = if (progress.barStyle == ProgressBarStyle.RADIAL) 108.dp else 52.dp, animatePreview = true,
            intensity = intensity, colorArgb = draft, reactionMode = progress.reactionMode, onSeekFinished = {})
    }, onApply = onColor)
}

@Composable
private fun PlaybackPage(playback: PlaybackConnection) {
    val context = LocalContext.current
    val preferences = remember(context) { PlaybackPreferences(context) }
    var rememberPosition by remember { mutableStateOf(preferences.rememberPosition()) }
    var pauseOnDisconnect by remember { mutableStateOf(preferences.pauseOnDisconnect()) }
    var resumeAfterRestart by remember { mutableStateOf(preferences.resumeAfterRestart()) }
    val playbackState by playback.state.collectAsStateWithLifecycle()
    SettingsIntro(tr("Playback behavior"), tr("Control how listening starts, stops and resumes. Sound effects remain in Studio."))
    SettingsSectionLabel(tr("SESSION"))
    SettingsPanel {
        SettingsSwitch(tr("Resume after restart"), tr("Starts only if playback was active before the restart."), resumeAfterRestart) {
            resumeAfterRestart = it; preferences.setResumeAfterRestart(it)
        }
        HorizontalDivider(color = LocalDesignState.current.active.border.copy(alpha = .35f))
        SettingsSwitch(tr("Remember position"), tr("Restores the last position of the current track."), rememberPosition) {
            rememberPosition = it; preferences.setRememberPosition(it)
        }
    }
    SettingsSectionLabel(tr("HEADPHONES"))
    SettingsPanel {
        SettingsSwitch(tr("Pause when headphones disconnect"), tr("Pause music automatically to prevent sound from playing aloud."), pauseOnDisconnect) {
            pauseOnDisconnect = it; preferences.setPauseOnDisconnect(it)
        }
        SettingsNote(tr("Play, pause, next and previous use the system media controls."))
    }
    SettingsSectionLabel(tr("END OF QUEUE"))
    SettingsPanel {
        Text(tr("When the last track finishes"), color = NothingWhite, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsChoice(tr("Stop"), playbackState.repeatMode == Player.REPEAT_MODE_OFF, Modifier.weight(1f)) { playback.setRepeatMode(Player.REPEAT_MODE_OFF) }
            SettingsChoice(tr("Repeat"), playbackState.repeatMode == Player.REPEAT_MODE_ALL, Modifier.weight(1f)) { playback.setRepeatMode(Player.REPEAT_MODE_ALL) }
        }
        if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) SettingsNote(tr("The current track is set to repeat. Choose an option to change queue behavior."))
    }
    SettingsSectionLabel(tr("NOTIFICATIONS"))
    SettingsAction(tr("Player notification"), tr("Open system notification settings"), icon = Icons.Default.Notifications) {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}


@Composable
private fun StoragePage(
    storageUsed: String,
    busy: Boolean,
    libraryViewModel: LibraryViewModel,
    onLibraryFolder: () -> Unit,
    onSavedFiles: () -> Unit,
    onBackupFolder: () -> Unit,
    onOpenBackup: () -> Unit,
    onExport: () -> Unit,
) {
    val context = LocalContext.current
    val locations = remember(context) { dev.noloquideus.nothingplayer.data.StorageLocations(context) }
    val message by libraryViewModel.message.collectAsStateWithLifecycle()
    val disk = remember(storageUsed) { deviceStorageSnapshot() }
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    var clearOpen by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var cleared by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { cacheBytes = withContext(Dispatchers.IO) { temporaryCacheSize(context.cacheDir) } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsIntro(tr("Storage and files"), tr("Manage folders, cache and backups without losing your music."))
        SettingsPanel(accent = true) {
            Text(tr("DEVICE STORAGE"), color = NothingGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("${disk.usedLabel} / ${disk.totalLabel}", color = NothingWhite, fontWeight = FontWeight.Bold, fontSize = 28.sp)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)).background(NothingSurfaceHigh)) {
                Box(Modifier.fillMaxWidth(disk.usedFraction).height(8.dp).background(NothingRed))
            }
            Text("${tr("Used on this device")}: $storageUsed · ${tr("Free")}: ${disk.freeLabel}", color = NothingGray, fontSize = 13.sp)
            Text("${tr("Temporary cache")}: ${cacheBytes?.let(::formatMoveSize) ?: "—"}", color = NothingGray, fontSize = 13.sp)
        }
        SettingsSectionLabel(tr("FOLDERS"))
        SettingsAction(tr("Library folder"), locations.libraryPath(), enabled = !busy, onClick = onLibraryFolder)
        SettingsAction(tr("Saved files"), locations.downloadsPath(), enabled = !busy, onClick = onSavedFiles)
        SettingsAction(tr("Backup folder"), locations.backupPath(), enabled = !busy, onClick = onBackupFolder)
        SettingsNote(tr("Changing a folder moves the files that already belong to it."))
        if (!message.isNullOrBlank()) SettingsNote(message.orEmpty())
        SettingsSectionLabel(tr("MAINTENANCE"))
        SettingsAction(tr("Clear temporary cache"), cacheBytes?.let(::formatMoveSize) ?: "—", enabled = cacheBytes != null && !clearing, icon = Icons.Default.DeleteOutline, danger = true, onClick = { clearOpen = true })
        if (!cleared.isNullOrBlank()) SettingsNote(cleared.orEmpty())
        SettingsSectionLabel(tr("BACKUP"))
        SettingsAction(if (busy) tr("Library busy") else tr("Export library"), tr("Create a separate copy of the local library"), enabled = !busy, onClick = onExport)
        SettingsAction(tr("Backup and recovery"), tr("Open the existing backup flow"), onClick = onOpenBackup)
    }
    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text(tr("Clear temporary files?")) },
            text = { Text(tr("Temporary cache") + ": " + (cacheBytes?.let(::formatMoveSize) ?: "—") + "\n" + tr("Only temporary cache files are removed. The update package, music, backups and presets stay.")) },
            confirmButton = {
                val freedLabel = tr("Freed %s")
                Button(enabled = !clearing, onClick = {
                    clearOpen = false
                    clearing = true
                    scope.launch {
                        val before = cacheBytes ?: 0L
                        withContext(Dispatchers.IO) { clearTemporaryCache(context.cacheDir) }
                        val after = withContext(Dispatchers.IO) { temporaryCacheSize(context.cacheDir) }
                        cacheBytes = after
                        cleared = freedLabel.format(formatMoveSize((before - after).coerceAtLeast(0L)))
                        clearing = false
                    }
                }) { Text(tr("CLEAR")) }
            },
            dismissButton = { Button(onClick = { clearOpen = false }) { Text(tr("CANCEL")) } },
        )
    }
}


private fun formatMoveSize(bytes: Long): String {
    val kilobyte = 1024L
    val megabyte = kilobyte * 1024L
    return when {
        bytes >= megabyte -> "${bytes / megabyte} MB"
        bytes >= kilobyte -> "${bytes / kilobyte} KB"
        else -> "$bytes B"
    }
}


private class PersistableTree : ActivityResultContracts.OpenDocumentTree() {
    override fun createIntent(context: android.content.Context, input: android.net.Uri?): Intent {
        return super.createIntent(context, input).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
        )
    }
}


@Composable
private fun ExperimentalPage(onOpenOnline: () -> Unit) {
    val context = LocalContext.current
    val theme = LocalDesignState.current.active
    val gap = theme.spacing.dp
    val columns = theme.columns.coerceIn(1, 3)
    val preferences = remember { context.applicationContext.getSharedPreferences("experimental", android.content.Context.MODE_PRIVATE) }
    var experimentsEnabled by remember { mutableStateOf(preferences.getBoolean("enabled", false)) }
    var enabledIdeas by remember { mutableStateOf(preferences.getStringSet("ideas", emptySet()).orEmpty().toSet()) }
    fun setExperimentsEnabled(value: Boolean) {
        experimentsEnabled = value
        preferences.edit().putBoolean("enabled", value).apply()
        if (!value) {
            enabledIdeas = emptySet()
            preferences.edit().remove("ideas").apply()
        }
    }
    fun setIdeaEnabled(idea: ExperimentalIdea, value: Boolean) {
        enabledIdeas = if (value) enabledIdeas + idea.name else enabledIdeas - idea.name
        preferences.edit().putStringSet("ideas", enabledIdeas).apply()
    }
    var plannedIdea by remember { mutableStateOf<ExperimentalIdea?>(null) }
    fun tapIdea(idea: ExperimentalIdea, state: ExperimentalState) {
        if (state == ExperimentalState.PLANNED) {
            plannedIdea = idea
            return
        }
        if (!experimentsEnabled) return
        val enabled = idea.name in enabledIdeas
        if (!enabled) {
            setIdeaEnabled(idea, true)
            if (idea == ExperimentalIdea.ONLINE) onOpenOnline()
        } else {
            setIdeaEnabled(idea, false)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).clickable { setExperimentsEnabled(!experimentsEnabled) }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(28.dp)) { drawExperimentalMark() }
                ExperimentalBadge(tr(if (experimentsEnabled) "Enabled" else "Disabled"), experimentsEnabled)
            }
            ExperimentalFeaturesTitle(tr("Experimental features"), experimentsEnabled, 20.sp)
            Text(tr("Try upcoming features before their stable release."), color = NothingGray, style = MaterialTheme.typography.bodySmall)
        }
        val ideas = ExperimentalIdea.entries.associateBy { it.designTile }
        theme.orderedTiles(ideas.keys.toList()).chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { id ->
                    val idea = ideas.getValue(id)
                    val state = if (idea == ExperimentalIdea.ONLINE) ExperimentalState.EXPERIMENTAL else ExperimentalState.PLANNED
                    ExperimentalIdeaTile(idea, state, Modifier.weight(1f), state == ExperimentalState.PLANNED || experimentsEnabled, state != ExperimentalState.PLANNED && idea.name in enabledIdeas) { tapIdea(idea, state) }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Reset experiments"), color = NothingWhite, fontWeight = FontWeight.Bold)
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(NothingSurfaceHigh).clickable { setExperimentsEnabled(false) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(tr("Reset"), color = NothingWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
    plannedIdea?.let { idea ->
        AlertDialog(
            onDismissRequest = { plannedIdea = null },
            title = { Text(theme.resolveTile(idea.designTile, tr(idea.title())).title) },
            text = { Text(tr(idea.description())) },
            confirmButton = { Button(onClick = { plannedIdea = null }) { Text(tr("CLOSE")) } },
        )
    }
}


@Composable
private fun ExperimentalFeaturesTitle(title: String, enabled: Boolean, fontSize: androidx.compose.ui.unit.TextUnit, accent: Color = NothingRed) {
    if (!enabled) {
        Text(title, color = NothingWhite, fontWeight = FontWeight.Bold, fontSize = fontSize, maxLines = 1)
        return
    }
    val motion = LocalMotionSettings.current
    val paused = !motion.enabled(MotionEffect.EXPERIMENTAL) || motion.powerSaving
    var width by remember { mutableFloatStateOf(1f) }
    val shift: Float
    val glow: Float
    if (paused) {
        shift = 0.5f
        glow = 1f
    } else {
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(title) { entered = true }
        val animatedShift by animateFloatAsState(if (entered) 1f else 0f, motion.tween(MotionEffect.EXPERIMENTAL, defaultEasing = LinearEasing), label = "experimental-shift")
        shift = animatedShift
        glow = 1f
    }
    Text(
        title,
        modifier = Modifier.onGloballyPositioned { width = it.size.width.toFloat().coerceAtLeast(1f) },
        style = TextStyle(
            brush = Brush.linearGradient(
                colors = listOf(accent.copy(alpha = .8f), accent, androidx.compose.ui.graphics.lerp(accent, NothingWhite, .7f), accent, accent.copy(alpha = .8f)),
                start = Offset(-width * 0.7f + shift * width * 1.7f, 0f),
                end = Offset(shift * width * 1.7f, 0f),
            ),
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            shadow = Shadow(accent.copy(alpha = 0.55f + glow * 0.45f), Offset.Zero, 16f + glow * 22f),
        ),
    )
}


@Composable
private fun ExperimentalBadge(label: String, active: Boolean) {
    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (active) NothingRed.copy(alpha = 0.18f) else NothingSurfaceHigh).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Text(label, color = if (active) NothingRed else NothingGray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}


@Composable
private fun ExperimentalIdeaTile(idea: ExperimentalIdea, state: ExperimentalState, modifier: Modifier, interactive: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val theme = LocalDesignState.current.active
    val tile = theme.resolveTile(idea.designTile, tr(idea.title()))
    Column(modifier.height(118.dp).clip(RoundedCornerShape(tile.radius.dp)).background(tile.surface.copy(alpha = tile.alpha)).clickable(enabled = interactive, onClick = onClick).padding(tile.padding.dp)) {
        ExperimentalFeaturesTitle(tile.title, enabled, (12f * theme.headingScale).sp, tile.accent)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(28.dp)) { drawExperimentalIdea(idea, tile.accent) }
        }
        Text(tr(state.label), color = state.color(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}


private enum class ExperimentalIdea(val designTile: DesignTile) {
    ONLINE(DesignTile.EXP_ONLINE),
    TRANSFER(DesignTile.EXP_TRANSFER),
    DESIGN(DesignTile.EXP_DESIGN),
    IMPORT(DesignTile.EXP_IMPORT),
    SYNC(DesignTile.EXP_SYNC),
    PRELOAD(DesignTile.EXP_PRELOAD),
    RESOLVE(DesignTile.EXP_RESOLVE),
}


private fun ExperimentalIdea.title(): String = when (this) {
    ExperimentalIdea.ONLINE -> "ONLINE LISTENING"
    ExperimentalIdea.TRANSFER -> "LIBRARY TRANSFER"
    ExperimentalIdea.DESIGN -> "PERSONAL DESIGN"
    ExperimentalIdea.IMPORT -> "ADVANCED IMPORT"
    ExperimentalIdea.SYNC -> "LIBRARY SYNC"
    ExperimentalIdea.PRELOAD -> "STREAM PRELOADER"
    ExperimentalIdea.RESOLVE -> "SOURCE RESOLVER"
}


private fun ExperimentalIdea.description(): String = when (this) {
    ExperimentalIdea.ONLINE -> "Remote music sources and online playback"
    ExperimentalIdea.TRANSFER -> "Import from Spotify, Apple Music, YouTube Music and VK."
    ExperimentalIdea.DESIGN -> "Edit the appearance of the app."
    ExperimentalIdea.IMPORT -> "Import additional audio formats."
    ExperimentalIdea.SYNC -> "Sync the library between devices."
    ExperimentalIdea.PRELOAD -> "Preload tracks before playback."
    ExperimentalIdea.RESOLVE -> "Choose the source of a track automatically."
}


private enum class ExperimentalState(val label: String) {
    PLANNED("PLANNED"),
    EXPERIMENTAL("EXPERIMENTAL"),
    TESTING("TESTING"),
    STABLE("STABLE"),
}


private fun ExperimentalState.color(): Color = when (this) {
    ExperimentalState.PLANNED -> NothingGray
    ExperimentalState.EXPERIMENTAL -> Color(0xFFFF8A3D)
    ExperimentalState.TESTING -> Color(0xFF4C8DFF)
    ExperimentalState.STABLE -> Color(0xFF3DDC84)
}


private fun DrawScope.drawOnlineMark(accent: Color = NothingRed) {
    val stroke = 2.dp.toPx()
    drawArc(NothingWhite, 200f, 140f, false, Offset(size.width * 0.18f, size.height * 0.18f), Size(size.width * 0.64f, size.height * 0.64f), style = Stroke(stroke, cap = StrokeCap.Round))
    drawArc(NothingWhite, 200f, 140f, false, Offset(size.width * 0.32f, size.height * 0.32f), Size(size.width * 0.36f, size.height * 0.36f), style = Stroke(stroke, cap = StrokeCap.Round))
    drawCircle(accent, 2.4.dp.toPx(), Offset(size.width * 0.5f, size.height * 0.72f))
}


private fun DrawScope.drawExperimentalIdea(idea: ExperimentalIdea, accent: Color) {
    val stroke = 2.dp.toPx()
    when (idea) {
        ExperimentalIdea.ONLINE -> drawOnlineMark(accent)
        ExperimentalIdea.TRANSFER -> {
            drawLine(NothingGray, Offset(size.width * 0.18f, size.height * 0.38f), Offset(size.width * 0.72f, size.height * 0.38f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.58f, size.height * 0.22f), Offset(size.width * 0.78f, size.height * 0.38f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.58f, size.height * 0.54f), Offset(size.width * 0.78f, size.height * 0.38f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.82f, size.height * 0.66f), Offset(size.width * 0.28f, size.height * 0.66f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.42f, size.height * 0.5f), Offset(size.width * 0.22f, size.height * 0.66f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.42f, size.height * 0.82f), Offset(size.width * 0.22f, size.height * 0.66f), stroke, StrokeCap.Round)
        }
        ExperimentalIdea.DESIGN -> {
            drawCircle(NothingGray, size.minDimension * 0.34f, Offset(size.width * 0.5f, size.height * 0.5f), style = Stroke(stroke))
            drawCircle(NothingGray, 2.2.dp.toPx(), Offset(size.width * 0.38f, size.height * 0.4f))
            drawCircle(NothingGray, 2.2.dp.toPx(), Offset(size.width * 0.58f, size.height * 0.36f))
            drawCircle(accent, 2.2.dp.toPx(), Offset(size.width * 0.5f, size.height * 0.58f))
        }
        ExperimentalIdea.IMPORT -> {
            drawRoundRect(NothingGray, Offset(size.width * 0.28f, size.height * 0.16f), Size(size.width * 0.44f, size.height * 0.68f), CornerRadius(3.dp.toPx()), style = Stroke(stroke))
            drawLine(NothingGray, Offset(size.width * 0.5f, size.height * 0.34f), Offset(size.width * 0.5f, size.height * 0.62f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.38f, size.height * 0.5f), Offset(size.width * 0.5f, size.height * 0.64f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.62f, size.height * 0.5f), Offset(size.width * 0.5f, size.height * 0.64f), stroke, StrokeCap.Round)
        }
        ExperimentalIdea.SYNC -> {
            drawArc(NothingGray, 200f, 140f, false, Offset(size.width * 0.16f, size.height * 0.16f), Size(size.width * 0.68f, size.height * 0.68f), style = Stroke(stroke, cap = StrokeCap.Round))
            drawLine(NothingGray, Offset(size.width * 0.7f, size.height * 0.22f), Offset(size.width * 0.78f, size.height * 0.4f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.7f, size.height * 0.22f), Offset(size.width * 0.54f, size.height * 0.3f), stroke, StrokeCap.Round)
            drawArc(NothingGray, 20f, 140f, false, Offset(size.width * 0.16f, size.height * 0.16f), Size(size.width * 0.68f, size.height * 0.68f), style = Stroke(stroke, cap = StrokeCap.Round))
            drawLine(NothingGray, Offset(size.width * 0.3f, size.height * 0.78f), Offset(size.width * 0.22f, size.height * 0.6f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.3f, size.height * 0.78f), Offset(size.width * 0.46f, size.height * 0.7f), stroke, StrokeCap.Round)
        }
        ExperimentalIdea.PRELOAD -> {
            drawLine(NothingGray, Offset(size.width * 0.22f, size.height * 0.28f), Offset(size.width * 0.48f, size.height * 0.5f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.22f, size.height * 0.72f), Offset(size.width * 0.48f, size.height * 0.5f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.48f, size.height * 0.28f), Offset(size.width * 0.74f, size.height * 0.5f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.48f, size.height * 0.72f), Offset(size.width * 0.74f, size.height * 0.5f), stroke, StrokeCap.Round)
        }
        ExperimentalIdea.RESOLVE -> {
            drawCircle(NothingGray, 3.dp.toPx(), Offset(size.width * 0.5f, size.height * 0.24f), style = Stroke(stroke))
            drawCircle(NothingGray, 3.dp.toPx(), Offset(size.width * 0.28f, size.height * 0.72f), style = Stroke(stroke))
            drawCircle(accent, 3.dp.toPx(), Offset(size.width * 0.72f, size.height * 0.72f), style = Stroke(stroke))
            drawLine(NothingGray, Offset(size.width * 0.5f, size.height * 0.32f), Offset(size.width * 0.32f, size.height * 0.64f), stroke, StrokeCap.Round)
            drawLine(NothingGray, Offset(size.width * 0.5f, size.height * 0.32f), Offset(size.width * 0.68f, size.height * 0.64f), stroke, StrokeCap.Round)
        }
    }
}


@Composable
private fun PerformancePage() {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsIntro(tr("System diagnostics"), tr("Export basic device and build information to troubleshoot problems."))
        val exportTitle = tr("Export system diagnostics")
        SettingsAction(exportTitle, tr("Version, Android and ABI, without keys or track names")) {
            val report = buildString {
                appendLine("Nothing Player ${BuildConfig.VERSION_NAME}")
                appendLine("Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT})")
                appendLine("ABI ${Build.SUPPORTED_ABIS.joinToString()}")
            }
            val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
            context.startActivity(Intent.createChooser(share, exportTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}


@Composable
private fun PrivacyPage(
    onOpenHistory: () -> Unit,
    recognitionRepository: RecognitionRepository,
    remoteMusicViewModel: RemoteMusicViewModel,
    onOpenPermissions: () -> Unit,
) {
    val remoteState by remoteMusicViewModel.state.collectAsStateWithLifecycle()
    var clearOpen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsIntro(tr("Privacy and permissions"), tr("Review what the player stores and manages on this device."))
        SettingsSectionLabel(tr("YOUR DATA"))
        SettingsAction(tr("Listening history"), tr("Open saved history, sessions and tracks"), onClick = onOpenHistory)
        SettingsAction(tr("Android permissions"), tr("Review current permission status"), onClick = onOpenPermissions)
        SettingsSectionLabel(tr("ACCOUNT DATA"))
        SettingsAction(tr("Clear saved credentials"), tr("Remove recognition keys and saved source accounts"), icon = Icons.Default.DeleteOutline, danger = true) { clearOpen = true }
    }
    if (clearOpen) {
        val accountCount = remoteState.accounts.size
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text(tr("Clear saved credentials?")) },
            text = { Text(tr("This removes saved recognition keys and %d source accounts. Local music and history stay.").format(accountCount)) },
            confirmButton = {
                Button(onClick = {
                    listOf(
                        ApiKeyStore.Provider.AUDD,
                        ApiKeyStore.Provider.ACOUST_ID,
                        ApiKeyStore.Provider.ACOUST_ID_USER,
                        ApiKeyStore.Provider.ACRCLOUD_HOST,
                        ApiKeyStore.Provider.ACRCLOUD_KEY,
                        ApiKeyStore.Provider.ACRCLOUD_SECRET,
                    ).forEach { recognitionRepository.clearKey(it) }
                    remoteState.accounts.map { it.id }.forEach(remoteMusicViewModel::removeAccount)
                    clearOpen = false
                }) { Text(tr("CLEAR")) }
            },
            dismissButton = { Button(onClick = { clearOpen = false }) { Text(tr("CANCEL")) } },
        )
    }
}


@Composable
private fun PermissionsPage() {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var resumeTick by remember { mutableStateOf(0) }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val microphone = remember(resumeTick) { context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED }
    val notifications = remember(resumeTick) {
        val enabled = context.getSystemService(android.app.NotificationManager::class.java)?.areNotificationsEnabled() == true
        val granted = Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        enabled && granted
    }
    val folders = remember(resumeTick) { context.contentResolver.persistedUriPermissions.count { it.isReadPermission } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsAction(tr("Microphone"), if (microphone) tr("Granted") else tr("Not granted")) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        SettingsAction(tr("Notifications"), if (notifications) tr("Granted") else tr("Not granted")) {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        SettingsNote("${tr("Folder access")}: $folders")
    }
}


@Composable
private fun AboutPage(section: AboutSection, onOpen: (AboutSection) -> Unit) {
    when (section) {
        AboutSection.MAIN -> AboutMain(onOpen)
        AboutSection.PROJECT -> ProjectPage()
        AboutSection.CHANGELOG -> ChangelogPage()
        AboutSection.BUILD -> BuildPage()
        AboutSection.ROADMAP -> RoadmapPage()
    }
}


@Composable
private fun AboutMain(onOpen: (AboutSection) -> Unit) {
    val context = LocalContext.current
    val theme = LocalDesignState.current.active
    val gap = theme.spacing.dp
    val columns = theme.columns.coerceIn(1, 3)
    val ids = listOf(DesignTile.ABOUT_PROJECT, DesignTile.ABOUT_UPDATE, DesignTile.ABOUT_CHANGELOG, DesignTile.ABOUT_GITHUB, DesignTile.ABOUT_ROADMAP, DesignTile.ABOUT_BUILD)
    val rows = mutableListOf<MutableList<DesignTile>>()
    theme.orderedTiles(ids).forEach { id ->
        val row = rows.lastOrNull()
        if (row == null || row.size >= columns || id.aboutWide || row.last().aboutWide) rows.add(mutableListOf(id))
        else row.add(id)
    }
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        rows.forEach { row ->
            if (row.singleOrNull() == DesignTile.ABOUT_PROJECT) {
                AboutProjectTile { onOpen(AboutSection.PROJECT) }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { id ->
                        val modifier = Modifier.weight(1f)
                        when (id) {
                            DesignTile.ABOUT_UPDATE -> UpdateScanTile(modifier)
                            DesignTile.ABOUT_CHANGELOG -> AboutAction(id, tr("CHANGELOG"), tr("Version history"), modifier, { onOpen(AboutSection.CHANGELOG) }) { accent -> drawSheet(accent) }
                            DesignTile.ABOUT_GITHUB -> AboutAction(id, "GITHUB", tr("Source code"), modifier, { context.openLink("https://github.com/Noloquideus/nothing-player") }) { accent -> drawCodeMark(accent) }
                            DesignTile.ABOUT_ROADMAP -> AboutAction(id, tr("ROADMAP"), tr("Planned services"), modifier, { onOpen(AboutSection.ROADMAP) }) { accent -> drawRoadmap(accent) }
                            DesignTile.ABOUT_BUILD -> AboutAction(id, tr("BUILD INFORMATION"), tr("Version, engines and libraries"), modifier, { onOpen(AboutSection.BUILD) }) { accent -> drawPerformanceChip(accent) }
                            else -> Unit
                        }
                    }
                    if (!row.last().aboutWide) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val DesignTile.aboutWide: Boolean
    get() = this == DesignTile.ABOUT_PROJECT || this == DesignTile.ABOUT_BUILD

@Composable
private fun AboutProjectTile(onClick: () -> Unit) {
    val theme = LocalDesignState.current.active
    val tile = theme.resolveTile(DesignTile.ABOUT_PROJECT, "NOTHING\nPLAYER")
    val version = BuildConfig.VERSION_NAME.substringBefore('-')
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(tile.radius.dp)).background(tile.surface.copy(alpha = tile.alpha)).clickable(onClick = onClick).padding(tile.padding.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(108.dp)) { drawGroovedVinyl(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.46f, tile.accent) }
        Box(Modifier.padding(horizontal = 14.dp).width(1.dp).height(92.dp).background(theme.text.copy(alpha = 0.45f)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tile.title, color = theme.text, fontFamily = theme.headingFont.settingsFont(), fontWeight = FontWeight.Black, fontSize = (26f * theme.headingScale).sp, lineHeight = (28f * theme.headingScale).sp, maxLines = 2)
                Spacer(Modifier.width(8.dp))
                Canvas(Modifier.weight(1f).height(8.dp)) { drawDotRow() }
            }
            Text(version, color = theme.text, fontWeight = FontWeight.Bold, fontSize = (22f * theme.headingScale).sp)
            Text("Build ${BuildConfig.VERSION_CODE} · Android", color = theme.muted, fontSize = (12f * theme.bodyScale).sp)
        }
    }
}

@Composable
private fun UpdateScanTile(modifier: Modifier) {
    val context = LocalContext.current
    val phase by AppUpdateController.phase.collectAsStateWithLifecycle()
    val theme = LocalDesignState.current.active
    val status = tr(updateTitle(phase))
    val tile = theme.resolveTile(DesignTile.ABOUT_UPDATE, status)
    Column(
        modifier.clip(RoundedCornerShape(tile.radius.dp)).background(tile.surface.copy(alpha = tile.alpha)).clickable { AppUpdateController.onClick(context) }.padding(tile.padding.dp).height(132.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { UpdateGlyph(phase) }
            Spacer(Modifier.weight(1f))
            Canvas(Modifier.width(28.dp).height(8.dp)) { drawDotRow() }
        }
        Text(tile.title, color = theme.text, fontWeight = FontWeight.Bold, fontSize = (14f * theme.headingScale).sp, maxLines = 1)
        if (tile.title != status) Text(status, color = tile.accent, fontSize = (11f * theme.bodyScale).sp, maxLines = 1)
        Text(updateDetailText(phase), color = theme.muted, fontSize = (12f * theme.bodyScale).sp, maxLines = 1)
    }
}


@Composable
private fun UpdateGlyph(phase: UpdateTilePhase) {
    when (phase) {
        UpdateTilePhase.Idle -> Canvas(Modifier.size(36.dp)) { drawUpdateArrows() }
        UpdateTilePhase.Checking -> ScanningMatrix(UpdateMatrixKind.SCAN, NothingRed)
        is UpdateTilePhase.Available, is UpdateTilePhase.Downloading -> MatrixArt(UpdateMatrixKind.ARROW, 0f, NothingRed)
        is UpdateTilePhase.Verifying, is UpdateTilePhase.Installing -> ScanningMatrix(UpdateMatrixKind.RING, NothingRed)
        is UpdateTilePhase.Ready, is UpdateTilePhase.Installed, UpdateTilePhase.UpToDate -> MatrixArt(UpdateMatrixKind.CHECK, 0f, NothingWhite)
        UpdateTilePhase.Offline -> MatrixArt(UpdateMatrixKind.OFFLINE, 0f, NothingRed)
        is UpdateTilePhase.Failed -> MatrixArt(UpdateMatrixKind.ALERT, 0f, NothingRed)
    }
}


@Composable
private fun ScanningMatrix(kind: UpdateMatrixKind, color: Color) {
    val motion = LocalMotionSettings.current
    val paused = !motion.enabled(MotionEffect.UPDATE_SCAN) || motion.powerSaving
    if (paused || motion.duration(MotionEffect.UPDATE_SCAN, UpdateScanSweepMs) == 0) {
        MatrixArt(kind, 6f, color)
        return
    }
    val transition = rememberInfiniteTransition(label = "update-scan")
    val scan by transition.animateFloat(0f, 12f, infiniteRepeatable(motion.tween(MotionEffect.UPDATE_SCAN, UpdateScanSweepMs, defaultEasing = LinearEasing), RepeatMode.Reverse), label = "scan")
    MatrixArt(kind, scan, color)
}


@Composable
private fun MatrixArt(kind: UpdateMatrixKind, scan: Float, color: Color) {
    Canvas(Modifier.size(36.dp)) { drawUpdateMatrix(kind, scan, color) }
}


private fun updateTitle(phase: UpdateTilePhase): String = when (phase) {
    UpdateTilePhase.Idle -> trNow("UPDATES")
    UpdateTilePhase.Checking -> trNow("CHECKING")
    is UpdateTilePhase.Available -> trNow("AVAILABLE")
    is UpdateTilePhase.Downloading -> trNow("DOWNLOADING")
    is UpdateTilePhase.Verifying -> trNow("VERIFYING")
    is UpdateTilePhase.Ready -> trNow("READY")
    is UpdateTilePhase.Installing -> trNow("INSTALLING")
    is UpdateTilePhase.Installed -> trNow("INSTALLED")
    UpdateTilePhase.UpToDate -> trNow("UP TO DATE")
    UpdateTilePhase.Offline -> trNow("OFFLINE")
    is UpdateTilePhase.Failed -> trNow("FAILED")
}


@Composable
private fun updateDetailText(phase: UpdateTilePhase): String = when (phase) {
    is UpdateTilePhase.Available -> "${phase.version} · ${tr("Install")}"
    is UpdateTilePhase.Downloading -> "${phase.percent}% · ${phase.version}"
    else -> tr(updateDetail(phase))
}


private fun updateDetail(phase: UpdateTilePhase): String = when (phase) {
    UpdateTilePhase.Idle -> trNow("Check for updates")
    UpdateTilePhase.Checking -> trNow("Searching releases")
    is UpdateTilePhase.Available -> "${phase.version} · Install"
    is UpdateTilePhase.Downloading -> "${phase.percent}% · ${phase.version}"
    is UpdateTilePhase.Verifying -> trNow("Checking package")
    is UpdateTilePhase.Ready -> trNow("Confirm install")
    is UpdateTilePhase.Installing -> trNow("Installing package")
    is UpdateTilePhase.Installed -> trNow("Update installed")
    UpdateTilePhase.UpToDate -> trNow("Latest release")
    UpdateTilePhase.Offline -> trNow("Tap to retry")
    is UpdateTilePhase.Failed -> trNow("Tap to retry")
}


@Composable
private fun AboutAction(id: DesignTile, title: String, detail: String, modifier: Modifier, onClick: () -> Unit = {}, art: DrawScope.(Color) -> Unit) {
    val theme = LocalDesignState.current.active
    val tile = theme.resolveTile(id, title)
    Column(
        modifier.clip(RoundedCornerShape(tile.radius.dp)).background(tile.surface.copy(alpha = tile.alpha)).clickable(onClick = onClick).padding(tile.padding.dp).height(132.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(36.dp)) { art(tile.accent) }
            Spacer(Modifier.weight(1f))
            Canvas(Modifier.width(28.dp).height(8.dp)) { drawDotRow() }
        }
        Text(tile.title, color = theme.text, fontWeight = FontWeight.Bold, fontSize = (14f * theme.headingScale).sp, maxLines = 1)
        Text(tr(detail), color = theme.muted, fontSize = (12f * theme.bodyScale).sp, maxLines = 1)
    }
}


@Composable
private fun ProjectPage() {
    val version = BuildConfig.VERSION_NAME.substringBefore('-')
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Canvas(Modifier.size(148.dp)) { drawGroovedVinyl(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.46f) }
            Text(tr("NOTHING PLAYER"), color = NothingWhite, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Text(version, color = NothingRed, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(tr("Your music. Your sound. Your control."), color = NothingGray, fontSize = 13.sp)
        }
        Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("THE PROJECT"), color = NothingRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(tr("An independent music player built around local music, advanced audio processing and complete control over your listening experience."), color = NothingWhite, fontSize = 15.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrincipleTile(tr("AUDIO FIRST"), Modifier.weight(1f)) { drawPlaybackMark() }
            PrincipleTile(tr("LOCAL FIRST"), Modifier.weight(1f)) { drawLocalDevice() }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrincipleTile(tr("OPEN SOURCE"), Modifier.weight(1f)) { drawCodeMark() }
            PrincipleTile(tr("USER CONTROL"), Modifier.weight(1f)) { drawShield() }
        }
    }
}


@Composable
private fun PrincipleTile(title: String, modifier: Modifier, art: DrawScope.() -> Unit) {
    Column(
        modifier.clip(tileShape).background(NothingSurface).padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(Modifier.size(28.dp)) { art() }
        Text(title, color = NothingWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}


@Composable
private fun ChangelogPage() {
    val context = LocalContext.current
    val releases = remember {
        runCatching {
            context.assets.open("CHANGELOG.md").bufferedReader().use { parseChangelog(it.readText()) }
        }.getOrDefault(emptyList())
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        releases.forEach { release ->
            Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(release.version, color = NothingWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                if (!release.date.isNullOrBlank()) Text(release.date, color = NothingRed, fontSize = 12.sp)
                release.notes.forEach { (heading, lines) ->
                    if (heading.isNotBlank()) Text(heading.uppercase(), color = NothingRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    lines.forEach { line -> Text(line, color = NothingGray, fontSize = 14.sp) }
                }
            }
        }
    }
}


@Composable
private fun BuildPage() {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    val version = BuildConfig.VERSION_NAME.substringBefore('-')
    val application = context.applicationInfo
    val facts = listOf(
        tr("Version") to version,
        tr("Build") to BuildConfig.VERSION_CODE.toString(),
        tr("Platform") to "Android",
        tr("Architecture") to packagedArchitecture(),
        tr("Min SDK") to application.minSdkVersion.toString(),
        tr("Target SDK") to application.targetSdkVersion.toString(),
    )
    val audio = listOf("Media3", "Nothing DSP", "FFmpeg Audio Engine", "Faust DSP", "SotF DSP", "FIR Convolution", "Android AudioFX")
    val libraries = listOf(
        "Jetpack Compose",
        "Kotlin Serialization",
        tr("Room"),
        "DataStore",
        "OkHttp",
        "Jsoup",
        tr("Navigation"),
        "Paging",
        "WorkManager",
        "WebKit",
        "DocumentFile",
        "Whisper",
        "FFmpegKit",
        "yt-dlp",
        "Glyph Matrix SDK",
        "LAME",
        "Chromaprint",
        "KissFFT",
        "libebur128",
    )
    val integrations = listOf(
        "Subsonic",
        "Jellyfin",
        "Audius",
        "Jamendo",
        "Plex",
        "WebDAV",
        "Internet Archive",
        "SoundCloud",
        "Shazam",
        "AudD",
        "ACRCloud",
        "AcoustID",
    )
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(NothingSurface).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(tr("BUILD INFORMATION"), color = NothingWhite, fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
        BuildFactCard(tr("APPLICATION"), facts)
        BuildNameCard(tr("AUDIO COMPONENTS"), audio)
        BuildNameCard(tr("LIBRARIES"), libraries)
        BuildNameCard(tr("INTEGRATIONS"), integrations)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).border(1.dp, NothingWhite.copy(alpha = 0.28f), RoundedCornerShape(28.dp)).clickable {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(ClipData.newPlainText(trNow("Build information"), buildInfoText(version, facts, audio, libraries, integrations)))
                copied = true
            }.padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(16.dp)) { drawCopyMark() }
            Text(if (copied) tr("COPIED") else tr("COPY BUILD INFO"), color = NothingWhite, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
        }
    }
}


@Composable
private fun BuildFactCard(title: String, rows: List<Pair<String, String>>) {
    Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingBlack).padding(vertical = 6.dp)) {
        Text(title, color = NothingRed, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        rows.forEachIndexed { index, (label, value) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = NothingGray, fontSize = 15.sp)
                Spacer(Modifier.weight(1f))
                Text(value, color = NothingWhite, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            }
            if (index != rows.lastIndex) HorizontalDivider(color = NothingWhite.copy(alpha = 0.08f), modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}


@Composable
private fun BuildNameCard(title: String, names: List<String>) {
    Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingBlack).padding(bottom = 8.dp)) {
        Text(title, color = NothingRed, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
        names.forEach { name ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(18.dp)) { drawGear() }
                Text(name, color = NothingWhite, fontWeight = FontWeight.Medium, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}


private fun buildInfoText(version: String, facts: List<Pair<String, String>>, audio: List<String>, libraries: List<String>, integrations: List<String>): String {
    return buildString {
        appendLine("Nothing Player $version")
        facts.forEach { (label, value) -> appendLine("$label: $value") }
        appendLine()
        appendLine(trNow("Audio components"))
        audio.forEach { appendLine(it) }
        appendLine()
        appendLine(trNow("Libraries"))
        libraries.forEach { appendLine(it) }
        appendLine()
        appendLine(trNow("Integrations"))
        integrations.forEach { appendLine(it) }
    }.trim()
}


private fun packagedArchitecture(): String {
    return when (android.os.Build.SUPPORTED_ABIS.firstOrNull()) {
        "arm64-v8a" -> "ARM64"
        "armeabi-v7a" -> "ARM"
        "x86_64" -> "x86_64"
        "x86" -> "x86"
        else -> "ARM64"
    }
}


@Composable
private fun RoadmapPage() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsNote(tr("Planned work. Nothing on this list is active yet."))
        listOf(
            tr("LIBRARY TRANSFER") to tr("Apple Music, Spotify, YouTube Music and VK"),
            tr("Personal design") to tr("A personal look for the interface"),
            tr("Fully customizable interface") to tr("Theme, layout, player and library appearance"),
            "ListenBrainz" to tr("Listening history, recommendations and playlists"),
            "Last.fm" to tr("Scrobbling, charts and music statistics"),
            "MusicBrainz" to tr("Artist, release, ISRC and recording identification"),
            "Cover Art Archive" to tr("Album artwork linked to MusicBrainz releases"),
            "Wikidata" to tr("Artist, genre and related metadata"),
        ).forEach { (name, description) ->
            Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).padding(16.dp)) {
                Text(name, color = NothingWhite, fontWeight = FontWeight.Bold)
                Text(description, color = NothingGray, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}


@Composable
private fun SettingsLines(lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEach { line ->
            Text(tr(line), color = NothingGray, style = MaterialTheme.typography.bodyLarge)
        }
    }
}


@Composable
private fun SettingsIntro(title: String, description: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = NothingWhite, style = MaterialTheme.typography.titleLarge)
        Text(description, color = NothingGray, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(4.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(NothingRed))
        Text(title, color = NothingRed, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        HorizontalDivider(Modifier.weight(1f), color = LocalDesignState.current.active.border.copy(alpha = .35f))
    }
}

@Composable
private fun SettingsPanel(accent: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val theme = LocalDesignState.current.active
    val shape = RoundedCornerShape(theme.tileRadius.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(theme.surface.copy(alpha = theme.tileAlpha))
        .border(1.dp, if (accent) theme.accent.copy(alpha = .75f) else theme.border.copy(alpha = .5f), shape)
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
private fun SettingsChoice(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val theme = LocalDesignState.current.active
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.clip(shape).background(if (selected) theme.accent else theme.background)
        .border(1.dp, if (selected) theme.accent else theme.border, shape)
        .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 10.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (selected) Icon(Icons.Default.Check, null, tint = theme.accentText, modifier = Modifier.size(14.dp))
            Text(label, color = if (selected) theme.accentText else theme.text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsSwitch(title: String, detail: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
        .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = NothingWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(detail, color = NothingGray, style = MaterialTheme.typography.bodySmall)
        }
        MotionSwitch(checked, null)
    }
}

@Composable
private fun SettingsNote(text: String) {
    Text(tr(text), color = NothingGray, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun SettingsAction(title: String, detail: String? = null, enabled: Boolean = true, icon: ImageVector? = null, danger: Boolean = false, onClick: () -> Unit) {
    val theme = LocalDesignState.current.active
    val accent = if (danger) MaterialTheme.colorScheme.error else theme.accent
    val shape = RoundedCornerShape(theme.tileRadius.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(theme.surface.copy(alpha = theme.tileAlpha))
        .border(1.dp, if (danger) accent.copy(alpha = .65f) else theme.border.copy(alpha = .55f), shape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon != null) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = if (enabled) accent else theme.muted, modifier = Modifier.size(21.dp))
            }
        } else {
            Box(Modifier.width(3.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(accent.copy(alpha = if (enabled) .85f else .25f)))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr(title), color = if (enabled) (if (danger) accent else theme.text) else theme.muted, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (!detail.isNullOrBlank()) Text(tr(detail), color = theme.muted, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = if (enabled) accent else theme.muted, modifier = Modifier.size(22.dp))
    }
}


private fun android.content.Context.openLink(url: String) {
    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}


private fun ProgressBarStyle.panelName(): String = when (this) {
    ProgressBarStyle.EQUALIZER -> trNow("Equalizer")
    ProgressBarStyle.WAVEFORM -> trNow("Waveform")
    ProgressBarStyle.RADIAL -> trNow("Radial")
    ProgressBarStyle.LINE -> trNow("Line")
    ProgressBarStyle.RECTANGLE -> trNow("Rectangle")
}


private fun serviceCountLabel(count: Int): String = if (count == 1) dev.noloquideus.nothingplayer.settings.trNow("1 service") else dev.noloquideus.nothingplayer.settings.trNow("%d services").format(count)


private fun currentLanguageName(): String {
    val locale = Locale.getDefault()
    return locale.getDisplayLanguage(locale).replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}


private fun deviceStorageUsed(): String = deviceStorageSnapshot().usedLabel


private data class DeviceStorageSnapshot(val usedLabel: String, val totalLabel: String, val freeLabel: String, val usedFraction: Float)


private fun deviceStorageSnapshot(): DeviceStorageSnapshot {
    val stat = StatFs(Environment.getDataDirectory().absolutePath)
    val unit = dev.noloquideus.nothingplayer.settings.trNow("GB")
    fun label(bytes: Long): String {
        val gigabytes = bytes / 1_073_741_824.0
        return if (gigabytes >= 10) "${gigabytes.toInt()} $unit" else String.format(Locale.US, "%.1f $unit", gigabytes)
    }
    val used = (stat.totalBytes - stat.availableBytes).coerceAtLeast(0L)
    val fraction = if (stat.totalBytes > 0L) (used.toFloat() / stat.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    return DeviceStorageSnapshot(label(used), label(stat.totalBytes), label(stat.availableBytes), fraction)
}


private fun temporaryCacheFiles(root: File): List<File> {
    if (!root.exists()) return emptyList()
    return root.walkTopDown().filter { file ->
        file.isFile && file.name != "nothing-player-update.apk" && !file.name.endsWith(".apk", true)
    }.toList()
}


private fun temporaryCacheSize(root: File): Long = temporaryCacheFiles(root).sumOf { it.length() }


private fun clearTemporaryCache(root: File) {
    temporaryCacheFiles(root).forEach { it.delete() }
    root.walkBottomUp().filter { it.isDirectory && it != root && it.listFiles().isNullOrEmpty() }.forEach { it.delete() }
}


@Composable
fun ShazamSettingsScreen(repository: RecognitionRepository, onBack: () -> Unit) {
    var styleOpen by rememberSaveable { mutableStateOf(false) }
    val back = { if (styleOpen) styleOpen = false else onBack() }
    BackHandler(enabled = styleOpen) { styleOpen = false }
    val scroll = rememberScrollState()
    LaunchedEffect(styleOpen) { scroll.scrollTo(0) }
    Surface(Modifier.fillMaxSize(), color = NothingBlack) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp)) {
            SettingsHeader(if (styleOpen) "RECOGNITION BUTTON" else "MUSIC RECOGNITION", back)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(bottom = 168.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (styleOpen) RecognitionStyleSettings() else {
                    RecognitionStyleLink { styleOpen = true }
                    SettingsSectionLabel(tr("RECOGNITION SOURCES"))
                    ShazamSettingsContent(repository)
                }
            }
        }
    }
}


@Composable
private fun ShazamSettingsContent(repository: RecognitionRepository) {
    var selected by remember { mutableStateOf(repository.selectedSources()) }
    val fields = listOf(
        ApiKeyStore.Provider.AUDD to tr("AudD API token"),
        ApiKeyStore.Provider.ACOUST_ID to tr("AcoustID application key"),
        ApiKeyStore.Provider.ACOUST_ID_USER to tr("AcoustID user key"),
        ApiKeyStore.Provider.ACRCLOUD_HOST to tr("ACRCloud host"),
        ApiKeyStore.Provider.ACRCLOUD_KEY to tr("ACRCloud access key"),
        ApiKeyStore.Provider.ACRCLOUD_SECRET to tr("ACRCloud access secret"),
    )
    var drafts by remember { mutableStateOf(fields.associate { it.first to "" }) }
    var revision by remember { mutableStateOf(0) }
    SettingsNote(tr("Only enabled configured sources are queried. The last selected source stays on."))
    RecognitionSource.entries.forEach { source ->
        val enabled = source in selected
        Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(source.label, color = NothingWhite, fontWeight = FontWeight.Bold)
                    Text(if (repository.configured(source)) tr("Configured") else tr("Needs key"), color = NothingGray, fontSize = 12.sp)
                }
                MotionSwitch(enabled, {
                    val next = if (source in selected && selected.size > 1) selected - source else if (source in selected) selected else selected + source
                    selected = next
                    repository.setSelectedSources(next)
                })
            }
        }
    }
    fields.forEach { (provider, label) ->
        val saved = revision >= 0 && repository.hasKey(provider)
        Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, color = NothingWhite, fontWeight = FontWeight.Bold)
            Text(if (saved) tr("Saved") else tr("Not saved"), color = NothingGray, fontSize = 12.sp)
            OutlinedTextField(
                value = drafts[provider].orEmpty(),
                onValueChange = { drafts = drafts + (provider to it) },
                label = { Text(if (saved) tr("Replace") else label) },
                singleLine = true,
                visualTransformation = if (provider == ApiKeyStore.Provider.ACRCLOUD_HOST) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    SettingsAction(tr("SAVE KEYS"), tr("Blank fields keep the saved value")) {
        drafts.forEach { (provider, value) -> if (value.isNotBlank()) repository.setKey(provider, value) }
        drafts = fields.associate { it.first to "" }
        revision += 1
    }
}

@Composable
private fun motionLabel(english: String, russian: String): String =
    if (LocalAppLanguage.current == AppLanguage.RUSSIAN) russian else english

@Composable
private fun MotionPage(onOpenLab: () -> Unit) {
    val settings = LocalMotionSettings.current
    val update = LocalUpdateMotionSettings.current
    SettingsIntro(tr("Motion"), tr("Choose a motion style or fine-tune individual animations."))
    SettingsAction(motionLabel("Motion Lab", "Лаборатория анимаций"), motionLabel("Preview and tune each animation", "Предпросмотр и настройка каждой анимации"), icon = Icons.Default.Tune, onClick = onOpenLab)
    SettingsSectionLabel(motionLabel("ANIMATION STYLE", "СТИЛЬ АНИМАЦИЙ"))
    MotionStyle.entries.chunked(2).forEach { styles ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            styles.forEach { style ->
                val label = when (style) {
                    MotionStyle.DISABLED -> motionLabel(style.label, "Отключены")
                    MotionStyle.FAST -> motionLabel(style.label, "Быстрые")
                    MotionStyle.STANDARD -> motionLabel(style.label, "Стандартные")
                    MotionStyle.SMOOTH -> motionLabel(style.label, "Плавные")
                    MotionStyle.SYSTEM -> motionLabel(style.label, "Системные")
                }
                SettingsChoice(label, settings.style == style, Modifier.weight(1f)) { update(settings.copy(style = style)) }
            }
            if (styles.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    SettingsPanel { MotionSettingsExample(MotionEffect.NAV_TABS, tr("Navigation preview")) }
    if (!settings.systemAllowsMotion) {
        Text(motionLabel("Android has disabled animations.", "Анимации отключены в настройках Android."), color = NothingGray)
    }
    SettingsSectionLabel(motionLabel("VISUAL EFFECTS", "ВИЗУАЛЬНЫЕ ЭФФЕКТЫ"))
    SettingsPanel {
        SettingsSwitch(motionLabel("Shared transitions", "Связанные переходы"), motionLabel("Continuous screen transformations", "Плавная трансформация экранов"), settings.sharedTransitions) {
        update(settings.copy(sharedTransitions = it))
    }
        MotionSettingsExample(MotionEffect.ARTIST_ENTER, tr("Shared transition preview"))
        HorizontalDivider(color = LocalDesignState.current.active.border.copy(alpha = .35f))
        SettingsSwitch(motionLabel("Animated artwork", "Анимация обложек"), motionLabel("Now Playing and library", "Плеер и библиотека"), settings.animatedArtwork) {
        update(settings.copy(animatedArtwork = it))
    }
        MotionSettingsExample(MotionEffect.ARTWORK, tr("Artwork preview"))
        HorizontalDivider(color = LocalDesignState.current.active.border.copy(alpha = .35f))
        SettingsSwitch(motionLabel("Haptic feedback", "Виброотклик"), motionLabel("Touch and gesture response", "Отклик на нажатия и жесты"), settings.hapticFeedback) {
        update(settings.copy(hapticFeedback = it))
    }
    }
    SettingsSectionLabel(motionLabel("STUDIO VISUALIZATIONS", "ВИЗУАЛИЗАЦИИ STUDIO"))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(15, 30, 60).forEach { fps ->
            SettingsChoice("$fps FPS", settings.visualizationFps == fps, Modifier.weight(1f)) { update(settings.copy(visualizationFps = fps)) }
        }
    }
    SettingsPanel { VisualizationFpsExample() }
    SettingsSectionLabel(tr("RESET"))
    MotionResetAllButton()
}
