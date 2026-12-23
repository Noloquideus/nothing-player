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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.data.StorageHealth
import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy
import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy.AudioStatus
import dev.noloquideus.nothingplayer.data.LibraryDoctorScanner
import dev.noloquideus.nothingplayer.data.DoctorRepairResult
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.dna.AUDIO_DNA_ALGORITHM_VERSION
import dev.noloquideus.nothingplayer.dna.AudioDnaAnalysisTaskEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaTaskStatus
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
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
    val context = LocalContext.current.applicationContext
    val scanner = remember(context) { LibraryDoctorScanner(context) }
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<ScanSnapshot?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var repairing by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableStateOf(0 to 0) }
    var status by remember { mutableStateOf<String?>(null) }
    var selectedIssue by remember { mutableStateOf<Issue?>(null) }
    var recentlyRemoved by remember { mutableStateOf<List<Track>>(emptyList()) }
    var pendingPermanentDelete by remember { mutableStateOf<Track?>(null) }
    val busy = scanning || repairing

    val report = remember(tracks, profiles, tasks, snapshot) { buildReport(tracks, profiles, tasks, snapshot) }

    suspend fun performScan() {
        scanning = true
        progress = 0 to 0
        try {
            val health = trackRepository.doctorStorageSnapshot()
            val fresh = trackRepository.tracks.first()
            val probes = scanner.scan(fresh) { done, total ->
                // Scanner runs on IO; publish progress on Compose's main dispatcher at reasonable intervals.
                if (done == total || done % 5 == 0) withContext(Dispatchers.Main.immediate) { progress = done to total }
            }
            recentlyRemoved = trackRepository.recentlyRemoved()
            snapshot = withContext(Dispatchers.Default) { buildScanSnapshot(probes, health) }
        } finally { scanning = false }
    }

    fun runDiagnostics() {
        if (scanning || repairing) return
        scanning = true
        status = null
        activeJob = scope.launch {
            try { performScan() }
            catch (cancelled: CancellationException) {
                status = trNow("Scan cancelled. Previous results, if any, are unchanged.")
                throw cancelled
            } catch (_: Exception) {
                status = trNow("Scan could not finish. Check storage access and try again.")
            } finally { scanning = false }
        }
    }

    fun runRepair(issue: Issue) {
        if (scanning || repairing || issue.action == null) return
        repairing = true
        status = null
        activeJob = scope.launch {
            try {
                val result: DoctorRepairResult = when (issue.action) {
                    RepairAction.LYRICS -> trackRepository.doctorRepairLyrics(issue.tracks)
                    RepairAction.ARTWORK -> trackRepository.doctorRepairArtwork(issue.tracks)
                    RepairAction.TAGS -> trackRepository.doctorRepairTags(issue.fixes)
                    RepairAction.DUPLICATES -> trackRepository.doctorRemoveDuplicates(issue.groups)
                    RepairAction.ORPHANS -> trackRepository.doctorDeleteReviewedOrphans(issue.files)
                }
                status = "${trNow("Fixed")}: ${result.changed} / ${result.attempted} · ${trNow("Skipped")}: ${result.skipped} · ${trNow("Failed")}: ${result.failed}"
                performScan()
            } catch (cancelled: CancellationException) {
                status = trNow("Repair stopped. Run diagnostics again to check completed changes.")
                throw cancelled
            } catch (_: Exception) {
                status = trNow("Operation interrupted. Run diagnostics again to check completed changes.")
            } finally {
                repairing = false
                scanning = false
            }
        }
    }

    LaunchedEffect(Unit) { runDiagnostics() }

    pendingPermanentDelete?.let { track ->
        AlertDialog(
            onDismissRequest = { pendingPermanentDelete = null },
            title = { Text(tr("Delete permanently?")) },
            text = { Text("${track.title} · ${tr("Unused managed files will be removed. Shared files stay on disk.")}", color = Muted, fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    pendingPermanentDelete = null
                    scope.launch {
                        if (trackRepository.permanentlyDelete(track.uri)) recentlyRemoved = recentlyRemoved.filterNot { it.uri == track.uri }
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(issue.description, color = Muted, fontSize = 12.sp)
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (issue.groups.isNotEmpty()) {
                            items(issue.groups) { group ->
                                Column(Modifier.fillMaxWidth().background(CardSoft, RoundedCornerShape(8.dp)).padding(8.dp)) {
                                    Text("${tr("KEEP")}: ${group.keep.title} — ${group.keep.artist}", color = Green, fontSize = 12.sp)
                                    group.extras.forEach { track ->
                                        Text("${tr("DUPLICATE CANDIDATE")}: ${track.title} — ${track.artist}", color = Amber, fontSize = 11.sp)
                                    }
                                }
                            }
                        } else if (issue.fixes.isNotEmpty()) {
                            items(issue.fixes) { fix ->
                                Column(Modifier.padding(vertical = 3.dp)) {
                                    Text("${fix.track.title} — ${fix.track.artist}", color = Muted, fontSize = 11.sp)
                                    Text("→ ${fix.title} — ${fix.artist}", color = Green, fontSize = 12.sp)
                                }
                            }
                        } else {
                            items(issue.tracks) { track ->
                                Text("${track.title} — ${track.artist}", fontSize = 12.sp)
                            }
                            items(issue.files) { path -> Text(path, fontSize = 11.sp) }
                        }
                    }
                    if (issue.action != null) Text(tr(issue.action.confirmation), color = if (issue.action == RepairAction.ORPHANS) NothingRed else Amber, fontSize = 11.sp)
                }
            },
            confirmButton = {
                if (issue.action != null) {
                    TextButton(onClick = {
                        selectedIssue = null
                        runRepair(issue)
                    }, enabled = !busy) { Text(tr(issue.action.label), color = NothingRed) }
                } else TextButton(onClick = { selectedIssue = null }) { Text(tr("CLOSE")) }
            },
            dismissButton = { if (issue.action != null) TextButton(onClick = { selectedIssue = null }) { Text(tr("CANCEL")) } },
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
                Text(tr("Library doctor"), color = NothingWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(Icons.Default.InsertDriveFile, tr("Report"), tint = Muted, modifier = Modifier.size(20.dp))
            }
        }
        item { DoctorSummary(report, snapshot != null, scanning, repairing, progress, ::runDiagnostics) { activeJob?.cancel() } }
        status?.let { message -> item { Text(message, color = Amber, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp)) } }
        if (recentlyRemoved.isNotEmpty()) {
            item {
                RecentlyRemovedCard(
                    tracks = recentlyRemoved,
                    onRestore = { track ->
                        if (!busy) scope.launch {
                            if (trackRepository.restore(track.uri)) recentlyRemoved = recentlyRemoved.filterNot { it.uri == track.uri }
                            runDiagnostics()
                        }
                    },
                    onDeletePermanently = { track -> if (!busy) pendingPermanentDelete = track },
                )
            }
        }
        if (snapshot != null) {
            item { SectionTitle(tr("FILES & INTEGRITY")) }
            items(report.integrityIssues) { issue ->
                IssueRow(issue, enabled = !busy, selectedIssue = { selectedIssue = it })
            }
            item { SectionTitle(tr("METADATA & ANALYSIS")) }
            items(report.metadataIssues) { issue ->
                IssueRow(issue, enabled = !busy, selectedIssue = { selectedIssue = it })
            }
        }
        item { AudioDnaCard(report, tracks, audioDnaRepository, scope) }
        if (snapshot != null) {
            item { SectionTitle(tr("STORAGE")) }
            item { StorageCard(report.storage) }
            item {
                Text("${tr("Last scan")}: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(snapshot!!.completedAt))}", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

private enum class RepairAction(val label: String, val confirmation: String) {
    LYRICS("FIND MISSING LYRICS", "Uses configured online lyrics providers; existing lyrics and audio files are never overwritten."),
    ARTWORK("FIND ARTWORK", "Uses configured online artwork search to fill missing or invalid covers in the library."),
    TAGS("APPLY TAG FIXES", "Only the listed title and artist changes will be saved in the player library, not the original files."),
    DUPLICATES("MOVE DUPLICATES", "Keep the marked tracks. Eligible entries move to Recently removed; album entries and tracks with alternate audio versions are skipped. Audio files and listening history are not deleted."),
    ORPHANS("DELETE REVIEWED FILES", "Permanently deletes only these unreferenced app-managed audio files. This cannot be undone."),
}

private data class Issue(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val tint: Color,
    val tracks: List<Track> = emptyList(),
    val files: List<String> = emptyList(),
    val groups: List<LibraryDoctorPolicy.DuplicateGroup> = emptyList(),
    val fixes: List<LibraryDoctorPolicy.TagFix> = emptyList(),
    val action: RepairAction? = null,
) {
    val count: Int get() = tracks.size + files.size + groups.sumOf { it.extras.size } + fixes.size
}

private data class ScanSnapshot(
    val total: Int,
    val readable: Int,
    val integrityIssues: List<Issue>,
    val metadataIssues: List<Issue>,
    val audioBytes: Long,
    val artworkBytes: Long,
    val completedAt: Long,
)
private data class DoctorReport(
    val total: Int,
    val available: Int,
    val integrityIssues: List<Issue>,
    val metadataIssues: List<Issue>,
    val dnaPending: Int,
    val dnaAnalyzed: Int,
    val dnaAnalyzing: Int,
    val dnaFailed: Int,
    val dnaOutdated: Int,
    val storage: StorageReport,
)

private data class StorageReport(val audio: Long, val artwork: Long, val analysis: Long) {
    val total: Long get() = audio + artwork + analysis
}

private fun buildScanSnapshot(probes: List<LibraryDoctorPolicy.Probe>, health: StorageHealth): ScanSnapshot {
    val readable = probes.filter { it.status == AudioStatus.READABLE }
    val missing = probes.filter { it.status == AudioStatus.INACCESSIBLE }.map { it.track }
    val noLocal = probes.filter { it.status == AudioStatus.NO_LOCAL_AUDIO }.map { it.track }
    val corrupt = probes.filter { it.status == AudioStatus.UNREADABLE }.map { it.track }
    val changed = readable.filter { probe -> !probe.track.audioHash.isNullOrBlank() && !probe.hash.equals(probe.track.audioHash, true) }.map { it.track }
    val missingArtwork = probes.filter { it.invalidArtwork }.map { it.track }
    val missingLyrics = probes.map { it.track }.filter { it.lyrics.isBlank() && it.lyricsLrc.isBlank() }
    val fixes = probes.mapNotNull(LibraryDoctorPolicy::tagFix)
    val fixableUris = fixes.map { it.track.uri }.toSet()
    val unresolvedTags = probes.filter { LibraryDoctorPolicy.malformedTags(it) && it.track.uri !in fixableUris }.map { it.track }
    val groups = LibraryDoctorPolicy.exactDuplicates(probes)
    val possible = LibraryDoctorPolicy.possibleDuplicates(probes)
    val integrity = listOf(
        Issue("Missing audio", "Local file is missing or permission to read it is unavailable.", Icons.Default.AudioFile, NothingRed, tracks = missing),
        Issue("No local audio", "These are metadata-only or online entries without downloaded audio.", Icons.Default.InsertDriveFile, Muted, tracks = noLocal),
        Issue("Corrupted or unsupported audio", "Android could not read sampled audio packets. The container probe checks the start and later seek points when supported; it is not a full decode test.", Icons.Default.BrokenImage, NothingRed, tracks = corrupt),
        Issue("Changed checksums", "The current file bytes differ from the stored import checksum. Review before replacing audio.", Icons.Default.Warning, Amber, tracks = changed),
        Issue("Exact duplicates", "Verified byte-identical by SHA-256. Review which entries will be kept and which will be moved.", Icons.Default.ContentCopy, Amber, groups = groups, action = RepairAction.DUPLICATES.takeIf { groups.isNotEmpty() }),
        Issue("Possible duplicates", "Matching artist and title but different bytes: these may be alternate versions. No automatic removal.", Icons.Default.ContentCopy, Amber, tracks = possible),
        Issue("Orphaned files", "Unreferenced audio in the app's private music folder, excluding recently created files.", Icons.Default.FolderOff, Amber, files = health.orphanedManagedFiles, action = RepairAction.ORPHANS.takeIf { health.orphanedManagedFiles.isNotEmpty() }),
    )
    val metadata = listOf(
        Issue("Missing or invalid artwork", "No readable embedded library cover. Search can fill these covers without changing original music.", Icons.Default.ImageNotSupported, Color.LightGray, tracks = missingArtwork, action = RepairAction.ARTWORK.takeIf { missingArtwork.isNotEmpty() }),
        Issue("Missing lyrics", "Neither plain lyrics nor synced LRC are available. Instrumental tracks may intentionally have no lyrics.", Icons.Default.Lyrics, Color.LightGray, tracks = missingLyrics, action = RepairAction.LYRICS.takeIf { missingLyrics.isNotEmpty() }),
        Issue("Repairable tags", "Trim and normalize labels or fill placeholders from embedded title and artist tags.", Icons.Default.HelpOutline, Amber, fixes = fixes, action = RepairAction.TAGS.takeIf { fixes.isNotEmpty() }),
        Issue("Tags requiring review", "A title or artist is missing or unknown, and no trustworthy automatic correction was found. Use the track editor.", Icons.Default.HelpOutline, Amber, tracks = unresolvedTags),
    )
    return ScanSnapshot(
        total = probes.size,
        readable = readable.size,
        integrityIssues = integrity,
        metadataIssues = metadata,
        audioBytes = probes.filter { it.bytes > 0L }.distinctBy { it.location }.sumOf { it.bytes },
        artworkBytes = probes.sumOf { it.track.artwork?.size?.toLong() ?: 0L },
        completedAt = System.currentTimeMillis(),
    )
}

private fun buildReport(
    tracks: List<Track>,
    profiles: List<dev.noloquideus.nothingplayer.dna.AudioDnaEntity>,
    tasks: List<AudioDnaAnalysisTaskEntity>,
    snapshot: ScanSnapshot?,
): DoctorReport {
    val profileByUri = profiles.associateBy { it.trackUri }
    val validProfiles = tracks.filter { track ->
        val profile = profileByUri[track.uri]
        profile != null && profile.sourceHash == AudioDnaRepository.sourceHash(track) && profile.analysisVersion >= AUDIO_DNA_ALGORITHM_VERSION
    }
    val running = tasks.filter { it.taskStatus() == AudioDnaTaskStatus.RUNNING }
    val pending = tasks.filter { it.taskStatus() == AudioDnaTaskStatus.PENDING || it.taskStatus() == AudioDnaTaskStatus.PAUSED || it.taskStatus() == AudioDnaTaskStatus.CANCELLED }
    val failed = tasks.filter { it.taskStatus() == AudioDnaTaskStatus.FAILED }
    val outdated = profiles.filter { it.analysisVersion < AUDIO_DNA_ALGORITHM_VERSION }
    return DoctorReport(
        total = snapshot?.total ?: tracks.size,
        available = snapshot?.readable ?: tracks.count { it.isAvailable },
        integrityIssues = snapshot?.integrityIssues.orEmpty(),
        metadataIssues = snapshot?.metadataIssues.orEmpty(),
        dnaPending = pending.size, dnaAnalyzed = validProfiles.size, dnaAnalyzing = running.size, dnaFailed = failed.size,
        dnaOutdated = outdated.size,
        storage = StorageReport(snapshot?.audioBytes ?: 0L, snapshot?.artworkBytes ?: 0L,
            profiles.sumOf { (it.waveform.length + it.waveformMedium.length + it.waveformFine.length + 256).toLong() }),
    )
}

@Composable
private fun DoctorSummary(report: DoctorReport, completed: Boolean, scanning: Boolean, repairing: Boolean, progress: Pair<Int, Int>, onRun: () -> Unit, onStop: () -> Unit) {
    Surface(color = Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (completed) CoverageRing(report.available, report.total)
                Column(Modifier.weight(1f).padding(start = if (completed) 14.dp else 0.dp)) {
                    Text(tr("Library health"), color = NothingWhite, fontWeight = FontWeight.Bold)
                    Text(if (completed) "${report.available} / ${report.total} · ${tr("Readable local audio")}" else tr("Scan audio files, checksums and metadata."), color = Muted, fontSize = 12.sp)
                    Text(tr("Scan is read-only. Repairs are optional."), color = Green, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
            if (scanning) {
                if (progress.second > 0) {
                    LinearProgressIndicator(progress = { (progress.first.toFloat() / progress.second).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = NothingRed, trackColor = CardSoft)
                    Text("${tr("Scanning:")} ${progress.first} / ${progress.second}", color = Muted, fontSize = 12.sp)
                } else LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = NothingRed, trackColor = CardSoft)
            } else if (repairing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = NothingRed, trackColor = CardSoft)
                Text(tr("Repairing reviewed items…"), color = Muted, fontSize = 12.sp)
            }
            Button(onClick = if (scanning || repairing) onStop else onRun, modifier = Modifier.fillMaxWidth().height(46.dp), colors = ButtonDefaults.buttonColors(containerColor = if (scanning || repairing) CardSoft else NothingRed)) {
                Icon(if (scanning || repairing) Icons.Default.PauseCircle else Icons.Default.Analytics, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (scanning || repairing) tr("CANCEL") else tr("Run diagnostics"))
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
    val percentage = if (total == 0) 0 else (available * 100f / total).roundToInt()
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
private fun IssueRow(issue: Issue, enabled: Boolean, selectedIssue: (Issue) -> Unit) {
    val title = tr(issue.title)
    val description = tr(issue.description)
    Surface(color = Card, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable(enabled = enabled && issue.count > 0) { selectedIssue(issue.copy(title = title, description = description)) }) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(issue.icon, title, tint = if (issue.count > 0) issue.tint else Green, modifier = Modifier.size(20.dp))
            Column(Modifier.padding(start = 9.dp).weight(1f)) {
                Text(title, color = NothingWhite, fontSize = 13.sp)
                if (issue.action != null) Text(tr("Batch action available"), color = Green, fontSize = 10.sp)
            }
            Text(issue.count.toString(), color = if (issue.count > 0) issue.tint else Green, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (issue.count > 0) Text(">", color = Muted, fontSize = 20.sp, modifier = Modifier.padding(start = 8.dp))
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
            StorageRow(tr("Audio DNA estimate"), storage.analysis, Amber)
            Text(tr("Audio size is measured from scanned active files only."), color = Muted, fontSize = 10.sp)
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
