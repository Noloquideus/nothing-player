package dev.noloquideus.nothingplayer.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.noloquideus.nothingplayer.ui.glyph.GlyphStudioScreen
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.library.LibraryScreen
import dev.noloquideus.nothingplayer.ui.library.LibraryViewModel
import dev.noloquideus.nothingplayer.ui.player.NowPlayingScreen
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerScreen
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel

private object Routes {
    const val Library = "library"
    const val Player = "player"
    const val Glyph = "glyph"
    const val Equalizer = "equalizer"
    const val Studio = "studio"
    const val PlayerAudio = "player_audio"
}

@Composable
fun NothingPlayerApp(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    glyphViewModel: GlyphViewModel,
    equalizerViewModel: EqualizerViewModel,
) {
    val navController = rememberNavController()
    NavHost(navController, startDestination = Routes.Library) {
        composable(Routes.Library) {
            LibraryScreen(
                viewModel = libraryViewModel,
                onOpenPlayer = { navController.navigate(Routes.Player) },
                onOpenGlyph = { navController.navigate(Routes.Studio) },
                onOpenEqualizer = { navController.navigate(Routes.Equalizer) },
            )
        }
        composable(Routes.Player) {
            NowPlayingScreen(
                viewModel = playerViewModel,
                glyphViewModel = glyphViewModel,
                equalizerViewModel = equalizerViewModel,
                onBack = navController::popBackStack,
                onOpenGlyph = { navController.navigate(Routes.Glyph) },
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
    }
}
