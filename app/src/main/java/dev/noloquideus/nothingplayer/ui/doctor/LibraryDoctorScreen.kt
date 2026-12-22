package dev.noloquideus.nothingplayer.ui.doctor

import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.data.StorageHealth
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.dna.AUDIO_DNA_ALGORITHM_VERSION
import dev.noloquideus.nothingplayer.dna.AudioDnaAnalysisTaskEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaTaskStatus
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

private val SurfaceBlack get() = NothingBlack
private val Card get() = NothingSurface
private val CardSoft get() = NothingSurfaceHigh
private val Muted get() = NothingGray
private val Green = Color(0xFF70D2AD)
private val Amber = Color(0xFFE0B15D)

@Composable
fun LibraryDoctorScreen(
    trackRepository: TrackRepository,
    audioDnaRepository: AudioDnaRepository,
    onBack: () -> Unit,
) {
    val tracks by trackRepository.tracks.collectAsStateWithLifecycle(initialValue = emptyList())
    val profiles by audioDnaRepository.allProfiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val tasks by audioDnaRepository.analysisTasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var storageHealth by remember { mutableStateOf(StorageHealth(emptyList(), emptyList())) }
    var scanning by remember { mutableStateOf(false) }
    var lastScan by remember { mutableLongStateOf(0L) }
    var selectedIssue by remember { mutableStateOf<Issue?>(null) }
    var recentlyRemoved by remember { mutableStateOf<List<Track>>(emptyList()) }
    var pendingPermanentDelete by remember { mutableStateOf<Track?>(null) }

    val report = remember(tracks, profiles, tasks, storageHealth) {
        buildReport(tracks, profiles, tasks, storageHealth)
    }

    fun runDiagnostics() {
        if (scanning) return
        scanning = true
        scope.launch {
            storageHealth = runCatching { trackRepository.reconcileStorage() }.getOrDefault(storageHealth)
            recentlyRemoved = runCatching { trackRepository.recentlyRemoved() }.getOrDefault(recentlyRemoved)
            lastScan = System.currentTimeMillis()
            scanning = false
        }
    }

    LaunchedEffect(Unit) { runDiagnostics() }

    pendingPermanentDelete?.let { track ->
        AlertDialog(
            onDismissRequest = { pendingPermanentDelete = null },
            title = { Text(tr("Delete permanently?")) },
            text = { Text("“${track.title}” and its unused managed files will be removed. Shared files used by other tracks stay on disk.", color = Muted, fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    val target = track
                    pendingPermanentDelete = null
                    scope.launch {
                        if (trackRepository.permanentlyDelete(target.uri)) recentlyRemoved = recentlyRemoved.filterNot { it.uri == target.uri }
                    }
                }) { Text(tr("DELETE"), color = NothingRed) }
            },
            dismissButton = { TextButton(onClick = { pendingPermanentDelete = null }) { Text(tr("CANCEL")) } },
        )
    }

    selectedIssue?.let { issue ->
        AlertDialog(
            onDismissRequest = { selectedIssue = null },
            title = { Text(issue.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(issue.description, color = Muted, fontSize = 12.sp)
                    issue.tracks.take(60).forEach { track ->
                        Text("• ${track.title} — ${track.artist}", fontSize = 11.sp)
                    }
                    issue.files.take(60).forEach { path ->
                        Text("• $path", fontSize = 11.sp)
                    }
                    if (issue.tracks.size > 60) Text("…and ${issue.tracks.size - 60} more", color = Muted, fontSize = 11.sp)
                }
            },
            confirmButton = {
                if (issue.repairLabel != null) {
                    TextButton(onClick = {
                        val action = issue.repairLabel
                        selectedIssue = null
                        scope.launch {
                            when (action) {
                                trNow("REPAIR LYRICS") -> trackRepository.repairMissingLyrics()
                                trNow("REPAIR ARTWORK") -> trackRepository.repairMissingArtwork()
                                trNow("DELETE ORPHANS") -> trackRepository.deleteOrphanedManagedFiles()
                                trNow("RESCAN") -> trackRepository.reconcileStorage()
                            }
                            runDiagnostics()
                        }
                    }) { Text(issue.repairLabel, color = NothingRed) }
                } else {
                    TextButton(onClick = { selectedIssue = null }) { Text(tr("CLOSE")) }
                }
            },
            dismissButton = { TextButton(onClick = { selectedIssue = null }) { Text(tr("CLOSE")) } },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(SurfaceBlack).windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, tr("Back"), tint = NothingRed) }
                Spacer(Modifier.weight(1f))
                Text(tr("Library doctor"), color = NothingWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Icon(Icons.Default.InsertDriveFile, tr("Report"), tint = Muted, modifier = Modifier.size(20.dp))
            }
        }
        item {
            DoctorSummary(report = report, scanning = scanning, onRun = ::runDiagnostics)
        }
        if (recentlyRemoved.isNotEmpty()) {
            item {
                RecentlyRemovedCard(
                    tracks = recentlyRemoved,
                    onRestore = { track ->
                        scope.launch {
                            if (trackRepository.restore(track.uri)) recentlyRemoved = recentlyRemoved.filterNot { it.uri == track.uri }
                        }
                    },
                    onDeletePermanently = { track -> pendingPermanentDelete = track },
                )
            }
        }
        item { SectionTitle(tr("FILES & INTEGRITY")) }
        item { IssueRow(tr("Missing audio"), report.missingAudio, Icons.Default.AudioFile, NothingRed, report.issueTracks[tr("Missing audio")].orEmpty(), repairLabel = tr("RESCAN"), selectedIssue = { selectedIssue = it }) }
        item { IssueRow(tr("Exact duplicates"), report.exactDuplicates, Icons.Default.ContentCopy, Amber, report.issueTracks[tr("Exact duplicates")].orEmpty(), selectedIssue = { selectedIssue = it }) }
        item { IssueRow(tr("Orphaned files"), report.orphanedFiles, Icons.Default.FolderOff, Amber, emptyList(), files = report.orphanedFilePaths, repairLabel = tr("DELETE ORPHANS"), selectedIssue = { selectedIssue = it }) }
        item { IssueRow(tr("Corrupted audio"), report.corruptedAudio, Icons.Default.BrokenImage, Green, report.issueTracks[tr("Corrupted audio")].orEmpty(), selectedIssue = { selectedIssue = it }) }
        item { SectionTitle(tr("METADATA & ANALYSIS")) }
        item { IssueRow(tr("Missing artwork"), report.missingArtwork, Icons.Default.ImageNotSupported, Color.LightGray, report.issueTracks[tr("Missing artwork")].orEmpty(), repairLabel = tr("REPAIR ARTWORK"), selectedIssue = { selectedIssue = it }) }
        item { IssueRow(tr("Missing lyrics"), report.missingLyrics, Icons.Default.Lyrics, Color.LightGray, report.issueTracks[tr("Missing lyrics")].orEmpty(), repairLabel = tr("REPAIR LYRICS"), selectedIssue = { selectedIssue = it }) }
        item { IssueRow(tr("Unknown artists"), report.unknownArtists, Icons.Default.HelpOutline, Color.LightGray, report.issueTracks[tr("Unknown artists")].orEmpty(), selectedIssue = { selectedIssue = it }) }
        item { IssueRow(tr("Audio DNA pending"), report.dnaPending, Icons.Default.GraphicEq, Amber, report.issueTracks[tr("Audio DNA pending")].orEmpty(), selectedIssue = { selectedIssue = it }) }
        item { AudioDnaCard(report, tracks, audioDnaRepository, scope) }
        item { SectionTitle(tr("STORAGE")) }
        item { StorageCard(report.storage) }
        if (lastScan > 0) {
            item {
                Text("Last scan: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(lastScan))}", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

private data class Issue(val title: String, val description: String, val tracks: List<Track>, val files: List<String> = emptyList(), val repairLabel: String? = null)

private data class DoctorReport(
    val total: Int,
    val available: Int,
    val missingAudio: Int,
    val exactDuplicates: Int,
    val orphanedFiles: Int,
    val orphanedFilePaths: List<String>,
    val corruptedAudio: Int,
    val missingArtwork: Int,
    val missingLyrics: Int,
    val unknownArtists: Int,
    val dnaPending: Int,
    val dnaAnalyzed: Int,
    val dnaAnalyzing: Int,
    val dnaFailed: Int,
    val dnaOutdated: Int,
    val dnaPendingTracks: List<Track>,
    val storage: StorageReport,
    val issueTracks: Map<String, List<Track>>,
)

private data class StorageReport(val audio: Long, val artwork: Long, val analysis: Long, val cache: Long) {
    val total: Long get() = audio + artwork + analysis + cache
}

private fun buildReport(
    tracks: List<Track>,
    profiles: List<dev.noloquideus.nothingplayer.dna.AudioDnaEntity>,
    tasks: List<AudioDnaAnalysisTaskEntity>,
    health: StorageHealth,
): DoctorReport {
    val missing = tracks.filterNot { it.isAvailable }
    val corrupt = tracks.filter { it.isAvailable && it.durationMs <= 0L }
    val missingArtwork = tracks.filter { it.artwork == null }
    val missingLyrics = tracks.filter { it.lyrics.isBlank() && it.lyricsLrc.isBlank() }
    val unknown = tracks.filter { it.artist.isBlank() || it.artist.equals("unknown", true) || it.artist.equals(trNow("unknown artist"), true) }
    val duplicateUris = tracks.filter { !it.audioHash.isNullOrBlank() }.groupBy { it.audioHash }.values.flatMap { group -> group.drop(1) }
    val profileByUri = profiles.associateBy { it.trackUri }
    val validProfiles = tracks.filter { track ->
        val profile = profileByUri[track.uri]
        profile != null && profile.sourceHash == AudioDnaRepository.sourceHash(track) && profile.analysisVersion >= AUDIO_DNA_ALGORITHM_VERSION
    }
    val running = tasks.filter { it.taskStatus() == AudioDnaTaskStatus.RUNNING }
    val pending = tasks.filter { it.taskStatus() == AudioDnaTaskStatus.PENDING || it.taskStatus() == AudioDnaTaskStatus.PAUSED || it.taskStatus() == AudioDnaTaskStatus.CANCELLED }
    val failed = tasks.filter { it.taskStatus() == AudioDnaTaskStatus.FAILED }
    val outdated = profiles.filter { it.analysisVersion < AUDIO_DNA_ALGORITHM_VERSION }
    val dnaPendingTracks = tracks.filter { it.uri in (pending + running + failed).map { task -> task.trackUri }.toSet() }
    val storage = StorageReport(
        audio = tracks.mapNotNull { it.localFilePath?.takeIf { path -> path.startsWith("/") } }.sumOf { path -> File(path).length() },
        artwork = tracks.sumOf { it.artwork?.size?.toLong() ?: 0L },
        analysis = profiles.sumOf { profile -> (profile.waveform.length + profile.waveformMedium.length + profile.waveformFine.length + 256).toLong() },
        cache = 0L,
    )
    val issueTracks = mapOf(
        trNow("Missing audio") to missing,
        trNow("Exact duplicates") to duplicateUris,
        trNow("Corrupted audio") to corrupt,
        trNow("Missing artwork") to missingArtwork,
        trNow("Missing lyrics") to missingLyrics,
        trNow("Unknown artists") to unknown,
        trNow("Audio DNA pending") to dnaPendingTracks,
    )
    return DoctorReport(
        total = tracks.size, available = tracks.count { it.isAvailable }, missingAudio = missing.size,
        exactDuplicates = duplicateUris.size, orphanedFiles = health.orphanedManagedFiles.size, orphanedFilePaths = health.orphanedManagedFiles, corruptedAudio = corrupt.size,
        missingArtwork = missingArtwork.size, missingLyrics = missingLyrics.size, unknownArtists = unknown.size,
        dnaPending = pending.size, dnaAnalyzed = validProfiles.size, dnaAnalyzing = running.size, dnaFailed = failed.size,
        dnaOutdated = outdated.size, dnaPendingTracks = dnaPendingTracks, storage = storage, issueTracks = issueTracks,
    )
}

@Composable
private fun DoctorSummary(report: DoctorReport, scanning: Boolean, onRun: () -> Unit) {
    Surface(color = Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverageRing(report.available, report.total)
                Column(Modifier.padding(start = 14.dp)) {
                    Text(tr("Library available"), color = NothingWhite, fontWeight = FontWeight.Bold)
                    Text("${report.available} of ${report.total} tracks ready to play", color = Muted, fontSize = 12.sp)
                    Text(if (scanning) tr("Scanning…") else tr("Last scan: ready"), color = Green, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
            Button(onClick = onRun, enabled = !scanning, modifier = Modifier.fillMaxWidth().height(46.dp), colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) {
                Icon(if (scanning) Icons.Default.Sync else Icons.Default.Analytics, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (scanning) tr("Scanning…") else tr("Run diagnostics"))
            }
        }
    }
}

@Composable
private fun RecentlyRemovedCard(
    tracks: List<Track>,
    onRestore: (Track) -> Unit,
    onDeletePermanently: (Track) -> Unit,
) {
    Surface(color = Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Recently removed"), color = NothingWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(tr("Tracks are kept with their files until you choose an action."), color = Muted, fontSize = 11.sp)
            tracks.take(50).forEach { track ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = NothingWhite, fontSize = 12.sp, maxLines = 1)
                        Text(track.artist, color = Muted, fontSize = 10.sp, maxLines = 1)
                    }
                    TextButton(onClick = { onRestore(track) }) { Text(tr("RESTORE"), color = Green, fontSize = 10.sp) }
                    TextButton(onClick = { onDeletePermanently(track) }) { Text(tr("DELETE"), color = NothingRed, fontSize = 10.sp) }
                }
            }
            if (tracks.size > 50) Text("…and ${tracks.size - 50} more", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun CoverageRing(available: Int, total: Int) {
    val percentage = if (total == 0) 100 else (available * 100f / total).roundToInt()
    Surface(color = Color.Transparent, shape = RoundedCornerShape(50.dp), modifier = Modifier.size(96.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("$percentage%", color = NothingWhite, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(tr("COVERAGE"), color = Muted, fontSize = 7.sp)
        }
    }
}

@Composable
private fun SectionTitle(text: String) = Text(text, color = NothingWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))

@Composable
private fun IssueRow(title: String, count: Int, icon: ImageVector, tint: Color, tracks: List<Track>, files: List<String> = emptyList(), repairLabel: String? = null, selectedIssue: (Issue) -> Unit) {
    Surface(
        color = Card, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable { selectedIssue(Issue(title, trNow("Tracks matching this diagnostic"), tracks, files, repairLabel)) },
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, title, tint = tint, modifier = Modifier.size(19.dp))
            Text(title, color = NothingWhite, fontSize = 12.sp, modifier = Modifier.padding(start = 9.dp).weight(1f))
            Text(count.toString(), color = if (count > 0) tint else Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("›", color = Muted, fontSize = 20.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun AudioDnaCard(report: DoctorReport, tracks: List<Track>, repository: AudioDnaRepository, scope: kotlinx.coroutines.CoroutineScope) {
    Surface(color = Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Audio DNA status"), color = NothingWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.GraphicEq, tr("Audio DNA"), tint = NothingRed)
            }
            val total = report.available.coerceAtLeast(1)
            val progress = (report.dnaAnalyzed.toFloat() / total).coerceIn(0f, 1f)
            Text("${report.dnaAnalyzed} / ${report.available}", color = NothingWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Tracks analyzed · ${(progress * 100).roundToInt()}%", color = Muted, fontSize = 11.sp)
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = NothingRed, trackColor = CardSoft)
            DnaCountRow(tr("Completed"), report.dnaAnalyzed, Green)
            DnaCountRow(tr("Analyzing"), report.dnaAnalyzing, NothingRed)
            DnaCountRow(tr("Pending"), report.dnaPending, Muted)
            DnaCountRow(tr("Outdated profiles"), report.dnaOutdated, Amber)
            DnaCountRow(tr("Failed"), report.dnaFailed, NothingRed)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { scope.launch { repository.pauseAutomaticAnalysis() } }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = CardSoft)) {
                    Icon(Icons.Default.PauseCircle, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text(tr("Pause"), fontSize = 11.sp)
                }
                Button(onClick = { scope.launch { repository.retryFailed(tracks) } }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text(tr("Retry failed"), fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun DnaCountRow(label: String, value: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("•", color = color, fontSize = 18.sp)
        Text(label, color = NothingWhite, fontSize = 12.sp, modifier = Modifier.padding(start = 5.dp).weight(1f))
        Text(value.toString(), color = color, fontSize = 12.sp)
    }
}

@Composable
private fun StorageCard(storage: StorageReport) {
    Surface(color = Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(formatBytes(storage.total), color = NothingWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxWidth(), color = NothingRed, trackColor = CardSoft)
            StorageRow(tr("Audio"), storage.audio, NothingRed)
            StorageRow(tr("Artwork"), storage.artwork, Color.LightGray)
            StorageRow(tr("Analysis & lyrics"), storage.analysis, Amber)
            StorageRow(tr("Cache"), storage.cache, Color(0xFFD8BFC9))
        }
    }
}

@Composable
private fun StorageRow(label: String, bytes: Long, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("●", color = color, fontSize = 10.sp)
        Text(label, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp).weight(1f))
        Text(formatBytes(bytes), color = NothingWhite, fontSize = 11.sp)
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf(trNow("KB"), trNow("MB"), trNow("GB"))
    var value = bytes.toDouble()
    var index = -1
    while (value >= 1024 && index < units.lastIndex) { value /= 1024; index++ }
    return String.format(java.util.Locale.US, "%.2f %s", value, units[index])
}
