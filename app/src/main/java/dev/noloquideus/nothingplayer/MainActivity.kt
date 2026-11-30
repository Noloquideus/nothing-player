package dev.noloquideus.nothingplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.noloquideus.nothingplayer.ui.NothingPlayerApp
import dev.noloquideus.nothingplayer.ui.theme.NothingPlayerTheme

class MainActivity : ComponentActivity() {
    private val app get() = application as NothingPlayerApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NothingPlayerTheme {
                NothingPlayerApp(
                    libraryViewModel = app.libraryViewModel,
                    playerViewModel = app.playerViewModel,
                    glyphViewModel = app.glyphViewModel,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        app.glyphCoordinator.setAppVisible(true)
    }

    override fun onStop() {
        app.glyphCoordinator.setAppVisible(false)
        super.onStop()
    }
}
