package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import dev.noloquideus.nothingplayer.model.Track

/** Do not infer genres from title, artist or Audio DNA. Read actual local audio tags only. */
data class ListeningGenreSource(val uri: String, val path: String?, val hash: String?, val variantId: Long?) {
    companion object {
        fun from(track: Track) = ListeningGenreSource(track.uri, track.localFilePath, track.audioHash, track.activeAudioVariantId)
    }
}

object ListeningGenreReader {
    fun read(context: Context, source: ListeningGenreSource): String? {
        val uri = audioLocationUri(source.uri, source.path)
        if (uri.scheme != "file" && uri.scheme != "content") return null
        // Never open a remote source for analytics; only already accessible local audio.
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.trim()?.takeIf { it.isNotBlank() && !it.equals("unknown", true) }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
