package dev.noloquideus.nothingplayer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.net.Uri
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import dev.noloquideus.nothingplayer.settings.tr
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.platform.LocalDensity
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionProvider
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.ui.glyph.GlyphStudioScreen
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.library.LibraryFilter
import dev.noloquideus.nothingplayer.ui.library.LibraryScreen
import dev.noloquideus.nothingplayer.ui.library.LibraryViewModel
import dev.noloquideus.nothingplayer.ui.library.AlbumViewModel
import dev.noloquideus.nothingplayer.ui.library.AlbumsScreen
import dev.noloquideus.nothingplayer.ui.library.WrappedScreen
import dev.noloquideus.nothingplayer.ui.player.NowPlayingScreen
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerScreen
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.equalizer.DeviceProfilesScreen
import dev.noloquideus.nothingplayer.ui.equalizer.SmartGainScreen
import dev.noloquideus.nothingplayer.ui.equalizer.DspBattleScreen
import dev.noloquideus.nothingplayer.ui.audiolab.AudioLabScreen
import dev.noloquideus.nothingplayer.ui.audiolab.SignalPathScreen
import dev.noloquideus.nothingplayer.ui.audiolab.PureAudioScreen
import dev.noloquideus.nothingplayer.ui.dsp.DspPerformanceScreen
import dev.noloquideus.nothingplayer.ui.mixer.MixerScreen
import dev.noloquideus.nothingplayer.ui.radio.RadioScreen
import dev.noloquideus.nothingplayer.ui.radio.RadioViewModel
import dev.noloquideus.nothingplayer.ui.remote.OnlineTab
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicScreen
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicViewModel
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionScreen
import dev.noloquideus.nothingplayer.ui.dna.AudioDnaScreen
import dev.noloquideus.nothingplayer.ui.network.NetworkScreen
import dev.noloquideus.nothingplayer.ui.queue.CustomDnaQueueScreen
import dev.noloquideus.nothingplayer.ui.doctor.LibraryDoctorScreen
import dev.noloquideus.nothingplayer.ui.backup.BackupRecoveryScreen
import dev.noloquideus.nothingplayer.ui.smartsearch.SmartSearchScreen
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.ui.components.NothingBottomNavigation
import dev.noloquideus.nothingplayer.ui.components.MiniPlayer
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionRepository
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfileRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme

private object Routes {
    const val Library = "library"
    const val LibraryOnline = "library_online"
    const val Player = "player"
    const val Glyph = "glyph"
    const val Equalizer = "equalizer"
    const val AudioLab = "audio_lab"
    const val Mixer = "mixer"
    const val Studio = "studio"
    const val StudioVisual = "studio_visual"
    const val VisualCover = "visual_cover"
    const val VisualProgress = "visual_progress"
    const val VisualRecognition = "visual_recognition"
    const val PlayerAudio = "player_audio"
    const val Radio = "radio"
    const val Hub = "hub"
    const val LibraryDoctor = "library_doctor"
    const val BackupRecovery = "backup_recovery"
    const val SmartSearch = "smart_search"
    const val LegacyQueueBuilder = "queue_builder"
    const val CustomDnaQueue = "custom_dna_queue"
    const val Remote = "remote"
    const val RemotePlayer = "remote_player"
    const val Identify = "identify"
    const val Wrapped = "wrapped"
    const val AudioDna = "audio_dna/{uri}"
    const val Network = "network"
    const val Connect = "connect"
    const val Albums = "albums"
    const val Settings = "settings"
    const val DeviceProfiles = "device_profiles"
    const val DspPerformance = "dsp_performance"
    const val SmartGain = "smart_gain"
    const val DspBattle = "dsp_battle"
    const val SignalPath = "signal_path"
    const val PureAudio = "pure_audio"
    const val Integrations = "integrations"
    const val Shazam = "shazam"
}

private fun navigationIndex(route: String?): Int = when (route) {
    Routes.Library, Routes.LibraryOnline -> 0
    Routes.Hub -> 1
    Routes.Identify -> 2
    Routes.Studio, Routes.StudioVisual, Routes.Glyph, Routes.Equalizer, Routes.AudioLab, Routes.Mixer, Routes.DspPerformance, Routes.PlayerAudio, Routes.SmartGain, Routes.DspBattle, Routes.SignalPath, Routes.PureAudio, Routes.DeviceProfiles -> 3
    Routes.Settings -> 4
    else -> -1
}

private fun navigationDirection(initialRoute: String?, targetRoute: String?): Int {
    val initial = navigationIndex(initialRoute)
    val target = navigationIndex(targetRoute)
    return if (initial >= 0 && target >= 0 && initial != target) {
        if (target > initial) 1 else -1
    } else 0
}

private fun isPlayerRoute(route: String?) = route == Routes.Player || route == Routes.PlayerAudio || route == Routes.RemotePlayer

private fun routeMotion(from: String?, to: String?): MotionEffect = when {
    isPlayerRoute(from) || isPlayerRoute(to) -> MotionEffect.PLAYER_EXPAND
    navigationDirection(from, to) != 0 -> MotionEffect.NAV_TABS
    else -> MotionEffect.PAGE
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NothingPlayerApp(
    libraryViewModel: LibraryViewModel,
    albumViewModel: AlbumViewModel,
    playerViewModel: PlayerViewModel,
    glyphViewModel: GlyphViewModel,
    equalizerViewModel: EqualizerViewModel,
    radioViewModel: RadioViewModel,
    remoteMusicViewModel: RemoteMusicViewModel,
    trackRepository: TrackRepository,
    playback: PlaybackConnection,
    progressBarSettings: ProgressBarSettingsRepository,
    recognitionRepository: RecognitionRepository,
    audioDnaRepository: AudioDnaRepository,
    audioDeviceProfiles: AudioDeviceProfileRepository,
    performanceMonitor: dev.noloquideus.nothingplayer.performance.PerformanceMonitor,
) {
    val language by dev.noloquideus.nothingplayer.settings.AppLanguageStore.language.collectAsStateWithLifecycle()
    androidx.compose.runtime.CompositionLocalProvider(dev.noloquideus.nothingplayer.settings.LocalAppLanguage provides language) {
    MotionProvider {
    val motion = LocalMotionSettings.current
    val design = LocalDesignState.current.active
    val offsetPx = with(LocalDensity.current) { 20.dp.roundToPx() }
    val navController = rememberNavController()
    val connectContext = LocalContext.current
    val connectScope = androidx.compose.runtime.rememberCoroutineScope()
    val connect = remember(trackRepository,playback) { dev.noloquideus.nothingplayer.connect.AndroidConnect(connectContext,connectScope,trackRepository,playback,audioDnaRepository) }
    androidx.compose.runtime.DisposableEffect(connect) { onDispose { connect.close() } }
    val backStackEntry = navController.currentBackStackEntryAsState().value
    val currentRoute = backStackEntry?.destination?.route
    val wrappedRequest by dev.noloquideus.nothingplayer.widget.ListeningWrappedWidgetProvider.openRequest.collectAsStateWithLifecycle()
    LaunchedEffect(wrappedRequest, currentRoute) {
        if (wrappedRequest && currentRoute != null) {
            dev.noloquideus.nothingplayer.widget.ListeningWrappedWidgetProvider.openRequest.value = false
            if (currentRoute != Routes.Wrapped) navController.navigate(Routes.Wrapped) { launchSingleTop = true }
        }
    }
    val lyricsWidgetRequest by dev.noloquideus.nothingplayer.lyricsWidgetOpenRequest.collectAsStateWithLifecycle()
    LaunchedEffect(lyricsWidgetRequest, currentRoute) {
        if (lyricsWidgetRequest && currentRoute != null && currentRoute != Routes.Player) {
            navController.navigate(Routes.Player) { launchSingleTop = true }
        }
    }
    val runtime = (LocalContext.current.applicationContext as NothingPlayerApplication).playbackRuntime
    LaunchedEffect(currentRoute) {
        runtime.setSignalMonitoring(currentRoute in setOf(Routes.Studio, Routes.AudioLab, Routes.SignalPath, Routes.SmartGain))
    }
    val currentTrack by playerViewModel.currentTrack.collectAsStateWithLifecycle()
    val playingFlow = remember(playerViewModel) { playerViewModel.playbackState.map { it.isPlaying }.distinctUntilChanged() }
    val playing by playingFlow.collectAsStateWithLifecycle(initialValue = playerViewModel.playbackState.value.isPlaying)
    var nowPlayingRevealed by remember { mutableStateOf(false) }
    LaunchedEffect(currentTrack?.uri, playing) {
        if (currentTrack != null && playing) nowPlayingRevealed = true
    }
    val libraryFilter by libraryViewModel.libraryFilter.collectAsStateWithLifecycle()
    val showNowPlaying = currentTrack != null && (nowPlayingRevealed ||
        (currentRoute == Routes.Library && libraryFilter == LibraryFilter.QUEUE))
    val remoteDockFlow = remember(remoteMusicViewModel) {
        remoteMusicViewModel.state.map { it.nowPlayingTrack to it.playRequested }.distinctUntilChanged()
    }
    val remoteDock by remoteDockFlow.collectAsStateWithLifecycle(initialValue = null to false)
    val remoteTrack = remoteDock.first
    val isMainScreen = currentRoute == Routes.Library || currentRoute == Routes.LibraryOnline ||
        currentRoute == Routes.Hub ||
        currentRoute == Routes.Identify ||
        currentRoute == Routes.Studio || currentRoute == Routes.StudioVisual ||
        currentRoute == Routes.Settings
    val showDock = isMainScreen && currentRoute != Routes.Albums
    // The dock is only part of the five primary navigation screens.
    val showMiniPlayer = (showNowPlaying || remoteTrack != null) && isMainScreen
    var lastMiniTrack by remember { mutableStateOf<dev.noloquideus.nothingplayer.model.Track?>(null) }
    LaunchedEffect(currentTrack) { if (currentTrack != null) lastMiniTrack = currentTrack }
    val selectedSection = when {
        currentRoute == Routes.Hub -> Routes.Hub
        currentRoute == Routes.Identify -> Routes.Identify
        currentRoute == Routes.Studio || currentRoute == Routes.StudioVisual || currentRoute == Routes.Glyph || currentRoute == Routes.Equalizer || currentRoute == Routes.AudioLab || currentRoute == Routes.Mixer || currentRoute == Routes.DspPerformance || currentRoute == Routes.PlayerAudio || currentRoute == Routes.SmartGain || currentRoute == Routes.DspBattle || currentRoute == Routes.SignalPath || currentRoute == Routes.PureAudio || currentRoute == Routes.DeviceProfiles -> Routes.Studio
        currentRoute == Routes.Settings -> Routes.Settings
        else -> Routes.Library
    }
    fun openSection(route: String) {
        if (currentRoute == route) return
        navController.navigate(route) {
            popUpTo(Routes.Library) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    fun openImportedLibrary() {
        if (currentRoute != Routes.LibraryOnline) navController.navigate(Routes.LibraryOnline) {
            popUpTo(Routes.Library) { saveState = false }
            launchSingleTop = true
        }
    }
    fun openLocalLibrary() {
        if (!navController.popBackStack(Routes.Library, inclusive = false)) openSection(Routes.Library)
    }
    fun openQueueInLibrary() {
        libraryViewModel.showQueue()
        if (currentRoute != Routes.Library) openLocalLibrary()
    }
    val openAudioDna: (String) -> Unit = { uri -> navController.navigate("audio_dna/${Uri.encode(uri)}") }
    val editTrack: (dev.noloquideus.nothingplayer.model.Track) -> Unit = { track ->
        val albumId = playback.activeAlbumId.value
        if (albumId != null) {
            albumViewModel.selectAlbum(albumId)
            albumViewModel.requestEdit(track.uri)
            if (!navController.popBackStack(Routes.Albums, inclusive = false)) navController.navigate(Routes.Albums)
        } else {
            libraryViewModel.beginEdit(track)
            navController.popBackStack(Routes.Library, inclusive = false)
        }
    }
    SharedTransitionLayout(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize()) {
    NavHost(
        navController,
        startDestination = Routes.Library,
        modifier = Modifier.fillMaxSize(),
        enterTransition = {
            val from = initialState.destination.route
            val to = targetState.destination.route
            val effect = routeMotion(from, to)
            if (!motion.enabled(effect)) EnterTransition.None else {
                val direction = navigationDirection(from, to)
                when {
                    isPlayerRoute(to) -> fadeIn(motion.tween(effect, 300)) +
                        (if (motion.sharedTransitions && currentTrack != null) EnterTransition.None else slideInVertically(motion.tween(effect, 330)) { it })
                    direction != 0 -> slideInHorizontally(motion.tween(effect, 200)) { direction * offsetPx } + fadeIn(motion.tween(effect, 180))
                    else -> slideInVertically(motion.tween(effect, 250)) { offsetPx } + fadeIn(motion.tween(effect, 220))
                }
            }
        },
        exitTransition = {
            val from = initialState.destination.route
            val to = targetState.destination.route
            val effect = routeMotion(from, to)
            if (!motion.enabled(effect)) ExitTransition.None else {
                val direction = navigationDirection(from, to)
                fadeOut(motion.tween(effect, 180)) + if (direction != 0) {
                    slideOutHorizontally(motion.tween(effect, 200)) { -direction * offsetPx }
                } else ExitTransition.None
            }
        },
        popEnterTransition = {
            val from = initialState.destination.route
            val to = targetState.destination.route
            val effect = routeMotion(from, to)
            if (!motion.enabled(effect)) EnterTransition.None else {
                val direction = navigationDirection(from, to)
                fadeIn(motion.tween(effect, 220)) + if (direction != 0) {
                    slideInHorizontally(motion.tween(effect, 200)) { direction * offsetPx }
                } else EnterTransition.None
            }
        },
        popExitTransition = {
            val from = initialState.destination.route
            val to = targetState.destination.route
            val effect = routeMotion(from, to)
            if (!motion.enabled(effect)) ExitTransition.None else {
                val direction = navigationDirection(from, to)
                val player = isPlayerRoute(from)
                fadeOut(motion.tween(effect, if (player) 300 else 180)) + when {
                    direction != 0 -> slideOutHorizontally(motion.tween(effect, 200)) { -direction * offsetPx }
                    player && motion.sharedTransitions && currentTrack != null -> ExitTransition.None
                    else -> slideOutVertically(motion.tween(effect, if (player) 330 else 250)) { if (player) it else offsetPx }
                }
            }
        },
    ) {
        composable(Routes.Library) {
            LibraryScreen(
                viewModel = libraryViewModel,
                onOpenAlbums = { navController.navigate(Routes.Albums) },
                onOpenImported = ::openImportedLibrary,
                onOpenStats = { navController.navigate(Routes.Wrapped) },
                onOpenDoctor = { navController.navigate(Routes.LibraryDoctor) },
                onOpenQueueBuilder = ::openQueueInLibrary,
                onOpenAudioDna = openAudioDna,
                onOpenNowPlaying = { navController.navigate(Routes.Player) { launchSingleTop = true } },
                onOriginalQueue = playerViewModel::startOriginalQueue,
                onOpenCustomDna = { navController.navigate(Routes.CustomDnaQueue) },
                onRandomQueue = playerViewModel::startRandomQueue,
                onDiscoveryQueue = playerViewModel::startDiscoveryQueue,
                onDnaQueue = playerViewModel::startDnaQueue,
                onHarmonyQueue = playerViewModel::startHarmonyQueue,
            )
        }
        composable(Routes.LibraryOnline) {
            RemoteMusicScreen(
                remoteMusicViewModel, progressBarSettings, glyphViewModel.analysis,
                onBack = ::openLocalLibrary, initialTab = OnlineTab.LIBRARY, onOpenLocal = ::openLocalLibrary,
                dockPadding = if (showMiniPlayer) 190.dp else 100.dp,
            )
        }
        composable(Routes.Player) {
            val trackUri = currentTrack?.uri
            val visibility = this
            val share = motion.enabled(MotionEffect.PLAYER_EXPAND) && motion.sharedTransitions && trackUri != null
            val sharedArtwork = if (share) Modifier.sharedElement(
                rememberSharedContentState(key = "player-artwork:$trackUri"),
                animatedVisibilityScope = visibility,
                boundsTransform = { _, _ -> motion.tween(MotionEffect.PLAYER_EXPAND, 330) },
            ) else Modifier
            val sharedTitle = if (share) Modifier.sharedBounds(
                rememberSharedContentState(key = "player-title:$trackUri"),
                animatedVisibilityScope = visibility,
                boundsTransform = { _, _ -> motion.tween(MotionEffect.PLAYER_EXPAND, 330) },
            ) else Modifier
            NowPlayingScreen(
                sharedArtworkModifier = sharedArtwork,
                sharedTitleModifier = sharedTitle,
                viewModel = playerViewModel,
                glyphViewModel = glyphViewModel,
                equalizerViewModel = equalizerViewModel,
                onBack = navController::popBackStack,
                onOpenGlyph = { navController.navigate(Routes.Glyph) },
                onOpenAudioDna = openAudioDna,
                onOpenQueueBuilder = ::openQueueInLibrary,
                onEditTrack = editTrack,
                progressBarSettings = progressBarSettings,
                openLyricsRequest = lyricsWidgetRequest && currentRoute == Routes.Player,
                onLyricsOpened = { dev.noloquideus.nothingplayer.lyricsWidgetOpenRequest.value = false },
            )
        }
        composable(Routes.PlayerAudio) {
            val trackUri = currentTrack?.uri
            val visibility = this
            val share = motion.enabled(MotionEffect.PLAYER_EXPAND) && motion.sharedTransitions && trackUri != null
            val sharedArtwork = if (share) Modifier.sharedElement(
                rememberSharedContentState(key = "player-artwork:$trackUri"),
                animatedVisibilityScope = visibility,
                boundsTransform = { _, _ -> motion.tween(MotionEffect.PLAYER_EXPAND, 330) },
            ) else Modifier
            val sharedTitle = if (share) Modifier.sharedBounds(
                rememberSharedContentState(key = "player-title:$trackUri"),
                animatedVisibilityScope = visibility,
                boundsTransform = { _, _ -> motion.tween(MotionEffect.PLAYER_EXPAND, 330) },
            ) else Modifier
            NowPlayingScreen(
                sharedArtworkModifier = sharedArtwork,
                sharedTitleModifier = sharedTitle,
                viewModel = playerViewModel,
                glyphViewModel = glyphViewModel,
                equalizerViewModel = equalizerViewModel,
                onBack = navController::popBackStack,
                onOpenGlyph = { navController.navigate(Routes.Glyph) },
                onOpenAudioDna = openAudioDna,
                onOpenQueueBuilder = ::openQueueInLibrary,
                onEditTrack = editTrack,
                openAudioOnStart = true,
                progressBarSettings = progressBarSettings,
            )
        }
        listOf(Routes.Studio, Routes.StudioVisual).forEach { studioRoute -> composable(studioRoute) {
            StudioScreen(
                playerViewModel = playerViewModel,
                glyphViewModel = glyphViewModel,
                equalizerViewModel = equalizerViewModel,
                onBack = navController::popBackStack,
                onOpenPlayer = { navController.navigate(Routes.Player) },
                onOpenGlyph = { navController.navigate(Routes.Glyph) },
                onOpenEqualizer = { navController.navigate(Routes.Equalizer) },
                onOpenAudio = { navController.navigate(Routes.PlayerAudio) },
                onOpenAudioLab = { navController.navigate(Routes.AudioLab) },
                onOpenMixer = { navController.navigate(Routes.Mixer) },
                onOpenDspPerformance = { navController.navigate(Routes.DspPerformance) },
                onOpenDeviceProfiles = { navController.navigate(Routes.DeviceProfiles) },
                onOpenLiveCover = { navController.navigate(Routes.VisualCover) },
                onOpenProgress = { navController.navigate(Routes.VisualProgress) },
                onOpenRecognitionStyle = { navController.navigate(Routes.VisualRecognition) },
                onOpenSmartGain = { navController.navigate(Routes.SmartGain) },
                onOpenDspBattle = { navController.navigate(Routes.DspBattle) },
                onOpenSignalPath = { navController.navigate(Routes.SignalPath) },
                onOpenPureAudio = { navController.navigate(Routes.PureAudio) },
                progressBarSettings = progressBarSettings,
                audioDeviceProfiles = audioDeviceProfiles,
                playback = playback,
                runtime = runtime,
                initialVisual = studioRoute == Routes.StudioVisual,
            )
        } }
        composable(Routes.VisualCover) { VisualSettingsScreen(VisualPage.COVER, progressBarSettings, navController::popBackStack) }
        composable(Routes.VisualProgress) { VisualSettingsScreen(VisualPage.PROGRESS, progressBarSettings, navController::popBackStack) }
        composable(Routes.VisualRecognition) { VisualSettingsScreen(VisualPage.RECOGNITION, progressBarSettings, navController::popBackStack) }
        composable(Routes.Glyph) {
            GlyphStudioScreen(viewModel = glyphViewModel, onBack = navController::popBackStack)
        }
        composable(Routes.Equalizer) { EqualizerScreen(equalizerViewModel, navController::popBackStack) }
        composable(Routes.AudioLab) { AudioLabScreen(equalizerViewModel, navController::popBackStack) }
        composable(Routes.SmartGain) { SmartGainScreen(playback, navController::popBackStack) }
        composable(Routes.DspBattle) {
            val state by playback.state.collectAsStateWithLifecycle()
            val remote by remoteMusicViewModel.state.collectAsStateWithLifecycle()
            DspBattleScreen(currentTrack, state.playWhenReady || state.isPlaying || remote.playRequested || remote.playing, navController::popBackStack, equalizerViewModel = equalizerViewModel, audioDeviceProfiles = audioDeviceProfiles)
        }
        composable(Routes.SignalPath) { SignalPathScreen(runtime, navController::popBackStack) }
        composable(Routes.PureAudio) { PureAudioScreen(runtime, navController::popBackStack) }
        composable(Routes.Mixer) { MixerScreen(playerViewModel, navController::popBackStack) }
        composable(Routes.Radio) { RadioScreen(radioViewModel, navController::popBackStack) }
        composable(Routes.Hub) {
            DiscoverScreen(
                onOpenRemote = { navController.navigate(Routes.Remote) },
                onOpenRadio = { navController.navigate(Routes.Radio) },
                onOpenNetwork = { navController.navigate(Routes.Network) },
                onOpenConnect = { navController.navigate(Routes.Connect) },
                onOpenSmartSearch = { navController.navigate(Routes.SmartSearch) },
                onDiscoverMix = { playerViewModel.startDiscoveryQueue(); navController.navigate(Routes.Player) },
            )
        }
        composable(Routes.DspPerformance) {
            DspPerformanceScreen(navController::popBackStack)
        }
        composable(Routes.SmartSearch) {
            SmartSearchScreen(
                trackRepository = trackRepository,
                audioDnaRepository = audioDnaRepository,
                albumRepository = albumViewModel.repositoryForNetwork,
                playback = playback,
                seedUri = playback.state.collectAsStateWithLifecycle().value.currentMediaId,
                onBack = navController::popBackStack,
                onOpenQueueBuilder = ::openQueueInLibrary,
            )
        }
        // Old saved navigation state is redirected instead of reviving a separate screen.
        composable(Routes.LegacyQueueBuilder) {
            LaunchedEffect(Unit) { openQueueInLibrary() }
        }
        composable(Routes.CustomDnaQueue) {
            CustomDnaQueueScreen(
                playerViewModel = playerViewModel,
                onBack = navController::popBackStack,
                onBuilt = ::openQueueInLibrary,
            )
        }
        composable(Routes.LibraryDoctor) {
            LibraryDoctorScreen(
                trackRepository = trackRepository,
                audioDnaRepository = audioDnaRepository,
                onBack = navController::popBackStack,
            )
        }
        composable(Routes.BackupRecovery) {
            BackupRecoveryScreen(trackRepository = trackRepository, audioDnaRepository = audioDnaRepository, onBack = navController::popBackStack)
        }
        composable(Routes.Remote) {
            RemoteMusicScreen(remoteMusicViewModel, progressBarSettings, glyphViewModel.analysis, navController::popBackStack, onOpenImported = ::openImportedLibrary)
        }
        composable(Routes.RemotePlayer) {
            RemoteMusicScreen(remoteMusicViewModel, progressBarSettings, glyphViewModel.analysis,
                navController::popBackStack, initialTab = OnlineTab.PLAYER, onOpenImported = ::openImportedLibrary)
        }
        composable(Routes.Identify) {
            RecognitionScreen(
                onBack = navController::popBackStack,
                onOpenSettings = { navController.navigate(Routes.Shazam) },
                onSaveMatch = { title, artist ->
                    libraryViewModel.saveRecognized(title, artist)
                    navController.popBackStack()
                },
            )
        }
        composable(Routes.Wrapped) {
            WrappedScreen(
                trackRepository.historyTracks.collectAsStateWithLifecycle(initialValue = emptyList()).value,
                trackRepository.listeningDays.collectAsStateWithLifecycle(initialValue = emptyList()).value,
                trackRepository.listeningSessions.collectAsStateWithLifecycle(initialValue = emptyList()).value,
                onBack = navController::popBackStack,
                hours = trackRepository.listeningHours.collectAsStateWithLifecycle(initialValue = emptyList()).value,
                onClearHistory = { trackRepository.clearListeningHistory() },
            )
        }
        composable(Routes.AudioDna) { entry ->
            AudioDnaScreen(
                trackUri = entry.arguments?.getString("uri").orEmpty(),
                trackRepository = trackRepository,
                playback = playback,
                onBack = navController::popBackStack,
                onOpenTrack = openAudioDna,
            )
        }
        composable(Routes.Connect) { dev.noloquideus.nothingplayer.connect.ConnectScreen(connect,navController::popBackStack) }
        composable(Routes.Network) {
            NetworkScreen(trackRepository = trackRepository, albumRepository = albumViewModel.repositoryForNetwork, playback = playback, onBack = navController::popBackStack)
        }
        composable(Routes.Albums) {
            AlbumsScreen(albumViewModel, libraryViewModel, navController::popBackStack, onOpenPlayer = { navController.navigate(Routes.Player) }, onImportPlaylists = ::openImportedLibrary)
        }
        composable(Routes.Settings) {
            val remoteState by remoteMusicViewModel.state.collectAsStateWithLifecycle()
            SettingsScreen(
                libraryViewModel = libraryViewModel,
                glyphViewModel = glyphViewModel,
                onBack = navController::popBackStack,
                onOpenWrapped = { navController.navigate(Routes.Wrapped) },
                onOpenBackup = { navController.navigate(Routes.BackupRecovery) },
                progressBarSettings = progressBarSettings,
                playback = playback,
                recognitionRepository = recognitionRepository,
                remoteMusicViewModel = remoteMusicViewModel,
                connectedServices = remoteState.accounts.map { it.service }.distinct().size + 1,
                onOpenIntegrations = { navController.navigate(Routes.Integrations) },
                onOpenRemote = { navController.navigate(Routes.Remote) },
                performanceMonitor = performanceMonitor,
                playbackRuntime = runtime,
                onOpenDspPerformance = { navController.navigate(Routes.DspPerformance) },
                onOpenDoctor = { navController.navigate(Routes.LibraryDoctor) },
                onOpenVisualStudio = { navController.navigate(Routes.StudioVisual) },
            )
        }
        composable(Routes.DeviceProfiles) { DeviceProfilesScreen(audioDeviceProfiles, navController::popBackStack) }
        composable(Routes.Integrations) {
            IntegrationsScreen(
                remoteMusicViewModel = remoteMusicViewModel,
                onOpenCatalog = { navController.navigate(Routes.Remote) },
                onOpenShazam = { navController.navigate(Routes.Shazam) },
                onOpenDeviceProfiles = { navController.navigate(Routes.DeviceProfiles) },
                onBack = navController::popBackStack,
            )
        }
        composable(Routes.Shazam) { ShazamSettingsScreen(recognitionRepository, navController::popBackStack) }
    }
    AnimatedVisibility(
        visible = showDock,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = if (motion.enabled(MotionEffect.DOCK)) slideInVertically(initialOffsetY = { it }, animationSpec = motion.tween(MotionEffect.DOCK, 260)) + fadeIn(motion.tween(MotionEffect.DOCK, 220)) else EnterTransition.None,
        exit = if (motion.enabled(MotionEffect.DOCK)) slideOutVertically(targetOffsetY = { it }, animationSpec = motion.tween(MotionEffect.DOCK, 220)) + fadeOut(motion.tween(MotionEffect.DOCK, 180)) else ExitTransition.None,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            shape = RoundedCornerShape(design.dockRadius.dp),
            color = NothingSurface.copy(alpha = design.dockAlpha),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        ) {
        Column {
            AnimatedVisibility(
                visible = showMiniPlayer,
                enter = if (motion.enabled(MotionEffect.MINI_PLAYER)) slideInVertically(motion.tween(MotionEffect.MINI_PLAYER, 250)) { it } + fadeIn(motion.tween(MotionEffect.MINI_PLAYER, 180)) else EnterTransition.None,
                exit = if (motion.enabled(MotionEffect.MINI_PLAYER)) slideOutVertically(motion.tween(MotionEffect.MINI_PLAYER, 220)) { it } + fadeOut(motion.tween(MotionEffect.MINI_PLAYER, 180)) else ExitTransition.None,
            ) {
                if (remoteTrack != null) {
                    Row(
                        Modifier.fillMaxWidth().clickable { navController.navigate(Routes.RemotePlayer) }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.MusicNote, null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(remoteTrack.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                            Text(remoteTrack.artist + " · " + tr("Online"), maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = remoteMusicViewModel::togglePlayback) {
                            Icon(if (remoteDock.second) Icons.Default.Pause else Icons.Default.PlayArrow, tr("Play or pause"))
                        }
                    }
                } else (currentTrack ?: lastMiniTrack)?.let { track ->
                    val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()
                    val visibility = this
                    val share = motion.enabled(MotionEffect.PLAYER_EXPAND) && motion.sharedTransitions
                    val sharedArtwork = if (share) Modifier.sharedElement(
                        rememberSharedContentState(key = "player-artwork:${track.uri}"),
                        animatedVisibilityScope = visibility,
                        boundsTransform = { _, _ -> motion.tween(MotionEffect.PLAYER_EXPAND, 330) },
                    ) else Modifier
                    val sharedTitle = if (share) Modifier.sharedBounds(
                        rememberSharedContentState(key = "player-title:${track.uri}"),
                        animatedVisibilityScope = visibility,
                        boundsTransform = { _, _ -> motion.tween(MotionEffect.PLAYER_EXPAND, 330) },
                    ) else Modifier
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MiniPlayer(
                            track = track,
                            state = playbackState,
                            sharedArtworkModifier = sharedArtwork,
                            sharedTitleModifier = sharedTitle,
                            onOpen = { navController.navigate(Routes.Player) },
                            onTogglePlayPause = playerViewModel::togglePlayPause,
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = Color.Transparent,
                            shape = RoundedCornerShape(0.dp),
                        )
                        Box(
                            Modifier.fillMaxWidth().height(1.dp)
                                .background(NothingSurfaceHigh.copy(alpha = 0.9f)),
                        )
                    }
                }
            }
        NothingBottomNavigation(
            selected = selectedSection,
            onLibrary = { openSection(Routes.Library) },
            onHub = { openSection(Routes.Hub) },
            onShazam = { openSection(Routes.Identify) },
            onStudio = { openSection(Routes.Studio) },
            onSettings = { openSection(Routes.Settings) },
        )
        }
    }
    }
    }
    }
}
    }
    }
