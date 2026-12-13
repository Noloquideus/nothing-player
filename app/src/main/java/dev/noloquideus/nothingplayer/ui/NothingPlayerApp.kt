package dev.noloquideus.nothingplayer.ui

import androidx.compose.runtime.Composable
import android.net.Uri
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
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
import dev.noloquideus.nothingplayer.ui.radio.RadioScreen
import dev.noloquideus.nothingplayer.ui.radio.RadioViewModel
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicScreen
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicViewModel
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionScreen
import dev.noloquideus.nothingplayer.ui.dna.AudioDnaScreen
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.playback.PlaybackConnection

private object Routes {
    const val Library = "library"
    const val Player = "player"
    const val Glyph = "glyph"
    const val Equalizer = "equalizer"
    const val Studio = "studio"
    const val PlayerAudio = "player_audio"
    const val Radio = "radio"
    const val Remote = "remote"
    const val Identify = "identify"
    const val Wrapped = "wrapped"
    const val AudioDna = "audio_dna/{uri}"
    const val Albums = "albums"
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
) {
    val navController = rememberNavController()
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
    NavHost(navController, startDestination = Routes.Library) {
        composable(Routes.Library) {
            LibraryScreen(
                viewModel = libraryViewModel,
                onOpenPlayer = { navController.navigate(Routes.Player) },
                onOpenGlyph = { navController.navigate(Routes.Studio) },
                onOpenEqualizer = { navController.navigate(Routes.Equalizer) },
                onOpenRadio = { navController.navigate(Routes.Radio) },
                onOpenRemote = { navController.navigate(Routes.Remote) },
                onOpenIdentify = { navController.navigate(Routes.Identify) },
                onOpenWrapped = { navController.navigate(Routes.Wrapped) },
                onOpenAlbums = { navController.navigate(Routes.Albums) },
                onOpenAudioDna = openAudioDna,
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
            )
        }
        composable(Routes.Studio) {
            StudioScreen(
                playerViewModel = playerViewModel,
                onBack = navController::popBackStack,
                onOpenPlayer = { navController.navigate(Routes.Player) },
                onOpenGlyph = { navController.navigate(Routes.Glyph) },
                onOpenEqualizer = { navController.navigate(Routes.Equalizer) },
                onOpenAudio = { navController.navigate(Routes.PlayerAudio) },
            )
        }
        composable(Routes.Glyph) {
            GlyphStudioScreen(viewModel = glyphViewModel, onBack = navController::popBackStack)
        }
        composable(Routes.Equalizer) { EqualizerScreen(equalizerViewModel, navController::popBackStack) }
        composable(Routes.Radio) { RadioScreen(radioViewModel, navController::popBackStack) }
        composable(Routes.Remote) { RemoteMusicScreen(remoteMusicViewModel, navController::popBackStack) }
        composable(Routes.Identify) {
            RecognitionScreen(
                onBack = navController::popBackStack,
                onSaveMatch = { title, artist ->
                    libraryViewModel.saveRecognized(title, artist)
                    navController.popBackStack()
                },
            )
        }
        composable(Routes.Wrapped) {
            WrappedScreen(
                libraryViewModel.allTracks.collectAsStateWithLifecycle().value,
                trackRepository.listeningDays.collectAsStateWithLifecycle(initialValue = emptyList()).value,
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
        composable(Routes.Albums) {
            AlbumsScreen(albumViewModel, libraryViewModel, navController::popBackStack, onOpenPlayer = { navController.navigate(Routes.Player) })
        }
    }
}
