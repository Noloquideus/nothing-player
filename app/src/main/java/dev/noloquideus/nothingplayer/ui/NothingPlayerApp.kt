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

private object Routes {
    const val Library = "library"
    const val Player = "player"
    const val Glyph = "glyph"
}

@Composable
fun NothingPlayerApp(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    glyphViewModel: GlyphViewModel,
) {
    val navController = rememberNavController()
    NavHost(navController, startDestination = Routes.Library) {
        composable(Routes.Library) {
            LibraryScreen(
                viewModel = libraryViewModel,
                onOpenPlayer = { navController.navigate(Routes.Player) },
                onOpenGlyph = { navController.navigate(Routes.Glyph) },
            )
        }
        composable(Routes.Player) {
            NowPlayingScreen(
                viewModel = playerViewModel,
                glyphViewModel = glyphViewModel,
                onBack = navController::popBackStack,
                onOpenGlyph = { navController.navigate(Routes.Glyph) },
                onEditTrack = { track ->
                    libraryViewModel.beginEdit(track)
                    navController.popBackStack(Routes.Library, inclusive = false)
                },
            )
        }
        composable(Routes.Glyph) {
            GlyphStudioScreen(viewModel = glyphViewModel, onBack = navController::popBackStack)
        }
    }
}
