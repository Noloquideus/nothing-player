package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import androidx.paging.PagingSource
import kotlinx.coroutines.flow.Flow

// The visible index and the legacy paging query must agree, including tie-breaking.
private const val LIBRARY_TRACKS_FILTER_AND_ORDER = """
        FROM tracks
        WHERE deletedAt IS NULL
          AND (:query = '' OR title LIKE '%' || :query || '%' COLLATE NOCASE OR artist LIKE '%' || :query || '%' COLLATE NOCASE)
          AND (:artistId IS NULL OR artistId = :artistId OR artist LIKE '%' || :artistName || '%' COLLATE NOCASE)
        ORDER BY
          CASE WHEN :sortMode = 'title' THEN lower(title) END ASC,
          CASE WHEN :sortMode = 'artist' THEN lower(artist) END ASC,
          CASE WHEN :sortMode = 'most_played' THEN playCount END DESC,
          CASE WHEN :sortMode = 'least_played' THEN playCount END ASC,
          CASE WHEN :sortMode = 'recent' THEN importedAt END DESC,
          sortOrder ASC, importedAt ASC, uri ASC
    """

@Dao
interface TrackDao {
    @Query("SELECT COALESCE(SUM(totalPlayedMs), 0) AS milliseconds, COALESCE(SUM(playCount), 0) AS plays, COALESCE(SUM(CASE WHEN playCount > 0 THEN 1 ELSE 0 END), 0) AS tracks FROM tracks")
    suspend fun listeningTotals(): ListeningTotals

    @Query("SELECT * FROM tracks WHERE deletedAt IS NULL ORDER BY sortOrder ASC, importedAt ASC")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * " + LIBRARY_TRACKS_FILTER_AND_ORDER)
    fun pagingSource(query: String, artistId: Long?, artistName: String, sortMode: String): PagingSource<Int, TrackEntity>

    @Query("SELECT uri " + LIBRARY_TRACKS_FILTER_AND_ORDER)
    fun observeLibraryUris(query: String, artistId: Long?, artistName: String, sortMode: String): Flow<List<String>>

    @Query("SELECT * FROM tracks WHERE deletedAt IS NULL ORDER BY sortOrder ASC, importedAt ASC")
    suspend fun getAll(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE deletedAt IS NULL AND isAvailable = 1 AND title = :title COLLATE NOCASE AND artist = :artist COLLATE NOCASE LIMIT 10")
    suspend fun exactAvailable(title: String, artist: String): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): TrackEntity?

    @Query("SELECT localFilePath FROM tracks WHERE localFilePath IS NOT NULL")
    suspend fun referencedLocalFilePaths(): List<String>

    @Query("UPDATE tracks SET localFilePath = :next WHERE localFilePath = :previous")
    suspend fun replaceLocalFilePath(previous: String, next: String)

    @Query("SELECT uri FROM tracks")
    suspend fun allTrackUris(): List<String>

    @Query("SELECT * FROM tracks WHERE sourceUrl = :sourceUrl AND deletedAt IS NULL LIMIT 1")
    suspend fun getBySourceUrl(sourceUrl: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE sourceUrl = :sourceUrl LIMIT 1")
    suspend fun getBySourceUrlIncludingDeleted(sourceUrl: String): TrackEntity?

    @Upsert
    suspend fun upsert(track: TrackEntity)

    @Delete
    suspend fun delete(track: TrackEntity)

    @Query("DELETE FROM tracks WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("UPDATE tracks SET deletedAt = :at WHERE uri = :uri")
    suspend fun softDelete(uri: String, at: Long)

    @Query("UPDATE tracks SET deletedAt = NULL WHERE uri = :uri")
    suspend fun restore(uri: String)

    @Query("SELECT * FROM tracks WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    suspend fun getRecentlyRemoved(): List<TrackEntity>

    @Query("UPDATE tracks SET isAvailable = :available WHERE uri = :uri")
    suspend fun setAvailable(uri: String, available: Boolean)

    @Query("UPDATE tracks SET durationMs = :durationMs, isAvailable = 1 WHERE uri = :uri")
    suspend fun refreshImportedFile(uri: String, durationMs: Long)

    @Query("UPDATE tracks SET activeAudioVariantId = :variantId, sourceType = :sourceType, sourceUrl = :sourceUrl, localFilePath = :localFilePath, durationMs = :durationMs, audioHash = :audioHash, isAvailable = :available WHERE uri = :uri")
    suspend fun setActiveAudioVariant(uri: String, variantId: Long, sourceType: String, sourceUrl: String?, localFilePath: String?, durationMs: Long, audioHash: String?, available: Boolean)

    @Query("UPDATE tracks SET activeAudioVariantId = NULL, sourceType = 'DEVICE', sourceUrl = NULL, localFilePath = NULL, durationMs = 0, audioHash = NULL, isAvailable = 0 WHERE uri = :uri")
    suspend fun clearAudio(uri: String)

    @Query("UPDATE tracks SET title = :title, artist = :artist, lyrics = :lyrics, artwork = :artwork WHERE uri = :uri")
    suspend fun updateMetadata(uri: String, title: String, artist: String, lyrics: String, artwork: ByteArray?)

    @Query("UPDATE tracks SET lyrics = :lyrics WHERE uri = :uri")
    suspend fun updateLyrics(uri: String, lyrics: String)

    @Query("UPDATE tracks SET lyrics = :plain, lyricsLrc = :lrc, lyricsSource = :source, lyricsUpdatedAt = :updatedAt WHERE uri = :uri")
    suspend fun updateFoundLyrics(uri: String, plain: String, lrc: String, source: String, updatedAt: Long)

    @Query("UPDATE tracks SET lyrics = :plainText, lyricsLrc = :lrc, lyricsSource = :source, lyricsUpdatedAt = :updatedAt WHERE uri = :uri")
    suspend fun updateGeneratedLyrics(uri: String, plainText: String, lrc: String, source: String, updatedAt: Long)

    @Query("UPDATE tracks SET sortOrder = :sortOrder WHERE uri = :uri")
    suspend fun updateSortOrder(uri: String, sortOrder: Long)

    @Query("UPDATE tracks SET sortOrder = CASE WHEN uri = :firstUri THEN :secondOrder WHEN uri = :secondUri THEN :firstOrder ELSE sortOrder END WHERE uri IN (:firstUri, :secondUri)")
    suspend fun swapSortOrder(firstUri: String, firstOrder: Long, secondUri: String, secondOrder: Long)

    @Query("SELECT * FROM tracks WHERE audioHash = :audioHash AND deletedAt IS NULL LIMIT 1")
    suspend fun findByAudioHash(audioHash: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE audioHash = :audioHash LIMIT 1")
    suspend fun findByAudioHashIncludingDeleted(audioHash: String): TrackEntity?

    @Query("SELECT * FROM tracks ORDER BY sortOrder ASC, importedAt ASC")
    fun observeHistory(): Flow<List<TrackEntity>>

    @Query("UPDATE tracks SET artist = :artist, artistId = :artistId WHERE uri = :uri")
    suspend fun updateArtist(uri: String, artist: String, artistId: Long?)

    @Query("UPDATE tracks SET artistId = NULL WHERE artistId = :artistId")
    suspend fun clearPrimaryArtist(artistId: Long)

    @Query("UPDATE tracks SET glyphMode = :mode, glyphIntensity = :intensity, glyphEnabled = :enabled WHERE uri = :uri")
    suspend fun updateGlyphOverride(uri: String, mode: String?, intensity: Float?, enabled: Boolean?)

    @Query("UPDATE tracks SET glyphMode = :glyphMode, glyphCustomPresetId = :glyphCustomPresetId, glyphIntensity = :glyphIntensity, eqEnabled = :eqEnabled, eqParametric = :eqParametric, eqPreset = :eqPreset, eqGains = :eqGains, crossfadeEnabled = :crossfadeEnabled, crossfadeDurationMs = :crossfadeDurationMs, progressSegmentStyle = :progressSegmentStyle, progressBarStyle = :progressBarStyle WHERE uri = :uri")
    suspend fun updatePersonalSettings(uri: String, glyphMode: String?, glyphCustomPresetId: String?, glyphIntensity: Float?, eqEnabled: Boolean?, eqParametric: Boolean?, eqPreset: String?, eqGains: String?, crossfadeEnabled: Boolean?, crossfadeDurationMs: Long?, progressSegmentStyle: String?, progressBarStyle: String?)

    @Query("UPDATE tracks SET audioHash = :audioHash WHERE uri = :uri")
    suspend fun updateAudioHash(uri: String, audioHash: String)

    @Query("UPDATE tracks SET playCount = 0, lastPlayedAt = NULL, totalPlayedMs = 0")
    suspend fun clearListeningCounters()

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :at WHERE uri = :uri")
    suspend fun recordPlayStart(uri: String, at: Long)

    @Query("UPDATE tracks SET totalPlayedMs = totalPlayedMs + :deltaMs WHERE uri = :uri")
    suspend fun recordPlayedMillis(uri: String, deltaMs: Long)

    @Query("SELECT * FROM tracks WHERE deletedAt IS NULL AND isAvailable = 1 ORDER BY playCount DESC, lastPlayedAt DESC")
    fun observeMostPlayed(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE deletedAt IS NULL AND isAvailable = 1 AND playCount = 0 ORDER BY sortOrder ASC")
    fun observeNeverPlayed(): Flow<List<TrackEntity>>

}

data class ListeningTotals(val milliseconds: Long, val plays: Int, val tracks: Int)
