package dev.noloquideus.nothingplayer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.progress.ProgressBarSettings
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionStyleSettings
import dev.noloquideus.nothingplayer.settings.tr

internal enum class VisualPage(val title: String) {
    COVER("LIVE COVER"), PROGRESS("PLAYER PROGRESS"), RECOGNITION("RECOGNITION BUTTON"),
}

@Composable
internal fun VisualSettingsScreen(page: VisualPage, progressRepo: ProgressBarSettingsRepository, onBack: () -> Unit) {
    val progress by progressRepo.settings.collectAsStateWithLifecycle(initialValue = ProgressBarSettings())
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr(page.title), onBack = onBack) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (page) {
                    VisualPage.COVER -> LiveCoverSettingsPage(progressRepo, progress)
                    VisualPage.PROGRESS -> ProgressStylePage(progressRepo, progress)
                    VisualPage.RECOGNITION -> RecognitionStyleSettings()
                }
            }
        }
    }
}
