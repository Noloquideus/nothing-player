package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.room.withTransaction
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackPersonalSettings
import dev.noloquideus.nothingplayer.model.TrackSource
import dev.noloquideus.nothingplayer.lyrics.LyricsKind
import dev.noloquideus.nothingplayer.lyrics.LyricsMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.ZoneId
import java.util.UUID
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import dev.noloquideus.nothingplayer.dna.AUDIO_DNA_ALGORITHM_VERSION
import dev.noloquideus.nothingplayer.dna.toEntity

class TrackRepository(
    private val context: Context,
    private val dao: TrackDao = AppDatabase.get(context).trackDao(),
    suppliedDependencies: TrackRepositoryDependencies? = null,
) : TrackImportUseCase {
    private val dependencies = suppliedDependencies ?: TrackRepositoryDependencies.create(context, dao)
    private val database = dependencies.database
    private val artistDao = dependencies.artistDao
    private val trackArtistDao = dependencies.trackArtistDao
    private val variantDao = dependencies.variantDao
    private val albumDao = dependencies.albumDao
    private val listeningDayDao = dependencies.listeningDayDao
    private val listeningSessionDao = dependencies.listeningSessionDao
    private val listeningHourDao by lazy { database.listeningHourDao() }
    private val artworkRepository = dependencies.artwork
    private val fileManager = dependencies.files
    private val metadataRepository = dependencies.metadata
    private val identityResolver = dependencies.identity
    private val artistRepository = dependencies.artists
    private val lyricsRepository = dependencies.lyrics
    private val protection = LibraryProtection(context)
    private val bundles = TrackBundleManager(context)
    private val relocation = StorageRelocation(context, database, dao, variantDao, protection)
    private val storageLock = Mutex()
    private val listeningLock = Mutex()
    @Volatile var listeningGeneration: Long = 0L
        private set
    val tracks: Flow<List<Track>> = dao.observeAll().map { rows -> rows.map(TrackEntity::asExternalModel) }
    val historyTracks: Flow<List<Track>> = dao.observeHistory().map { rows -> rows.map(TrackEntity::asExternalModel) }
    // A listening-time write may invalidate Room's table, but must not reset the
    // library. Only changes to the actual ordered keys are published here.
    fun libraryTrackUris(query: String, artistId: Long?, artistName: String, sortMode: String): Flow<List<String>> =
        dao.observeLibraryUris(query, artistId, artistName, sortMode).distinctUntilChanged()
    fun pagedTracks(query: String, artistId: Long?, artistName: String, sortMode: String = "default"): Flow<PagingData<Track>> =
        Pager(
            config = PagingConfig(
                pageSize = 50,
                initialLoadSize = 50,
                prefetchDistance = 10,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = { dao.pagingSource(query, artistId, artistName, sortMode) },
        ).flow.map { page -> page.map(TrackEntity::asExternalModel) }
    val artists: Flow<List<ArtistEntity>> = artistDao.observeAll()
    val mostPlayed: Flow<List<Track>> = dao.observeMostPlayed().map { rows -> rows.map(TrackEntity::asExternalModel) }
    val neverPlayed: Flow<List<Track>> = dao.observeNeverPlayed().map { rows -> rows.map(TrackEntity::asExternalModel) }
    val listeningDays: Flow<List<ListeningDayEntity>> = listeningDayDao.observeAll()
    val listeningSessions: Flow<List<ListeningSessionEntity>> = listeningSessionDao.observeAll()
    val listeningHours: Flow<List<ListeningHourEntity>> get() = listeningHourDao.observeAll()
    fun audioVariants(trackUri: String): Flow<List<TrackAudioVariant>> = variantDao.observeForTrack(trackUri)

    suspend fun ensureAudioVariant(trackUri: String) = withContext(Dispatchers.IO) {
        val track = dao.getByUri(trackUri) ?: return@withContext
        if (track.isAvailable && !track.localFilePath.isNullOrBlank() && variantDao.getForTrack(trackUri).isEmpty()) {
            variantDao.insert(TrackAudioVariant(
                trackUri = trackUri,
                label = track.sourceUrl?.toHttpUrlOrNull()?.host ?: "Current file",
                sourceType = track.sourceType,
                sourceUrl = track.sourceUrl,
                localFilePath = track.localFilePath,
                durationMs = track.durationMs,
                audioHash = track.audioHash,
                addedAt = track.importedAt,
            ))
        }
    }

    suspend fun deleteAudioVariant(trackUri: String, variantId: Long): Boolean = withContext(Dispatchers.IO) {
        val variant = variantDao.getById(trackUri, variantId) ?: return@withContext false
        // Removing a version only removes its library reference; keep the original audio.
        val remaining = variantDao.getForTrack(trackUri).filterNot { it.id == variantId }
        database.withTransaction {
            variantDao.delete(trackUri, variantId)
            val replacement = remaining.firstOrNull { fileManager.isAvailable(trackUri, it.localFilePath) }
            if (replacement != null) dao.setActiveAudioVariant(trackUri, replacement.id, replacement.sourceType, replacement.sourceUrl, replacement.localFilePath, replacement.durationMs, replacement.audioHash, true)
            else dao.clearAudio(trackUri)
        }
        true
    }

    suspend fun recordPlayStart(uri: String, day: Long = LocalDate.now().toEpochDay(), atMs: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        val now = java.time.Instant.ofEpochMilli(atMs).atZone(ZoneId.systemDefault())
        database.withTransaction {
            val track = dao.getByUri(uri) ?: return@withTransaction
            dao.recordPlayStart(uri, atMs)
            listeningDayDao.recordStart(day, uri, track.title, track.artist)
            listeningSessionDao.insert(
                ListeningSessionEntity(
                    startedAt = atMs,
                    weekday = now.dayOfWeek.value,
                    hourOfDay = now.hour,
                    trackUri = uri,
                    title = track.title,
                    artist = track.artist,
                )
            )
        }
    }

    suspend fun recordPlayedMillis(uri: String, deltaMs: Long, day: Long = LocalDate.now().toEpochDay()) = withContext(Dispatchers.IO) {
        if (deltaMs !in 1..60_000) return@withContext
        database.withTransaction {
            val track = dao.getByUri(uri) ?: return@withTransaction
            dao.recordPlayedMillis(uri, deltaMs)
            listeningDayDao.recordTime(day, uri, deltaMs, track.title, track.artist)
        }
    }

    /** Persist the independent totals together; a partial write never invents history. */
    suspend fun recordListeningTime(slices: List<ListeningTimeSlice>) = withContext(Dispatchers.IO) {
        if (slices.isEmpty()) return@withContext
        database.withTransaction {
            for ((uri, rows) in slices.groupBy { it.trackUri }) {
                val track = dao.getByUri(uri) ?: continue
                val valid = rows.filter { it.hour in 0..23 && it.playedMs in 1..60_000L }
                if (valid.isEmpty()) continue
                dao.recordPlayedMillis(uri, valid.sumOf { it.playedMs })
                for ((day, dayRows) in valid.groupBy { it.day }) {
                    listeningDayDao.recordTime(day, uri, dayRows.sumOf { it.playedMs }, track.title, track.artist)
                    for (row in dayRows) listeningHourDao.recordTime(day, row.hour, row.playedMs)
                }
            }
        }
    }

    suspend fun saveListeningUpdate(update: ListeningUpdate, generation: Long) = withContext(Dispatchers.IO) {
        if (update.time.isEmpty() && update.start == null) return@withContext
        listeningLock.withLock {
            if (generation != listeningGeneration) return@withLock
            database.withTransaction {
                recordListeningTime(update.time)
                update.start?.let { recordPlayStart(it.trackUri, it.day, it.wallMs) }
            }
            dev.noloquideus.nothingplayer.widget.ListeningWrappedWidgetProvider.refresh(context)
        }
    }

    /** Keeps library/audio untouched; removes all recorded history in one transaction. */
    suspend fun clearListeningHistory() = withContext(Dispatchers.IO) {
        listeningLock.withLock {
            database.withTransaction {
                listeningDayDao.clear()
                listeningSessionDao.clear()
                listeningHourDao.clear()
                dao.clearListeningCounters()
            }
            listeningGeneration++
            dev.noloquideus.nothingplayer.widget.ListeningWrappedWidgetProvider.refresh(context, immediate = true)
        }
    }

    suspend fun createArtist(name: String): ArtistEntity? = withContext(Dispatchers.IO) {
        val clean = name.trim().ifBlank { return@withContext null }
        ensureArtist(clean)?.let { artistDao.findByNormalized(clean.lowercase()) }
    }

    suspend fun deleteArtist(id: Long) = withContext(Dispatchers.IO) {
        trackArtistDao.deleteForArtist(id)
        dao.clearPrimaryArtist(id)
        artistDao.deleteById(id)
    }

    suspend fun attachTrackToArtist(trackUri: String, artistId: Long) = withContext(Dispatchers.IO) {
        val track = dao.getByUri(trackUri) ?: return@withContext
        val artist = artistDao.findById(artistId) ?: return@withContext
        val existing = artistParts(track.artist).map { it.lowercase() }
        val display = if (existing.contains(artist.normalizedName)) track.artist
        else if (track.artist.equals("Unknown artist", ignoreCase = true)) artist.name
        else "${track.artist}, ${artist.name}"
        dao.updateArtist(trackUri, display, track.artistId ?: artistId)
        linkArtists(trackUri, display)
    }

    suspend fun searchMetadata(query: String): List<MetadataResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        lyricsRepository.search(query).map { candidate ->
            MetadataResult(
                title = candidate.title,
                artist = candidate.artist.ifBlank { "Unknown artist" },
                lyrics = runCatching { lyricsRepository.plain(candidate.title, candidate.artist) }.getOrNull().orEmpty(),
                artwork = artworkRepository.find(candidate.artist, candidate.title),
            )
        }
    }

    suspend fun saveMetadata(result: MetadataResult): Track = withContext(Dispatchers.IO) {
        val key = hashText("${result.artist.lowercase()}|${result.title.lowercase()}")
        val uri = "nothingplayer://metadata/$key"
        dao.getByUri(uri)?.let { return@withContext it.asExternalModel() }
        val matchedLrc = runCatching { lyricsRepository.synced(result.title, result.artist) }.getOrNull().orEmpty()
        val row = TrackEntity(
            uri = uri,
            title = result.title,
            artist = result.artist,
            durationMs = 0L,
            artwork = result.artwork,
            isAvailable = false,
            importedAt = System.currentTimeMillis(),
            lyrics = result.lyrics,
            lyricsLrc = matchedLrc,
            sourceUrl = "metadata:$key",
            sortOrder = System.currentTimeMillis(),
            artistId = ensureArtistIds(result.artist).firstOrNull(),
        )
        dao.upsert(row)
        linkArtists(row.uri, result.artist)
        persistLyrics(row.uri)
        row.asExternalModel()
    }

    override suspend fun attachAudio(metadataUri: String, audioUri: Uri): Track? = withContext(Dispatchers.IO) {
        val placeholder = dao.getByUri(metadataUri) ?: return@withContext null
        context.contentResolver.takePersistableUriPermission(audioUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val metadata = readMetadata(audioUri)
        val hash = hashUri(audioUri)
        hash?.let { existing ->
            dao.findByAudioHash(existing)?.takeUnless { it.uri == metadataUri }?.let {
                return@withContext it.asExternalModel()
            }
        }
        val row = TrackEntity(
            uri = audioUri.toString(),
            title = placeholder.title,
            artist = placeholder.artist,
            durationMs = metadata.durationMs,
            artwork = placeholder.artwork ?: metadata.artwork,
            isAvailable = true,
            importedAt = placeholder.importedAt,
            lyrics = placeholder.lyrics,
            lyricsLrc = placeholder.lyricsLrc,
            sortOrder = placeholder.sortOrder,
            artistId = placeholder.artistId ?: ensureArtistIds(placeholder.artist).firstOrNull(),
            audioHash = hash,
            glyphMode = placeholder.glyphMode,
            glyphIntensity = placeholder.glyphIntensity,
            glyphCustomPresetId = placeholder.glyphCustomPresetId,
            eqEnabled = placeholder.eqEnabled,
            eqParametric = placeholder.eqParametric,
            eqPreset = placeholder.eqPreset,
            eqGains = placeholder.eqGains,
            crossfadeEnabled = placeholder.crossfadeEnabled,
            crossfadeDurationMs = placeholder.crossfadeDurationMs,
        )
        val attachedTrack = database.withTransaction {
            val current = dao.getByUri(metadataUri) ?: return@withTransaction null
            if (row.uri != metadataUri && dao.getByUri(row.uri) != null) return@withTransaction null
            val albumMemberships = albumDao.albumsForTrack(metadataUri)
            // Preserve all metadata fields and commit the identity change atomically.
            val attached = current.copy(uri = row.uri, durationMs = row.durationMs, artwork = current.artwork ?: row.artwork,
                isAvailable = true, audioHash = row.audioHash, localFilePath = null, activeAudioVariantId = null)
            dao.upsert(attached)
            if (metadataUri != row.uri) {
                albumMemberships.forEach { albumDao.insertTrack(it.copy(trackUri = row.uri)) }
                dao.deleteByUri(metadataUri)
            }
            linkArtists(row.uri, current.artist)
            attached.asExternalModel()
        }
        attachedTrack?.let { persistLyrics(it.uri) }
        attachedTrack
    }

    override suspend fun importUris(uris: List<Uri>): ImportResult = withContext(Dispatchers.IO) {
        var imported = 0
        val errors = mutableListOf<String>()
        uris.distinct().forEachIndexed { index, uri ->
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val metadata = readMetadata(uri)
                val hash = hashUri(uri)
                val existingByUri = dao.getByUri(uri.toString())
                val existingByHash = hash?.let { dao.findByAudioHashIncludingDeleted(it) }
                val alreadyImported = (existingByUri != null && existingByUri.deletedAt == null) || (existingByHash != null && existingByHash.deletedAt == null)
                val artwork = metadata.artwork ?: if (alreadyImported) null else artworkRepository.find(metadata.artist, metadata.title)
                val foundLyrics = if (alreadyImported) "" to "" else lookupLyrics(metadata.artist, metadata.title, metadata.durationMs)
                var duplicate = false
                database.withTransaction {
                    val artistId = ensureArtistIds(metadata.artist).firstOrNull()
                    duplicate = hash != null && dao.findByAudioHash(hash)?.uri?.let { it != uri.toString() } == true
                    if (duplicate) {
                        errors += "Duplicate track: ${metadata.title}"
                    } else {
                        val existing = dao.getByUri(uri.toString()) ?: hash?.let { dao.findByAudioHashIncludingDeleted(it) }
                        if (existing == null) {
                            val extension = DocumentFile.fromSingleUri(context, uri)?.name?.substringAfterLast('.', "mp3") ?: "mp3"
                            val managedAudio = bundles.create(uri, extension, artwork, foundLyrics.first, foundLyrics.second)
                            dao.upsert(TrackEntity(
                                uri = uri.toString(), title = metadata.title, artist = metadata.artist,
                                durationMs = metadata.durationMs, artwork = artwork, lyrics = foundLyrics.first,
                                lyricsLrc = foundLyrics.second, isAvailable = true,
                                importedAt = System.currentTimeMillis() + index, sortOrder = System.currentTimeMillis() + index,
                                artistId = artistId, audioHash = hash, localFilePath = managedAudio,
                            ))
                            linkArtists(uri.toString(), metadata.artist)
                        } else {
                            if (existing.deletedAt != null) dao.restore(existing.uri)
                            dao.refreshImportedFile(existing.uri, metadata.durationMs)
                            hash?.let { dao.updateAudioHash(existing.uri, it) }
                            linkArtists(existing.uri, metadata.artist)
                        }
                    }
                }
                if (!duplicate) { imported++; persistLyrics(uri.toString()) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                errors += (error.message ?: uri.toString())
            }
        }
        ImportResult(imported, errors)
    }

    suspend fun refreshAvailability() = withContext(Dispatchers.IO) {
        dao.getAll().forEach { row ->
            val available = fileManager.isAvailable(row.uri, row.localFilePath)
            if (available != row.isAvailable) dao.setAvailable(row.uri, available)
        }
    }

    /** Reconciles DB references with managed files. User-selected originals are never scanned or deleted. */
    fun storageMovePending(): Boolean = relocation.journalPending()


    suspend fun reconcileStorage(): StorageHealth = withContext(Dispatchers.IO) {
        storageLock.withLock {
        if (relocation.journalPending()) return@withLock StorageHealth(emptyList(), emptyList())
        val rows = dao.getAll()
        val missing = rows.asSequence()
            .filter { it.isAvailable && !fileManager.isAvailable(it.uri, it.localFilePath) }
            .map { it.uri }
            .toList()
        missing.forEach { dao.setAvailable(it, false) }
        val referenced = (dao.referencedLocalFilePaths() + variantDao.referencedLocalFilePaths())
            .filterNot { it.startsWith("content:") || it.startsWith("file:") }
            .map { File(it).canonicalPath }
            .toHashSet()
        val root = File(context.filesDir, "music")
        val supportedAudio = setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav")
        val orphaned = if (root.isDirectory) root.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in supportedAudio && it.canonicalPath !in referenced }
            .map { it.canonicalPath }
            .toList() else emptyList()
        StorageHealth(missing, orphaned)
        }
    }

    suspend fun remove(uri: String) = withContext(Dispatchers.IO) {
        val row = dao.getByUri(uri) ?: return@withContext
        database.withTransaction { dao.softDelete(uri, System.currentTimeMillis()) }
    }

    suspend fun restore(uri: String): Boolean = withContext(Dispatchers.IO) {
        val row = dao.getByUri(uri) ?: return@withContext false
        if (row.deletedAt == null) return@withContext true
        if (!fileManager.isAvailable(row.uri, row.localFilePath)) return@withContext false
        dao.restore(uri)
        true
    }

    suspend fun recentlyRemoved(): List<Track> = withContext(Dispatchers.IO) {
        dao.getRecentlyRemoved().map(TrackEntity::asExternalModel)
    }

    suspend fun permanentlyDelete(uri: String): Boolean = withContext(Dispatchers.IO) {
        val row = dao.getByUri(uri) ?: return@withContext false
        if (row.deletedAt == null) return@withContext false
        val variants = variantDao.getForTrack(uri)
        val ownedPaths = buildList {
            row.localFilePath?.let(::add)
            add(row.uri)
            variants.forEach { variant -> variant.localFilePath?.let(::add) }
        }.distinct()
        database.withTransaction {
            dao.deleteByUri(uri)
            database.audioDnaDao().delete(uri)
        }
        val referenced = referencedLocations()
        ownedPaths.forEach { path ->
            if (isReferenced(path, referenced)) return@forEach
            if (bundles.isManaged(path)) bundles.delete(path)
            protection.deleteManagedLocation(path)
        }
        if (uri.startsWith("content:") && !isReferenced(uri, referenced)) {
            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        true
    }


    suspend fun deleteOrphanedManagedFiles(): Int = withContext(Dispatchers.IO) {
        val health = reconcileStorage()
        health.orphanedManagedFiles.count { path ->
            val file = File(path)
            file.isFile && file.delete()
        }
    }


    suspend fun repairMissingLyrics(): Int = withContext(Dispatchers.IO) {
        var repaired = 0
        dao.getAll().filter { it.lyrics.isBlank() && it.lyricsLrc.isBlank() }.forEach { row ->
            val found = lookupLyrics(row.artist, row.title, row.durationMs)
            if (found.first.isNotBlank() || found.second.isNotBlank()) {
                fillMissingLyrics(row.uri, dev.noloquideus.nothingplayer.lyrics.LyricsMatch(row.title, row.artist, dev.noloquideus.nothingplayer.lyrics.LyricsSource.LRCLIB, found.first, found.second))
                repaired++
            }
        }
        repaired
    }


    suspend fun repairMissingArtwork(): Int = withContext(Dispatchers.IO) {
        var repaired = 0
        dao.getAll().filter { it.artwork == null }.forEach { row ->
            val artwork = artworkRepository.find(row.artist, row.title) ?: return@forEach
            dao.updateMetadata(row.uri, row.title, row.artist, row.lyrics, artwork)
            repaired++
        }
        repaired
    }


    /** Doctor actions are scoped to the reviewed snapshot; ordinary scanning never modifies media. */
    internal suspend fun doctorStorageSnapshot(): StorageHealth = withContext(Dispatchers.IO) {
        storageLock.withLock {
            check(!relocation.journalPending()) { "Storage move is in progress" }
            StorageHealth(emptyList(), doctorOrphanPaths())
        }
    }

    private suspend fun doctorOrphanPaths(): List<String> {
        val root = File(context.filesDir, "music").canonicalFile
        val referenced = doctorReferencedPaths()
        val types = setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav")
        // Ignore recently-created files which may be an import or download in progress.
        val cutoff = System.currentTimeMillis() - 10 * 60 * 1000L
        return if (!root.isDirectory) emptyList() else root.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in types && it.lastModified() in 1..cutoff }
            .mapNotNull { runCatching { it.canonicalPath }.getOrNull() }
            .filter { it.startsWith(root.path + File.separator) && it !in referenced }
            .distinct().toList()
    }

    private suspend fun doctorReferencedPaths(): Set<String> = referencedLocations().mapNotNull { location ->
            runCatching {
                when {
                    location.startsWith("content:") || location.startsWith("nothingplayer:") -> null
                    location.startsWith("file:") -> Uri.parse(location).path?.let { File(it).canonicalPath }
                    location.startsWith("/") -> File(location).canonicalPath
                    else -> null
                }
            }.getOrNull()
        }.toHashSet()

    internal suspend fun doctorDeleteReviewedOrphans(paths: List<String>): DoctorRepairResult = withContext(Dispatchers.IO) {
        storageLock.withLock {
            check(!relocation.journalPending()) { "Storage move is in progress" }
            val eligible = doctorOrphanPaths().toSet()
            repairDoctorItems(paths.distinct()) { path ->
                // Never delete files that appeared after the review or that became referenced.
                if (path !in eligible) false else database.withTransaction {
                    val candidate = File(path)
                    val cutoff = System.currentTimeMillis() - 10 * 60 * 1000L
                    if (!candidate.isFile || candidate.canonicalPath != path || candidate.lastModified() !in 1..cutoff || path in doctorReferencedPaths()) false
                    else candidate.delete()
                }
            }
        }
    }

    internal suspend fun doctorRepairArtwork(expected: List<Track>): DoctorRepairResult = withContext(Dispatchers.IO) {
        repairDoctorItems(expected) { snapshot ->
            if (LibraryDoctorPolicy.unknownTitle(snapshot.title) || LibraryDoctorPolicy.unknownArtist(snapshot.artist)) return@repairDoctorItems false
            val old = dao.getByUri(snapshot.uri) ?: return@repairDoctorItems false
            if (old.deletedAt != null || old.title != snapshot.title || old.artist != snapshot.artist ||
                !old.artwork.contentEquals(snapshot.artwork) || LibraryDoctorScanner.isArtworkValid(old.artwork)) return@repairDoctorItems false
            val found = artworkRepository.find(snapshot.artist, snapshot.title) ?: return@repairDoctorItems false
            if (!LibraryDoctorScanner.isArtworkValid(found)) return@repairDoctorItems false
            database.withTransaction {
                val latest = dao.getByUri(snapshot.uri) ?: return@withTransaction false
                if (latest.deletedAt != null || latest.title != snapshot.title || latest.artist != snapshot.artist ||
                    !latest.artwork.contentEquals(snapshot.artwork)) return@withTransaction false
                dao.updateMetadata(latest.uri, latest.title, latest.artist, latest.lyrics, found)
                true
            }
        }
    }

    internal suspend fun doctorRepairLyrics(expected: List<Track>): DoctorRepairResult = withContext(Dispatchers.IO) {
        repairDoctorItems(expected) { snapshot ->
            if (LibraryDoctorPolicy.unknownTitle(snapshot.title) || LibraryDoctorPolicy.unknownArtist(snapshot.artist)) return@repairDoctorItems false
            val old = dao.getByUri(snapshot.uri) ?: return@repairDoctorItems false
            if (old.deletedAt != null || old.title != snapshot.title || old.artist != snapshot.artist ||
                old.lyrics.isNotBlank() || old.lyricsLrc.isNotBlank()) return@repairDoctorItems false
            val found = lookupLyrics(snapshot.artist, snapshot.title, snapshot.durationMs)
            if (found.first.isBlank() && found.second.isBlank()) return@repairDoctorItems false
            database.withTransaction {
                val latest = dao.getByUri(snapshot.uri) ?: return@withTransaction false
                if (latest.deletedAt != null || latest.title != snapshot.title || latest.artist != snapshot.artist ||
                    latest.lyrics.isNotBlank() || latest.lyricsLrc.isNotBlank()) return@withTransaction false
                dao.updateFoundLyrics(latest.uri, found.first, found.second, "AUTO", System.currentTimeMillis())
                true
            }
        }
    }

    internal suspend fun doctorRepairTags(fixes: List<LibraryDoctorPolicy.TagFix>): DoctorRepairResult = withContext(Dispatchers.IO) {
        repairDoctorItems(fixes) { fix ->
            database.withTransaction {
                val old = dao.getByUri(fix.track.uri) ?: return@withTransaction false
                if (old.deletedAt != null || old.title != fix.track.title || old.artist != fix.track.artist ||
                    old.localFilePath != fix.track.localFilePath || old.activeAudioVariantId != fix.track.activeAudioVariantId || old.audioHash != fix.track.audioHash) return@withTransaction false
                // Only change library labels; don't touch original audio, artwork or lyric metadata.
                dao.updateMetadata(old.uri, fix.title, fix.artist, old.lyrics, old.artwork)
                if (fix.artist != old.artist) {
                    dao.updateArtist(old.uri, fix.artist, ensureArtistIds(fix.artist).firstOrNull())
                    linkArtists(old.uri, fix.artist)
                }
                true
            }
        }
    }

    internal suspend fun doctorRemoveDuplicates(groups: List<LibraryDoctorPolicy.DuplicateGroup>): DoctorRepairResult = withContext(Dispatchers.IO) {
        storageLock.withLock {
            check(!relocation.journalPending()) { "Storage move is in progress" }
            val count = groups.sumOf { it.extras.size }
            var changed = 0
            var failed = 0
            val scanner = LibraryDoctorScanner(context)
            for (group in groups) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                try {
                    val expected = listOf(group.keep) + group.extras
                    val rows = expected.mapNotNull { track -> dao.getByUri(track.uri)?.takeIf { it.deletedAt == null } }
                    if (rows.none { it.uri == group.keep.uri }) continue
                    val verified = scanner.scan(rows.map(TrackEntity::asExternalModel)).filter {
                        it.status == LibraryDoctorPolicy.AudioStatus.READABLE && it.hash == group.hash
                    }.associateBy { it.track.uri }
                    if (group.keep.uri !in verified) continue
                    changed += database.withTransaction {
                        val keep = dao.getByUri(group.keep.uri) ?: return@withTransaction 0
                        val scanKeep = verified.getValue(keep.uri).track
                        if (keep.deletedAt != null || keep.localFilePath != scanKeep.localFilePath ||
                            keep.activeAudioVariantId != scanKeep.activeAudioVariantId) return@withTransaction 0
                        var moved = 0
                        for (extra in group.extras) {
                            val scan = verified[extra.uri]?.track ?: continue
                            val row = dao.getByUri(extra.uri) ?: continue
                            if (row.deletedAt != null || row.localFilePath != scan.localFilePath || row.activeAudioVariantId != scan.activeAudioVariantId ||
                                row.title != extra.title || row.artist != extra.artist) continue
                            // Preserve album membership (including per-album sound settings) and alternate versions.
                            if (albumDao.albumsForTrack(row.uri).isNotEmpty() || variantDao.getForTrack(row.uri).size > 1) continue
                            // Reversible library operation: never erase data or the physical audio file.
                            dao.softDelete(row.uri, System.currentTimeMillis())
                            moved++
                        }
                        moved
                    }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { failed += group.extras.size }
            }
            DoctorRepairResult(count, changed, (count - changed - failed).coerceAtLeast(0), failed)
        }
    }

    private suspend fun <T> repairDoctorItems(items: List<T>, action: suspend (T) -> Boolean): DoctorRepairResult {
        var changed = 0
        var failed = 0
        for (item in items) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            try { if (action(item)) changed++ }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { failed++ }
        }
        return DoctorRepairResult(items.size, changed, items.size - changed - failed, failed)
    }

    private suspend fun referencedLocations(): Set<String> =
        (dao.referencedLocalFilePaths() + variantDao.referencedLocalFilePaths() + dao.allTrackUris()).toHashSet()


    private fun isReferenced(path: String, referenced: Set<String>): Boolean {
        if (path in referenced) return true
        val canonical = runCatching { File(path).canonicalPath }.getOrNull() ?: return false
        return referenced.any { candidate ->
            candidate == canonical || runCatching { File(candidate).canonicalPath }.getOrNull() == canonical
        }
    }

    suspend fun activateAudioVariant(trackUri: String, variantId: Long): Track? = withContext(Dispatchers.IO) {
        val variant = variantDao.getById(trackUri, variantId) ?: return@withContext null
        val available = fileManager.isAvailable(trackUri, variant.localFilePath)
        if (!available) return@withContext null
        database.withTransaction {
            dao.setActiveAudioVariant(trackUri, variant.id, variant.sourceType, variant.sourceUrl,
                variant.localFilePath, variant.durationMs, variant.audioHash, true)
            database.audioDnaDao().delete(trackUri)
        }
        dao.getByUri(trackUri)?.asExternalModel()
    }

    suspend fun activateDownloadedSource(trackUri: String, sourceUrl: String): Boolean = withContext(Dispatchers.IO) {
        val current = dao.getByUri(trackUri) ?: return@withContext false
        if (current.sourceUrl == sourceUrl && current.isAvailable && fileManager.isAvailable(current.uri, current.localFilePath)) return@withContext true
        val variant = variantDao.getBySource(trackUri, sourceUrl) ?: return@withContext false
        activateAudioVariant(trackUri, variant.id) != null
    }

    suspend fun addLocalAudioVariant(trackUri: String, audioUri: Uri): Track? = withContext(Dispatchers.IO) {
        if (dao.getByUri(trackUri) == null) return@withContext null
        val extension = DocumentFile.fromSingleUri(context, audioUri)?.name?.substringAfterLast('.', "")?.lowercase()
            ?.takeIf { it in setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav") } ?: "mp3"
        val target = File(context.cacheDir, "variant-${UUID.randomUUID()}.$extension")
        try {
            context.contentResolver.openInputStream(audioUri)?.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        written += count
                        if (written > 512L * 1024 * 1024) error("Audio file is too large")
                        output.write(buffer, 0, count)
                    }
                }
            } ?: error("Could not read the selected audio file")
            val hash = hashFile(target) ?: error("Could not read the copied audio file")
            addDownloadedAudioVariant(trackUri, "local:$hash", "Local file", target, TrackSource.DEVICE, hash)
            dao.getByUri(trackUri)?.asExternalModel()
        } finally {
            target.delete()
        }
    }

    suspend fun addDownloadedAudioVariant(trackUri: String, sourceUrl: String, label: String, file: File, sourceType: TrackSource = TrackSource.ONLINE, precomputedHash: String? = null): Boolean = withContext(Dispatchers.IO) {
        val metadata = readMetadata(Uri.fromFile(file))
        val hash = precomputedHash ?: requireNotNull(hashFile(file)) { "Cannot hash audio" }
        require(metadata.durationMs > 0) { "Invalid audio" }
        val owner = dao.getByUri(trackUri) ?: error("Song was removed during download")
        val shared = protection.saveAudio(file, owner.title, owner.artist).toString()
        val added = database.withTransaction {
            val current = dao.getByUri(trackUri) ?: error("Song was removed during download")
            if (variantDao.getForTrack(trackUri).isEmpty() && current.isAvailable) {
                variantDao.insert(TrackAudioVariant(
                    trackUri = trackUri,
                    label = current.sourceUrl?.toHttpUrlOrNull()?.host ?: if (current.sourceType == TrackSource.DEVICE.name) "Device file" else "Original file",
                    sourceType = current.sourceType,
                    sourceUrl = current.sourceUrl,
                    localFilePath = current.localFilePath,
                    durationMs = current.durationMs,
                    audioHash = current.audioHash,
                    addedAt = current.importedAt,
                ))
            }
            val existing = variantDao.getBySource(trackUri, sourceUrl)
            if (existing != null && fileManager.isAvailable(trackUri, existing.localFilePath)) {
                dao.setActiveAudioVariant(trackUri, existing.id, existing.sourceType, existing.sourceUrl,
                    existing.localFilePath, existing.durationMs, existing.audioHash, true)
                database.audioDnaDao().delete(trackUri)
                return@withTransaction false
            }
            val id = if (existing != null) {
                variantDao.updateFile(existing.id, shared, metadata.durationMs, hash, System.currentTimeMillis())
                existing.id
            } else variantDao.insert(TrackAudioVariant(
                trackUri = trackUri,
                label = label,
                sourceType = sourceType.name,
                sourceUrl = sourceUrl,
                localFilePath = shared,
                durationMs = metadata.durationMs,
                audioHash = hash,
                addedAt = System.currentTimeMillis(),
            ))
            dao.setActiveAudioVariant(trackUri, id, sourceType.name, sourceUrl,
                shared, metadata.durationMs, hash, true)
            database.audioDnaDao().delete(trackUri)
            true
        }
        if (added) persistLyrics(trackUri)
        added
    }

    suspend fun updateMetadata(
        uri: String,
        title: String,
        artist: String,
        lyrics: String,
        lyricsLrc: String,
        artwork: ByteArray?,
    ) = withContext(Dispatchers.IO) {
        val lrc = lyricsLrc.trim()
        val plain = lyrics.trim()
        dao.updateMetadata(uri, title, artist, plain, artwork)
        dao.updateFoundLyrics(uri, plain, lrc, "MANUAL", System.currentTimeMillis())
        dao.updateArtist(uri, artist, ensureArtistIds(artist).firstOrNull())
        linkArtists(uri, artist)
        persistLyrics(uri)
    }

    suspend fun updateLyrics(uri: String, lyrics: String) = withContext(Dispatchers.IO) {
        dao.updateLyrics(uri, lyrics)
        persistLyrics(uri)
    }

    suspend fun updateFoundLyrics(uri: String, kind: LyricsKind, match: LyricsMatch) = withContext(Dispatchers.IO) {
        val existing = dao.getByUri(uri) ?: return@withContext
        dao.updateFoundLyrics(uri,
            if (kind == LyricsKind.PLAIN) match.plain.ifBlank { existing.lyrics } else existing.lyrics,
            if (kind == LyricsKind.SYNCED) match.lrc.ifBlank { existing.lyricsLrc } else existing.lyricsLrc,
            match.source.name, System.currentTimeMillis())
        persistLyrics(uri)
    }

    suspend fun updateFoundLyrics(uri: String, match: LyricsMatch) = withContext(Dispatchers.IO) {
        val existing = dao.getByUri(uri) ?: return@withContext
        dao.updateFoundLyrics(uri, match.plain.ifBlank { existing.lyrics }, match.lrc.ifBlank { existing.lyricsLrc },
            match.source.name, System.currentTimeMillis())
        persistLyrics(uri)
    }

    suspend fun fillMissingLyrics(uri: String, match: LyricsMatch) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val existing = dao.getByUri(uri) ?: return@withTransaction
            dao.updateFoundLyrics(uri, existing.lyrics.ifBlank { match.plain }, existing.lyricsLrc.ifBlank { match.lrc },
                existing.lyricsSource ?: match.source.name, System.currentTimeMillis())
        }
        persistLyrics(uri)
    }

    suspend fun updateGeneratedLyrics(uri: String, result: dev.noloquideus.nothingplayer.lyrics.TranscriptionResult, source: String) = withContext(Dispatchers.IO) {
        dao.updateGeneratedLyrics(uri, result.text, result.toLrc(), source, System.currentTimeMillis())
        persistLyrics(uri)
    }

    private suspend fun persistLyrics(uri: String) {
        if (dev.noloquideus.nothingplayer.widget.LyricsLiveWidgetProvider.hasWidgets(context)) {
            dev.noloquideus.nothingplayer.widget.LyricsLiveWidgetProvider.refresh(context, force = true)
        }
        dao.getByUri(uri)?.let { row ->
            if (bundles.isManaged(row.localFilePath)) bundles.sync(row.localFilePath, row.artwork, row.lyrics, row.lyricsLrc)
            else protection.saveLyrics(row)
        }
    }

    suspend fun updateArtist(uri: String, artist: String) = withContext(Dispatchers.IO) {
        val clean = artist.trim().ifBlank { "Unknown artist" }
        dao.updateArtist(uri, clean, ensureArtistIds(clean).firstOrNull())
        linkArtists(uri, clean)
    }

    suspend fun updateGlyphOverride(uri: String, mode: String?, intensity: Float?, enabled: Boolean?) = withContext(Dispatchers.IO) {
        dao.updateGlyphOverride(uri, mode, intensity, enabled)
    }

    suspend fun updatePersonalSettings(uri: String, settings: TrackPersonalSettings) = withContext(Dispatchers.IO) {
        val eq = settings.equalizer
        dao.updatePersonalSettings(
            uri = uri,
            glyphMode = settings.glyphMode,
            glyphCustomPresetId = settings.glyphCustomPresetId,
            glyphIntensity = settings.glyphIntensity?.coerceIn(0f, 1f),
            eqEnabled = eq?.enabled,
            eqParametric = eq?.parametric,
            eqPreset = eq?.preset?.name,
            eqGains = eq?.let(dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsCodec::encode),
            crossfadeEnabled = settings.crossfadeEnabled,
            crossfadeDurationMs = settings.crossfadeDurationMs?.coerceIn(1_000L, 12_000L),
            progressSegmentStyle = settings.progressSegmentStyle,
            progressBarStyle = settings.progressBarStyle,
        )
    }

    suspend fun move(uri: String, direction: Int) = withContext(Dispatchers.IO) {
        val rows = dao.getAll()
        val index = rows.indexOfFirst { it.uri == uri }
        val target = index + direction
        if (index !in rows.indices || target !in rows.indices) return@withContext
        dao.swapSortOrder(rows[index].uri, rows[index].sortOrder, rows[target].uri, rows[target].sortOrder)
    }

    suspend fun findBySourceUrl(sourceUrl: String): Track? = withContext(Dispatchers.IO) {
        dao.getBySourceUrl(sourceUrl)?.asExternalModel()
    }

    suspend fun normalizeArtwork(raw: ByteArray?): ByteArray? = withContext(Dispatchers.Default) { artworkRepository.normalize(raw) }

    suspend fun isTrackAudioAvailable(track: Track): Boolean = withContext(Dispatchers.IO) {
        fileManager.isAvailable(track.uri, track.localFilePath)
    }


    /** Connect receives only a validated local bundle; no web lookup, no overwrite or restore of deleted tracks. */
    suspend fun importConnect(download: dev.noloquideus.nothingplayer.connect.ConnectDownload): Boolean = withContext(Dispatchers.IO) {
        storageLock.withLock {
            val file = download.file
            val incoming = download.metadata
            require(file.extension.lowercase() in setOf("mp3","m4a","aac","wav","flac","ogg","opus")) { "Unsupported Connect audio format" }
            val hash = requireNotNull(hashFile(file))
            require(hash == download.sha256) { "Invalid Connect checksum" }
            if (dao.findByAudioHashIncludingDeleted(hash) != null) return@withLock false
            val metadata = readMetadata(Uri.fromFile(file))
            require(metadata.durationMs > 0) { "Invalid audio" }
            val art = incoming.artworkBase64?.let { raw ->
                runCatching { java.util.Base64.getDecoder().decode(raw) }.getOrNull()?.let { artworkRepository.normalize(it) }
            } ?: metadata.artwork
            val title = incoming.track.title.trim().ifBlank { metadata.title }
            val artist = incoming.track.artist.trim().ifBlank { metadata.artist }
            val plain = incoming.lyrics.ifBlank { metadata.embeddedLyrics }
            val lrc = incoming.lrc.ifBlank { metadata.embeddedLyricsLrc }
            val managed = bundles.create(Uri.fromFile(file),file.extension,art,plain,lrc)
            var committed = false
            try {
                committed = database.withTransaction {
                    if (dao.findByAudioHashIncludingDeleted(hash) != null) return@withTransaction false
                    val now=System.currentTimeMillis()
                    val row=TrackEntity(uri=managed,title=title,artist=artist,durationMs=metadata.durationMs,artwork=art,
                        isAvailable=true,importedAt=now,lyrics=plain,lyricsLrc=lrc,lyricsSource="CONNECT",lyricsUpdatedAt=now,
                        localFilePath=managed,audioHash=hash,sortOrder=now,artistId=ensureArtistIds(artist).firstOrNull())
                    dao.upsert(row); linkArtists(managed,artist)
                    incoming.dnaJson?.let { raw ->
                        runCatching {
                            val dna=kotlinx.serialization.json.Json { ignoreUnknownKeys=true }.decodeFromString(dev.noloquideus.nothingplayer.dna.AudioDnaFeatures.serializer(),raw)
                            if(dna.sourceHash==hash && dna.analysisVersion==AUDIO_DNA_ALGORITHM_VERSION &&
                                dna.bpm in 0..400 && listOf(dna.energy,dna.bass,dna.brightness,dna.warmth,dna.dynamic,dna.rhythmic,dna.atmospheric).all { it in 0..100 })
                                database.audioDnaDao().upsert(dna.copy(trackUri=managed,sourceHash=dev.noloquideus.nothingplayer.dna.AudioDnaRepository.sourceHash(row.asExternalModel())).toEntity())
                        }
                    }
                    true
                }
                committed
            } finally { if (!committed) bundles.delete(managed) }
        }
    }

    override suspend fun importDownloaded(
        file: File,
        sourceUrl: String,
        title: String,
        artist: String,
        artwork: ByteArray?,
        downloadLyrics: Boolean,
    ): Track = withContext(Dispatchers.IO) {
        val existing = dao.getBySourceUrlIncludingDeleted(sourceUrl)
        if (existing != null && existing.deletedAt == null && fileManager.isAvailable(existing.uri, existing.localFilePath)) {
            return@withContext existing.asExternalModel()
        }
        if (existing?.deletedAt != null && fileManager.isAvailable(existing.uri, existing.localFilePath)) {
            dao.restore(existing.uri)
            return@withContext existing.copy(deletedAt = null).asExternalModel()
        }
        val metadata = readMetadata(Uri.fromFile(file))
        require(metadata.durationMs > 0) { "Invalid audio" }
        val audioHash = requireNotNull(hashFile(file)) { "Cannot hash audio" }
        val duplicate = dao.findByAudioHashIncludingDeleted(audioHash)
        if (duplicate != null && duplicate.deletedAt == null && fileManager.isAvailable(duplicate.uri, duplicate.localFilePath)) {
            return@withContext duplicate.asExternalModel()
        }
        if (duplicate?.deletedAt != null && fileManager.isAvailable(duplicate.uri, duplicate.localFilePath)) {
            dao.restore(duplicate.uri)
            return@withContext duplicate.copy(deletedAt = null).asExternalModel()
        }
        val cleanTitle = title.trim().ifBlank { metadata.title }
        val cleanArtist = artist.trim().ifBlank { metadata.artist }
        // YouTube already provides a thumbnail in the embedded downloader. If
        // it is absent, use embedded artwork and then the public artwork
        // providers before creating the on-device bundle.
        val resolvedArtwork = artwork ?: metadata.artwork ?: artworkRepository.find(cleanArtist, cleanTitle)
        val current = existing ?: dao.findByAudioHash(audioHash)
        // Search both formats in one pass. Providers receive the downloaded
        // duration and rank/reject mismatched versions where the source exposes
        // a duration (plain-text sources without duration still remain usable).
        val embeddedLyrics = metadata.embeddedLyrics to metadata.embeddedLyricsLrc
        val onlineLyrics = if (downloadLyrics &&
            (current?.lyrics.isNullOrBlank() && embeddedLyrics.first.isBlank() ||
                current?.lyricsLrc.isNullOrBlank() && embeddedLyrics.second.isBlank())
        ) lookupLyrics(cleanArtist, cleanTitle, metadata.durationMs) else "" to ""
        val foundLyrics = embeddedLyrics.first.ifBlank { onlineLyrics.first } to
            embeddedLyrics.second.ifBlank { onlineLyrics.second }
        // Preserve the source container: Opus/WebM, AAC/M4A, FLAC, WAV and MP3
        // must not be flattened into a lossy MP3 copy.
        val extension = file.extension.lowercase().ifBlank { "audio" }
        val managedAudio = bundles.create(Uri.fromFile(file), extension, resolvedArtwork, foundLyrics.first, foundLyrics.second)
        val row = database.withTransaction {
            val latest = dao.getBySourceUrlIncludingDeleted(sourceUrl) ?: dao.findByAudioHashIncludingDeleted(audioHash)
            if (latest != null) {
                if (latest.deletedAt != null) dao.restore(latest.uri)
                if (fileManager.isAvailable(latest.uri, latest.localFilePath)) {
                    bundles.delete(managedAudio)
                    return@withTransaction latest.copy(deletedAt = null)
                }
                val repaired = latest.copy(
                    localFilePath = managedAudio,
                    durationMs = metadata.durationMs,
                    audioHash = audioHash,
                    isAvailable = true,
                    artwork = latest.artwork ?: resolvedArtwork,
                    lyrics = latest.lyrics.ifBlank { foundLyrics.first },
                    lyricsLrc = latest.lyricsLrc.ifBlank { foundLyrics.second },
                    lyricsSource = latest.lyricsSource ?: "AUTO",
                    lyricsUpdatedAt = if (latest.lyricsUpdatedAt != null || (foundLyrics.first.isBlank() && foundLyrics.second.isBlank())) latest.lyricsUpdatedAt else System.currentTimeMillis(),
                )
                dao.upsert(repaired)
                latest.activeAudioVariantId?.let { variantDao.updateFile(it, managedAudio, metadata.durationMs, audioHash, System.currentTimeMillis()) }
                repaired
            } else {
                val now = System.currentTimeMillis()
                val created = TrackEntity(
                    uri = managedAudio, title = cleanTitle, artist = cleanArtist, durationMs = metadata.durationMs,
                    artwork = resolvedArtwork, lyrics = foundLyrics.first, lyricsLrc = foundLyrics.second,
                    isAvailable = true, importedAt = now, sortOrder = now,
                    sourceType = if (sourceUrl.startsWith("https://www.youtube.com/") || sourceUrl.startsWith("https://youtube.com/")) TrackSource.YOUTUBE.name else TrackSource.ONLINE.name,
                    sourceUrl = sourceUrl, localFilePath = managedAudio,
                    artistId = ensureArtistIds(cleanArtist).firstOrNull(), audioHash = audioHash,
                )
                dao.upsert(created)
                linkArtists(created.uri, created.artist)
                created
            }
        }
        persistLyrics(row.uri)
        row.asExternalModel()
    }

    fun musicBackupWarning(): String? = protection.lastError()

    fun storageLocations(): StorageLocations = StorageLocations(context)

    suspend fun previewStorageMove(kind: StorageMoveKind, uri: Uri): StorageMovePreview = storageLock.withLock { relocation.preview(kind, uri) }

    suspend fun moveStorage(kind: StorageMoveKind, uri: Uri): String = storageLock.withLock { relocation.move(kind, uri) }

    suspend fun moveLibrary(uri: Uri): String = storageLock.withLock { relocation.move(StorageMoveKind.LIBRARY, uri) }

    suspend fun moveSavedFiles(uri: Uri): String = storageLock.withLock { relocation.move(StorageMoveKind.SAVED, uri) }

    suspend fun setBackupFolder(uri: Uri): String = storageLock.withLock { relocation.move(StorageMoveKind.BACKUP, uri) }

    suspend fun recoverStorageMove() = storageLock.withLock { relocation.recover() }


    /** Export an independent snapshot. Existing files are not changed. */
    suspend fun exportLibrary(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        protection.chooseFolder(uri)
        val root = protection.root(uri)
        val directory = requireNotNull(root.createDirectory("Nothing Player backup ${System.currentTimeMillis()}")) { "Cannot create backup folder" }
        val errors = mutableListOf<String>()
        val exported = JSONObject()
        val metadataOnly = JSONArray()
        var count = 0
        for (row in dao.getAll()) {
            val sources = buildList {
                fun addLocation(trackUri: String, location: String?) {
                    if (!fileManager.isAvailable(trackUri, location)) return
                    val audio = audioLocationUri(trackUri, location)
                    val name = if (audio.scheme == "file") audio.lastPathSegment
                        else runCatching { context.contentResolver.query(audio, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null } }.getOrNull()
                    add(audio to (name?.substringAfterLast('.', "mp3") ?: "mp3"))
                }
                addLocation(row.uri, row.localFilePath)
                variantDao.getForTrack(row.uri).forEach { addLocation(row.uri, it.localFilePath) }
            }.distinctBy { it.first }
            for ((audio, ext) in sources) {
                try {
                    val hash = protection.exportTrack(directory, audio, ext, row)
                    if (!exported.has(row.uri)) exported.put(row.uri, hash)
                    count++
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { errors += "Export failed: ${row.title}" }
            }
            if (!exported.has(row.uri)) {
                val key = "meta:" + hashText(row.uri)
                exported.put(row.uri, key)
                metadataOnly.put(JSONObject().put("key", key).put("title", row.title).put("artist", row.artist)
                    .put("lyrics", row.lyrics).put("lrc", row.lyricsLrc).put("favorite", row.favorite))
                if (row.isAvailable && sources.isEmpty()) errors += "Audio unavailable: ${row.title}"
            }
        }
        val albums = JSONArray()
        for (album in albumDao.getAlbums()) {
            val tracks = JSONArray()
            albumDao.tracksInAlbum(album.id).forEach { membership ->
                exported.optString(membership.trackUri).takeIf { it.isNotBlank() }?.let { tracks.put(it) }
            }
            albums.put(JSONObject().put("title", album.title).put("tracks", tracks))
        }
        protection.writeNew(directory, "library.json", JSONObject().put("schema", 2).put("albums", albums).put("metadataOnly", metadataOnly).toString())
        writeBackupMetadata(directory)
        writeBackupManifest(directory, "full")
        ImportResult(count, errors)
    }

    /** Quick backup: Room metadata and application state, without copying audio bytes. */
    suspend fun exportQuickLibrary(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        protection.chooseFolder(uri)
        val directory = requireNotNull(protection.root(uri).createDirectory("Nothing Player quick backup ${System.currentTimeMillis()}")) { "Cannot create backup folder" }
        val rows = dao.getAll()
        val metadata = JSONArray()
        rows.forEach { row ->
            metadata.put(JSONObject()
                .put("uri", row.uri).put("title", row.title).put("artist", row.artist)
                .put("durationMs", row.durationMs).put("audioHash", row.audioHash.orEmpty())
                .put("favorite", row.favorite).put("playCount", row.playCount)
                .put("totalPlayedMs", row.totalPlayedMs).put("lyrics", row.lyrics)
                .put("lyricsLrc", row.lyricsLrc).put("eqPreset", row.eqPreset.orEmpty())
                .put("eqGains", row.eqGains.orEmpty()).put("glyphMode", row.glyphMode.orEmpty()))
        }
        protection.writeNew(directory, "quick-library.json", JSONObject().put("schema", 1).put("tracks", metadata).toString())
        writeBackupMetadata(directory)
        writeBackupManifest(directory, "quick")
        ImportResult(0, emptyList())
    }

    suspend fun verifyBackupFolder(uri: Uri): BackupVerification = withContext(Dispatchers.IO) {
        protection.grantRead(uri)
        val root = runCatching { protection.root(uri) }.getOrNull()
            ?: return@withContext BackupVerification(false, false, "Backup folder is unavailable")
        val manifest = root.findFile("backup-manifest.json")
            ?: return@withContext BackupVerification(true, false, "Legacy backup: integrity manifest is not available")
        val text = protection.readLocalText(manifest.uri)
            ?: return@withContext BackupVerification(false, true, "Cannot read backup manifest")
        val json = runCatching { JSONObject(text) }.getOrNull()
            ?: return@withContext BackupVerification(false, true, "Backup manifest is malformed")
        val files = json.optJSONArray("files") ?: return@withContext BackupVerification(false, true, "Backup manifest has no file list")
        val errors = mutableListOf<String>()
        for (index in 0 until files.length()) {
            val item = files.optJSONObject(index) ?: continue
            val name = item.optString("name")
            val expected = item.optString("sha256")
            val file = root.findFile(name)
            if (file == null) errors += "Missing $name"
            else if (expected.isNotBlank() && runCatching { protection.hash(file.uri) }.getOrNull() != expected) errors += "Checksum mismatch: $name"
        }
        BackupVerification(errors.isEmpty(), true, errors.firstOrNull() ?: "Integrity verified")
    }

    private suspend fun writeBackupMetadata(directory: DocumentFile) {
        val dna = JSONArray()
        database.audioDnaDao().observeAll().first().forEach { profile ->
            dna.put(JSONObject().put("trackUri", profile.trackUri).put("sourceHash", profile.sourceHash)
                .put("analyzedAt", profile.analyzedAt).put("bpm", profile.bpm).put("key", profile.musicalKey)
                .put("energy", profile.energy).put("bass", profile.bass).put("brightness", profile.brightness)
                .put("atmosphere", profile.atmospheric).put("dynamics", profile.dynamic).put("rhythm", profile.rhythmic)
                .put("analysisVersion", profile.analysisVersion))
        }
        protection.writeNew(directory, "audio-dna.json", JSONObject().put("schema", 1).put("profiles", dna).toString())
        val days = JSONArray()
        listeningDayDao.observeAll().first().forEach { day ->
            days.put(JSONObject().put("day", day.day).put("trackUri", day.trackUri).put("title", day.title)
                .put("artist", day.artist).put("playedMs", day.playedMs).put("playCount", day.playCount))
        }
        val sessions = JSONArray()
        listeningSessionDao.observeAll().first().forEach { session ->
            sessions.put(JSONObject().put("startedAt", session.startedAt).put("weekday", session.weekday)
                .put("hourOfDay", session.hourOfDay).put("trackUri", session.trackUri)
                .put("title", session.title).put("artist", session.artist))
        }
        val hours = JSONArray()
        listeningHours.first().forEach { hour ->
            hours.put(JSONObject().put("day", hour.day).put("hour", hour.hour).put("playedMs", hour.playedMs))
        }
        protection.writeNew(directory, "listening-history.json", JSONObject().put("schema", 1).put("days", days).put("sessions", sessions).put("hours", hours).toString())
    }

    private fun writeBackupManifest(directory: DocumentFile, mode: String) {
        val files = JSONArray()
        directory.listFiles().filter { it.isFile && it.name != "backup-manifest.json" }.forEach { file ->
            val hash = runCatching { protection.hash(file.uri) }.getOrNull() ?: return@forEach
            files.put(JSONObject().put("name", file.name).put("size", file.length()).put("sha256", hash))
        }
        protection.writeNew(directory, "backup-manifest.json", JSONObject()
            .put("schema", 2).put("mode", mode).put("createdAt", System.currentTimeMillis())
            .put("audioDnaAlgorithmVersion", AUDIO_DNA_ALGORITHM_VERSION).put("files", files).toString())
    }

    /** Import supported audio files in the selected folder, using its persistent read grant.
     * Each file is committed independently; originals and existing rows are untouched.
     */
    suspend fun importAudioFolder(
        treeUri: Uri,
        restoreBackup: Boolean = false,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
    ): FolderImportResult = withContext(Dispatchers.IO) {
        if(restoreBackup)require(verifyBackupFolder(treeUri).valid){"Backup integrity verification failed"}
        protection.grantRead(treeUri)
        val root = protection.root(treeUri)
        require(root.isDirectory && root.canRead()) { "Selected folder is not readable" }
        val children = root.listFiles().toList()
        val files = children.filter { isAudioDocument(it.name, it.isFile) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.orEmpty() })
        val siblings = children.filter { it.isFile }.groupBy { it.name.orEmpty().substringBeforeLast('.').substringBefore(" [lyrics-").lowercase(java.util.Locale.ROOT) }
        var imported = 0
        var skipped = 0
        val errors = mutableListOf<String>()
        onProgress(0, files.size)
        files.forEachIndexed { index, file ->
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val name = file.name.orEmpty()
            try {
                val hash = protection.hash(file.uri)
                val existing = dao.getByUri(file.uri.toString()) ?: dao.findByAudioHashIncludingDeleted(hash)
                if (existing?.deletedAt != null) {
                    dao.restore(existing.uri)
                    imported++
                } else if (existing != null || variantDao.findByAudioHash(hash) != null) {
                    skipped++
                } else {
                    val metadata = readMetadata(file.uri)
                    require(metadata.durationMs > 0) { "Invalid or unsupported audio" }
                    val stem = name.substringBeforeLast('.')
                    val sidecars = siblings[stem.lowercase(java.util.Locale.ROOT)].orEmpty()
                    fun latest(ext: String) = sidecars.filter { it.name.orEmpty().endsWith(".$ext", ignoreCase = true) }
                        .maxByOrNull { it.lastModified() }
                    val backupRow = if(restoreBackup)latest("json")?.let{document->protection.readLocalText(document.uri)?.let{runCatching{JSONObject(it)}.getOrNull()}?.takeIf{it.optString("sha256").equals(hash,true)}}else null
                    val lrc = latest("lrc")?.let { protection.readLocalLrc(it.uri) }
                    val plain = latest("txt")?.let { protection.readLocalText(it.uri) }
                    val sidecarArtwork = findArtwork(if(restoreBackup)sidecars else children.filter { it.isFile }, stem)
                    val resolvedArtwork = sidecarArtwork ?: metadata.artwork ?: if(restoreBackup)null else artworkRepository.find(metadata.artist, metadata.title)
                    val resolvedLyrics = if(backupRow!=null&&(backupRow.optString("lyrics").isNotBlank()||backupRow.optString("lrc").isNotBlank())){
                        backupRow.optString("lyrics") to backupRow.optString("lrc")
                    } else if (plain?.isNotBlank() == true || lrc != null) {
                        (plain.orEmpty().ifBlank { lrc?.first.orEmpty() }) to lrc?.second.orEmpty()
                    } else if (metadata.embeddedLyrics.isNotBlank() || metadata.embeddedLyricsLrc.isNotBlank()) {
                        metadata.embeddedLyrics to metadata.embeddedLyricsLrc
                    } else {
                        if(restoreBackup)("" to "") else runCatching { lookupLyrics(metadata.artist, metadata.title, metadata.durationMs) }.getOrDefault("" to "")
                    }
                    val finalTitle=backupRow?.optString("title")?.takeIf(String::isNotBlank)?:metadata.title.takeUnless{it=="Unknown track"}.orEmpty().ifBlank{stem}
                    val finalArtist=backupRow?.optString("artist")?.takeIf(String::isNotBlank)?:metadata.artist
                    val eqRaw=backupRow?.optString("eqGains")?.takeIf{it.startsWith("v3|")||it.startsWith("v2|")}
                    val eq=eqRaw?.let(dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsCodec::decode)
                    val overrideCrossfade=backupRow?.optLong("crossfadeDurationMs",-1)?.takeIf{it in 0..12000}
                    val managedAudio = bundles.create(file.uri, name.substringAfterLast('.', "mp3"), resolvedArtwork, resolvedLyrics.first, resolvedLyrics.second)
                    val added = database.withTransaction {
                        if (dao.getByUri(file.uri.toString()) != null || dao.findByAudioHash(hash) != null ||
                            variantDao.findByAudioHash(hash) != null) return@withTransaction false
                        val now = System.currentTimeMillis()
                        val row = TrackEntity(
                            uri = file.uri.toString(),
                            title = finalTitle,
                            artist = finalArtist, durationMs = metadata.durationMs,
                            artwork = resolvedArtwork ?: metadata.artwork, isAvailable = true, importedAt = now,
                            sortOrder = now, artistId = ensureArtistIds(finalArtist).firstOrNull(),
                            audioHash = hash, localFilePath = managedAudio,
                            lyrics = resolvedLyrics.first, lyricsLrc = resolvedLyrics.second, eqEnabled=eq?.enabled,eqParametric=eq?.parametric,eqPreset=eq?.preset?.name,eqGains=eqRaw,crossfadeEnabled=overrideCrossfade?.let{it>0},crossfadeDurationMs=overrideCrossfade,progressBarStyle=backupRow?.optString("progressBarStyle")?.takeIf{v->dev.noloquideus.nothingplayer.progress.ProgressBarStyle.entries.any{it.name==v}},glyphMode=backupRow?.optString("glyphMode")?.takeIf{v->dev.noloquideus.nothingplayer.glyph.GlyphMode.entries.any{it.name==v}},glyphIntensity=backupRow?.optDouble("glyphIntensity",Double.NaN)?.takeIf{it.isFinite()&&it in 0.0..1.0}?.toFloat(),
                        )
                        dao.upsert(row)
                        linkArtists(row.uri, row.artist)
                        true
                    }
                    if (added) { imported++; persistLyrics(file.uri.toString()) } else {
                        bundles.delete(managedAudio)
                        skipped++
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                errors += "$name: ${error.message ?: "Import failed"}"
            }
            onProgress(index + 1, files.size)
        }
        if(restoreBackup){
            val manifest=root.findFile("library.json")?.let{protection.readLocalText(it.uri)}?.let{runCatching{JSONObject(it)}.getOrNull()}
            val albums=manifest?.optJSONArray("albums")
            if(albums!=null){
                for(i in 0 until albums.length().coerceAtMost(20000)){
                    val row=albums.optJSONObject(i)?:continue
                    val title=row.optString("title").trim().take(100).ifBlank{"Restored playlist"}
                    val hashes=row.optJSONArray("tracks")?:continue
                    val uris=buildList{for(j in 0 until hashes.length().coerceAtMost(20000)){val hash=hashes.optString(j);if(hash.matches(Regex("[a-fA-F0-9]{64}")))dao.findByAudioHash(hash)?.takeIf{it.isAvailable}?.let{add(it.uri)}}}.distinct()
                    if(uris.isEmpty())continue
                    database.withTransaction{
                        val existing=albumDao.getAlbums().filter{it.title==title}
                        if(existing.none{albumDao.tracksInAlbum(it.id).map{m->m.trackUri}==uris}){
                            val id=albumDao.insertAlbum(AlbumEntity(title=title))
                            uris.forEachIndexed{index,uri->albumDao.insertTrack(AlbumTrackEntity(id,uri,index.toLong()))}
                        }
                    }
                }
            }
        }
        FolderImportResult(imported, skipped, errors)
    }

    private fun findArtwork(sidecars: List<DocumentFile>, stem: String): ByteArray? {
        val image = sidecars
            .filter { it.name.orEmpty().substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp") }
            .sortedByDescending { file ->
                val name = file.name.orEmpty().substringBeforeLast('.').lowercase()
                if (name == stem.lowercase() || name == "cover" || name == "folder") 2 else 1
            }
            .firstOrNull()
        return image?.let { bundles.readBytes(it.uri)?.let(artworkRepository::normalize) }
    }

    private fun readMetadata(uri: Uri): ImportedMetadata = metadataRepository.read(uri)

    private suspend fun ensureArtist(name: String): Long? {
        val clean = name.trim().ifBlank { return null }
        val normalized = clean.lowercase()
        return artistDao.findByNormalized(normalized)?.id
            ?: artistDao.insert(ArtistEntity(name = clean, normalizedName = normalized)).takeIf { it > 0 }
            ?: artistDao.findByNormalized(normalized)?.id
    }

    private fun artistParts(value: String): List<String> = ArtistNameParser.split(value)

    private suspend fun ensureArtistIds(value: String): List<Long> = artistRepository.ensureIds(value)

    private suspend fun linkArtists(trackUri: String, value: String) {
        artistRepository.linkTrack(trackUri, value)
    }

    suspend fun refreshArtistLinks() = withContext(Dispatchers.IO) {
        artistRepository.refreshLinks(dao.getAll())
    }

    private suspend fun lookupLyrics(artist: String, title: String, durationMs: Long = 0L): Pair<String, String> =
        lyricsRepository.lookup(artist, title, durationMs)

    private fun hashUri(uri: Uri): String? = identityResolver.hashUri(uri)

    private fun hashFile(file: File): String? = identityResolver.hashFile(file)

    private fun hashText(value: String): String = identityResolver.hashText(value)

}

data class ImportResult(val imported: Int, val errors: List<String>)
data class BackupVerification(val valid: Boolean, val hasManifest: Boolean, val message: String)
data class FolderImportResult(val imported: Int, val skipped: Int, val errors: List<String>)

private val folderAudioExtensions = setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav")

internal fun isAudioDocument(name: String?, isFile: Boolean): Boolean =
    isFile && name != null && name.substringBeforeLast('.', "").isNotBlank() &&
        name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT) in folderAudioExtensions
data class MetadataResult(
    val title: String,
    val artist: String,
    val lyrics: String,
    val artwork: ByteArray?,
)
