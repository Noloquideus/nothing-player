package dev.noloquideus.nothingplayer.data

import android.net.Uri
import dev.noloquideus.nothingplayer.model.Track
import java.io.File

/** Import workflow boundary used by UI/download workers; keeps orchestration out of screens. */
interface TrackImportUseCase {
    suspend fun importUris(uris: List<Uri>): ImportResult
    suspend fun attachAudio(metadataUri: String, audioUri: Uri): Track?
    suspend fun importDownloaded(
        file: File,
        sourceUrl: String,
        title: String,
        artist: String,
        artwork: ByteArray?,
        downloadLyrics: Boolean = true,
    ): Track
}
