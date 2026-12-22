package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.ui.theme.NothingRed

@Composable
fun ScreenChrome(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    headerAtStart: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, dev.noloquideus.nothingplayer.settings.tr("Back"), tint = NothingRed)
                }
            }
            if (!headerAtStart) Spacer(Modifier.weight(1f))
            androidx.compose.material3.Text(
                dev.noloquideus.nothingplayer.settings.tr(title),
                color = MaterialTheme.colorScheme.onBackground,
                style = if (headerAtStart) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge,
            )
        }
        content()
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    NothingOutlineCard(modifier = modifier, content = content)
}
