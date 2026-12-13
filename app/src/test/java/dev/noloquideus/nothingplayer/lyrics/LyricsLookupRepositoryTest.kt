package dev.noloquideus.nothingplayer.lyrics

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class LyricsLookupRepositoryTest {
    private fun fixture(index: Int, synced: Boolean = true, artist: String = "Artist", duration: Int = 180): String {
        val timed = if (synced) "\"[00:01.00] Line $index\"" else "null"
        return """{"id":$index,"trackName":"Song","artistName":"$artist","duration":$duration,"plainLyrics":"Line","syncedLyrics":$timed}"""
    }

    private fun client(response: (String) -> Pair<Int, String>) = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        val (status, body) = response(request.url.host)
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(status).message("fixture")
            .body(body.toResponseBody("application/json".toMediaType())).build()
    }.build()

    @Test fun syncedCandidatesAfterFirstEightAreRetainedAndDeduplicated() = runBlocking {
        val body = (1..30).joinToString(",", "[", "]") { fixture(it, synced = it > 8) }
        val repository = LyricsLookupRepository(client { 200 to body })
        val result = repository.searchReport("Song", "Artist", LyricsKind.SYNCED, listOf(LyricsSource.LRCLIB), 180_000)
        assertEquals(22, result.matches.size)
        assertEquals(22, result.counts[LyricsSource.LRCLIB])
        assertTrue(result.failedSources.isEmpty())
    }

    @Test fun providerFailureDoesNotHideOtherProviderResults() = runBlocking {
        val repository = LyricsLookupRepository(client { host ->
            if (host == "lrclib.net") 200 to "[${fixture(1)}]" else 503 to "{}"
        })
        val report = repository.searchReport("Song", "Artist", LyricsKind.SYNCED, listOf(LyricsSource.AUTO))
        assertEquals(1, report.matches.size)
        assertTrue(LyricsSource.LRC_RED in report.failedSources)
        assertTrue(LyricsSource.NETEASE in report.failedSources)
    }

    @Test fun manualSearchRetainsAlternativeArtistsAndRanksClosestDuration() = runBlocking {
        val body = "[${fixture(1, artist = "Other")},${fixture(2, duration = 210)},${fixture(3, duration = 181)}]"
        val repository = LyricsLookupRepository(client { 200 to body })
        val result = repository.search("Song (Official Video)", "Artist", LyricsKind.SYNCED, listOf(LyricsSource.LRCLIB), 180_000)
        assertEquals(3, result.size)
        assertEquals(181_000L, result.first().durationMs)
        assertEquals("Other", result.last().artist)
        assertEquals("Artist", repository.first("Song", "Artist", LyricsKind.SYNCED, 180_000)?.artist)
    }
}
