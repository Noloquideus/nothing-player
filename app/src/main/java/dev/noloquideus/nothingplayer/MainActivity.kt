package dev.noloquideus.nothingplayer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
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
                    albumViewModel = app.albumViewModel,
                    playerViewModel = app.playerViewModel,
                    glyphViewModel = app.glyphViewModel,
                    equalizerViewModel = app.equalizerViewModel,
                    radioViewModel = app.radioViewModel,
                    trackRepository = app.trackRepository,
                    playback = app.playback,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        app.activityVisible = true
        app.playback.connect()
        app.refreshLibrary()
        app.glyphCoordinator.setAudioPermissionGranted(
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
        app.glyphCoordinator.setAppVisible(true)
    }

    override fun onStop() {
        app.activityVisible = false
        app.glyphCoordinator.setAppVisible(false)
        app.playback.disconnect()
        super.onStop()
    }
}
