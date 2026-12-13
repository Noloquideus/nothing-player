package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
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
import dev.noloquideus.nothingplayer.lyrics.GeniusLyricsRepository
import dev.noloquideus.nothingplayer.lyrics.LyricDownLyricsRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsKind
import dev.noloquideus.nothingplayer.lyrics.LyricsLookupRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsMatch
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.util.UUID
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class TrackRepository(
    private val context: Context,
    private val dao: TrackDao = AppDatabase.get(context).trackDao(),
) {
    private val artistDao = AppDatabase.get(context).artistDao()
    private val trackArtistDao = AppDatabase.get(context).trackArtistDao()
    private val variantDao = AppDatabase.get(context).trackAudioVariantDao()
    private val albumDao = AppDatabase.get(context).albumDao()
    private val listeningDayDao = AppDatabase.get(context).listeningDayDao()
    private val artworkLookup = ArtworkLookup()
    private val lyricsLookup = GeniusLyricsRepository()
    private val lyricDownLookup = LyricDownLyricsRepository()
    private val lyricsProviders = LyricsLookupRepository()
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
        val path = variant.localFilePath?.let(::File)
        if (path != null && path.absolutePath.startsWith(context.filesDir.absolutePath + File.separator)) path.delete()
        val remaining = variantDao.getForTrack(trackUri).filterNot { it.id == variantId }
        AppDatabase.get(context).withTransaction {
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
        lyricsLookup.search(query).map { candidate ->
            MetadataResult(
                title = candidate.title,
                artist = candidate.artist.ifBlank { "Unknown artist" },
                lyrics = runCatching { lyricsProviders.first(candidate.title, candidate.artist, LyricsKind.PLAIN)?.plain }.getOrNull().orEmpty(),
                artwork = normalizeArtwork(artworkLookup.find(candidate.artist, candidate.title)),
            )
        }
    }

    suspend fun saveMetadata(result: MetadataResult): Track = withContext(Dispatchers.IO) {
        val key = hashText("${result.artist.lowercase()}|${result.title.lowercase()}")
        val uri = "nothingplayer://metadata/$key"
        dao.getByUri(uri)?.let { return@withContext it.asExternalModel() }
        val matchedLrc = runCatching { lyricsProviders.first(result.title, result.artist, LyricsKind.SYNCED) }.getOrNull()
        val row = TrackEntity(
            uri = uri,
            title = result.title,
            artist = result.artist,
            durationMs = 0L,
            artwork = result.artwork,
            isAvailable = false,
            importedAt = System.currentTimeMillis(),
            lyrics = result.lyrics,
            lyricsLrc = matchedLrc?.lrc.orEmpty(),
            sourceUrl = "metadata:$key",
            sortOrder = System.currentTimeMillis(),
            artistId = ensureArtistIds(result.artist).firstOrNull(),
        )
        dao.upsert(row)
        linkArtists(row.uri, result.artist)
        row.asExternalModel()
    }

    suspend fun attachAudio(metadataUri: String, audioUri: Uri): Track? = withContext(Dispatchers.IO) {
        val placeholder = dao.getByUri(metadataUri) ?: return@withContext null
        context.contentResolver.takePersistableUriPermission(audioUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val metadata = readMetadata(audioUri)
        val hash = hashUri(audioUri)
        hash?.let { existing ->
            dao.findByAudioHash(existing)?.takeUnless { it.uri == metadataUri }?.let {
                return@withContext it.asExternalModel()
            }
        }
        val albumMemberships = albumDao.albumsForTrack(metadataUri)
        dao.deleteByUri(metadataUri)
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
        dao.upsert(row)
        albumMemberships.forEach { albumDao.insertTrack(it.copy(trackUri = row.uri)) }
        linkArtists(row.uri, row.artist)
        row.asExternalModel()
    }

    suspend fun importUris(uris: List<Uri>): ImportResult = withContext(Dispatchers.IO) {
        var imported = 0
        val errors = mutableListOf<String>()
        uris.distinct().forEachIndexed { index, uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
                val metadata = readMetadata(uri)
                val artistId = ensureArtistIds(metadata.artist).firstOrNull()
                val artwork = metadata.artwork ?: normalizeArtwork(artworkLookup.find(metadata.artist, metadata.title))
                val foundLyrics = lookupLyrics(metadata.artist, metadata.title, metadata.durationMs)
                val hash = hashUri(uri)
                if (hash != null && dao.findByAudioHash(hash)?.uri?.let { it != uri.toString() } == true) {
                    errors += "Duplicate track: ${metadata.title}"
                    return@forEachIndexed
                }
                val existing = dao.getByUri(uri.toString())
                if (existing == null) {
                    dao.upsert(TrackEntity(
                        uri = uri.toString(),
                        title = metadata.title,
                        artist = metadata.artist,
                        durationMs = metadata.durationMs,
                        artwork = artwork,
                        lyrics = foundLyrics.first,
                        lyricsLrc = foundLyrics.second,
                        isAvailable = true,
                        importedAt = System.currentTimeMillis() + index,
                        sortOrder = System.currentTimeMillis() + index,
                        artistId = artistId,
                        audioHash = hash,
                    ))
                    linkArtists(uri.toString(), metadata.artist)
                } else {
                    dao.refreshImportedFile(existing.uri, metadata.durationMs)
                    hash?.let { dao.updateAudioHash(existing.uri, it) }
                    linkArtists(existing.uri, metadata.artist)
                }
                imported++
            }.onFailure { error -> errors += (error.message ?: uri.toString()) }
        }
        ImportResult(imported, errors)
    }

    suspend fun refreshAvailability() = withContext(Dispatchers.IO) {
        dao.getAll().forEach { row ->
            val available = row.localFilePath?.let { File(it).isFile } ?: runCatching {
                context.contentResolver.openFileDescriptor(Uri.parse(row.uri), "r")?.use { true } ?: false
            }.getOrDefault(false)
            if (available != row.isAvailable) dao.setAvailable(row.uri, available)
        }
    }

    suspend fun remove(uri: String) = withContext(Dispatchers.IO) {
        val row = dao.getByUri(uri) ?: return@withContext
        val variants = variantDao.getForTrack(uri)
        dao.deleteByUri(uri)
        AppDatabase.get(context).audioDnaDao().delete(uri)
        (variants.mapNotNull { it.localFilePath } + listOfNotNull(row.localFilePath)).distinct().forEach { path ->
            if (File(path).startsWith(File(context.filesDir, "music"))) runCatching { File(path).delete() }
        }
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
        val available = variant.localFilePath?.let { File(it).isFile } ?: runCatching {
            context.contentResolver.openFileDescriptor(Uri.parse(trackUri), "r")?.use { true } ?: false
        }.getOrDefault(false)
        if (!available) return@withContext null
        val database = AppDatabase.get(context)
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
        val database = AppDatabase.get(context)
        database.withTransaction {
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
            if (kind == LyricsKind.PLAIN) match.plain else existing.lyrics,
            if (kind == LyricsKind.SYNCED) match.lrc else existing.lyricsLrc,
            match.source.name, System.currentTimeMillis())
    }

    suspend fun updateFoundLyrics(uri: String, match: LyricsMatch) = withContext(Dispatchers.IO) {
        val existing = dao.getByUri(uri) ?: return@withContext
        dao.updateFoundLyrics(uri, match.plain.ifBlank { existing.lyrics }, match.lrc.ifBlank { existing.lyricsLrc },
            match.source.name, System.currentTimeMillis())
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

    suspend fun normalizeArtwork(raw: ByteArray?): ByteArray? = withContext(Dispatchers.Default) {
        createArtworkThumbnail(raw)
    }

    suspend fun importDownloaded(
        file: File,
        sourceUrl: String,
        title: String,
        artist: String,
        artwork: ByteArray?,
        downloadLyrics: Boolean = true,
    ): Track = withContext(Dispatchers.IO) {
        dao.getBySourceUrl(sourceUrl)?.let { existing ->
            if (existing.localFilePath?.let(::File)?.isFile == true) {
                val refreshed = readMetadata(Uri.fromFile(file))
                dao.refreshImportedFile(existing.uri, refreshed.durationMs)
                linkArtists(existing.uri, existing.artist)
                return@withContext existing.copy(durationMs = refreshed.durationMs, isAvailable = true).asExternalModel()
            }
            dao.deleteByUri(existing.uri)
        }
        val uri = Uri.fromFile(file)
        val metadata = readMetadata(uri)
        val cleanTitle = title.trim().ifBlank { metadata.title }
        val cleanArtist = artist.trim().ifBlank { "Unknown artist" }
        val audioHash = hashFile(file)
        audioHash?.let { hash ->
            dao.findByAudioHash(hash)?.let { duplicate ->
                if (duplicate.uri != uri.toString()) return@withContext duplicate.asExternalModel()
            }
        }
        val foundLyrics = if (downloadLyrics) lookupLyrics(cleanArtist, cleanTitle, metadata.durationMs) else "" to ""
        val row = TrackEntity(
            uri = uri.toString(),
            title = cleanTitle,
            artist = cleanArtist,
            durationMs = metadata.durationMs,
            artwork = artwork ?: metadata.artwork ?: normalizeArtwork(artworkLookup.find(artist, title)),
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
        row.asExternalModel()
    }

    private fun readMetadata(uri: Uri): ImportedMetadata {
        val fallbackTitle = DocumentFile.fromSingleUri(context, uri)?.name
            ?.substringBeforeLast('.')?.takeIf(String::isNotBlank) ?: "Unknown track"
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            ImportedMetadata(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf(String::isNotBlank) ?: fallbackTitle,
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf(String::isNotBlank) ?: "Unknown artist",
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                artwork = createArtworkThumbnail(retriever.embeddedPicture),
            )
        } finally {
            retriever.release()
        }
    }

    private suspend fun ensureArtist(name: String): Long? {
        val clean = name.trim().ifBlank { return null }
        val normalized = clean.lowercase()
        return artistDao.findByNormalized(normalized)?.id
            ?: artistDao.insert(ArtistEntity(name = clean, normalizedName = normalized)).takeIf { it > 0 }
            ?: artistDao.findByNormalized(normalized)?.id
    }

    private fun artistParts(value: String): List<String> = ArtistNameParser.split(value)

    private suspend fun ensureArtistIds(value: String): List<Long> = artistParts(value).mapNotNull { ensureArtist(it) }

    private suspend fun linkArtists(trackUri: String, value: String) {
        val ids = ensureArtistIds(value)
        trackArtistDao.deleteForTrack(trackUri)
        trackArtistDao.insertAll(ids.map { TrackArtistCrossRef(trackUri, it) })
    }

    suspend fun refreshArtistLinks() = withContext(Dispatchers.IO) {
        dao.getAll().forEach { row -> linkArtists(row.uri, row.artist) }
    }

    private suspend fun lookupLyrics(artist: String, title: String, durationMs: Long = 0L): Pair<String, String> = runCatching {
        if (LyricDownLyricsRepository.isKizaru99Problems(artist, title)) {
            val lrc = lyricDownLookup.fetchKizaru99Problems()
            return@runCatching LrcParser.parse(lrc).joinToString("\n") { it.text } to lrc
        }
        val synced = lyricsProviders.first(title, artist, LyricsKind.SYNCED, durationMs)
        val plain = lyricsProviders.first(title, artist, LyricsKind.PLAIN, durationMs)
        plain?.plain.orEmpty().ifBlank { synced?.plain.orEmpty() } to synced?.lrc.orEmpty()
    }.getOrDefault("" to "")

    private fun hashUri(uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use(::hashStream)
    }.getOrNull()

    private fun hashFile(file: File): String? = runCatching { file.inputStream().use(::hashStream) }.getOrNull()

    private fun hashText(value: String): String = hashStream(value.byteInputStream())

    private fun hashStream(input: java.io.InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) { val read = input.read(buffer); if (read < 0) break; digest.update(buffer, 0, read) }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun createArtworkThumbnail(raw: ByteArray?): ByteArray? {
        if (raw == null || raw.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > ARTWORK_SIZE * 2 || bounds.outHeight / sample > ARTWORK_SIZE * 2) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(
            raw,
            0,
            raw.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
        val scale = minOf(1f, ARTWORK_SIZE.toFloat() / maxOf(decoded.width, decoded.height))
        val thumbnail = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true,
            ).also { if (it !== decoded) decoded.recycle() }
        } else decoded
        return ByteArrayOutputStream().use { output ->
            thumbnail.compress(Bitmap.CompressFormat.JPEG, 82, output)
            thumbnail.recycle()
            output.toByteArray().takeIf { it.size <= MAX_ARTWORK_BYTES }
        }
    }

    private companion object {
        const val ARTWORK_SIZE = 320
        const val MAX_ARTWORK_BYTES = 512 * 1024
    }
}

data class ImportResult(val imported: Int, val errors: List<String>)
data class MetadataResult(
    val title: String,
    val artist: String,
    val lyrics: String,
    val artwork: ByteArray?,
)
private data class ImportedMetadata(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artwork: ByteArray?,
)
