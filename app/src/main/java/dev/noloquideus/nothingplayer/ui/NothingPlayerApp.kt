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
import dev.noloquideus.nothingplayer.ui.library.WrappedScreen
import dev.noloquideus.nothingplayer.ui.player.NowPlayingScreen
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerScreen
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.radio.RadioScreen
import dev.noloquideus.nothingplayer.ui.radio.RadioViewModel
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
    const val Identify = "identify"
    const val Wrapped = "wrapped"
    const val AudioDna = "audio_dna/{uri}"
}

@Composable
fun NothingPlayerApp(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    glyphViewModel: GlyphViewModel,
    equalizerViewModel: EqualizerViewModel,
    radioViewModel: RadioViewModel,
    trackRepository: TrackRepository,
    playback: PlaybackConnection,
) {
    val navController = rememberNavController()
    val openAudioDna: (String) -> Unit = { uri -> navController.navigate("audio_dna/${Uri.encode(uri)}") }
    NavHost(navController, startDestination = Routes.Library) {
        composable(Routes.Library) {
            LibraryScreen(
                viewModel = libraryViewModel,
                onOpenPlayer = { navController.navigate(Routes.Player) },
                onOpenGlyph = { navController.navigate(Routes.Studio) },
                onOpenEqualizer = { navController.navigate(Routes.Equalizer) },
                onOpenRadio = { navController.navigate(Routes.Radio) },
                onOpenIdentify = { navController.navigate(Routes.Identify) },
                onOpenWrapped = { navController.navigate(Routes.Wrapped) },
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
                onEditTrack = { track ->
                    libraryViewModel.beginEdit(track)
                    navController.popBackStack(Routes.Library, inclusive = false)
                },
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
                onEditTrack = { track ->
                    libraryViewModel.beginEdit(track)
                    navController.popBackStack(Routes.Library, inclusive = false)
                },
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
        composable(Routes.Identify) {
            RecognitionScreen(
                onBack = navController::popBackStack,
                onSaveMatch = { title, artist ->
                    libraryViewModel.saveRecognized(title, artist)
                    navController.popBackStack()
                },
            )
        }
        composable(Routes.Wrapped) { WrappedScreen(libraryViewModel.allTracks.collectAsStateWithLifecycle().value, navController::popBackStack) }
        composable(Routes.AudioDna) { entry ->
            AudioDnaScreen(
                trackUri = entry.arguments?.getString("uri").orEmpty(),
                trackRepository = trackRepository,
                playback = playback,
                onBack = navController::popBackStack,
                onOpenTrack = openAudioDna,
            )
        }
    }
}
