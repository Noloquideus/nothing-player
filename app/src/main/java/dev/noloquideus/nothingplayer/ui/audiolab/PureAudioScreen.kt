package dev.noloquideus.nothingplayer.ui.audiolab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.playback.PlaybackRuntime
import dev.noloquideus.nothingplayer.playback.PureAudioPhase
import dev.noloquideus.nothingplayer.playback.PureAudioState
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome

@Composable
fun PureAudioScreen(runtime: PlaybackRuntime, onBack: () -> Unit) {
    val status by PureAudioState.status.collectAsStateWithLifecycle()
    val playing by runtime.isPlaying.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr("PURE AUDIO"), tr("USB OUTPUT"), onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            tr(when (status.phase) {
                                PureAudioPhase.OFF -> "NORMAL PLAYBACK"
                                PureAudioPhase.WAITING -> "WAITING FOR FORMAT"
                                PureAudioPhase.UNSUPPORTED -> "NORMAL PLAYBACK RESTORED"
                                PureAudioPhase.REQUEST_ACCEPTED -> "MIXER ACCEPTED"
                                PureAudioPhase.TRACK_CONFIGURED -> "OUTPUT FORMAT MATCHED"
                            }),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(tr(status.message), style = MaterialTheme.typography.bodyMedium)
                        status.routeName?.let { route ->
                            Text(route, style = MaterialTheme.typography.titleMedium)
                        }
                        if (status.sampleRate > 0) Text(
                            status.sampleRate.toString() + " Hz / " + status.channelCount + " ch / 16-bit PCM",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (status.requested) {
                    OutlinedButton(
                        onClick = { PureAudioState.setRequested(false) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr("Return to normal playback")) }
                } else {
                    Button(
                        onClick = { confirm = true },
                        enabled = !playing,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr("Enable Pure Audio")) }
                    if (playing) Text(
                        tr("Pause playback to enable the mode."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("WHAT CHANGES"), style = MaterialTheme.typography.titleMedium)
                        Text(tr("Only compatible USB outputs supporting the exact decoded 16-bit mono or stereo PCM are eligible. Source-to-PCM decoder conversion is not verified."))
                        Text(tr("Smart Gain, all app DSP, device correction and crossfade are bypassed only on the accepted Pure Audio path. Presets are not modified."))
                        Text(tr("The mode is session-only. An incompatible format or disconnected USB output restores normal playback. A change during active Pure Audio pauses playback."))
                        Text(tr("Android mixer acceptance and the actual AudioTrack format/route are reported separately. The app cannot verify processing inside your DAC."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(
                    tr("USB DAC volume may be controlled only by hardware in bit-perfect mode. Lower the DAC or amplifier volume before listening."),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.padding(bottom = 8.dp))
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(tr("Enable bit-perfect USB request?")) },
        text = { Text(tr("Android may bypass volume control. Lower your USB DAC or amplifier hardware volume before continuing. Playback stays paused until you start it.")) },
        confirmButton = {
            TextButton(onClick = { confirm = false; PureAudioState.setRequested(true) }) { Text(tr("Enable")) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("Cancel")) } },
    )
}
