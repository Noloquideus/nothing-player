package dev.noloquideus.nothingplayer.data

import android.content.Context
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackPersonalSettings
import dev.noloquideus.nothingplayer.model.personalSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class AlbumRepository(context: Context) {
    private val dao = AppDatabase.get(context).albumDao()
    val albums: Flow<List<AlbumEntity>> = dao.observeAlbums()
    val memberships: Flow<List<AlbumTrackEntity>> = dao.observeAllTracks()

    suspend fun create(title: String, artwork: ByteArray?): Long = withContext(Dispatchers.IO) {
        dao.insertAlbum(AlbumEntity(title = title.trim().take(100).ifBlank { "Untitled album" }, artwork = artwork))
    }

    suspend fun update(id: Long, title: String, artwork: ByteArray?) = withContext(Dispatchers.IO) {
        val clean = title.trim().take(100)
        if (clean.isNotBlank()) dao.updateAlbum(id, clean, artwork)
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) { dao.deleteAlbum(id) }

    suspend fun addTrack(albumId: Long, track: Track) = withContext(Dispatchers.IO) {
        if (!dao.exists(albumId) || dao.findTrack(albumId, track.uri) != null) return@withContext
        val position = (dao.tracksInAlbum(albumId).maxOfOrNull { it.sortOrder } ?: -1L) + 1L
        dao.insertTrack(AlbumTrackEntity(albumId, track.uri, position).withSettings(track.personalSettings()))
    }

    suspend fun removeTrack(albumId: Long, trackUri: String) = withContext(Dispatchers.IO) {
        dao.removeTrack(albumId, trackUri)
    }

    suspend fun updateTrackSettings(albumId: Long, trackUri: String, settings: TrackPersonalSettings) = withContext(Dispatchers.IO) {
        val membership = dao.findTrack(albumId, trackUri) ?: return@withContext
        dao.updateTrack(membership.withSettings(settings))
    }

    suspend fun moveTrack(albumId: Long, trackUri: String, direction: Int) = withContext(Dispatchers.IO) {
        val rows = dao.tracksInAlbum(albumId)
        val index = rows.indexOfFirst { it.trackUri == trackUri }
        val target = index + direction
        if (index !in rows.indices || target !in rows.indices) return@withContext
        dao.updateTrack(rows[index].copy(sortOrder = rows[target].sortOrder))
        dao.updateTrack(rows[target].copy(sortOrder = rows[index].sortOrder))
    }
}
