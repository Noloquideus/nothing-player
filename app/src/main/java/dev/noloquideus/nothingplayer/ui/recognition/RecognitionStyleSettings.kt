package dev.noloquideus.nothingplayer.ui.recognition

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.recognition.RecognitionAppearanceRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionButtonStyle
import dev.noloquideus.nothingplayer.settings.tr
import kotlinx.coroutines.launch

@Composable
internal fun rememberRecognitionAppearance(): RecognitionAppearanceRepository {
    val context = LocalContext.current.applicationContext
    return remember(context) { RecognitionAppearanceRepository(context) }
}

@Composable
internal fun RecognitionStyleSettings() {
    val repository = rememberRecognitionAppearance()
    val style by repository.buttonStyle.collectAsStateWithLifecycle(initialValue = RecognitionButtonStyle.DEFAULT)
    val scope = rememberCoroutineScope()
    var stageName by rememberSaveable { mutableStateOf(RecognitionStage.LISTENING.name) }
    val stage = RecognitionStage.valueOf(stageName)
    val palette = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Text(tr("Recognition button"), style = MaterialTheme.typography.headlineSmall)
    Text(tr("Choose a button and its listening animation. The preview does not use your microphone."), style = MaterialTheme.typography.bodyMedium, color = palette.onSurfaceVariant)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(palette.surface).border(1.dp, palette.primary, shape).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("LIVE PREVIEW"), color = palette.primary, style = MaterialTheme.typography.labelLarge)
            Text(tr(style.title), style = MaterialTheme.typography.titleMedium)
        }
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            RecognitionButton(style, stage, Modifier.size(minOf(maxWidth, 240.dp)), demo = true)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(RecognitionStage.IDLE to "Idle", RecognitionStage.LISTENING to "Listen", RecognitionStage.MATCHING to "Match").forEach { (state, label) ->
                FilterChip(stage == state, { stageName = state.name }, label = { Text(tr(label), style = MaterialTheme.typography.labelMedium, maxLines = 1) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.primary, selectedLabelColor = palette.onPrimary), modifier = Modifier.weight(1f))
            }
        }
    }
    Text(tr("BUTTON DESIGNS"), style = MaterialTheme.typography.labelLarge, color = palette.primary)
    RecognitionButtonStyle.entries.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { option ->
                val selected = option == style
                Column(
                    Modifier.weight(1f).clip(shape).background(if (selected) palette.primary.copy(alpha = .10f) else palette.surface)
                        .border(if (selected) 2.dp else 1.dp, if (selected) palette.primary else palette.outline.copy(alpha = .65f), shape)
                        .selectable(selected, role = Role.RadioButton, onClick = { scope.launch { repository.setStyle(option) } })
                        .padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(option.title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        if (selected) Icon(Icons.Default.Check, null, tint = palette.primary, modifier = Modifier.size(18.dp))
                    }
                    RecognitionButton(option, if (selected) stage else RecognitionStage.LISTENING, Modifier.size(108.dp), demo = true, animate = selected, showLabels = false)
                    Text(tr(option.description), style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant, minLines = 2)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    OutlinedButton(onClick = { scope.launch { repository.setStyle(RecognitionButtonStyle.DEFAULT) } }, modifier = Modifier.fillMaxWidth()) { Text(tr("Reset recognition button")) }
}

@Composable
internal fun RecognitionStyleLink(onClick: () -> Unit) {
    val repository = rememberRecognitionAppearance()
    val style by repository.buttonStyle.collectAsStateWithLifecycle(initialValue = RecognitionButtonStyle.DEFAULT)
    val palette = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Surface(onClick = onClick, color = palette.surface, shape = shape, border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RecognitionButton(style, RecognitionStage.LISTENING, Modifier.size(82.dp), demo = true, animate = false, showLabels = false)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(tr("Recognition button"), style = MaterialTheme.typography.titleMedium)
                Text(tr(style.title), color = palette.primary, style = MaterialTheme.typography.bodySmall)
                Text(tr("Button design and animation"), color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = palette.primary)
        }
    }
}
