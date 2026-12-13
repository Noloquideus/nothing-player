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
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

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
    private val artworkRepository = dependencies.artwork
    private val fileManager = dependencies.files
    private val metadataRepository = dependencies.metadata
    private val identityResolver = dependencies.identity
    private val artistRepository = dependencies.artists
    private val lyricsRepository = dependencies.lyrics
    private val protection = LibraryProtection(context)
    val tracks: Flow<List<Track>> = dao.observeAll().map { rows -> rows.map(TrackEntity::asExternalModel) }
    fun pagedTracks(query: String, artistId: Long?, artistName: String): Flow<PagingData<Track>> =
        Pager(
            config = PagingConfig(
                pageSize = 50,
                initialLoadSize = 50,
                prefetchDistance = 10,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = { dao.pagingSource(query, artistId, artistName) },
        ).flow.map { page -> page.map(TrackEntity::asExternalModel) }
    val artists: Flow<List<ArtistEntity>> = artistDao.observeAll()
    val mostPlayed: Flow<List<Track>> = dao.observeMostPlayed().map { rows -> rows.map(TrackEntity::asExternalModel) }
    val neverPlayed: Flow<List<Track>> = dao.observeNeverPlayed().map { rows -> rows.map(TrackEntity::asExternalModel) }
    val favorites: Flow<List<Track>> = dao.observeFavorites().map { rows -> rows.map(TrackEntity::asExternalModel) }
    val listeningDays: Flow<List<ListeningDayEntity>> = listeningDayDao.observeAll()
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
        // Removing a version only removes its library reference; keep the audio for recovery.
        val remaining = variantDao.getForTrack(trackUri).filterNot { it.id == variantId }
        database.withTransaction {
            variantDao.delete(trackUri, variantId)
            val replacement = remaining.firstOrNull { it.localFilePath?.let(::File)?.isFile == true }
            if (replacement != null) dao.setActiveAudioVariant(trackUri, replacement.id, replacement.sourceType, replacement.sourceUrl, replacement.localFilePath, replacement.durationMs, replacement.audioHash, true)
            else dao.clearAudio(trackUri)
        }
        true
    }

    suspend fun recordPlayStart(uri: String, day: Long = LocalDate.now().toEpochDay()) = withContext(Dispatchers.IO) {
        val track = dao.getByUri(uri) ?: return@withContext
        dao.recordPlayStart(uri, System.currentTimeMillis())
        listeningDayDao.recordStart(day, uri, track.title, track.artist)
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
        database.withTransaction {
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
    }

    override suspend fun importUris(uris: List<Uri>): ImportResult = withContext(Dispatchers.IO) {
        var imported = 0
        val errors = mutableListOf<String>()
        uris.distinct().forEachIndexed { index, uri ->
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val metadata = readMetadata(uri)
                val hash = hashUri(uri)
                val alreadyImported = dao.getByUri(uri.toString()) != null || (hash != null && dao.findByAudioHash(hash) != null)
                val artwork = metadata.artwork ?: if (alreadyImported) null else artworkRepository.find(metadata.artist, metadata.title)
                val foundLyrics = if (alreadyImported) "" to "" else lookupLyrics(metadata.artist, metadata.title, metadata.durationMs)
                var duplicate = false
                database.withTransaction {
                    val artistId = ensureArtistIds(metadata.artist).firstOrNull()
                    duplicate = hash != null && dao.findByAudioHash(hash)?.uri?.let { it != uri.toString() } == true
                    if (duplicate) {
                        errors += "Duplicate track: ${metadata.title}"
                    } else {
                        val existing = dao.getByUri(uri.toString())
                        if (existing == null) {
                            dao.upsert(TrackEntity(
                                uri = uri.toString(), title = metadata.title, artist = metadata.artist,
                                durationMs = metadata.durationMs, artwork = artwork, lyrics = foundLyrics.first,
                                lyricsLrc = foundLyrics.second, isAvailable = true,
                                importedAt = System.currentTimeMillis() + index, sortOrder = System.currentTimeMillis() + index,
                                artistId = artistId, audioHash = hash,
                            ))
                            linkArtists(uri.toString(), metadata.artist)
                        } else {
                            dao.refreshImportedFile(existing.uri, metadata.durationMs)
                            hash?.let { dao.updateAudioHash(existing.uri, it) }
                            linkArtists(existing.uri, metadata.artist)
                        }
                    }
                }
                if (!duplicate) imported++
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
            .map { File(it).canonicalPath }
            .toHashSet()
        val root = File(context.filesDir, "music")
        val orphaned = if (root.isDirectory) root.walkTopDown().filter { it.isFile && it.canonicalPath !in referenced }.map { it.canonicalPath }.toList() else emptyList()
        StorageHealth(missing, orphaned)
    }

    suspend fun remove(uri: String) = withContext(Dispatchers.IO) {
        dao.getByUri(uri) ?: return@withContext
        database.withTransaction {
            dao.deleteByUri(uri)
            database.audioDnaDao().delete(uri)
        }
        // Removing a library entry never deletes its original audio or public backup.
        if (uri.startsWith("content:")) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(uri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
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
        if (current.sourceUrl == sourceUrl && current.isAvailable && current.localFilePath?.let { File(it).isFile } == true) return@withContext true
        val variant = variantDao.getBySource(trackUri, sourceUrl) ?: return@withContext false
        activateAudioVariant(trackUri, variant.id) != null
    }

    suspend fun addLocalAudioVariant(trackUri: String, audioUri: Uri): Track? = withContext(Dispatchers.IO) {
        if (dao.getByUri(trackUri) == null) return@withContext null
        val extension = DocumentFile.fromSingleUri(context, audioUri)?.name?.substringAfterLast('.', "")?.lowercase()
            ?.takeIf { it in setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav") } ?: "mp3"
        val target = File(context.filesDir, "music/${UUID.randomUUID()}.$extension").apply { parentFile?.mkdirs() }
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
            val added = addDownloadedAudioVariant(trackUri, "local:$hash", "Local file", target, TrackSource.DEVICE, hash)
            if (!added) target.delete()
            dao.getByUri(trackUri)?.asExternalModel()
        } catch (error: Exception) {
            target.delete()
            throw error
        }
    }

    suspend fun addDownloadedAudioVariant(trackUri: String, sourceUrl: String, label: String, file: File, sourceType: TrackSource = TrackSource.ONLINE, precomputedHash: String? = null): Boolean = withContext(Dispatchers.IO) {
        val metadata = readMetadata(Uri.fromFile(file))
        val hash = precomputedHash ?: hashFile(file)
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
            if (existing != null && existing.localFilePath?.let { File(it).isFile } == true) {
                dao.setActiveAudioVariant(trackUri, existing.id, existing.sourceType, existing.sourceUrl,
                    existing.localFilePath, existing.durationMs, existing.audioHash, true)
                database.audioDnaDao().delete(trackUri)
                return@withTransaction false
            }
            val id = if (existing != null) {
                variantDao.updateFile(existing.id, file.absolutePath, metadata.durationMs, hash, System.currentTimeMillis())
                existing.id
            } else variantDao.insert(TrackAudioVariant(
                trackUri = trackUri,
                label = label,
                sourceType = sourceType.name,
                sourceUrl = sourceUrl,
                localFilePath = file.absolutePath,
                durationMs = metadata.durationMs,
                audioHash = hash,
                addedAt = System.currentTimeMillis(),
            ))
            dao.setActiveAudioVariant(trackUri, id, sourceType.name, sourceUrl,
                file.absolutePath, metadata.durationMs, hash, true)
            database.audioDnaDao().delete(trackUri)
            true
        }
        if (added) dao.getByUri(trackUri)?.let { protection.backupDownloaded(file, it) }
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
    }

    suspend fun updateLyrics(uri: String, lyrics: String) = withContext(Dispatchers.IO) {
        dao.updateLyrics(uri, lyrics)
    }

    suspend fun updateFoundLyrics(uri: String, kind: LyricsKind, match: LyricsMatch) = withContext(Dispatchers.IO) {
        val existing = dao.getByUri(uri) ?: return@withContext
        dao.updateFoundLyrics(uri,
            if (kind == LyricsKind.PLAIN) match.plain.ifBlank { existing.lyrics } else existing.lyrics,
            if (kind == LyricsKind.SYNCED) match.lrc.ifBlank { existing.lyricsLrc } else existing.lyricsLrc,
            match.source.name, System.currentTimeMillis())
    }

    suspend fun updateFoundLyrics(uri: String, match: LyricsMatch) = withContext(Dispatchers.IO) {
        val existing = dao.getByUri(uri) ?: return@withContext
        dao.updateFoundLyrics(uri, match.plain.ifBlank { existing.lyrics }, match.lrc.ifBlank { existing.lyricsLrc },
            match.source.name, System.currentTimeMillis())
    }

    suspend fun fillMissingLyrics(uri: String, match: LyricsMatch) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val existing = dao.getByUri(uri) ?: return@withTransaction
            dao.updateFoundLyrics(uri, existing.lyrics.ifBlank { match.plain }, existing.lyricsLrc.ifBlank { match.lrc },
                existing.lyricsSource ?: match.source.name, System.currentTimeMillis())
        }
    }

    suspend fun updateGeneratedLyrics(uri: String, result: dev.noloquideus.nothingplayer.lyrics.TranscriptionResult, source: String) = withContext(Dispatchers.IO) {
        dao.updateGeneratedLyrics(uri, result.text, result.toLrc(), source, System.currentTimeMillis())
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
            eqGains = eq?.gains?.take(10)?.joinToString(",") { it.coerceIn(-1f, 1f).toString() },
            crossfadeEnabled = settings.crossfadeEnabled,
            crossfadeDurationMs = settings.crossfadeDurationMs?.coerceIn(1_000L, 12_000L),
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

    override suspend fun importDownloaded(
        file: File,
        sourceUrl: String,
        title: String,
        artist: String,
        artwork: ByteArray?,
        downloadLyrics: Boolean,
    ): Track = withContext(Dispatchers.IO) {
        dao.getBySourceUrl(sourceUrl)?.let { existing ->
            if (existing.localFilePath?.let(::File)?.isFile == true) {
                val refreshed = readMetadata(Uri.fromFile(file))
                dao.refreshImportedFile(existing.uri, refreshed.durationMs)
                linkArtists(existing.uri, existing.artist)
                protection.backupDownloaded(File(existing.localFilePath!!), existing)
                return@withContext existing.copy(durationMs = refreshed.durationMs, isAvailable = true).asExternalModel()
            }
            val metadata = readMetadata(Uri.fromFile(file))
            val hash = hashFile(file)
            val restored = existing.copy(localFilePath = file.absolutePath, durationMs = metadata.durationMs, audioHash = hash, isAvailable = true)
            database.withTransaction {
                dao.upsert(restored)
                existing.activeAudioVariantId?.let { variantDao.updateFile(it, file.absolutePath, metadata.durationMs, hash, System.currentTimeMillis()) }
            }
            protection.backupDownloaded(file, restored)
            return@withContext restored.asExternalModel()
        }
        val uri = Uri.fromFile(file)
        val metadata = readMetadata(uri)
        val cleanTitle = title.trim().ifBlank { metadata.title }
        val cleanArtist = artist.trim().ifBlank { "Unknown artist" }
        val audioHash = hashFile(file)
        audioHash?.let { hash ->
            dao.findByAudioHash(hash)?.let { duplicate ->
                if (duplicate.uri != uri.toString()) {
                    protection.backupDownloaded(file, duplicate)
                    return@withContext duplicate.asExternalModel()
                }
            }
        }
        val foundLyrics = if (downloadLyrics) lookupLyrics(cleanArtist, cleanTitle, metadata.durationMs) else "" to ""
        val row = TrackEntity(
            uri = uri.toString(),
            title = cleanTitle,
            artist = cleanArtist,
            durationMs = metadata.durationMs,
            artwork = artwork ?: metadata.artwork ?: artworkRepository.find(artist, title),
            lyrics = foundLyrics.first,
            lyricsLrc = foundLyrics.second,
            isAvailable = true,
            importedAt = System.currentTimeMillis(),
            sourceType = if (sourceUrl.startsWith("https://www.youtube.com/") || sourceUrl.startsWith("https://youtube.com/")) TrackSource.YOUTUBE.name else TrackSource.ONLINE.name,
            sourceUrl = sourceUrl,
            localFilePath = file.absolutePath,
            sortOrder = System.currentTimeMillis(),
            artistId = ensureArtistIds(cleanArtist).firstOrNull(),
            audioHash = audioHash,
        )
        dao.upsert(row)
        linkArtists(row.uri, row.artist)
        protection.backupDownloaded(file, row)
        row.asExternalModel()
    }

    suspend fun chooseMusicBackupFolder(uri: Uri) = withContext(Dispatchers.IO) { protection.chooseFolder(uri) }
    suspend fun useDefaultMusicBackupFolder() = withContext(Dispatchers.IO) { protection.useDefaultFolder() }
    fun musicBackupWarning(): String? = protection.lastError()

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
                val local = row.localFilePath?.let(::File)
                if (local?.isFile == true) add(Uri.fromFile(local) to local.extension)
                else if (row.uri.startsWith("content:") && row.isAvailable) {
                    val audio = Uri.parse(row.uri)
                    add(audio to (DocumentFile.fromSingleUri(context, audio)?.name?.substringAfterLast('.', "mp3") ?: "mp3"))
                }
                variantDao.getForTrack(row.uri).mapNotNull { it.localFilePath?.let(::File) }
                    .filter { it.isFile }.forEach { add(Uri.fromFile(it) to it.extension) }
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
        protection.writeNew(directory, "library.json", JSONObject().put("schema", 1).put("albums", albums).put("metadataOnly", metadataOnly).toString())
        ImportResult(count, errors)
    }

    /** Explicit recovery is offline, additive, hash-deduplicated and never deletes files. */
    suspend fun recoverManagedMusic(): ImportResult = withContext(Dispatchers.IO) {
        val root = File(context.filesDir, "music")
        val referenced = (dao.referencedLocalFilePaths() + variantDao.referencedLocalFilePaths()).map { File(it).canonicalPath }.toSet()
        val files = if (root.isDirectory) root.walkTopDown().filter {
            it.isFile && it.extension.lowercase() in LibraryProtection.AUDIO_EXTENSIONS && it.canonicalPath !in referenced
        }.toList() else emptyList()
        var count = 0
        val errors = mutableListOf<String>()
        for (file in files) {
            try {
                if (recoverAudio(Uri.fromFile(file), file.absolutePath, file.nameWithoutExtension, null, extension = file.extension)) count++
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { errors += file.name }
        }
        ImportResult(count, errors)
    }

    suspend fun recoverMusicFolder(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        protection.grantRead(uri)
        var count = 0
        val errors = mutableListOf<String>()
        val visited = mutableSetOf<String>()
        suspend fun visit(directory: DocumentFile, depth: Int) {
            if (depth > 12 || !visited.add(directory.uri.toString())) return
            val children = directory.listFiles()
            for (file in children) {
                if (file.isDirectory) { visit(file, depth + 1); continue }
                val name = file.name ?: continue
                if (name.substringAfterLast('.', "").lowercase() !in LibraryProtection.AUDIO_EXTENSIONS) continue
                try {
                    val hash = protection.hash(file.uri)
                    val sidecar = protection.sidecar(file, directory, hash) ?: protection.externalLrc(file, directory)
                    if (recoverAudio(file.uri, null, name.substringBeforeLast('.'), sidecar, hash, name.substringAfterLast('.'))) count++
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { errors += name }
            }
            // Restore exported album membership without replacing existing tracks.
            directory.findFile("library.json")?.let { manifest ->
                try {
                    val json = protection.readMetadataJson(manifest.uri)
                    if (json.optInt("schema") == 1) {
                        val restoredMetadata = mutableMapOf<String, TrackEntity>()
                        val metadataOnly = json.optJSONArray("metadataOnly") ?: JSONArray()
                        for (i in 0 until metadataOnly.length()) {
                            val item = metadataOnly.getJSONObject(i)
                            val key = item.optString("key")
                            val title = item.optString("title").trim()
                            val artist = item.optString("artist").trim()
                            if (!key.matches(Regex("meta:[a-f0-9]{64}")) || title.isBlank()) continue
                            val restored = database.withTransaction {
                                val id = "nothingplayer://recovered/${key.substringAfter(':')}"
                                dao.getByUri(id) ?: dao.getAll().firstOrNull { it.title == title && it.artist == artist }
                                ?: TrackEntity(uri = id, title = title, artist = artist, durationMs = 0, artwork = null,
                                    isAvailable = false, importedAt = System.currentTimeMillis(), lyrics = item.optString("lyrics"),
                                    lyricsLrc = item.optString("lrc"), favorite = item.optBoolean("favorite"),
                                    sortOrder = System.currentTimeMillis(), artistId = ensureArtistIds(artist).firstOrNull()).also {
                                    dao.upsert(it)
                                    linkArtists(it.uri, it.artist)
                                    count++
                                }
                            }
                            restoredMetadata[key] = restored
                        }
                        val albums = json.optJSONArray("albums") ?: JSONArray()
                        for (i in 0 until albums.length()) {
                            val album = albums.getJSONObject(i)
                            val title = album.optString("title").trim().take(100)
                            if (title.isBlank()) continue
                            val hashes = album.optJSONArray("tracks") ?: JSONArray()
                            val tracks = (0 until hashes.length()).mapNotNull { index ->
                                val key = hashes.optString(index)
                                restoredMetadata[key] ?: dao.findByAudioHash(key)
                            }
                            if (tracks.isEmpty()) continue
                            database.withTransaction {
                                val albumId = albumDao.getAlbums().firstOrNull { it.title == title }?.id
                                    ?: albumDao.insertAlbum(AlbumEntity(title = title, artwork = null))
                                for ((index, track) in tracks.withIndex()) {
                                    albumDao.insertTrack(AlbumTrackEntity(albumId, track.uri, index.toLong()))
                                }
                            }
                        }
                    }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { errors += "Album metadata could not be restored" }
            }
        }
        visit(protection.root(uri), 0)
        ImportResult(count, errors)
    }

    private suspend fun recoverAudio(uri: Uri, path: String?, fallbackTitle: String, sidecar: JSONObject?, knownHash: String? = null, extension: String = "mp3"): Boolean {
        val hash = knownHash ?: protection.hash(uri)
        val metadata = readMetadata(uri)
        require(metadata.durationMs > 0) { "Invalid audio" }
        val existing = dao.findByAudioHash(hash) ?: dao.getByUri(uri.toString())
        if (existing != null && fileManager.isAvailable(existing.uri, existing.localFilePath)) {
            if (sidecar != null) {
                database.withTransaction {
                    val current = dao.getByUri(existing.uri) ?: return@withTransaction
                    dao.updateFoundLyrics(current.uri, current.lyrics.ifBlank { sidecar.optString("lyrics") },
                        current.lyricsLrc.ifBlank { sidecar.optString("lrc") }, current.lyricsSource ?: "BACKUP", System.currentTimeMillis())
                }
            }
            return false
        }
        if (existing != null) {
            // Keep the original database identity, albums and lyrics when repairing a missing file.
            val target = path?.let(::File) ?: File(context.filesDir, "music/recovered-${UUID.randomUUID()}.${extension.lowercase().takeIf { it in LibraryProtection.AUDIO_EXTENSIONS } ?: "mp3"}")
            if (path == null) {
                target.parentFile?.mkdirs()
                try {
                    protection.source(uri).use { input -> target.outputStream().use { input.copyTo(it) } }
                    check(hashFile(target) == hash) { "Recovery checksum mismatch" }
                } catch (error: Exception) { target.delete(); throw error }
            }
            database.withTransaction {
                val current = dao.getByUri(existing.uri) ?: return@withTransaction
                if (fileManager.isAvailable(current.uri, current.localFilePath)) return@withTransaction
                dao.upsert(current.copy(localFilePath = target.absolutePath, isAvailable = true, durationMs = metadata.durationMs, audioHash = hash))
                current.activeAudioVariantId?.let { variantDao.updateFile(it, target.absolutePath, metadata.durationMs, hash, System.currentTimeMillis()) }
            }
            return true
        }
        val title = sidecar?.optString("title").orEmpty().ifBlank { metadata.title.takeUnless { it == "Unknown track" }.orEmpty().ifBlank { fallbackTitle } }
        val artist = sidecar?.optString("artist").orEmpty().ifBlank { metadata.artist }
        val row = TrackEntity(uri = uri.toString(), title = title, artist = artist,
            durationMs = metadata.durationMs, artwork = metadata.artwork, isAvailable = true,
            importedAt = System.currentTimeMillis(), sortOrder = System.currentTimeMillis(),
            localFilePath = path, audioHash = hash, lyrics = sidecar?.optString("lyrics").orEmpty(),
            lyricsLrc = sidecar?.optString("lrc").orEmpty(), favorite = sidecar?.optBoolean("favorite") == true)
        database.withTransaction {
            // Recheck identity under the write lock; never replace an existing track on recovery.
            if (dao.findByAudioHash(hash) != null || dao.getByUri(row.uri) != null) return@withTransaction false
            dao.upsert(row.copy(artistId = ensureArtistIds(artist).firstOrNull()))
            linkArtists(row.uri, artist)
            true
        }.let { return it }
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
data class MetadataResult(
    val title: String,
    val artist: String,
    val lyrics: String,
    val artwork: ByteArray?,
)
