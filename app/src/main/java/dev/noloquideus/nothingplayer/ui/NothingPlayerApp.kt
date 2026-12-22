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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.ui.glyph.GlyphStudioScreen
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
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
import dev.noloquideus.nothingplayer.ui.audiolab.AudioLabScreen
import dev.noloquideus.nothingplayer.ui.dsp.DspPerformanceScreen
import dev.noloquideus.nothingplayer.ui.mixer.MixerScreen
import dev.noloquideus.nothingplayer.ui.radio.RadioScreen
import dev.noloquideus.nothingplayer.ui.radio.RadioViewModel
import dev.noloquideus.nothingplayer.ui.HubScreen
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicScreen
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicViewModel
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionScreen
import dev.noloquideus.nothingplayer.ui.dna.AudioDnaScreen
import dev.noloquideus.nothingplayer.ui.network.NetworkScreen
import dev.noloquideus.nothingplayer.ui.queue.QueueBuilderScreen
import dev.noloquideus.nothingplayer.ui.queue.CustomDnaQueueScreen
import dev.noloquideus.nothingplayer.ui.doctor.LibraryDoctorScreen
import dev.noloquideus.nothingplayer.ui.backup.BackupRecoveryScreen
import dev.noloquideus.nothingplayer.ui.smartsearch.SmartSearchScreen
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.ui.components.NothingBottomNavigation
import dev.noloquideus.nothingplayer.ui.components.MiniPlayer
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
    const val Player = "player"
    const val Glyph = "glyph"
    const val Equalizer = "equalizer"
    const val AudioLab = "audio_lab"
    const val Mixer = "mixer"
    const val Studio = "studio"
    const val PlayerAudio = "player_audio"
    const val Radio = "radio"
    const val Hub = "hub"
    const val QueueBuilder = "queue_builder"
    const val LibraryDoctor = "library_doctor"
    const val BackupRecovery = "backup_recovery"
    const val SmartSearch = "smart_search"
    const val CustomDnaQueue = "custom_dna_queue"
    const val Remote = "remote"
    const val Identify = "identify"
    const val Wrapped = "wrapped"
    const val AudioDna = "audio_dna/{uri}"
    const val Network = "network"
    const val Albums = "albums"
    const val Settings = "settings"
    const val DeviceProfiles = "device_profiles"
    const val DspPerformance = "dsp_performance"
    const val Integrations = "integrations"
    const val Shazam = "shazam"
}

private const val NAVIGATION_TRANSITION_DURATION_MS = 220

private fun navigationIndex(route: String?): Int = when (route) {
    Routes.Library -> 0
    Routes.Hub -> 1
    Routes.Identify -> 2
    Routes.Studio, Routes.Glyph, Routes.Equalizer, Routes.AudioLab, Routes.Mixer, Routes.DspPerformance, Routes.PlayerAudio -> 3
    Routes.Settings -> 4
    else -> -1
}

private fun navigationSlideDirection(initialRoute: String?, targetRoute: String?): SlideDirection? {
    val initial = navigationIndex(initialRoute)
    val target = navigationIndex(targetRoute)
    return when {
        initial < 0 || target < 0 || initial == target -> null
        target > initial -> SlideDirection.Left
        else -> SlideDirection.Right
    }
}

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
) {
    val language by dev.noloquideus.nothingplayer.settings.AppLanguageStore.language.collectAsStateWithLifecycle()
    androidx.compose.runtime.CompositionLocalProvider(dev.noloquideus.nothingplayer.settings.LocalAppLanguage provides language) {
    val navController = rememberNavController()
    val backStackEntry = navController.currentBackStackEntryAsState().value
    val currentRoute = backStackEntry?.destination?.route
    val runtime = (LocalContext.current.applicationContext as NothingPlayerApplication).playbackRuntime
    LaunchedEffect(currentRoute) {
        runtime.setSignalMonitoring(currentRoute == Routes.Studio || currentRoute == Routes.AudioLab)
    }
    val currentTrack by playerViewModel.currentTrack.collectAsStateWithLifecycle()
    val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()
    var nowPlayingRevealed by remember { mutableStateOf(false) }
    LaunchedEffect(currentTrack?.uri, playbackState.isPlaying) {
        if (currentTrack != null && playbackState.isPlaying) nowPlayingRevealed = true
    }
    val showNowPlaying = currentTrack != null && nowPlayingRevealed
    val isMainScreen = currentRoute == Routes.Library ||
        currentRoute == Routes.Hub ||
        currentRoute == Routes.Identify ||
        currentRoute == Routes.Studio ||
        currentRoute == Routes.Settings
    val showDock = isMainScreen && currentRoute != Routes.Albums
    // The dock is only part of the five primary navigation screens.
    val showMiniPlayer = showNowPlaying && isMainScreen
    val selectedSection = when {
        currentRoute == Routes.Hub -> Routes.Hub
        currentRoute == Routes.Identify -> Routes.Identify
        currentRoute == Routes.Studio || currentRoute == Routes.Glyph || currentRoute == Routes.Equalizer || currentRoute == Routes.AudioLab || currentRoute == Routes.Mixer || currentRoute == Routes.DspPerformance || currentRoute == Routes.PlayerAudio -> Routes.Studio
        currentRoute == Routes.Settings -> Routes.Settings
        else -> Routes.Library
    }
    fun openSection(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.Library) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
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
    Box(Modifier.fillMaxSize()) {
    NavHost(
        navController,
        startDestination = Routes.Library,
        modifier = Modifier.fillMaxSize(),
        enterTransition = {
            if (targetState.destination.route == Routes.Player || targetState.destination.route == Routes.PlayerAudio) {
                slideIntoContainer(
                    SlideDirection.Up,
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                ) + fadeIn(animationSpec = tween(220))
            } else navigationSlideDirection(initialState.destination.route, targetState.destination.route)?.let {
                slideIntoContainer(
                    it,
                    animationSpec = tween(NAVIGATION_TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                )
            } ?: EnterTransition.None
        },
        exitTransition = {
            if (targetState.destination.route == Routes.Player || targetState.destination.route == Routes.PlayerAudio) {
                fadeOut(animationSpec = tween(180))
            } else navigationSlideDirection(initialState.destination.route, targetState.destination.route)?.let {
                slideOutOfContainer(
                    it,
                    animationSpec = tween(NAVIGATION_TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                )
            } ?: ExitTransition.None
        },
        popEnterTransition = {
            if (initialState.destination.route == Routes.Player || initialState.destination.route == Routes.PlayerAudio) {
                slideIntoContainer(
                    SlideDirection.Down,
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                ) + fadeIn(animationSpec = tween(220))
            } else navigationSlideDirection(initialState.destination.route, targetState.destination.route)?.let {
                slideIntoContainer(
                    it,
                    animationSpec = tween(NAVIGATION_TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                )
            } ?: EnterTransition.None
        },
        popExitTransition = {
            if (initialState.destination.route == Routes.Player || initialState.destination.route == Routes.PlayerAudio) {
                fadeOut(animationSpec = tween(180))
            } else navigationSlideDirection(initialState.destination.route, targetState.destination.route)?.let {
                slideOutOfContainer(
                    it,
                    animationSpec = tween(NAVIGATION_TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                )
            } ?: ExitTransition.None
        },
    ) {
        composable(Routes.Library) {
            LibraryScreen(
                viewModel = libraryViewModel,
                onOpenPlayer = { navController.navigate(Routes.Player) },
                onOpenGlyph = { navController.navigate(Routes.Studio) },
                onOpenEqualizer = { navController.navigate(Routes.Equalizer) },
                onOpenRadio = { navController.navigate(Routes.Radio) },
                onOpenNetwork = { navController.navigate(Routes.Network) },
                onOpenIdentify = { navController.navigate(Routes.Identify) },
                onOpenAlbums = { navController.navigate(Routes.Albums) },
                onOpenAudioDna = openAudioDna,
                onRandomQueue = playerViewModel::startRandomQueue,
                onDiscoveryQueue = playerViewModel::startDiscoveryQueue,
                onDnaQueue = playerViewModel::startDnaQueue,
                onHarmonyQueue = playerViewModel::startHarmonyQueue,
            )
        }
        composable(Routes.Player) {
            NowPlayingScreen(
                viewModel = playerViewModel,
                glyphViewModel = glyphViewModel,
                equalizerViewModel = equalizerViewModel,
                onBack = navController::popBackStack,
                onOpenGlyph = { navController.navigate(Routes.Glyph) },
                onOpenAudioDna = openAudioDna,
                onEditTrack = editTrack,
                progressBarSettings = progressBarSettings,
            )
        }
        composable(Routes.PlayerAudio) {
            NowPlayingScreen(
                viewModel = playerViewModel,
                glyphViewModel = glyphViewModel,
                equalizerViewModel = equalizerViewModel,
                onBack = navController::popBackStack,
                onOpenGlyph = { navController.navigate(Routes.Glyph) },
                onOpenAudioDna = openAudioDna,
                onEditTrack = editTrack,
                openAudioOnStart = true,
                progressBarSettings = progressBarSettings,
            )
        }
        composable(Routes.Studio) {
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
            )
        }
        composable(Routes.Glyph) {
            GlyphStudioScreen(viewModel = glyphViewModel, onBack = navController::popBackStack)
        }
        composable(Routes.Equalizer) { EqualizerScreen(equalizerViewModel, navController::popBackStack) }
        composable(Routes.AudioLab) { AudioLabScreen(equalizerViewModel, navController::popBackStack) }
        composable(Routes.Mixer) { MixerScreen(playerViewModel, navController::popBackStack) }
        composable(Routes.Radio) { RadioScreen(radioViewModel, navController::popBackStack) }
        composable(Routes.Hub) {
            HubScreen(
                onBack = navController::popBackStack,
                onOpenSettings = { navController.navigate(Routes.Settings) },
                onOpenRemote = { navController.navigate(Routes.Remote) },
                onOpenLibrary = { navController.navigate(Routes.Library) },
                onOpenWrapped = { navController.navigate(Routes.Wrapped) },
                onOpenQueueBuilder = { navController.navigate(Routes.QueueBuilder) },
                onOpenDoctor = { navController.navigate(Routes.LibraryDoctor) },
                onOpenBackup = { navController.navigate(Routes.BackupRecovery) },
                onOpenSmartSearch = { navController.navigate(Routes.SmartSearch) },
                onOpenAcousticLab = { navController.navigate(Routes.DeviceProfiles) },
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
                seedUri = playbackState.currentMediaId,
                onBack = navController::popBackStack,
                onOpenQueueBuilder = { navController.navigate(Routes.QueueBuilder) },
            )
        }
        composable(Routes.QueueBuilder) {
            QueueBuilderScreen(
                playback = playback,
                playerViewModel = playerViewModel,
                onBack = navController::popBackStack,
                onOpenCustomDna = { navController.navigate(Routes.CustomDnaQueue) },
            )
        }
        composable(Routes.CustomDnaQueue) {
            CustomDnaQueueScreen(
                playerViewModel = playerViewModel,
                onBack = navController::popBackStack,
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
        composable(Routes.Remote) { RemoteMusicScreen(remoteMusicViewModel, navController::popBackStack) }
        composable(Routes.Identify) {
            RecognitionScreen(
                onBack = navController::popBackStack,
                onOpenSettings = { navController.navigate(Routes.Settings) },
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
                navController::popBackStack,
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
        composable(Routes.Network) {
            NetworkScreen(trackRepository = trackRepository, albumRepository = albumViewModel.repositoryForNetwork, playback = playback, onBack = navController::popBackStack)
        }
        composable(Routes.Albums) {
            AlbumsScreen(albumViewModel, libraryViewModel, navController::popBackStack, onOpenPlayer = { navController.navigate(Routes.Player) })
        }
        composable(Routes.Settings) {
            val remoteState by remoteMusicViewModel.state.collectAsStateWithLifecycle()
            SettingsScreen(
                libraryViewModel = libraryViewModel,
                onBack = navController::popBackStack,
                onOpenWrapped = { navController.navigate(Routes.Wrapped) },
                onOpenBackup = { navController.navigate(Routes.BackupRecovery) },
                onOpenStudio = { navController.navigate(Routes.Studio) },
                progressBarSettings = progressBarSettings,
                playback = playback,
                recognitionRepository = recognitionRepository,
                remoteMusicViewModel = remoteMusicViewModel,
                connectedServices = remoteState.accounts.map { it.service }.distinct().size + 1,
                onOpenIntegrations = { navController.navigate(Routes.Integrations) },
                onOpenRemote = { navController.navigate(Routes.Remote) },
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
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(260, easing = FastOutSlowInEasing)) + fadeIn(tween(220)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(180)),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            shape = RoundedCornerShape(18.dp),
            color = NothingSurface.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        ) {
        Column {
        if (showMiniPlayer) {
            AnimatedVisibility(
                visible = showMiniPlayer,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                currentTrack?.let { track ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MiniPlayer(
                            track = track,
                            state = playbackState,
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
