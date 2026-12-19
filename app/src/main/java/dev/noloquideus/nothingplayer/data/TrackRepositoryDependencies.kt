package dev.noloquideus.nothingplayer.data

import android.content.Context

/** One composition root for TrackRepository. Production uses this default; tests can inject fakes. */
data class TrackRepositoryDependencies(
    val database: AppDatabase,
    val trackDao: TrackDao,
    val artistDao: ArtistDao,
    val trackArtistDao: TrackArtistDao,
    val variantDao: TrackAudioVariantDao,
    val albumDao: AlbumDao,
    val listeningDayDao: ListeningDayDao,
    val listeningSessionDao: ListeningSessionDao,
    val artwork: ArtworkRepository,
    val files: TrackFileManager,
    val metadata: TrackMetadataRepository,
    val identity: TrackIdentityResolver,
    val artists: ArtistRepository,
    val lyrics: LyricsRepository,
) {
    companion object {
        fun create(context: Context, trackDao: TrackDao = AppDatabase.get(context).trackDao()): TrackRepositoryDependencies {
            val database = AppDatabase.get(context)
            val artistDao = database.artistDao()
            val trackArtistDao = database.trackArtistDao()
            val artwork = DefaultArtworkRepository()
            val files = AndroidTrackFileManager(context, artwork)
            return TrackRepositoryDependencies(database, trackDao, artistDao, trackArtistDao, database.trackAudioVariantDao(), database.albumDao(), database.listeningDayDao(), database.listeningSessionDao(), artwork, files, files, files, RoomArtistRepository(artistDao, trackArtistDao), DefaultTrackLyricsRepository())
        }
    }
}
