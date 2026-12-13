package dev.noloquideus.nothingplayer.data

/** Artist identity/linking boundary; keeps fit parsing and Room relations out of import code. */
interface ArtistRepository {
    suspend fun ensureIds(value: String): List<Long>
    suspend fun linkTrack(trackUri: String, value: String)
    suspend fun refreshLinks(rows: List<TrackEntity>)
}

class RoomArtistRepository(private val artists: ArtistDao, private val links: TrackArtistDao) : ArtistRepository {
    override suspend fun ensureIds(value: String): List<Long> = ArtistNameParser.split(value).mapNotNull { ensure(it) }
    override suspend fun linkTrack(trackUri: String, value: String) {
        val ids = ensureIds(value)
        links.deleteForTrack(trackUri)
        links.insertAll(ids.map { TrackArtistCrossRef(trackUri, it) })
    }
    override suspend fun refreshLinks(rows: List<TrackEntity>) { rows.forEach { linkTrack(it.uri, it.artist) } }
    private suspend fun ensure(name: String): Long? {
        val clean = name.trim().ifBlank { return null }
        val normalized = clean.lowercase()
        return artists.findByNormalized(normalized)?.id
            ?: artists.insert(ArtistEntity(name = clean, normalizedName = normalized)).takeIf { it > 0 }
            ?: artists.findByNormalized(normalized)?.id
    }
}
