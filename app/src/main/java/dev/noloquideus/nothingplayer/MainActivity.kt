package dev.noloquideus.nothingplayer

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.compose.runtime.SideEffect
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.NothingPlayerApp
import dev.noloquideus.nothingplayer.ui.theme.NothingPlayerTheme
import dev.noloquideus.nothingplayer.performance.PerformanceMonitor

internal val lyricsWidgetOpenRequest = kotlinx.coroutines.flow.MutableStateFlow(false)

class MainActivity : ComponentActivity() {
    private val app get() = application as NothingPlayerApplication
    private lateinit var performanceMonitor: PerformanceMonitor
    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        app.glyphCoordinator.setAudioPermissionGranted(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleImportCallback(intent)
        enableEdgeToEdge()
        // Keep the system navigation area transparent so the floating dock sits
        // over the same Nothing background instead of a separate black strip.
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.statusBarColor = android.graphics.Color.rgb(9, 9, 9)
        window.isNavigationBarContrastEnforced = false
        performanceMonitor = PerformanceMonitor(window)
        setContent {
            NothingPlayerTheme {
                val design = LocalDesignState.current.active
                SideEffect {
                    window.statusBarColor = design.backgroundArgb.toInt()
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = design.isLight
                        isAppearanceLightNavigationBars = design.isLight
                    }
                }
                NothingPlayerApp(
                    libraryViewModel = app.libraryViewModel,
                    albumViewModel = app.albumViewModel,
                    playerViewModel = app.playerViewModel,
                    glyphViewModel = app.glyphViewModel,
                    equalizerViewModel = app.equalizerViewModel,
                    radioViewModel = app.radioViewModel,
                    remoteMusicViewModel = app.remoteMusicViewModel,
                    trackRepository = app.trackRepository,
                    playback = app.playback,
                    progressBarSettings = app.progressBarSettings,
                    recognitionRepository = app.recognitionRepository,
                    audioDnaRepository = app.audioDnaRepository,
                    audioDeviceProfiles = app.audioDeviceProfiles,
                    performanceMonitor = performanceMonitor,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleImportCallback(intent)
    }

    private fun handleImportCallback(intent: Intent?) {
        if (intent?.action == dev.noloquideus.nothingplayer.widget.ListeningWrappedWidgetProvider.ACTION_OPEN_WRAPPED) {
            dev.noloquideus.nothingplayer.widget.ListeningWrappedWidgetProvider.openRequest.value = true
            intent.action = null
        }
        if (intent?.action == "dev.noloquideus.nothingplayer.widget.OPEN_LYRICS") {
            lyricsWidgetOpenRequest.value = true
            intent.action = null
        }
        val uri = intent?.data ?: return
        if (intent.action == Intent.ACTION_VIEW && uri.scheme == "$packageName.spotify" && uri.host == "import") {
            app.remoteMusicViewModel.completeSpotifyImport(uri)
            // Never retain an authorization code in the activity's Intent.
            intent.data = null
        }
    }

    override fun onStart() {
        super.onStart()
        performanceMonitor.start()
        app.markActivityStarted()
        app.playback.connect()
        app.refreshLibrary()
        val audioGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        app.glyphCoordinator.setAudioPermissionGranted(audioGranted)
        if (!audioGranted && dev.noloquideus.nothingplayer.widget.recognitionWidgetLaunchRequests.request.value == null) audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        app.glyphCoordinator.setAppVisible(true)
    }

    override fun onStop() {
        performanceMonitor.stop()
        if (app.markActivityStopped()) {
            app.glyphCoordinator.setAppVisible(false)
            // The application-level controller continues observing service playback, including
            // saved position and listening statistics, when the UI is hidden.
        }
        super.onStop()
    }
}
