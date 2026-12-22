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
import kotlinx.coroutines.flow.Flow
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
    private val artworkRepository = dependencies.artwork
    private val fileManager = dependencies.files
    private val metadataRepository = dependencies.metadata
    private val identityResolver = dependencies.identity
    private val artistRepository = dependencies.artists
    private val lyricsRepository = dependencies.lyrics
    private val protection = LibraryProtection(context)
    private val bundles = TrackBundleManager(context)
    val tracks: Flow<List<Track>> = dao.observeAll().map { rows -> rows.map(TrackEntity::asExternalModel) }
    val historyTracks: Flow<List<Track>> = dao.observeHistory().map { rows -> rows.map(TrackEntity::asExternalModel) }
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
    val favorites: Flow<List<Track>> = dao.observeFavorites().map { rows -> rows.map(TrackEntity::asExternalModel) }
    val listeningDays: Flow<List<ListeningDayEntity>> = listeningDayDao.observeAll()
    val listeningSessions: Flow<List<ListeningSessionEntity>> = listeningSessionDao.observeAll()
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

    suspend fun recordPlayStart(uri: String, day: Long = LocalDate.now().toEpochDay()) = withContext(Dispatchers.IO) {
        val track = dao.getByUri(uri) ?: return@withContext
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val startedAt = now.toInstant().toEpochMilli()
        dao.recordPlayStart(uri, startedAt)
        listeningDayDao.recordStart(day, uri, track.title, track.artist)
        listeningSessionDao.insert(
            ListeningSessionEntity(
                startedAt = startedAt,
                weekday = now.dayOfWeek.value,
                hourOfDay = now.hour,
                trackUri = uri,
                title = track.title,
                artist = track.artist,
            )
        )
    }
    suspend fun recordPlayedMillis(uri: String, deltaMs: Long, day: Long = LocalDate.now().toEpochDay()) = withContext(Dispatchers.IO) {
        if (deltaMs !in 1..60_000) return@withContext
        val track = dao.getByUri(uri) ?: return@withContext
        dao.recordPlayedMillis(uri, deltaMs)
        listeningDayDao.recordTime(day, uri, deltaMs, track.title, track.artist)
    }
    suspend fun toggleFavorite(uri: String) = withContext(Dispatchers.IO) { dao.toggleFavorite(uri) }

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
    suspend fun reconcileStorage(): StorageHealth = withContext(Dispatchers.IO) {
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

    suspend fun moveLibrary(uri: Uri): String = relocate(uri, storageLocations().libraryTree(), "Library folder saved", "Moved %d library files", { storageLocations().setLibraryTree(uri) }) { destination ->
        val tree = storageLocations().libraryTree()
        if (tree == null) copyPrivateLibrary(destination) else copyTreeChildren(tree, destination, audioOnly = true)
    }

    suspend fun moveSavedFiles(uri: Uri): String = relocate(uri, storageLocations().downloadsTree(), "Saved files folder saved", "Moved %d saved files", { storageLocations().setDownloadsTree(uri) }) { destination ->
        copyPublishedFiles(destination)
    }

    suspend fun setBackupFolder(uri: Uri): String = relocate(uri, storageLocations().backupTree(), "Backup folder saved", "Moved %d backup folders", { storageLocations().setBackupTree(uri) }) { destination ->
        val tree = storageLocations().backupTree() ?: return@relocate 0
        copyNamedChildren(tree, destination) { name -> name.startsWith("Nothing Player backup") || name.startsWith("Nothing Player quick backup") }
    }

    private suspend fun relocate(uri: Uri, current: Uri?, empty: String, movedLabel: String, save: () -> Unit, copy: suspend (DocumentFile) -> Int): String = withContext(Dispatchers.IO) {
        if (storageLocations().sameTree(current, uri)) return@withContext "Already using this folder"
        require(!storageLocations().overlaps(current, uri)) { "Choose a folder outside the current one" }
        context.persistTree(uri)
        val destination = storageLocations().tree(uri)
        require(destination.canWrite()) { "Folder is not writable" }
        val moved = copy(destination)
        save()
        if (moved == 0) empty else movedLabel.format(moved)
    }

    private suspend fun copyPrivateLibrary(destination: DocumentFile): Int {
        val root = storageLocations().privateLibrary()
        val replacements = linkedMapOf<String, String>()
        val created = mutableListOf<DocumentFile>()
        try {
            root.listFiles()?.filter { it.isDirectory }?.forEach { directory ->
                check(destination.findFile(directory.name) == null) { "Folder already contains this library" }
                val target = requireNotNull(destination.createDirectory(directory.name)) { "Cannot create library folder" }
                created += target
                directory.listFiles()?.filter { it.isFile }?.forEach { file ->
                    val output = requireNotNull(target.createFile(mimeFor(file.extension), file.name)) { "Cannot create ${file.name}" }
                    file.inputStream().use { context.copyToDocument(it, output.uri) }
                    if (file.name.startsWith("audio.")) replacements[file.absolutePath] = output.uri.toString()
                }
            }
            rewritePaths(replacements)
            root.listFiles()?.forEach { it.deleteRecursively() }
            return replacements.size
        } catch (error: Exception) {
            created.forEach { runCatching { it.delete() } }
            throw error
        }
    }

    private suspend fun copyTreeChildren(source: Uri, destination: DocumentFile, audioOnly: Boolean): Int {
        val root = storageLocations().tree(source)
        return copyChildren(root, destination, audioOnly) { name -> true }
    }

    private suspend fun copyNamedChildren(source: Uri, destination: DocumentFile, include: (String) -> Boolean): Int {
        val root = storageLocations().tree(source)
        return copyChildren(root, destination, audioOnly = false, include)
    }

    private suspend fun copyChildren(root: DocumentFile, destination: DocumentFile, audioOnly: Boolean, include: (String) -> Boolean): Int {
        val replacements = linkedMapOf<String, String>()
        val created = mutableListOf<DocumentFile>()
        val sources = mutableListOf<DocumentFile>()
        try {
            root.listFiles().filter { include(it.name.orEmpty()) }.forEach { child ->
                if (child.isDirectory) {
                    check(destination.findFile(child.name.orEmpty()) == null) { "Folder already contains this library" }
                    val target = requireNotNull(destination.createDirectory(child.name ?: "folder")) { "Cannot create library folder" }
                    created += target
                    child.listFiles().forEach { file ->
                        if (!file.isFile) return@forEach
                        val output = requireNotNull(target.createFile(documentMime(file.name, file.type), file.name ?: "file")) { "Cannot create saved file" }
                        context.contentResolver.openInputStream(file.uri).use { input ->
                            requireNotNull(input) { "Audio unavailable" }
                            context.copyToDocument(input, output.uri)
                        }
                        if (!audioOnly || file.name.orEmpty().startsWith("audio.")) replacements[file.uri.toString()] = output.uri.toString()
                    }
                    sources += child
                } else if (child.isFile) {
                    val output = requireNotNull(destination.createFile(documentMime(child.name, child.type), child.name ?: "file")) { "Cannot create saved file" }
                    created += output
                    context.contentResolver.openInputStream(child.uri).use { input ->
                        requireNotNull(input) { "Audio unavailable" }
                        context.copyToDocument(input, output.uri)
                    }
                    replacements[child.uri.toString()] = output.uri.toString()
                    sources += child
                }
            }
            rewritePaths(replacements)
            sources.forEach { runCatching { it.delete() } }
            return if (audioOnly) replacements.size else sources.size
        } catch (error: Exception) {
            created.forEach { runCatching { it.delete() } }
            throw error
        }
    }

    private suspend fun copyPublishedFiles(destination: DocumentFile): Int {
        val tree = storageLocations().downloadsTree()
        if (tree != null) return copyChildren(storageLocations().tree(tree), destination, audioOnly = false) { true }
        val files = publishedDownloads()
        val replacements = linkedMapOf<String, String>()
        val created = mutableListOf<DocumentFile>()
        try {
            files.forEach { (uri, name) ->
                val output = requireNotNull(destination.createFile(documentMime(name, null), name)) { "Cannot create saved file" }
                created += output
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Audio unavailable" }
                    context.copyToDocument(input, output.uri)
                }
                replacements[uri.toString()] = output.uri.toString()
            }
            rewritePaths(replacements)
            files.forEach { (uri, _) -> protection.deleteManagedLocation(uri.toString()) }
            return files.size
        } catch (error: Exception) {
            created.forEach { runCatching { it.delete() } }
            throw error
        }
    }

    private fun publishedDownloads(): List<Pair<Uri, String>> {
        val path = storageLocations().downloadsRelativePath()
        val collection = android.provider.MediaStore.Downloads.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
        return context.contentResolver.query(
            collection,
            arrayOf(android.provider.MediaStore.MediaColumns._ID, android.provider.MediaStore.MediaColumns.DISPLAY_NAME),
            "${android.provider.MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${android.provider.MediaStore.MediaColumns.IS_PENDING} = 0",
            arrayOf(path),
            null,
        )?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val uri = android.content.ContentUris.withAppendedId(collection, cursor.getLong(0))
                    add(uri to cursor.getString(1))
                }
            }
        }.orEmpty()
    }

    private suspend fun rewritePaths(replacements: Map<String, String>) {
        if (replacements.isEmpty()) return
        database.withTransaction {
            replacements.forEach { (previous, next) ->
                dao.replaceLocalFilePath(previous, next)
                variantDao.replaceLocalFilePath(previous, next)
            }
        }
    }

    private fun documentMime(name: String?, type: String?): String {
        val mime = type?.takeIf { it.isNotBlank() && it != "application/octet-stream" && it != "vnd.android.document/directory" }
        return mime ?: mimeFor(name.orEmpty().substringAfterLast('.', ""))
    }


    private fun mimeFor(extension: String): String = when (extension.lowercase()) {
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "ogg", "opus" -> "audio/ogg"
        "jpg", "jpeg" -> "image/jpeg"
        "txt", "lrc" -> "text/plain"
        "json" -> "application/json"
        else -> "application/octet-stream"
    }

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
        protection.writeNew(directory, "listening-history.json", JSONObject().put("schema", 1).put("days", days).put("sessions", sessions).toString())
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

    /** Import only MP3 files in the selected folder, using its persistent read grant.
     * Each file is committed independently; originals and existing rows are untouched.
     */
    suspend fun importMp3Folder(
        treeUri: Uri,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
    ): FolderImportResult = withContext(Dispatchers.IO) {
        protection.grantRead(treeUri)
        val root = protection.root(treeUri)
        require(root.isDirectory && root.canRead()) { "Selected folder is not readable" }
        val children = root.listFiles().toList()
        val files = children.filter { isMp3Document(it.name, it.isFile) }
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
                    val lrc = latest("lrc")?.let { protection.readLocalLrc(it.uri) }
                    val plain = latest("txt")?.let { protection.readLocalText(it.uri) }
                    val sidecarArtwork = findArtwork(children.filter { it.isFile }, stem)
                    val resolvedArtwork = sidecarArtwork ?: metadata.artwork ?: artworkRepository.find(metadata.artist, metadata.title)
                    val resolvedLyrics = if (plain?.isNotBlank() == true || lrc != null) {
                        (plain.orEmpty().ifBlank { lrc?.first.orEmpty() }) to lrc?.second.orEmpty()
                    } else if (metadata.embeddedLyrics.isNotBlank() || metadata.embeddedLyricsLrc.isNotBlank()) {
                        metadata.embeddedLyrics to metadata.embeddedLyricsLrc
                    } else {
                        runCatching { lookupLyrics(metadata.artist, metadata.title, metadata.durationMs) }.getOrDefault("" to "")
                    }
                    val managedAudio = bundles.create(file.uri, name.substringAfterLast('.', "mp3"), resolvedArtwork, resolvedLyrics.first, resolvedLyrics.second)
                    val added = database.withTransaction {
                        if (dao.getByUri(file.uri.toString()) != null || dao.findByAudioHash(hash) != null ||
                            variantDao.findByAudioHash(hash) != null) return@withTransaction false
                        val now = System.currentTimeMillis()
                        val row = TrackEntity(
                            uri = file.uri.toString(),
                            title = metadata.title.takeUnless { it == "Unknown track" }.orEmpty().ifBlank { stem },
                            artist = metadata.artist, durationMs = metadata.durationMs,
                            artwork = resolvedArtwork ?: metadata.artwork, isAvailable = true, importedAt = now,
                            sortOrder = now, artistId = ensureArtistIds(metadata.artist).firstOrNull(),
                            audioHash = hash, localFilePath = managedAudio,
                            lyrics = resolvedLyrics.first, lyricsLrc = resolvedLyrics.second,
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

internal fun isMp3Document(name: String?, isFile: Boolean): Boolean =
    isFile && name != null && name.substringBeforeLast('.', "").isNotBlank() && name.endsWith(".mp3", ignoreCase = true)
data class MetadataResult(
    val title: String,
    val artist: String,
    val lyrics: String,
    val artwork: ByteArray?,
)
